package com.chanakya4code.sitepilot.ui.detail

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import com.chanakya4code.sitepilot.data.local.UserProfileEntity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.data.repository.ProfileRepository
import com.chanakya4code.sitepilot.data.repository.StatusUpdateResult
import com.chanakya4code.sitepilot.data.repository.TicketRepository
import com.chanakya4code.sitepilot.export.OfflinePdfExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(
    private val ticketId: String,
    private val repository: TicketRepository,
    private val identityPreferences: IdentityPreferences,
    private val profileRepository: ProfileRepository,
    private val pdfExporter: OfflinePdfExporter
) : ViewModel() {

    val ticket: StateFlow<SnagTicketEntity?> = repository
        .observeTicketById(ticketId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    val activeProfile: StateFlow<UserProfileEntity?> = profileRepository.activeProfile
    val allProfiles: StateFlow<List<UserProfileEntity>> = profileRepository.profiles

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingPinAction = MutableStateFlow<TicketStatus?>(null)
    val pendingPinAction: StateFlow<TicketStatus?> = _pendingPinAction.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _isVerifyingPin = MutableStateFlow(false)
    val isVerifyingPin: StateFlow<Boolean> = _isVerifyingPin.asStateFlow()

    fun requestStatusChange(newStatus: TicketStatus) {
        val currentTicket = ticket.value ?: return
        val signer = activeProfile.value
        if (signer == null) {
            _statusBanner.value = "Create a local profile before updating tickets."
            return
        }
        val existingStatus = TicketStatus.fromRaw(currentTicket.status)
        val requiresSupervisor = newStatus == TicketStatus.RESOLVED ||
            existingStatus == TicketStatus.RESOLVED

        if (requiresSupervisor && !UserRole.fromRaw(signer.role).canResolveAndSignOff) {
            _statusBanner.value = "Only a Supervisor can sign off or reopen resolved tickets. Switch profile to approve."
            return
        }

        if (requiresSupervisor && signer.hasPin) {
            _pinError.value = null
            _pendingPinAction.value = newStatus
            return
        }

        executeStatusChange(newStatus, enteredPin = null)
    }

    fun submitPinForPendingStatus(pin: String) {
        val status = _pendingPinAction.value ?: return
        _isVerifyingPin.value = true
        _pinError.value = null
        viewModelScope.launch {
            when (val res = repository.updateTicketStatus(ticketId, status, enteredPin = pin)) {
                is StatusUpdateResult.Updated -> {
                    _pendingPinAction.value = null
                    _statusBanner.value = bannerFor(status)
                }
                is StatusUpdateResult.Denied -> _pinError.value = res.reason
                is StatusUpdateResult.Failed -> {
                    _pendingPinAction.value = null
                    _statusBanner.value = res.reason
                }
            }
            _isVerifyingPin.value = false
        }
    }

    fun dismissPinDialog() {
        _pendingPinAction.value = null
        _pinError.value = null
    }

    private fun executeStatusChange(newStatus: TicketStatus, enteredPin: String?) {
        viewModelScope.launch {
            when (val res = repository.updateTicketStatus(ticketId, newStatus, enteredPin = enteredPin)) {
                is StatusUpdateResult.Updated -> _statusBanner.value = bannerFor(newStatus)
                is StatusUpdateResult.Denied -> _statusBanner.value = res.reason
                is StatusUpdateResult.Failed -> _statusBanner.value = res.reason
            }
        }
    }

    private fun bannerFor(newStatus: TicketStatus): String = when (newStatus) {
        TicketStatus.RESOLVED -> "Signed off as Resolved · Broadcasting to crew"
        TicketStatus.IN_PROGRESS -> "Marked In Progress · Broadcasting to crew"
        TicketStatus.OPEN -> "Reopened ticket · Broadcasting to crew"
    }

    fun exportSingleTicketPdf(onReady: (Intent) -> Unit) {
        val current = ticket.value ?: return
        val profile = activeProfile.value
        viewModelScope.launch {
            runCatching {
                val file = pdfExporter.exportShiftReport(
                    tickets = listOf(current),
                    inspectorName = profile?.displayName ?: identityPreferences.inspectorName.value,
                    deviceId = identityPreferences.deviceId,
                    roleLabel = profile?.let { UserRole.fromRaw(it.role).displayLabel }.orEmpty(),
                    badgeFingerprint = profile?.badgeFingerprint.orEmpty(),
                    siteCode = profile?.siteCode ?: identityPreferences.activeSiteCode.value
                )
                pdfExporter.buildShareIntent(file)
            }.onSuccess { intent ->
                onReady(intent)
            }.onFailure { err ->
                _statusBanner.value = "PDF export failed: ${err.message}"
            }
        }
    }

    fun consumeBanner() {
        _statusBanner.value = null
    }

    class Factory(
        private val ticketId: String,
        private val repository: TicketRepository,
        private val identityPreferences: IdentityPreferences,
        private val profileRepository: ProfileRepository,
        private val pdfExporter: OfflinePdfExporter
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DetailViewModel(ticketId, repository, identityPreferences, profileRepository, pdfExporter) as T
    }
}
