package com.khalfiyati.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khalfiyati.app.data.local.ScheduleEntity
import com.khalfiyati.app.domain.ScheduleTimeCalculator
import com.khalfiyati.app.domain.model.DaysMask
import com.khalfiyati.app.domain.model.PeriodicConfig
import com.khalfiyati.app.domain.model.RotationOrder
import com.khalfiyati.app.domain.model.ScheduleSourceType
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.ui.MainUiState
import java.io.File

private val INTERVAL_PRESETS = listOf(
    15 to "15 د",
    30 to "30 د",
    60 to "1 س",
    120 to "2 س",
    180 to "3 س",
    360 to "6 س",
    720 to "12 س",
    1440 to "24 س"
)

@Composable
fun SchedulesScreen(
    state: MainUiState,
    onChangeNow: () -> Unit,
    onUpdatePeriodic: (PeriodicConfig) -> Unit,
    onToggleSchedule: (ScheduleEntity, Boolean) -> Unit,
    onEditSchedule: (ScheduleEntity) -> Unit,
    onDeleteSchedule: (ScheduleEntity) -> Unit,
    onAddScheduleClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HeroStatusCard(
                state = state,
                onChangeNow = onChangeNow
            )
        }

        item {
            PeriodicRotationCard(
                config = state.settings.periodicConfig,
                wallpaperCount = state.wallpapers.size,
                onUpdate = onUpdatePeriodic
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "أوقات محددة يومياً (${state.schedules.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (state.schedules.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAddScheduleClick),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "مفيش مواعيد محددة لسه",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "اضغط على \"+ وقت جديد\" عشان تضبط خلفية الصبح أو بالليل أو أي وقت تحبه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.schedules, key = { it.id }) { schedule ->
                ScheduleItemCard(
                    schedule = schedule,
                    onToggle = { enabled -> onToggleSchedule(schedule, enabled) },
                    onClick = { onEditSchedule(schedule) },
                    onDelete = { onDeleteSchedule(schedule) }
                )
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    state: MainUiState,
    onChangeNow: () -> Unit
) {
    val nextPair = state.nextSchedulePair
    val previewPath = state.settings.lastAppliedPreview
    val gradient = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary
        )
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .background(gradient)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 68.dp, height = 104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!previewPath.isNullOrBlank()) {
                        AsyncImage(
                            model = if (previewPath.startsWith("/")) File(previewPath) else previewPath,
                            contentDescription = "آخر خلفية",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (state.settings.lastAppliedTitle != null) {
                            "آخر خلفية: ${state.settings.lastAppliedTitle}"
                        } else {
                            "جاهز لتغيير خلفيتك تلقائياً"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val statusSubtitle = when {
                        nextPair != null -> {
                            val (sch, triggerMs) = nextPair
                            val t = ScheduleTimeCalculator.formatTime12hAr(sch.hour, sch.minute)
                            "القادم: $t (${ScheduleTimeCalculator.formatCountdownAr(triggerMs)})"
                        }
                        state.settings.periodicConfig.enabled -> {
                            "التغيير الدوري مفعّل • ${ScheduleTimeCalculator.formatIntervalAr(state.settings.periodicConfig.intervalMinutes)}"
                        }
                        else -> "فعّل التغيير الدوري أو أضف موعد محدد بالأسفل"
                    }

                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    )

                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = onChangeNow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("غيّر الخلفية دلوقتي", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodicRotationCard(
    config: PeriodicConfig,
    wallpaperCount: Int,
    onUpdate: (PeriodicConfig) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "التغيير الدوري التلقائي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (config.enabled) {
                                "${ScheduleTimeCalculator.formatIntervalAr(config.intervalMinutes)} • ${config.targetScreen.shortLabelAr}"
                            } else {
                                "غير مفعّل • المكتبة فيها $wallpaperCount خلفية"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { onUpdate(config.copy(enabled = it)) }
                )
            }

            if (config.enabled) {
                HorizontalDivider()

                Text(
                    text = "تغيير كل قد إيه؟",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    INTERVAL_PRESETS.forEach { (minutes, label) ->
                        FilterChip(
                            selected = config.intervalMinutes == minutes,
                            onClick = { onUpdate(config.copy(intervalMinutes = minutes)) },
                            label = { Text(label) }
                        )
                    }
                }

                Text(
                    text = "تُطبّق على",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TargetScreen.entries.forEach { screen ->
                        FilterChip(
                            selected = config.targetScreen == screen,
                            onClick = { onUpdate(config.copy(targetScreen = screen)) },
                            label = { Text(screen.labelAr) }
                        )
                    }
                }

                Text(
                    text = "ترتيب الصور",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RotationOrder.entries.forEach { order ->
                        FilterChip(
                            selected = config.order == order,
                            onClick = { onUpdate(config.copy(order = order)) },
                            label = { Text(order.labelAr) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("واي فاي فقط للصور أونلاين", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "يوفر باقة الإنترنت لو عندك مصادر أونلاين",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.wifiOnlyForOnline,
                        onCheckedChange = { onUpdate(config.copy(wifiOnlyForOnline = it)) }
                    )
                }

                Text(
                    text = "ملاحظة: أندرويد يضمن أقل فترة خلفية دورية مستقرة = 15 دقيقة. للمواعيد الدقيقة بالثانية استخدم الأوقات المحددة يومياً بالأسفل.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ScheduleItemCard(
    schedule: ScheduleEntity,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = ScheduleTimeCalculator.formatTime12hAr(schedule.hour, schedule.minute)
    val daysText = DaysMask.formatSummary(schedule.daysMask)
    val sourceText = when (schedule.sourceEnum()) {
        ScheduleSourceType.SPECIFIC_WALLPAPER -> "صورة مخصصة"
        ScheduleSourceType.DIRECT_URL -> "رابط / API"
        ScheduleSourceType.POOL -> "دوران من المكتبة"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (schedule.isEnabled) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (schedule.isEnabled) 1.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (schedule.isEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = schedule.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$daysText • ${schedule.targetEnum().shortLabelAr} • $sourceText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "حذف الموعد",
                    tint = MaterialTheme.colorScheme.error
                )
            }
            Switch(
                checked = schedule.isEnabled,
                onCheckedChange = onToggle
            )
        }
    }
}
