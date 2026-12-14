package com.autocar.os.data.remote

import com.autocar.os.core.config.AppConfig
import com.autocar.os.domain.model.AiChatMessage
import com.autocar.os.domain.model.AiCopilotResponse
import com.autocar.os.domain.model.CheckViolationsResponse
import com.autocar.os.domain.model.LicenseTokenResponse
import com.autocar.os.domain.model.RemoteVersionInfo
import com.autocar.os.domain.model.TrafficViolation
import com.autocar.os.domain.model.VietQrResponse
import com.autocar.os.domain.model.YouTubeAdBlockRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class SupabaseApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun activateTrial(hardwareId: String): Result<LicenseTokenResponse> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode) {
            val exp = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(14)
            return@withContext Result.success(
                LicenseTokenResponse(
                    token = buildMockJwt(hardwareId, "TRIAL", exp),
                    status = "TRIAL",
                    expiresAtEpochMs = exp
                )
            )
        }
        postEdgeFunction("activate-trial", buildJsonObject { put("hardware_id", hardwareId) }.toString())
    }

    suspend fun createVietQr(hardwareId: String, months: Int): Result<VietQrResponse> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode) {
            val price = when (months) {
                1 -> 49_000L
                6 -> 249_000L
                else -> 449_000L
            }
            val orderCode = "AC${System.currentTimeMillis().toString().takeLast(6)}"
            val demoQrUrl = "https://img.vietqr.io/image/MB-0000000000-compact2.png?amount=$price&addInfo=$orderCode"
            return@withContext Result.success(
                VietQrResponse(
                    qrUrl = demoQrUrl,
                    orderCode = orderCode,
                    amountVnd = price,
                    months = months,
                    bonusMonths = if (months >= 6) 3 else 1
                )
            )
        }
        runCatching {
            val body = buildJsonObject {
                put("hardware_id", hardwareId)
                put("months", months)
            }.toString()
            val req = baseFunctionRequest("create-vietqr", body)
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $text")
                json.decodeFromString(VietQrResponse.serializer(), text)
            }
        }
    }

    suspend fun redeemGiftCode(hardwareId: String, code: String): Result<LicenseTokenResponse> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode) {
            if (code.trim().uppercase().startsWith("GIFT")) {
                val exp = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(36500)
                return@withContext Result.success(
                    LicenseTokenResponse(
                        token = buildMockJwt(hardwareId, "LIFETIME_GIFT", exp),
                        status = "LIFETIME_GIFT",
                        expiresAtEpochMs = exp
                    )
                )
            }
            return@withContext Result.failure(IllegalArgumentException("Mã demo hợp lệ phải bắt đầu bằng GIFT (vd: GIFT-VIP2026)"))
        }
        postEdgeFunction(
            "redeem-gift-code",
            buildJsonObject {
                put("hardware_id", hardwareId)
                put("code", code.trim())
            }.toString()
        )
    }

    suspend fun reportCommunityCamera(
        lat: Double,
        lon: Double,
        speedLimit: Int,
        bearing: Float,
        hardwareId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode) {
            return@withContext Result.success(Unit)
        }
        runCatching {
            val body = buildJsonObject {
                put("lat", lat)
                put("lon", lon)
                put("speed_limit", speedLimit)
                put("bearing", bearing.toDouble())
                put("reported_by_hardware_id", hardwareId)
            }.toString()
            val req = Request.Builder()
                .url("${AppConfig.SUPABASE_URL.trimEnd('/')}/rest/v1/community_cameras")
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer ${AppConfig.SUPABASE_ANON_KEY}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(body.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun fetchRemoteVersion(): RemoteVersionInfo? = withContext(Dispatchers.IO) {
        if (AppConfig.REMOTE_VERSION_URL.startsWith("PLACEHOLDER_")) return@withContext null
        runCatching {
            val req = Request.Builder().url(AppConfig.REMOTE_VERSION_URL).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val text = resp.body?.string().orEmpty()
                json.decodeFromString(RemoteVersionInfo.serializer(), text)
            }
        }.getOrNull()
    }

    suspend fun fetchAdBlockRules(): YouTubeAdBlockRules = withContext(Dispatchers.IO) {
        if (AppConfig.REMOTE_ADBLOCK_RULES_URL.startsWith("PLACEHOLDER_")) {
            return@withContext YouTubeAdBlockRules()
        }
        runCatching {
            val req = Request.Builder().url(AppConfig.REMOTE_ADBLOCK_RULES_URL).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching YouTubeAdBlockRules()
                val text = resp.body?.string().orEmpty()
                json.decodeFromString(YouTubeAdBlockRules.serializer(), text)
            }
        }.getOrElse { YouTubeAdBlockRules() }
    }

    suspend fun checkViolations(
        hardwareId: String,
        licensePlate: String,
        vehicleType: Int,
        autoCheck: Boolean
    ): Result<CheckViolationsResponse> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode) {
            val normalized = licensePlate.replace(Regex("[-.\\s]"), "").uppercase()
            val sample = if (normalized.isNotBlank()) {
                listOf(
                    TrafficViolation(
                        id = "demo-${normalized.hashCode()}",
                        hardwareId = hardwareId,
                        licensePlate = normalized,
                        violationHash = "demo_hash_${normalized}_20261210",
                        violationTime = "14:25 10/12/2026",
                        location = "Ngã tư Hàng Xanh, Q. Bình Thạnh, TP.HCM",
                        behavior = "Không chấp hành hiệu lệnh của đèn tín hiệu giao thông",
                        status = "CHƯA XỬ PHẠT",
                        detectionUnit = "Phòng CSGT Công an TP.HCM (PC08)",
                        isNotified = false
                    )
                )
            } else emptyList()
            return@withContext Result.success(
                CheckViolationsResponse(
                    ok = true,
                    checkedDevices = 1,
                    newViolationsInserted = sample.size,
                    violations = sample
                )
            )
        }
        runCatching {
            val body = buildJsonObject {
                put("hardware_id", hardwareId)
                put("license_plate", licensePlate)
                put("vehicle_type", vehicleType)
                put("auto_check_violation", autoCheck)
            }.toString()
            val req = baseFunctionRequest("check-violations", body)
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $text")
                json.decodeFromString(CheckViolationsResponse.serializer(), text)
            }
        }
    }

    suspend fun fetchViolations(
        hardwareId: String,
        onlyUnnotified: Boolean = false
    ): Result<List<TrafficViolation>> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode) {
            return@withContext Result.success(emptyList())
        }
        runCatching {
            val filter = if (onlyUnnotified) "&is_notified=eq.false" else ""
            val url = "${AppConfig.SUPABASE_URL.trimEnd('/')}/rest/v1/traffic_violations" +
                "?hardware_id=eq.$hardwareId$filter&order=created_at.desc"
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer ${AppConfig.SUPABASE_ANON_KEY}")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $text")
                json.decodeFromString(ListSerializer(TrafficViolation.serializer()), text)
            }
        }
    }

    suspend fun ackViolations(
        hardwareId: String,
        violationIds: List<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode || violationIds.isEmpty()) {
            return@withContext Result.success(Unit)
        }
        runCatching {
            val body = buildJsonObject {
                put("hardware_id", hardwareId)
                put("violation_ids", buildJsonArray { violationIds.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
            }.toString()
            val req = baseFunctionRequest("ack-violation", body)
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun askAiCopilot(
        hardwareId: String,
        messages: List<AiChatMessage>,
        lat: Double,
        lon: Double,
        speedKmh: Int,
        bearing: Float,
        province: String
    ): Result<AiCopilotResponse> = withContext(Dispatchers.IO) {
        if (AppConfig.isDemoMode) {
            return@withContext Result.success(
                AiCopilotResponse(
                    reply = "Chế độ Demo: Bạn đang chạy ở tốc độ $speedKmh km/h. Hãy cấu hình Supabase để dùng AI Gemini và Google Places."
                )
            )
        }
        runCatching {
            val body = buildJsonObject {
                put("hardware_id", hardwareId)
                put("lat", lat)
                put("lon", lon)
                put("speed_kmh", speedKmh)
                put("bearing", bearing.toDouble())
                put("province", province)
                put("messages", buildJsonArray {
                    messages.forEach { msg ->
                        add(buildJsonObject {
                            put("role", msg.role)
                            put("text", msg.text)
                        })
                    }
                })
            }.toString()
            val req = baseFunctionRequest("ai-copilot", body)
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val parsedErr = runCatching {
                        json.decodeFromString(AiCopilotResponse.serializer(), text)
                    }.getOrNull()
                    if (parsedErr != null && parsedErr.reply.isNotBlank()) {
                        return@use parsedErr
                    }
                    error("HTTP ${resp.code}: $text")
                }
                json.decodeFromString(AiCopilotResponse.serializer(), text)
            }
        }
    }

    private fun postEdgeFunction(fnName: String, body: String): Result<LicenseTokenResponse> = runCatching {
        val req = baseFunctionRequest(fnName, body)
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("HTTP ${resp.code}: $text")
            json.decodeFromString(LicenseTokenResponse.serializer(), text)
        }
    }

    private fun baseFunctionRequest(fnName: String, body: String): Request {
        return Request.Builder()
            .url("${AppConfig.SUPABASE_URL.trimEnd('/')}/functions/v1/$fnName")
            .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
            .addHeader("Authorization", "Bearer ${AppConfig.SUPABASE_ANON_KEY}")
            .addHeader("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMediaType))
            .build()
    }

    private fun buildMockJwt(hardwareId: String, status: String, expMs: Long): String {
        val header = android.util.Base64.encodeToString(
            """{"alg":"RS256","typ":"JWT"}""".toByteArray(),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        )
        val payload = android.util.Base64.encodeToString(
            """{"hardware_id":"$hardwareId","status":"$status","exp":${expMs / 1000}}""".toByteArray(),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        )
        return "$header.$payload.demo_signature"
    }
}
