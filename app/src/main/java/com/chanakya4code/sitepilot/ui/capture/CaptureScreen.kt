package com.chanakya4code.sitepilot.ui.capture

import android.Manifest
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.chanakya4code.sitepilot.ai.AiStage
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.hardware.CompassSensorManager
import com.chanakya4code.sitepilot.mesh.PermissionHelper
import com.chanakya4code.sitepilot.ui.components.severityAccent
import com.chanakya4code.sitepilot.ui.components.severityBorder
import com.chanakya4code.sitepilot.ui.components.severityContainer
import com.chanakya4code.sitepilot.ui.components.tactileClickable
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.CriticalBorder
import com.chanakya4code.sitepilot.ui.theme.CriticalCrimson
import com.chanakya4code.sitepilot.ui.theme.CriticalTint
import com.chanakya4code.sitepilot.ui.theme.Forest
import com.chanakya4code.sitepilot.ui.theme.ForestBorder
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
import com.chanakya4code.sitepilot.ui.theme.TerracottaBorder
import com.chanakya4code.sitepilot.ui.theme.TerracottaTint
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(
    viewModel: CaptureViewModel,
    compassSensorManager: CompassSensorManager,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val s = LocalAppStrings.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val aiStage by viewModel.aiStage.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()

    var hasCameraPerm by remember { mutableStateOf(PermissionHelper.hasCameraPermission(context)) }
    var hasAudioPerm by remember { mutableStateOf(PermissionHelper.hasAudioPermission(context)) }
    var categoryExpanded by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPerm = granted }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) viewModel.toggleVoiceRecording()
    }

    LaunchedEffect(state.savedSuccessfully) {
        if (state.savedSuccessfully) onSaved()
    }

    LaunchedEffect(compassSensorManager) {
        compassSensorManager.observeCompass().collect { reading ->
            viewModel.updateLiveCompass(reading)
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val isRecording = aiStage is AiStage.Recording
    val isTranscribing = aiStage is AiStage.Transcribing
    val isStructuring = aiStage is AiStage.Structuring
    val isProcessing = isTranscribing || isStructuring

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LinenCanvas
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
                        Text(s.captureTitle, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            text = s.captureSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkTertiary
                        )
                    }
                }
                val isGemma = state.llmModeLabel?.startsWith("Gemma") == true
                Text(
                    text = if (isGemma) s.onDeviceLlm else s.offlineMode,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isGemma) Forest else Ochre,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .background(if (isGemma) ForestTint else OchreTint, RoundedCornerShape(999.dp))
                        .border(0.75.dp, if (isGemma) ForestBorder else OchreBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }

            // Camera viewfinder card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                shape = RoundedCornerShape(14.dp),
                color = SandstoneWell,
                shadowElevation = 2.dp,
                border = BorderStroke(0.85.dp, HairlineBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(242.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val photoFile = state.photoPath?.let { File(it) }?.takeIf { it.isFile }
                    when {
                        photoFile != null -> {
                            AsyncImage(
                                model = photoFile,
                                contentDescription = s.capturedDefect,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .background(CardSurface.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                                    .border(0.75.dp, HairlineBorder, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${state.photoSizeKb} KB JPEG",
                                    style = MonoMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                                    color = Forest
                                )
                                state.photoSha256?.let { sha ->
                                    Text(
                                        text = "· ${sha.take(8)}",
                                        style = MonoMetricStyle,
                                        color = InkSecondary
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = viewModel::retakePhoto,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.75.dp, HairlineBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = CardSurface.copy(alpha = 0.94f),
                                    contentColor = InkPrimary
                                ),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Terracotta, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(s.retake)
                            }
                        }

                        state.isCompressingPhoto -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Terracotta, strokeWidth = 2.5.dp)
                                Spacer(Modifier.height(10.dp))
                                Text(s.compressingImage, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                            }
                        }

                        !hasCameraPerm -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .background(CardSurface, RoundedCornerShape(14.dp))
                                        .border(0.75.dp, HairlineBorder, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(s.cameraPermissionNeeded, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(s.allowCamera)
                                }
                            }
                        }

                        else -> {
                            val previewView = remember {
                                PreviewView(context).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }
                            }

                            DisposableEffect(lifecycleOwner, previewView, imageCapture) {
                                val providerFuture = ProcessCameraProvider.getInstance(context)
                                val executor = ContextCompat.getMainExecutor(context)
                                var cameraProvider: ProcessCameraProvider? = null
                                providerFuture.addListener({
                                    runCatching {
                                        cameraProvider = providerFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        cameraProvider?.unbindAll()
                                        cameraProvider?.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageCapture
                                        )
                                    }.onFailure { err ->
                                        viewModel.reportError("${s.errCameraUnavailablePrefix} ${err.message}")
                                    }
                                }, executor)
                                onDispose {
                                    runCatching { cameraProvider?.unbindAll() }
                                }
                            }

                            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

                            // Restrained architectural drafting corner ticks
                            ViewfinderCornerGuides(modifier = Modifier.fillMaxSize().padding(20.dp))

                            // Clean tactile shutter button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp)
                                    .size(64.dp)
                                    .tactileClickable(pressedScale = 0.92f, enableHaptic = true) {
                                        val tempFile = File.createTempFile("sitepilot_cap_", ".jpg", context.cacheDir)
                                        val output = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                                        imageCapture.takePicture(
                                            output,
                                            ContextCompat.getMainExecutor(context),
                                            object : ImageCapture.OnImageSavedCallback {
                                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                    viewModel.onRawPhotoCaptured(tempFile)
                                                }

                                                override fun onError(exception: ImageCaptureException) {
                                                    tempFile.delete()
                                                    viewModel.reportError("${s.errCaptureFailedPrefix} ${exception.message}")
                                                }
                                            }
                                        )
                                    }
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.94f))
                                    .border(1.5.dp, HairlineBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(Terracotta, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = s.takePhoto, tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }

                    // Frosted daylight compass & GPS badge
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .background(CardSurface.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                            .border(0.75.dp, HairlineBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Explore, contentDescription = null, tint = Terracotta, modifier = Modifier.size(14.dp))
                            val reading = state.compassReading
                            Text(
                                text = if (reading != null) "${reading.azimuthDegrees.roundToInt()}° ${reading.cardinal}" else "—°",
                                style = MonoMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )
                        }
                        Box(modifier = Modifier.size(width = 1.dp, height = 11.dp).background(HairlineBorder))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (state.gpsStamp != null) Forest else InkTertiary,
                                modifier = Modifier.size(13.dp)
                            )
                            val gps = state.gpsStamp
                            Text(
                                text = if (gps != null) String.format(Locale.US, "%.4f, %.4f", gps.latitude, gps.longitude) else s.noGps,
                                style = MonoMetricStyle,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Voice Note & Local AI Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(
                        width = if (isRecording) 1.25.dp else 0.85.dp,
                        color = if (isRecording) CriticalBorder else HairlineBorder
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Subtle warm tinted card header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(TerracottaTint, SandstoneSubtle)
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.voiceSectionTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            if (state.aiLatencyMs > 0L) {
                                Text(
                                    text = "${state.aiLatencyMs} ms",
                                    style = MonoMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                                    color = Forest
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)

                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Crisp 3-step sequential indicator
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PipelineStepPill(s.stepRecord, active = isRecording, done = !isRecording && state.rawTranscript.isNotBlank(), modifier = Modifier.weight(1f))
                                PipelineStepPill(s.stepTranscribe, active = isTranscribing, done = !isProcessing && state.rawTranscript.isNotBlank(), modifier = Modifier.weight(1f))
                                PipelineStepPill(s.stepStructure, active = isStructuring, done = state.title.isNotBlank() && !isStructuring, modifier = Modifier.weight(1f))
                            }

                            // Auto-detect only (no spoken language selection needed)
                            Text(
                                text = s.voiceAutoDetectHint,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                                color = InkSecondary
                            )
                            if (!state.isMultilingualSttReady) {
                                Text(
                                    text = s.tinyEnVoiceAdvisory,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                                    color = Ochre,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(OchreTint, RoundedCornerShape(8.dp))
                                        .border(0.75.dp, OchreBorder, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (!hasAudioPerm) {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.toggleVoiceRecording()
                                    }
                                },
                                enabled = !isProcessing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRecording) CriticalCrimson else InkPrimary,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                if (isRecording) {
                                    Text(
                                        text = String.format(Locale.US, s.stopRecordingFmt, recordingSeconds),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    SubtleAudioBars()
                                } else {
                                    Text(s.recordVoiceNote, style = MaterialTheme.typography.labelLarge)
                                }
                            }

                            if (isProcessing) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(OchreTint, RoundedCornerShape(8.dp))
                                        .border(0.75.dp, OchreBorder, RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = Ochre,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isTranscribing) s.transcribingAudio else s.extractingFields,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary
                                    )
                                }
                            } else if (isRecording && partialTranscript.isNotBlank()) {
                                Text(
                                    text = "\"$partialTranscript\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary
                                )
                            }

                            OutlinedTextField(
                                value = state.rawTranscript,
                                onValueChange = viewModel::updateTranscript,
                                label = { Text(s.transcriptLabel) },
                                placeholder = { Text(s.transcriptPlaceholder) },
                                minLines = 2,
                                maxLines = 4,
                                colors = daylightFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.llmFallbackNote ?: s.sequentialModeHint,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                                    color = InkTertiary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.runAiOnTranscript(s.errRecordOrTypeFirst) },
                                    enabled = !isProcessing && !isRecording && state.rawTranscript.isNotBlank(),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.85.dp, TerracottaBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = TerracottaTint,
                                        contentColor = Terracotta
                                    )
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(s.analyze)
                                }
                            }
                        }
                    }
                }

                // Inline error advisory
                state.errorMessage?.let { rawErr ->
                    val localizedErr = when {
                        rawErr.startsWith("Photo compression failed: ") ->
                            "${s.errPhotoCompressionPrefix} ${rawErr.removePrefix("Photo compression failed: ")}"
                        rawErr.startsWith("Failed saving ticket: ") ->
                            "${s.errSaveTicketPrefix} ${rawErr.removePrefix("Failed saving ticket: ")}"
                        rawErr == "Record a voice note or type a description first." -> s.errRecordOrTypeFirst
                        rawErr == "Add a title or voice note before saving." -> s.errAddTitleBeforeSave
                        else -> rawErr
                    }
                    Text(
                        text = localizedErr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CriticalCrimson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CriticalTint, RoundedCornerShape(10.dp))
                            .border(0.85.dp, CriticalBorder, RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    )
                }

                // Structured Ticket Form card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.85.dp, HairlineBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = s.ticketDetailsHeader,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SandstoneSubtle)
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                        HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)

                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.title,
                                onValueChange = viewModel::updateTitle,
                                label = { Text(s.titleRequired) },
                                singleLine = true,
                                colors = daylightFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Animated 4-way Severity segmented control
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(s.severityLabel, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SandstoneWell, RoundedCornerShape(10.dp))
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    TicketSeverity.entries.forEach { severity ->
                                        val selected = state.severity == severity
                                        val bg by animateColorAsState(
                                            targetValue = if (selected) severityContainer(severity) else Color.Transparent,
                                            label = "sev_bg"
                                        )
                                        val fg by animateColorAsState(
                                            targetValue = if (selected) severityAccent(severity) else InkSecondary,
                                            label = "sev_fg"
                                        )
                                        val bdr = if (selected) severityBorder(severity) else Color.Transparent
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(bg)
                                                .border(0.75.dp, bdr, RoundedCornerShape(8.dp))
                                                .clickable { viewModel.updateSeverity(severity) }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = s.severityLabel(severity),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = fg
                                            )
                                        }
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = categoryExpanded,
                                onExpandedChange = { categoryExpanded = !categoryExpanded }
                            ) {
                                OutlinedTextField(
                                    value = s.categoryLabel(state.category),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(s.tradeCategoryLabel) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                    colors = daylightFieldColors(),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = categoryExpanded,
                                    onDismissRequest = { categoryExpanded = false },
                                    containerColor = CardSurface
                                ) {
                                    TicketCategory.entries.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(s.categoryLabel(cat), color = InkPrimary) },
                                            onClick = {
                                                viewModel.updateCategory(cat)
                                                categoryExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = state.locationHint,
                                onValueChange = viewModel::updateLocationHint,
                                label = { Text(s.locationLabel) },
                                placeholder = { Text(s.locationPlaceholder) },
                                singleLine = true,
                                colors = daylightFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.actionRequired,
                                onValueChange = viewModel::updateActionRequired,
                                label = { Text(s.actionRequiredLabel) },
                                minLines = 2,
                                maxLines = 3,
                                colors = daylightFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.description,
                                onValueChange = viewModel::updateDescription,
                                label = { Text(s.technicalDescriptionLabel) },
                                minLines = 2,
                                maxLines = 4,
                                colors = daylightFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.saveAndBroadcast(s.errAddTitleBeforeSave)
                    },
                    enabled = !state.isSaving && !state.isCompressingPhoto,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Terracotta,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.saveAndBroadcast, style = MaterialTheme.typography.titleSmall)
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PipelineStepPill(
    label: String,
    active: Boolean,
    done: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        active -> TerracottaTint
        done -> ForestTint
        else -> SandstoneWell
    }
    val fg = when {
        active -> Terracotta
        done -> Forest
        else -> InkTertiary
    }
    val bdr = when {
        active -> TerracottaBorder
        done -> ForestBorder
        else -> HairlineBorder
    }
    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .border(0.75.dp, bdr, RoundedCornerShape(6.dp))
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
private fun SubtleAudioBars() {
    val inf = rememberInfiniteTransition(label = "bars")
    val b1 by inf.animateFloat(0.35f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by inf.animateFloat(0.95f, 0.3f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "b2")
    val b3 by inf.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "b3")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(16.dp)
    ) {
        listOf(b1, b2, b3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * frac).dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun ViewfinderCornerGuides(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val len = 18.dp.toPx()
        val stroke = 2.dp.toPx()
        val color = Color.White.copy(alpha = 0.72f)
        val w = size.width
        val h = size.height
        // Top-left
        drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke)
        drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke)
        // Top-right
        drawLine(color, Offset(w, 0f), Offset(w - len, 0f), stroke)
        drawLine(color, Offset(w, 0f), Offset(w, len), stroke)
        // Bottom-left
        drawLine(color, Offset(0f, h), Offset(len, h), stroke)
        drawLine(color, Offset(0f, h), Offset(0f, h - len), stroke)
        // Bottom-right
        drawLine(color, Offset(w, h), Offset(w - len, h), stroke)
        drawLine(color, Offset(w, h), Offset(w, h - len), stroke)
    }
}

@Composable
private fun daylightFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = CardSurface,
    unfocusedContainerColor = SandstoneSubtle,
    focusedBorderColor = Terracotta,
    unfocusedBorderColor = StrongBorder.copy(alpha = 0.7f),
    focusedLabelColor = Terracotta,
    unfocusedLabelColor = InkTertiary,
    focusedTextColor = InkPrimary,
    unfocusedTextColor = InkPrimary,
    cursorColor = Terracotta
)
