package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.TaskItem
import java.util.Calendar

object ReminderScheduler {
  const val ACTION_TASK_REMINDER = "com.example.cadence.ACTION_TASK_REMINDER"
  const val ACTION_MORNING_DIGEST = "com.example.cadence.ACTION_MORNING_DIGEST"
  const val EXTRA_TASK_ID = "task_id"
  const val EXTRA_TASK_TITLE = "task_title"
  const val EXTRA_TASK_CATEGORY = "task_category"
  const val EXTRA_TASK_PRIORITY = "task_priority"

  private const val MORNING_DIGEST_REQUEST_CODE = 42001

  fun syncTaskReminders(
    context: Context,
    tasks: List<TaskItem>,
    remindersEnabled: Boolean,
  ) {
    val now = System.currentTimeMillis()
    tasks.forEach { task ->
      val dueAt = task.dueAtMillis
      if (remindersEnabled && task.reminderEnabled && !task.completed && dueAt != null && dueAt > now) {
        scheduleTaskReminder(context, task)
      } else {
        cancelTaskReminder(context, task.id)
      }
    }
  }

  fun scheduleTaskReminder(context: Context, task: TaskItem) {
    val dueAt = task.dueAtMillis ?: return
    if (dueAt <= System.currentTimeMillis() || task.completed || !task.reminderEnabled) return

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pendingIntent = buildTaskPendingIntent(context, task)
    scheduleAlarmSafe(alarmManager, dueAt, pendingIntent)
  }

  fun cancelTaskReminder(context: Context, taskId: String) {
    if (taskId.isBlank()) return
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_TASK_REMINDERS_KEY(taskId)
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      taskRequestCode(taskId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  fun scheduleMorningDigest(
    context: Context,
    enabled: Boolean,
    hour: Int,
    minute: Int,
  ) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_MORNING_DIGEST
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      MORNING_DIGEST_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    if (!enabled) {
      alarmManager.cancel(pendingIntent)
      return
    }

    val calendar = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
      set(Calendar.MINUTE, minute.coerceIn(0, 59))
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (timeInMillis <= System.currentTimeMillis()) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }

    scheduleAlarmSafe(alarmManager, calendar.timeInMillis, pendingIntent)
  }

  private fun scheduleAlarmSafe(
    alarmManager: AlarmManager,
    triggerAtMillis: Long,
    pendingIntent: PendingIntent,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    } else {
      alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
  }

  private fun buildTaskPendingIntent(context: Context, task: TaskItem): PendingIntent {
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_TASK_REMINDERS_KEY(task.id)
      putExtra(EXTRA_TASK_ID, task.id)
      putExtra(EXTRA_TASK_TITLE, task.title)
      putExtra(EXTRA_TASK_CATEGORY, task.category)
      putExtra(EXTRA_TASK_PRIORITY, task.priorityTier.label)
    }
    return PendingIntent.getBroadcast(
      context,
      taskRequestCode(task.id),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun taskRequestCode(taskId: String): Int =
    (taskId.hashCode() and 0x0FFFFFFF) + 10000

  private fun ACTION_TASK_REMINDERS_KEY(taskId: String): String =
    "$ACTION_TASK_REMINDER.$taskId"
}
