package com.autocar.os.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autocar.os.core.security.LicenseManager
import com.autocar.os.core.update.AutoUpdateManager
import com.autocar.os.data.local.CameraDatabaseHelper
import com.autocar.os.data.local.MaintenancePreferences
import com.autocar.os.data.local.ViolationPreferences
import com.autocar.os.data.remote.SupabaseApiClient
import com.autocar.os.data.remote.WeatherRepository
import com.autocar.os.domain.model.AccentColorPreset
import com.autocar.os.domain.model.AiChatMessage
import com.autocar.os.domain.model.AiCopilotAction
import com.autocar.os.domain.model.AppEntry
import com.autocar.os.domain.model.DashboardThemeStyle
import com.autocar.os.domain.model.DockDestination
import com.autocar.os.domain.model.DockSide
import com.autocar.os.domain.model.EntertainmentTab
import com.autocar.os.domain.model.LicenseInfo
import com.autocar.os.domain.model.MaintenanceState
import com.autocar.os.domain.model.NavigationStep
import com.autocar.os.domain.model.RemoteVersionInfo
import com.autocar.os.domain.model.TrafficAlert
import com.autocar.os.domain.model.TrafficViolation
import com.autocar.os.domain.model.VietQrResponse
import com.autocar.os.domain.model.VoiceUiState
import com.autocar.os.domain.model.WeatherInfo
import com.autocar.os.domain.model.YouTubeAdBlockRules
import com.autocar.os.hardware.BleTpmsObdScanner
import com.autocar.os.hardware.BluetoothMediaController
import com.autocar.os.hardware.UvcDashcamController
import com.autocar.os.service.FloatingSpeedOverlayService
import com.autocar.os.service.LocationAlertEngine
import com.autocar.os.service.VoiceCommandManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val cameraDb = CameraDatabaseHelper(appContext)
    val maintenancePrefs = MaintenancePreferences(appContext)
    val violationPrefs = ViolationPreferences(appContext)
    val licenseManager = LicenseManager(appContext)
    val apiClient = SupabaseApiClient()
    val weatherRepository = WeatherRepository(appContext)
    val autoUpdateManager = AutoUpdateManager(appContext, apiClient)
    val locationEngine = LocationAlertEngine(appContext, cameraDb)
    val voiceManager = VoiceCommandManager(appContext)
    val dashcamController = UvcDashcamController(appContext)
    val btMediaController = BluetoothMediaController(appContext)
    val bleTpmsScanner = BleTpmsObdScanner(appContext)

    private val _destination = MutableStateFlow(DockDestination.HOME)
    val destination: StateFlow<DockDestination> = _destination.asStateFlow()

    private val _entertainmentTab = MutableStateFlow(EntertainmentTab.YOUTUBE)
    val entertainmentTab: StateFlow<EntertainmentTab> = _entertainmentTab.asStateFlow()

    private val _showDashcam = MutableStateFlow(false)
    val showDashcam: StateFlow<Boolean> = _showDashcam.asStateFlow()

    private val _isNightMode = MutableStateFlow(maintenancePrefs.isNightMode())
    val isNightMode: StateFlow<Boolean> = _isNightMode.asStateFlow()

    private val _dashboardTheme = MutableStateFlow(maintenancePrefs.getDashboardTheme())
    val dashboardTheme: StateFlow<DashboardThemeStyle> = _dashboardTheme.asStateFlow()

    private val _accentPreset = MutableStateFlow(maintenancePrefs.getAccentPreset())
    val accentPreset: StateFlow<AccentColorPreset> = _accentPreset.asStateFlow()

    private val _dockSide = MutableStateFlow(maintenancePrefs.getDockSide())
    val dockSide: StateFlow<DockSide> = _dockSide.asStateFlow()

    private val _autoLaunchOnBoot = MutableStateFlow(maintenancePrefs.isAutoLaunchOnBoot())
    val autoLaunchOnBoot: StateFlow<Boolean> = _autoLaunchOnBoot.asStateFlow()

    private val _floatingOverlayEnabled = MutableStateFlow(maintenancePrefs.isFloatingOverlayEnabled())
    val floatingOverlayEnabled: StateFlow<Boolean> = _floatingOverlayEnabled.asStateFlow()

    private val _maintenanceState = MutableStateFlow(maintenancePrefs.getMaintenanceState())
    val maintenanceState: StateFlow<MaintenanceState> = _maintenanceState.asStateFlow()

    private val _licenseInfo = MutableStateFlow(licenseManager.getCurrentLicense())
    val licenseInfo: StateFlow<LicenseInfo> = _licenseInfo.asStateFlow()

    private val _adBlockRules = MutableStateFlow(YouTubeAdBlockRules())
    val adBlockRules: StateFlow<YouTubeAdBlockRules> = _adBlockRules.asStateFlow()

    private val _clockText = MutableStateFlow("00:00")
    val clockText: StateFlow<String> = _clockText.asStateFlow()

    private val _weatherInfo = MutableStateFlow(WeatherInfo())
    val weatherInfo: StateFlow<WeatherInfo> = _weatherInfo.asStateFlow()

    private val _navStep = MutableStateFlow(NavigationStep())
    val navStep: StateFlow<NavigationStep> = _navStep.asStateFlow()

    private val _installedApps = MutableStateFlow<List<AppEntry>>(emptyList())
    val installedApps: StateFlow<List<AppEntry>> = _installedApps.asStateFlow()

    private val _volumeFraction = MutableStateFlow(getCurrentVolumeFraction())
    val volumeFraction: StateFlow<Float> = _volumeFraction.asStateFlow()

    private val _brightnessFraction = MutableStateFlow(0.75f)
    val brightnessFraction: StateFlow<Float> = _brightnessFraction.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _vietQrResponse = MutableStateFlow<VietQrResponse?>(null)
    val vietQrResponse: StateFlow<VietQrResponse?> = _vietQrResponse.asStateFlow()

    private val _availableUpdate = MutableStateFlow<RemoteVersionInfo?>(null)
    val availableUpdate: StateFlow<RemoteVersionInfo?> = _availableUpdate.asStateFlow()

    private val _licensePlate = MutableStateFlow(violationPrefs.getLicensePlate())
    val licensePlate: StateFlow<String> = _licensePlate.asStateFlow()

    private val _vehicleType = MutableStateFlow(violationPrefs.getVehicleType())
    val vehicleType: StateFlow<Int> = _vehicleType.asStateFlow()

    private val _autoCheckViolation = MutableStateFlow(violationPrefs.isAutoCheckEnabled())
    val autoCheckViolation: StateFlow<Boolean> = _autoCheckViolation.asStateFlow()

    private val _violationHistory = MutableStateFlow(violationPrefs.getCachedViolations())
    val violationHistory: StateFlow<List<TrafficViolation>> = _violationHistory.asStateFlow()

    private val _pendingViolationAlert = MutableStateFlow<List<TrafficViolation>>(emptyList())
    val pendingViolationAlert: StateFlow<List<TrafficViolation>> = _pendingViolationAlert.asStateFlow()

    private val _isCheckingViolations = MutableStateFlow(false)
    val isCheckingViolations: StateFlow<Boolean> = _isCheckingViolations.asStateFlow()

    private var hasSyncedViolationsThisSession = false
    private var lastWeatherFetchTimeMs = 0L
    private var lastWeatherLat = 0.0
    private var lastWeatherLon = 0.0
    private var lastAnnouncedProvince: String? = null
    private var lastBadWeatherAlertTimeMs = 0L
    private val aiChatHistory = mutableListOf<AiChatMessage>()

    private val _aiReplyText = MutableStateFlow<String?>(null)
    val aiReplyText: StateFlow<String?> = _aiReplyText.asStateFlow()

    val voiceState: StateFlow<VoiceUiState> = voiceManager.voiceState
    val voiceTranscript: StateFlow<String> = voiceManager.partialTranscript
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    val currentSpeedKmh: StateFlow<Int> = locationEngine.currentSpeedKmh
    val currentLat: StateFlow<Double> = locationEngine.currentLat
    val currentLon: StateFlow<Double> = locationEngine.currentLon
    val currentBearing: StateFlow<Float> = locationEngine.currentBearing
    val activeAlert: StateFlow<TrafficAlert?> = locationEngine.activeAlert
    val currentSpeedLimit: StateFlow<Int> = locationEngine.currentSpeedLimit

    init {
        startClockTicker()
        syncOverlayFlows()
        loadRemoteConfigs()
        loadInstalledApps()
        checkMaintenanceVoiceReminder()
        dashcamController.scanUsbDashcams()
        registerNetworkAndSyncViolations()
        startWeatherTracking()
    }

    private fun startWeatherTracking() {
        viewModelScope.launch {
            combine(currentLat, currentLon) { lat, lon -> lat to lon }
                .collect { (lat, lon) ->
                    if (lat == 0.0 && lon == 0.0) return@collect

                    val now = System.currentTimeMillis()
                    val movedMeters = if (lastWeatherFetchTimeMs == 0L) {
                        Float.MAX_VALUE
                    } else {
                        val results = FloatArray(1)
                        android.location.Location.distanceBetween(lastWeatherLat, lastWeatherLon, lat, lon, results)
                        results[0]
                    }
                    val elapsedMs = now - lastWeatherFetchTimeMs
                    if (lastWeatherFetchTimeMs > 0L && movedMeters < 5_000f && elapsedMs < 10 * 60_000L) {
                        return@collect
                    }

                    lastWeatherFetchTimeMs = now
                    lastWeatherLat = lat
                    lastWeatherLon = lon

                    weatherRepository.fetchWeather(lat, lon).onSuccess { result ->
                        _weatherInfo.value = result.weatherInfo
                        val province = result.weatherInfo.city
                        if (province.isNotBlank()) {
                            val prevProvince = lastAnnouncedProvince
                            if (prevProvince == null) {
                                lastAnnouncedProvince = province
                            } else if (!province.equals(prevProvince, ignoreCase = true)) {
                                lastAnnouncedProvince = province
                                locationEngine.speakWeatherAlert(
                                    provinceName = province,
                                    tempCelsius = result.weatherInfo.tempCelsius,
                                    condition = result.weatherInfo.condition,
                                    isProvinceChange = true
                                )
                                _toastMessage.value =
                                    "Địa phận $province: ${result.weatherInfo.tempCelsius}°C - ${result.weatherInfo.condition}"
                            } else if (result.isBadWeather && (now - lastBadWeatherAlertTimeMs > 30 * 60_000L)) {
                                lastBadWeatherAlertTimeMs = now
                                locationEngine.speakWeatherAlert(
                                    provinceName = province,
                                    tempCelsius = result.weatherInfo.tempCelsius,
                                    condition = result.weatherInfo.condition,
                                    isProvinceChange = false
                                )
                            }
                        }
                    }
                }
        }
    }

    private fun startClockTicker() {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        viewModelScope.launch {
            while (true) {
                _clockText.value = fmt.format(Date())
                delay(15_000L)
            }
        }
    }

    private fun syncOverlayFlows() {
        viewModelScope.launch {
            currentSpeedKmh.collect { FloatingSpeedOverlayService.sharedSpeedFlow.value = it }
        }
        viewModelScope.launch {
            currentSpeedLimit.collect { FloatingSpeedOverlayService.sharedLimitFlow.value = it }
        }
    }

    private fun loadRemoteConfigs() {
        viewModelScope.launch {
            _adBlockRules.value = apiClient.fetchAdBlockRules()
            _availableUpdate.value = autoUpdateManager.checkForUpdate()
        }
    }

    private fun checkMaintenanceVoiceReminder() {
        if (maintenancePrefs.shouldSpeakMaintenanceToday()) {
            val state = maintenancePrefs.getMaintenanceState()
            viewModelScope.launch {
                delay(2500L)
                locationEngine.speakMaintenanceReminder(state.daysRemaining)
                maintenancePrefs.markMaintenanceSpokenToday()
            }
        }
    }

    fun navigateTo(dest: DockDestination) {
        _destination.value = dest
    }

    fun selectEntertainmentTab(tab: EntertainmentTab) {
        _entertainmentTab.value = tab
    }

    fun toggleDashcam(show: Boolean) {
        _showDashcam.value = show
    }

    fun toggleNightMode() {
        val next = !_isNightMode.value
        _isNightMode.value = next
        maintenancePrefs.setNightMode(next)
    }

    fun setAutoLaunchOnBoot(enabled: Boolean) {
        _autoLaunchOnBoot.value = enabled
        maintenancePrefs.setAutoLaunchOnBoot(enabled)
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        _floatingOverlayEnabled.value = enabled
        maintenancePrefs.setFloatingOverlayEnabled(enabled)
    }

    fun setMaintenanceEnabled(enabled: Boolean) {
        maintenancePrefs.setMaintenanceEnabled(enabled)
        _maintenanceState.value = maintenancePrefs.getMaintenanceState()
    }

    fun scheduleMaintenanceMonths(months: Int, note: String) {
        maintenancePrefs.scheduleMaintenanceByMonths(months, note)
        _maintenanceState.value = maintenancePrefs.getMaintenanceState()
        _toastMessage.value = "Đã đặt lịch bảo dưỡng +$months tháng"
    }

    fun scheduleMaintenanceCustom(epochMs: Long, note: String) {
        maintenancePrefs.scheduleMaintenanceCustomDate(epochMs, note)
        _maintenanceState.value = maintenancePrefs.getMaintenanceState()
        _toastMessage.value = "Đã lưu ngày bảo dưỡng tùy chỉnh"
    }

    fun markMaintenanceDone() {
        maintenancePrefs.markMaintenanceCompleted()
        _maintenanceState.value = maintenancePrefs.getMaintenanceState()
        _toastMessage.value = "Đã xác nhận bảo dưỡng & tự động cộng chu kỳ mới!"
    }

    fun setVolumeFraction(fraction: Float) {
        _volumeFraction.value = fraction.coerceIn(0f, 1f)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (max * _volumeFraction.value).toInt(), 0)
    }

    fun setBrightnessFraction(fraction: Float) {
        _brightnessFraction.value = fraction.coerceIn(0.05f, 1f)
    }

    private fun getCurrentVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return cur.toFloat() / max.toFloat()
    }

    fun reportNewCamera() {
        viewModelScope.launch {
            val res = apiClient.reportCommunityCamera(
                lat = currentLat.value,
                lon = currentLon.value,
                speedLimit = currentSpeedLimit.value,
                bearing = currentBearing.value,
                hardwareId = licenseManager.getHardwareId()
            )
            _toastMessage.value = if (res.isSuccess) {
                "Đã gửi tọa độ camera mới về hệ thống!"
            } else {
                "Không thể gửi tọa độ: ${res.exceptionOrNull()?.message}"
            }
        }
    }

    fun createVietQr(months: Int) {
        viewModelScope.launch {
            val res = apiClient.createVietQr(licenseManager.getHardwareId(), months)
            res.onSuccess { _vietQrResponse.value = it }
                .onFailure { _toastMessage.value = "Lỗi tạo mã VietQR: ${it.message}" }
        }
    }

    fun redeemGiftCode(code: String) {
        viewModelScope.launch {
            val res = apiClient.redeemGiftCode(licenseManager.getHardwareId(), code)
            res.onSuccess { tokenResp ->
                licenseManager.saveSignedJwt(tokenResp.token)
                _licenseInfo.value = licenseManager.getCurrentLicense()
                _toastMessage.value = "Kích hoạt mã quà tặng thành công!"
            }.onFailure {
                _toastMessage.value = it.message ?: "Mã quà tặng không hợp lệ"
            }
        }
    }

    fun checkUpdateManual() {
        viewModelScope.launch {
            val update = autoUpdateManager.checkForUpdate()
            _availableUpdate.value = update
            if (update == null) {
                _toastMessage.value = "Bạn đang dùng phiên bản mới nhất."
            } else {
                autoUpdateManager.downloadAndInstall(update) { status ->
                    _toastMessage.value = status
                }
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = appContext.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, 0)
            val list = resolved
                .filter { it.activityInfo.packageName != appContext.packageName }
                .map {
                    AppEntry(
                        label = it.loadLabel(pm).toString(),
                        packageName = it.activityInfo.packageName
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
            _installedApps.value = list
        }
    }

    fun launchApp(packageName: String) {
        val intent = appContext.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        }
    }

    fun isNetworkOnline(): Boolean {
        val net = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerNetworkAndSyncViolations() {
        if (isNetworkOnline()) {
            syncUnnotifiedViolationsOnStartup(withDelay = true)
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!hasSyncedViolationsThisSession) {
                    syncUnnotifiedViolationsOnStartup(withDelay = true)
                }
            }
        }
        networkCallback = cb
        runCatching { connectivityManager.registerNetworkCallback(req, cb) }
    }

    private fun syncUnnotifiedViolationsOnStartup(withDelay: Boolean) {
        if (!_autoCheckViolation.value || _licensePlate.value.isBlank()) return
        hasSyncedViolationsThisSession = true
        viewModelScope.launch {
            if (withDelay) delay(6_000L) // Wait 6s after startup to avoid overlapping welcome audio
            val hwId = licenseManager.getHardwareId()
            val allRes = apiClient.fetchViolations(hwId, onlyUnnotified = false)
            allRes.onSuccess { list ->
                if (list.isNotEmpty()) {
                    violationPrefs.saveCachedViolations(list)
                    _violationHistory.value = violationPrefs.getCachedViolations()
                }
            }
            val notifiedHashes = violationPrefs.getNotifiedHashes()
            val unnotified = _violationHistory.value.filter {
                !it.isNotified && it.violationHash !in notifiedHashes
            }
            if (unnotified.isNotEmpty()) {
                triggerSingleTimeViolationAlert(unnotified)
            }
        }
    }

    fun toggleAutoCheckViolation(enabled: Boolean) {
        _autoCheckViolation.value = enabled
        violationPrefs.setAutoCheckEnabled(enabled)
    }

    fun savePlateAndCheckNow(rawPlate: String, vehicleType: Int) {
        val normalized = ViolationPreferences.normalizePlate(rawPlate)
        if (normalized.isBlank()) {
            _toastMessage.value = "Vui lòng nhập biển số xe hợp lệ"
            return
        }
        _licensePlate.value = normalized
        _vehicleType.value = vehicleType
        violationPrefs.setLicensePlate(normalized)
        violationPrefs.setVehicleType(vehicleType)

        viewModelScope.launch {
            _isCheckingViolations.value = true
            val res = apiClient.checkViolations(
                hardwareId = licenseManager.getHardwareId(),
                licensePlate = normalized,
                vehicleType = vehicleType,
                autoCheck = _autoCheckViolation.value
            )
            _isCheckingViolations.value = false
            res.onSuccess { resp ->
                violationPrefs.saveCachedViolations(resp.violations)
                val history = violationPrefs.getCachedViolations()
                _violationHistory.value = history

                val notifiedHashes = violationPrefs.getNotifiedHashes()
                val newOnes = history.filter { !it.isNotified && it.violationHash !in notifiedHashes }
                if (newOnes.isNotEmpty()) {
                    triggerSingleTimeViolationAlert(newOnes)
                } else if (history.isEmpty()) {
                    _toastMessage.value = "Biển số $normalized chưa ghi nhận lỗi phạt nguội nào."
                } else {
                    _toastMessage.value = "Đã cập nhật ${history.size} lỗi phạt nguội."
                }
            }.onFailure { err ->
                _toastMessage.value = "Lỗi tra cứu phạt nguội: ${err.message}"
            }
        }
    }

    private fun triggerSingleTimeViolationAlert(violations: List<TrafficViolation>) {
        if (violations.isEmpty()) return
        _pendingViolationAlert.value = violations
        val first = violations.first()
        locationEngine.speakViolationAlert(
            licensePlate = first.licensePlate.ifBlank { _licensePlate.value },
            count = violations.size,
            firstViolation = first,
            onComplete = {
                acknowledgeViolationAlert(dismissBanner = false)
            }
        )
    }

    fun acknowledgeViolationAlert(dismissBanner: Boolean = true) {
        val current = _pendingViolationAlert.value
        if (current.isNotEmpty()) {
            val hashes = current.mapNotNull { it.violationHash.takeIf(String::isNotBlank) }
            val ids = current.mapNotNull { it.id.takeIf(String::isNotBlank) }
            violationPrefs.addNotifiedHashes(hashes)
            _violationHistory.value = violationPrefs.getCachedViolations()
            viewModelScope.launch {
                apiClient.ackViolations(licenseManager.getHardwareId(), ids)
            }
        }
        if (dismissBanner) {
            _pendingViolationAlert.value = emptyList()
        }
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    fun setDashboardTheme(style: DashboardThemeStyle) {
        _dashboardTheme.value = style
        maintenancePrefs.setDashboardTheme(style)
    }

    fun setAccentPreset(preset: AccentColorPreset) {
        _accentPreset.value = preset
        maintenancePrefs.setAccentPreset(preset)
    }

    fun setDockSide(side: DockSide) {
        _dockSide.value = side
        maintenancePrefs.setDockSide(side)
    }

    fun hasShownLauncherPrompt(): Boolean = maintenancePrefs.hasShownLauncherPrompt()

    fun markLauncherPromptShown() {
        maintenancePrefs.setLauncherPromptShown()
    }

    fun startVoiceAssistant(onMinimizeRequested: () -> Unit = {}) {
        if (voiceManager.voiceState.value == VoiceUiState.LISTENING) {
            voiceManager.cancelListening()
            return
        }
        _aiReplyText.value = null
        voiceManager.startListening(
            onResult = { spoken ->
                handleSpokenCommand(spoken, onMinimizeRequested)
            },
            onError = { errMsg ->
                _toastMessage.value = errMsg
            }
        )
    }

    fun cancelVoiceAssistant() {
        voiceManager.cancelListening()
        _aiReplyText.value = null
    }

    private fun handleSpokenCommand(rawText: String, onMinimizeRequested: () -> Unit) {
        val text = rawText.lowercase(Locale("vi", "VN")).trim()

        // 1. Hybrid local fast-path (0 VND, instant response)
        val localReply: String? = when {
            text.contains("mở youtube") || text.contains("xem youtube") -> {
                navigateTo(DockDestination.HOME)
                selectEntertainmentTab(EntertainmentTab.YOUTUBE)
                "Đã mở YouTube."
            }
            text.contains("mở nhạc") || text.contains("bluetooth") -> {
                navigateTo(DockDestination.HOME)
                selectEntertainmentTab(EntertainmentTab.BLUETOOTH_MUSIC)
                "Đã chuyển sang nhạc Bluetooth."
            }
            text.contains("qua bài") || text.contains("bài tiếp") || text.contains("bài sau") -> {
                btMediaController.nextTrack()
                "Đã chuyển bài tiếp theo."
            }
            text.contains("bài trước") || text.contains("quay lại bài") -> {
                btMediaController.previousTrack()
                "Đã quay lại bài trước."
            }
            text.contains("dừng nhạc") || text.contains("tạm dừng") || text.contains("phát nhạc") -> {
                btMediaController.togglePlayPause()
                "Đã chuyển trạng thái phát nhạc."
            }
            text.contains("tăng âm lượng") || text.contains("to lên") -> {
                setVolumeFraction((_volumeFraction.value + 0.15f).coerceAtMost(1f))
                "Đã tăng âm lượng."
            }
            text.contains("giảm âm lượng") || text.contains("nhỏ lại") || text.contains("bé lại") -> {
                setVolumeFraction((_volumeFraction.value - 0.15f).coerceAtLeast(0f))
                "Đã giảm âm lượng."
            }
            text.contains("tăng độ sáng") || text.contains("sáng lên") -> {
                setBrightnessFraction((_brightnessFraction.value + 0.2f).coerceAtMost(1f))
                "Đã tăng độ sáng màn hình."
            }
            text.contains("giảm độ sáng") || text.contains("tối lại") -> {
                setBrightnessFraction((_brightnessFraction.value - 0.2f).coerceAtLeast(0.1f))
                "Đã giảm độ sáng màn hình."
            }
            text.contains("chế độ ban đêm") || text.contains("giao diện tối") -> {
                if (!_isNightMode.value) toggleNightMode()
                "Đã bật chế độ ban đêm."
            }
            text.contains("chế độ ban ngày") || text.contains("giao diện sáng") -> {
                if (_isNightMode.value) toggleNightMode()
                "Đã bật chế độ ban ngày."
            }
            text.contains("camera hành trình") || text.contains("mở cam") -> {
                navigateTo(DockDestination.HOME)
                toggleDashcam(true)
                "Đã mở camera hành trình."
            }
            text.contains("thu nhỏ") -> {
                onMinimizeRequested()
                "Đã thu nhỏ ứng dụng."
            }
            text.contains("ứng dụng gốc") || text.contains("mở ứng dụng") -> {
                navigateTo(DockDestination.APPS)
                "Đã mở danh sách ứng dụng."
            }
            text.contains("phạt nguội") -> {
                if (_licensePlate.value.isNotBlank()) {
                    savePlateAndCheckNow(_licensePlate.value, _vehicleType.value)
                    "Đang kiểm tra phạt nguội cho biển số ${_licensePlate.value}."
                } else {
                    navigateTo(DockDestination.SETTINGS)
                    "Bạn chưa lưu biển số xe. Hãy nhập biển số trong phần Cài đặt."
                }
            }
            text.contains("thời tiết") && !text.contains("ăn") && !text.contains("ở đâu") -> {
                val w = _weatherInfo.value
                val place = if (w.city.isNotBlank()) "tại ${w.city}" else "hiện tại"
                "Thời tiết $place là ${w.tempCelsius} độ, ${w.condition}."
            }
            text.startsWith("dẫn đường tới ") || text.startsWith("chỉ đường tới ") || text.startsWith("đi tới ") -> {
                val dest = text
                    .removePrefix("dẫn đường tới ")
                    .removePrefix("chỉ đường tới ")
                    .removePrefix("đi tới ")
                    .trim()
                if (dest.isNotBlank()) {
                    openGoogleMapsByQuery(dest)
                    "Đang mở Google Maps dẫn đường tới $dest."
                } else null
            }
            else -> null
        }

        if (localReply != null) {
            speakAiReply(localReply)
            return
        }

        // 2. Smart AI Copilot (Gemini + Google Places multi-turn)
        viewModelScope.launch {
            aiChatHistory.add(AiChatMessage(role = "user", text = rawText))
            if (aiChatHistory.size > 10) {
                aiChatHistory.removeAt(0)
            }

            val res = apiClient.askAiCopilot(
                hardwareId = licenseManager.getHardwareId(),
                messages = aiChatHistory.toList(),
                lat = currentLat.value,
                lon = currentLon.value,
                speedKmh = currentSpeedKmh.value,
                bearing = currentBearing.value,
                province = _weatherInfo.value.city
            )

            res.onSuccess { resp ->
                val reply = resp.reply.ifBlank { "Mình đã tiếp nhận yêu cầu của bạn." }
                aiChatHistory.add(AiChatMessage(role = "model", text = reply))
                if (aiChatHistory.size > 10) {
                    aiChatHistory.removeAt(0)
                }
                resp.action?.let { act ->
                    executeAiAction(act, onMinimizeRequested)
                }
                speakAiReply(reply)
            }.onFailure { err ->
                voiceManager.setUiState(VoiceUiState.IDLE)
                _toastMessage.value = "Lỗi trợ lý AI: ${err.message}"
            }
        }
    }

    private fun executeAiAction(action: AiCopilotAction, onMinimizeRequested: () -> Unit) {
        when (action.type) {
            "NAVIGATE_GOOGLE_MAPS" -> {
                val lat = action.lat
                val lon = action.lon
                val name = action.targetName
                if (lat != null && lon != null) {
                    openGoogleMapsByCoords(lat, lon)
                } else if (!name.isNullOrBlank()) {
                    openGoogleMapsByQuery(name)
                }
            }
            "OPEN_YOUTUBE" -> {
                navigateTo(DockDestination.HOME)
                selectEntertainmentTab(EntertainmentTab.YOUTUBE)
            }
            "OPEN_BLUETOOTH" -> {
                navigateTo(DockDestination.HOME)
                selectEntertainmentTab(EntertainmentTab.BLUETOOTH_MUSIC)
            }
            "BT_PLAY_PAUSE" -> btMediaController.togglePlayPause()
            "BT_NEXT" -> btMediaController.nextTrack()
            "BT_PREV" -> btMediaController.previousTrack()
            "VOLUME_UP" -> setVolumeFraction((_volumeFraction.value + 0.15f).coerceAtMost(1f))
            "VOLUME_DOWN" -> setVolumeFraction((_volumeFraction.value - 0.15f).coerceAtLeast(0f))
            "BRIGHTNESS_UP" -> setBrightnessFraction((_brightnessFraction.value + 0.2f).coerceAtMost(1f))
            "BRIGHTNESS_DOWN" -> setBrightnessFraction((_brightnessFraction.value - 0.2f).coerceAtLeast(0.1f))
            "NIGHT_MODE_ON" -> if (!_isNightMode.value) toggleNightMode()
            "NIGHT_MODE_OFF" -> if (_isNightMode.value) toggleNightMode()
            "OPEN_DASHCAM" -> {
                navigateTo(DockDestination.HOME)
                toggleDashcam(true)
            }
            "MINIMIZE_APP" -> onMinimizeRequested()
            "OPEN_CAR_APPS" -> navigateTo(DockDestination.APPS)
            "CHECK_VIOLATIONS" -> {
                if (_licensePlate.value.isNotBlank()) {
                    savePlateAndCheckNow(_licensePlate.value, _vehicleType.value)
                } else {
                    navigateTo(DockDestination.SETTINGS)
                }
            }
        }
    }

    private fun speakAiReply(reply: String) {
        _aiReplyText.value = reply
        voiceManager.setUiState(VoiceUiState.SPEAKING)
        locationEngine.speakVietnamese(reply) {
            voiceManager.setUiState(VoiceUiState.IDLE)
            _aiReplyText.value = null
        }
    }

    private fun openGoogleMapsByCoords(lat: Double, lon: Double) {
        if (floatingOverlayEnabled.value && Settings.canDrawOverlays(appContext)) {
            runCatching {
                appContext.startForegroundService(Intent(appContext, FloatingSpeedOverlayService::class.java))
            }
        }
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lon&mode=d")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lon")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(navIntent) }
            .onFailure { runCatching { appContext.startActivity(fallbackIntent) } }
    }

    private fun openGoogleMapsByQuery(query: String) {
        if (floatingOverlayEnabled.value && Settings.canDrawOverlays(appContext)) {
            runCatching {
                appContext.startForegroundService(Intent(appContext, FloatingSpeedOverlayService::class.java))
            }
        }
        val encoded = Uri.encode(query)
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded&mode=d")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(navIntent) }
            .onFailure { runCatching { appContext.startActivity(fallbackIntent) } }
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
        voiceManager.destroy()
        locationEngine.shutdown()
        bleTpmsScanner.stopScan()
        cameraDb.close()
    }
}
