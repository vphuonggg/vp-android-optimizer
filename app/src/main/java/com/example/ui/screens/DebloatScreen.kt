package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.system.InstalledAppItem
import com.example.data.system.SafetyLevel
import com.example.ui.components.formatBytesVi
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.AutoDebloatPreset
import com.example.viewmodel.DebloatFilter
import com.example.viewmodel.OptimizerUiState

@Composable
fun DebloatScreen(
    state: OptimizerUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (DebloatFilter) -> Unit,
    onDebloatApp: (InstalledAppItem) -> Unit,
    onRunAutoDebloat: (List<InstalledAppItem>) -> Unit,
    onCopyAdbCommand: (InstalledAppItem) -> Unit,
    onCopyBatchSafeScript: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onNavigateToAdbShell: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingConfirmApp by remember { mutableStateOf<InstalledAppItem?>(null) }
    var selectedPreset by remember { mutableStateOf(AutoDebloatPreset.LITE_ROM) }
    var showAutoDebloatDialog by remember { mutableStateOf(false) }

    val autoCandidates = remember(state.installedApps, selectedPreset) {
        state.candidatesForPreset(selectedPreset)
    }

    // Single App Confirmation Dialog
    pendingConfirmApp?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingConfirmApp = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            title = { Text("Xác nhận gỡ \"${app.appName}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = app.safetyReasonVi, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Gói: ${app.packageName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (state.hasPrivilegedShell) {
                            "Ứng dụng sẽ được gỡ trực tiếp qua ${state.adbEnv.activeMode.labelVi} và lưu sẵn trong mục Khôi phục."
                        } else if (app.isSystemApp) {
                            "Chưa kết nối ADB Wi-Fi / Root: ứng dụng sẽ lưu vào mục Khôi phục kèm lệnh ADB và mở Cài đặt ứng dụng để Tắt ngay."
                        } else {
                            "Android sẽ hiển thị hộp thoại gỡ cài đặt và lưu lịch sử để bạn cài lại bất cứ lúc nào."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = app
                        pendingConfirmApp = null
                        onDebloatApp(target)
                    },
                    modifier = Modifier.testTag("confirm_debloat_button")
                ) {
                    Text("Tiếp tục gỡ")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmApp = null }) {
                    Text("Hủy bỏ")
                }
            }
        )
    }

    // Automatic Debloat Review & Execution Checklist Dialog
    if (showAutoDebloatDialog) {
        val checkedMap = remember(autoCandidates) {
            mutableStateMapOf<String, Boolean>().apply {
                autoCandidates.forEach { put(it.packageName, true) }
            }
        }
        val selectedApps = autoCandidates.filter { checkedMap[it.packageName] == true }
        val totalSize = selectedApps.sumOf { it.sizeBytes }

        AlertDialog(
            onDismissRequest = { showAutoDebloatDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            title = { Text("Debloat Tự Động (${selectedApps.size} ứng dụng)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Chế độ: ${selectedPreset.labelVi} • Dự kiến gọn ~${formatBytesVi(totalSize)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!state.hasPrivilegedShell) {
                        Text(
                            text = "Lưu ý: Chưa kết nối ADB Wi-Fi hoặc Root. Bấm nút bên dưới để sao chép trọn bộ script ADB hoặc vào tab ADB/Shell kết nối không dây để gỡ tự động 100%.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    } else {
                        Text(
                            text = "Sẽ tự động gỡ tuần tự qua ${state.adbEnv.activeMode.labelVi} và lưu toàn bộ vào danh sách Khôi phục. Bỏ tích các ứng dụng bạn muốn giữ lại:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (autoCandidates.isEmpty()) {
                        Text(
                            text = "Không phát hiện ứng dụng thừa nào thuộc cấu hình này — máy bạn đã rất gọn!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(autoCandidates, key = { it.packageName }) { item ->
                                val isChecked = checkedMap[item.packageName] == true
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checkedMap[item.packageName] = it }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.appName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.packageName} • ${formatBytesVi(item.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAutoDebloatDialog = false
                        onRunAutoDebloat(selectedApps)
                    },
                    enabled = selectedApps.isNotEmpty(),
                    modifier = Modifier.testTag("run_auto_debloat_confirm_button")
                ) {
                    Text(if (state.hasPrivilegedShell) "Chạy tự động" else "Tạo Script ADB")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoDebloatDialog = false }) {
                    Text("Đóng")
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Search Bar
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("debloat_search_input"),
            placeholder = { Text("Tìm tên ứng dụng hoặc mã gói...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_search)
                )
            },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_clear_search)
                        )
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DebloatFilter.entries) { filter ->
                val count = when (filter) {
                    DebloatFilter.RECOMMENDED -> state.recommendedDebloatCount
                    DebloatFilter.SAFE_BLOAT -> state.safeBloatCount
                    DebloatFilter.UNUSED -> state.unusedAppCount
                    DebloatFilter.OPTIONAL -> state.optionalOemCount
                    DebloatFilter.USER -> state.installedApps.count { !it.isSystemApp }
                }
                FilterChip(
                    selected = state.debloatFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text("${filter.labelVi} ($count)") },
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (state.isScanningApps) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Đang quét danh sách ứng dụng hệ thống & người dùng...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val filtered = state.filteredApps
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Automatic Smart Debloat Hero Card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Debloat Tự Động • Chuẩn ROM nhẹ",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                TextButton(
                                    onClick = onNavigateToHistory,
                                    modifier = Modifier.testTag("open_history_from_debloat")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Đã gỡ (${state.activeDebloatedCount})")
                                }
                            }

                            // Preset Selector Row
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AutoDebloatPreset.entries) { preset ->
                                    FilterChip(
                                        selected = selectedPreset == preset,
                                        onClick = { selectedPreset = preset },
                                        label = { Text(preset.labelVi, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("auto_preset_${preset.name.lowercase()}")
                                    )
                                }
                            }

                            Text(
                                text = selectedPreset.subtitleVi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (state.autoDebloatProgress.isRunning) {
                                val prog = state.autoDebloatProgress
                                val ratio = if (prog.totalCount > 0) {
                                    prog.currentIndex.toFloat() / prog.totalCount.toFloat()
                                } else 0f
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Đang debloat tự động (${prog.currentIndex}/${prog.totalCount}): ${prog.currentAppName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(99.dp)),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showAutoDebloatDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("open_auto_debloat_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary
                                        ),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Debloat tự động (${autoCandidates.size})",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }

                                    if (!state.hasPrivilegedShell) {
                                        OutlinedButton(
                                            onClick = onNavigateToAdbShell,
                                            modifier = Modifier
                                                .height(44.dp)
                                                .testTag("go_adb_from_debloat_button"),
                                            shape = MaterialTheme.shapes.small,
                                            contentPadding = PaddingValues(horizontal = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Wifi,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("ADB Wi-Fi")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Lite-ROM System Protection Banner
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Chế độ ROM nhẹ: đã tự động bảo vệ & ẩn ${state.protectedCoreCount} gói hệ thống thiết yếu (Nghe gọi, Tin nhắn, Camera, Bàn phím, Cài đặt, lõi Android).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Usage stats helper banner
                if (!state.hasUsageStatsAccess) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QueryStats,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Phát hiện ứng dụng 30 ngày không dùng",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Cấp quyền Truy cập dữ liệu sử dụng để lọc chính xác app bỏ không.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = onRequestUsageAccess,
                                    modifier = Modifier.testTag("grant_usage_access_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("Cấp quyền")
                                }
                            }
                        }
                    }
                }

                // Batch ADB export helper for non-privileged users
                if (!state.hasPrivilegedShell && state.safeBloatCount > 0) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Xuất Script ADB thủ công",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Sao chép toàn bộ lệnh gỡ ${state.safeBloatCount} gói thừa an toàn.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = onCopyBatchSafeScript,
                                    modifier = Modifier.testTag("export_batch_adb_button"),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text("Sao chép")
                                }
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = if (state.searchQuery.isNotBlank()) {
                                        "Không tìm thấy ứng dụng khớp từ khóa"
                                    } else {
                                        "Máy đã gọn chuẩn ROM nhẹ!"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (state.searchQuery.isNotBlank()) {
                                        "Thử xóa từ khóa hoặc chuyển sang tab \"App đã cài\"."
                                    } else {
                                        "Không phát hiện ứng dụng rác thừa nào ở mục này. Toàn bộ ${state.protectedCoreCount} gói hệ thống thiết yếu đang được bảo vệ an toàn."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.packageName }) { app ->
                        DebloatAppCard(
                            app = app,
                            hasPrivilegedShell = state.hasPrivilegedShell,
                            onRequestDebloat = {
                                if (app.safetyLevel == SafetyLevel.CAUTION || app.isSystemApp) {
                                    pendingConfirmApp = app
                                } else {
                                    onDebloatApp(app)
                                }
                            },
                            onCopyAdb = { onCopyAdbCommand(app) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DebloatAppCard(
    app: InstalledAppItem,
    hasPrivilegedShell: Boolean,
    onRequestDebloat: () -> Unit,
    onCopyAdb: () -> Unit
) {
    val badgeColor = when (app.safetyLevel) {
        SafetyLevel.SAFE -> MaterialTheme.colorScheme.secondary
        SafetyLevel.CAUTION -> MaterialTheme.colorScheme.tertiary
        SafetyLevel.USER -> MaterialTheme.colorScheme.primary
        SafetyLevel.CORE -> MaterialTheme.colorScheme.error
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatBytesVi(app.sizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = app.safetyLevel.labelVi,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (app.isSystemApp) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "Hệ thống",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (app.isUnused30Days && app.safetyLevel != SafetyLevel.CORE) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "Ít dùng",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = app.safetyReasonVi,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (app.safetyLevel == SafetyLevel.CORE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Đã khóa bảo vệ hệ thống",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Button(
                        onClick = onRequestDebloat,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("debloat_action_${app.packageName}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (app.safetyLevel == SafetyLevel.SAFE) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_debloat_app),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                hasPrivilegedShell -> "Debloat ngay"
                                app.isSystemApp -> "Tắt / Debloat"
                                else -> "Gỡ ứng dụng"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onCopyAdb,
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("copy_adb_${app.packageName}"),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_command),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ADB", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
