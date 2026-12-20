package com.chanakya4code.sitepilot.ui.i18n

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.sitepilot.ai.LocalModelStatus
import com.chanakya4code.sitepilot.data.model.FeedFilter
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.SyncEventType
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.model.UserRole
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.HairlineBorder
import com.chanakya4code.sitepilot.ui.theme.InkPrimary
import com.chanakya4code.sitepilot.ui.theme.InkSecondary
import com.chanakya4code.sitepilot.ui.theme.InkTertiary
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import com.chanakya4code.sitepilot.ui.theme.TerracottaBorder

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val englishLabel: String,
    val shortBadge: String
) {
    ENGLISH("en", "English", "English", "EN"),
    HINDI("hi", "हिन्दी", "Hindi", "HI"),
    MARATHI("mr", "मराठी", "Marathi", "MR"),
    KANNADA("kn", "ಕನ್ನಡ", "Kannada", "KN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ENGLISH
    }
}

/**
 * Interface-backed string table so each language object has zero constructor arguments
 * (avoiding the JVM 255-parameter constructor/copy limit of giant data classes) while
 * keeping compile-time exhaustiveness across English, Hindi, and Marathi.
 */
interface AppStrings {
    val language: AppLanguage
    // Common
    val appLanguageLabel: String
    val appLanguageHint: String
    val back: String
    val cancel: String
    val unlock: String
    val remove: String
    val add: String
    val edit: String
    val active: String
    val zeroCloud: String
    val openSync: String
    val openSyncTag: String
    val pinProtected: String
    val unspecified: String
    // Header & Telemetry HUD
    val toggleTelemetryBar: String
    val nearbyMesh: String
    val offlineVerified: String
    val radiosActive: String
    val hudPeers: String
    val hudAi: String
    val hudTemp: String
    val hudRam: String
    val aiIdle: String
    val aiRecording: String
    val aiListening: String
    val aiStt: String
    val aiLlm: String
    // Radio warning banner
    val localSyncPaused: String
    val localSyncPausedBody: String
    val wifiSettings: String
    val bluetooth: String
    // Severity, Category, Status, Roles, Signature, Filters
    val sevCritical: String
    val sevHigh: String
    val sevMedium: String
    val sevLow: String
    val catElectrical: String
    val catPlumbing: String
    val catStructural: String
    val catSafety: String
    val catHvac: String
    val catGeneral: String
    val statusOpen: String
    val statusInProgress: String
    val statusResolved: String
    val roleInspector: String
    val roleEngineer: String
    val roleSupervisor: String
    val roleInspectorShort: String
    val roleEngineerShort: String
    val roleSupervisorShort: String
    val roleInspectorSummary: String
    val roleEngineerSummary: String
    val roleSupervisorSummary: String
    val sigVerified: String
    val sigSignedCompact: String
    val sigUnsigned: String
    val sigInvalid: String
    val filterAll: String
    val filterViaMesh: String
    // Feed Screen & Ticket Card
    val newSnag: String
    val metricOpen: String
    val metricCritical: String
    val metricSynced: String
    val searchPlaceholder: String
    val clearSearch: String
    val fieldLog: String
    val recordSingular: String
    val recordPlural: String
    val emptyFilteredTitle: String
    val emptyDefaultTitle: String
    val emptyFilteredBody: String
    val emptyDefaultBody: String
    val noPhoto: String
    val meshSync: String
    val capturedLocally: String
    val cryptographicallySigned: String
    // Capture Screen
    val captureTitle: String
    val captureSubtitle: String
    val onDeviceLlm: String
    val offlineMode: String
    val capturedDefect: String
    val retake: String
    val compressingImage: String
    val cameraPermissionNeeded: String
    val allowCamera: String
    val takePhoto: String
    val noGps: String
    val voiceSectionTitle: String
    val stepRecord: String
    val stepTranscribe: String
    val stepStructure: String
    val voiceAutoDetectHint: String
    val tinyEnVoiceAdvisory: String
    val stopRecordingFmt: String
    val recordVoiceNote: String
    val transcribingAudio: String
    val extractingFields: String
    val transcriptLabel: String
    val transcriptPlaceholder: String
    val sequentialModeHint: String
    val analyze: String
    val ticketDetailsHeader: String
    val titleRequired: String
    val severityLabel: String
    val tradeCategoryLabel: String
    val locationLabel: String
    val locationPlaceholder: String
    val actionRequiredLabel: String
    val technicalDescriptionLabel: String
    val saveAndBroadcast: String
    val errRecordOrTypeFirst: String
    val errAddTitleBeforeSave: String
    val errPhotoCompressionPrefix: String
    val errCameraUnavailablePrefix: String
    val errCaptureFailedPrefix: String
    val errSaveTicketPrefix: String
    // Detail Screen
    val recordNotFound: String
    val inspectionRecord: String
    val refPrefix: String
    val shareTicketPdf: String
    val exportTicketPdf: String
    val zoomResetFmt: String
    val zoomHint: String
    val noPhotoAttached: String
    val hqPending: String
    val actionRequiredHeader: String
    val fieldMetadataHeader: String
    val metaLocation: String
    val metaBearing: String
    val metaNotRecorded: String
    val metaCoordinates: String
    val metaNoGpsUnderground: String
    val metaRecordedBy: String
    val metaSignerBadge: String
    val metaSiteCode: String
    val metaCreationIntegrity: String
    val metaCreated: String
    val metaUpdated: String
    val metaSource: String
    val metaSourceMesh: String
    val metaSourceDevice: String
    val metaSignedOffBy: String
    val metaApprovalBadge: String
    val metaApprovalIntegrity: String
    val metaPhotoDigest: String
    val voiceAndSummaryTitle: String
    val originalVoiceTranscriptHeader: String
    val noVoiceTranscript: String
    val structuredSummaryHeader: String
    val supervisorDialogTitleFmt: String
    val supervisorDialogSubtitleFmt: String
    val actionSignOff: String
    val actionReopen: String
    val signOffWithPinResolve: String
    val markResolvedSignOff: String
    val supervisorRequiredToResolve: String
    val switchToSupervisor: String
    val markInProgress: String
    val resolvedAndSignedOff: String
    val approvedByFmt: String
    val reopenTicket: String
    val bannerResolved: String
    val bannerInProgress: String
    val bannerReopened: String
    val bannerNeedProfile: String
    val bannerSupervisorOnly: String
    val pdfExportFailedPrefix: String
    // Mesh Radar Screen
    val radarTitle: String
    val radarSubtitle: String
    val localMeshSync: String
    val syncNow: String
    val exportPdf: String
    val shareFullPdfTitle: String
    val noProfile: String
    val sitePrefix: String
    val keystoreBadgeFmt: String
    val devicePrefixFmt: String
    val switchCountFmt: String
    val editProfile: String
    val connectedCrewHeader: String
    val onlineCountFmt: String
    val noPeersConnected: String
    val aiRuntimesTitle: String
    val refreshStatus: String
    val sttTileTitle: String
    val llmTileTitle: String
    val llmProvisionedFmt: String
    val llmNotPushed: String
    val sttMultilingualReady: String
    val sttEnglishOnlyReady: String
    val sttAarLoadedNoModel: String
    val sttOnnxMissingAar: String
    val sttFallbackActive: String
    val upgradeMultilingualTitle: String
    val provisionViaAdbTitle: String
    val copiedAdbCommand: String
    val copyCommand: String
    val syncActivityLogHeader: String
    val clearLog: String
    val noSyncEvents: String
    val msgGrantMeshPermissions: String
    val msgNoPeersToSync: String
    val msgManifestBroadcastFmt: String
    // Onboarding & Profile UI
    val offlineIdentitySetup: String
    val createLocalProfileTitle: String
    val createLocalProfileBody: String
    val sharedPhoneHint: String
    val generatingKeypair: String
    val createLocalIdContinue: String
    val fullNameRequired: String
    val fullNamePlaceholder: String
    val roleLabel: String
    val tradeTeamLabel: String
    val tradeTeamPlaceholder: String
    val siteCodeLabel: String
    val siteCodePlaceholder: String
    val siteCodeHelper: String
    val pinOptionalLabel: String
    val pinHelperDefault: String
    val pinNewKeepLabel: String
    val pinNewKeepHelper: String
    val pinPbkdf2Helper: String
    val pinWillBeRemoved: String
    val removeExistingPin: String
    val enterPinLabel: String
    val addCrewProfileTitle: String
    val editProfileTitle: String
    val createProfileBtn: String
    val saveChangesBtn: String
    val switchAccountTitle: String
    val localProfileCountFmt: String
    val switchToTitleFmt: String
    val removeProfileTitleFmt: String
    val switchPinSubtitleFmt: String
    val removePinSubtitle: String
    val toastSwitchedFmt: String
    val toastRemovedFmt: String
    val toastCreatedSwitchedFmt: String
    val toastProfileUpdated: String
    // Mesh status strings
    val meshStopped: String
    val meshMissingPermissions: String
    val meshWaitingRadios: String
    val meshAdvertisingDiscovering: String
    val meshActiveCluster: String
    val meshPermissionDeniedPrefix: String
    val meshErrorPrefix: String
    // Peer status
    val peerConnected: String
    // Foreground notification
    val notifTitle: String
    val notifScanning: String
    val notifConnectedFmt: String
    val notifPause: String
    val notifChannelName: String
    val notifChannelDesc: String
    // Sync Event Type labels
    val syncEventStarted: String
    val syncEventStopped: String
    val syncEventDiscovered: String
    val syncEventConnected: String
    val syncEventDisconnected: String
    val syncEventSentManifest: String
    val syncEventReceivedManifest: String
    val syncEventSentTicket: String
    val syncEventReceivedTicket: String
    val syncEventSentPhoto: String
    val syncEventReceivedPhoto: String
    val syncEventError: String

