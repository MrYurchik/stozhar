package ua.stozhar.feature.tools.compass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.math.sqrt

/**
 * Abstraction over hardware compass sensors so the UI and tests stay decoupled
 * from Android's [SensorManager].
 */
interface CompassSensorSource {
    /** True when the device has a magnetometer and an orientation source. */
    val isAvailable: Boolean

    /** Emits smoothed azimuth and accuracy readings while collected. */
    fun readings(): Flow<CompassReading>
}

/**
 * Reads magnetic azimuth and sensor accuracy using Android's [SensorManager].
 *
 * Requires a real magnetometer ([Sensor.TYPE_MAGNETIC_FIELD]); when absent,
 * [isAvailable] is `false` so the screen explains the missing sensor instead of
 * showing fabricated values. Prefers [Sensor.TYPE_ROTATION_VECTOR] when paired
 * with a magnetometer, falling back to [Sensor.TYPE_ACCELEROMETER] plus
 * [Sensor.TYPE_MAGNETIC_FIELD].
 */
class AndroidCompassSensorSource(
    context: Context,
) : CompassSensorSource {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    private val magnetometer = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val rotationVector = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    override val isAvailable: Boolean = magnetometer != null && (rotationVector != null || accelerometer != null)

    override fun readings(): Flow<CompassReading> {
        val manager = sensorManager
        val magSensor = magnetometer
        return if (manager == null || magSensor == null || !isAvailable) {
            emptyFlow()
        } else {
            callbackFlow {
                val state = SensorComputationState(magSensor.accuracyOrUnknown())

                val listener =
                    object : SensorEventListener {
                        override fun onSensorChanged(event: SensorEvent) {
                            val rawAzimuth = state.handleEvent(event, currentDisplayRotation()) ?: return
                            val smoothed = state.updateSmoothedAzimuth(rawAzimuth)
                            trySend(
                                CompassReading(
                                    azimuthDegrees = smoothed,
                                    accuracy = state.accuracy,
                                    fieldStrengthMicroTesla = state.fieldStrengthMicroTesla,
                                ),
                            )
                        }

                        override fun onAccuracyChanged(
                            sensor: Sensor,
                            accuracy: Int,
                        ) {
                            if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                                state.accuracy = CompassAccuracy.fromSensorAccuracy(accuracy)
                            }
                        }
                    }

                val rotSensor = rotationVector
                val accelSensor = accelerometer
                if (rotSensor != null) {
                    manager.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
                    manager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
                } else if (accelSensor != null) {
                    manager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                    manager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
                }

                awaitClose {
                    manager.unregisterListener(listener)
                }
            }
        }
    }

    private fun currentDisplayRotation(): Int =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
}

private fun Sensor.accuracyOrUnknown(): CompassAccuracy = CompassAccuracy.UNKNOWN

private class SensorComputationState(
    var accuracy: CompassAccuracy,
) {
    private val gravity = FloatArray(VECTOR_SIZE)
    private val geomagnetic = FloatArray(VECTOR_SIZE)
    private val rotationMatrix = FloatArray(MATRIX_SIZE)
    private val remappedMatrix = FloatArray(MATRIX_SIZE)
    private val orientation = FloatArray(VECTOR_SIZE)

    private var hasGravity = false
    private var hasGeomagnetic = false
    private var smoothedAzimuth: Float? = null

    var fieldStrengthMicroTesla: Float? = null
        private set

    fun handleEvent(
        event: SensorEvent,
        displayRotation: Int,
    ): Float? =
        when (event.sensor.type) {
            Sensor.TYPE_MAGNETIC_FIELD -> {
                if (event.values.size < VECTOR_SIZE) return null
                System.arraycopy(event.values, 0, geomagnetic, 0, VECTOR_SIZE)
                hasGeomagnetic = true
                fieldStrengthMicroTesla = magnitude(geomagnetic)
                accuracy = CompassAccuracy.fromSensorAccuracy(event.accuracy)
                if (hasGravity) computeAzimuthFromAccelAndMag(displayRotation) else null
            }

            Sensor.TYPE_ACCELEROMETER -> {
                if (event.values.size < VECTOR_SIZE) return null
                System.arraycopy(event.values, 0, gravity, 0, VECTOR_SIZE)
                hasGravity = true
                if (hasGeomagnetic) computeAzimuthFromAccelAndMag(displayRotation) else null
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
                if (event.values.size < VECTOR_SIZE) return null
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                computeAzimuthFromRotationMatrix(displayRotation)
            }

            else -> {
                null
            }
        }

    fun updateSmoothedAzimuth(rawAzimuth: Float): Float {
        val current = smoothedAzimuth
        val next =
            if (current == null) {
                CompassMath.normalizeAzimuth(rawAzimuth)
            } else {
                CompassMath.smoothAzimuth(current, rawAzimuth)
            }
        smoothedAzimuth = next
        return next
    }

    private fun computeAzimuthFromAccelAndMag(displayRotation: Int): Float? {
        val ok = SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)
        if (!ok) return null
        return computeAzimuthFromRotationMatrix(displayRotation)
    }

    private fun computeAzimuthFromRotationMatrix(displayRotation: Int): Float? {
        val matrixForOrientation = remapForDisplay(rotationMatrix, remappedMatrix, displayRotation)
        SensorManager.getOrientation(matrixForOrientation, orientation)
        val degrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
        return CompassMath.normalizeAzimuthOrNull(degrees)
    }

    private fun remapForDisplay(
        inMatrix: FloatArray,
        outMatrix: FloatArray,
        displayRotation: Int,
    ): FloatArray {
        val (axisX, axisY) =
            when (displayRotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> return inMatrix
            }
        return if (SensorManager.remapCoordinateSystem(inMatrix, axisX, axisY, outMatrix)) {
            outMatrix
        } else {
            inMatrix
        }
    }

    private fun magnitude(values: FloatArray): Float? {
        val sumSquares = values[0] * values[0] + values[1] * values[1] + values[2] * values[2]
        val value = sqrt(sumSquares)
        return value.takeIf { it.isFinite() }
    }

    private companion object {
        const val VECTOR_SIZE = 3
        const val MATRIX_SIZE = 9
    }
}
