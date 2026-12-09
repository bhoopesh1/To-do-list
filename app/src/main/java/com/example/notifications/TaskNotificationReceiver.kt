package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskNotificationReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return

    if (action == ReminderScheduler.ACTION_MORNING_DIGEST) {
      val pendingResult = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val prefs = PreferencesRepository(context).getCurrentPreferences()
          if (prefs.morningDigestEnabled) {
            NotificationHelper.showMorningDigest(
              context = context,
              pendingCount = prefs.cachedDigestPendingCount,
              highPriorityCount = prefs.cachedDigestHighCount,
              topTaskTitle = prefs.cachedDigestTopTitle,
            )
            ReminderScheduler.scheduleMorningDigest(
              context = context,
              enabled = true,
              hour = prefs.morningDigestHour,
              minute = prefs.morningDigestMinute,
            )
          }
        } finally {
          pendingResult.finish()
        }
      }
      return
    }

    if (action == ReminderScheduler.ACTION_INTERVAL_REMINDER) {
      val pendingResult = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val repo = PreferencesRepository(context)
          val prefs = repo.getCurrentPreferences()
          if (prefs.intervalNotificationsEnabled) {
            NotificationHelper.showIntervalCheckIn(
              context = context,
              pendingCount = prefs.cachedDigestPendingCount,
              highPriorityCount = prefs.cachedDigestHighCount,
              topTaskTitle = prefs.cachedDigestTopTitle,
              isRandomMode = prefs.intervalNotificationMode == com.example.data.preferences.IntervalNotificationMode.RANDOM,
            )
            val nextTrigger = ReminderScheduler.scheduleIntervalNotification(context, prefs)
            repo.setNextIntervalTriggerMillis(nextTrigger)
          } else {
            ReminderScheduler.cancelIntervalNotification(context)
            repo.setNextIntervalTriggerMillis(0L)
          }
        } finally {
          pendingResult.finish()
        }
      }
      return
    }

    if (action.startsWith(ReminderScheduler.ACTION_TASK_REMINDER) ||
      action.startsWith(ReminderScheduler.ACTION_DAILY_TASK_REMINDER)
    ) {
      val taskId = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_ID) ?: return
      val title = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_TITLE) ?: "Scheduled Task"
      val category = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_CATEGORY) ?: "Task"
      val priority = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_PRIORITY) ?: "Medium"
      val rawDeadline = intent.getLongExtra(ReminderScheduler.EXTRA_DEADLINE_MILLIS, -1L)
      val deadlineMillis = rawDeadline.takeIf { it > 0L }
      val isDailyReminder = intent.getBooleanExtra(
        ReminderScheduler.EXTRA_IS_DAILY_REMINDER,
        action.startsWith(ReminderScheduler.ACTION_DAILY_TASK_REMINDER),
      )
      val dailyHour = intent.getIntExtra(ReminderScheduler.EXTRA_DAILY_HOUR, 9)
      val dailyMinute = intent.getIntExtra(ReminderScheduler.EXTRA_DAILY_MINUTE, 0)

      val pendingResult = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val prefs = PreferencesRepository(context).getCurrentPreferences()
          if (prefs.taskRemindersEnabled) {
            NotificationHelper.showTaskReminder(
              context = context,
              taskId = taskId,
              title = title,
              category = category,
              priorityLabel = priority,
              deadlineMillis = deadlineMillis,
              isDailyReminder = isDailyReminder,
            )
            if (isDailyReminder) {
              ReminderScheduler.scheduleNextDailyAlarmFromReceiver(
                context = context,
                taskId = taskId,
                title = title,
                category = category,
                priorityLabel = priority,
                dailyHour = dailyHour,
                dailyMinute = dailyMinute,
                deadlineMillis = deadlineMillis,
              )
            }
          }
        } finally {
          pendingResult.finish()
        }
      }
      return
    }

    if (action.startsWith(ReminderScheduler.ACTION_SUBTASK_REMINDER)) {
      val taskId = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_ID) ?: return
      val taskTitle = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_TITLE) ?: "Task"
      val subtaskId = intent.getStringExtra(ReminderScheduler.EXTRA_SUBTASK_ID) ?: return
      val subtaskTitle = intent.getStringExtra(ReminderScheduler.EXTRA_SUBTASK_TITLE) ?: "Subtask Reminder"
      val category = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_CATEGORY) ?: "Task"
      val priority = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_PRIORITY) ?: "Medium"

      val pendingResult = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val prefs = PreferencesRepository(context).getCurrentPreferences()
          if (prefs.taskRemindersEnabled) {
            NotificationHelper.showSubtaskReminder(
              context = context,
              taskId = taskId,
              taskTitle = taskTitle,
              subtaskId = subtaskId,
              subtaskTitle = subtaskTitle,
              category = category,
              priorityLabel = priority,
            )
          }
        } finally {
          pendingResult.finish()
        }
      }
    }
  }
}
