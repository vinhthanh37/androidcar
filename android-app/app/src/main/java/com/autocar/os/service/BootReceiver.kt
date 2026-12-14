package com.autocar.os.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.autocar.os.MainActivity
import com.autocar.os.data.local.MaintenancePreferences

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val prefs = MaintenancePreferences(context)
            if (prefs.isAutoLaunchOnBoot()) {
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                context.startActivity(launchIntent)
            }
        }
    }
}
