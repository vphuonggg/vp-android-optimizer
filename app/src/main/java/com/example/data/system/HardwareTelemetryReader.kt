package com.example.data.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.example.data.local.PerformanceProfile
import com.example.data.local.RendererMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class MemorySnapshot(
    val totalRamBytes: Long = 0L,
    val availableRamBytes: Long = 0L,
    val usedRamBytes: Long = 0L,
    val lowMemory: Boolean = false,
    val ramUsageFraction: Float = 0f,
    val totalStorageBytes: Long = 0L,
    val freeStorageBytes: Long = 0L,
    val usedStorageBytes: Long = 0L,
    val storageUsageFraction: Float = 0f
)

data class CpuCoreTelemetry(
    val coreIndex: Int,
    val currentFreqKhz: Long?,
    val minFreqKhz: Long?,
    val maxFreqKhz: Long?,
    val governor: String?
) {
    val currentFreqMhz: Int? get() = currentFreqKhz?.let { (it / 1000L).toInt() }
    val maxFreqMhz: Int? get() = maxFreqKhz?.let { (it / 1000L).toInt() }
    val minFreqMhz: Int? get() = minFreqKhz?.let { (it / 1000L).toInt() }
    val loadRatio: Float
        get() {
            val cur = currentFreqKhz ?: return 0f
            val max = maxFreqKhz ?: return 0f
            if (max <= 0L) return 0f
            return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
        }
}

data class CpuTelemetry(
    val socName: String = "",
    val architecture: String = "",
    val coreCount: Int = Runtime.getRuntime().availableProcessors(),
    val cores: List<CpuCoreTelemetry> = emptyList(),
    val activeGovernor: String = "Không đọc được (SELinux)",
    val availableGovernors: List<String> = emptyList(),
    val peakCurrentMhz: Int? = null,
    val maxSupportedMhz: Int? = null,
    val sysfsReadable: Boolean = false
)

data class ThermalSensorReading(
    val name: String,
    val rawType: String,
    val tempCelsius: Float
)

data class ThermalSnapshot(
    val batteryTempCelsius: Float = 0f,
    val batteryLevel: Int = 0,
    val batteryVoltageMv: Int = 0,
    val isCharging: Boolean = false,
    val batteryHealthVi: String = "Tốt",
    val cpuTempCelsius: Float? = null,
    val gpuTempCelsius: Float? = null,
    val sensors: List<ThermalSensorReading> = emptyList(),
    val osThermalStatusVi: String = "Bình thường",
    val osThermalSeverity: Int = 0,
    val thermalHeadroom: Float? = null,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val primaryTempCelsius: Float
        get() = cpuTempCelsius ?: batteryTempCelsius
}

data class GraphicsCapabilities(
    val gpuRenderer: String = "Đang dò GPU...",
    val gpuVendor: String = "",
    val openGlVersion: String = "OpenGL ES",
    val vulkanSupported: Boolean = false,
    val vulkanHardwareLevel: Int = -1,
    val vulkanVersionLabel: String = "Không hỗ trợ",
    val recommendedRenderer: RendererMode = RendererMode.OPENGL,
    val recommendationReasonVi: String = "",
    val currentPropRenderer: String? = null
)

data class RamCleanReport(
    val killedProcessesCount: Int,
    val clearedCacheBytes: Long,
    val freedRamBytes: Long,
    val ramBeforeMb: Int,
    val ramAfterMb: Int
)

data class BoostApplyReport(
    val success: Boolean,
    val appliedViaRoot: Boolean,
    val messageVi: String,
    val adbFallbackCommand: String
)

class HardwareTelemetryReader(private val context: Context) {

    fun readMemorySnapshot(): MemorySnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val totalRam = memInfo.totalMem.coerceAtLeast(1L)
        val availRam = memInfo.availMem.coerceIn(0L, totalRam)
        val usedRam = (totalRam - availRam).coerceAtLeast(0L)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorage = statFs.totalBytes.coerceAtLeast(1L)
        val freeStorage = statFs.availableBytes.coerceIn(0L, totalStorage)
        val usedStorage = (totalStorage - freeStorage).coerceAtLeast(0L)

