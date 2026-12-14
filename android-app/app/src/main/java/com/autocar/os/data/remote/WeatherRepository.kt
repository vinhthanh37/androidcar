package com.autocar.os.data.remote

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.autocar.os.domain.model.WeatherInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class WeatherFetchResult(
    val weatherInfo: WeatherInfo,
    val isBadWeather: Boolean
)

/**
 * Fetches live weather for current GPS coordinates using Open-Meteo (free, no API key required)
 * and resolves the current Vietnamese province/city name using Android Geocoder.
 */
class WeatherRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun fetchWeather(lat: Double, lon: Double): Result<WeatherFetchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto"
            val request = Request.Builder().url(url).get().build()
            val bodyStr = client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) error("Weather HTTP ${resp.code}")
                resp.body?.string() ?: error("Empty weather response")
            }

            val root = json.parseToJsonElement(bodyStr).jsonObject
            val current = root["current"]?.jsonObject ?: error("Missing 'current' field")
            val temp = current["temperature_2m"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 28
            val wmoCode = current["weather_code"]?.jsonPrimitive?.intOrNull ?: 0
            val (condition, isBad) = mapWmoCode(wmoCode)

            val province = resolveProvinceName(lat, lon)
            WeatherFetchResult(
                weatherInfo = WeatherInfo(
                    tempCelsius = temp,
                    condition = condition,
                    city = province
                ),
                isBadWeather = isBad
            )
        }
    }

    private suspend fun resolveProvinceName(lat: Double, lon: Double): String {
        if (!Geocoder.isPresent()) return ""
        val geocoder = Geocoder(context, Locale("vi", "VN"))
        val addresses: List<Address> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(results: MutableList<Address>) {
                            if (cont.isActive) cont.resume(results)
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1).orEmpty()
            }
        } catch (_: Exception) {
            emptyList()
        }

        val addr = addresses.firstOrNull() ?: return ""
        val raw = addr.adminArea ?: addr.locality ?: addr.subAdminArea ?: ""
        return normalizeVietnameseProvince(raw)
    }

    private fun normalizeVietnameseProvince(raw: String): String {
        return raw.trim()
            .removePrefix("Tỉnh ")
            .removePrefix("Thành phố ")
            .trim()
    }

    private fun mapWmoCode(code: Int): Pair<String, Boolean> = when (code) {
        0 -> "Trời quang" to false
        1 -> "Ít mây" to false
        2 -> "Mây rải rác" to false
        3 -> "Nhiều mây" to false
        45, 48 -> "Có sương mù" to true
        51, 53, 55 -> "Mưa phùn nhẹ" to true
        56, 57 -> "Mưa phùn lạnh" to true
        61 -> "Mưa nhỏ" to true
        63 -> "Mưa vừa" to true
        65 -> "Mưa to" to true
        66, 67 -> "Mưa lạnh" to true
        80, 81 -> "Mưa rào" to true
        82 -> "Mưa rào rất to" to true
        95 -> "Có giông bão" to true
        96, 99 -> "Giông bão kèm mưa đá" to true
        else -> "Thời tiết ổn định" to false
    }
}
