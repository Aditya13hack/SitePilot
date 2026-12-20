package com.chanakya4code.sitepilot.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.ui.components.CategoryPill
import com.chanakya4code.sitepilot.ui.components.SeverityBadge
import com.chanakya4code.sitepilot.ui.components.StatusPill
import com.chanakya4code.sitepilot.ui.components.severityAccent
import com.chanakya4code.sitepilot.ui.components.severityBorder
import com.chanakya4code.sitepilot.ui.components.severityContainer
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.profile.PinPromptDialog
import com.chanakya4code.sitepilot.ui.profile.RoleBadge
import com.chanakya4code.sitepilot.ui.profile.SignatureStatusBadge
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.Forest
import com.chanakya4code.sitepilot.ui.theme.ForestBorder
import com.chanakya4code.sitepilot.ui.theme.ForestDeep
import com.chanakya4code.sitepilot.ui.theme.ForestTint
import com.chanakya4code.sitepilot.ui.theme.HairlineBorder
import com.chanakya4code.sitepilot.ui.theme.InkPrimary
import com.chanakya4code.sitepilot.ui.theme.InkSecondary
import com.chanakya4code.sitepilot.ui.theme.InkTertiary
import com.chanakya4code.sitepilot.ui.theme.LinenCanvas
import com.chanakya4code.sitepilot.ui.theme.LinenHeaderTop
import com.chanakya4code.sitepilot.ui.theme.MonoMetricStyle
import com.chanakya4code.sitepilot.ui.theme.Ochre
import com.chanakya4code.sitepilot.ui.theme.OchreBorder
import com.chanakya4code.sitepilot.ui.theme.OchreTint
import com.chanakya4code.sitepilot.ui.theme.SandstoneSubtle
import com.chanakya4code.sitepilot.ui.theme.SandstoneWell
import com.chanakya4code.sitepilot.ui.theme.StrongBorder
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onBack: () -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val s = LocalAppStrings.current
    val ticket by viewModel.ticket.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingPinAction by viewModel.pendingPinAction.collectAsStateWithLifecycle()
    val pinError by viewModel.pinError.collectAsStateWithLifecycle()
    val isVerifyingPin by viewModel.isVerifyingPin.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val canSignOff = activeProfile?.let { UserRole.fromRaw(it.role).canResolveAndSignOff } ?: false

    if (pendingPinAction != null) {
        val actionLabel = if (pendingPinAction == TicketStatus.RESOLVED) s.actionSignOff else s.actionReopen
        PinPromptDialog(
            title = String.format(Locale.US, s.supervisorDialogTitleFmt, actionLabel),
            subtitle = String.format(
                Locale.US,
                s.supervisorDialogSubtitleFmt,
                activeProfile?.displayName ?: s.roleSupervisor
            ),
            confirmLabel = actionLabel,
            errorText = pinError,
            isBusy = isVerifyingPin,
            onDismiss = viewModel::dismissPinDialog,
            onConfirm = viewModel::submitPinForPendingStatus
        )
    }

    var showTranscriptComparison by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(banner) {
        banner?.let { raw ->
            val localized = when {
                raw == "Signed off as Resolved · Broadcasting to crew" -> s.bannerResolved
                raw == "Marked In Progress · Broadcasting to crew" -> s.bannerInProgress
                raw == "Reopened ticket · Broadcasting to crew" -> s.bannerReopened
                raw == "Create a local profile before updating tickets." -> s.bannerNeedProfile
                raw.startsWith("Only a Supervisor can sign off") -> s.bannerSupervisorOnly
                raw.startsWith("PDF export failed: ") ->
                    "${s.pdfExportFailedPrefix} ${raw.removePrefix("PDF export failed: ")}"
                else -> raw
            }
            snackbarHostState.showSnackbar(localized)
            viewModel.consumeBanner()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LinenCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val item = ticket
        if (item == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(s.recordNotFound, color = InkSecondary)
            }
            return@Scaffold
        }

        val severity = TicketSeverity.fromRaw(item.severity)
        val status = TicketStatus.fromRaw(item.status)
        val category = TicketCategory.fromRaw(item.category)
        val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.US) }
        val photoFile = item.photoLocalPath?.let { File(it) }?.takeIf { it.isFile }
        val accent = severityAccent(severity)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
        ) {
            // Refined light header bar with soft warm sand wash
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(LinenHeaderTop, LinenCanvas))
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.back,
                            tint = InkPrimary
                        )
                    }
                    Column {
                        Text(
                            text = s.inspectionRecord,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "${s.refPrefix}${item.ticketId.take(8).uppercase()}",
                            style = MonoMetricStyle,
                            color = InkTertiary
                        )
                    }
                }

                IconButton(
                    onClick = {
                        viewModel.exportSingleTicketPdf { shareIntent ->
                            runCatching {
                                context.startActivity(
                                    android.content.Intent.createChooser(shareIntent, s.shareTicketPdf)
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = s.exportTicketPdf,
                        tint = Terracotta
                    )
                }
            }

            // Photo frame on warm sandstone mat with pinch & double-tap zoom
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                shape = RoundedCornerShape(14.dp),
                color = SandstoneWell,
                border = BorderStroke(0.85.dp, HairlineBorder),
                shadowElevation = 1.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(264.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.1f) {
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        scale = 2.2f
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                if (newScale > 1f) {
                                    offsetX = (offsetX + pan.x).coerceIn(-450f, 450f)
                                    offsetY = (offsetY + pan.y).coerceIn(-350f, 350f)
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (photoFile != null) {
                        AsyncImage(
                            model = photoFile,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                )
                        )
                        Text(
                            text = if (scale > 1.05f) {
                                String.format(Locale.US, s.zoomResetFmt, (scale * 100).roundToInt())
                            } else {
                                s.zoomHint
                            },
                            style = MonoMetricStyle,
                            color = InkPrimary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .background(CardSurface.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
                                .border(0.75.dp, HairlineBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = InkTertiary, modifier = Modifier.size(38.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(s.noPhotoAttached, color = InkSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SeverityBadge(severity = severity)
                    CategoryPill(category = category)
                    StatusPill(status = status)
                    SignatureStatusBadge(
                        verification = SignatureVerification.fromRaw(item.signatureVerified),
                        compact = true
                    )
                    if (item.hqSyncPending) {
                        Row(
                            modifier = Modifier
                                .background(OchreTint, RoundedCornerShape(6.dp))
                                .border(0.75.dp, OchreBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = Ochre, modifier = Modifier.size(12.dp))
                            Text(s.hqPending, style = MaterialTheme.typography.labelMedium, color = Ochre)
                        }
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )

                // Action Required card with subtle severity wash
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = severityContainer(severity),
                    border = BorderStroke(0.85.dp, severityBorder(severity))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(accent)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 13.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = s.actionRequiredHeader,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.actionRequired,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = InkPrimary
                            )
                        }
                    }
                }

                // Inspection Metadata ledger
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.85.dp, HairlineBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = s.fieldMetadataHeader,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SandstoneSubtle)
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                        HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)

                        MetadataRow(s.metaLocation, item.locationHint)
                        RowDivider()
                        val compassLabel = if (item.compassAzimuth != null && !item.compassCardinal.isNullOrBlank()) {
                            "${item.compassAzimuth.roundToInt()}° ${item.compassCardinal}"
                        } else {
                            s.metaNotRecorded
                        }
                        MetadataRow(s.metaBearing, compassLabel, icon = Icons.Rounded.Explore, isMono = true)
                        RowDivider()
                        val gpsLabel = if (item.latitude != null && item.longitude != null) {
                            String.format(Locale.US, "%.6f, %.6f", item.latitude, item.longitude)
                        } else {
                            s.metaNoGpsUnderground
                        }
                        MetadataRow(s.metaCoordinates, gpsLabel, icon = Icons.Rounded.LocationOn, isMono = true)
                        RowDivider()
                        val creatorRoleSuffix = item.createdByRole?.let { " · ${s.roleLabel(UserRole.fromRaw(it))}" }.orEmpty()
                        MetadataRow(s.metaRecordedBy, "${item.createdByUserName}$creatorRoleSuffix")
                        item.createdByBadge?.let { badge ->
                            RowDivider()
                            MetadataRow(s.metaSignerBadge, badge, isMono = true)
                        }
                        item.siteCode?.takeIf { it.isNotBlank() }?.let { code ->
                            RowDivider()
                            MetadataRow(s.metaSiteCode, code, isMono = true)
                        }
                        RowDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.metaCreationIntegrity, style = MaterialTheme.typography.bodyMedium, color = InkTertiary)
                            SignatureStatusBadge(verification = SignatureVerification.fromRaw(item.signatureVerified))
                        }
                        RowDivider()
                        MetadataRow(s.metaCreated, dateFormat.format(Date(item.createdAtEpochMs)), isMono = true)
                        RowDivider()
                        MetadataRow(s.metaUpdated, dateFormat.format(Date(item.updatedAtEpochMs)), isMono = true)
                        RowDivider()
                        MetadataRow(
                            s.metaSource,
                            if (item.receivedViaMesh) s.metaSourceMesh else s.metaSourceDevice
                        )
                        item.resolvedByUserName?.let { resolver ->
                            val resRoleSuffix = item.resolvedByRole?.let { " · ${s.roleLabel(UserRole.fromRaw(it))}" }.orEmpty()
                            RowDivider()
                            MetadataRow(s.metaSignedOffBy, "$resolver$resRoleSuffix")
                            item.resolvedByBadge?.let { rBadge ->
                                RowDivider()
                                MetadataRow(s.metaApprovalBadge, rBadge, isMono = true)
                            }
                            RowDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(s.metaApprovalIntegrity, style = MaterialTheme.typography.bodyMedium, color = InkTertiary)
                                SignatureStatusBadge(verification = SignatureVerification.fromRaw(item.resolutionVerified))
                            }
                        }
                        item.photoSha256?.let { sha ->
                            RowDivider()
                            MetadataRow(s.metaPhotoDigest, "${sha.take(16)}…", isMono = true)
                        }
                    }
                }

                // Expandable Transcript vs Summary comparison
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.85.dp, HairlineBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTranscriptComparison = !showTranscriptComparison }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.voiceAndSummaryTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Icon(
                                imageVector = if (showTranscriptComparison) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = InkSecondary
                            )
                        }
                        AnimatedVisibility(
                            visible = showTranscriptComparison,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SandstoneWell, RoundedCornerShape(10.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(s.originalVoiceTranscriptHeader, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.rawTranscript.ifBlank { s.noVoiceTranscript },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkSecondary
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SandstoneSubtle, RoundedCornerShape(10.dp))
                                        .border(0.75.dp, HairlineBorder, RoundedCornerShape(10.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(s.structuredSummaryHeader, style = MaterialTheme.typography.labelSmall, color = Terracotta)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Role-gated Supervisor sign-off actions
                if (status != TicketStatus.RESOLVED) {
                    if (canSignOff) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.requestStatusChange(TicketStatus.RESOLVED)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Forest,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (activeProfile?.hasPin == true) s.signOffWithPinResolve else s.markResolvedSignOff,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = OchreTint,
                            border = BorderStroke(0.85.dp, OchreBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    activeProfile?.let { RoleBadge(role = UserRole.fromRaw(it.role)) }
                                    Text(
                                        text = s.supervisorRequiredToResolve,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = InkPrimary
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenAccountSwitcher,
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(0.85.dp, OchreBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = CardSurface,
                                        contentColor = InkPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.SwitchAccount, contentDescription = null, tint = Ochre, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.switchToSupervisor)
                                }
                            }
                        }
                    }

                    if (status == TicketStatus.OPEN) {
                        OutlinedButton(
                            onClick = { viewModel.requestStatusChange(TicketStatus.IN_PROGRESS) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StrongBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CardSurface,
                                contentColor = InkPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Icon(Icons.Rounded.Engineering, contentDescription = null, tint = Ochre, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(s.markInProgress)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ForestTint, RoundedCornerShape(12.dp))
                            .border(1.dp, ForestBorder, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Forest)
                            Column {
                                Text(
                                    text = s.resolvedAndSignedOff,
                                    color = ForestDeep,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                val approverText = "${item.resolvedByUserName ?: s.roleSupervisor}${item.resolvedByBadge?.let { " · $it" }.orEmpty()}"
                                Text(
                                    text = String.format(Locale.US, s.approvedByFmt, approverText),
                                    color = Forest,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        SignatureStatusBadge(
                            verification = SignatureVerification.fromRaw(item.resolutionVerified),
                            compact = true
                        )
                    }
                    if (canSignOff) {
                        OutlinedButton(
                            onClick = { viewModel.requestStatusChange(TicketStatus.OPEN) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StrongBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CardSurface,
                                contentColor = InkPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(s.reopenTicket)
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = HairlineBorder,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
    icon: ImageVector? = null,
    isMono: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = InkTertiary
        )
        Spacer(Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Terracotta, modifier = Modifier.size(14.dp))
            }
            Text(
                text = value,
                style = if (isMono) MonoMetricStyle else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = InkPrimary
            )
        }
    }
}
