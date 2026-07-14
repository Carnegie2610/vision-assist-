package com.visionassist.app.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Wraps gyroscope, accelerometer, and ambient light sensor access behind
 * simple callbacks. Gyroscope magnitude drives motion gating (specs/function-2.md
 * §2B); ambient light drives torch triggering (specs/function-1.md, function-2.md §2A).
 */
class MotionSensorManager(context: Context) {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val gyroscope: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    var onGyroscopeMagnitude: ((Float) -> Unit)? = null
    var onAccelerometerMagnitude: ((Float) -> Unit)? = null
    var onLuxChanged: ((Float) -> Unit)? = null
    var onShakeDetected: (() -> Unit)? = null

    val hasLightSensor: Boolean get() = lightSensor != null

    // Shake = acceleration magnitude spiking well above gravity (~9.8 m/s^2).
    // A cooldown prevents one physical shake from firing multiple times as
    // the accelerometer oscillates through the threshold.
    private val shakeThreshold = 20f
    private val shakeCooldownMs = 1000L
    private var lastShakeTimestamp = 0L

    private val gyroListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val (x, y, z) = event.values
            val magnitude = sqrt(x * x + y * y + z * z)
            onGyroscopeMagnitude?.invoke(magnitude)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val accelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val (x, y, z) = event.values
            val magnitude = sqrt(x * x + y * y + z * z)
            onAccelerometerMagnitude?.invoke(magnitude)

            if (magnitude > shakeThreshold) {
                val now = System.currentTimeMillis()
                if (now - lastShakeTimestamp > shakeCooldownMs) {
                    lastShakeTimestamp = now
                    onShakeDetected?.invoke()
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val lightListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            onLuxChanged?.invoke(event.values[0])
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start() {
        gyroscope?.let {
            sensorManager.registerListener(gyroListener, it, SensorManager.SENSOR_DELAY_GAME)
        }
        accelerometer?.let {
            sensorManager.registerListener(accelListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        lightSensor?.let {
            sensorManager.registerListener(lightListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(gyroListener)
        sensorManager.unregisterListener(accelListener)
        sensorManager.unregisterListener(lightListener)
    }

    private operator fun FloatArray.component1() = this[0]
    private operator fun FloatArray.component2() = this[1]
    private operator fun FloatArray.component3() = this[2]
}
