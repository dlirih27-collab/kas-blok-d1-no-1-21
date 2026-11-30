package com.example.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar

data class ReminderSettings(
  val enabled: Boolean = false,
  val dayOfMonth: Int = 5,
  val houseLabel: String = "",
)

object DuesReminderScheduler {
  private const val PREFS_NAME = "kas_blok_d1_reminder_prefs"
  private const val KEY_ENABLED = "reminder_enabled"
  private const val KEY_DAY = "reminder_day"
  private const val KEY_HOUSE_LABEL = "reminder_house_label"

  const val CHANNEL_ID = "kas_blok_d1_dues_reminder"
  private const val ALARM_REQUEST_CODE = 10421
  private const val NOTIFICATION_ID = 20421

  fun loadSettings(context: Context): ReminderSettings {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return ReminderSettings(
      enabled = prefs.getBoolean(KEY_ENABLED, false),
      dayOfMonth = prefs.getInt(KEY_DAY, 5).coerceIn(1, 28),
      houseLabel = prefs.getString(KEY_HOUSE_LABEL, "").orEmpty(),
    )
  }

  fun saveAndApply(
    context: Context,
    enabled: Boolean,
    dayOfMonth: Int,
    houseLabel: String,
  ): ReminderSettings {
    val safeDay = dayOfMonth.coerceIn(1, 28)
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs
      .edit()
      .putBoolean(KEY_ENABLED, enabled)
      .putInt(KEY_DAY, safeDay)
      .putString(KEY_HOUSE_LABEL, houseLabel)
      .apply()

    createNotificationChannel(context)
    if (enabled) {
      scheduleNextAlarm(context, safeDay)
    } else {
      cancelAlarm(context)
    }
    return ReminderSettings(enabled = enabled, dayOfMonth = safeDay, houseLabel = houseLabel)
  }

  fun rescheduleIfEnabled(context: Context) {
    val settings = loadSettings(context)
    if (settings.enabled) {
      createNotificationChannel(context)
      scheduleNextAlarm(context, settings.dayOfMonth)
    }
  }

  fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          context.getString(R.string.reminder_channel_name),
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = context.getString(R.string.reminder_channel_desc)
        }
      manager.createNotificationChannel(channel)
    }
  }

  private fun scheduleNextAlarm(context: Context, dayOfMonth: Int) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val triggerAtMillis = computeNextTriggerMillis(dayOfMonth)
    val pendingIntent = buildAlarmPendingIntent(context)
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
  }

  private fun cancelAlarm(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarmManager.cancel(buildAlarmPendingIntent(context))
  }

  private fun buildAlarmPendingIntent(context: Context): PendingIntent {
    val intent = Intent(context, DuesReminderReceiver::class.java)
    return PendingIntent.getBroadcast(
      context,
      ALARM_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  fun computeNextTriggerMillis(dayOfMonth: Int): Long {
    val now = Calendar.getInstance()
    val target =
      Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, 28))
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    if (target.timeInMillis <= now.timeInMillis) {
      target.add(Calendar.MONTH, 1)
      target.set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, 28))
    }
    return target.timeInMillis
  }

  fun showReminderNotification(context: Context, houseLabel: String = "") {
    createNotificationChannel(context)
    val openIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val contentIntent =
      PendingIntent.getActivity(
        context,
        0,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val houseText = if (houseLabel.isNotBlank()) " untuk $houseLabel" else ""
    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("Pengingat Iuran Kas Blok D1")
        .setContentText("Waktunya cek & bayar iuran warga bulan ini$houseText.")
        .setStyle(
          NotificationCompat.BigTextStyle()
            .bigText(
              "Halo warga Blok D1, jangan lupa iuran kas bulanan$houseText. Buka aplikasi untuk cek status iuran, rekening/QRIS Bendahara, dan laporan kas."
            )
        )
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .setContentIntent(contentIntent)
        .build()

    try {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    } catch (_: SecurityException) {
      // Ignored cleanly if user revoked POST_NOTIFICATIONS
    }
  }
}
