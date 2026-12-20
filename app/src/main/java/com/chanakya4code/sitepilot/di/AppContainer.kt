package com.chanakya4code.sitepilot.di

import android.content.Context
import com.chanakya4code.sitepilot.ai.AiPipelineCoordinator
import com.chanakya4code.sitepilot.ai.AndroidOfflineSttFallback
import com.chanakya4code.sitepilot.ai.AudioRecorderManager
import com.chanakya4code.sitepilot.ai.OfflineLlmEngine
import com.chanakya4code.sitepilot.ai.SherpaOnnxSttEngine
import com.chanakya4code.sitepilot.data.local.SitePilotDatabase
import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.data.repository.ProfileRepository
import com.chanakya4code.sitepilot.data.repository.TicketRepository
import com.chanakya4code.sitepilot.export.OfflinePdfExporter
import com.chanakya4code.sitepilot.hardware.CompassSensorManager
import com.chanakya4code.sitepilot.hardware.DeviceTelemetryMonitor
import com.chanakya4code.sitepilot.hardware.ImageCompressor
import com.chanakya4code.sitepilot.hardware.LocationHelper
import com.chanakya4code.sitepilot.mesh.NearbyMeshManager
import com.chanakya4code.sitepilot.mesh.RadioStateChecker
import com.chanakya4code.sitepilot.security.ProfileCryptoManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val identityPreferences = IdentityPreferences(appContext)
    val cryptoManager = ProfileCryptoManager()
    val database: SitePilotDatabase = SitePilotDatabase.create(appContext)

    val profileRepository = ProfileRepository(
        profileDao = database.userProfileDao(),
        identityPreferences = identityPreferences,
        cryptoManager = cryptoManager
    )

    val ticketRepository = TicketRepository(
        context = appContext,
        ticketDao = database.snagTicketDao(),
        syncLogDao = database.syncLogDao(),
        identityPreferences = identityPreferences,
        profileRepository = profileRepository,
        cryptoManager = cryptoManager
    )

    val compassSensorManager = CompassSensorManager(appContext)
    val locationHelper = LocationHelper(appContext)
    val imageCompressor = ImageCompressor()
    val telemetryMonitor = DeviceTelemetryMonitor(appContext)
    val radioStateChecker = RadioStateChecker(appContext)

    val audioRecorderManager = AudioRecorderManager()
    val sherpaOnnxSttEngine = SherpaOnnxSttEngine(appContext)
    val androidOfflineSttFallback = AndroidOfflineSttFallback(appContext)
    val offlineLlmEngine = OfflineLlmEngine(appContext)

    val aiPipelineCoordinator = AiPipelineCoordinator(
        recorder = audioRecorderManager,
        sherpaEngine = sherpaOnnxSttEngine,
        androidFallbackStt = androidOfflineSttFallback,
        llmEngine = offlineLlmEngine
    )

    val meshManager = NearbyMeshManager(
        context = appContext,
        repository = ticketRepository,
        identityPreferences = identityPreferences,
        radioStateChecker = radioStateChecker
    )

    val pdfExporter = OfflinePdfExporter(appContext)

    init {
        profileRepository.setOnIdentityChangedListener {
            meshManager.restartForIdentityChange()
        }
    }
}
