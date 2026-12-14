package com.autocar.os.core.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.autocar.os.core.config.AppConfig
import com.autocar.os.domain.model.LicenseInfo
import com.autocar.os.domain.model.LicenseStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.TimeUnit

/**
 * Manages offline & online licensing using RS256-signed JWT stored in EncryptedSharedPreferences.
 * Protects against system clock rollback using SystemClock.elapsedRealtime().
 */
class LicenseManager(private val context: Context) {

    private val cachedHardwareId: String by lazy { HardwareIdProvider.getHardwareId(context) }

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "autocar_license_vault",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun getHardwareId(): String = cachedHardwareId

    fun saveSignedJwt(jwt: String): Boolean {
        val payload = verifyAndDecodeJwt(jwt) ?: return false
        val currentElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        prefs.edit()
            .putString(KEY_JWT, jwt)
            .putLong(KEY_ANCHOR_WALL_MS, nowWall)
            .putLong(KEY_ANCHOR_ELAPSED_MS, currentElapsed)
            .apply()
        return payload.status != LicenseStatus.EXPIRED
    }

    fun getCurrentLicense(): LicenseInfo {
        // If running with placeholder keys, provide a smooth 14-day Demo Trial without crashing
        if (AppConfig.isDemoMode) {
            val savedJwt = prefs.getString(KEY_JWT, null)
            if (savedJwt != null) {
                parseDemoPayload(savedJwt)?.let { return it }
            }
            val demoExpires = prefs.getLong(KEY_DEMO_EXPIRES, 0L).let {
                if (it == 0L) {
                    val exp = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(14)
                    prefs.edit().putLong(KEY_DEMO_EXPIRES, exp).apply()
                    exp
                } else it
            }
            val days = TimeUnit.MILLISECONDS.toDays((demoExpires - getEffectiveNowMs()).coerceAtLeast(0L)).toInt()
            return LicenseInfo(
                status = if (days > 0) LicenseStatus.TRIAL else LicenseStatus.EXPIRED,
                expiresAtEpochMs = demoExpires,
                daysRemaining = days,
                hardwareId = cachedHardwareId,
                isDemoMode = true
            )
        }

        val jwt = prefs.getString(KEY_JWT, null)
            ?: return LicenseInfo(LicenseStatus.EXPIRED, 0L, 0, cachedHardwareId)

        val decoded = verifyAndDecodeJwt(jwt)
            ?: return LicenseInfo(LicenseStatus.EXPIRED, 0L, 0, cachedHardwareId)

        if (decoded.hardwareId != cachedHardwareId) {
            return LicenseInfo(LicenseStatus.EXPIRED, 0L, 0, cachedHardwareId)
        }

        val effectiveNow = getEffectiveNowMs()
        if (decoded.status == LicenseStatus.LIFETIME_GIFT) {
            return decoded.copy(daysRemaining = 9999)
        }

        val remainingMs = decoded.expiresAtEpochMs - effectiveNow
        if (remainingMs <= 0L) {
            return decoded.copy(status = LicenseStatus.EXPIRED, daysRemaining = 0)
        }

        val daysRemaining = TimeUnit.MILLISECONDS.toDays(remainingMs).toInt().coerceAtLeast(1)
        return decoded.copy(daysRemaining = daysRemaining)
    }

    /**
     * Anti-clock-tampering: compares wall clock against monotonic elapsedRealtime delta.
     * If user rolled back the system clock, uses anchorWall + elapsedDelta instead.
     */
    private fun getEffectiveNowMs(): Long {
        val anchorWall = prefs.getLong(KEY_ANCHOR_WALL_MS, 0L)
        val anchorElapsed = prefs.getLong(KEY_ANCHOR_ELAPSED_MS, 0L)
        val nowWall = System.currentTimeMillis()
        if (anchorWall == 0L || anchorElapsed == 0L) return nowWall

        val currentElapsed = SystemClock.elapsedRealtime()
        val expectedWall = if (currentElapsed >= anchorElapsed) {
            anchorWall + (currentElapsed - anchorElapsed)
        } else {
            // Device rebooted; elapsedRealtime reset to 0, update anchor
            prefs.edit()
                .putLong(KEY_ANCHOR_WALL_MS, maxOf(nowWall, anchorWall))
                .putLong(KEY_ANCHOR_ELAPSED_MS, currentElapsed)
                .apply()
            maxOf(nowWall, anchorWall)
        }
        return maxOf(nowWall, expectedWall)
    }

    private fun verifyAndDecodeJwt(jwt: String): LicenseInfo? {
        return try {
            val parts = jwt.split(".")
            if (parts.size != 3) return null

            if (!AppConfig.isDemoMode) {
                val signingInput = "${parts[0]}.${parts[1]}".toByteArray(Charsets.UTF_8)
                val signatureBytes = Base64.decode(parts[2], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

                val keyBytes = Base64.decode(AppConfig.RS256_PUBLIC_KEY, Base64.DEFAULT)
                val pubKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
                val verifier = Signature.getInstance("SHA256withRSA")
                verifier.initVerify(pubKey)
                verifier.update(signingInput)
                if (!verifier.verify(signatureBytes)) {
                    return null
                }
            }

            parsePayloadJson(String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8))
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDemoPayload(jwt: String): LicenseInfo? {
        return try {
            val parts = jwt.split(".")
            if (parts.size < 2) return null
            val jsonStr = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)
            parsePayloadJson(jsonStr)?.copy(isDemoMode = true)
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePayloadJson(jsonStr: String): LicenseInfo? {
        val obj = Json.parseToJsonElement(jsonStr).jsonObject
        val statusStr = obj["status"]?.jsonPrimitive?.content ?: return null
        val hwId = obj["hardware_id"]?.jsonPrimitive?.content ?: cachedHardwareId
        val expSec = obj["exp"]?.jsonPrimitive?.longOrNull ?: 0L
        val expMs = if (expSec < 10_000_000_000L) expSec * 1000L else expSec

        val status = when (statusStr.uppercase()) {
            "TRIAL" -> LicenseStatus.TRIAL
            "ACTIVE" -> LicenseStatus.ACTIVE
            "LIFETIME_GIFT" -> LicenseStatus.LIFETIME_GIFT
            else -> LicenseStatus.EXPIRED
        }
        val days = TimeUnit.MILLISECONDS.toDays((expMs - System.currentTimeMillis()).coerceAtLeast(0L)).toInt()
        return LicenseInfo(
            status = status,
            expiresAtEpochMs = expMs,
            daysRemaining = days,
            hardwareId = hwId
        )
    }

    companion object {
        private const val KEY_JWT = "signed_jwt"
        private const val KEY_ANCHOR_WALL_MS = "anchor_wall_ms"
        private const val KEY_ANCHOR_ELAPSED_MS = "anchor_elapsed_ms"
        private const val KEY_DEMO_EXPIRES = "demo_expires_ms"
    }
}
