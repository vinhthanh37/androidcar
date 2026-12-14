package com.autocar.os

import android.app.Application
import com.autocar.os.core.security.NativeBridge
import org.maplibre.android.MapLibre

class AutoCarApplication : Application() {
    var isIntegrityValid: Boolean = true
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        isIntegrityValid = try {
            NativeBridge.verifyAppIntegrity(this)
        } catch (_: Throwable) {
            false
        }
    }
}
