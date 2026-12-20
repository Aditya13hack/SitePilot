package com.chanakya4code.sitepilot.ui.radar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chanakya4code.sitepilot.data.model.PeerInfo
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.mesh.PermissionHelper
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.profile.ProfileAvatar
import com.chanakya4code.sitepilot.ui.profile.RoleBadge
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.CriticalBorder
import com.chanakya4code.sitepilot.ui.theme.CriticalCrimson
import com.chanakya4code.sitepilot.ui.theme.CriticalTint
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
import com.chanakya4code.sitepilot.ui.theme.TerracottaTint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MeshRadarScreen(
    viewModel: MeshRadarViewModel,
    onBack: () -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    onEditActiveProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val allProfiles by viewModel.allProfiles.collectAsStateWithLifecycle()
    val isMeshRunning by viewModel.isMeshRunning.collectAsStateWithLifecycle()
    val statusMessage by viewModel.meshStatusMessage.collectAsStateWithLifecycle()
    val peers by viewModel.connectedPeers.collectAsStateWithLifecycle()
    val radioState by viewModel.radioState.collectAsStateWithLifecycle()
    val syncLogs by viewModel.syncLogs.collectAsStateWithLifecycle()
    val modelStatus by viewModel.modelStatus.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExportingPdf.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val logTimeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    val meshPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.toggleMeshService(true) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(localizeRadarMessage(it, s))
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LinenCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
        ) {
            // Light sand header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(LinenHeaderTop, LinenCanvas)))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back, tint = InkPrimary)
                }
                Column {
                    Text(s.radarTitle, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    Text(s.radarSubtitle, style = MaterialTheme.typography.bodyMedium, color = InkTertiary)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Architectural Field Range Plot Card (calm daylight ripple, zero glow)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(0.85.dp, HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(ForestTint.copy(alpha = 0.4f), CardSurface)
                                )
                            )
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FieldRangePlot(
                            isActive = isMeshRunning && radioState.isMeshRadioReady,
                            peerCount = peers.size,
                            modifier = Modifier.size(182.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.localMeshSync,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Text(
                                    text = s.meshStatusText(statusMessage),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMeshRunning && radioState.isMeshRadioReady) Forest else InkSecondary
                                )
                            }
                            Switch(
                                checked = isMeshRunning,
                                onCheckedChange = { enable ->
                                    if (enable && !PermissionHelper.hasMeshPermissions(context)) {
                                        meshPermissionLauncher.launch(
                                            PermissionHelper.requiredMeshPermissions().toTypedArray()
                                        )
                                    } else {
                                        viewModel.toggleMeshService(enable)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Forest,
                                    uncheckedThumbColor = CardSurface,
                                    uncheckedTrackColor = HairlineBorder,
                                    uncheckedBorderColor = StrongBorder
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = viewModel::forceSyncAllPeers,
                                colors = ButtonDefaults.buttonColors(containerColor = Forest, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.syncNow, style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = {
                                    viewModel.exportFullPdfReport { shareIntent ->
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, s.shareFullPdfTitle)
                                            )
                                        }
                                    }
                                },
                                enabled = !isExporting,
                                colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                if (isExporting) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(s.exportPdf, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Active Profile & Shared-Phone Account Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.85.dp, HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                ProfileAvatar(
                                    name = activeProfile?.displayName ?: "SitePilot",
                                    seed = activeProfile?.profileId ?: viewModel.deviceId,
                                    size = 42.dp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = activeProfile?.displayName ?: s.noProfile,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary
                                        )
                                        activeProfile?.let { RoleBadge(role = UserRole.fromRaw(it.role)) }
                                    }
                                    val tradeLabel = activeProfile?.tradeOrTeam?.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                                    val siteLabel = activeProfile?.siteCode?.takeIf { it.isNotBlank() }?.let { "${s.sitePrefix} $it" } ?: s.openSync
                                    Text(
                                        text = "$tradeLabel$siteLabel",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkSecondary
                                    )
                                }
                            }
                            if (activeProfile?.hasPin == true) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = s.pinProtected,
                                    tint = Forest,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SandstoneWell, RoundedCornerShape(8.dp))
                                .border(0.75.dp, HairlineBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(Locale.US, s.keystoreBadgeFmt, activeProfile?.badgeFingerprint ?: "—"),
                                style = MonoMetricStyle,
                                color = InkPrimary
                            )
                            Text(
                                text = String.format(Locale.US, s.devicePrefixFmt, viewModel.deviceId),
                                style = MonoMetricStyle,
                                color = InkTertiary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenAccountSwitcher,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.85.dp, StrongBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = InkPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.SwitchAccount, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(String.format(Locale.US, s.switchCountFmt, allProfiles.size))
                            }
                            OutlinedButton(
                                onClick = onEditActiveProfile,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.85.dp, StrongBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = InkPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(s.editProfile)
                            }
                        }
                    }
                }

                // Connected Crew Devices Card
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
                                .background(SandstoneSubtle)
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.connectedCrewHeader, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            Text(
                                text = String.format(Locale.US, s.onlineCountFmt, peers.size),
                                style = MonoMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = if (peers.isNotEmpty()) Forest else InkTertiary
                            )
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)

                        if (peers.isEmpty()) {
                            Text(
                                text = s.noPeersConnected,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        } else {
                            peers.forEachIndexed { idx, peer ->
                                PeerRow(peer = peer, fmt = logTimeFmt)
                                if (idx < peers.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.75.dp,
                                        color = HairlineBorder,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // On-Device AI Models Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.85.dp, HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = Terracotta, modifier = Modifier.size(18.dp))
                                Text(s.aiRuntimesTitle, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            }
                            IconButton(onClick = viewModel::refreshModelStatus, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = s.refreshStatus, tint = InkSecondary, modifier = Modifier.size(18.dp))
                            }
                        }

                        ModelStatusTile(
                            title = s.sttTileTitle,
                            ready = modelStatus.sttModelReady && modelStatus.sttIsMultilingual
                        )
                        ModelStatusTile(
                            title = s.llmTileTitle,
                            ready = modelStatus.llmModelReady
                        )

                        if (!modelStatus.llmModelReady || !modelStatus.sttModelReady || !modelStatus.sttIsMultilingual) {
                            val cmdTitle = if (modelStatus.llmModelReady && modelStatus.sttModelReady && !modelStatus.sttIsMultilingual) {
                                s.upgradeMultilingualTitle
                            } else {
                                s.provisionViaAdbTitle
                            }
                            val cmdText = if (modelStatus.llmModelReady && modelStatus.sttModelReady && !modelStatus.sttIsMultilingual) {
                                modelStatus.multilingualSttHelpCommand
                            } else {
                                modelStatus.adbPushCommand
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SandstoneWell, RoundedCornerShape(10.dp))
                                    .border(0.75.dp, HairlineBorder, RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(cmdTitle, style = MaterialTheme.typography.labelSmall, color = InkSecondary, modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(
                                                ClipData.newPlainText("SitePilot adb push", cmdText)
                                            )
                                            scope.launch {
                                                snackbarHostState.showSnackbar(s.copiedAdbCommand)
                                            }
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = s.copyCommand, tint = InkPrimary, modifier = Modifier.size(15.dp))
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = cmdText,
                                    style = MonoMetricStyle,
                                    color = InkPrimary
                                )
                            }
                        }
                    }
                }

                // Enterprise Sync Activity Log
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
                                .background(SandstoneSubtle)
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.syncActivityLogHeader, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            if (syncLogs.isNotEmpty()) {
                                IconButton(onClick = viewModel::clearLogs, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = s.clearLog, tint = InkSecondary, modifier = Modifier.size(18.dp))
                                }
                            } else {
                                Spacer(Modifier.height(28.dp))
                            }
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)

                        if (syncLogs.isEmpty()) {
                            Text(
                                text = s.noSyncEvents,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkTertiary,
                                modifier = Modifier.padding(14.dp)
                            )
                        } else {
                            syncLogs.take(40).forEachIndexed { idx, entry ->
                                val (fg, bg) = when {
                                    entry.eventType == "ERROR" -> CriticalCrimson to CriticalTint
                                    entry.eventType.startsWith("CONNECTED") || entry.eventType.startsWith("RECEIVED") ->
                                        Forest to ForestTint
                                    entry.eventType.startsWith("SENT") -> Terracotta to TerracottaTint
                                    else -> InkSecondary to SandstoneWell
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = logTimeFmt.format(Date(entry.timestampMs)),
                                        style = MonoMetricStyle,
                                        color = InkTertiary
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = s.syncEventLabel(entry.eventType),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fg,
                                                modifier = Modifier
                                                    .background(bg, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                            )
                                            Text(
                                                text = entry.peerName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = InkPrimary
                                            )
                                        }
                                        Text(
                                            text = entry.details,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = InkSecondary
                                        )
                                    }
                                }
                                if (idx < minOf(syncLogs.size, 40) - 1) {
                                    HorizontalDivider(
                                        thickness = 0.75.dp,
                                        color = HairlineBorder,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Architectural daylight proximity plot (concentric range circles + calm ripple).
 * Zero dark mode, zero neon glow.
 */
@Composable
private fun FieldRangePlot(
    isActive: Boolean,
    peerCount: Int,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "range_ripple")
    val phase1 by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "r1"
    )
    val phase2 by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, delayMillis = 1400, easing = LinearEasing)),
        label = "r2"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f - 8f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(color = LinenCanvas, radius = radius, center = center)
            drawCircle(color = StrongBorder, radius = radius, center = center, style = Stroke(width = 1.2f))
            drawCircle(color = HairlineBorder, radius = radius * 0.66f, center = center, style = Stroke(width = 1f))
            drawCircle(color = HairlineBorder, radius = radius * 0.33f, center = center, style = Stroke(width = 1f))

            // Hairline drafting crosshairs
            drawLine(HairlineBorder, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), strokeWidth = 1f)
            drawLine(HairlineBorder, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), strokeWidth = 1f)

            if (isActive) {
                listOf(phase1, phase2).forEach { p ->
                    val alpha = ((1f - p) * 0.55f).coerceIn(0f, 0.55f)
                    drawCircle(
                        color = Forest.copy(alpha = alpha),
                        radius = radius * p,
                        center = center,
                        style = Stroke(width = 2f)
                    )
                }
            }

            // Connected crew device markers
            val visible = peerCount.coerceAtMost(8)
            for (i in 0 until visible) {
                val theta = (i * (2 * PI / maxOf(visible, 1))) - PI / 4
                val dist = radius * if (i % 2 == 0) 0.52f else 0.78f
                val bx = center.x + (cos(theta) * dist).toFloat()
                val by = center.y + (sin(theta) * dist).toFloat()
                drawCircle(color = Color.White, radius = 9.5f, center = Offset(bx, by))
                drawCircle(color = Forest, radius = 6.5f, center = Offset(bx, by))
            }
        }

        // Center "This Device" marker pin
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(CardSurface, CircleShape)
                .border(1.5.dp, HairlineBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(Terracotta, CircleShape)
            )
        }
    }
}

