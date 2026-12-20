package com.chanakya4code.sitepilot

import android.app.Application
import com.chanakya4code.sitepilot.di.AppContainer
import com.chanakya4code.sitepilot.mesh.MeshForegroundService

class SitePilotApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MeshForegroundService.ensureNotificationChannel(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            container.aiPipelineCoordinator.releaseIdleResources()
        }
    }
}
