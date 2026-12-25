package com.qalam.booxplanner

import android.app.Application
import android.content.Context
import android.os.Build

/**
 * Custom Application class initializing HiddenApiBypass in attachBaseContext()
 * BEFORE any Onyx BOOX pen SDK class loads — critical on BOOX Note Air 6C (Android 16).
 */
class QalamApplication : Application() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isOnyxDevice()) {
            runCatching {
                org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions("")
            }
        }
    }

    private fun isOnyxDevice(): Boolean {
        val m = Build.MANUFACTURER.orEmpty()
        val b = Build.BRAND.orEmpty()
        val model = Build.MODEL.orEmpty()
        return m.equals("ONYX", ignoreCase = true) ||
            b.equals("ONYX", ignoreCase = true) ||
            m.contains("boox", ignoreCase = true) ||
            b.contains("boox", ignoreCase = true) ||
            model.contains("boox", ignoreCase = true) ||
            model.contains("NoteAir", ignoreCase = true)
    }
}
