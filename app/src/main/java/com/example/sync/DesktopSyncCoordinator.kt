package com.example.sync

import android.content.Context
import android.util.Log
import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.LedgerEntryItem
import com.example.data.model.MotivationItem
import com.example.data.model.TaskItem
import com.example.data.model.TimeBlockItem
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.AimDataSource
import com.example.data.repository.JournalDataSource
import com.example.data.repository.LedgerDataSource
import com.example.data.repository.MotivationDataSource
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
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import javax.net.SocketFactory

class DesktopSyncCoordinator(
  appContext: Context,
  sessionKey: String,
  private val preferencesRepository: PreferencesRepository,
  private val taskDataSource: TaskDataSource,
  private val timeBlockDataSource: TimeBlockDataSource,
  private val journalDataSource: JournalDataSource,
  private val aimDataSource: AimDataSource,
  private val ledgerDataSource: LedgerDataSource,
  private val tasksFlow: StateFlow<List<TaskItem>>,
  private val blocksFlow: StateFlow<List<TimeBlockItem>>,
  private val journalFlow: StateFlow<List<JournalEntryItem>>,
  private val aimsFlow: StateFlow<List<AimItem>>,
  private val ledgerFlow: StateFlow<List<LedgerEntryItem>>,
  private val motivationDataSource: MotivationDataSource? = null,
  private val motivationsFlow: StateFlow<List<MotivationItem>>? = null,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val syncMutex = Mutex()
  private val activityLock = Any()
  private val activityDeque = ArrayDeque<SyncActivityEntry>(MAX_ACTIVITY_LOG)
  private val tombstoneStore = SyncTombstoneStore.getInstance(appContext, sessionKey)
  private val wifiMonitor = WifiHotspotMonitor(appContext)
  private val client = LanSyncClient()
  private val localMutationFallbacks = ConcurrentHashMap<String, Long>()

  private val _uiState = MutableStateFlow(DesktopSyncUiState())
  val uiState: StateFlow<DesktopSyncUiState> = _uiState.asStateFlow()

  private val httpDiscoveredPeers = MutableStateFlow<List<DiscoveredDesktopPeer>>(emptyList())
  @Volatile private var lastIncomingPeerIp: String? = null
  private var discoveryJob: Job? = null
  private var debouncedAutoSyncJob: Job? = null
  private var lastKnownSignature: String? = null
  private var suppressNextAutoPush = false
  private var wasWifiConnected = false
  private var started = false

  private val server = LanSyncServer(
    tokenProvider = { _uiState.value.pairingToken },
    onGetSnapshot = { buildOutgoingSnapshot() },
    onSyncExchange = { incoming -> applyRemoteAndBuildMerged(incoming, sourceName = "Windows Desktop") },
    onActivityEvent = ::recordActivityEvent,
    onPeerSeen = ::handleIncomingPeerSeen,
    localFallbacksProvider = { localMutationFallbacks.toMap() },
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
        httpDiscoveredPeers,
      ) { prefs, wifi, nsdPeers, httpPeers ->
        val mergedPeers = (httpPeers + nsdPeers).distinctBy { it.baseUrl }
        Triple(prefs, wifi, mergedPeers)
      }.collectLatest { (prefs, wifi, peers) ->
        reconcileServerAndState(prefs, wifi, peers)
      }
    }

    scope.launch {
      combine(tasksFlow, blocksFlow, journalFlow, aimsFlow, ledgerFlow) { tasks, blocks, journal, aims, ledger ->
        val now = System.currentTimeMillis()
        tasks.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) else localMutationFallbacks.remove(it.id) }
        blocks.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) else localMutationFallbacks.remove(it.id) }
        journal.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) else localMutationFallbacks.remove(it.id) }
        aims.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) else localMutationFallbacks.remove(it.id) }
        ledger.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) else localMutationFallbacks.remove(it.id) }
        "${tasks.hashCode()}_${blocks.hashCode()}_${journal.hashCode()}_${aims.hashCode()}_${ledger.hashCode()}"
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

    motivationsFlow?.let { mFlow ->
      scope.launch {
        var prevHash: Int? = null
        mFlow.collectLatest { items ->
          val now = System.currentTimeMillis()
          items.forEach { if (it.updatedAt == null) localMutationFallbacks.putIfAbsent(it.id, now) else localMutationFallbacks.remove(it.id) }
          val h = items.hashCode()
          if (prevHash != null && prevHash != h) {
            if (suppressNextAutoPush) suppressNextAutoPush = false else scheduleAutoSyncIfConfigured(quiet = true)
          }
          prevHash = h
        }
      }
    }
  }

  fun stop() {
    if (!started) return
    started = false
    discoveryJob?.cancel()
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
      httpDiscoveredPeers.value = emptyList()
    }

    _uiState.value = _uiState.value.copy(
      isEnabled = prefs.desktopSyncEnabled,
      autoHotspotSync = prefs.desktopAutoHotspotSync,
      serverRunning = server.isRunning,
      serverPort = prefs.desktopSyncPort,
      serverBindError = server.lastBindError,
      pairingToken = prefs.desktopPairingToken,
      peerUrl = prefs.desktopPeerUrl,
      wifiState = wifi,
      discoveredPeers = peers,
      detectedDesktopHost = if (wifi.isWifiConnected) _uiState.value.detectedDesktopHost else null,
      lastSyncAtMillis = prefs.lastDesktopSyncAtMillis,
      lastSyncSummary = prefs.lastDesktopSyncSummary,
    )

    val justConnectedWifi = !wasWifiConnected && wifi.isWifiConnected
    wasWifiConnected = wifi.isWifiConnected
    if (justConnectedWifi) {
      discoverDesktopHostsNow()
      if (prefs.desktopSyncEnabled && prefs.desktopAutoHotspotSync) {
        scheduleAutoSyncIfConfigured(quiet = true, delayMs = 700L)
      }
    }
  }

  private fun handleIncomingPeerSeen(peerIp: String) {
    val changed = lastIncomingPeerIp != peerIp
    lastIncomingPeerIp = peerIp
    if (changed || _uiState.value.detectedDesktopHost == null) {
      discoverDesktopHostsNow()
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
    discoverDesktopHostsNow()
  }

  suspend fun recordDeletedTasks(taskIds: List<String>) {
    tombstoneStore.recordTaskDeletionsBatch(taskIds)
  }

  fun discoverDesktopHostsNow() {
    if (!started) return
    discoveryJob?.cancel()
    discoveryJob = scope.launch {
      delay(60L)
      val state = _uiState.value
      val wifi = state.wifiState
      if (!wifi.isWifiConnected) {
        httpDiscoveredPeers.value = emptyList()
        _uiState.value = _uiState.value.copy(detectedDesktopHost = null)
        return@launch
      }

      val socketFactory = wifiMonitor.currentWifiNetwork()?.socketFactory
      val phoneIp = wifi.androidIpAddress
      val candidates = linkedSetOf<String>()
      state.peerUrl.trim().takeIf { it.isNotEmpty() }?.let { candidates += it }
      lastIncomingPeerIp?.takeIf { it != phoneIp }?.let { ip ->
        candidates += "http://$ip:${state.serverPort}"
        candidates += "http://$ip:8765"
        candidates += "http://$ip:3000"
      }
      wifi.gatewayIpAddress?.takeIf { it != phoneIp }?.let { gw ->
        candidates += "http://$gw:${state.serverPort}"
        candidates += "http://$gw:8765"
        candidates += "http://$gw:3000"
      }
      if (wifi.isWindowsHotspot && phoneIp != "192.168.137.1") {
        candidates += "http://192.168.137.1:8765"
        candidates += "http://192.168.137.1:3000"
      }

      val foundPeers = mutableListOf<DiscoveredDesktopPeer>()
      var statusHostInfo: DetectedDesktopHostInfo? = null

      for (candidateUrl in candidates) {
        val parsed = SyncProtocolCodec.validateLocalPeerUrl(candidateUrl).getOrNull() ?: continue
        if (parsed.host == phoneIp) continue

        val health = client.checkHealth(
          rawPeerUrl = parsed.baseUrl,
          pairingToken = null,
          socketFactory = socketFactory,
          connectTimeoutMs = 850,
        ).getOrNull() ?: continue

        if (health.statusCode !in 200..299) continue
        val healthJson = runCatching { JSONObject(health.body) }.getOrNull()
        val appName = healthJson?.optString("app", "").orEmpty()
        val platform = healthJson?.optString("platform", "").orEmpty()
        if (appName != "Cadence" && platform.isBlank()) continue

        val label = if (platform == "desktop-host") "Cadence Desktop" else "Cadence Peer"
        foundPeers += DiscoveredDesktopPeer(
          serviceName = label,
          host = parsed.host,
          port = parsed.port,
        )

        if (statusHostInfo == null) {
          statusHostInfo = fetchBestDesktopHostInfo(
            host = parsed.host,
            primaryCandidatePort = parsed.port,
            preferredSyncBaseUrl = parsed.baseUrl,
            socketFactory = socketFactory,
          )
        }
        // Once we found a live Desktop host on this IP, keep probing only different hosts
        if (platform == "desktop-host" && statusHostInfo != null) {
          break
        }
      }

      httpDiscoveredPeers.value = foundPeers.distinctBy { it.baseUrl }.take(6)
      if (statusHostInfo != null || foundPeers.isEmpty()) {
        _uiState.value = _uiState.value.copy(detectedDesktopHost = statusHostInfo)
      }
    }
  }

  private suspend fun fetchBestDesktopHostInfo(
    host: String,
    primaryCandidatePort: Int,
    preferredSyncBaseUrl: String,
    socketFactory: SocketFactory?,
  ): DetectedDesktopHostInfo? {
    val portsToTry = listOf(primaryCandidatePort, 3000, 8765).distinct()
    for (p in portsToTry) {
      val probe = client.probeDesktopHostStatus(
        rawPeerUrl = "http://$host:$p",
        socketFactory = socketFactory,
      ).getOrNull()
      if (probe != null) {
        val syncPort = probe.lanSyncPort ?: primaryCandidatePort
        return DetectedDesktopHostInfo(
          baseUrl = if (syncPort in 1024..65535) "http://$host:$syncPort" else preferredSyncBaseUrl,
          pairingToken = probe.pairingToken,
          requireMasterEachTime = probe.requireMasterEachTime,
          pendingReviewCount = probe.pendingReviewCount,
          pendingReviewPeerLabel = probe.pendingReviewPeerLabel,
          lastCheckedMillis = System.currentTimeMillis(),
        )
      }
    }
    return null
  }

  fun clearActivityLog() {
    synchronized(activityLock) {
      activityDeque.clear()
    }
    _uiState.value = _uiState.value.copy(activityLog = emptyList())
  }

  private fun recordActivityEvent(entry: SyncActivityEntry) {
    val snapshot = synchronized(activityLock) {
      activityDeque.addFirst(entry)
      while (activityDeque.size > MAX_ACTIVITY_LOG) {
        activityDeque.removeLast()
      }
      activityDeque.toList()
    }
    _uiState.value = _uiState.value.copy(activityLog = snapshot)
  }

  fun runConnectionDiagnostics(overridePeerUrl: String? = null) {
    if (_uiState.value.isRunningDiagnostics) return
    scope.launch {
      wifiMonitor.refreshWifiStateNow()
      delay(80L)

      val state = _uiState.value
      val steps = mutableListOf(
        SyncDiagnosticStep("wifi_link", "Wi-Fi & Windows Hotspot link", DiagnosticStepStatus.RUNNING, "Checking active Wi-Fi interface..."),
        SyncDiagnosticStep("phone_server", "Phone sync listener & key", DiagnosticStepStatus.PENDING, "Waiting..."),
        SyncDiagnosticStep("pc_reachability", "PC port & health probe", DiagnosticStepStatus.PENDING, "Waiting..."),
        SyncDiagnosticStep("pc_auth_sync", "Pairing key & endpoint readiness", DiagnosticStepStatus.PENDING, "Waiting..."),
      )
      _uiState.value = _uiState.value.copy(
        isRunningDiagnostics = true,
        diagnosticSteps = steps.toList(),
        lastError = null,
      )

      fun updateStep(index: Int, step: SyncDiagnosticStep) {
        steps[index] = step
        _uiState.value = _uiState.value.copy(diagnosticSteps = steps.toList())
      }

      try {
        // Step 1: Wi-Fi & Hotspot check
        val wifi = wifiMonitor.wifiState.value
        val wifiNetwork = wifiMonitor.currentWifiNetwork()
        val socketFactory = wifiNetwork?.socketFactory
        if (!wifi.isWifiConnected || wifi.androidIpAddress.isNullOrBlank()) {
          updateStep(
            0,
            SyncDiagnosticStep(
              id = "wifi_link",
              title = "Wi-Fi & Windows Hotspot link",
              status = DiagnosticStepStatus.FAIL,
              detail = "No active Wi-Fi IP address detected.",
              fixHint = "Turn on Mobile Hotspot on Windows 11 and connect this phone's Wi-Fi, then tap Refresh.",
            ),
          )
          updateStep(
            1,
            SyncDiagnosticStep(
              id = "phone_server",
              title = "Phone sync listener & key",
              status = DiagnosticStepStatus.WARN,
              detail = "Waiting for Wi-Fi connection before binding port ${state.serverPort}.",
            ),
          )
          updateStep(
            2,
            SyncDiagnosticStep(
              id = "pc_reachability",
              title = "PC port & health probe",
              status = DiagnosticStepStatus.FAIL,
              detail = "Skipped — connect to Windows Hotspot Wi-Fi first.",
            ),
          )
          updateStep(
            3,
            SyncDiagnosticStep(
              id = "pc_auth_sync",
              title = "Pairing key & endpoint readiness",
              status = DiagnosticStepStatus.PENDING,
              detail = "Skipped.",
            ),
          )
          return@launch
        } else {
          val hotspotHost = wifi.gatewayIpAddress ?: "192.168.137.1"
          val detail = if (wifi.isWindowsHotspot) {
            "Hotspot active · Phone ${wifi.androidIpAddress} · PC host $hotspotHost"
          } else {
            "Wi-Fi active (${wifi.androidIpAddress})${wifi.gatewayIpAddress?.let { " · Gateway $it" }.orEmpty()}"
          }
          updateStep(
            0,
            SyncDiagnosticStep(
              id = "wifi_link",
              title = "Wi-Fi & Windows Hotspot link",
              status = if (wifi.isWindowsHotspot) DiagnosticStepStatus.PASS else DiagnosticStepStatus.WARN,
              detail = detail,
              fixHint = if (wifi.isWindowsHotspot) null else "Not on 192.168.137.x subnet — make sure your phone and PC are on the exact same Wi-Fi or Windows Hotspot.",
            ),
          )
        }

        // Step 2: Phone server listener check
        updateStep(1, steps[1].copy(status = DiagnosticStepStatus.RUNNING, detail = "Checking local listener & pairing key..."))
        val token = preferencesRepository.ensureDesktopPairingToken()
        val bindErr = server.lastBindError
        if (!state.isEnabled) {
          updateStep(
            1,
            SyncDiagnosticStep(
              id = "phone_server",
              title = "Phone sync listener & key",
              status = DiagnosticStepStatus.FAIL,
              detail = "Allow desktop sync is turned OFF.",
              fixHint = "Switch ON 'Allow desktop sync' above so your Windows app can reach ${state.androidServerUrl ?: "this phone"}.",
            ),
          )
        } else if (!server.isRunning || bindErr != null) {
          updateStep(
            1,
            SyncDiagnosticStep(
              id = "phone_server",
              title = "Phone sync listener & key",
              status = DiagnosticStepStatus.FAIL,
              detail = bindErr ?: "HTTP listener is not running on port ${state.serverPort}.",
              fixHint = "Try changing the port (e.g. 8766) and tapping 'Set port', or toggle 'Allow desktop sync' off and back on.",
            ),
          )
        } else {
          updateStep(
            1,
            SyncDiagnosticStep(
              id = "phone_server",
              title = "Phone sync listener & key",
              status = DiagnosticStepStatus.PASS,
              detail = "Listening on 0.0.0.0:${server.listeningPort} · Pairing key active (${token.take(4)}…)",
            ),
          )
        }

        // Step 3: PC TCP + Health probe
        val rawTargetUrl = overridePeerUrl?.trim()?.takeIf { it.isNotEmpty() }
          ?: state.effectiveTargetPeerUrl
        if (rawTargetUrl.isBlank()) {
          updateStep(
            2,
            SyncDiagnosticStep(
              id = "pc_reachability",
              title = "PC port & health probe",
              status = DiagnosticStepStatus.WARN,
              detail = "No Windows PC URL configured.",
              fixHint = "If your Windows app hosts a server, enter http://192.168.137.1:${state.serverPort} below. If your Windows app connects TO this phone instead, use ${state.androidServerUrl} inside your Windows app and check Recent Activity below.",
            ),
          )
          updateStep(
            3,
            SyncDiagnosticStep(
              id = "pc_auth_sync",
              title = "Pairing key & endpoint readiness",
              status = DiagnosticStepStatus.WARN,
              detail = "Waiting for incoming request from Windows app or a PC host URL.",
            ),
          )
          return@launch
        }

        val parsedEndpoint = SyncProtocolCodec.validateLocalPeerUrl(rawTargetUrl)
        if (parsedEndpoint.isFailure) {
          val msg = parsedEndpoint.exceptionOrNull()?.localizedMessage ?: "Invalid PC URL"
          updateStep(
            2,
            SyncDiagnosticStep(
              id = "pc_reachability",
              title = "PC port & health probe",
              status = DiagnosticStepStatus.FAIL,
              detail = msg,
              fixHint = "Use a local LAN IP URL like http://192.168.137.1:${state.serverPort}.",
            ),
          )
          updateStep(3, steps[3].copy(status = DiagnosticStepStatus.PENDING, detail = "Fix PC URL first."))
          return@launch
        }

        val endpoint = parsedEndpoint.getOrThrow()
        updateStep(2, steps[2].copy(status = DiagnosticStepStatus.RUNNING, detail = "Probing ${endpoint.host}:${endpoint.port} over Wi-Fi..."))

        val tcpResult = client.probeTcpPort(endpoint.baseUrl, socketFactory)
        if (tcpResult.isFailure) {
          val err = tcpResult.exceptionOrNull()
          val (reason, fix) = SyncDiagnosticClassifier.classifyFailure(err, null, endpoint.host, endpoint.port)
          recordActivityEvent(
            SyncActivityEntry(
              direction = SyncActivityDirection.OUTGOING,
              endpoint = "TCP ${endpoint.host}:${endpoint.port}",
              peerAddress = endpoint.host,
              statusCode = null,
              summary = reason,
              isSuccess = false,
            ),
          )
          updateStep(
            2,
            SyncDiagnosticStep(
              id = "pc_reachability",
              title = "PC port & health probe",
              status = DiagnosticStepStatus.FAIL,
              detail = reason,
              fixHint = fix,
            ),
          )
          updateStep(
            3,
            SyncDiagnosticStep(
              id = "pc_auth_sync",
              title = "Pairing key & endpoint readiness",
              status = DiagnosticStepStatus.PENDING,
              detail = "Blocked until port ${endpoint.port} is reachable.",
            ),
          )
          return@launch
        }

        val tcpMs = tcpResult.getOrDefault(1L)
        val healthResult = client.checkHealth(endpoint.baseUrl, token, socketFactory)
        var healthOk = false
        if (healthResult.isFailure) {
          val err = healthResult.exceptionOrNull()
          val (reason, fix) = SyncDiagnosticClassifier.classifyFailure(err, null, endpoint.host, endpoint.port)
          recordActivityEvent(
            SyncActivityEntry(
              direction = SyncActivityDirection.OUTGOING,
              endpoint = "GET /api/v1/health",
              peerAddress = endpoint.host,
              statusCode = null,
              summary = reason,
              isSuccess = false,
            ),
          )
          updateStep(
            2,
            SyncDiagnosticStep(
              id = "pc_reachability",
              title = "PC port & health probe",
              status = DiagnosticStepStatus.FAIL,
              detail = "TCP open (${tcpMs} ms), but HTTP failed: $reason",
              fixHint = fix,
            ),
          )
          updateStep(3, steps[3].copy(status = DiagnosticStepStatus.PENDING, detail = "HTTP health failed."))
          return@launch
        } else {
          val probe = healthResult.getOrThrow()
          recordActivityEvent(
            SyncActivityEntry(
              direction = SyncActivityDirection.OUTGOING,
              endpoint = "GET /api/v1/health",
              peerAddress = endpoint.host,
              statusCode = probe.statusCode,
              summary = "Health probe HTTP ${probe.statusCode} (${probe.latencyMs} ms)",
              isSuccess = probe.statusCode in 200..299,
            ),
          )
          when (probe.statusCode) {
            in 200..299 -> {
              healthOk = true
              fetchBestDesktopHostInfo(
                host = endpoint.host,
                primaryCandidatePort = endpoint.port,
                preferredSyncBaseUrl = endpoint.baseUrl,
                socketFactory = socketFactory,
              )?.let { hostInfo ->
                _uiState.value = _uiState.value.copy(detectedDesktopHost = hostInfo)
              }
              updateStep(
                2,
                SyncDiagnosticStep(
                  id = "pc_reachability",
                  title = "PC port & health probe",
                  status = DiagnosticStepStatus.PASS,
                  detail = "TCP + GET /api/v1/health HTTP ${probe.statusCode} (${probe.latencyMs} ms)",
                ),
              )
            }
            401, 403 -> {
              val (reason, fix) = SyncDiagnosticClassifier.classifyFailure(null, probe.statusCode, endpoint.host, endpoint.port)
              updateStep(
                2,
                SyncDiagnosticStep(
                  id = "pc_reachability",
                  title = "PC port & health probe",
                  status = DiagnosticStepStatus.FAIL,
                  detail = "Port open (${tcpMs} ms), but $reason",
                  fixHint = fix,
                ),
              )
              updateStep(3, steps[3].copy(status = DiagnosticStepStatus.FAIL, detail = reason, fixHint = fix))
              return@launch
            }
            else -> {
              updateStep(
                2,
                SyncDiagnosticStep(
                  id = "pc_reachability",
                  title = "PC port & health probe",
                  status = DiagnosticStepStatus.WARN,
                  detail = "Port open (${tcpMs} ms), GET /api/v1/health returned HTTP ${probe.statusCode}",
                  fixHint = "Your PC server is reachable! If it only implements POST /api/v1/sync, this 404 on /health is harmless.",
                ),
              )
            }
          }
        }

        // Step 4: Authenticated endpoint check (read-only GET /api/v1/snapshot)
        updateStep(3, steps[3].copy(status = DiagnosticStepStatus.RUNNING, detail = "Checking Bearer pairing key..."))
        val authResult = client.probeSnapshotAuth(endpoint.baseUrl, token, socketFactory)
        if (authResult.isFailure) {
          val err = authResult.exceptionOrNull()
          val (reason, fix) = SyncDiagnosticClassifier.classifyFailure(err, null, endpoint.host, endpoint.port)
          recordActivityEvent(
            SyncActivityEntry(
              direction = SyncActivityDirection.OUTGOING,
              endpoint = "GET /api/v1/snapshot",
              peerAddress = endpoint.host,
              statusCode = null,
              summary = reason,
              isSuccess = false,
            ),
          )
          updateStep(
            3,
            SyncDiagnosticStep(
              id = "pc_auth_sync",
              title = "Pairing key & endpoint readiness",
              status = DiagnosticStepStatus.FAIL,
              detail = reason,
              fixHint = fix,
            ),
          )
        } else {
          val probe = authResult.getOrThrow()
          recordActivityEvent(
            SyncActivityEntry(
              direction = SyncActivityDirection.OUTGOING,
              endpoint = "GET /api/v1/snapshot",
              peerAddress = endpoint.host,
              statusCode = probe.statusCode,
              summary = "Auth probe HTTP ${probe.statusCode} (${probe.latencyMs} ms)",
              isSuccess = probe.statusCode in 200..299 || probe.statusCode in listOf(404, 405),
            ),
          )
          when (probe.statusCode) {
            in 200..299 -> {
              updateStep(
                3,
                SyncDiagnosticStep(
                  id = "pc_auth_sync",
                  title = "Pairing key & endpoint readiness",
                  status = DiagnosticStepStatus.PASS,
                  detail = "Pairing key accepted · HTTP ${probe.statusCode} (${probe.latencyMs} ms). Ready to sync!",
                ),
              )
            }
            401, 403 -> {
              val (reason, fix) = SyncDiagnosticClassifier.classifyFailure(null, probe.statusCode, endpoint.host, endpoint.port)
              updateStep(
                3,
                SyncDiagnosticStep(
                  id = "pc_auth_sync",
                  title = "Pairing key & endpoint readiness",
                  status = DiagnosticStepStatus.FAIL,
                  detail = reason,
                  fixHint = fix,
                ),
              )
            }
            404, 405 -> {
              updateStep(
                3,
                SyncDiagnosticStep(
                  id = "pc_auth_sync",
                  title = "Pairing key & endpoint readiness",
                  status = if (healthOk) DiagnosticStepStatus.PASS else DiagnosticStepStatus.WARN,
                  detail = "PC server responded (HTTP ${probe.statusCode} on GET /snapshot). Tap Sync now to test POST /api/v1/sync.",
                  fixHint = if (healthOk) null else "Ensure your Windows 11 server routes POST /api/v1/sync and checks Authorization: Bearer <token>.",
                ),
              )
            }
            else -> {
              val (reason, fix) = SyncDiagnosticClassifier.classifyFailure(null, probe.statusCode, endpoint.host, endpoint.port)
              updateStep(
                3,
                SyncDiagnosticStep(
                  id = "pc_auth_sync",
                  title = "Pairing key & endpoint readiness",
                  status = DiagnosticStepStatus.FAIL,
                  detail = reason,
                  fixHint = fix,
                ),
              )
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } finally {
        _uiState.value = _uiState.value.copy(
          isRunningDiagnostics = false,
          lastDiagnosticAtMillis = System.currentTimeMillis(),
        )
      }
    }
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
      val wifiSocketFactory = wifiMonitor.currentWifiNetwork()?.socketFactory
      val parsedEndpoint = SyncProtocolCodec.validateLocalPeerUrl(targetUrl).getOrNull()
      val targetHost = parsedEndpoint?.host ?: targetUrl
      val targetPort = parsedEndpoint?.port ?: state.serverPort

      _uiState.value = _uiState.value.copy(isSyncing = true, lastError = null)

      try {
        val outgoing = buildOutgoingSnapshot()
        val remoteResult = client.exchangeSync(
          rawPeerUrl = targetUrl,
          pairingToken = token,
          outgoingPayload = outgoing,
          socketFactory = wifiSocketFactory,
          localTimestampFallbacks = localMutationFallbacks.toMap(),
        )
        remoteResult.onSuccess { remotePayload ->
          val merged = applyRemoteAndBuildMerged(remotePayload, sourceName = "Windows Desktop")
          val hostInfo = fetchBestDesktopHostInfo(
            host = targetHost,
            primaryCandidatePort = targetPort,
            preferredSyncBaseUrl = targetUrl,
            socketFactory = wifiSocketFactory,
          )
          if (hostInfo != null) {
            _uiState.value = _uiState.value.copy(detectedDesktopHost = hostInfo)
          }

          val pendingCount = hostInfo?.pendingReviewCount ?: 0
          if (pendingCount > 0) {
            val reviewMsg = "Journal synced · Waiting on PC Master Review ($pendingCount item${if (pendingCount == 1) "" else "s"})"
            _uiState.value = _uiState.value.copy(lastSyncSummary = reviewMsg)
            recordActivityEvent(
              SyncActivityEntry(
                direction = SyncActivityDirection.OUTGOING,
                endpoint = "POST /api/v1/sync",
                peerAddress = targetHost,
                statusCode = 200,
                summary = reviewMsg,
                isSuccess = true,
              ),
            )
          } else {
            recordActivityEvent(
              SyncActivityEntry(
                direction = SyncActivityDirection.OUTGOING,
                endpoint = "POST /api/v1/sync",
                peerAddress = targetHost,
                statusCode = 200,
                summary = "Synced ${merged.aims.size}A · ${merged.tasks.size}T · ${merged.timeBlocks.size}B · ${merged.journalEntries.size}J · ${merged.ledgerEntries.size}L · ${merged.motivations.size}M",
                isSuccess = true,
              ),
            )
          }
        }.onFailure { err ->
          val statusCode = (err as? SyncExchangeException)?.statusCode
          val (reason, _) = SyncDiagnosticClassifier.classifyFailure(err, statusCode, targetHost, targetPort)
          recordActivityEvent(
            SyncActivityEntry(
              direction = SyncActivityDirection.OUTGOING,
              endpoint = "POST /api/v1/sync",
              peerAddress = targetHost,
              statusCode = statusCode,
              summary = if (quiet) "Auto-sync: $reason" else reason,
              isSuccess = false,
            ),
          )
          if (!quiet) {
            _uiState.value = _uiState.value.copy(lastError = reason)
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        val statusCode = (e as? SyncExchangeException)?.statusCode
        val (reason, _) = SyncDiagnosticClassifier.classifyFailure(e, statusCode, targetHost, targetPort)
        recordActivityEvent(
          SyncActivityEntry(
            direction = SyncActivityDirection.OUTGOING,
            endpoint = "POST /api/v1/sync",
            peerAddress = targetHost,
            statusCode = statusCode,
            summary = reason,
            isSuccess = false,
          ),
        )
        if (!quiet) {
          _uiState.value = _uiState.value.copy(lastError = reason)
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
      aims = aimsFlow.value,
      ledgerEntries = ledgerFlow.value,
      motivations = motivationsFlow?.value.orEmpty(),
      deletedTaskIds = tombstones.deletedTasks,
      deletedBlockIds = tombstones.deletedBlocks,
      deletedJournalIds = tombstones.deletedJournalEntries,
      deletedAimIds = tombstones.deletedAims,
      deletedLedgerIds = tombstones.deletedLedgerEntries,
      deletedMotivationIds = tombstones.deletedMotivations,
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
    val localAims = aimsFlow.value
    val localLedger = ledgerFlow.value
    val localMotivations = motivationsFlow?.value.orEmpty()
    val localTombstones = tombstoneStore.getSnapshot()

    val plan = SyncMergeEngine.computeMergePlan(
      localTasks = localTasks,
      localBlocks = localBlocks,
      localJournalEntries = localJournal,
      localAims = localAims,
      localLedgerEntries = localLedger,
      localMotivations = localMotivations,
      localTombstones = localTombstones,
      remotePayload = incoming,
      localTimestampFallbacks = localMutationFallbacks,
    )

    if (plan.localMutationCount > 0) {
      suppressNextAutoPush = true
    }

    plan.aims.upsertsFromRemote.forEach { target ->
      aimDataSource.upsertAimFromSync(target.item, target.existsLocally)
        .onFailure { Log.w(TAG, "Failed applying synced aim ${target.item.id}", it) }
    }
    plan.aims.deletesLocally.forEach { id ->
      aimDataSource.deleteAim(id)
        .onFailure { Log.w(TAG, "Failed deleting synced aim $id", it) }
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

    plan.ledgerEntries.upsertsFromRemote.forEach { target ->
      ledgerDataSource.upsertEntryFromSync(target.item, target.existsLocally)
        .onFailure { Log.w(TAG, "Failed applying synced ledger ${target.item.id}", it) }
    }
    plan.ledgerEntries.deletesLocally.forEach { id ->
      ledgerDataSource.deleteEntry(id)
        .onFailure { Log.w(TAG, "Failed deleting synced ledger $id", it) }
    }

    motivationDataSource?.let { ds ->
      plan.motivations.upsertsFromRemote.forEach { target ->
        ds.upsertMotivationFromSync(target.item, target.existsLocally)
          .onFailure { Log.w(TAG, "Failed applying synced motivation ${target.item.id}", it) }
      }
      plan.motivations.deletesLocally.forEach { id ->
        ds.deleteMotivation(id)
          .onFailure { Log.w(TAG, "Failed deleting synced motivation $id", it) }
      }
    }

    tombstoneStore.replaceMerged(
      deletedTasks = plan.tasks.mergedTombstones,
      deletedBlocks = plan.blocks.mergedTombstones,
      deletedJournalEntries = plan.journalEntries.mergedTombstones,
      deletedAims = plan.aims.mergedTombstones,
      deletedLedgerEntries = plan.ledgerEntries.mergedTombstones,
      deletedMotivations = plan.motivations.mergedTombstones,
    )

    val now = System.currentTimeMillis()
    val summary = "${plan.aims.mergedItems.size} aims · ${plan.tasks.mergedItems.size} tasks · ${plan.blocks.mergedItems.size} blocks · ${plan.journalEntries.mergedItems.size} journal · ${plan.ledgerEntries.mergedItems.size} ledger · ${plan.motivations.mergedItems.size} motivation ($sourceName)"
    preferencesRepository.recordDesktopSyncSuccess(now, summary)

    _uiState.value = _uiState.value.copy(
      lastSyncAtMillis = now,
      lastSyncSummary = summary,
      lastError = null,
      detectedDesktopHost = _uiState.value.detectedDesktopHost?.copy(
        pendingReviewCount = 0,
        lastCheckedMillis = now,
      ),
    )

    SyncPayloadDto(
      protocolVersion = SyncPayloadDto.PROTOCOL_VERSION,
      clientDevice = "CadenceAndroid",
      timestampMillis = now,
      tasks = plan.tasks.mergedItems,
      timeBlocks = plan.blocks.mergedItems,
      journalEntries = plan.journalEntries.mergedItems,
      aims = plan.aims.mergedItems,
      ledgerEntries = plan.ledgerEntries.mergedItems,
      motivations = plan.motivations.mergedItems,
      deletedTaskIds = plan.tasks.mergedTombstones,
      deletedBlockIds = plan.blocks.mergedTombstones,
      deletedJournalIds = plan.journalEntries.mergedTombstones,
      deletedAimIds = plan.aims.mergedTombstones,
      deletedLedgerIds = plan.ledgerEntries.mergedTombstones,
      deletedMotivationIds = plan.motivations.mergedTombstones,
      appliedChanges = plan.localMutationCount,
    )
  }

  private companion object {
    const val TAG = "DesktopSyncCoordinator"
    const val MAX_ACTIVITY_LOG = 10
  }
}