    fun severityLabel(severity: TicketSeverity): String = when (severity) {
        TicketSeverity.CRITICAL -> sevCritical
        TicketSeverity.HIGH -> sevHigh
        TicketSeverity.MEDIUM -> sevMedium
        TicketSeverity.LOW -> sevLow
    }

    fun categoryLabel(category: TicketCategory): String = when (category) {
        TicketCategory.ELECTRICAL -> catElectrical
        TicketCategory.PLUMBING -> catPlumbing
        TicketCategory.STRUCTURAL -> catStructural
        TicketCategory.SAFETY -> catSafety
        TicketCategory.HVAC -> catHvac
        TicketCategory.GENERAL -> catGeneral
    }

    fun statusLabel(status: TicketStatus): String = when (status) {
        TicketStatus.OPEN -> statusOpen
        TicketStatus.IN_PROGRESS -> statusInProgress
        TicketStatus.RESOLVED -> statusResolved
    }

    fun roleLabel(role: UserRole): String = when (role) {
        UserRole.INSPECTOR -> roleInspector
        UserRole.ENGINEER -> roleEngineer
        UserRole.SUPERVISOR -> roleSupervisor
    }

    fun roleShortLabel(role: UserRole): String = when (role) {
        UserRole.INSPECTOR -> roleInspectorShort
        UserRole.ENGINEER -> roleEngineerShort
        UserRole.SUPERVISOR -> roleSupervisorShort
    }

