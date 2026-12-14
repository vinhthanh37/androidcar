package com.autocar.os

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.autocar.os.domain.model.DockDestination
import com.autocar.os.domain.model.LicenseStatus
import com.autocar.os.service.FloatingSpeedOverlayService
import com.autocar.os.ui.MainViewModel
import com.autocar.os.ui.screens.AppDrawerScreen
import com.autocar.os.ui.screens.BentoDashboardScreen
import com.autocar.os.ui.screens.LicenseLockScreen
import com.autocar.os.ui.screens.SettingsScreen
import com.autocar.os.ui.theme.AutoCarTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val homeRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultLauncherState.value = isDefaultHomeApp()
    }

    private val isDefaultLauncherState = mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            viewModel.locationEngine.startTracking()
        }
        viewModel.bleTpmsScanner.startScan()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        requestRequiredPermissions()

        setContent {
            val isNightMode by viewModel.isNightMode.collectAsState()
            val dashboardTheme by viewModel.dashboardTheme.collectAsState()
            val accentPreset by viewModel.accentPreset.collectAsState()
            val dockSide by viewModel.dockSide.collectAsState()
            val destination by viewModel.destination.collectAsState()
            val licenseInfo by viewModel.licenseInfo.collectAsState()
            val clockText by viewModel.clockText.collectAsState()
            val lat by viewModel.currentLat.collectAsState()
            val lon by viewModel.currentLon.collectAsState()
            val bearing by viewModel.currentBearing.collectAsState()
            val speedKmh by viewModel.currentSpeedKmh.collectAsState()
            val speedLimit by viewModel.currentSpeedLimit.collectAsState()
            val activeAlert by viewModel.activeAlert.collectAsState()
            val navStep by viewModel.navStep.collectAsState()
            val weather by viewModel.weatherInfo.collectAsState()
            val entertainmentTab by viewModel.entertainmentTab.collectAsState()
            val adBlockRules by viewModel.adBlockRules.collectAsState()
            val isBtPlaying by viewModel.btMediaController.isPlaying.collectAsState()
            val btTrackTitle by viewModel.btMediaController.trackTitle.collectAsState()
            val btArtistName by viewModel.btMediaController.artistName.collectAsState()
            val showDashcam by viewModel.showDashcam.collectAsState()
            val dashcamName by viewModel.dashcamController.connectedCameraName.collectAsState()
            val dashcamRes by viewModel.dashcamController.resolution.collectAsState()
            val tires by viewModel.bleTpmsScanner.tires.collectAsState()
            val maintenance by viewModel.maintenanceState.collectAsState()
            val volumeFraction by viewModel.volumeFraction.collectAsState()
            val brightnessFraction by viewModel.brightnessFraction.collectAsState()
            val autoLaunchOnBoot by viewModel.autoLaunchOnBoot.collectAsState()
            val floatingOverlayEnabled by viewModel.floatingOverlayEnabled.collectAsState()
            val apps by viewModel.installedApps.collectAsState()
            val toastMessage by viewModel.toastMessage.collectAsState()
            val vietQrResponse by viewModel.vietQrResponse.collectAsState()
            val licensePlate by viewModel.licensePlate.collectAsState()
            val vehicleType by viewModel.vehicleType.collectAsState()
            val autoCheckViolation by viewModel.autoCheckViolation.collectAsState()
            val violationHistory by viewModel.violationHistory.collectAsState()
            val pendingViolationAlert by viewModel.pendingViolationAlert.collectAsState()
            val isCheckingViolations by viewModel.isCheckingViolations.collectAsState()
            val voiceState by viewModel.voiceState.collectAsState()
            val voiceTranscript by viewModel.voiceTranscript.collectAsState()
            val aiReplyText by viewModel.aiReplyText.collectAsState()
            var showLauncherPrompt by remember {
                mutableStateOf(!viewModel.hasShownLauncherPrompt() && !isDefaultHomeApp())
            }
            val isDefaultLauncher by isDefaultLauncherState

            LaunchedEffect(toastMessage) {
                toastMessage?.let { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    viewModel.clearToast()
                }
            }

            LaunchedEffect(brightnessFraction) {
                val lp = window.attributes
                lp.screenBrightness = brightnessFraction
                window.attributes = lp
            }

            AutoCarTheme(darkTheme = isNightMode, accentColor = Color(accentPreset.argb)) {
                if (licenseInfo.status == LicenseStatus.EXPIRED && destination != DockDestination.APPS) {
                    LicenseLockScreen(
                        hardwareId = licenseInfo.hardwareId,
                        vietQrResponse = vietQrResponse,
                        onCreateVietQr = viewModel::createVietQr,
                        onRedeemGiftCode = viewModel::redeemGiftCode,
                        onOpenOriginalCarApps = { viewModel.navigateTo(DockDestination.APPS) }
                    )
                } else {
                    when (destination) {
                        DockDestination.HOME -> BentoDashboardScreen(
                            destination = destination,
                            clockText = clockText,
                            isNightMode = isNightMode,
                            dashboardTheme = dashboardTheme,
                            dockSide = dockSide,
                            licenseInfo = licenseInfo,
                            lat = lat,
                            lon = lon,
                            bearing = bearing,
                            speedKmh = speedKmh,
                            speedLimit = speedLimit,
                            activeAlert = activeAlert,
                            navStep = navStep,
                            weather = weather,
                            entertainmentTab = entertainmentTab,
                            adBlockRules = adBlockRules,
                            isBtPlaying = isBtPlaying,
                            btTrackTitle = btTrackTitle,
                            btArtistName = btArtistName,
                            showDashcam = showDashcam,
                            dashcamName = dashcamName,
                            dashcamResolution = dashcamRes.label,
                            tires = tires,
                            maintenance = maintenance,
                            volumeFraction = volumeFraction,
                            brightnessFraction = brightnessFraction,
                            pendingViolations = pendingViolationAlert,
                            voiceState = voiceState,
                            voiceTranscript = voiceTranscript,
                            aiReplyText = aiReplyText,
                            onVoiceClick = ::triggerVoiceAssistant,
                            onCancelVoice = viewModel::cancelVoiceAssistant,
                            onDismissViolationAlert = { viewModel.acknowledgeViolationAlert(dismissBanner = true) },
                            onNavigate = viewModel::navigateTo,
                            onOpenDialer = viewModel.btMediaController::openHandsFreeDialer,
                            onToggleNightMode = viewModel::toggleNightMode,
                            onMinimizeToOverlay = ::minimizeToOverlay,
                            onReportCamera = viewModel::reportNewCamera,
                            onSelectEntertainmentTab = viewModel::selectEntertainmentTab,
                            onBtPlayPause = viewModel.btMediaController::togglePlayPause,
                            onBtNext = viewModel.btMediaController::nextTrack,
                            onBtPrev = viewModel.btMediaController::previousTrack,
                            onToggleDashcam = viewModel::toggleDashcam,
                            onToggleDashcamRes = viewModel.dashcamController::toggleResolution,
                            onVolumeChange = viewModel::setVolumeFraction,
                            onBrightnessChange = viewModel::setBrightnessFraction,
                            onMarkMaintenanceDone = viewModel::markMaintenanceDone
                        )

                        DockDestination.APPS -> AppDrawerScreen(
                            apps = apps,
                            onLaunchApp = viewModel::launchApp,
                            onBack = { viewModel.navigateTo(DockDestination.HOME) }
                        )

                        DockDestination.SETTINGS -> SettingsScreen(
                            autoLaunchOnBoot = autoLaunchOnBoot,
                            floatingOverlayEnabled = floatingOverlayEnabled,
                            canDrawOverlays = viewModel.canDrawOverlays(),
                            dashboardTheme = dashboardTheme,
                            accentPreset = accentPreset,
                            dockSide = dockSide,
                            isDefaultLauncher = isDefaultLauncher,
                            maintenance = maintenance,
                            licenseInfo = licenseInfo,
                            licensePlate = licensePlate,
                            vehicleType = vehicleType,
                            autoCheckViolation = autoCheckViolation,
                            violationHistory = violationHistory,
                            isCheckingViolations = isCheckingViolations,
                            onBack = { viewModel.navigateTo(DockDestination.HOME) },
                            onToggleAutoLaunch = viewModel::setAutoLaunchOnBoot,
                            onToggleFloatingOverlay = viewModel::setFloatingOverlayEnabled,
                            onRequestOverlayPermission = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:$packageName")
                                )
                                startActivity(intent)
                            },
                            onSelectDashboardTheme = viewModel::setDashboardTheme,
                            onSelectAccentPreset = viewModel::setAccentPreset,
                            onSelectDockSide = viewModel::setDockSide,
                            onSetDefaultLauncher = ::openDefaultHomeChooser,
                            onToggleMaintenance = viewModel::setMaintenanceEnabled,
                            onScheduleMonths = viewModel::scheduleMaintenanceMonths,
                            onScheduleCustomDate = viewModel::scheduleMaintenanceCustom,
                            onMarkMaintenanceDone = viewModel::markMaintenanceDone,
                            onToggleAutoCheckViolation = viewModel::toggleAutoCheckViolation,
                            onSavePlateAndCheckNow = viewModel::savePlateAndCheckNow,
                            onCheckUpdate = viewModel::checkUpdateManual
                        )
                    }
                }

                if (showLauncherPrompt) {
                    AlertDialog(
                        onDismissRequest = {
                            viewModel.markLauncherPromptShown()
                            showLauncherPrompt = false
                        },
                        title = { Text("Đặt làm màn hình chính?") },
                        text = {
                            Text(
                                "Đặt AutoCar OS làm màn hình chính mặc định để mỗi lần khởi động xe ứng dụng sẽ tự động mở ngay. Bạn có thể thay đổi lại sau trong Cài đặt."
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    viewModel.markLauncherPromptShown()
                                    showLauncherPrompt = false
                                    openDefaultHomeChooser()
                                }
                            ) {
                                Text("Đồng ý")
                            }
                        },
                        dismissButton = {
                            OutlinedButton(
                                onClick = {
                                    viewModel.markLauncherPromptShown()
                                    showLauncherPrompt = false
                                }
                            ) {
                                Text("Bỏ qua")
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isDefaultLauncherState.value = isDefaultHomeApp()
        stopService(Intent(this, FloatingSpeedOverlayService::class.java))
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.locationEngine.startTracking()
        }
    }

    override fun onStop() {
        super.onStop()
        if (viewModel.floatingOverlayEnabled.value && Settings.canDrawOverlays(this)) {
            val svc = Intent(this, FloatingSpeedOverlayService::class.java)
            startForegroundService(svc)
        }
    }

    private fun enableImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_VOICE_COMMAND) {
            triggerVoiceAssistant()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOICE_ASSIST,
            KeyEvent.KEYCODE_ASSIST,
            KeyEvent.KEYCODE_SEARCH -> {
                triggerVoiceAssistant()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun isDefaultHomeApp(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == packageName
    }

    private fun openDefaultHomeChooser() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return
                }
            }
        }
        val homeSettings = Intent(Settings.ACTION_HOME_SETTINGS)
        runCatching { startActivity(homeSettings) }
            .onFailure {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    "Chọn màn hình chính mặc định"
                )
                runCatching { startActivity(chooser) }
            }
    }

    private fun minimizeToOverlay() {
        if (Settings.canDrawOverlays(this)) {
            startForegroundService(Intent(this, FloatingSpeedOverlayService::class.java))
            moveTaskToBack(true)
        } else {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    private fun triggerVoiceAssistant() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.startVoiceAssistant(onMinimizeRequested = ::minimizeToOverlay)
        } else {
            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            Toast.makeText(this, "Vui lòng cấp quyền Micro để ra lệnh giọng nói", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestRequiredPermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }
}
