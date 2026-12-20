package com.chanakya4code.sitepilot.ui.radar

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chanakya4code.sitepilot.ai.LocalModelStatus
import com.chanakya4code.sitepilot.ai.ModelLocations
import com.chanakya4code.sitepilot.data.local.SyncLogEntity
import com.chanakya4code.sitepilot.data.local.UserProfileEntity
import com.chanakya4code.sitepilot.data.model.PeerInfo
import com.chanakya4code.sitepilot.data.model.RadioState
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.data.repository.ProfileRepository
import com.chanakya4code.sitepilot.data.repository.TicketRepository
import com.chanakya4code.sitepilot.export.OfflinePdfExporter
import com.chanakya4code.sitepilot.mesh.MeshForegroundService
import com.chanakya4code.sitepilot.mesh.NearbyMeshManager
import com.chanakya4code.sitepilot.mesh.RadioStateChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MeshRadarViewModel(
    private val appContext: Context,
    private val repository: TicketRepository,
    private val identityPreferences: IdentityPreferences,
    private val profileRepository: ProfileRepository,
    private val meshManager: NearbyMeshManager,
    private val radioStateChecker: RadioStateChecker,
    private val pdfExporter: OfflinePdfExporter
) : ViewModel() {

    val deviceId: String = identityPreferences.deviceId
    val activeProfile: StateFlow<UserProfileEntity?> = profileRepository.activeProfile
    val allProfiles: StateFlow<List<UserProfileEntity>> = profileRepository.profiles
    val isMeshRunning: StateFlow<Boolean> = meshManager.isRunning
    val meshStatusMessage: StateFlow<String> = meshManager.statusMessage
    val connectedPeers: StateFlow<List<PeerInfo>> = meshManager.peers
    val radioState: StateFlow<RadioState> = radioStateChecker.radioState

    val syncLogs: StateFlow<List<SyncLogEntity>> = repository
        .observeSyncLogs()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _modelStatus = MutableStateFlow(ModelLocations.inspectStatus(appContext))
    val modelStatus: StateFlow<LocalModelStatus> = _modelStatus.asStateFlow()

    private val _isExportingPdf = MutableStateFlow(false)
    val isExportingPdf: StateFlow<Boolean> = _isExportingPdf.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun toggleMeshService(enable: Boolean) {
        if (enable) {
            val started = MeshForegroundService.startService(appContext)
            if (!started) {
                _message.value = "Grant Location, Bluetooth, and Nearby Wi-Fi permissions first."
            }
        } else {
            MeshForegroundService.stopService(appContext)
        }
    }

    fun forceSyncAllPeers() {
        val count = meshManager.peers.value.size
        if (count == 0) {
            _message.value = "No connected peers yet. Keep Wi-Fi & Bluetooth ON near another device."
            return
        }
        meshManager.broadcastManifestToAllPeers()
        _message.value = "Manifest broadcast triggered to $count peer(s)."
    }

    fun refreshModelStatus() {
        _modelStatus.value = ModelLocations.inspectStatus(appContext)
    }

    fun exportFullPdfReport(onReady: (Intent) -> Unit) {
        if (_isExportingPdf.value) return
        _isExportingPdf.value = true
        val profile = activeProfile.value
        viewModelScope.launch {
            runCatching {
                val allTickets = repository.getAllTickets()
                val file = pdfExporter.exportShiftReport(
                    tickets = allTickets,
                    inspectorName = profile?.displayName ?: identityPreferences.inspectorName.value,
                    deviceId = identityPreferences.deviceId,
                    roleLabel = profile?.let { UserRole.fromRaw(it.role).displayLabel }.orEmpty(),
                    badgeFingerprint = profile?.badgeFingerprint.orEmpty(),
                    siteCode = profile?.siteCode ?: identityPreferences.activeSiteCode.value
                )
                pdfExporter.buildShareIntent(file)
            }.onSuccess { shareIntent ->
                _isExportingPdf.value = false
                onReady(shareIntent)
            }.onFailure { err ->
                _isExportingPdf.value = false
                _message.value = "PDF export failed: ${err.message}"
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearSyncLogs()
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    class Factory(
        private val appContext: Context,
        private val repository: TicketRepository,
        private val identityPreferences: IdentityPreferences,
        private val profileRepository: ProfileRepository,
        private val meshManager: NearbyMeshManager,
        private val radioStateChecker: RadioStateChecker,
        private val pdfExporter: OfflinePdfExporter
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MeshRadarViewModel(
                appContext,
                repository,
                identityPreferences,
                profileRepository,
                meshManager,
                radioStateChecker,
                pdfExporter
            ) as T
    }
}
