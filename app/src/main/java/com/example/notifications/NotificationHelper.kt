package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
  const val CHANNEL_TASK_REMINDERS = "cadence_task_reminders"
  const val CHANNEL_MORNING_DIGEST = "cadence_morning_digest"
  const val CHANNEL_INTERVAL_REMINDERS = "cadence_interval_reminders"
  const val EXTRA_TASK_ID = "extra_task_id"
  const val EXTRA_DESTINATION = "extra_destination"

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    val taskChannel = NotificationChannel(
      CHANNEL_TASK_REMINDERS,
      context.getString(R.string.channel_task_reminders_name),
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = context.getString(R.string.channel_task_reminders_desc)
      enableVibration(true)
    }

    val digestChannel = NotificationChannel(
      CHANNEL_MORNING_DIGEST,
      context.getString(R.string.channel_morning_digest_name),
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = context.getString(R.string.channel_morning_digest_desc)
    }

    val intervalChannel = NotificationChannel(
      CHANNEL_INTERVAL_REMINDERS,
      context.getString(R.string.channel_interval_reminders_name),
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = context.getString(R.string.channel_interval_reminders_desc)
      enableVibration(true)
    }

    manager.createNotificationChannel(taskChannel)
    manager.createNotificationChannel(digestChannel)
    manager.createNotificationChannel(intervalChannel)
  }

  fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun showTaskReminder(
    context: Context,
    taskId: String,
    title: String,
    category: String,
    priorityLabel: String,
    deadlineMillis: Long? = null,
    isDailyReminder: Boolean = false,
    isRandomDailyReminder: Boolean = false,
    randomCount: Int = 2,
    randomSlotIndex: Int = 0,
  ) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val notificationId = when {
      isRandomDailyReminder -> 0x60000000 or (("$taskId::$randomSlotIndex").hashCode() and 0x0FFFFFFF)
      isDailyReminder -> (taskId.hashCode() and 0x3FFFFFFF) + 20000
      else -> (taskId.hashCode() and 0x3FFFFFFF) + 10000
    }

    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_TASK_ID, taskId)
      putExtra(EXTRA_DESTINATION, "TASKS")
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val bodyText = when {
      isRandomDailyReminder -> {
        val deadlineLabel = com.example.viewmodel.TaskMetricsCalculator.formatDueLabel(deadlineMillis)
        if (deadlineLabel != null) {
          "$priorityLabel priority · $category · Random daily reminder (${randomCount}×/day) · Deadline: $deadlineLabel"
        } else {
          "$priorityLabel priority · $category · Random daily reminder (${randomCount}×/day)"
        }
      }
      isDailyReminder -> {
        val deadlineLabel = com.example.viewmodel.TaskMetricsCalculator.formatDueLabel(deadlineMillis)
        if (deadlineLabel != null) {
          "$priorityLabel priority · $category · Daily reminder · Deadline: $deadlineLabel"
        } else {
          "$priorityLabel priority · $category · Daily reminder"
        }
      }
      else -> "$priorityLabel priority · $category · Deadline due now"
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_TASK_REMINDERS)
      .setSmallIcon(R.drawable.ic_notification_cadence)
      .setContentTitle(title)
      .setContentText(bodyText)
      .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(context).notify(
      notificationId,
      notification,
    )
  }

  fun showSubtaskReminder(
    context: Context,
    taskId: String,
    taskTitle: String,
    subtaskId: String,
    subtaskTitle: String,
    category: String,
    priorityLabel: String,
  ) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val notificationId = 0x20000000 or (("$taskId::$subtaskId").hashCode() and 0x0FFFFFFF)
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_TASK_ID, taskId)
      putExtra(EXTRA_DESTINATION, "TASKS")
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val bodyText = "Subtask of \"$taskTitle\" · $priorityLabel priority · $category"
    val notification = NotificationCompat.Builder(context, CHANNEL_TASK_REMINDERS)
      .setSmallIcon(R.drawable.ic_notification_cadence)
      .setContentTitle(subtaskTitle)
      .setContentText(bodyText)
      .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(context).notify(
      notificationId,
      notification,
    )
  }

  fun showMorningDigest(
    context: Context,
    pendingCount: Int,
    highPriorityCount: Int,
    topTaskTitle: String,
  ) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_DESTINATION, "DASHBOARD")
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      9001,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val headline = when {
      pendingCount <= 0 -> "Your morning slate is clear"
      highPriorityCount > 0 -> "$pendingCount tasks today · $highPriorityCount high priority"
      else -> "$pendingCount tasks planned for today"
    }

    val body = when {
      pendingCount <= 0 -> "Open Cadence to map out your priorities for the day."
      topTaskTitle.isNotBlank() -> "Top focus: $topTaskTitle"
      else -> "Open Cadence to review your daily agenda."
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_MORNING_DIGEST)
      .setSmallIcon(R.drawable.ic_notification_cadence)
      .setContentTitle("Good morning · Cadence Digest")
      .setContentText(headline)
      .setStyle(NotificationCompat.BigTextStyle().bigText("$headline\n$body"))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(context).notify(9001, notification)
  }

  fun showIntervalCheckIn(
    context: Context,
    pendingCount: Int,
    highPriorityCount: Int,
    topTaskTitle: String,
    isRandomMode: Boolean,
  ) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_DESTINATION, "TASKS")
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      9002,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val modeLabel = if (isRandomMode) "Random check-in" else "Scheduled check-in"
    val headline = when {
      pendingCount <= 0 -> "Focus check-in · No pending tasks today"
      highPriorityCount > 0 -> "$pendingCount active tasks · $highPriorityCount high priority"
      else -> "$pendingCount active tasks waiting"
    }
    val body = when {
      pendingCount <= 0 -> "Enjoy the clear slate or plan your next time block."
      topTaskTitle.isNotBlank() -> "Next up: $topTaskTitle"
      else -> "Take a quick moment to review today's priorities."
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_INTERVAL_REMINDERS)
      .setSmallIcon(R.drawable.ic_notification_cadence)
      .setContentTitle("Cadence · $modeLabel")
      .setContentText(headline)
      .setStyle(NotificationCompat.BigTextStyle().bigText("$headline\n$body"))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(context).notify(9002, notification)
  }
}
