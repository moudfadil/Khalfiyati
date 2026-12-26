package com.khalfiyati.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.wallpaper.OnlinePresets
import com.khalfiyati.app.wallpaper.PresetOnlineSource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOnlineDialog(
    onDismiss: () -> Unit,
    onAddCustom: (title: String, url: String, isApi: Boolean, jsonField: String?, target: TargetScreen) -> Unit,
    onAddPreset: (PresetOnlineSource, TargetScreen) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var isApi by remember { mutableStateOf(false) }
    var jsonField by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(TargetScreen.BOTH) }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "إضافة خلفية من الإنترنت",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("رابط أو API مخصص") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("مصادر جاهزة") }
                    )
                }

                Text(
                    text = "الشاشة الافتراضية",
                    style = MaterialTheme.typography.labelLarge,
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

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("اسم الخلفية") },
                        placeholder = { Text("مثلاً: صورة طبيعة متجددة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("الرابط (HTTPS)") },
                        placeholder = { Text("https://picsum.photos/1080/1920") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("رابط JSON API", fontWeight = FontWeight.SemiBold)
                            Text(
                                "فعّلها لو الرابط بيرجّع JSON مش صورة مباشرة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = isApi, onCheckedChange = { isApi = it })
                    }

                    if (isApi) {
                        OutlinedTextField(
                            value = jsonField,
                            onValueChange = { jsonField = it },
                            label = { Text("اسم الحقل داخل JSON (اختياري)") },
                            placeholder = { Text("urls.regular أو download_url") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "لو سيبته فاضي، التطبيق هيحاول يكتشف رابط الصورة تلقائياً (يدعم Unsplash / Pexels / Picsum).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        TextButton(onClick = onDismiss) { Text("إلغاء") }
                        Button(
                            onClick = {
                                onAddCustom(title, url, isApi, jsonField, target)
                                onDismiss()
                            },
                            enabled = url.trim().startsWith("https://", ignoreCase = true)
                        ) {
                            Text("حفظ")
                        }
                    }
                } else {
                    Text(
                        text = "اضغط على أي مصدر عشان تضيفه فوراً لمكتبتك بدون الحاجة لمفتاح API:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OnlinePresets.SUGGESTIONS.forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAddPreset(preset, target)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(preset.title, fontWeight = FontWeight.Bold)
                                Text(
                                    preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) { Text("إغلاق") }
                    }
                }
            }
        }
    }
}
