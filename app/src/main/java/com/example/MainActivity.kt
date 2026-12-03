package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.model.AppDestination
import com.example.notifications.NotificationHelper
import com.example.ui.CadenceApp

class MainActivity : ComponentActivity() {
  private var deepLinkDestination by mutableStateOf<AppDestination?>(null)
  private var deepLinkTaskId by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    NotificationHelper.ensureChannels(this)
    consumeIntent(intent)

    setContent {
      CadenceApp(
        deepLinkDestination = deepLinkDestination,
        deepLinkTaskId = deepLinkTaskId,
        onDeepLinkConsumed = {
          deepLinkDestination = null
          deepLinkTaskId = null
        },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeIntent(intent)
  }

  private fun consumeIntent(intent: Intent?) {
    if (intent == null) return
    val destExtra = intent.getStringExtra(NotificationHelper.EXTRA_DESTINATION)
    val taskIdExtra = intent.getStringExtra(NotificationHelper.EXTRA_TASK_ID)
    if (destExtra != null) {
      deepLinkDestination = AppDestination.entries.firstOrNull { it.name == destExtra }
      deepLinkTaskId = taskIdExtra
    }
  }
}
