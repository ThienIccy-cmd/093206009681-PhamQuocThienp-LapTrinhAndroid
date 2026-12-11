package com.example.uthtodo.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.uthtodo.viewmodel.SettingsViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uthtodo.components.TaskColors
import com.example.uthtodo.model.TodoRepository
import com.example.uthtodo.services.NotificationService
import com.example.uthtodo.ui.theme.AppUiSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(TaskColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("‹ Quay lại", color = TaskColors.Blue) }
        Text("Thông báo", style = MaterialTheme.typography.headlineMedium, color = TaskColors.Ink)
        if (NotificationService.notices.isEmpty()) {
            Text(
                "Hộp thư đang trống. Thông báo mới sẽ hiện ở đây khi bạn dùng app.",
                color = TaskColors.Grey
            )
        }
        NotificationService.notices.forEach { notice ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = TaskColors.Card)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(notice.title, style = MaterialTheme.typography.titleMedium, color = TaskColors.Ink)
                    Text(notice.body, color = TaskColors.Ink)
                    Text(
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("vi-VN")).format(Date(notice.receivedAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = TaskColors.Grey
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onProfile: () -> Unit,
    onTaskRefresh: () -> Unit,
    onPermissions: () -> Unit = {},
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by settingsViewModel.uiState.collectAsState()
    val colorOptions = settingsViewModel.colorOptions

    val selectedColorIdx = uiState.selectedColorIndex.coerceIn(0, colorOptions.lastIndex)
    val accentColor = colorOptions.getOrElse(selectedColorIdx) { colorOptions.first() }.color
    val isDark = uiState.isDarkMode
    val fontScale = uiState.fontScale
    val notifEnabled = uiState.notificationsEnabled
    val notifSound = uiState.notificationSound
    val user = TodoRepository.currentUser.value

    val pageBg = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val cardBg = if (isDark) Color(0xFF1E293B) else Color.White
    val primaryText = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val dividerColor = if (isDark) Color(0xFF334155) else Color(0xFFF1F5F9)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Thanh tiêu đề
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = primaryText
                )
            }

            Text(
                text = "Cài đặt",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Thẻ lối tắt mở Hồ sơ cá nhân
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onProfile() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.name.ifBlank { "Hồ sơ cá nhân" },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText
                    )
                    Text(
                        text = "Xem thông tin tài khoản & Đăng xuất",
                        fontSize = 13.sp,
                        color = secondaryText
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = secondaryText
                )
            }
        }

        // 1. MÀU GIAO DIỆN
        SettingsSectionCard(
            title = "Màu giao diện",
            icon = Icons.Default.Palette,
            accentColor = accentColor,
            cardBg = cardBg,
            primaryText = primaryText
        ) {
            Text(
                text = "Chọn tông màu chủ đạo",
                fontSize = 13.sp,
                color = secondaryText
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                colorOptions.forEachIndexed { index, option ->
                    val isSelected = index == selectedColorIdx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { settingsViewModel.selectColor(index) }
                            .padding(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(option.color)
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) primaryText.copy(alpha = 0.35f) else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = option.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = option.name,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) accentColor else secondaryText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Giao diện tối (Dark Mode)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = primaryText
                    )
                    Text(
                        text = if (isDark) "Đang bật nền tối" else "Đang dùng nền sáng",
                        fontSize = 12.sp,
                        color = secondaryText
                    )
                }
                Switch(
                    checked = isDark,
                    onCheckedChange = { settingsViewModel.setDarkMode(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentColor
                    )
                )
            }
        }

        // 2. CỠ CHỮ
        SettingsSectionCard(
            title = "Cỡ chữ",
            icon = Icons.Default.FormatSize,
            accentColor = accentColor,
            cardBg = cardBg,
            primaryText = primaryText
        ) {
            val fontOptions = listOf(
                "Nhỏ" to 0.9f,
                "Vừa" to 1.0f,
                "Lớn" to 1.15f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                fontOptions.forEach { (label, scaleValue) ->
                    val isSelected = kotlin.math.abs(fontScale - scaleValue) < 0.03f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) accentColor else accentColor.copy(alpha = 0.08f))
                            .clickable { settingsViewModel.setFontScale(scaleValue) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White else primaryText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC))
                    .padding(14.dp)
            ) {
                Text(
                    text = "Xem trước: Hoàn thành bài tập Lập trình thiết bị di động đúng hạn.",
                    fontSize = 14.sp,
                    color = primaryText
                )
            }
        }

        // 3. THÔNG BÁO
        SettingsSectionCard(
            title = "Thông báo",
            icon = Icons.Default.Notifications,
            accentColor = accentColor,
            cardBg = cardBg,
            primaryText = primaryText
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Thông báo nhắc việc",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = primaryText
                    )
                    Text(
                        text = "Nhận thông báo khi công việc sắp đến hạn",
                        fontSize = 12.sp,
                        color = secondaryText
                    )
                }
                Switch(
                    checked = notifEnabled,
                    onCheckedChange = { settingsViewModel.setNotificationsEnabled(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentColor
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Âm thanh & Rung",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = primaryText
                    )
                    Text(
                        text = "Phát âm báo khi có thông báo mới",
                        fontSize = 12.sp,
                        color = secondaryText
                    )
                }
                Switch(
                    checked = notifSound && notifEnabled,
                    enabled = notifEnabled,
                    onCheckedChange = { settingsViewModel.setNotificationSound(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentColor
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (!notifEnabled) {
                            Toast.makeText(context, "Hãy bật Thông báo nhắc việc trước", Toast.LENGTH_SHORT).show()
                        } else {
                            NotificationService.show(
                                "Thông báo thử nghiệm",
                                "Thông báo UTH Todo đang hoạt động bình thường.",
                                test = true
                            )
                            Toast.makeText(context, "Đã gửi thông báo thử", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Thử thông báo", fontSize = 13.sp, color = accentColor)
                }

                OutlinedButton(
                    onClick = onPermissions,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Quyền hệ thống", fontSize = 13.sp, color = accentColor)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    cardBg: Color,
    primaryText: Color,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
