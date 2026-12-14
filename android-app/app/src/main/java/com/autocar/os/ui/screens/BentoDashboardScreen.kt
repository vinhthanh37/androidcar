package com.autocar.os.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autocar.os.domain.model.DashboardThemeStyle
import com.autocar.os.domain.model.DockDestination
import com.autocar.os.domain.model.DockSide
import com.autocar.os.domain.model.EntertainmentTab
import com.autocar.os.domain.model.LicenseInfo
import com.autocar.os.domain.model.LicenseStatus
import com.autocar.os.domain.model.MaintenanceState
import com.autocar.os.domain.model.NavigationStep
import com.autocar.os.domain.model.TpmsTireData
import com.autocar.os.domain.model.TrafficAlert
import com.autocar.os.domain.model.TrafficViolation
import com.autocar.os.domain.model.VoiceUiState
import com.autocar.os.domain.model.WeatherInfo
import com.autocar.os.domain.model.YouTubeAdBlockRules
import com.autocar.os.ui.components.AdFreeYouTubeWebView
import com.autocar.os.ui.components.DashcamAndTasksCard
import com.autocar.os.ui.components.MapLibreNavigationView
import com.autocar.os.ui.theme.AutoBlack
import com.autocar.os.ui.theme.AutoCyan
import com.autocar.os.ui.theme.AutoGreen
import com.autocar.os.ui.theme.AutoOrange
import com.autocar.os.ui.theme.AutoRed
import com.autocar.os.ui.theme.AutoTextSecondary
import kotlinx.coroutines.delay

