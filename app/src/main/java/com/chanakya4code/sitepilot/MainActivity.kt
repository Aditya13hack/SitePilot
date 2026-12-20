package com.chanakya4code.sitepilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chanakya4code.sitepilot.data.model.TelemetryState
import com.chanakya4code.sitepilot.mesh.MeshForegroundService
import com.chanakya4code.sitepilot.mesh.PermissionHelper
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.i18n.stringsFor
import com.chanakya4code.sitepilot.ui.navigation.SitePilotAppShell
import com.chanakya4code.sitepilot.ui.theme.SitePilotTheme
import kotlinx.coroutines.flow.combine

class MainActivity : ComponentActivity() {
    private val container by lazy { (application as SitePilotApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {
            val appLanguage by container.identityPreferences.appLanguage.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppStrings provides stringsFor(appLanguage)) {
                SitePilotTheme {
                    val permissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestMultiplePermissions()
                    ) {
                        container.radioStateChecker.refresh()
                        if (PermissionHelper.hasMeshPermissions(this@MainActivity)) {
                            MeshForegroundService.startService(this@MainActivity)
                        }
                    }

                    LaunchedEffect(Unit) {
                        val missing = PermissionHelper.missingPermissions(this@MainActivity)
                        if (missing.isNotEmpty()) {
                            permissionLauncher.launch(missing.toTypedArray())
                        } else {
                            MeshForegroundService.startService(this@MainActivity)
                        }
                    }

                    val telemetryFlow = remember(container) {
                        combine(
                            container.telemetryMonitor.observe(2_000L),
                            container.meshManager.peers,
                            container.aiPipelineCoordinator.metrics
                        ) { hardware, peers, ai ->
                            TelemetryState(
                                isAirplaneModeOn = hardware.isAirplaneModeOn,
                                connectedPeers = peers.size,
                                lastSttLatencyMs = ai.lastSttLatencyMs,
                                lastLlmLatencyMs = ai.lastLlmLatencyMs,
                                batteryTempCelsius = hardware.batteryTempCelsius,
                                appRamMb = hardware.appRamMb,
                                activeAiLabel = ai.activeLabel
                            )
                        }
                    }
                    val telemetry by telemetryFlow.collectAsStateWithLifecycle(initialValue = TelemetryState())

                    SitePilotAppShell(
                        container = container,
                        telemetry = telemetry
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.radioStateChecker.startMonitoring()
    }

    override fun onStop() {
        container.radioStateChecker.stopMonitoring()
        container.aiPipelineCoordinator.releaseIdleResources()
        super.onStop()
    }
}
