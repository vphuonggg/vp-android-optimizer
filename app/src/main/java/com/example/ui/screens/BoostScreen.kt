package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PerformanceProfile
import com.example.data.local.RendererMode
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.OptimizerUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BoostScreen(
    state: OptimizerUiState,
    onSelectProfile: (PerformanceProfile) -> Unit,
    onUpdateCpuBoostPercent: (Int) -> Unit,
    onToggleSustainedPerf: (Boolean) -> Unit,
    onSelectRenderer: (RendererMode) -> Unit,
    onCopyPerformanceAdb: () -> Unit,
    onCopyRendererAdb: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showOverclockWarning by remember { mutableStateOf(false) }
    var sliderPercent by remember(state.settings.cpuFreqBoostPercent) {
        mutableFloatStateOf(state.settings.cpuFreqBoostPercent.toFloat())
    }

    if (showOverclockWarning) {
        AlertDialog(
            onDismissRequest = { showOverclockWarning = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Bật chế độ Ép xung tối đa?") },
            text = {
                Text(
                    text = "Ép xung giữ xung nhịp CPU ở mức trần cao nhất để xử lý tác vụ nặng nhanh hơn nhưng sẽ tiêu thụ pin nhiều hơn và tăng nhiệt độ máy. Chức năng Bảo vệ quá nhiệt tự động sẽ tự hạ về Cân bằng nếu nhiệt độ vượt ${state.settings.thermalLimitCelsius.toInt()}°C."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOverclockWarning = false
                        onSelectProfile(PerformanceProfile.OVERCLOCK)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_overclock_button")
                ) {
                    Text("Kích hoạt Ép xung")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverclockWarning = false }) {
                    Text("Hủy")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // CPU & Core Live Monitor Card
        item {
            SectionHeader(
                title = "Tăng tốc & Ép xung CPU",
                icon = Icons.Filled.Memory,
                subtitle = "${state.cpu.socName} • ${state.cpu.coreCount} nhân (${state.cpu.architecture})"
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Bộ điều tốc (Governor)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = state.cpu.activeGovernor,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = state.cpu.peakCurrentMhz?.let { "$it MHz" } ?: "${state.cpu.coreCount} Cores",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Live Per-Core Frequency Grid (2 columns)
                    val coreRows = state.cpu.cores.chunked(2)
                    coreRows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { core ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Nhân ${core.coreIndex}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = core.currentFreqMhz?.let { "$it MHz" }
                                                ?: core.maxFreqMhz?.let { "Max $it" }
                                                ?: "Tự động",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = {
                                            if (core.loadRatio > 0f) core.loadRatio
                                            else state.settings.performanceProfile.maxFreqRatio * 0.65f
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(99.dp)),
                                        color = if (core.loadRatio > 0.85f) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    if (!state.cpu.sysfsReadable) {
                        Text(
                            text = "Lưu ý: Android bảo mật SELinux ẩn tệp xung nhịp trực tiếp trên thiết bị chưa Root. Các hồ sơ tăng tốc vẫn kích hoạt Sustained Performance API và cung cấp lệnh ADB/Root chuẩn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Performance & Overclock Profile Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PerformanceProfile.entries.forEach { profile ->
                    val selected = state.settings.performanceProfile == profile
                    val accent = when (profile) {
                        PerformanceProfile.POWERSAVE -> MaterialTheme.colorScheme.secondary
                        PerformanceProfile.BALANCED -> MaterialTheme.colorScheme.primary
                        PerformanceProfile.PERFORMANCE -> MaterialTheme.colorScheme.tertiary
                        PerformanceProfile.OVERCLOCK -> MaterialTheme.colorScheme.error
                    }

                    Surface(
                        onClick = {
                            if (profile == PerformanceProfile.OVERCLOCK && !selected) {
                                showOverclockWarning = true
                            } else {
                                onSelectProfile(profile)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_card_${profile.id.lowercase()}"),
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (profile == PerformanceProfile.OVERCLOCK) Icons.Filled.Bolt else Icons.Filled.Speed,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = profile.titleVi,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = profile.targetGovernor,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = accent
                                    )
                                }
                                Text(
                                    text = profile.subtitleVi,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Đang chọn",
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Precision Overclock Target Slider & Sustained Performance Switch
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mức xung nhịp mục tiêu",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${sliderPercent.roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = sliderPercent,
                        onValueChange = { sliderPercent = it },
                        onValueChangeFinished = { onUpdateCpuBoostPercent(sliderPercent.roundToInt()) },
                        valueRange = 50f..100f,
                        steps = 9,
                        modifier = Modifier.testTag("cpu_boost_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hiệu năng duy trì (Sustained Mode)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Giữ xung CPU/GPU ổn định lâu dài qua API Android chính thức, giảm giật lag đột ngột.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = state.settings.sustainedPerformanceMode,
                            onCheckedChange = onToggleSustainedPerf,
                            modifier = Modifier.testTag("sustained_perf_switch")
                        )
                    }

                    if (!state.isRootAvailable) {
                        OutlinedButton(
                            onClick = onCopyPerformanceAdb,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("copy_perf_adb_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sao chép lệnh ADB khóa hiệu năng cố định")
                        }
                    }
                }
            }
        }

        // Auto Graphics Renderer Section (OpenGL ES vs Vulkan)
        item {
            SectionHeader(
                title = "Tự động chọn Đồ họa Render",
                icon = Icons.Filled.Tune,
                subtitle = "Phân tích GPU thực tế • OpenGL ES (SkiaGL) & Vulkan (SkiaVK)"
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Real GPU Hardware Readout
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Phần cứng GPU phát hiện",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = state.graphics.gpuRenderer,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.graphics.openGlVersion}  •  ${state.graphics.vulkanVersionLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        state.graphics.currentPropRenderer?.let { prop ->
                            Text(
                                text = "Thuộc tính hệ thống hiện tại (debug.hwui.renderer): $prop",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    // Smart Auto Recommendation Box
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Đề xuất tự động: ${
                                        if (state.graphics.recommendedRenderer == RendererMode.VULKAN) "Vulkan (SkiaVK)"
                                        else "OpenGL ES (SkiaGL)"
                                    }",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = state.graphics.recommendationReasonVi,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // 3 Renderer Selector Options
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RendererMode.entries.forEach { mode ->
                            val isSelected = state.settings.rendererMode == mode
                            val shortTitle = when (mode) {
                                RendererMode.AUTO -> "Tự động"
                                RendererMode.VULKAN -> "Vulkan"
                                RendererMode.OPENGL -> "OpenGL ES"
                            }
                            val disabledVulkan = mode == RendererMode.VULKAN && !state.graphics.vulkanSupported

                            Surface(
                                onClick = { if (!disabledVulkan) onSelectRenderer(mode) },
                                enabled = !disabledVulkan,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("renderer_mode_${mode.id.lowercase()}"),
                                shape = MaterialTheme.shapes.small,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    disabledVulkan -> MaterialTheme.colorScheme.surfaceContainerLow
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = shortTitle,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = state.settings.rendererMode.descriptionVi,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopyRendererAdb,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copy_renderer_adb_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lệnh ADB", maxLines = 1)
                        }

                        Button(
                            onClick = onOpenDeveloperOptions,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_dev_options_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeveloperMode,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tùy chọn NPT", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Live Thermal Safety Reminder
        item {
            Text(
                text = "Nhiệt độ hiện tại: ${String.format(Locale.US, "%.1f°C", state.thermal.primaryTempCelsius)} • Trạng thái OS: ${state.thermal.osThermalStatusVi}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
