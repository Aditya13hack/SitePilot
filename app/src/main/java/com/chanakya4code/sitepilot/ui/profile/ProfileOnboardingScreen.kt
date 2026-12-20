package com.chanakya4code.sitepilot.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.repository.ProfileActionResult
import com.chanakya4code.sitepilot.data.repository.ProfileRepository
import com.chanakya4code.sitepilot.ui.components.SitePilotLogoMark
import com.chanakya4code.sitepilot.ui.i18n.AppLanguage
import com.chanakya4code.sitepilot.ui.i18n.AppLanguageDropdownButton
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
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
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import kotlinx.coroutines.launch

@Composable
fun ProfileOnboardingScreen(
    suggestedName: String,
    profileRepository: ProfileRepository,
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var displayName by remember(suggestedName) { mutableStateOf(suggestedName) }
    var role by remember { mutableStateOf(UserRole.SUPERVISOR) }
    var trade by remember { mutableStateOf("") }
    var siteCode by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to LinenHeaderTop,
                    0.28f to LinenCanvas,
                    1f to LinenCanvas
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                SitePilotLogoMark(size = 46.dp)
                Column {
                    Text(
                        text = "SitePilot",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = s.offlineIdentitySetup,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }
            AppLanguageDropdownButton(
                selected = selectedLanguage,
                onSelect = onSelectLanguage
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = s.createLocalProfileTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Text(
                text = s.createLocalProfileBody,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestTint, RoundedCornerShape(10.dp))
                .border(0.75.dp, ForestBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Forest, modifier = Modifier.size(18.dp))
            Text(
                text = s.sharedPhoneHint,
                style = MaterialTheme.typography.bodyMedium,
                color = ForestDeep
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardSurface,
            shadowElevation = 2.dp,
            border = BorderStroke(0.85.dp, HairlineBorder)
        ) {
            ProfileFormFields(
                displayName = displayName,
                onDisplayNameChange = { displayName = it; errorText = null },
                selectedRole = role,
                onRoleSelected = { role = it },
                tradeOrTeam = trade,
                onTradeOrTeamChange = { trade = it },
                siteCode = siteCode,
                onSiteCodeChange = { siteCode = it },
                pin = pin,
                onPinChange = { pin = it; errorText = null },
                modifier = Modifier.padding(16.dp)
            )
        }

        errorText?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = CriticalCrimson,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CriticalTint, RoundedCornerShape(10.dp))
                    .border(0.85.dp, CriticalBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp)
            )
        }

        Button(
            onClick = {
                isSaving = true
                errorText = null
                scope.launch {
                    when (
                        val result = profileRepository.createProfile(
                            displayName = displayName,
                            role = role,
                            tradeOrTeam = trade,
                            siteCode = siteCode,
                            pin = pin,
                            activateImmediately = true
                        )
                    ) {
                        is ProfileActionResult.Success -> Unit
                        is ProfileActionResult.Error -> errorText = result.message
                    }
                    isSaving = false
                }
            },
            enabled = !isSaving && displayName.trim().length >= 2,
            colors = ButtonDefaults.buttonColors(
                containerColor = Terracotta,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.generatingKeypair)
            } else {
                Text(s.createLocalIdContinue, style = MaterialTheme.typography.titleSmall)
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}
