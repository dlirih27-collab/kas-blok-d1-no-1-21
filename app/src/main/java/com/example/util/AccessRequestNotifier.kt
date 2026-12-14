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
import com.example.data.AccessRequest
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AccessRequestNotifier {
  private const val PREFS_NAME = "kas_blok_d1_access_notif_prefs"
  private const val KEY_BG_ENABLED = "bg_check_enabled"
  private const val KEY_IS_TREASURER_DEVICE = "is_treasurer_device"
  private const val KEY_NOTIFIED_UIDS = "notified_request_uids"

  const val CHANNEL_ID = "kas_blok_d1_access_requests"
  private const val ALARM_REQUEST_CODE = 10499
  private const val NOTIFICATION_ID = 20499
  private const val CHECK_INTERVAL_MS = 15 * 60_000L

  private val TOPIC_PATTERN = Regex("^[A-Za-z0-9_-]{8,64}$")

  fun isValidNtfyTopic(topic: String): Boolean = TOPIC_PATTERN.matches(topic.trim())

  fun normalizeNtfyTopic(raw: String): String =
    raw.trim()
      .removePrefix("https://ntfy.sh/")
      .removePrefix("http://ntfy.sh/")
      .trim('/')
      .take(64)

  fun generateDefaultTopic(): String =
    "kas-blok-d1-${UUID.randomUUID().toString().replace("-", "").take(12)}"

  fun isBgCheckEnabled(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_BG_ENABLED, true)

  fun isTreasurerDevice(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_IS_TREASURER_DEVICE, false)

  fun setBgCheckEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_BG_ENABLED, enabled)
      .apply()
    if (enabled && isTreasurerDevice(context)) {
      createNotificationChannel(context)
      scheduleBackgroundCheck(context)
    } else {
      cancelBackgroundCheck(context)
    }
  }

  fun setTreasurerSessionActive(context: Context, active: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_IS_TREASURER_DEVICE, active)
      .apply()
    if (active && isBgCheckEnabled(context)) {
      createNotificationChannel(context)
      scheduleBackgroundCheck(context)
    } else if (!active) {
      cancelBackgroundCheck(context)
      NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
  }

  fun clearTreasurerSession(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_IS_TREASURER_DEVICE, false)
      .remove(KEY_NOTIFIED_UIDS)
      .apply()
    cancelBackgroundCheck(context)
    NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
  }

  fun rescheduleIfEnabled(context: Context) {
    if (isTreasurerDevice(context) && isBgCheckEnabled(context)) {
      createNotificationChannel(context)
      scheduleBackgroundCheck(context)
    }
  }

  fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          context.getString(R.string.access_request_channel_name),
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = context.getString(R.string.access_request_channel_desc)
          enableVibration(true)
        }
      manager.createNotificationChannel(channel)
    }
  }

  fun scheduleBackgroundCheck(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val triggerAt = System.currentTimeMillis() + CHECK_INTERVAL_MS
    alarmManager.setAndAllowWhileIdle(
      AlarmManager.RTC_WAKEUP,
      triggerAt,
      buildCheckPendingIntent(context),
    )
  }

  fun cancelBackgroundCheck(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarmManager.cancel(buildCheckPendingIntent(context))
  }

  private fun buildCheckPendingIntent(context: Context): PendingIntent {
    val intent = Intent(context, AccessRequestCheckReceiver::class.java)
    return PendingIntent.getBroadcast(
      context,
      ALARM_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  fun notifyIfNewPending(context: Context, requests: List<AccessRequest>) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    if (requests.isEmpty()) {
      prefs.edit().remove(KEY_NOTIFIED_UIDS).apply()
      NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
      return
    }

    val currentIds = requests.map { it.userId.ifBlank { it.id } }.filter { it.isNotBlank() }.toSet()
    val previousIds = prefs.getStringSet(KEY_NOTIFIED_UIDS, emptySet()).orEmpty()
    val unseen = requests.filter { (it.userId.ifBlank { it.id }) !in previousIds }

    prefs.edit().putStringSet(KEY_NOTIFIED_UIDS, currentIds).apply()
    if (unseen.isEmpty() || !isBgCheckEnabled(context)) return

    showPendingNotification(context, requests)
  }

  fun showPendingNotification(context: Context, requests: List<AccessRequest>) {
    if (requests.isEmpty()) return
    createNotificationChannel(context)

    val openIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_OPEN_TARGET, TARGET_APPROVALS)
      }
    val contentIntent =
      PendingIntent.getActivity(
        context,
        NOTIFICATION_ID,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val first = requests.first()
    val title =
      if (requests.size == 1) {
        "Permintaan Akses Baru · ${first.requestedHouseId}"
      } else {
        "${requests.size} Warga Menunggu Persetujuan"
      }
    val shortBody =
      if (requests.size == 1) {
        "${first.requesterName} mengajukan akses. Ketuk untuk menyetujui."
      } else {
        requests.take(3).joinToString(", ") { "${it.requestedHouseId} (${it.requesterName})" }
      }
    val bigBody =
      requests.take(5).joinToString("\n") { "• ${it.requestedHouseId} — ${it.requesterName}" } +
        "\n\nKetuk notifikasi ini untuk membuka panel persetujuan Bendahara."

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_kas)
        .setContentTitle(title)
        .setContentText(shortBody)
        .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(contentIntent)
        .build()

    try {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    } catch (_: SecurityException) {
      // Ignored cleanly if POST_NOTIFICATIONS not yet granted
    }
  }

  suspend fun sendNtfyNotification(
    topicInput: String,
    houseId: String,
    residentName: String,
  ): Result<Unit> {
    val topic = normalizeNtfyTopic(topicInput)
    if (!isValidNtfyTopic(topic)) {
      return Result.failure(IllegalArgumentException("Topik ntfy minimal 8 karakter (huruf/angka/strip)."))
    }
    return postNtfyMessage(
      topic = topic,
      title = "Permintaan Akses Kas Blok D1 ($houseId)",
      message = "$residentName mengajukan akses rumah $houseId. Buka aplikasi atau website Kas Blok D1 untuk menyetujui.",
    )
  }

  suspend fun sendRegistrationNtfyNotification(
    topicInput: String,
    houseId: String,
    residentName: String,
    email: String,
  ): Result<Unit> {
    val topic = normalizeNtfyTopic(topicInput)
    if (!isValidNtfyTopic(topic)) {
      return Result.failure(IllegalArgumentException("Topik ntfy minimal 8 karakter (huruf/angka/strip)."))
    }
    return postNtfyMessage(
      topic = topic,
      title = "Warga Terdaftar · $houseId",
      message = "$residentName ($email) mendaftarkan akun ke rumah $houseId di Kas Blok D1.",
    )
  }

  suspend fun sendNtfyTestNotification(topicInput: String): Result<Unit> {
    val topic = normalizeNtfyTopic(topicInput)
    if (!isValidNtfyTopic(topic)) {
      return Result.failure(IllegalArgumentException("Topik ntfy minimal 8 karakter (huruf/angka/strip)."))
    }
    return postNtfyMessage(
      topic = topic,
      title = "Uji Notifikasi Kas Blok D1",
      message = "Notifikasi instan Bendahara aktif! Pesan warga yang mendaftar akan langsung muncul seperti ini.",
    )
  }

  private suspend fun postNtfyMessage(
    topic: String,
    title: String,
    message: String,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      var conn: HttpURLConnection? = null
      try {
        val url = URL("https://ntfy.sh/$topic")
        conn =
          (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 7_000
            readTimeout = 7_000
            setRequestProperty("Title", title)
            setRequestProperty("Priority", "high")
            setRequestProperty("Tags", "house,bell")
            setRequestProperty("Content-Type", "text/plain; charset=utf-8")
          }
        conn.outputStream.use { os ->
          os.write(message.toByteArray(Charsets.UTF_8))
        }
        val code = conn.responseCode
        if (code in 200..299) {
          Result.success(Unit)
        } else {
          Result.failure(IllegalStateException("Gagal mengirim ke ntfy.sh (HTTP $code)."))
        }
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        conn?.disconnect()
      }
    }

  const val EXTRA_OPEN_TARGET = "open_target"
  const val TARGET_APPROVALS = "approvals"
}