private enum class ExpandedPanel {
    NONE,
    MAP,
    ENTERTAINMENT
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BentoDashboardScreen(
    destination: DockDestination,
    clockText: String,
    isNightMode: Boolean,
    dashboardTheme: DashboardThemeStyle,
    dockSide: DockSide,
    licenseInfo: LicenseInfo,
    lat: Double,
    lon: Double,
    bearing: Float,
    speedKmh: Int,
    speedLimit: Int,
    activeAlert: TrafficAlert?,
    navStep: NavigationStep,
    weather: WeatherInfo,
    entertainmentTab: EntertainmentTab,
    adBlockRules: YouTubeAdBlockRules,
    isBtPlaying: Boolean,
    btTrackTitle: String,
    btArtistName: String,
    showDashcam: Boolean,
    dashcamName: String?,
    dashcamResolution: String,
    tires: List<TpmsTireData>,
    maintenance: MaintenanceState,
    volumeFraction: Float,
    brightnessFraction: Float,
    pendingViolations: List<TrafficViolation>,
    voiceState: VoiceUiState,
    voiceTranscript: String,
    aiReplyText: String?,
    onVoiceClick: () -> Unit,
    onCancelVoice: () -> Unit,
    onDismissViolationAlert: () -> Unit,
    onNavigate: (DockDestination) -> Unit,
    onOpenDialer: () -> Unit,
    onToggleNightMode: () -> Unit,
    onMinimizeToOverlay: () -> Unit,
    onReportCamera: () -> Unit,
    onSelectEntertainmentTab: (EntertainmentTab) -> Unit,
    onBtPlayPause: () -> Unit,
    onBtNext: () -> Unit,
    onBtPrev: () -> Unit,
    onToggleDashcam: (Boolean) -> Unit,
    onToggleDashcamRes: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onMarkMaintenanceDone: () -> Unit
) {
    var expandedPanel by remember { mutableStateOf(ExpandedPanel.NONE) }
    var interactionNonce by remember { mutableLongStateOf(0L) }
    val isImeVisible = WindowInsets.isImeVisible

    LaunchedEffect(expandedPanel, interactionNonce, isImeVisible) {
        if (expandedPanel != ExpandedPanel.NONE && !isImeVisible) {
            delay(8_000L)
            expandedPanel = ExpandedPanel.NONE
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val accentColor = MaterialTheme.colorScheme.primary
        if (isNightMode) {
            Backdrop3DCanvas(
                themeStyle = dashboardTheme,
                accentColor = accentColor,
                modifier = Modifier.fillMaxSize()
            )
        }
        val isLandscape = maxWidth >= maxHeight

        if (isLandscape) {
            // Automotive Bento Grid (supports 21:9, 16:9, etc.):
            // 7% Vertical Dock (Left or Right) | 93% Main Bento Area
            Row(modifier = Modifier.fillMaxSize()) {
                val renderDock: @Composable () -> Unit = {
                    VerticalDock(
                        destination = destination,
                        clockText = clockText,
                        isNightMode = isNightMode,
                        licenseInfo = licenseInfo,
                        voiceState = voiceState,
                        onNavigate = { dest ->
                            if (dest == DockDestination.HOME) {
                                expandedPanel = ExpandedPanel.NONE
                            }
                            onNavigate(dest)
                        },
                        onVoiceClick = onVoiceClick,
                        onOpenDialer = onOpenDialer,
                        onToggleNightMode = onToggleNightMode,
                        onMinimizeToOverlay = onMinimizeToOverlay,
                        modifier = Modifier
                            .weight(0.07f)
                            .fillMaxHeight()
                    )
                }

                if (dockSide == DockSide.LEFT) {
                    renderDock()
                }

                Box(
                    modifier = Modifier
                        .weight(0.93f)
                        .fillMaxHeight()
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (expandedPanel != ExpandedPanel.ENTERTAINMENT) {
                            // Center-Left Map Block (~55% of total -> ~59% of remaining 93%, or 100% when expanded)
                            MapBentoCard(
                                lat = lat,
                                lon = lon,
                                bearing = bearing,
                                isNightMode = isNightMode,
                                speedKmh = speedKmh,
                                speedLimit = speedLimit,
                                activeAlert = activeAlert,
                                navStep = navStep,
                                weather = weather,
                                onReportCamera = onReportCamera,
                                modifier = Modifier
                                    .weight(if (expandedPanel == ExpandedPanel.MAP) 1f else 0.59f)
                                    .fillMaxHeight()
                                    .observeInitialTouch {
                                        if (expandedPanel == ExpandedPanel.NONE) {
                                            expandedPanel = ExpandedPanel.MAP
                                        }
                                        interactionNonce++
                                    }
                            )
                        }

                        if (expandedPanel != ExpandedPanel.MAP) {
                            // Right Column (~38% of total -> ~41% of remaining 93%, or 100% when Entertainment expanded)
                            Column(
                                modifier = Modifier
                                    .weight(if (expandedPanel == ExpandedPanel.ENTERTAINMENT) 1f else 0.41f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EntertainmentCard(
                                    selectedTab = entertainmentTab,
                                    adBlockRules = adBlockRules,
                                    isBtPlaying = isBtPlaying,
                                    btTrackTitle = btTrackTitle,
                                    btArtistName = btArtistName,
                                    onSelectTab = onSelectEntertainmentTab,
                                    onBtPlayPause = onBtPlayPause,
                                    onBtNext = onBtNext,
                                    onBtPrev = onBtPrev,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .observeInitialTouch {
                                            if (expandedPanel == ExpandedPanel.NONE) {
                                                expandedPanel = ExpandedPanel.ENTERTAINMENT
                                            }
                                            interactionNonce++
                                        }
                                )

                                if (expandedPanel == ExpandedPanel.NONE) {
                                    DashcamAndTasksCard(
                                        showDashcam = showDashcam,
                                        dashcamName = dashcamName,
                                        dashcamResolution = dashcamResolution,
                                        tires = tires,
                                        maintenance = maintenance,
                                        volumeFraction = volumeFraction,
                                        brightnessFraction = brightnessFraction,
                                        onToggleDashcam = onToggleDashcam,
                                        onToggleResolution = onToggleDashcamRes,
                                        onVolumeChange = onVolumeChange,
                                        onBrightnessChange = onBrightnessChange,
                                        onMarkMaintenanceDone = onMarkMaintenanceDone,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (expandedPanel != ExpandedPanel.NONE) {
                        CollapseNowPill(
                            onClick = { expandedPanel = ExpandedPanel.NONE },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                        )
                    }
                }

                if (dockSide == DockSide.RIGHT) {
                    renderDock()
                }
            }
        } else {
            // Portrait / Square fallback
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.92f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (expandedPanel != ExpandedPanel.ENTERTAINMENT) {
                            MapBentoCard(
                                lat = lat,
                                lon = lon,
                                bearing = bearing,
                                isNightMode = isNightMode,
                                speedKmh = speedKmh,
                                speedLimit = speedLimit,
                                activeAlert = activeAlert,
                                navStep = navStep,
                                weather = weather,
                                onReportCamera = onReportCamera,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(if (expandedPanel == ExpandedPanel.MAP) 1f else 0.48f)
                                    .observeInitialTouch {
                                        if (expandedPanel == ExpandedPanel.NONE) {
                                            expandedPanel = ExpandedPanel.MAP
                                        }
                                        interactionNonce++
                                    }
                            )
                        }
                        if (expandedPanel != ExpandedPanel.MAP) {
                            EntertainmentCard(
                                selectedTab = entertainmentTab,
                                adBlockRules = adBlockRules,
                                isBtPlaying = isBtPlaying,
                                btTrackTitle = btTrackTitle,
                                btArtistName = btArtistName,
                                onSelectTab = onSelectEntertainmentTab,
                                onBtPlayPause = onBtPlayPause,
                                onBtNext = onBtNext,
                                onBtPrev = onBtPrev,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(if (expandedPanel == ExpandedPanel.ENTERTAINMENT) 1f else 0.28f)
                                    .observeInitialTouch {
                                        if (expandedPanel == ExpandedPanel.NONE) {
                                            expandedPanel = ExpandedPanel.ENTERTAINMENT
                                        }
                                        interactionNonce++
                                    }
                            )
                        }
                        if (expandedPanel == ExpandedPanel.NONE) {
                            DashcamAndTasksCard(
                                showDashcam = showDashcam,
                                dashcamName = dashcamName,
                                dashcamResolution = dashcamResolution,
                                tires = tires,
                                maintenance = maintenance,
                                volumeFraction = volumeFraction,
                                brightnessFraction = brightnessFraction,
                                onToggleDashcam = onToggleDashcam,
                                onToggleResolution = onToggleDashcamRes,
                                onVolumeChange = onVolumeChange,
                                onBrightnessChange = onBrightnessChange,
                                onMarkMaintenanceDone = onMarkMaintenanceDone,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.24f)
                            )
                        }
                    }

                    if (expandedPanel != ExpandedPanel.NONE) {
                        CollapseNowPill(
                            onClick = { expandedPanel = ExpandedPanel.NONE },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.08f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AutoBlack),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockIconButton(Icons.Default.Home, "Trang chủ", destination == DockDestination.HOME) {
                        expandedPanel = ExpandedPanel.NONE
                        onNavigate(DockDestination.HOME)
                    }
                    DockIconButton(Icons.Default.Apps, "Ứng dụng", destination == DockDestination.APPS) {
                        onNavigate(DockDestination.APPS)
                    }
                    DockIconButton(
                        icon = Icons.Default.Mic,
                        contentDescription = "Trợ lý giọng nói",
                        selected = voiceState != VoiceUiState.IDLE,
                        onClick = onVoiceClick
                    )
                    DockIconButton(Icons.Default.Phone, "Điện thoại", false, onOpenDialer)
                    DockIconButton(Icons.Default.Settings, "Cài đặt", destination == DockDestination.SETTINGS) {
                        onNavigate(DockDestination.SETTINGS)
                    }
                    DockIconButton(Icons.Default.CloseFullscreen, "Thu nhỏ", false, onMinimizeToOverlay)
                }
            }
        }

        // Voice Assistant live status overlay pill
        if (voiceState != VoiceUiState.IDLE) {
            VoiceStatusPill(
                voiceState = voiceState,
                transcript = voiceTranscript,
                replyText = aiReplyText,
                onCancel = onCancelVoice,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )
        }

        // Single-time prominent Violation Alert Banner/Dialog on Home Screen
        if (pendingViolations.isNotEmpty()) {
            val first = pendingViolations.first()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF1A1215))
                        .border(2.dp, AutoRed, RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = AutoRed,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "CẢNH BÁO PHẠT NGUỘI (${pendingViolations.size} LỖI MỚI)",
                            color = AutoRed,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Biển số: ${first.licensePlate} • ${first.violationTime}",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Lỗi: ${first.behavior}",
                        color = AutoOrange,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Địa điểm: ${first.location}",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp
                    )
                    if (first.detectionUnit.isNotBlank()) {
                        Text(
                            text = "Đơn vị phát hiện: ${first.detectionUnit}",
                            color = AutoTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onDismissViolationAlert,
                        colors = ButtonDefaults.buttonColors(containerColor = AutoRed, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text("Đã xem (Đóng)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalDock(
    destination: DockDestination,
    clockText: String,
    isNightMode: Boolean,
    licenseInfo: LicenseInfo,
    voiceState: VoiceUiState,
    onNavigate: (DockDestination) -> Unit,
    onVoiceClick: () -> Unit,
    onOpenDialer: () -> Unit,
    onToggleNightMode: () -> Unit,
    onMinimizeToOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(AutoBlack)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top half: compact automotive dock icons (Home, Apps, Mic, Phone, Settings, Minimize)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DockIconButton(Icons.Default.Home, "Trang chủ", destination == DockDestination.HOME) {
                onNavigate(DockDestination.HOME)
            }
            DockIconButton(Icons.Default.Apps, "Ứng dụng", destination == DockDestination.APPS) {
                onNavigate(DockDestination.APPS)
            }
            DockIconButton(
                icon = Icons.Default.Mic,
                contentDescription = "Trợ lý giọng nói",
                selected = voiceState != VoiceUiState.IDLE,
                onClick = onVoiceClick
            )
            DockIconButton(Icons.Default.Phone, "Điện thoại", false, onOpenDialer)
            DockIconButton(Icons.Default.Settings, "Cài đặt", destination == DockDestination.SETTINGS) {
                onNavigate(DockDestination.SETTINGS)
            }
            DockIconButton(Icons.Default.CloseFullscreen, "Thu nhỏ", false, onMinimizeToOverlay)
        }

        // Bottom half: Connectivity, Clock, Day/Night toggle, License status
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.SignalCellularAlt, null, tint = AutoGreen, modifier = Modifier.size(13.dp))
                Icon(Icons.Default.Wifi, null, tint = AutoCyan, modifier = Modifier.size(13.dp))
                Icon(Icons.Default.Bluetooth, null, tint = AutoCyan, modifier = Modifier.size(13.dp))
            }

            Text(
                text = clockText,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            IconButton(
                onClick = onToggleNightMode,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isNightMode) Icons.Default.Brightness4 else Icons.Default.Brightness7,
                    contentDescription = "Ngày/Đêm",
                    tint = AutoOrange,
                    modifier = Modifier.size(20.dp)
                )
            }

            val licColor = when (licenseInfo.status) {
                LicenseStatus.ACTIVE, LicenseStatus.LIFETIME_GIFT -> AutoGreen
                LicenseStatus.TRIAL -> AutoCyan
                LicenseStatus.EXPIRED -> AutoRed
            }
            val licText = when (licenseInfo.status) {
                LicenseStatus.LIFETIME_GIFT -> "VIP"
                LicenseStatus.ACTIVE -> "${licenseInfo.daysRemaining}d"
                LicenseStatus.TRIAL -> "Dùng thử"
                LicenseStatus.EXPIRED -> "Hết hạn"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(licColor.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = licText,
                    color = licColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) AutoCyan.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) AutoCyan else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun MapBentoCard(
    lat: Double,
    lon: Double,
    bearing: Float,
    isNightMode: Boolean,
    speedKmh: Int,
    speedLimit: Int,
    activeAlert: TrafficAlert?,
    navStep: NavigationStep,
    weather: WeatherInfo,
    onReportCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .shadow(12.dp, RoundedCornerShape(24.dp), ambientColor = accentColor, spotColor = accentColor)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    listOf(
                        accentColor.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.14f),
                        Color.Black.copy(alpha = 0.5f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        MapLibreNavigationView(
            lat = lat,
            lon = lon,
            bearing = bearing,
            isNightMode = isNightMode,
            modifier = Modifier.fillMaxSize()
        )

        // Top-left: Turn-by-turn navigation card
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xD90A0D12))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Navigation,
                contentDescription = null,
                tint = AutoCyan,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = navStep.distanceText,
                    color = AutoCyan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = navStep.roadName,
                    color = Color.White,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Top-right: Report Camera button & Weather pill
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD90A0D12))
                    .clickable(onClick = onReportCamera)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AddAlert,
                    contentDescription = "Báo camera",
                    tint = AutoOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "+Camera",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD90A0D12))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = null,
                    tint = AutoOrange,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (weather.city.isNotBlank()) {
                        "${weather.city} • ${weather.tempCelsius}°C"
                    } else {
                        "${weather.tempCelsius}°C"
                    },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Bottom-left: Large GPS Speedometer & Speed Limit Sign
        val isAlertRed = speedKmh > speedLimit || (activeAlert?.isOverspeed == true)
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xE00A0D12))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = speedKmh.toString(),
                    color = if (isAlertRed) AutoRed else Color.White,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "km/h",
                    color = AutoTextSecondary,
                    fontSize = 11.sp
                )
            }

            // Traffic Speed Limit Sign
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(6.dp, AutoRed, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = speedLimit.toString(),
                    color = Color.Black,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (activeAlert != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(AutoRed.copy(alpha = 0.9f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Camera ${activeAlert.distanceMeters.toInt()}m",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun EntertainmentCard(
    selectedTab: EntertainmentTab,
    adBlockRules: YouTubeAdBlockRules,
    isBtPlaying: Boolean,
    btTrackTitle: String,
    btArtistName: String,
    onSelectTab: (EntertainmentTab) -> Unit,
    onBtPlayPause: () -> Unit,
    onBtNext: () -> Unit,
    onBtPrev: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = accentColor, spotColor = accentColor)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    listOf(
                        accentColor.copy(alpha = 0.50f),
                        Color.White.copy(alpha = 0.12f),
                        Color.Black.copy(alpha = 0.5f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        // Tab Switcher Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.25f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EntertainmentChip(
                label = "YouTube",
                icon = Icons.Default.PlayCircle,
                selected = selectedTab == EntertainmentTab.YOUTUBE,
                onClick = { onSelectTab(EntertainmentTab.YOUTUBE) },
                modifier = Modifier.weight(1f)
            )
            EntertainmentChip(
                label = "Nhạc Bluetooth",
                icon = Icons.Default.MusicNote,
                selected = selectedTab == EntertainmentTab.BLUETOOTH_MUSIC,
                onClick = { onSelectTab(EntertainmentTab.BLUETOOTH_MUSIC) },
                modifier = Modifier.weight(1f)
            )
        }

        // Content
        Box(modifier = Modifier.fillMaxSize()) {
            if (selectedTab == EntertainmentTab.YOUTUBE) {
                AdFreeYouTubeWebView(
                    rules = adBlockRules,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = btTrackTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = btArtistName,
                        color = AutoTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBtPrev) {
                            Icon(Icons.Default.SkipPrevious, "Trước", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(AutoCyan)
                                .clickable(onClick = onBtPlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBtPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Phát/Dừng",
                                tint = Color.Black,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(onClick = onBtNext) {
                            Icon(Icons.Default.SkipNext, "Tiếp", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntertainmentChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AutoCyan.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) AutoCyan else AutoTextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) AutoCyan else AutoTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun CollapseNowPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xE60A0D12))
            .border(1.dp, AutoCyan.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CloseFullscreen,
            contentDescription = "Thu gọn ngay",
            tint = AutoCyan,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Thu gọn ngay",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun VoiceStatusPill(
    voiceState: VoiceUiState,
    transcript: String,
    replyText: String?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (voiceState) {
        VoiceUiState.LISTENING -> AutoRed
        VoiceUiState.THINKING -> AutoCyan
        VoiceUiState.SPEAKING -> AutoGreen
        VoiceUiState.IDLE -> AutoCyan
    }
    val statusText = when (voiceState) {
        VoiceUiState.LISTENING -> if (transcript.isNotBlank()) "Đang nghe: \"$transcript\"" else "Đang nghe lệnh tiếng Việt..."
        VoiceUiState.THINKING -> if (transcript.isNotBlank()) "AI đang xử lý: \"$transcript\"" else "AI đang xử lý..."
        VoiceUiState.SPEAKING -> replyText?.takeIf { it.isNotBlank() } ?: "Đang phản hồi..."
        VoiceUiState.IDLE -> ""
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xF00A0D12))
            .border(1.5.dp, accent, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = statusText,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(340.dp)
        )
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Đóng",
            tint = AutoTextSecondary,
            modifier = Modifier
                .size(18.dp)
                .clickable(onClick = onCancel)
        )
    }
}

private fun Modifier.observeInitialTouch(
    onTouch: () -> Unit
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        var lastNotifyMs = 0L
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press) {
                lastNotifyMs = System.currentTimeMillis()
                onTouch()
            } else if (event.type == PointerEventType.Move) {
                val now = System.currentTimeMillis()
                if (now - lastNotifyMs > 300L) {
                    lastNotifyMs = now
                    onTouch()
                }
            }
        }
    }
}

