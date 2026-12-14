package com.autocar.os.core.update

import android.app.DownloadManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.autocar.os.BuildConfig
import com.autocar.os.data.remote.SupabaseApiClient
import com.autocar.os.domain.model.RemoteVersionInfo
import java.io.File

class AutoUpdateManager(
    private val context: Context,
    private val apiClient: SupabaseApiClient
) {
    suspend fun checkForUpdate(): RemoteVersionInfo? {
        val remote = apiClient.fetchRemoteVersion() ?: return null
        return if (remote.versionCode > BuildConfig.VERSION_CODE) remote else null
    }

    fun downloadAndInstall(versionInfo: RemoteVersionInfo, onStatus: (String) -> Unit) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val fileName = "AutoCarOS-${versionInfo.versionName}.apk"
        val destFile = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
        if (destFile.exists()) destFile.delete()

        val request = DownloadManager.Request(Uri.parse(versionInfo.apkUrl))
            .setTitle("Đang tải AutoCar OS ${versionInfo.versionName}")
            .setDescription("Cập nhật hệ thống...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)

        val downloadId = dm.enqueue(request)
        onStatus("Đang tải bản cập nhật ${versionInfo.versionName}...")

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (id == downloadId) {
                    try {
                        context.unregisterReceiver(this)
                    } catch (_: Exception) {
                    }
                    if (destFile.exists()) {
                        onStatus("Đang cài đặt bản cập nhật...")
                        installApkViaPackageInstaller(destFile)
                    } else {
                        onStatus("Tải xuống thất bại.")
                    }
                }
            }
        }

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
    }

    private fun installApkViaPackageInstaller(apkFile: File) {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = packageInstaller.createSession(params)
        packageInstaller.openSession(sessionId).use { session ->
            session.openWrite("autocar_update", 0, apkFile.length()).use { out ->
                apkFile.inputStream().use { input ->
                    input.copyTo(out)
                }
                session.fsync(out)
            }
            val intent = Intent(context, context.javaClass)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pendingIntent = PendingIntent.getActivity(context, sessionId, intent, flags)
            session.commit(pendingIntent.intentSender)
        }
    }
}
