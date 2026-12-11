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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SectionHeader
import com.example.ui.components.ThermalWaveformChart
import com.example.ui.components.temperatureColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.OptimizerUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ThermalScreen(
    state: OptimizerUiState,
    onThermalLimitChange: (Float) -> Unit,
    onAutoProtectToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val thermal = state.thermal
    val primaryColor = temperatureColor(thermal.primaryTempCelsius, state.settings.thermalLimitCelsius)
    var limitSlider by remember(state.settings.thermalLimitCelsius) {
        mutableFloatStateOf(state.settings.thermalLimitCelsius)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Temperature & Real-Time Waveform Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = if (state.isThermalAlertActive) 1.5.dp else 1.dp,
                    color = primaryColor.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (thermal.cpuTempCelsius != null) "Nhiệt độ CPU / SoC" else "Nhiệt độ Pin / Thân máy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f°C", thermal.primaryTempCelsius),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 38.sp
                                ),
                                color = primaryColor
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = primaryColor.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.isThermalAlertActive) Icons.Filled.LocalFireDepartment else Icons.Filled.DeviceThermostat,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = thermal.osThermalStatusVi,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = primaryColor
                                )
                            }
                        }
                    }

                    // Real-time Canvas Waveform
                    ThermalWaveformChart(
                        points = state.thermalHistory,
                        limitCelsius = state.settings.thermalLimitCelsius
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ThermalStatPill(
                            label = "Pin",
                            value = String.format(Locale.US, "%.1f°C", thermal.batteryTempCelsius)
                        )
                        ThermalStatPill(
                            label = "CPU",
                            value = thermal.cpuTempCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "N/A"
                        )
                        ThermalStatPill(
                            label = "GPU",
                            value = thermal.gpuTempCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "N/A"
                        )
                        ThermalStatPill(
                            label = "Dự phòng nhiệt",
                            value = thermal.thermalHeadroom?.let { "${(it * 100).roundToInt()}%" } ?: "Ổn định"
                        )
                    }
                }
            }
        }

        // Auto Thermal Protection Controls
        item {
            SectionHeader(
                title = "Bảo vệ quá nhiệt tự động",
                icon = Icons.Filled.Shield,
                subtitle = "Ngăn tụt xung & bảo vệ tuổi thọ pin khi ép xung"
            )
        }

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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tự hạ xung khi vượt ngưỡng",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tự chuyển hồ sơ Ép xung / Tăng tốc về Cân bằng nếu cảm biến vượt ngưỡng cài đặt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = state.settings.autoThermalProtect,
                            onCheckedChange = onAutoProtectToggle,
                            modifier = Modifier.testTag("auto_thermal_protect_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ngưỡng cảnh báo nhiệt độ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${limitSlider.roundToInt()}°C",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Slider(
                        value = limitSlider,
                        onValueChange = { limitSlider = it },
                        onValueChangeFinished = { onThermalLimitChange(limitSlider.roundToInt().toFloat()) },
                        valueRange = 36f..52f,
                        steps = 15,
                        modifier = Modifier.testTag("thermal_limit_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.error,
                            activeTrackColor = MaterialTheme.colorScheme.error
                        )
                    )
                }
            }
        }

        // Battery & Power Status Card
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = if (thermal.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Pin ${thermal.batteryLevel}% • ${if (thermal.isCharging) "Đang sạc" else "Đang xả pin"}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Điện áp: ${thermal.batteryVoltageMv} mV • Tình trạng: ${thermal.batteryHealthVi}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // All Hardware Thermal Sensors List
        item {
            SectionHeader(
                title = "Cảm biến nhiệt độ phần cứng (${thermal.sensors.size})",
                icon = Icons.Filled.Sensors,
                subtitle = "Đọc trực tiếp từ BatteryManager & /sys/class/thermal"
            )
        }

        items(thermal.sensors, key = { it.rawType + it.name }) { sensor ->
            val sColor = temperatureColor(sensor.tempCelsius, state.settings.thermalLimitCelsius)
            val progress = ((sensor.tempCelsius - 20f) / 45f).coerceIn(0.05f, 1f)

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sensor.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = sensor.rawType,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.1f°C", sensor.tempCelsius),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = sColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = sColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }
        }
    }
}

@Composable
private fun ThermalStatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
