package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ToiUuMayApp
import com.example.ui.theme.ToiUuMayTheme
import com.example.viewmodel.OptimizerEvent
import com.example.viewmodel.OptimizerViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: OptimizerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ToiUuMayTheme(darkTheme = true) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(state.settings.sustainedPerformanceMode) {
                    runCatching {
                        window.setSustainedPerformanceMode(state.settings.sustainedPerformanceMode)
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is OptimizerEvent.ShowMessage -> {
                                snackbarHostState.showSnackbar(
                                    message = event.message,
                                    duration = SnackbarDuration.Short
                                )
                            }

                            is OptimizerEvent.RequestUninstallUserApp -> {
                                launchSystemUninstall(event.packageName)
                            }

                            is OptimizerEvent.OpenAppDetailsSettings -> {
                                openAppDetails(event.packageName)
                            }

                            is OptimizerEvent.OpenPlayStore -> {
                                openPlayStore(event.packageName)
                            }

                            is OptimizerEvent.CopyTextToClipboard -> {
                                copyToClipboard(event.label, event.text)
                            }

                            is OptimizerEvent.SetSustainedPerformance -> {
                                runCatching {
                                    window.setSustainedPerformanceMode(event.enabled)
                                }
                            }

                            OptimizerEvent.OpenUsageAccessSettings -> {
                                runCatching {
                                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                }
                            }

                            OptimizerEvent.OpenDeveloperOptions -> {
                                openDeveloperOptions()
                            }

                            OptimizerEvent.OpenWirelessDebuggingSettings -> {
                                openWirelessDebuggingSettings()
                            }

                            OptimizerEvent.OpenStorageSettings -> {
                                runCatching {
                                    startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                                }.onFailure {
                                    runCatching {
                                        startActivity(Intent(Settings.ACTION_SETTINGS))
                                    }
                                }
                            }

                            OptimizerEvent.OpenShizukuApp -> {
                                runCatching {
                                    packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.let {
                                        startActivity(it)
                                    }
                                }
                            }
                        }
                    }
                }

                ToiUuMayApp(
                    state = state,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAllStatus()
    }

    private fun openDeveloperOptions() {
        runCatching {
            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    private fun openWirelessDebuggingSettings() {
        // Attempt direct Wireless Debugging screen on Android 11+, fall back cleanly to Developer Options
        val openedDirect = runCatching {
            val intent = Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS")
            startActivity(intent)
            true
        }.getOrDefault(false)
        if (!openedDirect) {
            openDeveloperOptions()
        }
    }

    private fun launchSystemUninstall(packageName: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }.onFailure {
            openAppDetails(packageName)
        }
    }

    private fun openAppDetails(packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun openPlayStore(packageName: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
        }.onFailure {
            runCatching {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                    )
                )
            }
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
