package com.chanakya4code.sitepilot.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeviceHub
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.chanakya4code.sitepilot.ai.BundledModelExtractor
import com.chanakya4code.sitepilot.ai.ModelExtractionState
import com.chanakya4code.sitepilot.data.local.UserProfileEntity
import com.chanakya4code.sitepilot.data.model.TelemetryState
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.repository.ProfileActionResult
import com.chanakya4code.sitepilot.di.AppContainer
import com.chanakya4code.sitepilot.ui.capture.CaptureScreen
import com.chanakya4code.sitepilot.ui.capture.CaptureViewModel
import com.chanakya4code.sitepilot.ui.components.ProofHudBar
import com.chanakya4code.sitepilot.ui.components.RadioWarningBanner
import com.chanakya4code.sitepilot.ui.components.SitePilotLogoMark
import com.chanakya4code.sitepilot.ui.components.tactileClickable
import com.chanakya4code.sitepilot.ui.detail.DetailScreen
import com.chanakya4code.sitepilot.ui.detail.DetailViewModel
import com.chanakya4code.sitepilot.ui.feed.FeedScreen
import com.chanakya4code.sitepilot.ui.feed.FeedViewModel
import com.chanakya4code.sitepilot.ui.i18n.AppLanguageDropdownButton
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.profile.AccountSwitcherSheet
import com.chanakya4code.sitepilot.ui.profile.PinPromptDialog
import com.chanakya4code.sitepilot.ui.profile.ProfileEditorDialog
import com.chanakya4code.sitepilot.ui.profile.ProfileOnboardingScreen
import com.chanakya4code.sitepilot.ui.radar.MeshRadarScreen
import com.chanakya4code.sitepilot.ui.radar.MeshRadarViewModel
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.Forest
import com.chanakya4code.sitepilot.ui.theme.ForestTint
import com.chanakya4code.sitepilot.ui.theme.HairlineBorder
import com.chanakya4code.sitepilot.ui.theme.InkPrimary
import com.chanakya4code.sitepilot.ui.theme.InkSecondary
import com.chanakya4code.sitepilot.ui.theme.InkTertiary
import com.chanakya4code.sitepilot.ui.theme.LinenCanvas
import com.chanakya4code.sitepilot.ui.theme.LinenHeaderTop
import com.chanakya4code.sitepilot.ui.theme.MonoMetricStyle
import com.chanakya4code.sitepilot.ui.theme.SandstoneWell
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import com.chanakya4code.sitepilot.ui.theme.TerracottaBorder
import com.chanakya4code.sitepilot.ui.theme.TerracottaTint
import kotlinx.coroutines.launch
import java.util.Locale

object SitePilotRoutes {
    const val FEED = "feed"
    const val CAPTURE = "capture"
    const val DETAIL = "detail/{ticketId}"
    const val RADAR = "radar"

    fun detail(ticketId: String): String = "detail/${Uri.encode(ticketId)}"
}

private enum class PinDialogAction { SWITCH, DELETE }

