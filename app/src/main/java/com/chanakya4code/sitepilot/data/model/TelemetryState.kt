package com.chanakya4code.sitepilot.data.model

data class TelemetryState(
    val isAirplaneModeOn: Boolean = false,
    val connectedPeers: Int = 0,
    val lastSttLatencyMs: Long = 0L,
    val lastLlmLatencyMs: Long = 0L,
    val batteryTempCelsius: Float = 0f,
    val appRamMb: Int = 0,
    val activeAiLabel: String = "Idle"
) {
    val totalAiLatencyMs: Long
        get() = lastSttLatencyMs + lastLlmLatencyMs
}
