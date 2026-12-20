package com.chanakya4code.sitepilot.hardware

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

data class HardwareSnapshot(
    val isAirplaneModeOn: Boolean,
    val batteryTempCelsius: Float,
    val appRamMb: Int
)

class DeviceTelemetryMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    fun observe(intervalMs: Long = 2_000L): Flow<HardwareSnapshot> = flow {
        while (true) {
            emit(snapshot())
            delay(intervalMs)
        }
    }

    fun snapshot(): HardwareSnapshot = HardwareSnapshot(
        isAirplaneModeOn = isAirplaneModeEnabled(),
        batteryTempCelsius = readBatteryTemperatureC(),
        appRamMb = readAppPssMb()
    )

    private fun isAirplaneModeEnabled(): Boolean = runCatching {
        Settings.Global.getInt(
            appContext.contentResolver,
            Settings.Global.AIRPLANE_MODE_ON,
            0
        ) != 0
    }.getOrDefault(false)

    private fun readBatteryTemperatureC(): Float = runCatching {
        val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenthsC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        tenthsC / 10f
    }.getOrDefault(0f)

    private fun readAppPssMb(): Int = runCatching {
        val info = activityManager.getProcessMemoryInfo(intArrayOf(Process.myPid()))
        val totalPssKb = info.firstOrNull()?.totalPss ?: 0
        totalPssKb / 1024
    }.getOrDefault(0)
}
