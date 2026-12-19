package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockFormatters
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.IntervalNotificationMode
import com.example.data.preferences.PreferencesRepository
import com.example.viewmodel.TaskMetricsCalculator
import java.util.Calendar
import kotlin.random.Random

object ReminderScheduler {
  const val ACTION_TASK_REMINDER = "com.example.cadence.ACTION_TASK_REMINDER"
  const val ACTION_DAILY_TASK_REMINDER = "com.example.cadence.ACTION_DAILY_TASK_REMINDER"
  const val ACTION_RANDOM_DAILY_TASK_REMINDER = "com.example.cadence.ACTION_RANDOM_DAILY_TASK_REMINDER"
  const val ACTION_SUBTASK_REMINDER = "com.example.cadence.ACTION_SUBTASK_REMINDER"
  const val ACTION_MORNING_DIGEST = "com.example.cadence.ACTION_MORNING_DIGEST"
  const val ACTION_INTERVAL_REMINDER = "com.example.cadence.ACTION_INTERVAL_REMINDER"
  const val EXTRA_TASK_ID = "task_id"
  const val EXTRA_TASK_TITLE = "task_title"
  const val EXTRA_TASK_CATEGORY = "task_category"
  const val EXTRA_TASK_PRIORITY = "task_priority"
  const val EXTRA_DEADLINE_MILLIS = "deadline_millis"
  const val EXTRA_DAILY_HOUR = "daily_hour"
  const val EXTRA_DAILY_MINUTE = "daily_minute"
  const val EXTRA_IS_DAILY_REMINDER = "is_daily_reminder"
  const val EXTRA_IS_RANDOM_DAILY_REMINDER = "is_random_daily_reminder"
  const val EXTRA_RANDOM_COUNT = "random_count"
  const val EXTRA_RANDOM_START_HOUR = "random_start_hour"
  const val EXTRA_RANDOM_END_HOUR = "random_end_hour"
  const val EXTRA_RANDOM_SLOT_INDEX = "random_slot_index"
  const val EXTRA_SUBTASK_ID = "subtask_id"
  const val EXTRA_SUBTASK_TITLE = "subtask_title"

  private const val MORNING_DIGEST_REQUEST_CODE = 42001
  private const val INTERVAL_REMINDER_REQUEST_CODE = 42002

  fun syncTaskReminders(
    context: Context,
    tasks: List<TaskItem>,
    remindersEnabled: Boolean,
    previouslyScheduledIds: Set<String> = emptySet(),
  ): Set<String> {
    val now = System.currentTimeMillis()
    val newlyScheduledIds = HashSet<String>()

    tasks.forEach { task ->
      var anyScheduled = false
      val dueAt = task.dueAtMillis
      if (remindersEnabled && task.reminderEnabled && !task.completed && dueAt != null && dueAt > now) {
        scheduleTaskReminder(context, task)
        anyScheduled = true
      } else {
        cancelDeadlineTaskReminder(context, task.id)
      }

      val beforeDeadline = dueAt == null || now <= dueAt
      if (remindersEnabled && task.dailyReminderEnabled && !task.completed && beforeDeadline) {
        scheduleDailyTaskReminder(context, task)
        anyScheduled = true
      } else {
        cancelDailyTaskReminder(context, task.id)
      }

      if (remindersEnabled && task.dailyReminderRandomEnabled && !task.completed && beforeDeadline) {
        scheduleRandomDailyTaskReminders(context, task)
        anyScheduled = true
      } else {
        cancelRandomDailyTaskReminders(context, task.id)
      }

      if (anyScheduled) {
        newlyScheduledIds.add(task.id)
      }

      task.subtasks.forEach { sub ->
        val subKey = subtaskScheduleKey(task.id, sub.id)
        val subDueAt = sub.dueAtMillis
        if (remindersEnabled && !task.completed && !sub.completed && sub.reminderEnabled && subDueAt != null && subDueAt > now) {
          scheduleSubtaskReminder(context, task, sub)
          newlyScheduledIds.add(subKey)
        } else {
          cancelSubtaskReminder(context, task.id, sub.id)
        }
      }
    }

    previouslyScheduledIds.forEach { oldKey ->
      if (oldKey !in newlyScheduledIds) {
        val parsedSub = parseSubtaskScheduleKey(oldKey)
        if (parsedSub != null) {
          cancelSubtaskReminder(context, parsedSub.first, parsedSub.second)
        } else {
          cancelTaskReminder(context, oldKey)
        }
      }
    }

    return newlyScheduledIds
  }