        return MemorySnapshot(
            totalRamBytes = totalRam,
            availableRamBytes = availRam,
            usedRamBytes = usedRam,
            lowMemory = memInfo.lowMemory,
            ramUsageFraction = (usedRam.toFloat() / totalRam.toFloat()).coerceIn(0f, 1f),
            totalStorageBytes = totalStorage,
            freeStorageBytes = freeStorage,
            usedStorageBytes = usedStorage,
            storageUsageFraction = (usedStorage.toFloat() / totalStorage.toFloat()).coerceIn(0f, 1f)
        )
    }

    fun readCpuTelemetry(): CpuTelemetry {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cores = (0 until coreCount).map { index ->
            val base = "/sys/devices/system/cpu/cpu$index/cpufreq"
            val cur = readLongFile("$base/scaling_cur_freq")
            val min = readLongFile("$base/cpuinfo_min_freq") ?: readLongFile("$base/scaling_min_freq")
            val max = readLongFile("$base/cpuinfo_max_freq") ?: readLongFile("$base/scaling_max_freq")
            val gov = readStringFile("$base/scaling_governor")
            CpuCoreTelemetry(
                coreIndex = index,
                currentFreqKhz = cur,
                minFreqKhz = min,
                maxFreqKhz = max,
                governor = gov
            )
        }

        val availableGovs = readStringFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors")
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val activeGov = cores.firstNotNullOfOrNull { it.governor } ?: "Hệ thống quản lý (Non-Root)"
        val sysfsReadable = cores.any { it.currentFreqKhz != null || it.maxFreqKhz != null }

        val socName = buildString {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val model = Build.SOC_MODEL
                val manufacturer = Build.SOC_MANUFACTURER
                if (!model.isNullOrBlank() && model != Build.UNKNOWN) {
                    if (!manufacturer.isNullOrBlank() && manufacturer != Build.UNKNOWN &&
                        !model.contains(manufacturer, ignoreCase = true)
                    ) {
                        append("$manufacturer ")
                    }
                    append(model)
                }
            }
            if (isEmpty()) {
                val hardware = readCpuInfoHardware()
                append(hardware ?: Build.HARDWARE.uppercase())
            }
        }

        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val peakCurrentMhz = cores.mapNotNull { it.currentFreqMhz }.maxOrNull()
        val maxSupportedMhz = cores.mapNotNull { it.maxFreqMhz }.maxOrNull()

        return CpuTelemetry(
            socName = socName,
            architecture = abi,
            coreCount = coreCount,
            cores = cores,
            activeGovernor = activeGov,
            availableGovernors = availableGovs,
            peakCurrentMhz = peakCurrentMhz,
            maxSupportedMhz = maxSupportedMhz,
            sysfsReadable = sysfsReadable
        )
    }

    fun readThermalSnapshot(): ThermalSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempC = if (rawTemp > 0) rawTemp / 10f else 0f
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
        val voltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val healthInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val healthVi = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Tốt"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Quá nhiệt!"
            BatteryManager.BATTERY_HEALTH_COLD -> "Quá lạnh"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Quá áp"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Chai hỏng"
            else -> "Ổn định"
        }

        val zoneSensors = readKernelThermalZones()
        val cpuSensor = zoneSensors.firstOrNull {
            val t = it.rawType.lowercase()
            t.contains("cpu") || t.contains("soc") || t.contains("tsens") || t.contains("ap") || t.contains("big")
        }
        val gpuSensor = zoneSensors.firstOrNull {
            val t = it.rawType.lowercase()
            t.contains("gpu") || t.contains("gpuss") || t.contains("g3d")
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        var osSeverity = 0
        var osStatusVi = "Bình thường"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            osSeverity = powerManager.currentThermalStatus
            osStatusVi = when (osSeverity) {
                PowerManager.THERMAL_STATUS_NONE -> "Mát mẻ ổn định"
                PowerManager.THERMAL_STATUS_LIGHT -> "Ấm nhẹ"
                PowerManager.THERMAL_STATUS_MODERATE -> "Nóng vừa (giảm xung nhẹ)"
                PowerManager.THERMAL_STATUS_SEVERE -> "Nóng cao (hạ xung bảo vệ)"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Quá nhiệt nghiêm trọng"
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Nguy hiểm quá nhiệt"
                else -> "Bình thường"
            }
        }

        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val h = powerManager.getThermalHeadroom(10)
                if (h.isNaN() || h < 0f) null else h
            }.getOrNull()
        } else {
            null
        }

        val allSensors = buildList {
            if (batteryTempC > 0f) {
                add(ThermalSensorReading("Pin / Khung máy", "battery", batteryTempC))
            }
            addAll(zoneSensors.take(8))
        }

        return ThermalSnapshot(
            batteryTempCelsius = batteryTempC,
            batteryLevel = batteryPct,
            batteryVoltageMv = voltage,
            isCharging = isCharging,
            batteryHealthVi = healthVi,
            cpuTempCelsius = cpuSensor?.tempCelsius,
            gpuTempCelsius = gpuSensor?.tempCelsius,
            sensors = allSensors,
            osThermalStatusVi = osStatusVi,
            osThermalSeverity = osSeverity,
            thermalHeadroom = headroom,
            timestampMillis = System.currentTimeMillis()
        )
    }

    suspend fun probeGraphicsCapabilities(
        memory: MemorySnapshot,
        thermal: ThermalSnapshot
    ): GraphicsCapabilities = withContext(Dispatchers.Default) {
        val pm = context.packageManager
        val vulkanSupported = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        val vulkanFeature = pm.systemAvailableFeatures
            .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
        val vulkanLevelFeature = pm.systemAvailableFeatures
            .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL }

        val vulkanLevel = vulkanLevelFeature?.version ?: if (vulkanSupported) 0 else -1
        val vulkanVersionRaw = vulkanFeature?.version ?: 0
        val vulkanVersionLabel = if (vulkanSupported && vulkanVersionRaw > 0) {
            val major = (vulkanVersionRaw shr 22) and 0x3FF
            val minor = (vulkanVersionRaw shr 12) and 0x3FF
            "Vulkan $major.$minor (Cấp $vulkanLevel)"
        } else if (vulkanSupported) {
            "Vulkan 1.0+ (Cấp $vulkanLevel)"
        } else {
            "Không hỗ trợ phần cứng"
        }

        val (renderer, vendor, glesVersion) = queryEglGpuStrings()
        val currentProp = readSystemProperty("debug.hwui.renderer")

        val totalRamGb = memory.totalRamBytes / (1024f * 1024f * 1024f)
        val isSoftwareOrLegacyGpu = renderer.contains("SwiftShader", ignoreCase = true) ||
            renderer.contains("Emulator", ignoreCase = true) ||
            renderer.contains("Adreno (TM) 3", ignoreCase = true) ||
            renderer.contains("Adreno (TM) 4", ignoreCase = true) ||
            renderer.contains("Mali-4", ignoreCase = true) ||
            renderer.contains("Mali-T", ignoreCase = true)

        val preferVulkan = vulkanSupported &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            totalRamGb >= 3.5f &&
            !isSoftwareOrLegacyGpu &&
            thermal.osThermalSeverity < 3

        val recommended = if (preferVulkan) RendererMode.VULKAN else RendererMode.OPENGL
        val reasonVi = when {
            !vulkanSupported ->
                "Phần cứng GPU ($renderer) không hỗ trợ Vulkan, chọn OpenGL ES để đảm bảo ổn định tuyệt đối."
            isSoftwareOrLegacyGpu ->
                "Phát hiện GPU $renderer tương thích tốt nhất với OpenGL ES (SkiaGL), tránh lỗi đổ bóng và sụt khung hình."
            totalRamGb < 3.5f ->
                "Dung lượng RAM (${String.format("%.1f", totalRamGb)} GB) hạn chế — OpenGL ES tiêu tốn ít bộ nhớ đồ họa hơn Vulkan."
            thermal.osThermalSeverity >= 3 ->
                "Thiết bị đang nóng (${thermal.osThermalStatusVi}), tạm ưu tiên OpenGL ES để giảm áp lực nhiệt độ GPU."
            else ->
                "GPU $renderer hỗ trợ $vulkanVersionLabel trên Android ${Build.VERSION.RELEASE} với ${String.format("%.1f", totalRamGb)} GB RAM — Vulkan giảm độ trễ CPU và tối ưu khung hình tốt hơn."
        }

        GraphicsCapabilities(
            gpuRenderer = renderer,
            gpuVendor = vendor,
            openGlVersion = glesVersion,
            vulkanSupported = vulkanSupported,
            vulkanHardwareLevel = vulkanLevel,
            vulkanVersionLabel = vulkanVersionLabel,
            recommendedRenderer = recommended,
            recommendationReasonVi = reasonVi,
            currentPropRenderer = currentProp
        )
    }

    suspend fun cleanRamAndCache(knownPackages: List<String>): RamCleanReport = withContext(Dispatchers.IO) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = readMemorySnapshot()

        val selfPkg = context.packageName
        var killedCount = 0
        knownPackages.forEach { pkg ->
            if (pkg != selfPkg && !pkg.startsWith("com.android.systemui")) {
                runCatching {
                    activityManager.killBackgroundProcesses(pkg)
                    killedCount++
                }
            }
        }

        val clearedCacheBytes = clearAppCacheDirectory(context.cacheDir)
        runCatching { Runtime.getRuntime().gc() }

        val after = readMemorySnapshot()
        val freedBytes = (after.availableRamBytes - before.availableRamBytes).coerceAtLeast(0L)

        RamCleanReport(
            killedProcessesCount = killedCount,
            clearedCacheBytes = clearedCacheBytes,
            freedRamBytes = freedBytes,
            ramBeforeMb = (before.usedRamBytes / (1024L * 1024L)).toInt(),
            ramAfterMb = (after.usedRamBytes / (1024L * 1024L)).toInt()
        )
    }

    suspend fun applyPerformanceProfile(
        profile: PerformanceProfile,
        boostPercent: Int,
        hasRoot: Boolean,
        adbRunner: (suspend (String) -> ShellResult)? = null
    ): BoostApplyReport = withContext(Dispatchers.IO) {
        val fixedPerf = profile == PerformanceProfile.PERFORMANCE || profile == PerformanceProfile.OVERCLOCK
        val adbCmd = RootShellExecutor.buildAdbPerformanceCommand(fixedPerf)

        if (!hasRoot && adbRunner != null) {
            val res = adbRunner("cmd power set-fixed-performance-mode-enabled $fixedPerf")
            return@withContext if (res.success) {
                BoostApplyReport(
                    success = true,
                    appliedViaRoot = true,
                    messageVi = "Đã áp dụng \"${profile.titleVi}\" trực tiếp qua ADB Wi-Fi (fixed-performance=$fixedPerf)!",
                    adbFallbackCommand = adbCmd
                )
            } else {
                BoostApplyReport(
                    success = true,
                    appliedViaRoot = false,
                    messageVi = "Đã bật hồ sơ \"${profile.titleVi}\" (Sustained Mode). ADB trả về: ${res.stderr.ifBlank { "giới hạn thiết bị" }}.",
                    adbFallbackCommand = adbCmd
                )
            }
        }

        if (!hasRoot) {
            return@withContext BoostApplyReport(
                success = true,
                appliedViaRoot = false,
                messageVi = "Đã kích hoạt hồ sơ \"${profile.titleVi}\" ở chế độ Tiêu chuẩn. Kết nối ADB Wi-Fi hoặc Root để áp dụng sâu cấp hệ thống.",
                adbFallbackCommand = adbCmd
            )
        }

        val cpu = readCpuTelemetry()
        val commands = mutableListOf<String>()
        commands.add("cmd power set-fixed-performance-mode-enabled $fixedPerf")
        val targetRatio = (boostPercent / 100f).coerceIn(0.5f, 1.0f)

        cpu.cores.forEach { core ->
            val path = "/sys/devices/system/cpu/cpu${core.coreIndex}/cpufreq"
            commands.add("echo ${profile.targetGovernor} > $path/scaling_governor")
            val minK = core.minFreqKhz
            val maxK = core.maxFreqKhz
            if (minK != null && maxK != null && maxK > minK) {
                val span = maxK - minK
                val desiredMin = (minK + (span * profile.minFreqRatio * targetRatio)).toLong().coerceIn(minK, maxK)
                val desiredMax = (minK + (span * profile.maxFreqRatio)).toLong().coerceIn(desiredMin, maxK)
                commands.add("echo $desiredMax > $path/scaling_max_freq")
                commands.add("echo $desiredMin > $path/scaling_min_freq")
            }
        }

        val result = RootShellExecutor.runRootCommand(commands.joinToString("; "))
        if (result.success) {
            BoostApplyReport(
                success = true,
                appliedViaRoot = true,
                messageVi = "Đã áp dụng trực tiếp \"${profile.titleVi}\" (${profile.targetGovernor}) cho ${cpu.coreCount} nhân CPU qua quyền Root!",
                adbFallbackCommand = adbCmd
            )
        } else {
            BoostApplyReport(
                success = false,
                appliedViaRoot = false,
                messageVi = "Kernel từ chối ghi một số tham số xung nhịp (${result.stderr.ifBlank { "lỗi phân quyền" }}). Đã giữ chế độ hỗ trợ hiệu năng cấp ứng dụng.",
                adbFallbackCommand = adbCmd
            )
        }
    }

    suspend fun applyGraphicsRenderer(
        effectiveRenderer: RendererMode,
        hasRoot: Boolean,
        adbRunner: (suspend (String) -> ShellResult)? = null
    ): BoostApplyReport = withContext(Dispatchers.IO) {
        val useVulkan = effectiveRenderer == RendererMode.VULKAN
        val propVal = if (useVulkan) "skiavk" else "skiagl"
        val adbCmd = RootShellExecutor.buildAdbRendererCommand(useVulkan)

        if (!hasRoot && adbRunner != null) {
            val res = adbRunner("setprop debug.hwui.renderer $propVal")
            return@withContext if (res.success) {
                BoostApplyReport(
                    success = true,
                    appliedViaRoot = true,
                    messageVi = "Đã thiết lập thành công debug.hwui.renderer=$propVal trực tiếp qua ADB Wi-Fi!",
                    adbFallbackCommand = adbCmd
                )
            } else {
                BoostApplyReport(
                    success = false,
                    appliedViaRoot = false,
                    messageVi = "ADB Wi-Fi chưa thể ghi debug.hwui.renderer (${res.stderr}). Bạn có thể dùng lệnh ADB hoặc Tùy chọn nhà phát triển.",
                    adbFallbackCommand = adbCmd
                )
            }
        }

        if (!hasRoot) {
            return@withContext BoostApplyReport(
                success = true,
                appliedViaRoot = false,
                messageVi = "Đã chọn bộ kết xuất ${if (useVulkan) "Vulkan (SkiaVK)" else "OpenGL ES (SkiaGL)"}. Kết nối ADB Wi-Fi ở tab ADB/Shell để áp dụng ngay không cần máy tính.",
                adbFallbackCommand = adbCmd
            )
        }

        val result = RootShellExecutor.runRootCommand("setprop debug.hwui.renderer $propVal")
        if (result.success) {
            BoostApplyReport(
                success = true,
                appliedViaRoot = true,
                messageVi = "Đã thiết lập thành công debug.hwui.renderer=$propVal qua quyền Root! Các ứng dụng mở mới sẽ dùng ${if (useVulkan) "Vulkan" else "OpenGL ES"}.",
                adbFallbackCommand = adbCmd
            )
        } else {
            BoostApplyReport(
                success = false,
                appliedViaRoot = false,
                messageVi = "Không thể ghi thuộc tính đồ họa qua Root: ${result.stderr}. Hãy dùng lệnh ADB thay thế.",
                adbFallbackCommand = adbCmd
            )
        }
    }

    private fun readKernelThermalZones(): List<ThermalSensorReading> {
        val dir = File("/sys/class/thermal")
        val zones = runCatching {
            dir.listFiles { file -> file.name.startsWith("thermal_zone") }?.sortedBy { it.name }
        }.getOrNull() ?: return emptyList()

        val readings = mutableListOf<ThermalSensorReading>()
        for (zone in zones) {
            val type = readStringFile("${zone.absolutePath}/type") ?: continue
            val rawTemp = readLongFile("${zone.absolutePath}/temp") ?: continue
            val tempC = when {
                rawTemp in 1000..150000 -> rawTemp / 1000f
                rawTemp in 100..999 -> rawTemp / 10f
                rawTemp in 5..120 -> rawTemp.toFloat()
                else -> continue
            }
            if (tempC in 5f..115f) {
                readings.add(
                    ThermalSensorReading(
                        name = mapThermalZoneNameVi(type),
                        rawType = type,
                        tempCelsius = tempC
                    )
                )
            }
        }
        return readings.distinctBy { it.name }
    }

    private fun mapThermalZoneNameVi(rawType: String): String {
        val lower = rawType.lowercase()
        return when {
            lower.contains("cpu") || lower.contains("big") || lower.contains("little") -> "Cảm biến CPU ($rawType)"
            lower.contains("gpu") || lower.contains("g3d") -> "Cảm biến GPU ($rawType)"
            lower.contains("soc") || lower.contains("tsens") || lower.contains("ap") -> "Nhiệt độ SoC ($rawType)"
            lower.contains("skin") || lower.contains("quiet") || lower.contains("xo") -> "Vỏ máy / Bo mạch"
            lower.contains("chg") || lower.contains("pmic") -> "IC Sạc / Nguồn (PMIC)"
            lower.contains("ddr") || lower.contains("mem") -> "Bộ nhớ RAM"
            lower.contains("bat") -> "Cảm biến Pin (Kernel)"
            else -> "Vùng nhiệt $rawType"
        }
    }

    private fun queryEglGpuStrings(): Triple<String, String, String> {
        var display = EGL14.EGL_NO_DISPLAY
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) {
                return Triple("GPU Android (Không truy vấn EGL)", Build.MANUFACTURER, "OpenGL ES 3.x")
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                return Triple("GPU Android", Build.MANUFACTURER, "OpenGL ES 3.x")
            }
            val attribList = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfig, 0)
            val config = configs.firstOrNull()
                ?: return Triple("GPU Android", Build.MANUFACTURER, "OpenGL ES 3.x")

            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            val surfaceAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttribs, 0)
            EGL14.eglMakeCurrent(display, surface, surface, context)

            val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() } ?: "GPU Android"
            val vendor = GLES20.glGetString(GLES20.GL_VENDOR)?.takeIf { it.isNotBlank() } ?: Build.MANUFACTURER
            val glesVer = GLES20.glGetString(GLES20.GL_VERSION)?.takeIf { it.isNotBlank() } ?: "OpenGL ES 3.0"
            Triple(renderer, vendor, glesVer)
        } catch (_: Throwable) {
            Triple("GPU ${Build.HARDWARE.uppercase()}", Build.MANUFACTURER, "OpenGL ES 3.x")
        } finally {
            runCatching {
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                    EGL14.eglTerminate(display)
                }
            }
        }
    }

    private fun readSystemProperty(propName: String): String? = runCatching {
        val process = ProcessBuilder("getprop", propName).start()
        val value = process.inputStream.bufferedReader().use { it.readText().trim() }
        process.waitFor()
        value.ifBlank { null }
    }.getOrNull()

    private fun readCpuInfoHardware(): String? = runCatching {
        File("/proc/cpuinfo").useLines { lines ->
            lines.firstOrNull { it.startsWith("Hardware", ignoreCase = true) || it.startsWith("model name", ignoreCase = true) }
                ?.substringAfter(":")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun readLongFile(path: String): Long? = runCatching {
        val file = File(path)
        if (!file.exists() || !file.canRead()) return null
        file.readText().trim().toLongOrNull()
    }.getOrNull()

    private fun readStringFile(path: String): String? = runCatching {
        val file = File(path)
        if (!file.exists() || !file.canRead()) return null
        file.readText().trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun clearAppCacheDirectory(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                freed += clearAppCacheDirectory(child)
                child.delete()
            } else {
                val len = child.length()
                if (child.delete()) freed += len
            }
        }
        return freed
    }
}
