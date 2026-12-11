package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class DuesReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
      DuesReminderScheduler.rescheduleIfEnabled(context)
      AccessRequestNotifier.rescheduleIfEnabled(context)
      return
    }
    val settings = DuesReminderScheduler.loadSettings(context)
    if (settings.enabled) {
      DuesReminderScheduler.showReminderNotification(context, settings.houseLabel)
      DuesReminderScheduler.rescheduleIfEnabled(context)
    }
  }
}
