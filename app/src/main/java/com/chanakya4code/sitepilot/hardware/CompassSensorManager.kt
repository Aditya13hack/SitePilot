package com.chanakya4code.sitepilot.hardware

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

data class CompassReading(
    val azimuthDegrees: Float,
    val cardinal: String
)

class CompassSensorManager(context: Context) {
    private val sensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun observeCompass(): Flow<CompassReading?> = callbackFlow {
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelerometer == null || magnetometer == null)) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMagnetic = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawDegrees: Float? = when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        Math.toDegrees(orientation[0].toDouble()).toFloat()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, minOf(event.values.size, 3))
                        hasGravity = true
                        if (hasMagnetic && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            Math.toDegrees(orientation[0].toDouble()).toFloat()
                        } else {
                            null
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, minOf(event.values.size, 3))
                        hasMagnetic = true
                        if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            Math.toDegrees(orientation[0].toDouble()).toFloat()
                        } else {
                            null
                        }
                    }
                    else -> null
                }

                if (rawDegrees != null && rawDegrees.isFinite()) {
                    val normalized = ((rawDegrees % 360f) + 360f) % 360f
                    trySend(
                        CompassReading(
                            azimuthDegrees = normalized,
                            cardinal = azimuthToCardinal(normalized)
                        )
                    )
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    companion object {
        private val CARDINALS = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

        fun azimuthToCardinal(degrees: Float): String {
            val normalized = ((degrees % 360f) + 360f) % 360f
            val index = ((normalized / 45f).roundToInt()) % CARDINALS.size
            return CARDINALS[index]
        }
    }
}
