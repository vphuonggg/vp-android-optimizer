package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DebloatedAppEntity
import com.example.data.local.PerformanceProfile
import com.example.data.local.RendererMode
import com.example.data.local.UserOptimizerSettings
import com.example.data.repository.SystemOptimizerRepository
import com.example.data.system.AdbEnvironmentStatus
import com.example.data.system.CpuTelemetry
import com.example.data.system.GraphicsCapabilities
import com.example.data.system.InstalledAppItem
import com.example.data.system.MemorySnapshot
import com.example.data.system.RamCleanReport
import com.example.data.system.RootShellExecutor
import com.example.data.system.SafetyLevel
import com.example.data.system.ShellLogEntry
import com.example.data.system.ThermalSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DebloatFilter(val labelVi: String) {
    RECOMMENDED("Chuẩn ROM nhẹ"),
    SAFE_BLOAT("Rác cài sẵn"),
    UNUSED("Không dùng 30 ngày"),
    OPTIONAL("Dịch vụ hãng"),
    USER("App đã cài")
}

enum class AutoDebloatPreset(
    val labelVi: String,
    val subtitleVi: String
) {
    LITE_ROM(
        labelVi = "Chuẩn ROM nhẹ (Khuyến nghị)",
        subtitleVi = "Chỉ gỡ rác cài sẵn, quảng cáo & theo dõi ngầm. Giữ nguyên 100% Camera, Nghe gọi, Tin nhắn, Bàn phím, Cài đặt và lõi Android."
    ),
    LITE_ROM_UNUSED(
        labelVi = "ROM nhẹ + App bỏ không 30 ngày",
        subtitleVi = "Gỡ rác cài sẵn kèm các ứng dụng người dùng bạn không mở trong 30 ngày qua."
    ),
    MINIMAL_OS(
        labelVi = "Siêu gọn (+ Dịch vụ hãng)",
        subtitleVi = "Gỡ thêm dịch vụ phụ của hãng (Bixby, Android Auto, trình duyệt phụ...). Vẫn khóa chặt toàn bộ lõi hệ thống & app cơ bản."
    )
}

data class AutoDebloatProgress(
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val currentAppName: String = "",
    val succeededCount: Int = 0,
    val failedCount: Int = 0,
    val reclaimedBytes: Long = 0L
)

data class ThermalDataPoint(
    val timestampMillis: Long,
    val primaryTempC: Float,
    val batteryTempC: Float
)

