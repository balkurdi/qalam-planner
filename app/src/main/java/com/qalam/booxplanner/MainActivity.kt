package com.qalam.booxplanner

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.qalam.booxplanner.ai.GeminiClient
import com.qalam.booxplanner.audio.MeetingAudioController
import com.qalam.booxplanner.data.PlannerRepository
import com.qalam.booxplanner.reminder.ReminderScheduler
import com.qalam.booxplanner.ui.QalamApp
import org.lsposed.hiddenapibypass.HiddenApiBypass

class MainActivity : ComponentActivity() {

    private lateinit var repository: PlannerRepository
    private lateinit var geminiClient: GeminiClient
    private lateinit var audioController: MeetingAudioController
    private var hideBottomNavEnabled: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Allow Onyx BOOX EPD / Raw Pen hardware SDK access on Android 9-15
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
        }

        // Ensure Android/BOOX system bars never overlap or hide buttons
        WindowCompat.setDecorFitsSystemWindows(window, true)

        repository = PlannerRepository(applicationContext)
        geminiClient = GeminiClient()
        audioController = MeetingAudioController(applicationContext)
        hideBottomNavEnabled = repository.loadSettingsSync().hideBottomSystemNavBar

        ReminderScheduler.ensureNotificationChannel(applicationContext)
        applyBottomSystemNavVisibility(hideBottomNavEnabled)

        val initialDateIso = intent?.getStringExtra(ReminderScheduler.EXTRA_DATE_ISO)

        setContent {
            QalamApp(
                repository = repository,
                geminiClient = geminiClient,
                audioController = audioController,
                initialDateIso = initialDateIso,
                onBottomSystemNavPreferenceChanged = { hide ->
                    hideBottomNavEnabled = hide
                    applyBottomSystemNavVisibility(hide)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        applyBottomSystemNavVisibility(hideBottomNavEnabled)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyBottomSystemNavVisibility(hideBottomNavEnabled)
        }
    }

    private fun applyBottomSystemNavVisibility(hide: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (hide) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    override fun onDestroy() {
        audioController.releaseAll()
        super.onDestroy()
    }
}
