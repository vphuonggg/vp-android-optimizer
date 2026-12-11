package com.example.data.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface

enum class ShellPrivilegeMode(val labelVi: String) {
    ROOT("ROOT (uid=0)"),
    ADB_WIFI("ADB WI-FI (shell)"),
    STANDARD("TIÊU CHUẨN")
}

data class AdbEnvironmentStatus(
    val isDeveloperOptionsEnabled: Boolean = false,
    val isUsbDebuggingEnabled: Boolean = false,
    val isWirelessDebuggingEnabled: Boolean = false,
    val isRootAvailable: Boolean = false,
    val isAdbWifiConnected: Boolean = false,
    val connectedAdbEndpoint: String? = null,
    val adbDeviceBanner: String = "",
    val hasWriteSecureSettings: Boolean = false,
    val isShizukuInstalled: Boolean = false,
    val localWifiIp: String = "127.0.0.1"
) {
    val activeMode: ShellPrivilegeMode
        get() = when {
            isRootAvailable -> ShellPrivilegeMode.ROOT
            isAdbWifiConnected -> ShellPrivilegeMode.ADB_WIFI
            else -> ShellPrivilegeMode.STANDARD
        }

    val hasPrivilegedShell: Boolean
        get() = isRootAvailable || isAdbWifiConnected
}

data class ShellLogEntry(
    val id: Long = System.nanoTime(),
    val command: String,
    val channel: String,
    val output: String,
    val success: Boolean,
    val timestampMillis: Long = System.currentTimeMillis()
)

class AdbWirelessShellManager(private val context: Context) {

    private val adbClient = AdbTcpClient(context.applicationContext)

    suspend fun inspectEnvironment(rootCached: Boolean? = null): AdbEnvironmentStatus =
        withContext(Dispatchers.IO) {
            val cr = context.contentResolver
            val devEnabled = runCatching {
                Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
            }.getOrDefault(false)

            val usbAdbEnabled = runCatching {
                Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1
            }.getOrDefault(false)

            val wifiAdbEnabled = runCatching {
                Settings.Global.getInt(cr, "adb_wifi_enabled", 0) == 1
            }.getOrDefault(false)

            val writeSecure = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_SECURE_SETTINGS
            ) == PackageManager.PERMISSION_GRANTED

            val shizukuInstalled = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(
                        "moe.shizuku.privileged.api",
                        PackageManager.PackageInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
                }
                true
            }.getOrDefault(false)

            val hasRoot = rootCached ?: RootShellExecutor.checkRootAccess()
            val localIp = resolveLocalIpv4Address()

            val endpoint = if (adbClient.isConnected) {
                "${adbClient.connectedHost}:${adbClient.connectedPort}"
            } else {
                null
            }

            AdbEnvironmentStatus(
                isDeveloperOptionsEnabled = devEnabled,
                isUsbDebuggingEnabled = usbAdbEnabled,
                isWirelessDebuggingEnabled = wifiAdbEnabled,
                isRootAvailable = hasRoot,
                isAdbWifiConnected = adbClient.isConnected,
                connectedAdbEndpoint = endpoint,
                adbDeviceBanner = adbClient.deviceBanner,
                hasWriteSecureSettings = writeSecure,
                isShizukuInstalled = shizukuInstalled,
                localWifiIp = localIp
            )
        }

    suspend fun connectAdbWifi(host: String, port: Int): AdbConnectionResult =
        adbClient.connect(host, port)

    suspend fun disconnectAdbWifi() = adbClient.disconnect()

    fun isAdbWifiConnected(): Boolean = adbClient.isConnected

    /**
     * Executes a shell command using the highest available privilege:
     * 1. Root (`su -c`)
     * 2. Active ADB Wi-Fi TCP session (`OPEN shell:...`)
     * 3. Local Android `/system/bin/sh -c`
     */
    suspend fun executeBestAvailableShell(
        command: String,
        hasRoot: Boolean
    ): Pair<String, ShellResult> = withContext(Dispatchers.IO) {
        when {
            hasRoot -> {
                "Root (su)" to RootShellExecutor.runRootCommand(command)
            }

            adbClient.isConnected -> {
                "ADB Wi-Fi" to adbClient.runShellCommand(command)
            }

            else -> {
                "Local sh" to runLocalUnprivilegedShell(command)
            }
        }
    }

    /**
     * Executes a privileged command ONLY via Root or ADB Wi-Fi (never silently fakes via unprivileged sh).
     */
    suspend fun executePrivilegedCommand(
        command: String,
        hasRoot: Boolean
    ): ShellResult = withContext(Dispatchers.IO) {
        when {
            hasRoot -> RootShellExecutor.runRootCommand(command)
            adbClient.isConnected -> adbClient.runShellCommand(command)
            else -> ShellResult(
                success = false,
                stdout = "",
                stderr = "Cần kết nối ADB Wi-Fi hoặc quyền Root để thực thi lệnh đặc quyền.",
                exitCode = -1
            )
        }
    }

    suspend fun grantAdvancedAppPermissions(hasRoot: Boolean): ShellResult {
        val pkg = context.packageName
        val cmd = "appops set $pkg GET_USAGE_STATS allow; pm grant $pkg android.permission.WRITE_SECURE_SETTINGS"
        return executePrivilegedCommand(cmd, hasRoot)
    }

    suspend fun enableAdbTcp5555ViaRoot(): ShellResult {
        return RootShellExecutor.runRootCommand(
            "setprop service.adb.tcp.port 5555 && stop adbd && start adbd"
        )
    }

    fun buildGrantPermissionsAdbScript(): String {
        val pkg = context.packageName
        return buildString {
            appendLine("# Cấp quyền nâng cao cho VP Android Optimizer qua ADB")
            appendLine("adb shell appops set $pkg GET_USAGE_STATS allow")
            appendLine("adb shell pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
            appendLine("# (Tùy chọn) Mở cổng ADB Wi-Fi 5555 để dùng không cần cáp:")
            append("adb tcpip 5555")
        }
    }

    private fun runLocalUnprivilegedShell(command: String): ShellResult = runCatching {
        val process = ProcessBuilder("/system/bin/sh", "-c", command).start()
        val stdout = process.inputStream.bufferedReader().use { it.readText().trim() }
        val stderr = process.errorStream.bufferedReader().use { it.readText().trim() }
        val code = process.waitFor()
        ShellResult(
            success = code == 0,
            stdout = stdout,
            stderr = stderr,
            exitCode = code
        )
    }.getOrElse { ex ->
        ShellResult(
            success = false,
            stdout = "",
            stderr = ex.message ?: "Không thể chạy shell cục bộ",
            exitCode = -1
        )
    }

    private fun resolveLocalIpv4Address(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<String, String>>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses?.toList().orEmpty()
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        candidates.add(iface.name to ip)
                    }
                }
            }
            candidates.firstOrNull { it.first.startsWith("wlan") }?.second
                ?: candidates.firstOrNull()?.second
                ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }
}