data class OptimizerUiState(
    val adbEnv: AdbEnvironmentStatus = AdbEnvironmentStatus(),
    val isConnectingAdb: Boolean = false,
    val isRunningShell: Boolean = false,
    val shellLogs: List<ShellLogEntry> = emptyList(),
    val hasUsageStatsAccess: Boolean = false,
    val isScanningApps: Boolean = true,
    val isCleaningRam: Boolean = false,
    val isApplyingBoost: Boolean = false,
    val isBatchRestoring: Boolean = false,
    val autoDebloatProgress: AutoDebloatProgress = AutoDebloatProgress(),
    val memory: MemorySnapshot = MemorySnapshot(),
    val cpu: CpuTelemetry = CpuTelemetry(),
    val thermal: ThermalSnapshot = ThermalSnapshot(),
    val thermalHistory: List<ThermalDataPoint> = emptyList(),
    val isThermalAlertActive: Boolean = false,
    val graphics: GraphicsCapabilities = GraphicsCapabilities(),
    val settings: UserOptimizerSettings = UserOptimizerSettings(),
    val installedApps: List<InstalledAppItem> = emptyList(),
    val debloatedHistory: List<DebloatedAppEntity> = emptyList(),
    val packageLiveStatus: Map<String, Boolean> = emptyMap(),
    val debloatFilter: DebloatFilter = DebloatFilter.RECOMMENDED,
    val showProtectedSystemApps: Boolean = false,
    val searchQuery: String = "",
    val lastRamCleanReport: RamCleanReport? = null,
    val lastAdbCommand: String? = null
) {
    val isRootAvailable: Boolean get() = adbEnv.isRootAvailable
    val hasPrivilegedShell: Boolean get() = adbEnv.hasPrivilegedShell

    val effectiveRenderer: RendererMode
        get() = if (settings.rendererMode == RendererMode.AUTO) {
            graphics.recommendedRenderer
        } else {
            settings.rendererMode
        }

    val protectedCoreCount: Int
        get() = installedApps.count { it.safetyLevel == SafetyLevel.CORE }

    val optionalOemCount: Int
        get() = installedApps.count { it.safetyLevel == SafetyLevel.CAUTION }

    val recommendedDebloatCount: Int
        get() = installedApps.count {
            it.safetyLevel == SafetyLevel.SAFE ||
                (it.safetyLevel == SafetyLevel.USER && it.isUnused30Days)
        }

    val filteredApps: List<InstalledAppItem>
        get() {
            val q = searchQuery.trim().lowercase()
            return installedApps.filter { app ->
                // Hide protected core/system OS apps unless user explicitly opts in to inspect them
                if (app.safetyLevel == SafetyLevel.CORE && !showProtectedSystemApps) {
                    return@filter false
                }
                val matchesFilter = when (debloatFilter) {
                    DebloatFilter.RECOMMENDED ->
                        app.safetyLevel == SafetyLevel.SAFE ||
                            (app.safetyLevel == SafetyLevel.USER && app.isUnused30Days) ||
                            (showProtectedSystemApps && app.safetyLevel == SafetyLevel.CORE)
                    DebloatFilter.SAFE_BLOAT -> app.safetyLevel == SafetyLevel.SAFE
                    DebloatFilter.UNUSED -> app.isUnused30Days && app.safetyLevel != SafetyLevel.CORE
                    DebloatFilter.OPTIONAL -> app.safetyLevel == SafetyLevel.CAUTION
                    DebloatFilter.USER -> !app.isSystemApp
                }
                val matchesQuery = q.isEmpty() ||
                    app.appName.lowercase().contains(q) ||
                    app.packageName.lowercase().contains(q)
                matchesFilter && matchesQuery
            }
        }

    fun candidatesForPreset(preset: AutoDebloatPreset): List<InstalledAppItem> {
        return installedApps.filter { app ->
            when (preset) {
                AutoDebloatPreset.LITE_ROM -> app.safetyLevel == SafetyLevel.SAFE
                AutoDebloatPreset.LITE_ROM_UNUSED ->
                    app.safetyLevel == SafetyLevel.SAFE ||
                        (app.safetyLevel == SafetyLevel.USER && app.isUnused30Days)
                AutoDebloatPreset.MINIMAL_OS ->
                    app.safetyLevel == SafetyLevel.SAFE || app.safetyLevel == SafetyLevel.CAUTION
            }
        }
    }

    val safeBloatCount: Int
        get() = installedApps.count { it.safetyLevel == SafetyLevel.SAFE }

    val unusedAppCount: Int
        get() = installedApps.count { it.isUnused30Days && it.safetyLevel != SafetyLevel.CORE }

    val activeDebloatedCount: Int
        get() = debloatedHistory.count { !it.isRestored }

    val totalReclaimedBytes: Long
        get() = debloatedHistory.filter { !it.isRestored }.sumOf { it.sizeBytes }
}

sealed interface OptimizerEvent {
    data class ShowMessage(val message: String) : OptimizerEvent
    data class RequestUninstallUserApp(val packageName: String) : OptimizerEvent
    data class OpenAppDetailsSettings(val packageName: String) : OptimizerEvent
    data class OpenPlayStore(val packageName: String) : OptimizerEvent
    data class CopyTextToClipboard(val label: String, val text: String) : OptimizerEvent
    data class SetSustainedPerformance(val enabled: Boolean) : OptimizerEvent
    data object OpenUsageAccessSettings : OptimizerEvent
    data object OpenDeveloperOptions : OptimizerEvent
    data object OpenWirelessDebuggingSettings : OptimizerEvent
    data object OpenStorageSettings : OptimizerEvent
    data object OpenShizukuApp : OptimizerEvent
}

class OptimizerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SystemOptimizerRepository(application)

    private val _uiState = MutableStateFlow(OptimizerUiState())
    val uiState: StateFlow<OptimizerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<OptimizerEvent>(extraBufferCapacity = 24)
    val events: SharedFlow<OptimizerEvent> = _events.asSharedFlow()

    private var lastAutoThrottleTime = 0L
    private var initialLoadStarted = false

    init {
        observePersistence()
        initializeDeviceAndTelemetry()
    }

    private fun observePersistence() {
        viewModelScope.launch {
            repository.settingsFlow
                .catch { /* keep default settings on read error */ }
                .collect { settings ->
                    _uiState.update { it.copy(settings = settings) }
                }
        }
        viewModelScope.launch {
            repository.debloatedHistoryFlow
                .catch { /* keep empty history on DB error */ }
                .collect { history ->
                    val statusMap = withContext(Dispatchers.IO) {
                        history.associate { entity ->
                            entity.packageName to repository.isPackageCurrentlyEnabled(entity.packageName)
                        }
                    }
                    _uiState.update {
                        it.copy(
                            debloatedHistory = history,
                            packageLiveStatus = statusMap
                        )
                    }
                }
        }
    }

    private fun initializeDeviceAndTelemetry() {
        initialLoadStarted = true
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val env = repository.inspectAdbEnvironment(rootCached = null)
                val hasUsage = repository.hasUsageStatsPermission()
                val memory = repository.readMemorySnapshot()
                val thermal = repository.readThermalSnapshot()
                val cpu = repository.readCpuTelemetry()
                val graphics = repository.probeGraphicsCapabilities(memory, thermal)

                _uiState.update {
                    it.copy(
                        adbEnv = env,
                        hasUsageStatsAccess = hasUsage,
                        memory = memory,
                        cpu = cpu,
                        thermal = thermal,
                        graphics = graphics,
                        thermalHistory = listOf(
                            ThermalDataPoint(
                                timestampMillis = thermal.timestampMillis,
                                primaryTempC = thermal.primaryTempCelsius,
                                batteryTempC = thermal.batteryTempCelsius
                            )
                        )
                    )
                }
            }

            refreshInstalledApps()
            startRealtimeTelemetryLoop()
        }
    }

    private fun startRealtimeTelemetryLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(1500L)
                runCatching {
                    val memory = repository.readMemorySnapshot()
                    val cpu = repository.readCpuTelemetry()
                    val thermal = repository.readThermalSnapshot()

                    val currentState = _uiState.value
                    val alert = thermal.primaryTempCelsius >= currentState.settings.thermalLimitCelsius ||
                        thermal.osThermalSeverity >= 3

                    val updatedHistory = (currentState.thermalHistory + ThermalDataPoint(
                        timestampMillis = thermal.timestampMillis,
                        primaryTempC = thermal.primaryTempCelsius,
                        batteryTempC = thermal.batteryTempCelsius
                    )).takeLast(48)

                    _uiState.update {
                        it.copy(
                            memory = memory,
                            cpu = cpu,
                            thermal = thermal,
                            thermalHistory = updatedHistory,
                            isThermalAlertActive = alert
                        )
                    }

                    val now = System.currentTimeMillis()
                    if (alert &&
                        currentState.settings.autoThermalProtect &&
                        (currentState.settings.performanceProfile == PerformanceProfile.OVERCLOCK ||
                            currentState.settings.performanceProfile == PerformanceProfile.PERFORMANCE) &&
                        (now - lastAutoThrottleTime > 30_000L)
                    ) {
                        lastAutoThrottleTime = now
                        repository.applyPerformanceProfile(
                            profile = PerformanceProfile.BALANCED,
                            boostPercent = 75,
                            hasRoot = currentState.isRootAvailable
                        )
                        _events.tryEmit(
                            OptimizerEvent.ShowMessage(
                                "Cảnh báo nhiệt độ ${String.format("%.1f", thermal.primaryTempCelsius)}°C! Tự động hạ về chế độ Cân bằng để bảo vệ phần cứng."
                            )
                        )
                    }
                }
            }
        }
    }

    fun refreshAllStatus() {
        if (!initialLoadStarted) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val env = repository.inspectAdbEnvironment(rootCached = null)
                _uiState.update { it.copy(adbEnv = env) }
            }
            refreshInstalledApps()
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningApps = true) }
            val env = repository.inspectAdbEnvironment(rootCached = _uiState.value.isRootAvailable)
            val hasUsage = repository.hasUsageStatsPermission()
            val apps = repository.scanInstalledApps(env.isRootAvailable)
            val history = _uiState.value.debloatedHistory
            val statusMap = history.associate { entity ->
                entity.packageName to repository.isPackageCurrentlyEnabled(entity.packageName)
            }
            _uiState.update {
                it.copy(
                    adbEnv = env,
                    isScanningApps = false,
                    hasUsageStatsAccess = hasUsage,
                    installedApps = apps,
                    packageLiveStatus = statusMap
                )
            }
        }
    }

    // --- ADB Wi-Fi & Interactive Shell ---

    fun connectAdbWifi(host: String, portText: String) {
        val port = portText.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            _events.tryEmit(OptimizerEvent.ShowMessage("Cổng kết nối không hợp lệ (nhập số từ 1 đến 65535, ví dụ 5555 hoặc cổng Gỡ lỗi Wi-Fi)."))
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isConnectingAdb = true) }
            val res = repository.connectAdbWifi(host, port)
            val env = repository.inspectAdbEnvironment(rootCached = _uiState.value.isRootAvailable)
            _uiState.update {
                it.copy(
                    isConnectingAdb = false,
                    adbEnv = env
                )
            }
            _events.tryEmit(OptimizerEvent.ShowMessage(res.messageVi))
            if (res.connected) {
                appendShellLog(
                    command = "adb connect $host:$port",
                    channel = "ADB Wi-Fi",
                    output = res.banner.ifBlank { "Kết nối thành công tới $host:$port" },
                    success = true
                )
                refreshInstalledApps()
            }
        }
    }

    fun disconnectAdbWifi() {
        viewModelScope.launch {
            repository.disconnectAdbWifi()
            val env = repository.inspectAdbEnvironment(rootCached = _uiState.value.isRootAvailable)
            _uiState.update { it.copy(adbEnv = env) }
            _events.tryEmit(OptimizerEvent.ShowMessage("Đã ngắt kết nối phiên ADB Wi-Fi."))
        }
    }

    fun runInteractiveShellCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningShell = true) }
            val (channel, result) = repository.runInteractiveShell(cmd, _uiState.value.isRootAvailable)
            val combinedOutput = buildString {
                if (result.stdout.isNotBlank()) append(result.stdout)
                if (result.stderr.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(result.stderr)
                }
                if (isEmpty()) {
                    append(if (result.success) "(Thực thi thành công — không có đầu ra)" else "(Lỗi mã ${result.exitCode})")
                }
            }
            appendShellLog(
                command = cmd,
                channel = channel,
                output = combinedOutput,
                success = result.success
            )
            val env = repository.inspectAdbEnvironment(rootCached = _uiState.value.isRootAvailable)
            _uiState.update { it.copy(isRunningShell = false, adbEnv = env) }
        }
    }

    fun clearShellLogs() {
        _uiState.update { it.copy(shellLogs = emptyList()) }
    }

    fun grantAdvancedPermissionsNow() {
        viewModelScope.launch {
            val state = _uiState.value
            if (!state.hasPrivilegedShell) {
                val script = repository.buildGrantPermissionsAdbScript()
                _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Lệnh cấp quyền ADB", script))
                _events.tryEmit(
                    OptimizerEvent.ShowMessage("Chưa kết nối Root/ADB Wi-Fi — đã sao chép bộ lệnh cấp quyền ADB để bạn dán trên máy tính hoặc bật Gỡ lỗi Wi-Fi.")
                )
                return@launch
            }
            val result = repository.grantAdvancedPermissions(state.isRootAvailable)
            val env = repository.inspectAdbEnvironment(rootCached = state.isRootAvailable)
            val hasUsage = repository.hasUsageStatsPermission()
            appendShellLog(
                command = "grant PACKAGE_USAGE_STATS + WRITE_SECURE_SETTINGS",
                channel = env.activeMode.labelVi,
                output = result.stdout.ifBlank { if (result.success) "Đã cấp quyền thành công!" else result.stderr },
                success = result.success
            )
            _uiState.update { it.copy(adbEnv = env, hasUsageStatsAccess = hasUsage) }
            _events.tryEmit(
                OptimizerEvent.ShowMessage(
                    if (result.success) "Đã cấp quyền thống kê sử dụng & cài đặt bảo mật cho VP Android Optimizer!"
                    else "Cấp quyền một phần hoặc bị từ chối: ${result.stderr}"
                )
            )
        }
    }

    fun enableAdbTcp5555ViaRoot() {
        viewModelScope.launch {
            if (!_uiState.value.isRootAvailable) {
                _events.tryEmit(OptimizerEvent.ShowMessage("Tính năng mở cổng 5555 tự động cần quyền Root. Trên máy thường, hãy bật Gỡ lỗi không dây trong Cài đặt."))
                return@launch
            }
            val res = repository.enableAdbTcp5555ViaRoot()
            appendShellLog(
                command = "setprop service.adb.tcp.port 5555 && stop adbd && start adbd",
                channel = "Root (su)",
                output = res.stdout.ifBlank { if (res.success) "Đã bật ADB TCP cổng 5555" else res.stderr },
                success = res.success
            )
            _events.tryEmit(
                OptimizerEvent.ShowMessage(
                    if (res.success) "Đã mở ADB qua Wi-Fi cổng 5555! Bạn có thể bấm Kết nối tới 127.0.0.1:5555 ngay."
                    else "Không thể bật ADB TCP 5555: ${res.stderr}"
                )
            )
        }
    }

    fun copyGrantPermissionsScript() {
        val script = repository.buildGrantPermissionsAdbScript()
        _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Lệnh cấp quyền ADB", script))
        _events.tryEmit(OptimizerEvent.ShowMessage("Đã sao chép lệnh cấp quyền ADB & mở cổng 5555!"))
    }

    private fun appendShellLog(command: String, channel: String, output: String, success: Boolean) {
        val entry = ShellLogEntry(
            command = command,
            channel = channel,
            output = output.take(2500),
            success = success
        )
        _uiState.update { state ->
            state.copy(shellLogs = (listOf(entry) + state.shellLogs).take(30))
        }
    }

    // --- Debloat & Auto-Debloat ---

    fun setDebloatFilter(filter: DebloatFilter) {
        _uiState.update { it.copy(debloatFilter = filter) }
    }

    fun setShowProtectedSystemApps(show: Boolean) {
        _uiState.update { it.copy(showProtectedSystemApps = show) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun debloatApp(app: InstalledAppItem) {
        if (app.safetyLevel == SafetyLevel.CORE) {
            _events.tryEmit(
                OptimizerEvent.ShowMessage("Không thể gỡ \"${app.appName}\" vì đây là thành phần cốt lõi của Android.")
            )
            return
        }
        viewModelScope.launch {
            val hasRoot = _uiState.value.isRootAvailable
            val result = repository.debloatApp(app, hasRoot)
            _uiState.update { it.copy(lastAdbCommand = result.adbCommand) }
            _events.tryEmit(OptimizerEvent.ShowMessage(result.messageVi))
            when {
                result.requiresUserConfirmationIntent -> {
                    _events.tryEmit(OptimizerEvent.RequestUninstallUserApp(app.packageName))
                }
                result.requiresSettingsRedirect -> {
                    _events.tryEmit(OptimizerEvent.OpenAppDetailsSettings(app.packageName))
                }
                result.success -> {
                    refreshInstalledApps()
                }
            }
        }
    }

    fun runAutoDebloat(targets: List<InstalledAppItem>) {
        val safeTargets = targets.filter { it.safetyLevel != SafetyLevel.CORE }
        if (safeTargets.isEmpty()) {
            _events.tryEmit(OptimizerEvent.ShowMessage("Không có ứng dụng nào được chọn để debloat tự động."))
            return
        }

        val state = _uiState.value
        if (!state.hasPrivilegedShell) {
            val script = safeTargets.joinToString("\n") { RootShellExecutor.buildAdbUninstallCommand(it.packageName) }
            _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Script Debloat tự động", script))
            _events.tryEmit(
                OptimizerEvent.ShowMessage(
                    "Cần kết nối ADB Wi-Fi (tab ADB/Shell) hoặc Root để gỡ hoàn toàn tự động ${safeTargets.size} ứng dụng. Đã sao chép sẵn script ADB!"
                )
            )
            return
        }

        viewModelScope.launch {
            var succeeded = 0
            var failed = 0
            var reclaimed = 0L

            _uiState.update {
                it.copy(
                    autoDebloatProgress = AutoDebloatProgress(
                        isRunning = true,
                        currentIndex = 0,
                        totalCount = safeTargets.size,
                        currentAppName = safeTargets.first().appName
                    )
                )
            }

            safeTargets.forEachIndexed { idx, app ->
                _uiState.update {
                    it.copy(
                        autoDebloatProgress = it.autoDebloatProgress.copy(
                            currentIndex = idx + 1,
                            currentAppName = app.appName,
                            succeededCount = succeeded,
                            failedCount = failed,
                            reclaimedBytes = reclaimed
                        )
                    )
                }

                val res = repository.debloatApp(app, state.isRootAvailable)
                if (res.success && !res.requiresSettingsRedirect && !res.requiresUserConfirmationIntent) {
                    succeeded++
                    reclaimed += app.sizeBytes
                } else {
                    failed++
                }
                delay(120L)
            }

            _uiState.update {
                it.copy(
                    autoDebloatProgress = AutoDebloatProgress(
                        isRunning = false,
                        currentIndex = safeTargets.size,
                        totalCount = safeTargets.size,
                        succeededCount = succeeded,
                        failedCount = failed,
                        reclaimedBytes = reclaimed
                    )
                )
            }

            appendShellLog(
                command = "auto-debloat (${safeTargets.size} gói)",
                channel = state.adbEnv.activeMode.labelVi,
                output = "Hoàn tất: thành công $succeeded/${safeTargets.size}, bỏ qua/lỗi $failed.",
                success = succeeded > 0
            )
            _events.tryEmit(
                OptimizerEvent.ShowMessage(
                    "Debloat tự động hoàn tất: đã gỡ $succeeded/${safeTargets.size} ứng dụng thừa và lưu toàn bộ vào mục Khôi phục!"
                )
            )
            refreshInstalledApps()
        }
    }

    fun copyAdbDebloatCommand(app: InstalledAppItem) {
        val cmd = RootShellExecutor.buildAdbUninstallCommand(app.packageName)
        _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Lệnh gỡ ADB", cmd))
        _events.tryEmit(OptimizerEvent.ShowMessage("Đã sao chép lệnh ADB gỡ \"${app.appName}\""))
    }

    fun copyBatchSafeDebloatScript() {
        val safeApps = _uiState.value.installedApps.filter { it.safetyLevel == SafetyLevel.SAFE }
        if (safeApps.isEmpty()) {
            _events.tryEmit(OptimizerEvent.ShowMessage("Không tìm thấy ứng dụng thừa an toàn nào để tạo script."))
            return
        }
        val script = safeApps.joinToString("\n") { RootShellExecutor.buildAdbUninstallCommand(it.packageName) }
        _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Script ADB Debloat", script))
        _events.tryEmit(
            OptimizerEvent.ShowMessage("Đã sao chép script ADB cho ${safeApps.size} ứng dụng thừa an toàn!")
        )
    }

    fun restoreApp(entity: DebloatedAppEntity) {
        viewModelScope.launch {
            val state = _uiState.value
            val result = repository.restoreApp(entity, state.isRootAvailable)
            _events.tryEmit(OptimizerEvent.ShowMessage(result.messageVi))
            if (!state.hasPrivilegedShell) {
                if (entity.isSystemApp) {
                    _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Lệnh khôi phục ADB", entity.adbRestoreCommand))
                    _events.tryEmit(OptimizerEvent.OpenAppDetailsSettings(entity.packageName))
                } else {
                    _events.tryEmit(OptimizerEvent.OpenPlayStore(entity.packageName))
                }
            } else {
                refreshInstalledApps()
            }
        }
    }

    fun restoreAllActiveApps() {
        val targets = _uiState.value.debloatedHistory.filter { !it.isRestored }
        if (targets.isEmpty()) {
            _events.tryEmit(OptimizerEvent.ShowMessage("Không có ứng dụng nào đang cần khôi phục."))
            return
        }
        val state = _uiState.value
        if (!state.hasPrivilegedShell) {
            val script = targets.joinToString("\n") { it.adbRestoreCommand }
            _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Script khôi phục hàng loạt", script))
            _events.tryEmit(
                OptimizerEvent.ShowMessage("Đã sao chép lệnh ADB khôi phục toàn bộ ${targets.size} ứng dụng! Kết nối ADB Wi-Fi để khôi phục 1 chạm.")
            )
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBatchRestoring = true) }
            var restoredCount = 0
            targets.forEach { entity ->
                val res = repository.restoreApp(entity, state.isRootAvailable)
                if (res.success) restoredCount++
                delay(100L)
            }
            _uiState.update { it.copy(isBatchRestoring = false) }
            _events.tryEmit(
                OptimizerEvent.ShowMessage("Đã khôi phục hàng loạt $restoredCount/${targets.size} ứng dụng!")
            )
            refreshInstalledApps()
        }
    }

    fun toggleRestoredFlag(entity: DebloatedAppEntity) {
        viewModelScope.launch {
            repository.markRestored(entity.packageName, !entity.isRestored)
            _events.tryEmit(
                OptimizerEvent.ShowMessage(
                    if (!entity.isRestored) "Đã đánh dấu \"${entity.appName}\" là đã khôi phục."
                    else "Đã đánh dấu \"${entity.appName}\" cần khôi phục."
                )
            )
        }
    }

    fun removeFromHistory(entity: DebloatedAppEntity) {
        viewModelScope.launch {
            repository.removeFromHistory(entity.packageName)
            _events.tryEmit(OptimizerEvent.ShowMessage("Đã xóa \"${entity.appName}\" khỏi lịch sử."))
        }
    }

    fun clearRestoredHistory() {
        viewModelScope.launch {
            repository.clearRestoredHistory()
            _events.tryEmit(OptimizerEvent.ShowMessage("Đã dọn sạch các mục đã khôi phục."))
        }
    }

    fun copyAdbRestoreCommand(entity: DebloatedAppEntity) {
        _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Lệnh khôi phục ADB", entity.adbRestoreCommand))
        _events.tryEmit(OptimizerEvent.ShowMessage("Đã sao chép lệnh khôi phục cho \"${entity.appName}\""))
    }

    // --- RAM, CPU/GPU Boost, Renderer & Thermal ---

    fun cleanRamNow() {
        if (_uiState.value.isCleaningRam) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCleaningRam = true) }
            val packageNames = _uiState.value.installedApps.map { it.packageName }
            val report = repository.cleanRam(packageNames)
            val refreshedMemory = repository.readMemorySnapshot()
            _uiState.update {
                it.copy(
                    isCleaningRam = false,
                    memory = refreshedMemory,
                    lastRamCleanReport = report
                )
            }
            val freedMb = (report.freedRamBytes / (1024L * 1024L)).toInt()
            val cacheKb = (report.clearedCacheBytes / 1024L).toInt()
            _events.tryEmit(
                OptimizerEvent.ShowMessage(
                    "Dọn RAM hoàn tất: đã dừng ${report.killedProcessesCount} tiến trình nền, giải phóng ~${freedMb} MB RAM & ${cacheKb} KB bộ đệm."
                )
            )
        }
    }

    fun selectPerformanceProfile(profile: PerformanceProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingBoost = true) }
            val boostPct = when (profile) {
                PerformanceProfile.POWERSAVE -> 55
                PerformanceProfile.BALANCED -> 75
                PerformanceProfile.PERFORMANCE -> 90
                PerformanceProfile.OVERCLOCK -> 100
            }
            val report = repository.applyPerformanceProfile(
                profile = profile,
                boostPercent = boostPct,
                hasRoot = _uiState.value.isRootAvailable
            )
            val sustained = profile == PerformanceProfile.PERFORMANCE || profile == PerformanceProfile.OVERCLOCK
            repository.setSustainedPerformance(sustained)
            _events.tryEmit(OptimizerEvent.SetSustainedPerformance(sustained))

            val refreshedCpu = repository.readCpuTelemetry()
            _uiState.update {
                it.copy(
                    isApplyingBoost = false,
                    cpu = refreshedCpu,
                    lastAdbCommand = report.adbFallbackCommand
                )
            }
            _events.tryEmit(OptimizerEvent.ShowMessage(report.messageVi))
        }
    }

    fun updateCpuBoostPercent(percent: Int) {
        viewModelScope.launch {
            val currentProfile = _uiState.value.settings.performanceProfile
            val report = repository.applyPerformanceProfile(
                profile = currentProfile,
                boostPercent = percent,
                hasRoot = _uiState.value.isRootAvailable
            )
            val refreshedCpu = repository.readCpuTelemetry()
            _uiState.update { it.copy(cpu = refreshedCpu, lastAdbCommand = report.adbFallbackCommand) }
        }
    }

    fun selectRendererMode(mode: RendererMode) {
        viewModelScope.launch {
            val recommended = _uiState.value.graphics.recommendedRenderer
            val report = repository.applyRendererMode(
                mode = mode,
                recommended = recommended,
                hasRoot = _uiState.value.isRootAvailable
            )
            val refreshedGraphics = repository.probeGraphicsCapabilities(
                _uiState.value.memory,
                _uiState.value.thermal
            )
            _uiState.update {
                it.copy(
                    graphics = refreshedGraphics,
                    lastAdbCommand = report.adbFallbackCommand
                )
            }
            _events.tryEmit(OptimizerEvent.ShowMessage(report.messageVi))
        }
    }

    fun copyCurrentRendererAdbCommand() {
        val useVulkan = _uiState.value.effectiveRenderer == RendererMode.VULKAN
        val cmd = RootShellExecutor.buildAdbRendererCommand(useVulkan)
        _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Lệnh đồ họa ADB", cmd))
        _events.tryEmit(OptimizerEvent.ShowMessage("Đã sao chép lệnh thiết lập ${if (useVulkan) "Vulkan" else "OpenGL ES"}"))
    }

    fun copyPerformanceAdbCommand() {
        val profile = _uiState.value.settings.performanceProfile
        val enable = profile == PerformanceProfile.PERFORMANCE || profile == PerformanceProfile.OVERCLOCK
        val cmd = RootShellExecutor.buildAdbPerformanceCommand(enable)
        _events.tryEmit(OptimizerEvent.CopyTextToClipboard("Lệnh tăng tốc ADB", cmd))
        _events.tryEmit(OptimizerEvent.ShowMessage("Đã sao chép lệnh ADB tăng tốc hiệu năng"))
    }

    fun copyText(label: String, text: String, toastMessage: String) {
        _events.tryEmit(OptimizerEvent.CopyTextToClipboard(label, text))
        _events.tryEmit(OptimizerEvent.ShowMessage(toastMessage))
    }

    fun setThermalLimit(celsius: Float) {
        viewModelScope.launch { repository.setThermalLimit(celsius) }
    }

    fun setAutoThermalProtect(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoThermalProtect(enabled) }
    }

    fun toggleSustainedPerformance(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSustainedPerformance(enabled)
            _events.tryEmit(OptimizerEvent.SetSustainedPerformance(enabled))
            _events.tryEmit(
                OptimizerEvent.ShowMessage(
                    if (enabled) "Đã bật Chế độ hiệu năng ổn định (Sustained Performance)"
                    else "Đã tắt Chế độ hiệu năng ổn định"
                )
            )
        }
    }

    fun requestUsageAccessSettings() {
        _events.tryEmit(OptimizerEvent.OpenUsageAccessSettings)
    }

    fun requestDeveloperOptions() {
        _events.tryEmit(OptimizerEvent.OpenDeveloperOptions)
    }

    fun requestWirelessDebuggingSettings() {
        _events.tryEmit(OptimizerEvent.OpenWirelessDebuggingSettings)
    }

    fun requestStorageSettings() {
        _events.tryEmit(OptimizerEvent.OpenStorageSettings)
    }

    fun requestOpenShizuku() {
        _events.tryEmit(OptimizerEvent.OpenShizukuApp)
    }
}
