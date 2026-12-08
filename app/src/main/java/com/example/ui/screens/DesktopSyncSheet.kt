package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LaptopWindows
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sync.DesktopSyncUiState
import com.example.sync.SyncProtocolCodec
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopSyncSheet(
  syncState: DesktopSyncUiState,
  onToggleEnabled: (Boolean) -> Unit,
  onToggleAutoHotspotSync: (Boolean) -> Unit,
  onSavePeerUrl: (String) -> Unit,
  onSavePort: (Int) -> Unit,
  onRegenerateToken: () -> Unit,
  onRefreshNetwork: () -> Unit,
  onSyncNow: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var peerUrlDraft by remember(syncState.peerUrl) { mutableStateOf(syncState.peerUrl) }
  var portDraft by remember(syncState.serverPort) { mutableStateOf(syncState.serverPort.toString()) }
  var validationError by remember { mutableStateOf<String?>(null) }
  var copiedHint by remember { mutableStateOf<String?>(null) }
  var showApiGuide by remember { mutableStateOf(false) }

  fun copyToClipboard(label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    copiedHint = "$label copied"
  }

  val lastSyncLabel = remember(syncState.lastSyncAtMillis, syncState.lastSyncSummary) {
    if (syncState.lastSyncAtMillis > 0L) {
      val relative = DateUtils.getRelativeTimeSpanString(
        syncState.lastSyncAtMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
      )
      if (syncState.lastSyncSummary.isNotBlank()) {
        "Synced $relative · ${syncState.lastSyncSummary}"
      } else {
        "Synced $relative"
      }
    } else {
      "Ready to sync Tasks, Subtasks, Blocks & Journal over Wi-Fi hotspot"
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
    ) {
      // Title Row
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Windows Hotspot Sync",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Direct local sync with your Windows 11 app over Mobile Hotspot",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onRefreshNetwork,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("desktop_sync_refresh_wifi"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = "Refresh Wi-Fi status",
          )
        }
      }

      // Live Wi-Fi / Hotspot Status Card
      val (statusBg, statusFg, statusTitle, statusSubtitle) = when {
        syncState.wifiState.isWindowsHotspot -> Quad(
          MaterialTheme.colorScheme.secondaryContainer,
          MaterialTheme.colorScheme.onSecondaryContainer,
          "Windows Mobile Hotspot connected",
          "Phone: ${syncState.wifiState.androidIpAddress ?: "Connected"} · PC Host: ${syncState.wifiState.gatewayIpAddress ?: "192.168.137.1"}",
        )
        syncState.wifiState.isWifiConnected -> Quad(
          MaterialTheme.colorScheme.primaryContainer,
          MaterialTheme.colorScheme.onPrimaryContainer,
          "Wi-Fi network connected",
          "Phone IP: ${syncState.wifiState.androidIpAddress ?: "Active"}${syncState.wifiState.gatewayIpAddress?.let { " · Gateway: $it" }.orEmpty()}",
        )
        else -> Quad(
          MaterialTheme.colorScheme.surfaceVariant,
          MaterialTheme.colorScheme.onSurfaceVariant,
          "Waiting for Wi-Fi / Windows Hotspot",
          "Turn on Mobile Hotspot on Windows 11 and connect this phone's Wi-Fi",
        )
      }

      Surface(
        color = statusBg,
        contentColor = statusFg,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = if (syncState.wifiState.isWifiConnected) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = statusTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = statusSubtitle,
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = lastSyncLabel,
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }

      if (copiedHint != null) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = copiedHint.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      val activeError = validationError ?: syncState.lastError
      if (activeError != null) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = activeError,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      // Main Sync Switches
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.LaptopWindows,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Allow desktop sync", style = MaterialTheme.typography.titleSmall)
              Text(
                text = if (syncState.serverRunning) {
                  "Listening on port ${syncState.serverPort} · mDNS active"
                } else {
                  "Expose sync endpoint while on Wi-Fi"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = syncState.isEnabled,
              onCheckedChange = onToggleEnabled,
              modifier = Modifier.testTag("desktop_sync_enabled_switch"),
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Sync,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Auto-sync on hotspot & edits", style = MaterialTheme.typography.titleSmall)
              Text(
                text = "Automatically sync when Wi-Fi connects or items change",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = syncState.autoHotspotSync,
              enabled = syncState.isEnabled,
              onCheckedChange = onToggleAutoHotspotSync,
              modifier = Modifier.testTag("desktop_auto_hotspot_switch"),
            )
          }
        }
      }

      // Phone Server Address & Pairing Key (for Windows app to connect directly to phone)
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Text(
            text = "Connect from your Windows 11 app",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Phone sync URL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = syncState.androidServerUrl ?: "Connect Wi-Fi (port ${syncState.serverPort})",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              enabled = syncState.androidServerUrl != null,
              onClick = {
                syncState.androidServerUrl?.let { copyToClipboard("Phone sync URL", it) }
              },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("desktop_copy_phone_url"),
            ) {
              Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Copy phone sync URL",
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = "Pairing key (Bearer token)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = syncState.pairingToken.ifBlank { "Generating..." },
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                  ),
                  color = MaterialTheme.colorScheme.onBackground,
                )
              }
            }
            IconButton(
              enabled = syncState.pairingToken.isNotBlank(),
              onClick = { copyToClipboard("Pairing key", syncState.pairingToken) },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("desktop_copy_token"),
            ) {
              Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Copy pairing key",
              )
            }
            TextButton(
              onClick = onRegenerateToken,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("desktop_regenerate_token"),
            ) {
              Text("Rotate")
            }
          }

          // Optional port override
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = portDraft,
              onValueChange = { input ->
                val digits = input.filter { it.isDigit() }.take(5)
                portDraft = digits
              },
              label = { Text("Port") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier
                .width(120.dp)
                .testTag("desktop_port_input"),
            )
            OutlinedButton(
              onClick = {
                val parsed = portDraft.toIntOrNull()
                if (parsed == null || parsed !in 1024..65535) {
                  validationError = "Port must be between 1024 and 65535."
                } else {
                  validationError = null
                  onSavePort(parsed)
                }
              },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("Set port")
            }
          }
        }
      }

      // Optional Windows PC Host Target (for Android-initiated / auto push-pull sync)
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Router,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Windows PC Server Address (for push/auto-sync)",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }

          if (syncState.suggestedHotspotHostUrl != null || syncState.discoveredPeers.isNotEmpty()) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            ) {
              syncState.suggestedHotspotHostUrl?.let { hostUrl ->
                FilterChip(
                  selected = peerUrlDraft.trim() == hostUrl,
                  onClick = {
                    peerUrlDraft = hostUrl
                    validationError = null
                    onSavePeerUrl(hostUrl)
                  },
                  label = {
                    Text(
                      if (syncState.wifiState.isWindowsHotspot) "Windows Hotspot ($hostUrl)"
                      else "Gateway ($hostUrl)",
                    )
                  },
                )
              }
              syncState.discoveredPeers.forEach { peer ->
                FilterChip(
                  selected = peerUrlDraft.trim() == peer.baseUrl,
                  onClick = {
                    peerUrlDraft = peer.baseUrl
                    validationError = null
                    onSavePeerUrl(peer.baseUrl)
                  },
                  label = { Text("${peer.serviceName} (${peer.host})") },
                )
              }
            }
          }

          OutlinedTextField(
            value = peerUrlDraft,
            onValueChange = {
              peerUrlDraft = it
              validationError = null
            },
            label = { Text("Windows PC URL") },
            placeholder = { Text("http://192.168.137.1:${syncState.serverPort}") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("desktop_peer_url_input"),
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedButton(
              onClick = {
                val trimmed = peerUrlDraft.trim()
                if (trimmed.isEmpty()) {
                  validationError = null
                  onSavePeerUrl("")
                } else {
                  SyncProtocolCodec.validateLocalPeerUrl(trimmed)
                    .onSuccess { validated ->
                      validationError = null
                      peerUrlDraft = validated.baseUrl
                      onSavePeerUrl(validated.baseUrl)
                    }
                    .onFailure { err ->
                      validationError = err.localizedMessage
                    }
                }
              },
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("desktop_save_peer_button"),
            ) {
              Text("Save host")
            }

            Button(
              enabled = syncState.isEnabled && !syncState.isSyncing,
              onClick = {
                val trimmed = peerUrlDraft.trim()
                if (trimmed.isNotEmpty()) {
                  val check = SyncProtocolCodec.validateLocalPeerUrl(trimmed)
                  if (check.isFailure) {
                    validationError = check.exceptionOrNull()?.localizedMessage
                    return@Button
                  }
                  val normalized = check.getOrThrow().baseUrl
                  peerUrlDraft = normalized
                  onSavePeerUrl(normalized)
                  onSyncNow(normalized)
                } else {
                  onSyncNow(null)
                }
              },
              modifier = Modifier
                .weight(1.2f)
                .heightIn(min = 48.dp)
                .testTag("desktop_sync_now_button"),
            ) {
              if (syncState.isSyncing) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Syncing...")
              } else {
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sync now")
              }
            }
          }
        }
      }

      // Desktop Companion API Integration Spec Helper
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Windows 11 App API Spec", style = MaterialTheme.typography.titleSmall)
              Text(
                text = "Endpoints & JSON format for your desktop companion app",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = { showApiGuide = !showApiGuide },
              modifier = Modifier.testTag("desktop_toggle_api_guide"),
            ) {
              Text(if (showApiGuide) "Hide" else "View")
            }
          }

          AnimatedVisibility(visible = showApiGuide) {
            val specText = remember(
              syncState.androidServerUrl,
              syncState.suggestedHotspotHostUrl,
              syncState.pairingToken,
              syncState.serverPort,
            ) {
              SyncProtocolCodec.buildDesktopIntegrationSpec(
                phoneUrl = syncState.androidServerUrl,
                hotspotHostUrl = syncState.suggestedHotspotHostUrl,
                pairingToken = syncState.pairingToken,
                port = syncState.serverPort,
              )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Spacer(modifier = Modifier.height(4.dp))
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = specText,
                  style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(12.dp),
                )
              }
              OutlinedButton(
                onClick = { copyToClipboard("Cadence Desktop API Spec", specText) },
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("desktop_copy_api_spec"),
              ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy API Spec & JSON Schema")
              }
            }
          }
        }
      }
    }
  }
}

private data class Quad<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)
