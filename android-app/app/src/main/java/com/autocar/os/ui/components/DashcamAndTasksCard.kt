package com.autocar.os.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autocar.os.domain.model.MaintenanceState
import com.autocar.os.domain.model.TpmsTireData
import com.autocar.os.ui.theme.AutoCyan
import com.autocar.os.ui.theme.AutoGreen
import com.autocar.os.ui.theme.AutoOrange
import com.autocar.os.ui.theme.AutoRed
import com.autocar.os.ui.theme.AutoTextSecondary

@Composable
fun DashcamAndTasksCard(
    showDashcam: Boolean,
    dashcamName: String?,
    dashcamResolution: String,
    tires: List<TpmsTireData>,
    maintenance: MaintenanceState,
    volumeFraction: Float,
    brightnessFraction: Float,
    onToggleDashcam: (Boolean) -> Unit,
    onToggleResolution: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onMarkMaintenanceDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Box(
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
        if (showDashcam) {
            // USB UVC Dashcam Stream Card (480p / 720p) - isolated from OEM 360 camera
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0D131D), Color(0xFF05080D))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "USB Dashcam",
                        tint = if (dashcamName != null) AutoGreen else AutoCyan,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = dashcamName ?: "Camera hành trình USB ($dashcamResolution)",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (dashcamName != null) "Đang ghi hình • $dashcamResolution"
                        else "Chờ kết nối cổng USB (UVCCamera)",
                        color = AutoTextSecondary,
                        fontSize = 11.sp
                    )
                }

                // Resolution chip top-right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { onToggleResolution() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = dashcamResolution,
                        color = AutoCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Floating translucent Back button -> collapses dashcam to Quick Controls + 3D Car TPMS
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { onToggleDashcam(false) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Back",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            // Quick Controls (Volume & Brightness) + Top-down 3D Car TPMS + Maintenance line
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header with button to re-open USB Dashcam
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Điều khiển & TPMS",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AutoCyan.copy(alpha = 0.16f))
                            .clickable { onToggleDashcam(true) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = AutoCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Cam USB",
                                color = AutoCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Quick Sliders: Volume & Brightness
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Âm lượng",
                            tint = AutoCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Slider(
                            value = volumeFraction,
                            onValueChange = onVolumeChange,
                            modifier = Modifier.height(24.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = AutoCyan,
                                activeTrackColor = AutoCyan
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Brightness6,
                            contentDescription = "Độ sáng",
                            tint = AutoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Slider(
                            value = brightnessFraction,
                            onValueChange = onBrightnessChange,
                            modifier = Modifier.height(24.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = AutoOrange,
                                activeTrackColor = AutoOrange
                            )
                        )
                    }
                }

                // Top-down 3D Car Model + 4 TPMS Readouts
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    TopDownCarTpmsCanvas(
                        tires = tires,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxSize()
                    )

                    val fl = tires.find { it.position == "FL" }
                    val fr = tires.find { it.position == "FR" }
                    val rl = tires.find { it.position == "RL" }
                    val rr = tires.find { it.position == "RR" }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TireBadge(fl)
                            TireBadge(fr)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TireBadge(rl)
                            TireBadge(rr)
                        }
                    }
                }

                // Single-line Maintenance Reminder Status (only shown when enabled)
                if (maintenance.isEnabled) {
                    val isUrgent = maintenance.isDueSoon
                    val textColor = when {
                        maintenance.daysRemaining <= 0 -> AutoRed
                        isUrgent -> AutoOrange
                        else -> AutoTextSecondary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isUrgent) textColor.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val noteSuffix = if (maintenance.note.isNotBlank()) " (${maintenance.note})" else ""
                            val msg = if (maintenance.daysRemaining <= 0) {
                                "Đến hạn bảo dưỡng hôm nay!$noteSuffix"
                            } else {
                                "Bảo dưỡng: còn ${maintenance.daysRemaining} ngày$noteSuffix"
                            }
                            Text(
                                text = msg,
                                color = textColor,
                                fontSize = 11.sp,
                                fontWeight = if (isUrgent) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isUrgent) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = onMarkMaintenanceDone,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AutoGreen,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier.height(26.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 8.dp,
                                    vertical = 0.dp
                                )
                            ) {
                                Text(
                                    text = "Đã bảo dưỡng",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TireBadge(tire: TpmsTireData?) {
    if (tire == null) return
    val color = if (tire.isWarning) AutoRed else AutoGreen
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${"%.1f".format(tire.pressurePsi)} PSI",
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${tire.tempCelsius}°C",
            color = AutoTextSecondary,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun TopDownCarTpmsCanvas(
    tires: List<TpmsTireData>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val carW = size.width * 0.28f
        val carH = size.height * 0.80f
        val left = (size.width - carW) / 2f
        val top = (size.height - carH) / 2f + 2f

        // 3D underbody drop shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(left + 4f, top + 6f),
            size = Size(carW, carH),
            cornerRadius = CornerRadius(26f, 26f)
        )

        // Headlight 3D glow cones
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(left + carW * 0.20f, top),
                radius = carW * 0.35f
            ),
            radius = carW * 0.35f,
            center = Offset(left + carW * 0.20f, top)
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(left + carW * 0.80f, top),
                radius = carW * 0.35f
            ),
            radius = carW * 0.35f,
            center = Offset(left + carW * 0.80f, top)
        )

        // 4 Wheels with TPMS warning highlight
        val wheelW = carW * 0.14f
        val wheelH = carH * 0.17f
        val flWarn = tires.find { it.position == "FL" }?.isWarning == true
        val frWarn = tires.find { it.position == "FR" }?.isWarning == true
        val rlWarn = tires.find { it.position == "RL" }?.isWarning == true
        val rrWarn = tires.find { it.position == "RR" }?.isWarning == true

        val wheelPositions = listOf(
            Triple(left - wheelW * 0.45f, top + carH * 0.16f, flWarn),
            Triple(left + carW - wheelW * 0.55f, top + carH * 0.16f, frWarn),
            Triple(left - wheelW * 0.45f, top + carH * 0.67f, rlWarn),
            Triple(left + carW - wheelW * 0.55f, top + carH * 0.67f, rrWarn)
        )
        wheelPositions.forEach { (wx, wy, warn) ->
            drawRoundRect(
                color = if (warn) AutoRed else Color(0xFF1F2937),
                topLeft = Offset(wx, wy),
                size = Size(wheelW, wheelH),
                cornerRadius = CornerRadius(6f, 6f)
            )
            if (warn) {
                drawRoundRect(
                    color = AutoRed.copy(alpha = 0.5f),
                    topLeft = Offset(wx - 2f, wy - 2f),
                    size = Size(wheelW + 4f, wheelH + 4f),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 2f)
                )
            }
        }

        // Side mirrors
        drawRoundRect(
            color = Color(0xFF334155),
            topLeft = Offset(left - carW * 0.10f, top + carH * 0.28f),
            size = Size(carW * 0.12f, carH * 0.06f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = Color(0xFF334155),
            topLeft = Offset(left + carW * 0.98f, top + carH * 0.28f),
            size = Size(carW * 0.12f, carH * 0.06f),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // 3D metallic car body
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF1A2434), Color(0xFF364863), Color(0xFF1A2434))
            ),
            topLeft = Offset(left, top),
            size = Size(carW, carH),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(accentColor.copy(alpha = 0.85f), Color.White.copy(alpha = 0.25f), accentColor.copy(alpha = 0.3f))
            ),
            topLeft = Offset(left, top),
            size = Size(carW, carH),
            cornerRadius = CornerRadius(24f, 24f),
            style = Stroke(width = 2.5f)
        )
        // Windshield
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF0A0D12), Color(0xFF1E293B))),
            topLeft = Offset(left + carW * 0.14f, top + carH * 0.20f),
            size = Size(carW * 0.72f, carH * 0.22f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        // Panoramic 3D roof highlight
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
            topLeft = Offset(left + carW * 0.18f, top + carH * 0.44f),
            size = Size(carW * 0.64f, carH * 0.21f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Rear window
        drawRoundRect(
            color = Color(0xFF0A0D12),
            topLeft = Offset(left + carW * 0.18f, top + carH * 0.68f),
            size = Size(carW * 0.64f, carH * 0.14f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Rear taillights
        drawRoundRect(
            color = AutoRed.copy(alpha = 0.85f),
            topLeft = Offset(left + carW * 0.10f, top + carH * 0.93f),
            size = Size(carW * 0.24f, carH * 0.03f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = AutoRed.copy(alpha = 0.85f),
            topLeft = Offset(left + carW * 0.66f, top + carH * 0.93f),
            size = Size(carW * 0.24f, carH * 0.03f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}
