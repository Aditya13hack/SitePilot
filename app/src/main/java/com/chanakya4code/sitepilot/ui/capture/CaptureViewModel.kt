package com.chanakya4code.sitepilot.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chanakya4code.sitepilot.ai.AiPipelineCoordinator
import com.chanakya4code.sitepilot.ai.AiStage
import com.chanakya4code.sitepilot.ai.LlmExecutionMode
import com.chanakya4code.sitepilot.ai.SpeechLanguage
import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.data.repository.TicketRepository
import com.chanakya4code.sitepilot.hardware.CompassReading
import com.chanakya4code.sitepilot.hardware.GpsStamp
import com.chanakya4code.sitepilot.hardware.ImageCompressor
import com.chanakya4code.sitepilot.hardware.LocationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class CaptureFormState(
    val ticketId: String = UUID.randomUUID().toString(),
    val photoPath: String? = null,
    val photoSha256: String? = null,
    val photoSizeKb: Long = 0L,
    val isCompressingPhoto: Boolean = false,
    val compassReading: CompassReading? = null,
    val gpsStamp: GpsStamp? = null,
    val rawTranscript: String = "",
    val isMultilingualSttReady: Boolean = false,
    val title: String = "",
    val category: TicketCategory = TicketCategory.GENERAL,
    val severity: TicketSeverity = TicketSeverity.MEDIUM,
    val locationHint: String = "",
    val actionRequired: String = "",
    val description: String = "",
    val llmModeLabel: String? = null,
    val llmFallbackNote: String? = null,
    val aiLatencyMs: Long = 0L,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val savedSuccessfully: Boolean = false
)

