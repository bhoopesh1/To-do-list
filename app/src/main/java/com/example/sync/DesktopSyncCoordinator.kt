package com.example.sync

import android.content.Context
import android.util.Log
import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockItem
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.JournalDataSource
import com.example.data.repository.TaskDataSource
import com.example.data.repository.TimeBlockDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

class DesktopSyncCoordinator(
  appContext: Context,
  sessionKey: String,
  private val preferencesRepository: PreferencesRepository,
  private val taskDataSource: TaskDataSource,
  private val timeBlockDataSource: TimeBlockDataSource,
  private val journalDataSource: JournalDataSource,
  private val tasksFlow: StateFlow<List<TaskItem>>,
  private val blocksFlow: StateFlow<List<TimeBlockItem>>,
  private val journalFlow: StateFlow<List<JournalEntryItem>>,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val syncMutex = Mutex()
  private val tombstoneStore = SyncTombstoneStore.getInstance(appContext, sessionKey)
  private val wifiMonitor = WifiHotspotMonitor(appContext)
  private val client = LanSyncClient()
  private val localMutationFallbacks = ConcurrentHashMap<String, Long>()

  private val _uiState = MutableStateFlow(DesktopSyncUiState())
  val uiState: StateFlow<DesktopSyncUiState> = _uiState.asStateFlow()

  private var debouncedAutoSyncJob: Job? = null
  private var lastKnownSignature: String? = null
  private var suppressNextAutoPush = false
  private var wasWifiConnected = false
  private var started = false

  private val server = LanSyncServer(
    tokenProvider = { _uiState.value.pairingToken },
    onGetSnapshot = { buildOutgoingSnapshot() },
    onSyncExchange = { incoming -> applyRemoteAndBuildMerged(incoming, sourceName = "Windows Desktop") },
  )

  fun start() {
    if (started) return
    started = true
    wifiMonitor.start()

    scope.launch {
      preferencesRepository.ensureDesktopPairingToken()
    }

    scope.launch {
      combine(
        preferencesRepository.preferences,
        wifiMonitor.wifiState,
        wifiMonitor.discoveredPeers,
      ) { prefs, wifi, peers ->
        Triple(prefs, wifi, peers)
      }.collectLatest { (prefs, wifi, peers) ->
        reconcileServerAndState(prefs, wifi, peers)
      }
    }

    scope.launch {
      combine(tasksFlow, blocksFlow, journalFlow) { tasks, blocks, journal ->
        val now = System.currentTimeMillis()
        tasks.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) }
        blocks.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) }
        journal.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) }
        "${tasks.hashCode()}_${blocks.hashCode()}_${journal.hashCode()}"
      }.collectLatest { signature ->
        val prev = lastKnownSignature
        lastKnownSignature = signature
        if (prev != null && prev != signature) {
          if (suppressNextAutoPush) {
            suppressNextAutoPush = false
          } else {
            scheduleAutoSyncIfConfigured(quiet = true)
          }
        }
      }
    }
  }

  fun stop() {
    if (!started) return
    started = false
    debouncedAutoSyncJob?.cancel()
    server.stop()
    wifiMonitor.stop()
    scope.cancel()
  }

  private fun reconcileServerAndState(
    prefs: AppPreferences,
    wifi: WifiHotspotState,
    peers: List<DiscoveredDesktopPeer>,
  ) {
    val shouldRunServer = prefs.desktopSyncEnabled && wifi.isWifiConnected
    if (shouldRunServer) {
      if (!server.isRunning || server.listeningPort != prefs.desktopSyncPort) {
        server.start(scope, prefs.desktopSyncPort)
        if (server.isRunning) {
          wifiMonitor.startMdns(server.listeningPort)
        }
      }
    } else {
      if (server.isRunning) {
        server.stop()
        wifiMonitor.stopMdns()
      }
    }

    _uiState.value = _uiState.value.copy(
      isEnabled = prefs.desktopSyncEnabled,
      autoHotspotSync = prefs.desktopAutoHotspotSync,
      serverRunning = server.isRunning,
      serverPort = prefs.desktopSyncPort,
      pairingToken = prefs.desktopPairingToken,
      peerUrl = prefs.desktopPeerUrl,
      wifiState = wifi,
      discoveredPeers = peers,
      lastSyncAtMillis = prefs.lastDesktopSyncAtMillis,
      lastSyncSummary = prefs.lastDesktopSyncSummary,
    )

    val justConnectedWifi = !wasWifiConnected && wifi.isWifiConnected
    wasWifiConnected = wifi.isWifiConnected
    if (justConnectedWifi && prefs.desktopSyncEnabled && prefs.desktopAutoHotspotSync) {
      scheduleAutoSyncIfConfigured(quiet = true, delayMs = 700L)
    }
  }

  private fun scheduleAutoSyncIfConfigured(quiet: Boolean, delayMs: Long = 1_000L) {
    val current = _uiState.value
    if (!current.isEnabled || !current.autoHotspotSync || !current.wifiState.isWifiConnected) return
    if (current.effectiveTargetPeerUrl.isBlank()) return

    debouncedAutoSyncJob?.cancel()
    debouncedAutoSyncJob = scope.launch {
      delay(delayMs)
      syncWithDesktopNow(quiet = quiet)
    }
  }

  fun refreshWifiStatus() {
    wifiMonitor.refreshWifiStateNow()
  }

  fun syncWithDesktopNow(
    overridePeerUrl: String? = null,
    quiet: Boolean = false,
  ) {
    scope.launch {
      val state = _uiState.value
      val targetUrl = overridePeerUrl?.trim()?.takeIf { it.isNotEmpty() }
        ?: state.effectiveTargetPeerUrl

      if (!state.wifiState.isWifiConnected) {
        if (!quiet) {
          _uiState.value = _uiState.value.copy(
            lastError = "Connect mobile Wi-Fi to your Windows Hotspot or local Wi-Fi first.",
          )
        }
        return@launch
      }

      if (targetUrl.isEmpty()) {
        if (!quiet) {
          _uiState.value = _uiState.value.copy(
            lastError = "Enter your Windows PC address or connect from the Windows app using the phone address above.",
          )
        }
        return@launch
      }

      val token = preferencesRepository.ensureDesktopPairingToken()
      _uiState.value = _uiState.value.copy(isSyncing = true, lastError = null)

      try {
        val outgoing = buildOutgoingSnapshot()
        val remoteResult = client.exchangeSync(
          rawPeerUrl = targetUrl,
          pairingToken = token,
          outgoingPayload = outgoing,
        )
        remoteResult.onSuccess { remotePayload ->
          applyRemoteAndBuildMerged(remotePayload, sourceName = "Windows Desktop")
        }.onFailure { err ->
          if (!quiet) {
            _uiState.value = _uiState.value.copy(
              lastError = err.localizedMessage ?: "Could not reach desktop app at $targetUrl.",
            )
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (!quiet) {
          _uiState.value = _uiState.value.copy(
            lastError = e.localizedMessage ?: "Desktop sync failed.",
          )
        }
      } finally {
        _uiState.value = _uiState.value.copy(isSyncing = false)
      }
    }
  }

  private suspend fun buildOutgoingSnapshot(): SyncPayloadDto {
    val tombstones = tombstoneStore.getSnapshot()
    return SyncPayloadDto(
      protocolVersion = SyncPayloadDto.PROTOCOL_VERSION,
      clientDevice = "CadenceAndroid",
      timestampMillis = System.currentTimeMillis(),
      tasks = tasksFlow.value,
      timeBlocks = blocksFlow.value,
      journalEntries = journalFlow.value,
      deletedTaskIds = tombstones.deletedTasks,
      deletedBlockIds = tombstones.deletedBlocks,
      deletedJournalIds = tombstones.deletedJournalEntries,
      appliedChanges = 0,
    )
  }

  private suspend fun applyRemoteAndBuildMerged(
    incoming: SyncPayloadDto,
    sourceName: String,
  ): SyncPayloadDto = syncMutex.withLock {
    val localTasks = tasksFlow.value
    val localBlocks = blocksFlow.value
    val localJournal = journalFlow.value
    val localTombstones = tombstoneStore.getSnapshot()

    val plan = SyncMergeEngine.computeMergePlan(
      localTasks = localTasks,
      localBlocks = localBlocks,
      localJournalEntries = localJournal,
      localTombstones = localTombstones,
      remotePayload = incoming,
      localTimestampFallbacks = localMutationFallbacks,
    )

    if (plan.localMutationCount > 0) {
      suppressNextAutoPush = true
    }

    plan.tasks.upsertsFromRemote.forEach { target ->
      taskDataSource.upsertTaskFromSync(target.item, target.existsLocally)
        .onFailure { Log.w(TAG, "Failed applying synced task ${target.item.id}", it) }
    }
    plan.tasks.deletesLocally.forEach { id ->
      taskDataSource.deleteTask(id)
        .onFailure { Log.w(TAG, "Failed deleting synced task $id", it) }
    }

    plan.blocks.upsertsFromRemote.forEach { target ->
      timeBlockDataSource.upsertTimeBlockFromSync(target.item, target.existsLocally)
        .onFailure { Log.w(TAG, "Failed applying synced block ${target.item.id}", it) }
    }
    plan.blocks.deletesLocally.forEach { id ->
      timeBlockDataSource.deleteTimeBlock(id)
        .onFailure { Log.w(TAG, "Failed deleting synced block $id", it) }
    }

    plan.journalEntries.upsertsFromRemote.forEach { target ->
      journalDataSource.upsertJournalEntryFromSync(target.item, target.existsLocally)
        .onFailure { Log.w(TAG, "Failed applying synced journal ${target.item.id}", it) }
    }
    plan.journalEntries.deletesLocally.forEach { id ->
      journalDataSource.deleteJournalEntry(id)
        .onFailure { Log.w(TAG, "Failed deleting synced journal $id", it) }
    }

    tombstoneStore.replaceMerged(
      deletedTasks = plan.tasks.mergedTombstones,
      deletedBlocks = plan.blocks.mergedTombstones,
      deletedJournalEntries = plan.journalEntries.mergedTombstones,
    )

    val now = System.currentTimeMillis()
    val summary = "${plan.tasks.mergedItems.size} tasks · ${plan.blocks.mergedItems.size} blocks · ${plan.journalEntries.mergedItems.size} journal ($sourceName)"
    preferencesRepository.recordDesktopSyncSuccess(now, summary)

    _uiState.value = _uiState.value.copy(
      lastSyncAtMillis = now,
      lastSyncSummary = summary,
      lastError = null,
    )

    SyncPayloadDto(
      protocolVersion = SyncPayloadDto.PROTOCOL_VERSION,
      clientDevice = "CadenceAndroid",
      timestampMillis = now,
      tasks = plan.tasks.mergedItems,
      timeBlocks = plan.blocks.mergedItems,
      journalEntries = plan.journalEntries.mergedItems,
      deletedTaskIds = plan.tasks.mergedTombstones,
      deletedBlockIds = plan.blocks.mergedTombstones,
      deletedJournalIds = plan.journalEntries.mergedTombstones,
      appliedChanges = plan.localMutationCount,
    )
  }

  private companion object {
    const val TAG = "DesktopSyncCoordinator"
  }
}
