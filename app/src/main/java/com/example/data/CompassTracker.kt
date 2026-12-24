package com.example.data

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import com.example.core.CompassReading
import com.example.core.GeoFormatter
import com.example.core.LocationReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.asin

/**
 * Geologist compass & tilt sensor tracker.
 * Computes the aiming azimuth of the active camera lens (back/front)
 * using DisplayManager exclusively for screen rotation remapping,
 * circular sin/cos low-pass filtering, and GeomagneticField declination
 * for True North vs Magnetic North readings.
 */
class CompassTracker(private val context: Context) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager: DisplayManager? =
        context.getSystemService(DisplayManager::class.java)

    private val rotationVectorSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometerSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val _reading = MutableStateFlow(
        CompassReading(isAvailable = rotationVectorSensor != null || (accelerometerSensor != null && magnetometerSensor != null)),
    )
    val reading: StateFlow<CompassReading> = _reading.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val lastAccel = FloatArray(3)
    private val lastMag = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false

    private var smoothedMagneticAzimuth = 0f
    private var smoothedPitch = 0f
    private var hasInitialAngle = false
    private var lastAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH
    private var lastEmitMillis = 0L

    @Volatile
    private var isFrontCamera = false

    @Volatile
    private var currentDeclinationDeg = 0f

    private var isListening = false

    fun setFrontCamera(front: Boolean) {
        isFrontCamera = front
    }

    fun updateLocation(location: LocationReading) {
        val lat = location.latitude
        val lon = location.longitude
        if (lat != null && lon != null) {
            val field = GeomagneticField(
                lat.toFloat(),
                lon.toFloat(),
                (location.altitudeMeters ?: 0.0).toFloat(),
                System.currentTimeMillis(),
            )
            currentDeclinationDeg = field.declination
        }
    }

    fun start() {
        val manager = sensorManager ?: return
        if (isListening) return

        val available = rotationVectorSensor != null || (accelerometerSensor != null && magnetometerSensor != null)
        if (!available) {
            _reading.value = CompassReading(isAvailable = false)
            return
        }

        isListening = true
        if (rotationVectorSensor != null) {
            manager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            accelerometerSensor?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            magnetometerSensor?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    fun stop() {
        if (!isListening) return
        isListening = false
        sensorManager?.unregisterListener(this)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor?.type == Sensor.TYPE_ROTATION_VECTOR || sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
            lastAccuracy = accuracy
            if (_reading.value.hasReading) {
                _reading.value = _reading.value.copy(accuracyLevel = accuracy)
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val success: Boolean = when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                true
            }
            Sensor.TYPE_ACCELEROMETER -> {
                lowPassVector(event.values, lastAccel)
                hasAccel = true
                if (hasMag) {
                    SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMag)
                } else {
                    false
                }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                lowPassVector(event.values, lastMag)
                hasMag = true
                if (hasAccel) {
                    SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMag)
                } else {
                    false
                }
            }
            else -> false
        }

        if (!success) return

        // Always read screen rotation exclusively via DisplayManager
        val displayRotation =
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

        // Camera aiming direction points outward through the back of the device (-Z axis).
        // Remap coordinate system so getOrientation yields the azimuth the camera faces.
        val (axisX, axisY) = when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Z to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Z
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Z to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Z
        }

        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
        SensorManager.getOrientation(remappedMatrix, orientationAngles)

        var azimuthDeg = GeoFormatter.normalizeDegrees(Math.toDegrees(orientationAngles[0].toDouble()).toFloat())
        if (isFrontCamera) {
            azimuthDeg = GeoFormatter.normalizeDegrees(azimuthDeg + 180f)
        }

        // Camera optical axis pitch angle relative to horizon:
        // positive = pointing upward, negative = pointing downward at outcrop/ground
        val backVectorZ = -rotationMatrix[8].coerceIn(-1f, 1f)
        val rawPitchDeg = Math.toDegrees(asin(backVectorZ.toDouble())).toFloat()

        if (!hasInitialAngle) {
            smoothedMagneticAzimuth = azimuthDeg
            smoothedPitch = rawPitchDeg
            hasInitialAngle = true
        } else {
            smoothedMagneticAzimuth = GeoFormatter.smoothAngleDeg(smoothedMagneticAzimuth, azimuthDeg, alpha = 0.18f)
            smoothedPitch = smoothedPitch * 0.82f + rawPitchDeg * 0.18f
        }

        val now = System.currentTimeMillis()
        if (now - lastEmitMillis >= 60L) {
            lastEmitMillis = now
            val trueAz = GeoFormatter.normalizeDegrees(smoothedMagneticAzimuth + currentDeclinationDeg)
            _reading.value = CompassReading(
                isAvailable = true,
                magneticAzimuthDeg = smoothedMagneticAzimuth,
                trueAzimuthDeg = trueAz,
                declinationDeg = currentDeclinationDeg,
                pitchDeg = smoothedPitch,
                accuracyLevel = lastAccuracy,
                hasReading = true,
            )
        }
    }

    private fun lowPassVector(input: FloatArray, output: FloatArray) {
        val alpha = 0.25f
        for (i in 0..2) {
            output[i] = output[i] + alpha * (input[i] - output[i])
        }
    }
}
