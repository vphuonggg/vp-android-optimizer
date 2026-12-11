package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RendererMode
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.RadialGaugeCanvas
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatBytesVi
import com.example.ui.components.formatTimestampVi
import com.example.ui.components.temperatureColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.OptimizerUiState
import java.util.Locale

@Composable
fun DashboardScreen(
    state: OptimizerUiState,
    onCleanRam: () -> Unit,
    onNavigateToDebloat: () -> Unit,
    onNavigateToBoost: () -> Unit,
    onNavigateToThermal: () -> Unit,
    onNavigateToAdbShell: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ramPct = (state.memory.ramUsageFraction * 100).toInt()
    val storagePct = (state.memory.storageUsageFraction * 100).toInt()
    val tempColor = temperatureColor(state.thermal.primaryTempCelsius, state.settings.thermalLimitCelsius)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero RAM & Storage Optimization Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            RadialGaugeCanvas(
                                progress = state.memory.ramUsageFraction,
                                centerValue = "$ramPct%",
                                centerLabel = "RAM đang dùng",
                                sizeDp = 136.dp,
                                accentColor = if (ramPct > 85) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                secondaryAccent = MaterialTheme.colorScheme.secondary
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Tối ưu Bộ nhớ & RAM",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Trống: ${formatBytesVi(state.memory.availableRamBytes)} / ${formatBytesVi(state.memory.totalRamBytes)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Bộ nhớ trong",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$storagePct% đã dùng",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { state.memory.storageUsageFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(99.dp)),
                                    color = if (storagePct > 88) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                Text(
                                    text = "Còn trống ${formatBytesVi(state.memory.freeStorageBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onCleanRam,
                                enabled = !state.isCleaningRam,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ram_clean_button"),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                if (state.isCleaningRam) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Đang dọn RAM...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CleaningServices,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Dọn RAM ngay", fontWeight = FontWeight.Bold)
                                }
                            }

                            OutlinedButton(
                                onClick = onOpenStorageSettings,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_storage_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Storage,
                                    contentDescription = "Bộ nhớ hệ thống",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (state.settings.lastRamCleanedAt > 0L) {
                            Text(
                                text = "Lần dọn gần nhất: ${formatTimestampVi(state.settings.lastRamCleanedAt)} • Giải phóng ~${state.settings.lastRamFreedMb} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // Live 2x2 Hardware Telemetry Tiles
        item {
            SectionHeader(
                title = "Thông số phần cứng thời gian thực",
                icon = Icons.Filled.Speed,
                subtitle = "Cập nhật trực tiếp mỗi 1,5 giây từ cảm biến máy"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricMiniTile(
                        title = "Nhiệt độ phần cứng",
                        value = String.format(Locale.US, "%.1f°C", state.thermal.primaryTempCelsius),
                        subtitle = state.thermal.osThermalStatusVi,
                        icon = Icons.Filled.DeviceThermostat,
                        accentColor = tempColor,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_thermal"),
                        onClick = onNavigateToThermal
                    )
                    MetricMiniTile(
                        title = "CPU • ${state.cpu.coreCount} nhân",
                        value = state.cpu.peakCurrentMhz?.let { "$it MHz" } ?: state.settings.performanceProfile.titleVi,
                        subtitle = state.settings.performanceProfile.titleVi,
                        icon = Icons.Filled.Memory,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_cpu"),
                        onClick = onNavigateToBoost
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val rendererLabel = if (state.effectiveRenderer == RendererMode.VULKAN) "Vulkan" else "OpenGL ES"
                    val modeTag = if (state.settings.rendererMode == RendererMode.AUTO) "Tự động chọn" else "Thủ công"
                    MetricMiniTile(
                        title = "Đồ họa Render",
                        value = rendererLabel,
                        subtitle = modeTag,
                        icon = Icons.Filled.Tune,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_renderer"),
                        onClick = onNavigateToBoost
                    )
                    MetricMiniTile(
                        title = "Ứng dụng thừa",
                        value = "${state.safeBloatCount} gói",
                        subtitle = "${state.activeDebloatedCount} đã gỡ • có thể khôi phục",
                        icon = Icons.Filled.DeleteSweep,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_debloat"),
                        onClick = onNavigateToDebloat
                    )
                }
            }
        }

        // Quick Module Shortcuts
        item {
            SectionHeader(
                title = "Trung tâm điều khiển nhanh",
                icon = Icons.Filled.RocketLaunch
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickModuleRow(
                    title = "Gỡ Bloatware & Debloat Chuẩn ROM nhẹ",
                    subtitle = "${state.recommendedDebloatCount} mục đề xuất dọn • Đã bảo vệ ${state.protectedCoreCount} gói hệ thống lõi",
                    icon = Icons.Filled.DeleteSweep,
                    onClick = onNavigateToDebloat,
                    testTag = "quick_go_debloat"
                )
                QuickModuleRow(
                    title = "Cấp quyền ADB, Shell & Gỡ lỗi Wi-Fi",
                    subtitle = "Chế độ: ${state.adbEnv.activeMode.labelVi} • IP Wi-Fi: ${state.adbEnv.localWifiIp}",
                    icon = Icons.Filled.Terminal,
                    onClick = onNavigateToAdbShell,
                    testTag = "quick_go_adb_shell"
                )
                QuickModuleRow(
                    title = "Tăng tốc CPU/GPU, Ép xung & Chọn đồ họa",
                    subtitle = "Hồ sơ: ${state.settings.performanceProfile.titleVi} • Render: ${
                        if (state.effectiveRenderer == RendererMode.VULKAN) "Vulkan (SkiaVK)" else "OpenGL ES (SkiaGL)"
                    }",
                    icon = Icons.Filled.RocketLaunch,
                    onClick = onNavigateToBoost,
                    testTag = "quick_go_boost"
                )
                QuickModuleRow(
                    title = "Danh sách đã Debloat & Khôi phục",
                    subtitle = "${state.activeDebloatedCount} ứng dụng đang lưu • Tiết kiệm ~${formatBytesVi(state.totalReclaimedBytes)}",
                    icon = Icons.Filled.History,
                    onClick = onNavigateToHistory,
                    testTag = "quick_go_history"
                )
            }
        }

        // Device Hardware Profile Card
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Thông tin thiết bị đang vận hành",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DeviceSpecRow("Thiết bị", "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}")
                    DeviceSpecRow("Hệ điều hành", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    DeviceSpecRow("Vi xử lý (SoC)", "${state.cpu.socName} (${state.cpu.coreCount} nhân • ${state.cpu.architecture})")
                    DeviceSpecRow("Chip đồ họa (GPU)", state.graphics.gpuRenderer)
                    DeviceSpecRow("Hỗ trợ Vulkan", state.graphics.vulkanVersionLabel)
                }
            }
        }
    }
}

@Composable
private fun QuickModuleRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DeviceSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
