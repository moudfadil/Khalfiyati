package com.khalfiyati.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.khalfiyati.app.data.local.ScheduleEntity
import com.khalfiyati.app.data.local.WallpaperEntity
import com.khalfiyati.app.domain.model.DaysMask
import com.khalfiyati.app.domain.model.ScheduleSourceType
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.domain.model.WallpaperSourceType
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditorDialog(
    initial: ScheduleEntity?,
    wallpapers: List<WallpaperEntity>,
    onDismiss: () -> Unit,
    onSave: (ScheduleEntity) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initial?.hour ?: 8,
        initialMinute = initial?.minute ?: 0,
        is24Hour = false
    )

    var label by remember(initial) { mutableStateOf(initial?.label ?: "") }
    var daysMask by remember(initial) { mutableIntStateOf(initial?.daysMask ?: DaysMask.ALL_DAYS) }
    var target by remember(initial) { mutableStateOf(initial?.targetEnum() ?: TargetScreen.BOTH) }
    var sourceType by remember(initial) { mutableStateOf(initial?.sourceEnum() ?: ScheduleSourceType.POOL) }
    var selectedWallpaperId by remember(initial) {
        mutableStateOf(initial?.wallpaperId ?: wallpapers.firstOrNull()?.id)
    }
    var onlineUrl by remember(initial) { mutableStateOf(initial?.onlineUrl ?: "") }
    var apiJsonField by remember(initial) { mutableStateOf(initial?.apiJsonField ?: "") }
    var showTimePicker by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (initial == null) "إضافة وقت جديد" else "تعديل الموعد",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Toggle compactly between clock view and summary to keep scrolling comfortable
                if (showTimePicker) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        TimePicker(state = timePickerState)
                    }
                    TextButton(
                        onClick = { showTimePicker = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("إخفاء الساعة")
                    }
                } else {
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val h = timePickerState.hour
                        val m = timePickerState.minute
                        Text("الوقت المختار: %02d:%02d — اضغط للتعديل".format(h, m))
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("اسم الموعد (اختياري)") },
                    placeholder = { Text("مثلاً: خلفية الصباح") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Days of week
                Text(
                    text = "أيام التكرار",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DaysMask.ORDERED_AR.forEach { (calendarDay, shortLabel) ->
                        val selected = DaysMask.contains(daysMask, calendarDay)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    daysMask = DaysMask.toggle(daysMask, calendarDay)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = shortLabel,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Target Screen
                Text(
                    text = "تُطبّق على",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TargetScreen.entries.forEach { option ->
                        FilterChip(
                            selected = target == option,
                            onClick = { target = option },
                            label = { Text(option.labelAr) }
                        )
                    }
                }

                // Source Type
                Text(
                    text = "مصدر الخلفية في الموعد ده",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ScheduleSourceType.entries.forEach { option ->
                        FilterChip(
                            selected = sourceType == option,
                            onClick = { sourceType = option },
                            label = { Text(option.labelAr) }
                        )
                    }
                }

                when (sourceType) {
                    ScheduleSourceType.POOL -> {
                        Text(
                            text = "هيتختار تلقائياً الصورة التالية من مكتبتك (صور الجهاز + الأونلاين).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ScheduleSourceType.SPECIFIC_WALLPAPER -> {
                        if (wallpapers.isEmpty()) {
                            Text(
                                text = "المكتبة فاضية حالياً — أضف صور من تبويب \"المكتبة\" أو اختار رابط مباشر.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                wallpapers.take(12).forEach { wp ->
                                    val isChosen = wp.id == selectedWallpaperId
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedWallpaperId = wp.id },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isChosen) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val model: Any = if (wp.sourceEnum() == WallpaperSourceType.LOCAL) {
                                                File(wp.pathOrUrl)
                                            } else {
                                                wp.pathOrUrl
                                            }
                                            AsyncImage(
                                                model = model,
                                                contentDescription = wp.title,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = wp.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal
                                                )
                                                Text(
                                                    text = wp.sourceEnum().labelAr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ScheduleSourceType.DIRECT_URL -> {
                        OutlinedTextField(
                            value = onlineUrl,
                            onValueChange = { onlineUrl = it },
                            label = { Text("رابط الصورة أو الـ API (https://)") },
                            placeholder = { Text("https://picsum.photos/1080/2400") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiJsonField,
                            onValueChange = { apiJsonField = it },
                            label = { Text("مسار الصورة في JSON (اختياري للـ API)") },
                            placeholder = { Text("مثال: download_url أو urls.regular") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("إلغاء")
                    }
                    Button(
                        onClick = {
                            val finalMask = if (daysMask == 0) DaysMask.ALL_DAYS else daysMask
                            val finalLabel = label.trim().ifBlank { "موعد تغيير الخلفية" }
                            val result = ScheduleEntity(
                                id = initial?.id ?: 0L,
                                label = finalLabel,
                                hour = timePickerState.hour,
                                minute = timePickerState.minute,
                                daysMask = finalMask,
                                targetScreen = target.name,
                                sourceType = sourceType.name,
                                wallpaperId = if (sourceType == ScheduleSourceType.SPECIFIC_WALLPAPER) selectedWallpaperId else null,
                                onlineUrl = if (sourceType == ScheduleSourceType.DIRECT_URL) onlineUrl.trim() else null,
                                apiJsonField = if (sourceType == ScheduleSourceType.DIRECT_URL) apiJsonField.trim().takeIf { it.isNotBlank() } else null,
                                isEnabled = initial?.isEnabled ?: true,
                                lastTriggeredAt = initial?.lastTriggeredAt ?: 0L
                            )
                            onSave(result)
                        }
                    ) {
                        Text("حفظ الموعد")
                    }
                }
            }
        }
    }
}
