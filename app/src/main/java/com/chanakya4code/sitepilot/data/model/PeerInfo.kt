package com.chanakya4code.sitepilot.data.model

data class EndpointIdentity(
    val displayName: String,
    val deviceId: String,
    val siteCode: String = "",
    val role: String = UserRole.INSPECTOR.name
)

data class PeerInfo(
    val endpointId: String,
    val displayName: String,
    val deviceId: String,
    val connectedAtEpochMs: Long,
    val status: String = "Connected",
    val lastActivity: String = "Manifest exchanged",
    val siteCode: String = "",
    val role: String = UserRole.INSPECTOR.name
)

data class RadioState(
    val isWifiEnabled: Boolean = true,
    val isBluetoothEnabled: Boolean = true,
    val isAirplaneModeOn: Boolean = false
) {
    val isMeshRadioReady: Boolean
        get() = isWifiEnabled && isBluetoothEnabled
}