@Composable
private fun Backdrop3DCanvas(
    themeStyle: DashboardThemeStyle,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        when (themeStyle) {
            DashboardThemeStyle.CARBON_3D -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF161E2C), Color(0xFF06080D)),
                        center = Offset(w * 0.35f, h * 0.25f),
                        radius = w * 0.9f
                    )
                )
                val step = 28f
                var x = -h
                while (x < w + h) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.03f),
                        start = Offset(x, 0f),
                        end = Offset(x + h, h),
                        strokeWidth = 2f
                    )
                    x += step
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.1f),
                        radius = w * 0.45f
                    ),
                    radius = w * 0.45f,
                    center = Offset(w * 0.15f, h * 0.1f)
                )
            }
            DashboardThemeStyle.COCKPIT_HORIZON -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF04070E), Color(0xFF0D1628), Color(0xFF050810))
                    )
                )
                val horizonY = h * 0.56f
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, accentColor.copy(alpha = 0.55f), Color.Transparent)
                    ),
                    start = Offset(0f, horizonY),
                    end = Offset(w, horizonY),
                    strokeWidth = 3f
                )
                // 3D perspective floor lines
                val vp = Offset(w * 0.5f, horizonY)
                for (i in -8..8) {
                    val endX = w * 0.5f + i * (w * 0.14f)
                    drawLine(
                        color = accentColor.copy(alpha = 0.10f),
                        start = vp,
                        end = Offset(endX, h),
                        strokeWidth = 1.5f
                    )
                }
                var rowY = horizonY + 18f
                var gap = 18f
                while (rowY < h) {
                    drawLine(
                        color = accentColor.copy(alpha = 0.08f),
                        start = Offset(0f, rowY),
                        end = Offset(w, rowY),
                        strokeWidth = 1f
                    )
                    rowY += gap
                    gap *= 1.35f
                }
            }
            DashboardThemeStyle.TITANIUM_3D -> {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF10151E), Color(0xFF1B2433), Color(0xFF090C12))
                    )
                )
                val sheen = Path().apply {
                    moveTo(w * 0.1f, 0f)
                    lineTo(w * 0.45f, 0f)
                    lineTo(w * 0.25f, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = sheen,
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.05f), Color.Transparent)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.8f),
                        radius = w * 0.5f
                    ),
                    radius = w * 0.5f,
                    center = Offset(w * 0.85f, h * 0.8f)
                )
            }
            DashboardThemeStyle.AURORA_GLASS -> {
                drawRect(Color(0xFF060911))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * 0.22f, h * 0.22f),
                        radius = w * 0.48f
                    ),
                    radius = w * 0.48f,
                    center = Offset(w * 0.22f, h * 0.22f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF7C3AED).copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(w * 0.80f, h * 0.72f),
                        radius = w * 0.50f
                    ),
                    radius = w * 0.50f,
                    center = Offset(w * 0.80f, h * 0.72f)
                )
            }
        }
    }
}
