package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.DebloatedAppEntity
import com.example.data.local.OptimizerPreferences
import com.example.data.local.PerformanceProfile
import com.example.data.local.RendererMode
import com.example.data.local.UserOptimizerSettings
import com.example.data.system.AdbConnectionResult
import com.example.data.system.AdbEnvironmentStatus
import com.example.data.system.AdbWirelessShellManager
import com.example.data.system.BoostApplyReport
import com.example.data.system.CpuTelemetry
import com.example.data.system.DebloatActionResult
import com.example.data.system.GraphicsCapabilities
import com.example.data.system.HardwareTelemetryReader
import com.example.data.system.InstalledAppItem
import com.example.data.system.MemorySnapshot
import com.example.data.system.PackageDebloatManager
import com.example.data.system.RamCleanReport
import com.example.data.system.RootShellExecutor
import com.example.data.system.ShellResult
import com.example.data.system.ThermalSnapshot
import kotlinx.coroutines.flow.Flow

class SystemOptimizerRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = AppDatabase.getInstance(appContext)
    private val debloatedDao = db.debloatedAppDao()
    private val preferences = OptimizerPreferences(appContext)
    private val telemetryReader = HardwareTelemetryReader(appContext)
    private val packageManager = PackageDebloatManager(appContext)
    private val adbShellManager = AdbWirelessShellManager(appContext)

    val debloatedHistoryFlow: Flow<List<DebloatedAppEntity>> = debloatedDao.observeAll()
    val settingsFlow: Flow<UserOptimizerSettings> = preferences.settingsFlow

    suspend fun inspectAdbEnvironment(rootCached: Boolean? = null): AdbEnvironmentStatus =
        adbShellManager.inspectEnvironment(rootCached)

    suspend fun connectAdbWifi(host: String, port: Int): AdbConnectionResult {
        preferences.saveAdbEndpoint(host, port)
        return adbShellManager.connectAdbWifi(host, port)
    }

    suspend fun disconnectAdbWifi() = adbShellManager.disconnectAdbWifi()

    fun isAdbWifiConnected(): Boolean = adbShellManager.isAdbWifiConnected()

    suspend fun runInteractiveShell(command: String, hasRoot: Boolean): Pair<String, ShellResult> =
        adbShellManager.executeBestAvailableShell(command, hasRoot)

    suspend fun grantAdvancedPermissions(hasRoot: Boolean): ShellResult =
        adbShellManager.grantAdvancedAppPermissions(hasRoot)

    suspend fun enableAdbTcp5555ViaRoot(): ShellResult =
        adbShellManager.enableAdbTcp5555ViaRoot()

    fun buildGrantPermissionsAdbScript(): String =
        adbShellManager.buildGrantPermissionsAdbScript()

    fun hasUsageStatsPermission(): Boolean = packageManager.hasUsageStatsPermission()

    fun readMemorySnapshot(): MemorySnapshot = telemetryReader.readMemorySnapshot()

    fun readCpuTelemetry(): CpuTelemetry = telemetryReader.readCpuTelemetry()

    fun readThermalSnapshot(): ThermalSnapshot = telemetryReader.readThermalSnapshot()

    suspend fun probeGraphicsCapabilities(
        memory: MemorySnapshot,
        thermal: ThermalSnapshot
    ): GraphicsCapabilities = telemetryReader.probeGraphicsCapabilities(memory, thermal)

    suspend fun scanInstalledApps(hasRoot: Boolean): List<InstalledAppItem> {
        val hasPriv = hasRoot || adbShellManager.isAdbWifiConnected()
        val runner: (suspend (String) -> ShellResult)? = if (hasPriv) {
            { cmd -> adbShellManager.executePrivilegedCommand(cmd, hasRoot) }
        } else {
            null
        }
        return packageManager.scanInstalledApps(hasPriv, runner)
    }

    fun isPackageCurrentlyEnabled(packageName: String): Boolean =
        packageManager.isPackageInstalledAndEnabled(packageName)

    suspend fun debloatApp(app: InstalledAppItem, hasRoot: Boolean): DebloatActionResult {
        val hasAdb = adbShellManager.isAdbWifiConnected()
        val channelLabel = when {
            hasRoot -> "Root Shell"
            hasAdb -> "ADB Wi-Fi"
            else -> null
        }
        val runner: (suspend (String) -> ShellResult)? = if (channelLabel != null) {
            { cmd -> adbShellManager.executePrivilegedCommand(cmd, hasRoot) }
        } else {
            null
        }

        val result = packageManager.debloatPackage(app, channelLabel, runner)
        if (result.success) {
            val methodLabel = channelLabel ?: if (app.isSystemApp) "Cài đặt / ADB" else "Gỡ cài đặt Android"
            debloatedDao.upsert(
                DebloatedAppEntity(
                    packageName = app.packageName,
                    appName = app.appName,
                    isSystemApp = app.isSystemApp,
                    safetyLevel = app.safetyLevel.id,
                    sizeBytes = app.sizeBytes,
                    method = methodLabel,
                    debloatedAtMillis = System.currentTimeMillis(),
                    adbRestoreCommand = RootShellExecutor.buildAdbRestoreCommand(app.packageName),
                    note = app.safetyReasonVi,
                    isRestored = false
                )
            )
        }
        return result
    }

    suspend fun restoreApp(entity: DebloatedAppEntity, hasRoot: Boolean): DebloatActionResult {
        val hasAdb = adbShellManager.isAdbWifiConnected()
        val channelLabel = when {
            hasRoot -> "Root Shell"
            hasAdb -> "ADB Wi-Fi"
            else -> null
        }
        val runner: (suspend (String) -> ShellResult)? = if (channelLabel != null) {
            { cmd -> adbShellManager.executePrivilegedCommand(cmd, hasRoot) }
        } else {
            null
        }

        val result = packageManager.restorePackage(entity.packageName, entity.appName, channelLabel, runner)
        if (result.success && channelLabel != null) {
            debloatedDao.updateRestoredStatus(entity.packageName, true)
        }
        return result
    }

    suspend fun markRestored(packageName: String, restored: Boolean) {
        debloatedDao.updateRestoredStatus(packageName, restored)
    }

    suspend fun removeFromHistory(packageName: String) {
        debloatedDao.deleteByPackage(packageName)
    }

    suspend fun clearRestoredHistory() {
        debloatedDao.clearRestoredEntries()
    }

    suspend fun cleanRam(knownPackages: List<String>): RamCleanReport {
        val report = telemetryReader.cleanRamAndCache(knownPackages)
        val freedMb = (report.freedRamBytes / (1024L * 1024L)).toInt()
        preferences.recordRamClean(freedMb)
        return report
    }

    suspend fun applyPerformanceProfile(
        profile: PerformanceProfile,
        boostPercent: Int,
        hasRoot: Boolean
    ): BoostApplyReport {
        preferences.setPerformanceProfile(profile)
        preferences.setCpuBoostPercent(boostPercent)
        val adbRunner: (suspend (String) -> ShellResult)? = if (!hasRoot && adbShellManager.isAdbWifiConnected()) {
            { cmd -> adbShellManager.executePrivilegedCommand(cmd, hasRoot = false) }
        } else {
            null
        }
        return telemetryReader.applyPerformanceProfile(profile, boostPercent, hasRoot, adbRunner)
    }

    suspend fun applyRendererMode(
        mode: RendererMode,
        recommended: RendererMode,
        hasRoot: Boolean
    ): BoostApplyReport {
        preferences.setRendererMode(mode)
        val effective = if (mode == RendererMode.AUTO) recommended else mode
        val adbRunner: (suspend (String) -> ShellResult)? = if (!hasRoot && adbShellManager.isAdbWifiConnected()) {
            { cmd -> adbShellManager.executePrivilegedCommand(cmd, hasRoot = false) }
        } else {
            null
        }
        return telemetryReader.applyGraphicsRenderer(effective, hasRoot, adbRunner)
    }

    suspend fun setThermalLimit(celsius: Float) = preferences.setThermalLimit(celsius)

    suspend fun setAutoThermalProtect(enabled: Boolean) = preferences.setAutoThermalProtect(enabled)

    suspend fun setSustainedPerformance(enabled: Boolean) = preferences.setSustainedPerformance(enabled)
}
