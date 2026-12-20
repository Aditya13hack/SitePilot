package com.chanakya4code.sitepilot.ui.profile

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chanakya4code.sitepilot.data.local.UserProfileEntity
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.theme.AvatarPalette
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
import kotlin.math.abs
import java.util.Locale

@Composable
fun ProfileAvatar(
    name: String,
    seed: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val initials = remember(name) {
        name.trim()
            .split(Regex("[\\s_-]+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "FM" }
    }
    val bgColor = AvatarPalette[abs(seed.hashCode()) % AvatarPalette.size]
    Box(
        modifier = modifier
            .size(size)
            .background(bgColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = if (size <= 28.dp) {
                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            },
            color = Color.White
        )
    }
}

@Composable
fun RoleBadge(
    role: UserRole,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val (fg, bg, bdr) = when (role) {
        UserRole.SUPERVISOR -> Triple(ForestDeep, ForestTint, ForestBorder)
        UserRole.ENGINEER -> Triple(Ochre, OchreTint, OchreBorder)
        UserRole.INSPECTOR -> Triple(InkSecondary, SandstoneWell, HairlineBorder)
    }
    Text(
        text = if (compact) s.roleShortLabel(role) else s.roleLabel(role),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = fg,
        modifier = modifier
            .background(bg, RoundedCornerShape(5.dp))
            .border(0.75.dp, bdr, RoundedCornerShape(5.dp))
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 2.dp)
    )
}

@Composable
fun SignatureStatusBadge(
    verification: SignatureVerification,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val (icon, fg, bg, bdr) = when (verification) {
        SignatureVerification.VERIFIED ->
            Quad(Icons.Rounded.VerifiedUser, Forest, ForestTint, ForestBorder)
        SignatureVerification.UNSIGNED ->
            Quad(Icons.Rounded.GppMaybe, InkTertiary, SandstoneWell, HairlineBorder)
        SignatureVerification.INVALID ->
            Quad(Icons.Rounded.GppBad, CriticalCrimson, CriticalTint, CriticalBorder)
    }
    Row(
        modifier = modifier
            .background(bg, RoundedCornerShape(5.dp))
            .border(0.75.dp, bdr, RoundedCornerShape(5.dp))
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 11.dp else 13.dp))
        Text(
            text = s.signatureLabel(verification, compact = compact),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun ProfileFormFields(
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    selectedRole: UserRole,
    onRoleSelected: (UserRole) -> Unit,
    tradeOrTeam: String,
    onTradeOrTeamChange: (String) -> Unit,
    siteCode: String,
    onSiteCodeChange: (String) -> Unit,
    pin: String,
    onPinChange: (String) -> Unit,
    pinLabel: String? = null,
    pinHelper: String? = null,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val resolvedPinLabel = pinLabel ?: s.pinOptionalLabel
    val resolvedPinHelper = pinHelper ?: s.pinHelperDefault
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = displayName,
            onValueChange = { onDisplayNameChange(it.take(28)) },
            label = { Text(s.fullNameRequired) },
            placeholder = { Text(s.fullNamePlaceholder) },
            singleLine = true,
            colors = profileFieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(s.roleLabel, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UserRole.entries.forEach { role ->
                    val selected = role == selectedRole
                    val bg by animateColorAsState(
                        targetValue = when {
                            selected && role == UserRole.SUPERVISOR -> ForestTint
                            selected && role == UserRole.ENGINEER -> OchreTint
                            selected -> TerracottaTint
                            else -> SandstoneSubtle
                        },
                        label = "role_bg"
                    )
                    val border = when {
                        selected && role == UserRole.SUPERVISOR -> ForestBorder
                        selected && role == UserRole.ENGINEER -> OchreBorder
                        selected -> TerracottaBorder
                        else -> HairlineBorder
                    }
                    val accent = when {
                        role == UserRole.SUPERVISOR -> ForestDeep
                        role == UserRole.ENGINEER -> Ochre
                        else -> Terracotta
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(if (selected) 1.1.dp else 0.75.dp, border, RoundedCornerShape(10.dp))
                            .clickable { onRoleSelected(role) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.roleLabel(role),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) accent else InkPrimary
                            )
                            Text(
                                text = s.roleSummary(role),
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = tradeOrTeam,
            onValueChange = { onTradeOrTeamChange(it.take(32)) },
            label = { Text(s.tradeTeamLabel) },
            placeholder = { Text(s.tradeTeamPlaceholder) },
            singleLine = true,
            colors = profileFieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = siteCode,
                onValueChange = { onSiteCodeChange(IdentityPreferences.normalizeSiteCode(it)) },
                label = { Text(s.siteCodeLabel) },
                placeholder = { Text(s.siteCodePlaceholder) },
                singleLine = true,
                colors = profileFieldColors(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = s.siteCodeHelper,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                color = InkTertiary
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = pin,
                onValueChange = { input -> onPinChange(input.filter { it.isDigit() }.take(6)) },
                label = { Text(resolvedPinLabel) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                colors = profileFieldColors(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = resolvedPinHelper,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                color = InkTertiary
            )
        }
    }
}

@Composable
fun PinPromptDialog(
    title: String,
    subtitle: String,
    confirmLabel: String? = null,
    errorText: String? = null,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var entered by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = CardSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Forest, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                OutlinedTextField(
                    value = entered,
                    onValueChange = { entered = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text(s.enterPinLabel) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = profileFieldColors(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorText.isNullOrBlank()) {
                    Text(errorText, style = MaterialTheme.typography.bodyMedium, color = CriticalCrimson)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(entered) },
                enabled = !isBusy && entered.length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = Forest, contentColor = Color.White),
                shape = RoundedCornerShape(8.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Text(confirmLabel ?: s.unlock)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(s.cancel, color = InkSecondary)
            }
        }
    )
}

@Composable
fun ProfileEditorDialog(
    existing: UserProfileEntity?,
    defaultSiteCode: String,
    isBusy: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onSubmit: (name: String, role: UserRole, trade: String, siteCode: String, pinInput: String?) -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember(existing) { mutableStateOf(existing?.displayName.orEmpty()) }
    var role by remember(existing) { mutableStateOf(UserRole.fromRaw(existing?.role)) }
    var trade by remember(existing) { mutableStateOf(existing?.tradeOrTeam.orEmpty()) }
    var siteCode by remember(existing, defaultSiteCode) {
        mutableStateOf(existing?.siteCode ?: defaultSiteCode)
    }
    var pin by remember(existing) { mutableStateOf("") }
    var clearPin by remember(existing) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = CardSurface,
        title = {
            Text(
                text = if (existing == null) s.addCrewProfileTitle else s.editProfileTitle,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileFormFields(
                    displayName = name,
                    onDisplayNameChange = { name = it },
                    selectedRole = role,
                    onRoleSelected = { role = it },
                    tradeOrTeam = trade,
                    onTradeOrTeamChange = { trade = it },
                    siteCode = siteCode,
                    onSiteCodeChange = { siteCode = it },
                    pin = if (clearPin) "" else pin,
                    onPinChange = {
                        clearPin = false
                        pin = it
                    },
                    pinLabel = if (existing?.hasPin == true) s.pinNewKeepLabel else s.pinOptionalLabel,
                    pinHelper = if (existing?.hasPin == true) {
                        s.pinNewKeepHelper
                    } else {
                        s.pinPbkdf2Helper
                    }
                )
                if (existing?.hasPin == true) {
                    TextButton(onClick = { clearPin = true; pin = "" }) {
                        Text(
                            text = if (clearPin) s.pinWillBeRemoved else s.removeExistingPin,
                            color = CriticalCrimson
                        )
                    }
                }
                if (!errorText.isNullOrBlank()) {
                    Text(errorText, style = MaterialTheme.typography.bodyMedium, color = CriticalCrimson)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pinArg: String? = when {
                        existing == null -> pin
                        clearPin -> ""
                        pin.isNotBlank() -> pin
                        else -> null
                    }
                    onSubmit(name, role, trade, siteCode, pinArg)
                },
                enabled = !isBusy && name.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White),
                shape = RoundedCornerShape(8.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Text(if (existing == null) s.createProfileBtn else s.saveChangesBtn)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(s.cancel, color = InkSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherSheet(
    profiles: List<UserProfileEntity>,
    activeProfileId: String?,
    onDismiss: () -> Unit,
    onSelectProfile: (UserProfileEntity) -> Unit,
    onAddProfile: () -> Unit,
    onEditProfile: (UserProfileEntity) -> Unit,
    onDeleteProfile: (UserProfileEntity) -> Unit
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LinenCanvas
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(s.switchAccountTitle, style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                    Text(
                        text = String.format(Locale.US, s.localProfileCountFmt, profiles.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkTertiary
                    )
                }
                OutlinedButton(
                    onClick = onAddProfile,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(0.85.dp, TerracottaBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TerracottaTint,
                        contentColor = Terracotta
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.add)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardSurface,
                border = BorderStroke(0.85.dp, HairlineBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    profiles.forEachIndexed { idx, profile ->
                        val isActive = profile.profileId == activeProfileId
                        val role = UserRole.fromRaw(profile.role)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isActive) SandstoneSubtle else CardSurface)
                                .clickable { onSelectProfile(profile) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileAvatar(name = profile.displayName, seed = profile.profileId, size = 40.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary
                                    )
                                    RoleBadge(role = role, compact = true)
                                    if (profile.hasPin) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = s.pinProtected,
                                            tint = InkTertiary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                val siteLabel = profile.siteCode.ifBlank { s.openSync }
                                val tradePart = if (profile.tradeOrTeam.isNotBlank()) "${profile.tradeOrTeam} · " else ""
                                Text(
                                    text = "$tradePart$siteLabel · ${profile.badgeFingerprint}",
                                    style = MonoMetricStyle,
                                    color = InkTertiary
                                )
                            }
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = s.active,
                                    tint = Forest,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(onClick = { onEditProfile(profile) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = s.edit, tint = InkSecondary, modifier = Modifier.size(16.dp))
                            }
                            if (profiles.size > 1) {
                                IconButton(onClick = { onDeleteProfile(profile) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s.remove, tint = CriticalCrimson, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (idx < profiles.lastIndex) {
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
    }
}

@Composable
fun profileFieldColors() = OutlinedTextFieldDefaults.colors(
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