@Composable
fun SitePilotAppShell(
    container: AppContainer,
    telemetry: TelemetryState,
    modifier: Modifier = Modifier
) {
    val isProfileLoaded by container.profileRepository.isLoaded.collectAsStateWithLifecycle()
    val activeProfile by container.profileRepository.activeProfile.collectAsStateWithLifecycle()
    val allProfiles by container.profileRepository.profiles.collectAsStateWithLifecycle()
    val suggestedName by container.identityPreferences.inspectorName.collectAsStateWithLifecycle()
    val appLanguage by container.identityPreferences.appLanguage.collectAsStateWithLifecycle()
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val appContext = context.applicationContext

    var extractionRetryKey by remember { mutableIntStateOf(0) }
    var extractionState by remember {
        mutableStateOf<ModelExtractionState?>(null)
    }

    LaunchedEffect(extractionRetryKey) {
        BundledModelExtractor.extractIfNeeded(appContext).collect { progress ->
            extractionState = progress
        }
    }

    when (val ex = extractionState) {
        null -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(LinenCanvas),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Terracotta, strokeWidth = 2.5.dp)
            }
            return
        }
        is ModelExtractionState.Extracting,
        is ModelExtractionState.Failed -> {
            BundledModelSetupScreen(
                state = ex,
                onRetry = { extractionRetryKey += 1 },
                modifier = modifier
            )
            return
        }
        ModelExtractionState.NotNeeded,
        ModelExtractionState.Complete -> Unit
    }

    if (!isProfileLoaded) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(LinenCanvas),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Terracotta, strokeWidth = 2.5.dp)
        }
        return
    }

    if (activeProfile == null) {
        ProfileOnboardingScreen(
            suggestedName = suggestedName,
            profileRepository = container.profileRepository,
            selectedLanguage = appLanguage,
            onSelectLanguage = container.identityPreferences::setAppLanguage,
            modifier = modifier
        )
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val peers by container.meshManager.peers.collectAsStateWithLifecycle()
    val radioState by container.radioStateChecker.radioState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showProofHud by rememberSaveable { mutableStateOf(true) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    var editorBusy by remember { mutableStateOf(false) }
    var editorError by remember { mutableStateOf<String?>(null) }

    var pinTargetProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    var pinAction by remember { mutableStateOf(PinDialogAction.SWITCH) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var pinBusy by remember { mutableStateOf(false) }

    if (showAccountSwitcher) {
        AccountSwitcherSheet(
            profiles = allProfiles,
            activeProfileId = activeProfile?.profileId,
            onDismiss = { showAccountSwitcher = false },
            onSelectProfile = { target ->
                if (target.profileId == activeProfile?.profileId) {
                    showAccountSwitcher = false
                } else if (target.hasPin) {
                    showAccountSwitcher = false
                    pinTargetProfile = target
                    pinAction = PinDialogAction.SWITCH
                    pinError = null
                } else {
                    scope.launch {
                        when (val res = container.profileRepository.switchActiveProfile(target.profileId, null)) {
                            is ProfileActionResult.Success -> {
                                showAccountSwitcher = false
                                Toast.makeText(
                                    context,
                                    String.format(Locale.US, s.toastSwitchedFmt, res.value.displayName),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            is ProfileActionResult.Error -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            },
            onAddProfile = {
                showAccountSwitcher = false
                editingProfile = null
                editorError = null
                showEditorDialog = true
            },
            onEditProfile = { target ->
                showAccountSwitcher = false
                editingProfile = target
                editorError = null
                showEditorDialog = true
            },
            onDeleteProfile = { target ->
                if (target.hasPin) {
                    showAccountSwitcher = false
                    pinTargetProfile = target
                    pinAction = PinDialogAction.DELETE
                    pinError = null
                } else {
                    scope.launch {
                        when (val res = container.profileRepository.deleteProfile(target.profileId)) {
                            is ProfileActionResult.Success -> {
                                Toast.makeText(
                                    context,
                                    String.format(Locale.US, s.toastRemovedFmt, target.displayName),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            is ProfileActionResult.Error -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        )
    }

    if (showEditorDialog) {
        ProfileEditorDialog(
            existing = editingProfile,
            defaultSiteCode = activeProfile?.siteCode.orEmpty(),
            isBusy = editorBusy,
            errorText = editorError,
            onDismiss = {
                if (!editorBusy) {
                    showEditorDialog = false
                    editorError = null
                }
            },
            onSubmit = { name, role, trade, siteCode, pinInput ->
                editorBusy = true
                editorError = null
                scope.launch {
                    val target = editingProfile
                    val res = if (target == null) {
                        container.profileRepository.createProfile(
                            displayName = name,
                            role = role,
                            tradeOrTeam = trade,
                            siteCode = siteCode,
                            pin = pinInput.orEmpty(),
                            activateImmediately = true
                        )
                    } else {
                        container.profileRepository.updateProfile(
                            profileId = target.profileId,
                            displayName = name,
                            role = role,
                            tradeOrTeam = trade,
                            siteCode = siteCode,
                            newPinOrNull = pinInput
                        )
                    }
                    when (res) {
                        is ProfileActionResult.Success -> {
                            showEditorDialog = false
                            Toast.makeText(
                                context,
                                if (target == null) {
                                    String.format(Locale.US, s.toastCreatedSwitchedFmt, res.value.displayName)
                                } else {
                                    s.toastProfileUpdated
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        is ProfileActionResult.Error -> editorError = res.message
                    }
                    editorBusy = false
                }
            }
        )
    }

    pinTargetProfile?.let { target ->
        val title = if (pinAction == PinDialogAction.SWITCH) {
            String.format(Locale.US, s.switchToTitleFmt, target.displayName)
        } else {
            String.format(Locale.US, s.removeProfileTitleFmt, target.displayName)
        }
        val subtitle = if (pinAction == PinDialogAction.SWITCH) {
            String.format(Locale.US, s.switchPinSubtitleFmt, target.displayName, s.roleLabel(UserRole.fromRaw(target.role)))
        } else {
            s.removePinSubtitle
        }
        PinPromptDialog(
            title = title,
            subtitle = subtitle,
            confirmLabel = if (pinAction == PinDialogAction.SWITCH) s.unlock else s.remove,
            errorText = pinError,
            isBusy = pinBusy,
            onDismiss = {
                pinTargetProfile = null
                pinError = null
            },
            onConfirm = { entered ->
                pinBusy = true
                pinError = null
                scope.launch {
                    if (pinAction == PinDialogAction.SWITCH) {
                        when (val res = container.profileRepository.switchActiveProfile(target.profileId, entered)) {
                            is ProfileActionResult.Success -> {
                                pinTargetProfile = null
                                Toast.makeText(
                                    context,
                                    String.format(Locale.US, s.toastSwitchedFmt, res.value.displayName),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            is ProfileActionResult.Error -> pinError = res.message
                        }
                    } else {
                        when (val check = container.profileRepository.verifyProfilePin(target, entered)) {
                            is ProfileActionResult.Success -> {
                                when (val del = container.profileRepository.deleteProfile(target.profileId)) {
                                    is ProfileActionResult.Success -> {
                                        pinTargetProfile = null
                                        Toast.makeText(
                                            context,
                                            String.format(Locale.US, s.toastRemovedFmt, target.displayName),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    is ProfileActionResult.Error -> pinError = del.message
                                }
                            }
                            is ProfileActionResult.Error -> pinError = check.message
                        }
                    }
                    pinBusy = false
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to LinenHeaderTop,
                    0.15f to LinenCanvas,
                    1f to LinenCanvas
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .background(LinenCanvas)
    ) {
        if (currentRoute == SitePilotRoutes.FEED) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(LinenHeaderTop, LinenHeaderTop.copy(alpha = 0.6f))
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Account switching icon button + SitePilot title
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .tactileClickable(pressedScale = 0.97f) { showAccountSwitcher = true }
                            .padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFFD9531E), Color(0xFFA83507))
                                    )
                                )
                                .border(0.85.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwitchAccount,
                                contentDescription = s.switchAccountTitle,
                                tint = Color(0xFFFFFBF5),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = "SitePilot",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Uniform 36dp App Language switcher dropdown
                        AppLanguageDropdownButton(
                            selected = appLanguage,
                            onSelect = container.identityPreferences::setAppLanguage
                        )

                        // Uniform 36x36dp telemetry toggle (no IconButton min-size box expansion)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (showProofHud) TerracottaTint else CardSurface)
                                .border(
                                    0.85.dp,
                                    if (showProofHud) TerracottaBorder else HairlineBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { showProofHud = !showProofHud },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Insights,
                                contentDescription = s.toggleTelemetryBar,
                                tint = if (showProofHud) Terracotta else InkSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Uniform 36x36dp Nearby Mesh hub button with cleanly offset badge
                        BadgedBox(
                            badge = {
                                if (peers.isNotEmpty()) {
                                    Badge(
                                        containerColor = Forest,
                                        contentColor = Color.White,
                                        modifier = Modifier.offset(x = (-2).dp, y = 2.dp)
                                    ) {
                                        Text(peers.size.toString())
                                    }
                                }
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (peers.isNotEmpty()) ForestTint else CardSurface)
                                    .border(
                                        0.85.dp,
                                        if (peers.isNotEmpty()) Forest.copy(alpha = 0.45f) else HairlineBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { navController.navigate(SitePilotRoutes.RADAR) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeviceHub,
                                    contentDescription = s.nearbyMesh,
                                    tint = if (peers.isNotEmpty()) Forest else InkSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)
            }
        }

        AnimatedVisibility(
            visible = showProofHud,
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            ProofHudBar(telemetry = telemetry)
        }

        RadioWarningBanner(radioState = radioState)

        NavHost(
            navController = navController,
            startDestination = SitePilotRoutes.FEED,
            enterTransition = {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth / 5 },
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(220))
            },
            exitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { fullWidth -> -fullWidth / 10 },
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(180))
            },
            popEnterTransition = {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> -fullWidth / 10 },
                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(200))
            },
            popExitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth / 5 },
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(180))
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            composable(SitePilotRoutes.FEED) {
                val vm: FeedViewModel = viewModel(
                    factory = FeedViewModel.Factory(container.ticketRepository)
                )
                FeedScreen(
                    viewModel = vm,
                    onTicketClick = { ticketId ->
                        navController.navigate(SitePilotRoutes.detail(ticketId))
                    },
                    onNewSnagClick = {
                        navController.navigate(SitePilotRoutes.CAPTURE)
                    }
                )
            }

            composable(SitePilotRoutes.CAPTURE) {
                val vm: CaptureViewModel = viewModel(
                    factory = CaptureViewModel.Factory(
                        repository = container.ticketRepository,
                        identityPreferences = container.identityPreferences,
                        imageCompressor = container.imageCompressor,
                        locationHelper = container.locationHelper,
                        aiCoordinator = container.aiPipelineCoordinator
                    )
                )
                CaptureScreen(
                    viewModel = vm,
                    compassSensorManager = container.compassSensorManager,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack(SitePilotRoutes.FEED, inclusive = false)
                    }
                )
            }

            composable(
                route = SitePilotRoutes.DETAIL,
                arguments = listOf(navArgument("ticketId") { type = NavType.StringType })
            ) { entry ->
                val ticketId = entry.arguments?.getString("ticketId").orEmpty()
                val vm: DetailViewModel = viewModel(
                    key = "detail_$ticketId",
                    factory = DetailViewModel.Factory(
                        ticketId = ticketId,
                        repository = container.ticketRepository,
                        identityPreferences = container.identityPreferences,
                        profileRepository = container.profileRepository,
                        pdfExporter = container.pdfExporter
                    )
                )
                DetailScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenAccountSwitcher = { showAccountSwitcher = true }
                )
            }

            composable(SitePilotRoutes.RADAR) {
                val vm: MeshRadarViewModel = viewModel(
                    factory = MeshRadarViewModel.Factory(
                        appContext = appContext,
                        repository = container.ticketRepository,
                        identityPreferences = container.identityPreferences,
                        profileRepository = container.profileRepository,
                        meshManager = container.meshManager,
                        radioStateChecker = container.radioStateChecker,
                        pdfExporter = container.pdfExporter
                    )
                )
                MeshRadarScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenAccountSwitcher = { showAccountSwitcher = true },
                    onEditActiveProfile = {
                        editingProfile = activeProfile
                        editorError = null
                        showEditorDialog = true
                    }
                )
            }
        }
    }
}

@Composable
private fun BundledModelSetupScreen(
    state: ModelExtractionState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to LinenHeaderTop,
                    0.35f to LinenCanvas,
                    1f to LinenCanvas
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(0.85.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SitePilotLogoMark(size = 56.dp)
                Text(
                    text = "SitePilot",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                when (state) {
                    is ModelExtractionState.Extracting -> {
                        val copiedMb = state.copiedBytes / (1024L * 1024L)
                        val totalMb = (state.totalBytes / (1024L * 1024L)).coerceAtLeast(1L)
                        val pct = (state.fraction * 100f).toInt().coerceIn(0, 100)
                        Text(
                            text = "Preparing offline AI models",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "First launch only · No internet required",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { state.fraction },
                            color = Terracotta,
                            trackColor = SandstoneWell,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$copiedMb / $totalMb MB",
                                style = MonoMetricStyle,
                                color = InkTertiary
                            )
                            Text(
                                text = "$pct%",
                                style = MonoMetricStyle.copy(fontWeight = FontWeight.Bold),
                                color = Terracotta
                            )
                        }
                    }

                    is ModelExtractionState.Failed -> {
                        Text(
                            text = "Setup interrupted",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Terracotta,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Retry")
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}
