package com.qalam.booxplanner.ink

import android.os.Build
import android.view.View
import com.onyx.android.sdk.api.device.epd.EpdController
import com.onyx.android.sdk.api.device.epd.UpdateMode

/**
 * Safe wrapper around Onyx BOOX EpdController for BOOX Note Air 6C (Kaleido 3) and other Onyx tablets.
 *
 * IMPORTANT FOR KALEIDO 3 COLOR E-INK:
 * Do NOT force UpdateMode.GU_FAST as the View default mode — GU_FAST causes greenish CFA color-filter
 * dithering around black strokes on Kaleido 3! Instead, keep the View in crisp REGAL / HAND_WRITING
 * mode while Onyx TouchHelper's hardware raw pen handles zero-latency (~15ms) live ink drawing.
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

    /**
     * Sets clean Kaleido-3-safe default update mode (REGAL when supported) so black ink stays pure black
     * without green subpixel dithering. TouchHelper handles zero-latency hardware strokes independently.
     */
    fun setCrispKaleidoDefaultMode(view: View) {
        if (!isBooxDevice) return
        runCatching {
            val mode = if (EpdController.supportRegal()) UpdateMode.REGAL else UpdateMode.GU
            EpdController.setViewDefaultUpdateMode(view, mode)
        }
    }

    /**
     * Fast localized update for live eraser clearing (small dirty rect only).
     */
    fun invalidateDirtyErase(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        if (!isBooxDevice) return
        runCatching {
            EpdController.invalidate(view, left, top, right, bottom, UpdateMode.DU)
        }
    }

    /**
     * Clean handwriting repaint over a localized region (prevents Kaleido 3 color fringing and avoids full-screen flash).
     */
    fun invalidateHandwritingRegion(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        if (!isBooxDevice) return
        runCatching {
            EpdController.invalidate(view, left, top, right, bottom, UpdateMode.HAND_WRITING_REPAINT_MODE)
        }.onFailure {
            runCatching {
                val mode = if (EpdController.supportRegal()) UpdateMode.REGAL else UpdateMode.GC
                EpdController.invalidate(view, left, top, right, bottom, mode)
            }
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
