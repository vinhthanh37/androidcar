package com.autocar.os.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autocar.os.BuildConfig
import com.autocar.os.domain.model.AccentColorPreset
import com.autocar.os.domain.model.DashboardThemeStyle
import com.autocar.os.domain.model.DockSide
import com.autocar.os.domain.model.LicenseInfo
import com.autocar.os.domain.model.MaintenanceState
import com.autocar.os.domain.model.TrafficViolation
import com.autocar.os.domain.model.VehicleType
import com.autocar.os.ui.theme.AutoCyan
import com.autocar.os.ui.theme.AutoGreen
import com.autocar.os.ui.theme.AutoOrange
import com.autocar.os.ui.theme.AutoRed
import com.autocar.os.ui.theme.AutoTextSecondary
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    autoLaunchOnBoot: Boolean,
    floatingOverlayEnabled: Boolean,
    canDrawOverlays: Boolean,
    dashboardTheme: DashboardThemeStyle,
    accentPreset: AccentColorPreset,
    dockSide: DockSide,
    isDefaultLauncher: Boolean,
    maintenance: MaintenanceState,
    licenseInfo: LicenseInfo,
    licensePlate: String,
    vehicleType: Int,
    autoCheckViolation: Boolean,
    violationHistory: List<TrafficViolation>,
    isCheckingViolations: Boolean,
    onBack: () -> Unit,
    onToggleAutoLaunch: (Boolean) -> Unit,
    onToggleFloatingOverlay: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onSelectDashboardTheme: (DashboardThemeStyle) -> Unit,
    onSelectAccentPreset: (AccentColorPreset) -> Unit,
    onSelectDockSide: (DockSide) -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onToggleMaintenance: (Boolean) -> Unit,
    onScheduleMonths: (Int, String) -> Unit,
    onScheduleCustomDate: (Long, String) -> Unit,
    onMarkMaintenanceDone: () -> Unit,
    onToggleAutoCheckViolation: (Boolean) -> Unit,
    onSavePlateAndCheckNow: (String, Int) -> Unit,
    onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    var noteInput by remember(maintenance.note) { mutableStateOf(maintenance.note) }
    var plateInput by remember(licensePlate) { mutableStateOf(licensePlate) }
    var selectedVehicleType by remember(vehicleType) { mutableIntStateOf(vehicleType) }
    var expandedViolationId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "Cài đặt hệ thống",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // System & Launcher Settings
        SettingsCard(title = "Khởi động & Bong bóng nổi") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tự khởi chạy khi nổ máy xe", fontWeight = FontWeight.SemiBold)
                    Text("Khởi chạy AutoCar OS khi màn hình xe boot xong", fontSize = 12.sp, color = AutoTextSecondary)
                }
                Switch(checked = autoLaunchOnBoot, onCheckedChange = onToggleAutoLaunch)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bong bóng tốc độ nổi", fontWeight = FontWeight.SemiBold)
                    Text("Hiển thị tốc độ GPS khi thu nhỏ ứng dụng", fontSize = 12.sp, color = AutoTextSecondary)
                }
                Switch(checked = floatingOverlayEnabled, onCheckedChange = onToggleFloatingOverlay)
            }

            if (!canDrawOverlays) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onRequestOverlayPermission) {
                    Text("Cấp quyền hiển thị trên ứng dụng khác")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Màn hình chính mặc định (Launcher)", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (isDefaultLauncher) "AutoCar OS đang là màn hình chính mặc định"
                        else "Chưa đặt làm màn hình chính khi khởi động xe",
                        fontSize = 12.sp,
                        color = if (isDefaultLauncher) AutoGreen else AutoTextSecondary
                    )
                }
                OutlinedButton(onClick = onSetDefaultLauncher) {
                    Text(if (isDefaultLauncher) "Thay đổi" else "Đặt ngay")
                }
            }
        }

        // 3D Theme & Layout Customization
        SettingsCard(title = "Tuỳ chỉnh giao diện 3D") {
            Text("Nền chiều sâu 3D", fontSize = 12.sp, color = AutoTextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardThemeStyle.entries.forEach { style ->
                    FilterChip(
                        selected = dashboardTheme == style,
                        onClick = { onSelectDashboardTheme(style) },
                        label = { Text(style.label, fontSize = 12.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Màu nhấn ánh sáng", fontSize = 12.sp, color = AutoTextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AccentColorPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = accentPreset == preset,
                        onClick = { onSelectAccentPreset(preset) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.argb))
                            )
                        },
                        label = { Text(preset.label, fontSize = 12.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Vị trí thanh Dock", fontSize = 12.sp, color = AutoTextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DockSide.entries.forEach { side ->
                    FilterChip(
                        selected = dockSide == side,
                        onClick = { onSelectDockSide(side) },
                        label = { Text(side.label, fontSize = 12.sp) }
                    )
                }
            }
        }

        // Maintenance Reminder (Disabled by default)
        SettingsCard(title = "Bảo dưỡng xe") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Nhắc lịch bảo dưỡng định kỳ", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (maintenance.isEnabled) "Đang bật • Còn ${maintenance.daysRemaining} ngày"
                        else "Mặc định tắt",
                        fontSize = 12.sp,
                        color = AutoTextSecondary
                    )
                }
                Switch(checked = maintenance.isEnabled, onCheckedChange = onToggleMaintenance)
            }

            if (maintenance.isEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Ghi chú hạng mục (vd: Thay nhớt, lọc gió)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(3, 6, 12).forEach { m ->
                        Button(
                            onClick = { onScheduleMonths(m, noteInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = AutoCyan, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+$m tháng", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance()
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val epoch = LocalDate.of(y, m + 1, d)
                                        .atStartOfDay(ZoneId.systemDefault())
                                        .toInstant()
                                        .toEpochMilli()
                                    onScheduleCustomDate(epoch, noteInput)
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text("Tùy chỉnh ngày", fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onMarkMaintenanceDone,
                    colors = ButtonDefaults.buttonColors(containerColor = AutoGreen, contentColor = Color.Black)
                ) {
                    Text("Đã bảo dưỡng (cộng chu kỳ mới)", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Traffic Violation Auto-Check & History (Phạt nguội)
        SettingsCard(title = "Tra cứu phạt nguội") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tự động tra cứu phạt nguội", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Tự động đồng bộ khi nổ máy & chỉ cảnh báo 01 lần cho lỗi mới",
                        fontSize = 12.sp,
                        color = AutoTextSecondary
                    )
                }
                Switch(checked = autoCheckViolation, onCheckedChange = onToggleAutoCheckViolation)
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = plateInput,
                onValueChange = { plateInput = it.uppercase() },
                label = { Text("Biển số xe (vd: 30K-123.45)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VehicleType.entries.forEach { vt ->
                    FilterChip(
                        selected = selectedVehicleType == vt.code,
                        onClick = { selectedVehicleType = vt.code },
                        label = { Text(vt.label, fontSize = 12.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = { onSavePlateAndCheckNow(plateInput, selectedVehicleType) },
                enabled = !isCheckingViolations,
                colors = ButtonDefaults.buttonColors(containerColor = AutoCyan, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (isCheckingViolations) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Đang tra cứu...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Lưu & Kiểm tra ngay", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            if (violationHistory.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Lịch sử phạt nguội (${violationHistory.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    violationHistory.forEach { v ->
                        val isNew = !v.isNotified
                        val badgeColor = if (isNew) AutoRed else AutoGreen
                        val isExpanded = expandedViolationId == v.violationHash
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.25f))
                                .clickable {
                                    expandedViolationId = if (isExpanded) null else v.violationHash
                                }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = v.behavior,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(badgeColor.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (isNew) "Mới" else "Đã thông báo",
                                        color = badgeColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${v.violationTime} • ${v.location}",
                                fontSize = 11.sp,
                                color = AutoTextSecondary
                            )
                            if (isExpanded) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Trạng thái: ${v.status}",
                                    fontSize = 11.sp,
                                    color = AutoOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (v.detectionUnit.isNotBlank()) {
                                    Text(
                                        text = "Đơn vị phát hiện: ${v.detectionUnit}",
                                        fontSize = 11.sp,
                                        color = AutoTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // License & OTA Update
        SettingsCard(title = "Bản quyền & Cập nhật") {
            Text("Mã thiết bị: ${licenseInfo.hardwareId}", fontSize = 12.sp, color = AutoTextSecondary)
            Text(
                "Trạng thái: ${licenseInfo.status} • Còn ${licenseInfo.daysRemaining} ngày" +
                    if (licenseInfo.isDemoMode) " (Chế độ Demo)" else "",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onCheckUpdate) {
                    Text("Kiểm tra cập nhật")
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text("v${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = AutoTextSecondary)
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Text(
            text = title,
            color = AutoCyan,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}
