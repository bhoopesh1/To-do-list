package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.firebase.FirestoreProvider
import com.example.data.model.TaskItem
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.GuestTaskLocalDataSource
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_TIMEZONE_CHANGED) {
      return
    }

    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val prefsRepo = PreferencesRepository(context)
        val prefs = prefsRepo.getCurrentPreferences()
        ReminderScheduler.scheduleMorningDigest(
          context = context,
          enabled = prefs.morningDigestEnabled,
          hour = prefs.morningDigestHour,
          minute = prefs.morningDigestMinute,
        )
        if (prefs.intervalNotificationsEnabled) {
          val nextTrigger = ReminderScheduler.scheduleIntervalNotification(context, prefs)
          prefsRepo.setNextIntervalTriggerMillis(nextTrigger)
        } else {
          ReminderScheduler.cancelIntervalNotification(context)
        }

        val uid = Firebase.auth.currentUser?.uid
        val previousIds = prefsRepo.getScheduledTaskIds()
        if (!uid.isNullOrBlank() && prefs.taskRemindersEnabled) {
          val db = FirestoreProvider.getInstance(context)
          val snapshot = db.collection("users")
            .document(uid)
            .collection("tasks")
            .get(Source.CACHE)
            .await()
          val cachedTasks = snapshot.toObjects(
            TaskItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          val scheduled = ReminderScheduler.syncTaskReminders(context, cachedTasks, true, previousIds)
          prefsRepo.setScheduledTaskIds(scheduled)
        } else if (prefs.isGuestMode && prefs.taskRemindersEnabled) {
          val guestTasks = GuestTaskLocalDataSource(context).getAllTasks()
          val scheduled = ReminderScheduler.syncTaskReminders(context, guestTasks, true, previousIds)
          prefsRepo.setScheduledTaskIds(scheduled)
        } else if (!prefs.taskRemindersEnabled && previousIds.isNotEmpty()) {
          ReminderScheduler.cancelAllTaskReminders(context, previousIds)
          prefsRepo.setScheduledTaskIds(emptySet())
        }
      } catch (_: Exception) {
        // Safe fallback: morning digest is already scheduled if prefs succeeded
      } finally {
        pendingResult.finish()
      }
    }
  }
}
