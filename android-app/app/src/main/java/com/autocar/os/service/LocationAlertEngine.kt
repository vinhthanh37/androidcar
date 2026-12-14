package com.autocar.os.service

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.autocar.os.data.local.CameraDatabaseHelper
import com.autocar.os.domain.model.SpeedCamera
import com.autocar.os.domain.model.TrafficAlert
import com.autocar.os.domain.model.TrafficViolation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Offline GPS & Traffic Alert Engine:
 * - Queries SQLCipher Bounding Box
 * - Filters ahead cameras via Haversine (300m-500m) & Bearing (+/- 30 deg)
 * - Speaks Vietnamese TTS with AudioManager AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
 */
class LocationAlertEngine(
    private val context: Context,
    private val cameraDb: CameraDatabaseHelper
) : LocationListener {

    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastAlertCameraId: Long = -1L
    private var lastAlertTimeMs: Long = 0L

    private val _currentSpeedKmh = MutableStateFlow(0)
    val currentSpeedKmh: StateFlow<Int> = _currentSpeedKmh.asStateFlow()

    private val _currentLat = MutableStateFlow(10.7769) // Default HCMC
    val currentLat: StateFlow<Double> = _currentLat.asStateFlow()

    private val _currentLon = MutableStateFlow(106.7009)
    val currentLon: StateFlow<Double> = _currentLon.asStateFlow()

    private val _currentBearing = MutableStateFlow(0f)
    val currentBearing: StateFlow<Float> = _currentBearing.asStateFlow()

    private val _activeAlert = MutableStateFlow<TrafficAlert?>(null)
    val activeAlert: StateFlow<TrafficAlert?> = _activeAlert.asStateFlow()

    private val _currentSpeedLimit = MutableStateFlow(60)
    val currentSpeedLimit: StateFlow<Int> = _currentSpeedLimit.asStateFlow()

    private var focusRequest: AudioFocusRequest? = null
    private val utteranceCallbacks = java.util.concurrent.ConcurrentHashMap<String, () -> Unit>()

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale("vi", "VN"))
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                if (!ttsReady) {
                    tts?.language = Locale.getDefault()
                    ttsReady = true
                }
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                abandonAudioFocus()
                utteranceId?.let { utteranceCallbacks.remove(it)?.invoke() }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                abandonAudioFocus()
                utteranceId?.let { utteranceCallbacks.remove(it)?.invoke() }
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L,
                    2f,
                    this,
                    Looper.getMainLooper()
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    3000L,
                    10f,
                    this,
                    Looper.getMainLooper()
                )
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        }
    }

    fun stopTracking() {
        try {
            locationManager.removeUpdates(this)
        } catch (_: Exception) {
        }
    }

    override fun onLocationChanged(location: Location) {
        val speedKmh = (location.speed * 3.6f).toInt().coerceAtLeast(0)
        _currentSpeedKmh.value = speedKmh
        _currentLat.value = location.latitude
        _currentLon.value = location.longitude
        if (location.hasBearing()) {
            _currentBearing.value = location.bearing
        }
        evaluateNearbyCameras(
            lat = location.latitude,
            lon = location.longitude,
            bearing = _currentBearing.value,
            speedKmh = speedKmh
        )
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    fun evaluateNearbyCameras(lat: Double, lon: Double, bearing: Float, speedKmh: Int) {
        val candidates = cameraDb.queryBoundingBox(lat, lon)
        var closestAhead: Pair<SpeedCamera, Double>? = null

        for (cam in candidates) {
            val dist = haversineMeters(lat, lon, cam.lat, cam.lon)
            if (dist <= 500.0) {
                val bearingToCam = calculateBearing(lat, lon, cam.lat, cam.lon)
                val carDiff = angleDiff(bearing, bearingToCam)
                val camHeadingOk = cam.bearing < 0f || angleDiff(bearing, cam.bearing) <= 30f
                if (carDiff <= 45f && camHeadingOk) {
                    if (closestAhead == null || dist < closestAhead.second) {
                        closestAhead = cam to dist
                    }
                }
            }
        }

        if (closestAhead != null) {
            val (cam, dist) = closestAhead
            _currentSpeedLimit.value = cam.speedLimit
            val overspeed = speedKmh > cam.speedLimit
            _activeAlert.value = TrafficAlert(cam, dist, overspeed)

            val now = System.currentTimeMillis()
            if (cam.id != lastAlertCameraId || (now - lastAlertTimeMs > 25_000L && overspeed)) {
                lastAlertCameraId = cam.id
                lastAlertTimeMs = now
                val msg = if (overspeed) {
                    "Cảnh báo! Phía trước ${dist.toInt()} mét có camera phạt nguội, tốc độ tối đa ${cam.speedLimit} ki lô mét giờ. Bạn đang vượt tốc độ!"
                } else {
                    "Phía trước ${dist.toInt()} mét có camera giám sát, giới hạn ${cam.speedLimit} ki lô mét giờ."
                }
                speakVietnamese(msg)
            }
        } else {
            val overspeed = speedKmh > _currentSpeedLimit.value
            _activeAlert.value = null
            if (overspeed && System.currentTimeMillis() - lastAlertTimeMs > 20_000L) {
                lastAlertTimeMs = System.currentTimeMillis()
                speakVietnamese("Bạn đang chạy vượt quá tốc độ cho phép ${_currentSpeedLimit.value} ki lô mét giờ.")
            }
        }
    }

    fun speakMaintenanceReminder(daysRemaining: Int) {
        val msg = if (daysRemaining <= 0) {
            "Xe của bạn đã đến hạn bảo dưỡng định kỳ hôm nay. Vui lòng kiểm tra và bảo dưỡng xe."
        } else {
            "Nhắc nhở bảo dưỡng: còn $daysRemaining ngày nữa đến lịch bảo dưỡng xe định kỳ."
        }
        speakVietnamese(msg)
    }

    fun speakViolationAlert(
        licensePlate: String,
        count: Int,
        firstViolation: TrafficViolation,
        onComplete: () -> Unit
    ) {
        val msg = "Cảnh báo phạt nguội: Biển số $licensePlate vừa ghi nhận $count lỗi vi phạm mới. " +
            "Lỗi ${firstViolation.behavior} lúc ${firstViolation.violationTime} tại ${firstViolation.location}."
        speakVietnamese(msg, onComplete)
    }

    fun speakWeatherAlert(
        provinceName: String,
        tempCelsius: Int,
        condition: String,
        isProvinceChange: Boolean
    ) {
        // Prioritize recent camera/overspeed safety alerts
        if (System.currentTimeMillis() - lastAlertTimeMs < 15_000L) return

        val msg = if (isProvinceChange) {
            "Bạn vừa vào địa phận $provinceName. Thời tiết hiện tại $tempCelsius độ, $condition."
        } else {
            "Cảnh báo thời tiết tại $provinceName: hiện tại $tempCelsius độ, $condition. Vui lòng lái xe cẩn thận."
        }
        speakVietnamese(msg)
    }

    fun speakVietnamese(text: String, onComplete: (() -> Unit)? = null) {
        if (!ttsReady) {
            onComplete?.invoke()
            return
        }
        requestTransientDuckFocus()
        val id = "autocar_${System.currentTimeMillis()}"
        if (onComplete != null) {
            utteranceCallbacks[id] = onComplete
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    private fun requestTransientDuckFocus() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .build()
        focusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    fun shutdown() {
        stopTracking()
        abandonAudioFocus()
        tts?.stop()
        tts?.shutdown()
    }

    companion object {
        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * r * atan2(sqrt(a), sqrt(1 - a))
        }

        fun calculateBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
            val phi1 = Math.toRadians(lat1)
            val phi2 = Math.toRadians(lat2)
            val dLon = Math.toRadians(lon2 - lon1)
            val y = sin(dLon) * cos(phi2)
            val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
            val brng = Math.toDegrees(atan2(y, x))
            return ((brng + 360.0) % 360.0).toFloat()
        }

        fun angleDiff(a: Float, b: Float): Float {
            val diff = abs(a - b) % 360f
            return if (diff > 180f) 360f - diff else diff
        }
    }
}
