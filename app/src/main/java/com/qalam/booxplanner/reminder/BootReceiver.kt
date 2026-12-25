package com.qalam.booxplanner.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.qalam.booxplanner.data.PlannerRepository

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val repo = PlannerRepository(context.applicationContext)
            val all = repo.getAllAppointmentsSync()
            ReminderScheduler.rescheduleAll(context.applicationContext, all)
        }
    }
}
