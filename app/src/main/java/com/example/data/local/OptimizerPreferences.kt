package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.optimizerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "optimizer_preferences"
)

enum class PerformanceProfile(
    val id: String,
    val titleVi: String,
    val subtitleVi: String,
    val targetGovernor: String,
    val minFreqRatio: Float,
    val maxFreqRatio: Float
) {
    POWERSAVE(
        id = "POWERSAVE",
        titleVi = "Tiết kiệm pin",
        subtitleVi = "Giảm xung nhịp tối đa, hạ nhiệt phần cứng và kéo dài thời lượng pin",
        targetGovernor = "powersave",
        minFreqRatio = 0.25f,
        maxFreqRatio = 0.65f
    ),
    BALANCED(
        id = "BALANCED",
        titleVi = "Cân bằng thông minh",
        subtitleVi = "Tự điều tiết xung CPU/GPU linh hoạt theo tác vụ thực tế",
        targetGovernor = "schedutil",
        minFreqRatio = 0.35f,
        maxFreqRatio = 0.85f
    ),
    PERFORMANCE(
        id = "PERFORMANCE",
        titleVi = "Tăng tốc CPU / GPU",
        subtitleVi = "Duy trì xung cao ổn định, ưu tiên độ mượt khi mở app và đa nhiệm",
        targetGovernor = "performance",
        minFreqRatio = 0.65f,
        maxFreqRatio = 1.0f
    ),
    OVERCLOCK(
        id = "OVERCLOCK",
        titleVi = "Ép xung tối đa",
        subtitleVi = "Khóa xung đỉnh tất cả nhân CPU & kích hoạt chế độ hiệu năng cố định",
        targetGovernor = "performance",
        minFreqRatio = 0.90f,
        maxFreqRatio = 1.0f
    );

    companion object {
        fun fromId(id: String?): PerformanceProfile =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class RendererMode(
    val id: String,
    val titleVi: String,
    val descriptionVi: String
) {
    AUTO(
        id = "AUTO",
        titleVi = "Tự động chọn tối ưu",
        descriptionVi = "Hệ thống tự phân tích GPU, Vulkan API, RAM và nhiệt độ để chọn OpenGL hoặc Vulkan"
    ),
    VULKAN(
        id = "VULKAN",
        titleVi = "Vulkan (SkiaVK)",
        descriptionVi = "Giảm tải CPU draw-call, tối ưu đa luồng và khung hình cao cho GPU hiện đại"
    ),
    OPENGL(
        id = "OPENGL",
        titleVi = "OpenGL ES (SkiaGL)",
        descriptionVi = "Độ tương thích cao, ổn định trên thiết bị cũ hoặc khi cần tiết kiệm bộ nhớ GPU"
    );

    companion object {
        fun fromId(id: String?): RendererMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class UserOptimizerSettings(
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val rendererMode: RendererMode = RendererMode.AUTO,
    val thermalLimitCelsius: Float = 43.0f,
    val autoThermalProtect: Boolean = true,
    val sustainedPerformanceMode: Boolean = false,
    val cpuFreqBoostPercent: Int = 80,
    val lastRamCleanedAt: Long = 0L,
    val lastRamFreedMb: Int = 0,
    val savedAdbHost: String = "127.0.0.1",
    val savedAdbPort: Int = 5555
)

class OptimizerPreferences(private val context: Context) {
    private object Keys {
        val PROFILE = stringPreferencesKey("performance_profile")
        val RENDERER = stringPreferencesKey("renderer_mode")
        val THERMAL_LIMIT = floatPreferencesKey("thermal_limit_c")
        val AUTO_THERMAL_PROTECT = booleanPreferencesKey("auto_thermal_protect")
        val SUSTAINED_PERF = booleanPreferencesKey("sustained_performance")
        val CPU_BOOST_PERCENT = intPreferencesKey("cpu_boost_percent")
        val LAST_RAM_CLEANED = longPreferencesKey("last_ram_cleaned_at")
        val LAST_RAM_FREED_MB = intPreferencesKey("last_ram_freed_mb")
        val ADB_HOST = stringPreferencesKey("saved_adb_host")
        val ADB_PORT = intPreferencesKey("saved_adb_port")
    }

    val settingsFlow: Flow<UserOptimizerSettings> = context.optimizerDataStore.data.map { prefs ->
        UserOptimizerSettings(
            performanceProfile = PerformanceProfile.fromId(prefs[Keys.PROFILE]),
            rendererMode = RendererMode.fromId(prefs[Keys.RENDERER]),
            thermalLimitCelsius = prefs[Keys.THERMAL_LIMIT] ?: 43.0f,
            autoThermalProtect = prefs[Keys.AUTO_THERMAL_PROTECT] ?: true,
            sustainedPerformanceMode = prefs[Keys.SUSTAINED_PERF] ?: false,
            cpuFreqBoostPercent = prefs[Keys.CPU_BOOST_PERCENT] ?: 80,
            lastRamCleanedAt = prefs[Keys.LAST_RAM_CLEANED] ?: 0L,
            lastRamFreedMb = prefs[Keys.LAST_RAM_FREED_MB] ?: 0,
            savedAdbHost = prefs[Keys.ADB_HOST] ?: "127.0.0.1",
            savedAdbPort = prefs[Keys.ADB_PORT] ?: 5555
        )
    }

    suspend fun setPerformanceProfile(profile: PerformanceProfile) {
        context.optimizerDataStore.edit { it[Keys.PROFILE] = profile.id }
    }

    suspend fun setRendererMode(mode: RendererMode) {
        context.optimizerDataStore.edit { it[Keys.RENDERER] = mode.id }
    }

    suspend fun setThermalLimit(celsius: Float) {
        context.optimizerDataStore.edit { it[Keys.THERMAL_LIMIT] = celsius.coerceIn(36f, 52f) }
    }

    suspend fun setAutoThermalProtect(enabled: Boolean) {
        context.optimizerDataStore.edit { it[Keys.AUTO_THERMAL_PROTECT] = enabled }
    }

    suspend fun setSustainedPerformance(enabled: Boolean) {
        context.optimizerDataStore.edit { it[Keys.SUSTAINED_PERF] = enabled }
    }

    suspend fun setCpuBoostPercent(percent: Int) {
        context.optimizerDataStore.edit { it[Keys.CPU_BOOST_PERCENT] = percent.coerceIn(50, 100) }
    }

    suspend fun recordRamClean(freedMb: Int) {
        context.optimizerDataStore.edit {
            it[Keys.LAST_RAM_CLEANED] = System.currentTimeMillis()
            it[Keys.LAST_RAM_FREED_MB] = freedMb
        }
    }

    suspend fun saveAdbEndpoint(host: String, port: Int) {
        context.optimizerDataStore.edit {
            it[Keys.ADB_HOST] = host.trim().ifBlank { "127.0.0.1" }
            it[Keys.ADB_PORT] = port.coerceIn(1, 65535)
        }
    }
}
