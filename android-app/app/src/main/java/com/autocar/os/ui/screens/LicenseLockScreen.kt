package com.autocar.os.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autocar.os.domain.model.VietQrResponse
import com.autocar.os.ui.theme.AutoCyan
import com.autocar.os.ui.theme.AutoOrange
import com.autocar.os.ui.theme.AutoRed
import com.autocar.os.ui.theme.AutoTextSecondary

@Composable
fun LicenseLockScreen(
    hardwareId: String,
    vietQrResponse: VietQrResponse?,
    onCreateVietQr: (Int) -> Unit,
    onRedeemGiftCode: (String) -> Unit,
    onOpenOriginalCarApps: () -> Unit
) {
    var giftCode by remember { mutableStateOf("") }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Status & VietQR Packages
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, null, tint = AutoRed, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Bản quyền đã hết hạn",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = AutoRed
                )
            }
            Text(
                text = "Mã màn hình xe: $hardwareId",
                fontSize = 12.sp,
                color = AutoTextSecondary
            )
            Text(
                text = "Chọn gói gia hạn VietQR (lần đầu được tặng thêm tới 3 tháng):",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "49k", 6 to "249k", 12 to "449k").forEach { (months, price) ->
                    Button(
                        onClick = { onCreateVietQr(months) },
                        colors = ButtonDefaults.buttonColors(containerColor = AutoCyan, contentColor = Color.Black),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("$months tháng\n$price", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (vietQrResponse != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.QrCode2, null, tint = AutoCyan, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Mã đơn: ${vietQrResponse.orderCode}", fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Số tiền: ${vietQrResponse.amountVnd} VNĐ", fontSize = 12.sp, color = AutoOrange)
                        Text("URL QR: ${vietQrResponse.qrUrl}", fontSize = 10.sp, color = AutoTextSecondary, maxLines = 1)
                    }
                }
            }
        }

        // Right: Gift Code & Open Original Car Apps
        Column(
            modifier = Modifier
                .weight(0.8f)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Kích hoạt bằng Gift Code",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = giftCode,
                onValueChange = { giftCode = it },
                label = { Text("Nhập mã quà tặng (1 lần)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onRedeemGiftCode(giftCode) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Kích hoạt ngay", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenOriginalCarApps,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mở danh sách ứng dụng gốc của xe")
            }
        }
    }
}
