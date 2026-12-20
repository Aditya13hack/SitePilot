package com.chanakya4code.sitepilot.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.theme.CatElectricalBg
import com.chanakya4code.sitepilot.ui.theme.CatElectricalFg
import com.chanakya4code.sitepilot.ui.theme.CatGeneralBg
import com.chanakya4code.sitepilot.ui.theme.CatGeneralFg
import com.chanakya4code.sitepilot.ui.theme.CatHvacBg
import com.chanakya4code.sitepilot.ui.theme.CatHvacFg
import com.chanakya4code.sitepilot.ui.theme.CatPlumbingBg
import com.chanakya4code.sitepilot.ui.theme.CatPlumbingFg
import com.chanakya4code.sitepilot.ui.theme.CatSafetyBg
import com.chanakya4code.sitepilot.ui.theme.CatSafetyFg
import com.chanakya4code.sitepilot.ui.theme.CatStructuralBg
import com.chanakya4code.sitepilot.ui.theme.CatStructuralFg
import com.chanakya4code.sitepilot.ui.theme.CriticalBorder
import com.chanakya4code.sitepilot.ui.theme.CriticalCrimson
import com.chanakya4code.sitepilot.ui.theme.CriticalTint
import com.chanakya4code.sitepilot.ui.theme.Forest
import com.chanakya4code.sitepilot.ui.theme.ForestBorder
import com.chanakya4code.sitepilot.ui.theme.ForestTint
import com.chanakya4code.sitepilot.ui.theme.HairlineBorder
import com.chanakya4code.sitepilot.ui.theme.HighBorder
import com.chanakya4code.sitepilot.ui.theme.HighBurnt
import com.chanakya4code.sitepilot.ui.theme.HighTint
import com.chanakya4code.sitepilot.ui.theme.InkSecondary
import com.chanakya4code.sitepilot.ui.theme.LowBorder
import com.chanakya4code.sitepilot.ui.theme.LowOlive
import com.chanakya4code.sitepilot.ui.theme.LowTint
import com.chanakya4code.sitepilot.ui.theme.MediumBorder
import com.chanakya4code.sitepilot.ui.theme.MediumGold
import com.chanakya4code.sitepilot.ui.theme.MediumTint
import com.chanakya4code.sitepilot.ui.theme.Ochre
import com.chanakya4code.sitepilot.ui.theme.OchreBorder
import com.chanakya4code.sitepilot.ui.theme.OchreTint
import com.chanakya4code.sitepilot.ui.theme.SandstoneWell

fun severityAccent(severity: TicketSeverity): Color = when (severity) {
    TicketSeverity.CRITICAL -> CriticalCrimson
    TicketSeverity.HIGH -> HighBurnt
    TicketSeverity.MEDIUM -> MediumGold
    TicketSeverity.LOW -> LowOlive
}

fun severityContainer(severity: TicketSeverity): Color = when (severity) {
    TicketSeverity.CRITICAL -> CriticalTint
    TicketSeverity.HIGH -> HighTint
    TicketSeverity.MEDIUM -> MediumTint
    TicketSeverity.LOW -> LowTint
}

fun severityBorder(severity: TicketSeverity): Color = when (severity) {
    TicketSeverity.CRITICAL -> CriticalBorder
    TicketSeverity.HIGH -> HighBorder
    TicketSeverity.MEDIUM -> MediumBorder
    TicketSeverity.LOW -> LowBorder
}

fun categoryColors(category: TicketCategory): Pair<Color, Color> = when (category) {
    TicketCategory.ELECTRICAL -> CatElectricalFg to CatElectricalBg
    TicketCategory.PLUMBING -> CatPlumbingFg to CatPlumbingBg
    TicketCategory.STRUCTURAL -> CatStructuralFg to CatStructuralBg
    TicketCategory.SAFETY -> CatSafetyFg to CatSafetyBg
    TicketCategory.HVAC -> CatHvacFg to CatHvacBg
    TicketCategory.GENERAL -> CatGeneralFg to CatGeneralBg
}

@Composable
fun SeverityBadge(
    severity: TicketSeverity,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val accent = severityAccent(severity)
    val bg = severityContainer(severity)
    val border = severityBorder(severity)
    Row(
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .border(0.75.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .background(accent, CircleShape)
        )
        Text(
            text = s.severityLabel(severity),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = accent
        )
    }
}

@Composable
fun CategoryPill(
    category: TicketCategory,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val (fg, bg) = categoryColors(category)
    Text(
        text = s.categoryLabel(category),
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

@Composable
fun StatusPill(
    status: TicketStatus,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val (fg, bg, border) = when (status) {
        TicketStatus.RESOLVED -> Triple(Forest, ForestTint, ForestBorder)
        TicketStatus.IN_PROGRESS -> Triple(Ochre, OchreTint, OchreBorder)
        TicketStatus.OPEN -> Triple(InkSecondary, SandstoneWell, HairlineBorder)
    }
    Text(
        text = s.statusLabel(status),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = fg,
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .border(0.75.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}
