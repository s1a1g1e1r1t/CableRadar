package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class RawMagneticReading(
    val x: Float,
    val y: Float,
    val z: Float,
    val timestampNs: Long,
    val accuracy: SensorAccuracyLevel
)

class MagnetometerDataSource(context: Context) {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val magneticSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    val isAvailable: Boolean
        get() = magneticSensor != null

    fun observeReadings(): Flow<RawMagneticReading> = callbackFlow {
        val sensor = magneticSensor
        if (sensor == null) {
            close()
            return@callbackFlow
        }

        var currentAccuracy = SensorAccuracyLevel.MEDIUM
        var lastTimestampNs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_MAGNETIC_FIELD || event.values.size < 3) {
                    return
                }
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                if (!x.isFinite() || !y.isFinite() || !z.isFinite()) {
                    return
                }
                if (event.timestamp <= lastTimestampNs) {
                    return
                }
                lastTimestampNs = event.timestamp

                trySend(
                    RawMagneticReading(
                        x = x,
                        y = y,
                        z = z,
                        timestampNs = event.timestamp,
                        accuracy = currentAccuracy
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                currentAccuracy = when (accuracy) {
                    SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> SensorAccuracyLevel.HIGH
                    SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> SensorAccuracyLevel.MEDIUM
                    SensorManager.SENSOR_STATUS_ACCURACY_LOW -> SensorAccuracyLevel.LOW
                    else -> SensorAccuracyLevel.UNRELIABLE
                }
            }
        }

        // 10,000 us = 100 Hz (within standard Android non-restricted sensor rate)
        val samplingPeriodUs = 10_000
        val registered = try {
            sensorManager.registerListener(listener, sensor, samplingPeriodUs)
        } catch (_: SecurityException) {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }

        if (!registered) {
            close()
            return@callbackFlow
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
