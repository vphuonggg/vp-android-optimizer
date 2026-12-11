package com.example.data.system

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isEnabled: Boolean,
    val sizeBytes: Long,
    val safetyLevel: SafetyLevel,
    val safetyReasonVi: String,
    val lastTimeUsedMillis: Long,
    val foregroundMinutes30d: Long,
    val isUnused30Days: Boolean
)

data class DebloatActionResult(
    val success: Boolean,
    val requiresUserConfirmationIntent: Boolean = false,
    val requiresSettingsRedirect: Boolean = false,
    val messageVi: String,
    val adbCommand: String
)

class PackageDebloatManager(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun scanInstalledApps(
        hasPrivilegedShell: Boolean,
        privilegedRunner: (suspend (String) -> ShellResult)? = null
    ): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val appMap = LinkedHashMap<String, ApplicationInfo>()

        runCatching {
            val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
            installed.forEach { info -> appMap[info.packageName] = info }
        }

        // Also query launchable activities to guarantee full visibility under Android 11+ <queries>
        runCatching {
            val mainIntent = Intent(Intent.ACTION_MAIN, null)
            val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
            activities.forEach { resolve ->
                val info = resolve.activityInfo?.applicationInfo ?: return@forEach
                appMap.putIfAbsent(info.packageName, info)
            }
        }

        // If Root or ADB Wi-Fi shell is available, also enumerate full package list via pm
        if (hasPrivilegedShell && privilegedRunner != null) {
            val shell = privilegedRunner("pm list packages")
            if (shell.success) {
                shell.stdout.lineSequence()
                    .map { it.removePrefix("package:").trim() }
                    .filter { it.isNotBlank() && !appMap.containsKey(it) }
                    .forEach { pkg ->
                        runCatching {
                            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                            } else {
                                @Suppress("DEPRECATION")
                                pm.getApplicationInfo(pkg, 0)
                            }
                            appMap[pkg] = info
                        }
                    }
            }
        }

        val usageMap = queryUsageStats30Days()
        val now = System.currentTimeMillis()
        val thirtyDaysMs = TimeUnit.DAYS.toMillis(30)
        val hasUsageAccess = hasUsageStatsPermission()

        appMap.values
            .filter { it.packageName != selfPkg }
            .map { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val label = runCatching { pm.getApplicationLabel(info).toString() }
                    .getOrDefault(info.packageName)
                val apkSize = runCatching {
                    info.sourceDir?.let { File(it).length() } ?: 0L
                }.getOrDefault(0L)

                val classification = BloatwareClassifier.classify(
                    packageName = info.packageName,
                    isSystemApp = isSystem,
                    selfPackageName = selfPkg
                )

                val stat = usageMap[info.packageName]
                val lastUsed = stat?.first ?: 0L
                val fgMinutes = stat?.second ?: 0L
                val isUnused = if (hasUsageAccess) {
                    lastUsed == 0L || (now - lastUsed) > thirtyDaysMs || fgMinutes < 1L
                } else {
                    classification.safetyLevel == SafetyLevel.SAFE
                }

                InstalledAppItem(
                    packageName = info.packageName,
                    appName = label,
                    isSystemApp = isSystem,
                    isEnabled = info.enabled,
                    sizeBytes = apkSize,
                    safetyLevel = classification.safetyLevel,
                    safetyReasonVi = classification.reasonVi,
                    lastTimeUsedMillis = lastUsed,
                    foregroundMinutes30d = fgMinutes,
                    isUnused30Days = isUnused
                )
            }
            .sortedWith(
                compareBy<InstalledAppItem>(
                    {
                        when (it.safetyLevel) {
                            SafetyLevel.SAFE -> 0
                            SafetyLevel.USER -> if (it.isUnused30Days) 1 else 2
                            SafetyLevel.CAUTION -> 3
                            SafetyLevel.CORE -> 4
                        }
                    },
                    { -it.sizeBytes },
                    { it.appName.lowercase() }
                )
            )
    }

    fun isPackageInstalledAndEnabled(packageName: String): Boolean {
        val pm = context.packageManager
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            info.enabled
        }.getOrDefault(false)
    }

    suspend fun debloatPackage(
        app: InstalledAppItem,
        channelLabel: String?,
        privilegedRunner: (suspend (String) -> ShellResult)?
    ): DebloatActionResult {
        val adbCmd = RootShellExecutor.buildAdbUninstallCommand(app.packageName)
        if (privilegedRunner != null && channelLabel != null) {
            val result = privilegedRunner("pm uninstall -k --user 0 ${app.packageName}")
            if (result.success) {
                return DebloatActionResult(
                    success = true,
                    messageVi = "Đã gỡ bỏ \"${app.appName}\" cho người dùng hiện tại qua $channelLabel và lưu vào danh sách khôi phục.",
                    adbCommand = adbCmd
                )
            }
            val disableRes = privilegedRunner("pm disable-user --user 0 ${app.packageName}")
            if (disableRes.success) {
                return DebloatActionResult(
                    success = true,
                    messageVi = "Đã vô hiệu hóa \"${app.appName}\" qua $channelLabel và lưu vào danh sách khôi phục.",
                    adbCommand = RootShellExecutor.buildAdbDisableCommand(app.packageName)
                )
            }
            return DebloatActionResult(
                success = false,
                messageVi = "$channelLabel không thể gỡ gói này (${result.stderr.ifBlank { disableRes.stderr }}).",
                adbCommand = adbCmd
            )
        }

        return if (!app.isSystemApp) {
            DebloatActionResult(
                success = true,
                requiresUserConfirmationIntent = true,
                messageVi = "Mở hộp thoại gỡ cài đặt Android cho \"${app.appName}\" và ghi vào danh sách khôi phục.",
                adbCommand = adbCmd
            )
        } else {
            DebloatActionResult(
                success = true,
                requiresSettingsRedirect = true,
                messageVi = "Đã lưu \"${app.appName}\" vào danh sách Debloat. Kết nối ADB Wi-Fi để gỡ tự động hoặc Tắt ngay trong Cài đặt.",
                adbCommand = adbCmd
            )
        }
    }

    suspend fun restorePackage(
        packageName: String,
        appName: String,
        channelLabel: String?,
        privilegedRunner: (suspend (String) -> ShellResult)?
    ): DebloatActionResult {
        val restoreCmd = RootShellExecutor.buildAdbRestoreCommand(packageName)
        if (privilegedRunner != null && channelLabel != null) {
            val res = privilegedRunner(
                "cmd package install-existing $packageName; pm enable $packageName"
            )
            if (res.success || isPackageInstalledAndEnabled(packageName)) {
                return DebloatActionResult(
                    success = true,
                    messageVi = "Đã khôi phục thành công \"$appName\" qua $channelLabel!",
                    adbCommand = restoreCmd
                )
            }
            return DebloatActionResult(
                success = false,
                messageVi = "Không thể khôi phục qua $channelLabel (${res.stderr}). Thử khôi phục thủ công hoặc qua ADB.",
                adbCommand = restoreCmd
            )
        }

        return DebloatActionResult(
            success = true,
            requiresSettingsRedirect = true,
            messageVi = "Mở trang khôi phục / kích hoạt lại cho \"$appName\". Kết nối ADB Wi-Fi hoặc dùng lệnh khôi phục 1 chạm.",
            adbCommand = restoreCmd
        )
    }

    private fun queryUsageStats30Days(): Map<String, Pair<Long, Long>> {
        if (!hasUsageStatsPermission()) return emptyMap()
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val start = end - TimeUnit.DAYS.toMillis(30)
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, start, end)
                ?: return emptyMap()

            val result = HashMap<String, Pair<Long, Long>>()
            stats.forEach { stat ->
                val pkg = stat.packageName ?: return@forEach
                val prev = result[pkg]
                val lastUsed = maxOf(prev?.first ?: 0L, stat.lastTimeUsed)
                val fgMinutes = (prev?.second ?: 0L) + TimeUnit.MILLISECONDS.toMinutes(stat.totalTimeInForeground)
                result[pkg] = Pair(lastUsed, fgMinutes)
            }
            result
        }.getOrDefault(emptyMap())
    }
}
