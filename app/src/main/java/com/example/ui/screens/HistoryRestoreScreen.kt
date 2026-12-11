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
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DebloatedAppEntity
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatBytesVi
import com.example.ui.components.formatTimestampVi
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.OptimizerUiState

@Composable
fun HistoryRestoreScreen(
    state: OptimizerUiState,
    onRestoreApp: (DebloatedAppEntity) -> Unit,
    onRestoreAllActive: () -> Unit,
    onCopyRestoreCommand: (DebloatedAppEntity) -> Unit,
    onToggleRestoredFlag: (DebloatedAppEntity) -> Unit,
    onRemoveEntry: (DebloatedAppEntity) -> Unit,
    onClearRestored: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Danh sách đã Debloat & Khôi phục",
                        icon = Icons.Filled.History,
                        subtitle = "Mọi ứng dụng đã gỡ/tắt đều được lưu cục bộ để khôi phục khi cần"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SummaryBadge(
                            label = "Đang gỡ / tắt",
                            value = "${state.activeDebloatedCount} ứng dụng",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBadge(
                            label = "Dung lượng gọn hơn",
                            value = formatBytesVi(state.totalReclaimedBytes),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (state.activeDebloatedCount > 0) {
                        Button(
                            onClick = onRestoreAllActive,
                            enabled = !state.isBatchRestoring,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("batch_restore_all_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    state.isBatchRestoring -> "Đang khôi phục hàng loạt..."
                                    state.hasPrivilegedShell -> "Khôi phục tất cả (${state.activeDebloatedCount}) qua ${state.adbEnv.activeMode.labelVi}"
                                    else -> "Sao chép script khôi phục tất cả (${state.activeDebloatedCount})"
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    if (state.debloatedHistory.any { it.isRestored }) {
                        TextButton(
                            onClick = onClearRestored,
                            modifier = Modifier.testTag("clear_restored_button")
                        ) {
                            Text("Xóa các mục đã khôi phục khỏi danh sách")
                        }
                    }
                }
            }
        }

        if (state.debloatedHistory.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestorePage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Chưa có ứng dụng nào được Debloat",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Khi bạn gỡ ứng dụng thừa hoặc chạy Debloat tự động ở tab \"Gỡ thừa\", danh sách và lệnh khôi phục 1 chạm sẽ tự động xuất hiện tại đây.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.debloatedHistory, key = { it.packageName }) { item ->
                val isLiveEnabled = state.packageLiveStatus[item.packageName] ?: false
                DebloatedHistoryCard(
                    entity = item,
                    isLiveEnabled = isLiveEnabled,
                    hasRoot = state.hasPrivilegedShell,
                    onRestore = { onRestoreApp(item) },
                    onCopyAdb = { onCopyRestoreCommand(item) },
                    onToggleMarkedRestored = { onToggleRestoredFlag(item) },
                    onDeleteEntry = { onRemoveEntry(item) }
                )
            }
        }
    }
}

@Composable
private fun SummaryBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DebloatedHistoryCard(
    entity: DebloatedAppEntity,
    isLiveEnabled: Boolean,
    hasRoot: Boolean,
    onRestore: () -> Unit,
    onCopyAdb: () -> Unit,
    onToggleMarkedRestored: () -> Unit,
    onDeleteEntry: () -> Unit
) {
    val statusColor = when {
        entity.isRestored || isLiveEnabled -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val statusText = when {
        entity.isRestored -> "Đã khôi phục"
        isLiveEnabled -> "Đang bật trên máy"
        else -> "Đã gỡ / Đang tắt"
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entity.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = entity.packageName,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDeleteEntry,
                    modifier = Modifier.testTag("delete_history_${entity.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = stringResource(R.string.cd_delete_history),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "${entity.method} • ${formatBytesVi(entity.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Thời gian: ${formatTimestampVi(entity.debloatedAtMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRestore,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("restore_app_${entity.packageName}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = stringResource(R.string.cd_restore_app),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasRoot) "Khôi phục ngay" else if (entity.isSystemApp) "Mở khôi phục" else "Cài lại",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onCopyAdb,
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("copy_restore_adb_${entity.packageName}"),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_command),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ADB", style = MaterialTheme.typography.labelMedium)
                }

                IconButton(
                    onClick = onToggleMarkedRestored,
                    modifier = Modifier.testTag("toggle_restored_${entity.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircleOutline,
                        contentDescription = "Đánh dấu đã khôi phục",
                        tint = if (entity.isRestored) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
