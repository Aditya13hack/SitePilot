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
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.chanakya4code.sitepilot.data.local.UserProfileEntity
import com.chanakya4code.sitepilot.data.model.TelemetryState
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.repository.ProfileActionResult
import com.chanakya4code.sitepilot.di.AppContainer
import com.chanakya4code.sitepilot.ui.capture.CaptureScreen
import com.chanakya4code.sitepilot.ui.capture.CaptureViewModel
import com.chanakya4code.sitepilot.ui.components.ProofHudBar
import com.chanakya4code.sitepilot.ui.components.RadioWarningBanner
import com.chanakya4code.sitepilot.ui.detail.DetailScreen
import com.chanakya4code.sitepilot.ui.detail.DetailViewModel
import com.chanakya4code.sitepilot.ui.feed.FeedScreen
import com.chanakya4code.sitepilot.ui.feed.FeedViewModel
import com.chanakya4code.sitepilot.ui.profile.AccountSwitcherSheet
import com.chanakya4code.sitepilot.ui.profile.PinPromptDialog
import com.chanakya4code.sitepilot.ui.profile.ProfileAvatar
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
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import com.chanakya4code.sitepilot.ui.theme.TerracottaBorder
import com.chanakya4code.sitepilot.ui.theme.TerracottaTint
import kotlinx.coroutines.launch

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
            modifier = modifier
        )
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val peers by container.meshManager.peers.collectAsStateWithLifecycle()
    val radioState by container.radioStateChecker.radioState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val appContext = context.applicationContext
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
                                Toast.makeText(context, "Switched to ${res.value.displayName}", Toast.LENGTH_SHORT).show()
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
                                Toast.makeText(context, "Removed ${target.displayName}", Toast.LENGTH_SHORT).show()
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
                                if (target == null) "Created & switched to ${res.value.displayName}" else "Profile updated",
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
            "Switch to ${target.displayName}"
        } else {
            "Remove ${target.displayName}"
        }
        val subtitle = if (pinAction == PinDialogAction.SWITCH) {
            "Enter PIN for ${target.displayName} (${UserRole.fromRaw(target.role).displayLabel})."
        } else {
            "Confirm PIN before removing this local profile and its Keystore key."
        }
        PinPromptDialog(
            title = title,
            subtitle = subtitle,
            confirmLabel = if (pinAction == PinDialogAction.SWITCH) "Unlock" else "Remove",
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
                                Toast.makeText(context, "Switched to ${res.value.displayName}", Toast.LENGTH_SHORT).show()
                            }
                            is ProfileActionResult.Error -> pinError = res.message
                        }
                    } else {
                        when (val check = container.profileRepository.verifyProfilePin(target, entered)) {
                            is ProfileActionResult.Success -> {
                                when (val del = container.profileRepository.deleteProfile(target.profileId)) {
                                    is ProfileActionResult.Success -> {
                                        pinTargetProfile = null
                                        Toast.makeText(context, "Removed ${target.displayName}", Toast.LENGTH_SHORT).show()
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
            val profile = activeProfile!!
            val role = UserRole.fromRaw(profile.role)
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
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Terracotta, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SitePilot",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val siteText = profile.siteCode.ifBlank { "Open sync" }
                            Text(
                                text = "$siteText · Zero-Cloud",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = InkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Uniform 36dp account switcher control
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardSurface)
                                .border(0.85.dp, HairlineBorder, RoundedCornerShape(10.dp))
                                .clickable { showAccountSwitcher = true }
                                .padding(start = 5.dp, end = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProfileAvatar(name = profile.displayName, seed = profile.profileId, size = 26.dp)
                            Text(
                                text = role.shortCode,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                        }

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
                                contentDescription = "Toggle telemetry bar",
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
                                    contentDescription = "Nearby Mesh",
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
