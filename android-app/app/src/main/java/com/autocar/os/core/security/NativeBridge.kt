package com.autocar.os.core.security

import android.content.Context

object NativeBridge {
    init {
        System.loadLibrary("autocar_native")
    }

    external fun getSqlCipherKey(): String

    external fun verifyAppIntegrity(context: Context): Boolean
}
