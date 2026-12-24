package ua.stozhar.feature.tools.flashlight

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager

/**
 * Abstraction over the device camera torch hardware.
 */
interface TorchController {
    /** True when the device exposes a camera unit with a usable flash/torch. */
    val isAvailable: Boolean

    /**
     * Turns the torch on or off.
     *
     * @return `true` when the request succeeded, `false` when unavailable or rejected by hardware.
     */
    fun setTorch(enabled: Boolean): Boolean
}

/**
 * [TorchController] backed by Android's [CameraManager.setTorchMode].
 *
 * Requires no runtime `CAMERA` permission on API 23+ (`minSdk` is 28).
 */
class AndroidTorchController(
    context: Context,
) : TorchController {
    private val cameraManager: CameraManager? =
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val torchCameraId: String? = findTorchCameraId(cameraManager)

    override val isAvailable: Boolean
        get() = torchCameraId != null

    override fun setTorch(enabled: Boolean): Boolean {
        val manager = cameraManager
        val cameraId = torchCameraId
        if (manager == null || cameraId == null) {
            return false
        }
        return try {
            manager.setTorchMode(cameraId, enabled)
            true
        } catch (_: CameraAccessException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun findTorchCameraId(manager: CameraManager?): String? {
        if (manager == null) return null
        return try {
            val cameraIds = manager.cameraIdList
            val backWithFlash =
                cameraIds.firstOrNull { id ->
                    hasFlash(manager, id) && isBackFacing(manager, id)
                }
            backWithFlash ?: cameraIds.firstOrNull { id -> hasFlash(manager, id) }
        } catch (_: CameraAccessException) {
            null
        }
    }

    private fun hasFlash(
        manager: CameraManager,
        cameraId: String,
    ): Boolean {
        val characteristics = manager.getCameraCharacteristics(cameraId)
        return characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }

    private fun isBackFacing(
        manager: CameraManager,
        cameraId: String,
    ): Boolean {
        val characteristics = manager.getCameraCharacteristics(cameraId)
        return characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
    }
}