@Composable
private fun PeerRow(peer: PeerInfo, fmt: SimpleDateFormat) {
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatar(name = peer.displayName, seed = peer.deviceId, size = 38.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(peer.displayName, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                RoleBadge(role = UserRole.fromRaw(peer.role), compact = true)
            }
            val sitePart = peer.siteCode.ifBlank { s.openSyncTag }
            Text(
                text = "${peer.deviceId} · $sitePart · ${peer.lastActivity}",
                style = MonoMetricStyle,
                color = InkTertiary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = s.peerStatusText(peer.status),
                style = MaterialTheme.typography.labelMedium,
                color = Forest,
                modifier = Modifier
                    .background(ForestTint, RoundedCornerShape(6.dp))
                    .border(0.75.dp, ForestBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(fmt.format(Date(peer.connectedAtEpochMs)), style = MonoMetricStyle, color = InkTertiary)
        }
    }
}

private fun localizeRadarMessage(
    raw: String,
    s: com.chanakya4code.sitepilot.ui.i18n.AppStrings
): String = when {
    raw == "Grant Location, Bluetooth, and Nearby Wi-Fi permissions first." -> s.msgGrantMeshPermissions
    raw == "No connected peers yet. Keep Wi-Fi & Bluetooth ON near another device." -> s.msgNoPeersToSync
    raw.startsWith("Manifest broadcast triggered to ") -> {
        val count = Regex("\\d+").find(raw)?.value?.toIntOrNull() ?: 0
        String.format(Locale.US, s.msgManifestBroadcastFmt, count)
    }
    raw.startsWith("PDF export failed: ") ->
        "${s.pdfExportFailedPrefix} ${raw.removePrefix("PDF export failed: ")}"
    else -> raw
}

@Composable
private fun ModelStatusTile(
    title: String,
    ready: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (ready) ForestTint else OchreTint, RoundedCornerShape(10.dp))
            .border(0.75.dp, if (ready) ForestBorder else OchreBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (ready) Forest else Ochre,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = if (ready) ForestDeep else InkPrimary
        )
    }
}
