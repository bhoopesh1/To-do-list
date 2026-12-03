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

    if (action.startsWith(ReminderScheduler.ACTION_TASK_REMINDER)) {
      val taskId = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_ID) ?: return
      val title = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_TITLE) ?: "Scheduled Task"
      val category = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_CATEGORY) ?: "Task"
      val priority = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_PRIORITY) ?: "Medium"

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
            )
          }
        } finally {
          pendingResult.finish()
        }
      }
    }
  }
}
