package com.example.data.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ShellResult(
    val success: Boolean,
    val stdout: String,
    val stderr: String,
    val exitCode: Int
)

object RootShellExecutor {

    private val suBinaryPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su",
        "/su/bin/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su"
    )

    suspend fun checkRootAccess(): Boolean = withContext(Dispatchers.IO) {
        val binaryPresent = suBinaryPaths.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        if (!binaryPresent) {
            return@withContext false
        }
        val probe = runRootCommand("id")
        probe.success && probe.stdout.contains("uid=0")
    }

    suspend fun runRootCommand(command: String): ShellResult = withContext(Dispatchers.IO) {
        runCatching {
            val process = ProcessBuilder("su", "-c", command).start()
            val stdout = process.inputStream.bufferedReader().use { it.readText().trim() }
            val stderr = process.errorStream.bufferedReader().use { it.readText().trim() }
            val exitCode = process.waitFor()
            ShellResult(
                success = exitCode == 0,
                stdout = stdout,
                stderr = stderr,
                exitCode = exitCode
            )
        }.getOrElse { ex ->
            ShellResult(
                success = false,
                stdout = "",
                stderr = ex.message ?: "Không thể chạy lệnh su",
                exitCode = -1
            )
        }
    }

    fun buildAdbUninstallCommand(packageName: String): String =
        "adb shell pm uninstall -k --user 0 $packageName"

    fun buildAdbDisableCommand(packageName: String): String =
        "adb shell pm disable-user --user 0 $packageName"

    fun buildAdbRestoreCommand(packageName: String): String =
        "adb shell cmd package install-existing $packageName && adb shell pm enable $packageName"

    fun buildAdbRendererCommand(useVulkan: Boolean): String =
        if (useVulkan) {
            "adb shell setprop debug.hwui.renderer skiavk"
        } else {
            "adb shell setprop debug.hwui.renderer skiagl"
        }

    fun buildAdbPerformanceCommand(enableFixedPerf: Boolean): String =
        "adb shell cmd power set-fixed-performance-mode-enabled $enableFixedPerf"
}
