package com.chanakya4code.sitepilot.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.sitepilot.data.model.TelemetryState
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.CriticalCrimson
import com.chanakya4code.sitepilot.ui.theme.Forest
import com.chanakya4code.sitepilot.ui.theme.ForestBorder
import com.chanakya4code.sitepilot.ui.theme.ForestTint
import com.chanakya4code.sitepilot.ui.theme.HairlineBorder
import com.chanakya4code.sitepilot.ui.theme.InkPrimary
import com.chanakya4code.sitepilot.ui.theme.InkTertiary
import com.chanakya4code.sitepilot.ui.theme.MonoMetricStyle
import com.chanakya4code.sitepilot.ui.theme.Ochre
import com.chanakya4code.sitepilot.ui.theme.OchreBorder
import com.chanakya4code.sitepilot.ui.theme.OchreTint
import com.chanakya4code.sitepilot.ui.theme.SandstoneSubtle
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import java.util.Locale

@Composable
fun ProofHudBar(
    telemetry: TelemetryState,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SandstoneSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val offline = telemetry.isAirplaneModeOn
            val pillFg = if (offline) Forest else Ochre
            val pillBg = if (offline) ForestTint else OchreTint
            val pillBorder = if (offline) ForestBorder else OchreBorder

            Row(
                modifier = Modifier
                    .background(pillBg, RoundedCornerShape(999.dp))
                    .border(0.75.dp, pillBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(pillFg, CircleShape)
                )
                Text(
                    text = if (offline) s.offlineVerified else s.radiosActive,
                    style = MonoMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = pillFg
                )
            }

            TelemetryDivider()

            MetricSegment(
                label = s.hudPeers,
                value = telemetry.connectedPeers.toString(),
                valueColor = if (telemetry.connectedPeers > 0) Forest else InkPrimary
            )

            TelemetryDivider()

            val aiValue = if (telemetry.totalAiLatencyMs > 0L) {
                "${telemetry.totalAiLatencyMs} ms"
            } else {
                s.aiActivityLabel(telemetry.activeAiLabel)
            }
            MetricSegment(
                label = s.hudAi,
                value = aiValue,
                valueColor = if (telemetry.totalAiLatencyMs > 0L) Terracotta else InkPrimary
            )

            TelemetryDivider()

            val tempColor = when {
                telemetry.batteryTempCelsius >= 43f -> CriticalCrimson
                telemetry.batteryTempCelsius >= 38f -> Ochre
                else -> Forest
            }
            val tempText = if (telemetry.batteryTempCelsius > 0f) {
                String.format(Locale.US, "%.1f°C", telemetry.batteryTempCelsius)
            } else {
                "—"
            }
            MetricSegment(label = s.hudTemp, value = tempText, valueColor = tempColor)

            TelemetryDivider()

            MetricSegment(
                label = s.hudRam,
                value = if (telemetry.appRamMb > 0) "${telemetry.appRamMb} MB" else "—",
                valueColor = InkPrimary
            )
        }
        HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)
    }
}

@Composable
private fun MetricSegment(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .background(CardSurface, RoundedCornerShape(6.dp))
            .border(0.75.dp, HairlineBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MonoMetricStyle,
            color = InkTertiary
        )
        Text(
            text = value,
            style = MonoMetricStyle.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor
        )
    }
}

@Composable
private fun TelemetryDivider() {
    Box(
        modifier = Modifier
            .size(width = 1.dp, height = 14.dp)
            .background(HairlineBorder)
    )
}
