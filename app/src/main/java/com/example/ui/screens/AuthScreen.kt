package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.data.model.ThemeMode
import com.example.ui.components.QuickThemeIconButton

@Composable
fun AuthScreen(
  themeMode: ThemeMode,
  onCycleTheme: () -> Unit,
  onAuthSuccess: () -> Unit,
  onContinueAsGuest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val backgroundBrush = Brush.verticalGradient(
    colors = listOf(
      MaterialTheme.colorScheme.background,
      MaterialTheme.colorScheme.surface,
    ),
  )

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(backgroundBrush)
      .safeDrawingPadding(),
  ) {
    val isWide = maxWidth >= 720.dp

    if (isWide) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 40.dp, vertical = 24.dp),
      ) {
        Box(modifier = Modifier.weight(1f)) {
          Image(
            painter = painterResource(id = R.drawable.img_welcome_editorial),
            contentDescription = "Serene morning planner workspace illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(340.dp)
              .clip(MaterialTheme.shapes.extraLarge)
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge),
          )
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .widthIn(max = 460.dp)
            .verticalScroll(rememberScrollState()),
        ) {
          AuthCopyAndActions(
            themeMode = themeMode,
            onCycleTheme = onCycleTheme,
            errorMessage = errorMessage,
            onAuthSuccess = {
              errorMessage = null
              onAuthSuccess()
            },
            onAuthError = { errorMessage = it },
            onContinueAsGuest = onContinueAsGuest,
          )
        }
      }
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 16.dp),
      ) {
        Column(modifier = Modifier.widthIn(max = 480.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
          ) {
            QuickThemeIconButton(themeMode = themeMode, onCycleTheme = onCycleTheme)
          }

          Image(
            painter = painterResource(id = R.drawable.img_welcome_editorial),
            contentDescription = "Serene morning planner workspace illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(210.dp)
              .clip(MaterialTheme.shapes.extraLarge)
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge),
          )

          Spacer(modifier = Modifier.height(24.dp))

          AuthCopyAndActions(
            themeMode = themeMode,
            onCycleTheme = onCycleTheme,
            showTopThemeButton = false,
            errorMessage = errorMessage,
            onAuthSuccess = {
              errorMessage = null
              onAuthSuccess()
            },
            onAuthError = { errorMessage = it },
            onContinueAsGuest = onContinueAsGuest,
          )
        }
      }
    }
  }
}

@Composable
private fun AuthCopyAndActions(
  themeMode: ThemeMode,
  onCycleTheme: () -> Unit,
  showTopThemeButton: Boolean = true,
  errorMessage: String?,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  onContinueAsGuest: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      shape = MaterialTheme.shapes.small,
    ) {
      Text(
        text = "DAILY PLANNER",
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      )
    }
    if (showTopThemeButton) {
      QuickThemeIconButton(themeMode = themeMode, onCycleTheme = onCycleTheme)
    }
  }

  Spacer(modifier = Modifier.height(14.dp))

  Text(
    text = "Cadence",
    style = MaterialTheme.typography.displaySmall,
    color = MaterialTheme.colorScheme.onBackground,
  )
  Spacer(modifier = Modifier.height(8.dp))
  Text(
    text = "Crisp daily focus for your tasks, multi-range calendar timelines, priorities, and morning digests—cached offline and synced everywhere.",
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  Spacer(modifier = Modifier.height(22.dp))

  FeatureHighlightRow(
    icon = Icons.Outlined.Flag,
    title = "Priority tiers & category tags",
    subtitle = "Separate High, Medium, and Low focus with due times.",
  )
  Spacer(modifier = Modifier.height(12.dp))
  FeatureHighlightRow(
    icon = Icons.Outlined.NotificationsActive,
    title = "Due reminders & morning digest",
    subtitle = "Timely local alerts and a peaceful daily summary.",
  )
  Spacer(modifier = Modifier.height(12.dp))
  FeatureHighlightRow(
    icon = Icons.Outlined.CloudSync,
    title = "Offline-first cross-platform sync",
    subtitle = "Works without internet and reconciles automatically.",
  )

  Spacer(modifier = Modifier.height(26.dp))

  if (errorMessage != null) {
    Surface(
      color = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp),
    ) {
      Text(
        text = errorMessage,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(14.dp),
      )
    }
  }

  GoogleSignInButton(
    onAuthSuccess = onAuthSuccess,
    onAuthError = onAuthError,
  )

  Spacer(modifier = Modifier.height(10.dp))

  OutlinedButton(
    onClick = onContinueAsGuest,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 52.dp)
      .testTag("guest_sign_in_button"),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Icon(
      imageVector = Icons.Outlined.PersonOutline,
      contentDescription = null,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = "Continue as Guest",
      style = MaterialTheme.typography.labelLarge,
      maxLines = 1,
    )
  }

  Spacer(modifier = Modifier.height(8.dp))

  Text(
    text = "Guest tasks stay saved locally on this device. You can link Google later in Settings to sync across devices.",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun FeatureHighlightRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
) {
  Row(verticalAlignment = Alignment.Top) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant,
      shape = MaterialTheme.shapes.small,
      modifier = Modifier.size(38.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