class CaptureViewModel(
    private val repository: TicketRepository,
    private val identityPreferences: IdentityPreferences,
    private val imageCompressor: ImageCompressor,
    private val locationHelper: LocationHelper,
    val aiCoordinator: AiPipelineCoordinator
) : ViewModel() {

    private val _state = MutableStateFlow(
        CaptureFormState(isMultilingualSttReady = aiCoordinator.isSttMultilingual())
    )
    val state: StateFlow<CaptureFormState> = _state.asStateFlow()

    val aiStage: StateFlow<AiStage> = aiCoordinator.stage
    val partialTranscript: StateFlow<String> = aiCoordinator.partialTranscript
    val recordingSeconds: StateFlow<Int> = aiCoordinator.elapsedSeconds

    private var lockedCompassAtCapture: CompassReading? = null

    init {
        viewModelScope.launch {
            locationHelper.getLastKnownLocation(2_000L)?.let { stamp ->
                _state.update { current ->
                    if (current.gpsStamp == null) current.copy(gpsStamp = stamp) else current
                }
            }
        }
        viewModelScope.launch {
            aiCoordinator.stage.collect { stage ->
                when (stage) {
                    is AiStage.Completed -> {
                        val draft = stage.result.draft
                        _state.update { current ->
                            current.copy(
                                rawTranscript = stage.transcript,
                                title = draft.title,
                                category = TicketCategory.fromRaw(draft.category),
                                severity = TicketSeverity.fromRaw(draft.severity),
                                locationHint = draft.locationHint,
                                actionRequired = draft.actionRequired,
                                description = draft.description,
                                llmModeLabel = stage.result.mode.badgeLabel,
                                llmFallbackNote = stage.result.usedFallbackReason,
                                aiLatencyMs = stage.sttLatencyMs + stage.result.latencyMs,
                                errorMessage = null
                            )
                        }
                    }

                    is AiStage.Failed -> {
                        _state.update { it.copy(errorMessage = stage.message) }
                    }

                    else -> Unit
                }
            }
        }
    }

    fun updateLiveCompass(reading: CompassReading?) {
        if (_state.value.photoPath == null && reading != null) {
            _state.update { it.copy(compassReading = reading) }
        }
    }

    fun onRawPhotoCaptured(tempFile: File) {
        lockedCompassAtCapture = _state.value.compassReading
        val ticketId = _state.value.ticketId
        val targetFile = repository.photoFileFor(ticketId)
        _state.update { it.copy(isCompressingPhoto = true, errorMessage = null) }

        viewModelScope.launch {
            runCatching {
                imageCompressor.compressToTargetFile(tempFile, targetFile)
            }.onSuccess { compressed ->
                tempFile.delete()
                val gps = locationHelper.getLastKnownLocation(2_000L)
                _state.update { current ->
                    current.copy(
                        photoPath = compressed.file.absolutePath,
                        photoSha256 = compressed.sha256,
                        photoSizeKb = (compressed.sizeBytes / 1024L).coerceAtLeast(1L),
                        isCompressingPhoto = false,
                        compassReading = lockedCompassAtCapture ?: current.compassReading,
                        gpsStamp = gps ?: current.gpsStamp
                    )
                }
            }.onFailure { err ->
                tempFile.delete()
                _state.update {
                    it.copy(
                        isCompressingPhoto = false,
                        errorMessage = "Photo compression failed: ${err.message}"
                    )
                }
            }
        }
    }

    fun retakePhoto() {
        _state.value.photoPath?.let { path ->
            runCatching { File(path).delete() }
        }
        lockedCompassAtCapture = null
        _state.update {
            it.copy(
                photoPath = null,
                photoSha256 = null,
                photoSizeKb = 0L
            )
        }
    }

    fun toggleVoiceRecording() {
        when (aiCoordinator.stage.value) {
            is AiStage.Recording -> aiCoordinator.stopVoiceCapture()
            is AiStage.Transcribing, is AiStage.Structuring -> Unit
            else -> {
                _state.update {
                    it.copy(
                        errorMessage = null,
                        isMultilingualSttReady = aiCoordinator.isSttMultilingual()
                    )
                }
                aiCoordinator.startVoiceCapture(SpeechLanguage.AUTO)
            }
        }
    }

    fun runAiOnTranscript(emptyErrorMessage: String = "Record a voice note or type a description first.") {
        val text = _state.value.rawTranscript.trim()
        if (text.isEmpty()) {
            _state.update { it.copy(errorMessage = emptyErrorMessage) }
            return
        }
        _state.update { it.copy(errorMessage = null) }
        aiCoordinator.structureFromManualTranscript(text, SpeechLanguage.AUTO)
    }

    fun updateTranscript(value: String) = _state.update { it.copy(rawTranscript = value) }
    fun updateTitle(value: String) = _state.update { it.copy(title = value, errorMessage = null) }
    fun updateCategory(value: TicketCategory) = _state.update { it.copy(category = value) }
    fun updateSeverity(value: TicketSeverity) = _state.update { it.copy(severity = value) }
    fun updateLocationHint(value: String) = _state.update { it.copy(locationHint = value) }
    fun updateActionRequired(value: String) = _state.update { it.copy(actionRequired = value) }
    fun updateDescription(value: String) = _state.update { it.copy(description = value) }
    fun reportError(message: String) = _state.update { it.copy(errorMessage = message) }
    fun clearError() = _state.update { it.copy(errorMessage = null) }

    fun saveAndBroadcast(missingTitleError: String = "Add a title or voice note before saving.") {
        val current = _state.value
        val finalTitle = current.title.trim()
            .ifBlank { current.rawTranscript.trim().take(52) }
        if (finalTitle.isBlank()) {
            _state.update { it.copy(errorMessage = missingTitleError) }
            return
        }
        if (current.isSaving) return
        _state.update { it.copy(isSaving = true, errorMessage = null) }

        val now = System.currentTimeMillis()
        val entity = SnagTicketEntity(
            ticketId = current.ticketId,
            title = finalTitle,
            description = current.description.trim().ifBlank { finalTitle },
            rawTranscript = current.rawTranscript.trim(),
            category = current.category.name,
            locationHint = current.locationHint.trim().ifBlank { "Unspecified" },
            severity = current.severity.name,
            actionRequired = current.actionRequired.trim().ifBlank { "Inspect and remediate defect." },
            status = TicketStatus.OPEN.name,
            photoLocalPath = current.photoPath,
            photoSha256 = current.photoSha256,
            latitude = current.gpsStamp?.latitude,
            longitude = current.gpsStamp?.longitude,
            compassAzimuth = current.compassReading?.azimuthDegrees,
            compassCardinal = current.compassReading?.cardinal,
            createdByDeviceId = identityPreferences.deviceId,
            createdByUserName = identityPreferences.inspectorName.value,
            resolvedByUserName = null,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            receivedViaMesh = false,
            hqSyncPending = true
        )

        viewModelScope.launch {
            runCatching {
                repository.saveLocalTicket(entity)
            }.onSuccess {
                aiCoordinator.resetStage()
                _state.update { it.copy(isSaving = false, savedSuccessfully = true) }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Failed saving ticket: ${err.message}"
                    )
                }
            }
        }
    }

    fun initialAiModeBadge(): String =
        if (aiCoordinator.isLlmModelReady()) "Gemma 3 1B ready" else LlmExecutionMode.HEURISTIC.badgeLabel

    override fun onCleared() {
        aiCoordinator.resetStage()
        super.onCleared()
    }

    class Factory(
        private val repository: TicketRepository,
        private val identityPreferences: IdentityPreferences,
        private val imageCompressor: ImageCompressor,
        private val locationHelper: LocationHelper,
        private val aiCoordinator: AiPipelineCoordinator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CaptureViewModel(
                repository,
                identityPreferences,
                imageCompressor,
                locationHelper,
                aiCoordinator
            ) as T
    }
}
