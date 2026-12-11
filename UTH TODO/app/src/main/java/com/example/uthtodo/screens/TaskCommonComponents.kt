package com.example.uthtodo.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.uthtodo.components.*
import com.example.uthtodo.data.TaskRules
import com.example.uthtodo.data.TasksState
import com.example.uthtodo.model.TodoTask
import com.example.uthtodo.ui.theme.AppUiSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun taskTopPadding(target: androidx.compose.ui.unit.Dp = 60.dp, minimum: androidx.compose.ui.unit.Dp = 8.dp): androidx.compose.ui.unit.Dp =
    (target - WindowInsets.statusBars.asPaddingValues().calculateTopPadding()).coerceAtLeast(minimum)

@Composable
fun TaskPage(currentTab: String, onTab: (String) -> Unit, onAdd: () -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    TaskStyle {
        Column(Modifier.fillMaxSize().background(TaskColors.Card).navigationBarsPadding()) {
            Column(Modifier.weight(1f).background(TaskColors.Background).statusBarsPadding()) { content() }
            TodoBottomBar(currentTab, onTab, onAdd)
        }
    }
}

@Composable
fun TaskStatus(state: TasksState, onRetry: () -> Unit) {
    if (state.loading) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
            CircularProgressIndicator(Modifier.size(24.dp), color = TaskColors.Blue, strokeWidth = 2.dp)
        }
    }
    if (state.isOffline && state.error == null) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(TaskColors.StudyBg)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Đang xem ngoại tuyến (SQLite)",
                color = TaskColors.Blue,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
    state.error?.let { message ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), color = TaskColors.Red, fontSize = 13.sp)
            TextButton(onClick = onRetry) { Text("Thử lại") }
        }
    }
}