  fun cancelAllTaskReminders(context: Context, scheduledKeys: Set<String>) {
    scheduledKeys.forEach { key ->
      val parsedSub = parseSubtaskScheduleKey(key)
      if (parsedSub != null) {
        cancelSubtaskReminder(context, parsedSub.first, parsedSub.second)
      } else {
        cancelTaskReminder(context, key)
      }
    }
  }

  fun scheduleTaskReminder(context: Context, task: TaskItem) {
    val dueAt = task.dueAtMillis ?: return
    if (dueAt <= System.currentTimeMillis() || task.completed || !task.reminderEnabled) return

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pendingIntent = buildTaskPendingIntent(
      context = context,
      taskId = task.id,
      title = task.title,
      category = task.category,
      priorityLabel = task.priorityTier.label,
      deadlineMillis = dueAt,
      dailyHour = task.dailyReminderHour,
      dailyMinute = task.dailyReminderMinute,
      isDailyReminder = false,
    )
    scheduleAlarmSafe(alarmManager, dueAt, pendingIntent)
  }

  fun scheduleDailyTaskReminder(context: Context, task: TaskItem) {
    if (task.completed || !task.dailyReminderEnabled) return
    val nextTrigger = computeNextDailyTriggerMillis(
      hour = task.dailyReminderHour,
      minute = task.dailyReminderMinute,
      deadlineMillis = task.dueAtMillis,
    ) ?: run {
      cancelDailyTaskReminder(context, task.id)
      return
    }

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pendingIntent = buildTaskPendingIntent(
      context = context,
      taskId = task.id,
      title = task.title,
      category = task.category,
      priorityLabel = task.priorityTier.label,
      deadlineMillis = task.dueAtMillis ?: -1L,
      dailyHour = task.dailyReminderHour,
      dailyMinute = task.dailyReminderMinute,
      isDailyReminder = true,
    )
    scheduleAlarmSafe(alarmManager, nextTrigger, pendingIntent)
  }

  fun scheduleNextDailyAlarmFromReceiver(
    context: Context,
    taskId: String,
    title: String,
    category: String,
    priorityLabel: String,
    dailyHour: Int,
    dailyMinute: Int,
    deadlineMillis: Long?,
  ) {
    val nextTrigger = computeNextDailyTriggerMillis(
      hour = dailyHour,
      minute = dailyMinute,
      deadlineMillis = deadlineMillis,
    ) ?: return

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pendingIntent = buildTaskPendingIntent(
      context = context,
      taskId = taskId,
      title = title,
      category = category,
      priorityLabel = priorityLabel,
      deadlineMillis = deadlineMillis ?: -1L,
      dailyHour = dailyHour,
      dailyMinute = dailyMinute,
      isDailyReminder = true,
    )
    scheduleAlarmSafe(alarmManager, nextTrigger, pendingIntent)
  }

  fun scheduleRandomDailyTaskReminders(context: Context, task: TaskItem) {
    if (task.completed || !task.dailyReminderRandomEnabled) {
      cancelRandomDailyTaskReminders(context, task.id)
      return
    }
    val safeCount = task.dailyReminderRandomCount.coerceIn(
      TaskItem.MIN_RANDOM_DAILY_COUNT,
      TaskItem.MAX_RANDOM_DAILY_COUNT,
    )
    val safeStartHour = task.dailyReminderRandomStartHour.coerceIn(0, 23)
    val safeEndHour = task.dailyReminderRandomEndHour.coerceIn(safeStartHour, 23)
    val now = System.currentTimeMillis()
    val dueAt = task.dueAtMillis?.takeIf { it > 0L }

    val upcomingTriggers = computeUpcomingRandomDailyTriggers(
      taskId = task.id,
      count = safeCount,
      startHour = safeStartHour,
      endHour = safeEndHour,
      deadlineMillis = dueAt,
      nowMillis = now,
    ).take(safeCount)

    if (upcomingTriggers.isEmpty()) {
      cancelRandomDailyTaskReminders(context, task.id)
      return
    }

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    for (slotIndex in upcomingTriggers.indices) {
      val triggerAt = upcomingTriggers[slotIndex]
      val pendingIntent = buildRandomDailyTaskPendingIntent(
        context = context,
        taskId = task.id,
        title = task.title,
        category = task.category,
        priorityLabel = task.priorityTier.label,
        deadlineMillis = dueAt ?: -1L,
        count = safeCount,
        startHour = safeStartHour,
        endHour = safeEndHour,
        slotIndex = slotIndex,
      )
      scheduleAlarmSafe(alarmManager, triggerAt, pendingIntent)
    }
    for (slotIndex in upcomingTriggers.size until TaskItem.MAX_RANDOM_DAILY_COUNT) {
      cancelRandomDailySlot(context, task.id, slotIndex)
    }
  }

