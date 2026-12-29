package com.example.sync

import androidx.compose.runtime.Immutable
import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.LedgerEntryItem
import com.example.data.model.MotivationItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockItem

@Immutable
data class DiscoveredDesktopPeer(
  val serviceName: String,
  val host: String,
  val port: Int,
) {
  val baseUrl: String
    get() = "http://$host:$port"
}

@Immutable
data class WifiHotspotState(
  val isWifiConnected: Boolean = false,
  val androidIpAddress: String? = null,
  val gatewayIpAddress: String? = null,
  val isWindowsHotspot: Boolean = false,
)

enum class DiagnosticStepStatus {
  PENDING,
  RUNNING,
  PASS,
  WARN,
  FAIL,
}

@Immutable
data class SyncDiagnosticStep(
  val id: String,
  val title: String,
  val status: DiagnosticStepStatus,
  val detail: String = "",
  val fixHint: String? = null,
)

enum class SyncActivityDirection {
  INCOMING,
  OUTGOING,
}

@Immutable
data class SyncActivityEntry(
  val timestampMillis: Long = System.currentTimeMillis(),
  val direction: SyncActivityDirection,
  val endpoint: String,
  val peerAddress: String,
  val statusCode: Int? = null,
  val summary: String,
  val isSuccess: Boolean,
)

@Immutable
data class DetectedDesktopHostInfo(
  val baseUrl: String,
  val pairingToken: String? = null,
  val requireMasterEachTime: Boolean? = null,
  val pendingReviewCount: Int = 0,
  val pendingReviewPeerLabel: String? = null,
  val lastCheckedMillis: Long = System.currentTimeMillis(),
)

@Immutable
data class DesktopSyncUiState(
  val isEnabled: Boolean = true,
  val autoHotspotSync: Boolean = true,
  val serverRunning: Boolean = false,
  val serverPort: Int = 8765,
  val serverBindError: String? = null,
  val pairingToken: String = "",
  val peerUrl: String = "",
  val wifiState: WifiHotspotState = WifiHotspotState(),
  val discoveredPeers: List<DiscoveredDesktopPeer> = emptyList(),
  val detectedDesktopHost: DetectedDesktopHostInfo? = null,
  val isSyncing: Boolean = false,
  val isRunningDiagnostics: Boolean = false,
  val lastDiagnosticAtMillis: Long = 0L,
  val diagnosticSteps: List<SyncDiagnosticStep> = emptyList(),
  val activityLog: List<SyncActivityEntry> = emptyList(),
  val lastSyncAtMillis: Long = 0L,
  val lastSyncSummary: String = "",
  val lastError: String? = null,
) {
  val androidServerUrl: String?
    get() = wifiState.androidIpAddress?.let { "http://$it:$serverPort" }

  val suggestedHotspotHostUrl: String?
    get() = wifiState.gatewayIpAddress?.takeIf { wifiState.isWifiConnected }?.let { "http://$it:$serverPort" }

  val effectiveTargetPeerUrl: String
    get() = when {
      peerUrl.isNotBlank() -> peerUrl.trim()
      discoveredPeers.isNotEmpty() -> discoveredPeers.first().baseUrl
      detectedDesktopHost != null -> detectedDesktopHost.baseUrl
      autoHotspotSync && wifiState.isWindowsHotspot && wifiState.gatewayIpAddress != null ->
        "http://${wifiState.gatewayIpAddress}:$serverPort"
      else -> ""
    }
}

data class SyncPayloadDto(
  val protocolVersion: Int = PROTOCOL_VERSION,
  val clientDevice: String = "",
  val timestampMillis: Long = System.currentTimeMillis(),
  val tasks: List<TaskItem> = emptyList(),
  val timeBlocks: List<TimeBlockItem> = emptyList(),
  val journalEntries: List<JournalEntryItem> = emptyList(),
  val aims: List<AimItem> = emptyList(),
  val ledgerEntries: List<LedgerEntryItem> = emptyList(),
  val motivations: List<MotivationItem> = emptyList(),
  val deletedTaskIds: Map<String, Long> = emptyMap(),
  val deletedBlockIds: Map<String, Long> = emptyMap(),
  val deletedJournalIds: Map<String, Long> = emptyMap(),
  val deletedAimIds: Map<String, Long> = emptyMap(),
  val deletedLedgerIds: Map<String, Long> = emptyMap(),
  val deletedMotivationIds: Map<String, Long> = emptyMap(),
  val appliedChanges: Int = 0,
) {
  companion object {
    const val PROTOCOL_VERSION = 1
  }
}
