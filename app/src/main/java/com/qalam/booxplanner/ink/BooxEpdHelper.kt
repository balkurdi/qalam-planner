package com.qalam.booxplanner.ink

import android.os.Build
import android.view.View
import com.onyx.android.sdk.api.device.epd.EpdController
import com.onyx.android.sdk.api.device.epd.UpdateMode

/**
 * Safe wrapper around Onyx BOOX EpdController for BOOX Note Air 6C and other Onyx E-Ink tablets.
 * Automatically no-ops cleanly on non-BOOX Android devices.
 */
object BooxEpdHelper {

    val isBooxDevice: Boolean by lazy {
        val brand = Build.BRAND.orEmpty()
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        val product = Build.PRODUCT.orEmpty()
        brand.equals("ONYX", ignoreCase = true) ||
            manufacturer.equals("ONYX", ignoreCase = true) ||
            brand.contains("BOOX", ignoreCase = true) ||
            manufacturer.contains("BOOX", ignoreCase = true) ||
            model.contains("BOOX", ignoreCase = true) ||
            model.contains("NoteAir", ignoreCase = true) ||
            product.contains("onyx", ignoreCase = true)
    }

    fun clearStaleTransientState() {
        if (!isBooxDevice) return
        runCatching {
            EpdController.clearTransientUpdate(false)
        }
    }

    fun getMaxTouchPressure(): Float {
        if (!isBooxDevice) return 1.0f
        return runCatching {
            val maxP = EpdController.getMaxTouchPressure()
            if (maxP > 0f && !maxP.isNaN()) maxP else 4096f
        }.getOrDefault(4096f)
    }

    fun setFastDrawMode(view: View) {
        if (!isBooxDevice) return
        runCatching {
            EpdController.setViewDefaultUpdateMode(view, UpdateMode.GU_FAST)
        }
    }

    /**
     * Ultra-fast Direct Update (DU) partial refresh for live erasing and fallback stroke drawing.
     * Much faster than GU_FAST/REGAL on Kaleido 3 during rapid drag feedback.
     */
    fun invalidateDirtyDu(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        if (!isBooxDevice) return
        runCatching {
            EpdController.invalidate(view, left, top, right, bottom, UpdateMode.DU)
        }
    }

    fun invalidateDirtyFast(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        if (!isBooxDevice) return
        runCatching {
            EpdController.invalidate(view, left, top, right, bottom, UpdateMode.GU_FAST)
        }
    }

    /**
     * Clean handwriting repaint over a localized region (avoids full-screen flash after erasing/lasso).
     */
    fun invalidateHandwritingRegion(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        if (!isBooxDevice) return
        runCatching {
            EpdController.invalidate(view, left, top, right, bottom, UpdateMode.HAND_WRITING_REPAINT_MODE)
        }.onFailure {
            runCatching { EpdController.invalidate(view, left, top, right, bottom, UpdateMode.GU_FAST) }
        }
    }

    fun refreshQuality(view: View) {
        if (!isBooxDevice) return
        runCatching {
            val mode = if (EpdController.supportRegal()) UpdateMode.REGAL else UpdateMode.GC
            EpdController.invalidate(view, mode)
        }
    }

    fun refreshFullClean(view: View) {
        if (!isBooxDevice) return
        runCatching {
            EpdController.invalidate(view, UpdateMode.GC)
        }
    }
}