  fun scheduleNextRandomDailyAlarmFromReceiver(
    context: Context,
    taskId: String,
    title: String,
    category: String,
    priorityLabel: String,
    count: Int,
    startHour: Int,
    endHour: Int,
    slotIndex: Int,
    deadlineMillis: Long?,
  ) {
    val safeCount = count.coerceIn(
      TaskItem.MIN_RANDOM_DAILY_COUNT,
      TaskItem.MAX_RANDOM_DAILY_COUNT,
    )
    val safeStartHour = startHour.coerceIn(0, 23)
    val safeEndHour = endHour.coerceIn(safeStartHour, 23)
    val safeSlotIndex = slotIndex.coerceIn(0, safeCount - 1)
    val now = System.currentTimeMillis()
    val validDeadline = deadlineMillis?.takeIf { it > 0L }

    val upcoming = computeUpcomingRandomDailyTriggers(
      taskId = taskId,
      count = safeCount,
      startHour = safeStartHour,
      endHour = safeEndHour,
      deadlineMillis = validDeadline,
      nowMillis = now,
    )
    val nextTrigger = upcoming.getOrNull(safeSlotIndex) ?: upcoming.firstOrNull() ?: return

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pendingIntent = buildRandomDailyTaskPendingIntent(
      context = context,
      taskId = taskId,
      title = title,
      category = category,
      priorityLabel = priorityLabel,
      deadlineMillis = validDeadline ?: -1L,
      count = safeCount,
      startHour = safeStartHour,
      endHour = safeEndHour,
      slotIndex = safeSlotIndex,
    )
    scheduleAlarmSafe(alarmManager, nextTrigger, pendingIntent)
  }

  fun cancelTaskReminder(context: Context, taskId: String, subtaskIds: List<String> = emptyList()) {
    cancelDeadlineTaskReminder(context, taskId)
    cancelDailyTaskReminder(context, taskId)
    cancelRandomDailyTaskReminders(context, taskId)
    subtaskIds.forEach { subId -> cancelSubtaskReminder(context, taskId, subId) }
  }

  fun scheduleSubtaskReminder(
    context: Context,
    task: TaskItem,
    subtask: com.example.data.model.SubtaskItem,
  ) {
    val dueAt = subtask.dueAtMillis ?: return
    if (dueAt <= System.currentTimeMillis() || task.completed || subtask.completed || !subtask.reminderEnabled) {
      return
    }
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_SUBTASK_REMINDER_KEY(task.id, subtask.id)
      putExtra(EXTRA_TASK_ID, task.id)
      putExtra(EXTRA_TASK_TITLE, task.title)
      putExtra(EXTRA_TASK_CATEGORY, task.category)
      putExtra(EXTRA_TASK_PRIORITY, task.priorityTier.label)
      putExtra(EXTRA_DEADLINE_MILLIS, dueAt)
      putExtra(EXTRA_SUBTASK_ID, subtask.id)
      putExtra(EXTRA_SUBTASK_TITLE, subtask.title)
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      subtaskRequestCode(task.id, subtask.id),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    scheduleAlarmSafe(alarmManager, dueAt, pendingIntent)
  }

