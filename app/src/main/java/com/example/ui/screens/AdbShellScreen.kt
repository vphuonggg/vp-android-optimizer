package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.system.ShellLogEntry
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.OptimizerUiState

private val quickShellCommands = listOf(
    "id" to "Kiểm tra quyền (id)",
    "getprop debug.hwui.renderer" to "Kiểm tra Render",
    "pm list packages -3" to "App người dùng",
    "dumpsys battery" to "Trạng thái Pin",
    "uname -a" to "Kernel Linux"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdbShellScreen(
    state: OptimizerUiState,
    onConnectAdbWifi: (String, String) -> Unit,
    onDisconnectAdbWifi: () -> Unit,
    onRunShellCommand: (String) -> Unit,
    onClearShellLogs: () -> Unit,
    onGrantAdvancedPermissions: () -> Unit,
    onCopyGrantScript: () -> Unit,
    onEnableTcp5555Root: () -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenSourceInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val env = state.adbEnv
    var hostInput by rememberSaveable(state.settings.savedAdbHost) {
        mutableStateOf(state.settings.savedAdbHost)
    }
    var portInput by rememberSaveable(state.settings.savedAdbPort) {
        mutableStateOf(state.settings.savedAdbPort.toString())
    }
    var commandInput by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Real-time Privilege & Debugging Environment Status
        item {
            SectionHeader(
                title = "Quyền ADB, Shell & Gỡ lỗi Wi-Fi",
                icon = Icons.Filled.Security,
                subtitle = "Kênh đang dùng: ${env.activeMode.labelVi} • IP Wi-Fi: ${env.localWifiIp}"
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (env.hasPrivilegedShell) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusChipItem("Tùy chọn NPT", env.isDeveloperOptionsEnabled)
                        StatusChipItem("Gỡ lỗi USB", env.isUsbDebuggingEnabled)
                        StatusChipItem("Gỡ lỗi Wi-Fi", env.isWirelessDebuggingEnabled)
                        StatusChipItem("Root (su)", env.isRootAvailable)
                        StatusChipItem("ADB Wi-Fi TCP", env.isAdbWifiConnected)
                        StatusChipItem("Thống kê app", state.hasUsageStatsAccess)
                        StatusChipItem("WRITE_SECURE", env.hasWriteSecureSettings)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenWirelessDebugging,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("open_wifi_debug_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wifi,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mở Gỡ lỗi Wi-Fi", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onOpenDeveloperOptions,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("open_dev_settings_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeveloperMode,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tùy chọn NPT", maxLines = 1)
                        }
                    }

                    if (env.isShizukuInstalled) {
                        OutlinedButton(
                            onClick = onOpenShizuku,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_shizuku_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text("Phát hiện Shizuku đã cài đặt — Mở ứng dụng Shizuku")
                        }
                    }
                }
            }
        }

        // ADB over Wi-Fi Connection Card
        item {
            SectionHeader(
                title = "Kết nối Gỡ lỗi không dây (ADB Wi-Fi)",
                icon = Icons.Filled.Wifi,
                subtitle = "Chạy Debloat tự động & đổi đồ họa Vulkan/OpenGL không cần Root"
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Hướng dẫn nhanh:\n1. Vào Tùy chọn nhà phát triển → bật Gỡ lỗi không dây (Wireless Debugging).\n2. Xem Địa chỉ IP & Cổng (hoặc chạy \"adb tcpip 5555\" một lần qua cáp).\n3. Nhập IP/Cổng bên dưới → bấm Kết nối và chọn \"Cho phép\" trên hộp thoại Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (env.isAdbWifiConnected) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Đã kết nối ADB Wi-Fi: ${env.connectedAdbEndpoint}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    if (env.adbDeviceBanner.isNotBlank()) {
                                        Text(
                                            text = env.adbDeviceBanner,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick IP fill chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { hostInput = "127.0.0.1" },
                            label = { Text("127.0.0.1 (Nội bộ)", style = MaterialTheme.typography.labelSmall) }
                        )
                        if (env.localWifiIp != "127.0.0.1") {
                            AssistChip(
                                onClick = { hostInput = env.localWifiIp },
                                label = { Text(env.localWifiIp, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        AssistChip(
                            onClick = { portInput = "5555" },
                            label = { Text(":5555", style = MaterialTheme.typography.labelSmall) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("Địa chỉ IP") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("adb_host_input")
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it.filter { ch -> ch.isDigit() }.take(5) },
                            label = { Text("Cổng") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("adb_port_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!env.isAdbWifiConnected) {
                            Button(
                                onClick = { onConnectAdbWifi(hostInput, portInput) },
                                enabled = !state.isConnectingAdb,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("adb_connect_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                if (state.isConnectingAdb) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Đang kết nối...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Kết nối ADB Wi-Fi", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onDisconnectAdbWifi,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("adb_disconnect_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LinkOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ngắt kết nối ADB")
                            }
                        }

                        if (env.isRootAvailable) {
                            OutlinedButton(
                                onClick = onEnableTcp5555Root,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("enable_tcp5555_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text("Mở :5555")
                            }
                        }
                    }

                    // 1-Tap Advanced Permissions Granting
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onGrantAdvancedPermissions,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("grant_advanced_perms_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = if (env.hasPrivilegedShell) "Cấp quyền nâng cao 1 chạm" else "Sao chép lệnh cấp quyền",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onCopyGrantScript,
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("copy_grant_script_button"),
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Sao chép script",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        // Interactive Shell Console
        item {
            SectionHeader(
                title = "Cửa sổ dòng lệnh Shell / ADB",
                icon = Icons.Filled.Terminal,
                subtitle = "Thực thi trực tiếp qua ${env.activeMode.labelVi}",
                trailing = if (state.shellLogs.isNotEmpty()) {
                    {
                        TextButton(onClick = onClearShellLogs) {
                            Text("Xóa log")
                        }
                    }
                } else null
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickShellCommands) { (cmd, label) ->
                        AssistChip(
                            onClick = {
                                commandInput = cmd
                                onRunShellCommand(cmd)
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        placeholder = {
                            Text(
                                text = "Ví dụ: pm list packages -s",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shell_command_input"),
                        trailingIcon = {
                            if (commandInput.isNotEmpty()) {
                                IconButton(onClick = { commandInput = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Xóa lệnh")
                                }
                            }
                        }
                    )

                    Button(
                        onClick = {
                            if (commandInput.isNotBlank()) {
                                onRunShellCommand(commandInput)
                            }
                        },
                        enabled = !state.isRunningShell && commandInput.isNotBlank(),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("run_shell_button"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        if (state.isRunningShell) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Chạy lệnh Shell"
                            )
                        }
                    }
                }

                // Terminal Output Box
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.shellLogs.isEmpty()) {
                            Text(
                                text = "$ Sẵn sàng nhận lệnh Shell (${env.activeMode.labelVi})...\nChọn lệnh nhanh phía trên hoặc nhập lệnh để thực thi trực tiếp.",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.shellLogs.take(8).forEach { entry ->
                                ShellLogBlock(entry)
                            }
                        }
                    }
                }
            }
        }

        // Open-Source Footer Banner
        item {
            Surface(
                onClick = onOpenSourceInfo,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_source_card_button"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VP Android Optimizer • Mã nguồn mở (MIT)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "100% minh bạch, xử lý cục bộ trên máy, không quảng cáo, không theo dõi. Chạm để xem giấy phép MIT.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChipItem(label: String, active: Boolean) {
    val bg = if (active) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (active) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = if (active) "✓ $label" else "○ $label",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ShellLogBlock(entry: ShellLogEntry) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$ ${entry.command}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = entry.channel,
                style = MaterialTheme.typography.labelSmall,
                color = if (entry.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
            )
        }
        Text(
            text = entry.output,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
            color = if (entry.success) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
        )
    }
}