@Composable
fun TaskEditorDialog(
    initialTask: TodoTask?,
    today: String,
    busy: Boolean,
    error: String? = null,
    onDismiss: () -> Unit,
    onSave: (TodoTask) -> Unit,
    requestReminderPermission: ((() -> Unit) -> Unit)? = null,
    reminderAvailable: Boolean = true,
    extrasContent: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val isDark = AppUiSettings.isDarkMode.value

    var title by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.title ?: "") }
    var note by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.note ?: "") }
    var category by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.category ?: "Học tập") }
    var date by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.date ?: today) }
    var time by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.time ?: "19:00") }
    var priority by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.priority ?: "medium") }
    var remind by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.remind ?: true) }

    // Date presets calculation
    val tomorrowDate = remember(today) {
        runCatching {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            val now = format.parse(today) ?: Date()
            val cal = Calendar.getInstance().apply { setTime(now); add(Calendar.DAY_OF_MONTH, 1) }
            format.format(cal.time)
        }.getOrDefault(today)
    }

    val thisWeekDate = remember(today) {
        runCatching {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            val now = format.parse(today) ?: Date()
            val cal = Calendar.getInstance().apply {
                setTime(now)
                val daysUntilEnd = (7 - ((get(Calendar.DAY_OF_WEEK) + 5) % 7)).coerceAtLeast(1)
                add(Calendar.DAY_OF_MONTH, if (daysUntilEnd <= 1) 2 else daysUntilEnd - 1)
            }
            format.format(cal.time)
        }.getOrDefault(today)
    }

    // Time picker dialog
    val (hour, minute) = remember(time) {
        val parts = time.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 19
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        h to m
    }
    val timePickerDialog = remember(context, hour, minute) {
        TimePickerDialog(
            context,
            { _, selectedHour, selectedMinute ->
                time = String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute)
            },
            hour,
            minute,
            true
        )
    }

    val task = (initialTask ?: TodoTask("", "", category, time)).copy(
        title = title.trim(),
        note = note.trim(),
        category = category,
        date = date,
        time = time,
        priority = priority,
        remind = remind
    )

    val canSave = !busy && title.isNotBlank() && TaskRules.valid(task)

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TaskStyle {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = TaskColors.Background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    // Top Navigation Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hủy",
                            color = TaskColors.Blue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !busy) { onDismiss() }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                        Text(
                            text = if (initialTask == null) "Việc mới" else "Sửa việc",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TaskColors.Ink
                        )
                        Text(
                            text = "Lưu",
                            color = if (canSave) TaskColors.Blue else TaskColors.Grey.copy(alpha = 0.45f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = canSave) { onSave(task) }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }

                    // Scrollable form fields
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        error?.let {
                            Text(
                                text = it,
                                color = TaskColors.Red,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        // 1. Tên công việc + Ghi chú Card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = TaskColors.Card,
                            border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFEDF0F5))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Tên công việc",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TaskColors.Grey
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                BasicTextField(
                                    value = title,
                                    onValueChange = { title = it.take(200) },
                                    enabled = !busy,
                                    textStyle = TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TaskColors.Ink
                                    ),
                                    singleLine = true,
                                    cursorBrush = SolidColor(TaskColors.Blue),
                                    decorationBox = { innerTextField ->
                                        if (title.isEmpty()) {
                                            Text(
                                                text = "Ví dụ: Ôn chương 4 – Giải thuật",
                                                fontSize = 15.sp,
                                                color = TaskColors.Grey.copy(alpha = 0.5f)
                                            )
                                        }
                                        innerTextField()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    thickness = 1.dp,
                                    color = if (isDark) Color(0xFF334155) else Color(0xFFF1F3F7)
                                )

                                Text(
                                    text = "Ghi chú",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TaskColors.Grey
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                BasicTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    enabled = !busy,
                                    textStyle = TextStyle(
                                        fontSize = 14.sp,
                                        color = TaskColors.Ink
                                    ),
                                    minLines = 1,
                                    maxLines = 4,
                                    cursorBrush = SolidColor(TaskColors.Blue),
                                    decorationBox = { innerTextField ->
                                        if (note.isEmpty()) {
                                            Text(
                                                text = "Thêm ghi chú (không bắt buộc)",
                                                fontSize = 14.sp,
                                                color = TaskColors.Grey.copy(alpha = 0.5f)
                                            )
                                        }
                                        innerTextField()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // 2. Nhóm
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Nhóm",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TaskColors.Ink
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                listOf("Học tập", "Cuộc sống").forEach { cat ->
                                    val isSelected = category == cat
                                    val bg = if (isSelected) {
                                        if (isDark) TaskColors.Blue.copy(alpha = 0.25f) else Color(0xFFEEF4FF)
                                    } else TaskColors.Card
                                    val border = if (isSelected) {
                                        BorderStroke(1.5.dp, TaskColors.Blue)
                                    } else {
                                        BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFEDF0F5))
                                    }
                                    val textColor = if (isSelected) TaskColors.Blue else TaskColors.Ink

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !busy) { category = cat },
                                        shape = RoundedCornerShape(12.dp),
                                        color = bg,
                                        border = border
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = cat,
                                                fontSize = 14.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Ngày
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Ngày",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TaskColors.Ink
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val dateOptions = listOf(
                                    "Hôm nay" to today,
                                    "Ngày mai" to tomorrowDate,
                                    "Tuần này" to thisWeekDate
                                )
                                dateOptions.forEach { (label, targetDate) ->
                                    val isSelected = when (label) {
                                        "Hôm nay" -> date == today
                                        "Ngày mai" -> date == tomorrowDate
                                        else -> date != today && date != tomorrowDate
                                    }
                                    val bg = if (isSelected) {
                                        if (isDark) TaskColors.Blue.copy(alpha = 0.25f) else Color(0xFFEEF4FF)
                                    } else TaskColors.Card
                                    val border = if (isSelected) {
                                        BorderStroke(1.5.dp, TaskColors.Blue)
                                    } else {
                                        BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFEDF0F5))
                                    }
                                    val textColor = if (isSelected) TaskColors.Blue else TaskColors.Ink

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !busy) { date = targetDate },
                                        shape = RoundedCornerShape(12.dp),
                                        color = bg,
                                        border = border
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                fontSize = 14.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Giờ & Nhắc tôi Card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = TaskColors.Card,
                            border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFEDF0F5))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                // Row 1: Giờ
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = TaskColors.Ink,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Giờ",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TaskColors.Ink,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isDark) Color(0xFF334155) else Color(0xFFF1F3F7),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = !busy) { timePickerDialog.show() }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = time,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TaskColors.Ink
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Outlined.AccessTime,
                                                contentDescription = "Chọn giờ",
                                                tint = TaskColors.Grey,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = if (isDark) Color(0xFF334155) else Color(0xFFF1F3F7)
                                )

                                // Row 2: Nhắc tôi
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = null,
                                        tint = TaskColors.Ink,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Nhắc tôi",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TaskColors.Ink
                                        )
                                        Text(
                                            text = "Trước 15 phút",
                                            fontSize = 12.sp,
                                            color = TaskColors.Grey
                                        )
                                    }
                                    Switch(
                                        checked = remind,
                                        onCheckedChange = { enabled ->
                                            if (enabled && requestReminderPermission != null) {
                                                requestReminderPermission { remind = true }
                                            } else {
                                                remind = enabled
                                            }
                                        },
                                        enabled = !busy,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Color(0xFF34C759),
                                            uncheckedThumbColor = Color.White,
                                            uncheckedTrackColor = if (isDark) Color(0xFF475569) else Color(0xFFE2E8F0)
                                        )
                                    )
                                }
                            }
                        }

                        if (remind && !reminderAvailable) {
                            Text(
                                text = "Thông báo đang bị chặn. Hãy cấp quyền để lịch nhắc hoạt động.",
                                fontSize = 12.sp,
                                color = TaskColors.Red,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        // 5. Mức ưu tiên
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Mức ưu tiên",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TaskColors.Ink
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDark) Color(0xFF1E293B) else Color(0xFFECEFF3)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val priorityOptions = listOf(
                                        "low" to "Thấp",
                                        "medium" to "Vừa",
                                        "high" to "Cao"
                                    )
                                    priorityOptions.forEach { (value, label) ->
                                        val isSelected = priority == value
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .then(
                                                    if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(9.dp))
                                                    else Modifier
                                                )
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable(enabled = !busy) { priority = value },
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (isSelected) {
                                                if (isDark) Color(0xFF334155) else Color.White
                                            } else Color.Transparent
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) TaskColors.Ink else TaskColors.Grey
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        extrasContent()
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Bottom Action Button
                    Button(
                        onClick = { onSave(task) },
                        enabled = canSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TaskColors.Blue,
                            contentColor = Color.White,
                            disabledContainerColor = if (isDark) Color(0xFF334155) else Color(0xFFEAECF0),
                            disabledContentColor = if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8)
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Lưu công việc",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