  fun cancelSubtaskReminder(context: Context, taskId: String, subtaskId: String) {
    if (taskId.isBlank() || subtaskId.isBlank()) return
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_SUBTASK_REMINDER_KEY(taskId, subtaskId)
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      subtaskRequestCode(taskId, subtaskId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  private fun cancelDeadlineTaskReminder(context: Context, taskId: String) {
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

  private fun cancelDailyTaskReminder(context: Context, taskId: String) {
    if (taskId.isBlank()) return
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_DAILY_TASK_REMINDERS_KEY(taskId)
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      dailyTaskRequestCode(taskId),
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  fun cancelRandomDailyTaskReminders(context: Context, taskId: String) {
    if (taskId.isBlank()) return
    for (slotIndex in 0 until TaskItem.MAX_RANDOM_DAILY_COUNT) {
      cancelRandomDailySlot(context, taskId, slotIndex)
    }
  }

  private fun cancelRandomDailySlot(context: Context, taskId: String, slotIndex: Int) {
    if (taskId.isBlank()) return
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_RANDOM_DAILY_TASK_REMINDERS_KEY(taskId, slotIndex)
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      randomDailyTaskRequestCode(taskId, slotIndex),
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

  fun scheduleIntervalNotification(
    context: Context,
    prefs: AppPreferences,
    nowMillis: Long = System.currentTimeMillis(),
  ): Long {
    if (!prefs.intervalNotificationsEnabled) {
      cancelIntervalNotification(context)
      return 0L
    }

    val triggerMillis = computeNextIntervalTriggerMillis(prefs, nowMillis)
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_INTERVAL_REMINDER
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      INTERVAL_REMINDER_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    scheduleAlarmSafe(alarmManager, triggerMillis, pendingIntent)
    return triggerMillis
  }

  fun cancelIntervalNotification(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_INTERVAL_REMINDER
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      INTERVAL_REMINDER_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  fun computeNextIntervalTriggerMillis(
    prefs: AppPreferences,
    nowMillis: Long = System.currentTimeMillis(),
  ): Long {
    val delayMinutes = when (prefs.intervalNotificationMode) {
      IntervalNotificationMode.SPECIFIED ->
        prefs.specifiedIntervalMinutes.coerceIn(
          PreferencesRepository.MIN_INTERVAL_MINUTES,
          PreferencesRepository.MAX_INTERVAL_MINUTES,
        )
      IntervalNotificationMode.RANDOM -> {
        val minM = prefs.randomMinIntervalMinutes.coerceIn(
          PreferencesRepository.MIN_INTERVAL_MINUTES,
          PreferencesRepository.MAX_INTERVAL_MINUTES,
        )
        val maxM = prefs.randomMaxIntervalMinutes.coerceIn(
          minM,
          PreferencesRepository.MAX_INTERVAL_MINUTES,
        )
        if (minM == maxM) minM else Random.nextInt(minM, maxM + 1)
      }
    }

    val candidateMillis = nowMillis + delayMinutes * 60_000L
    if (!prefs.intervalPauseOvernight) return candidateMillis

    val cal = Calendar.getInstance().apply { timeInMillis = candidateMillis }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    if (hour >= 22 || hour < 8) {
      if (hour >= 22) {
        cal.add(Calendar.DAY_OF_YEAR, 1)
      }
      cal.set(Calendar.HOUR_OF_DAY, 8)
      cal.set(Calendar.MINUTE, 0)
      cal.set(Calendar.SECOND, 0)
      cal.set(Calendar.MILLISECOND, 0)
      if (prefs.intervalNotificationMode == IntervalNotificationMode.RANDOM) {
        cal.add(Calendar.MINUTE, Random.nextInt(0, 16))
      }
      return cal.timeInMillis
    }
    return candidateMillis
  }

  private fun computeNextDailyTriggerMillis(
    hour: Int,
    minute: Int,
    deadlineMillis: Long?,
  ): Long? {
    val now = System.currentTimeMillis()
    val calendar = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
      set(Calendar.MINUTE, minute.coerceIn(0, 59))
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (timeInMillis <= now + 5_000L) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }
    val trigger = calendar.timeInMillis
    if (deadlineMillis != null && deadlineMillis > 0L && trigger > deadlineMillis) {
      return null
    }
    return trigger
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

  private fun buildTaskPendingIntent(
    context: Context,
    taskId: String,
    title: String,
    category: String,
    priorityLabel: String,
    deadlineMillis: Long,
    dailyHour: Int,
    dailyMinute: Int,
    isDailyReminder: Boolean,
  ): PendingIntent {
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = if (isDailyReminder) {
        ACTION_DAILY_TASK_REMINDERS_KEY(taskId)
      } else {
        ACTION_TASK_REMINDERS_KEY(taskId)
      }
      putExtra(EXTRA_TASK_ID, taskId)
      putExtra(EXTRA_TASK_TITLE, title)
      putExtra(EXTRA_TASK_CATEGORY, category)
      putExtra(EXTRA_TASK_PRIORITY, priorityLabel)
      putExtra(EXTRA_DEADLINE_MILLIS, deadlineMillis)
      putExtra(EXTRA_DAILY_HOUR, dailyHour)
      putExtra(EXTRA_DAILY_MINUTE, dailyMinute)
      putExtra(EXTRA_IS_DAILY_REMINDER, isDailyReminder)
    }
    val requestCode = if (isDailyReminder) dailyTaskRequestCode(taskId) else taskRequestCode(taskId)
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun computeUpcomingRandomDailyTriggers(
    taskId: String,
    count: Int,
    startHour: Int,
    endHour: Int,
    deadlineMillis: Long?,
    nowMillis: Long,
  ): List<Long> {
    val triggers = mutableListOf<Long>()
    val cal = Calendar.getInstance()
    for (dayOffset in 0..2) {
      cal.timeInMillis = nowMillis
      cal.add(Calendar.DAY_OF_YEAR, dayOffset)
      val dayKey = TimeBlockFormatters.dayKeyForMillis(cal.timeInMillis)
      val slots = TaskMetricsCalculator.computeDailyRandomReminderSlots(
        taskId = taskId,
        dayKey = dayKey,
        count = count,
        startHour = startHour,
        endHour = endHour,
      )
      for (minuteOfDay in slots) {
        val triggerCal = Calendar.getInstance().apply {
          timeInMillis = cal.timeInMillis
          set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
          set(Calendar.MINUTE, minuteOfDay % 60)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
        val triggerMillis = triggerCal.timeInMillis
        if (triggerMillis > nowMillis + 5_000L && (deadlineMillis == null || triggerMillis <= deadlineMillis)) {
          triggers.add(triggerMillis)
        }
      }
    }
    return triggers
  }

  private fun buildRandomDailyTaskPendingIntent(
    context: Context,
    taskId: String,
    title: String,
    category: String,
    priorityLabel: String,
    deadlineMillis: Long,
    count: Int,
    startHour: Int,
    endHour: Int,
    slotIndex: Int,
  ): PendingIntent {
    val intent = Intent(context, TaskNotificationReceiver::class.java).apply {
      action = ACTION_RANDOM_DAILY_TASK_REMINDERS_KEY(taskId, slotIndex)
      putExtra(EXTRA_TASK_ID, taskId)
      putExtra(EXTRA_TASK_TITLE, title)
      putExtra(EXTRA_TASK_CATEGORY, category)
      putExtra(EXTRA_TASK_PRIORITY, priorityLabel)
      putExtra(EXTRA_DEADLINE_MILLIS, deadlineMillis)
      putExtra(EXTRA_IS_RANDOM_DAILY_REMINDER, true)
      putExtra(EXTRA_RANDOM_COUNT, count)
      putExtra(EXTRA_RANDOM_START_HOUR, startHour)
      putExtra(EXTRA_RANDOM_END_HOUR, endHour)
      putExtra(EXTRA_RANDOM_SLOT_INDEX, slotIndex)
    }
    return PendingIntent.getBroadcast(
      context,
      randomDailyTaskRequestCode(taskId, slotIndex),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  fun taskRequestCode(taskId: String): Int =
    (taskId.hashCode() and 0x0FFFFFFF) + 10_000

  fun dailyTaskRequestCode(taskId: String): Int =
    0x40000000 or (taskId.hashCode() and 0x0FFFFFFF)

  fun randomDailyTaskRequestCode(taskId: String, slotIndex: Int): Int =
    0x60000000 or (("$taskId::rand::$slotIndex").hashCode() and 0x0FFFFFFF)

  fun subtaskRequestCode(taskId: String, subtaskId: String): Int =
    0x20000000 or (("$taskId::$subtaskId").hashCode() and 0x0FFFFFFF)

  private fun subtaskScheduleKey(taskId: String, subtaskId: String): String =
    "sub::$taskId::$subtaskId"

  private fun parseSubtaskScheduleKey(key: String): Pair<String, String>? {
    if (!key.startsWith("sub::")) return null
    val rest = key.removePrefix("sub::")
    val sep = rest.indexOf("::")
    if (sep <= 0 || sep + 2 >= rest.length) return null
    return rest.substring(0, sep) to rest.substring(sep + 2)
  }

  private fun ACTION_TASK_REMINDERS_KEY(taskId: String): String =
    "$ACTION_TASK_REMINDER.$taskId"

  private fun ACTION_DAILY_TASK_REMINDERS_KEY(taskId: String): String =
    "$ACTION_DAILY_TASK_REMINDER.$taskId"

  private fun ACTION_RANDOM_DAILY_TASK_REMINDERS_KEY(taskId: String, slotIndex: Int): String =
    "$ACTION_RANDOM_DAILY_TASK_REMINDER.$taskId.$slotIndex"

  private fun ACTION_SUBTASK_REMINDER_KEY(taskId: String, subtaskId: String): String =
    "$ACTION_SUBTASK_REMINDER.$taskId.$subtaskId"
}
