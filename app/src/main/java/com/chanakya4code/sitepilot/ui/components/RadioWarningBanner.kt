package com.chanakya4code.sitepilot.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chanakya4code.sitepilot.data.model.RadioState
import com.chanakya4code.sitepilot.mesh.RadioStateChecker
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.InkPrimary
import com.chanakya4code.sitepilot.ui.theme.InkSecondary
import com.chanakya4code.sitepilot.ui.theme.Ochre
import com.chanakya4code.sitepilot.ui.theme.OchreBorder
import com.chanakya4code.sitepilot.ui.theme.OchreTint
import androidx.compose.ui.platform.LocalContext

@Composable
fun RadioWarningBanner(
    radioState: RadioState,
    modifier: Modifier = Modifier
) {
    if (radioState.isMeshRadioReady) return
    val context = LocalContext.current
    val s = LocalAppStrings.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .background(OchreTint, RoundedCornerShape(12.dp))
            .border(1.dp, OchreBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(CardSurface, RoundedCornerShape(8.dp))
                    .border(0.75.dp, OchreBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Ochre,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.localSyncPaused,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
                Text(
                    text = s.localSyncPausedBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!radioState.isWifiEnabled) {
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(RadioStateChecker.wifiSettingsIntent()) } },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardSurface,
                        contentColor = InkPrimary
                    ),
                    border = BorderStroke(0.75.dp, OchreBorder)
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Ochre, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.wifiSettings, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (!radioState.isBluetoothEnabled) {
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(RadioStateChecker.bluetoothSettingsIntent()) } },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardSurface,
                        contentColor = InkPrimary
                    ),
                    border = BorderStroke(0.75.dp, OchreBorder)
                ) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = Ochre, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.bluetooth, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