    fun roleSummary(role: UserRole): String = when (role) {
        UserRole.INSPECTOR -> roleInspectorSummary
        UserRole.ENGINEER -> roleEngineerSummary
        UserRole.SUPERVISOR -> roleSupervisorSummary
    }

    fun signatureLabel(verification: SignatureVerification, compact: Boolean = false): String =
        when (verification) {
            SignatureVerification.VERIFIED -> if (compact) sigSignedCompact else sigVerified
            SignatureVerification.UNSIGNED -> sigUnsigned
            SignatureVerification.INVALID -> sigInvalid
        }

    fun filterLabel(filter: FeedFilter): String = when (filter) {
        FeedFilter.ALL -> filterAll
        FeedFilter.CRITICAL -> sevCritical
        FeedFilter.HIGH -> sevHigh
        FeedFilter.OPEN -> statusOpen
        FeedFilter.RESOLVED -> statusResolved
        FeedFilter.VIA_MESH -> filterViaMesh
    }

    fun syncEventLabel(rawEventType: String): String = when (rawEventType) {
        SyncEventType.SERVICE_STARTED.name -> syncEventStarted
        SyncEventType.SERVICE_STOPPED.name -> syncEventStopped
        SyncEventType.DISCOVERED.name -> syncEventDiscovered
        SyncEventType.CONNECTED.name -> syncEventConnected
        SyncEventType.DISCONNECTED.name -> syncEventDisconnected
        SyncEventType.SENT_MANIFEST.name -> syncEventSentManifest
        SyncEventType.RECEIVED_MANIFEST.name -> syncEventReceivedManifest
        SyncEventType.SENT_TICKET.name -> syncEventSentTicket
        SyncEventType.RECEIVED_TICKET.name -> syncEventReceivedTicket
        SyncEventType.SENT_PHOTO.name -> syncEventSentPhoto
        SyncEventType.RECEIVED_PHOTO.name -> syncEventReceivedPhoto
        SyncEventType.ERROR.name -> syncEventError
        else -> rawEventType.replace("_", " ")
    }

