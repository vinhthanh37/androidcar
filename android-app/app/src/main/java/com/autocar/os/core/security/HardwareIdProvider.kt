package com.autocar.os.core.security

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest

object HardwareIdProvider {
    @SuppressLint("HardwareIds")
    fun getHardwareId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown_android_id"

        val raw = buildString {
            append(androidId)
            append("|")
            append(Build.BOARD)
            append("|")
            append(Build.BRAND)
            append("|")
            append(Build.DEVICE)
            append("|")
            append(Build.HARDWARE)
            append("|")
            append(Build.MANUFACTURER)
            append("|")
            append(Build.MODEL)
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32).uppercase()
    }
}
