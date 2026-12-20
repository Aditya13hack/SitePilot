package com.chanakya4code.sitepilot

import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.hardware.CompassSensorManager
import org.junit.Assert.assertEquals
import org.junit.Test

class SitePilotUtilityTest {

    @Test
    fun compassAzimuthMapsToCardinalDirections() {
        assertEquals("N", CompassSensorManager.azimuthToCardinal(0f))
        assertEquals("NE", CompassSensorManager.azimuthToCardinal(45f))
        assertEquals("E", CompassSensorManager.azimuthToCardinal(90f))
        assertEquals("SE", CompassSensorManager.azimuthToCardinal(142f))
        assertEquals("S", CompassSensorManager.azimuthToCardinal(180f))
        assertEquals("SW", CompassSensorManager.azimuthToCardinal(225f))
        assertEquals("W", CompassSensorManager.azimuthToCardinal(270f))
        assertEquals("NW", CompassSensorManager.azimuthToCardinal(315f))
        assertEquals("N", CompassSensorManager.azimuthToCardinal(359f))
        assertEquals("NW", CompassSensorManager.azimuthToCardinal(-45f))
    }

    @Test
    fun parseEndpointNameHandlesSeparatorEdgeCases() {
        assertEquals("Inspector-A" to "7F3A9C12", IdentityPreferences.parseEndpointName("Inspector-A|7F3A9C12"))
        assertEquals("A | B" to "DEADBEEF", IdentityPreferences.parseEndpointName("A | B|DEADBEEF"))
        assertEquals("LegacyPhone" to "UNKNOWN", IdentityPreferences.parseEndpointName("LegacyPhone"))
    }
}