    fun aiActivityLabel(raw: String): String = when (raw) {
        "Idle" -> aiIdle
        "Recording" -> aiRecording
        "Listening" -> aiListening
        "STT" -> aiStt
        "LLM" -> aiLlm
        else -> raw
    }

    fun meshStatusText(raw: String): String = when {
        raw == "Mesh stopped" -> meshStopped
        raw == "Missing Bluetooth / Nearby Wi-Fi / Location permissions" -> meshMissingPermissions
        raw == "Waiting for Wi-Fi & Bluetooth radios" -> meshWaitingRadios
        raw == "Advertising & discovering (P2P_CLUSTER)" -> meshAdvertisingDiscovering
        raw == "Active · P2P_CLUSTER" -> meshActiveCluster
        raw.startsWith("Permission denied: ") ->
            "$meshPermissionDeniedPrefix ${raw.removePrefix("Permission denied: ")}"
        raw.startsWith("Mesh error: ") ->
            "$meshErrorPrefix ${raw.removePrefix("Mesh error: ")}"
        else -> raw
    }

    fun peerStatusText(raw: String): String = when {
        raw.equals("Connected", ignoreCase = true) -> peerConnected
        else -> raw
    }

    fun sttSummaryText(status: LocalModelStatus): String = when {
        status.sttModelReady && status.sttIsMultilingual -> sttMultilingualReady
        status.sherpaAarPresent && status.hasSttModelFiles && !status.sttIsMultilingual -> sttEnglishOnlyReady
        status.sherpaAarPresent && !status.hasSttModelFiles -> sttAarLoadedNoModel
        !status.sherpaAarPresent && status.hasSttModelFiles -> sttOnnxMissingAar
        else -> sttFallbackActive
    }
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.HINDI -> HindiStrings
    AppLanguage.MARATHI -> MarathiStrings
    AppLanguage.KANNADA -> KannadaStrings
}

@Composable
fun AppLanguageDropdownButton(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CardSurface)
                .border(
                    0.85.dp,
                    if (expanded) TerracottaBorder else HairlineBorder,
                    RoundedCornerShape(10.dp)
                )
                .clickable { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = s.appLanguageLabel,
                tint = if (expanded) Terracotta else InkSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = selected.shortBadge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = CardSurface
        ) {
            AppLanguage.entries.forEach { lang ->
                val isSelected = lang == selected
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) Terracotta else InkPrimary
                            )
                            if (lang != AppLanguage.ENGLISH) {
                                Text(
                                    text = lang.englishLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkTertiary
                                )
                            }
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Terracotta,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        onSelect(lang)
                        expanded = false
                    }
                )
            }
        }
    }
}
