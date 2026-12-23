package com.example.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.SocketFactory
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocketFactory

data class HttpProbeResult(
  val statusCode: Int,
  val body: String,
  val latencyMs: Long,
)

data class DesktopHostStatusProbe(
  val baseUrl: String,
  val pairingToken: String?,
  val requireMasterEachTime: Boolean?,
  val pendingReviewCount: Int,
  val pendingReviewPeerLabel: String?,
  val lanSyncPort: Int?,
  val suggestedHotspotUrl: String?,
)

class SyncExchangeException(
  val statusCode: Int?,
  message: String,
  cause: Throwable? = null,
) : Exception(message, cause)

class LanSyncClient {

  suspend fun probeTcpPort(
    rawPeerUrl: String,
    socketFactory: SocketFactory? = null,
  ): Result<Long> = withContext(Dispatchers.IO) {
    runCatching {
      val endpoint = SyncProtocolCodec.validateLocalPeerUrl(rawPeerUrl).getOrThrow()
      val startedAt = System.nanoTime()
      val socket = createClientSocket(endpoint.scheme, socketFactory)
      socket.use { sock ->
        sock.connect(InetSocketAddress(endpoint.host, endpoint.port), CONNECT_TIMEOUT_MS)
      }
      ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
    }
  }

  suspend fun checkHealth(
    rawPeerUrl: String,
    pairingToken: String? = null,
    socketFactory: SocketFactory? = null,
    connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
  ): Result<HttpProbeResult> = withContext(Dispatchers.IO) {
    runCatching {
      val endpoint = SyncProtocolCodec.validateLocalPeerUrl(rawPeerUrl).getOrThrow()
      val startedAt = System.nanoTime()
      val response = executeHttpRequestWithFallback(
        endpoint = endpoint,
        method = "GET",
        path = "/api/v1/health",
        token = pairingToken?.trim()?.takeIf { it.isNotEmpty() },
        body = null,
        socketFactory = socketFactory,
        connectTimeoutMs = connectTimeoutMs,
      )
      val latencyMs = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
      HttpProbeResult(
        statusCode = response.statusCode,
        body = response.body,
        latencyMs = latencyMs,
      )
    }
  }

  suspend fun probeDesktopHostStatus(
    rawPeerUrl: String,
    socketFactory: SocketFactory? = null,
    connectTimeoutMs: Int = FAST_DISCOVERY_TIMEOUT_MS,
  ): Result<DesktopHostStatusProbe> = withContext(Dispatchers.IO) {
    runCatching {
      val endpoint = SyncProtocolCodec.validateLocalPeerUrl(rawPeerUrl).getOrThrow()
      val response = executeHttpRequestWithFallback(
        endpoint = endpoint,
        method = "GET",
        path = "/api/v1/host/status",
        token = null,
        body = null,
        socketFactory = socketFactory,
        connectTimeoutMs = connectTimeoutMs,
      )
      require(response.statusCode in 200..299) {
        "Desktop status unavailable (HTTP ${response.statusCode})"
      }
      val json = JSONObject(response.body)
      val token = json.optString("pairingToken", "").trim().takeIf { it.length >= 4 }
      val requireMaster = if (json.has("requireMasterEachTime") && !json.isNull("requireMasterEachTime")) {
        json.optBoolean("requireMasterEachTime")
      } else null
      val lanPort = json.optInt("lanSyncPort", 0).takeIf { it in 1024..65535 }
      val suggestedHotspot = json.optString("suggestedHotspotUrl", "").trim().takeIf { it.isNotEmpty() }
      val pendingObj = json.optJSONObject("pendingSession")
      val pendingPeer = pendingObj?.optString("peerLabel", "")?.trim()?.takeIf { it.isNotEmpty() }
      val pendingTotal = pendingObj
        ?.optJSONObject("diffReport")
        ?.optJSONObject("counts")
        ?.optInt("total", 0)
        ?: 0
      DesktopHostStatusProbe(
        baseUrl = endpoint.baseUrl,
        pairingToken = token,
        requireMasterEachTime = requireMaster,
        pendingReviewCount = pendingTotal.coerceAtLeast(0),
        pendingReviewPeerLabel = pendingPeer,
        lanSyncPort = lanPort,
        suggestedHotspotUrl = suggestedHotspot,
      )
    }
  }

  suspend fun probeSnapshotAuth(
    rawPeerUrl: String,
    pairingToken: String,
    socketFactory: SocketFactory? = null,
  ): Result<HttpProbeResult> = withContext(Dispatchers.IO) {
    runCatching {
      val endpoint = SyncProtocolCodec.validateLocalPeerUrl(rawPeerUrl).getOrThrow()
      require(pairingToken.isNotBlank()) { "Pairing key is missing." }
      val startedAt = System.nanoTime()
      val response = executeHttpRequestWithFallback(
        endpoint = endpoint,
        method = "GET",
        path = "/api/v1/snapshot",
        token = pairingToken.trim(),
        body = null,
        socketFactory = socketFactory,
      )
      val latencyMs = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
      HttpProbeResult(
        statusCode = response.statusCode,
        body = response.body,
        latencyMs = latencyMs,
      )
    }
  }

  suspend fun exchangeSync(
    rawPeerUrl: String,
    pairingToken: String,
    outgoingPayload: SyncPayloadDto,
    socketFactory: SocketFactory? = null,
    localTimestampFallbacks: Map<String, Long> = emptyMap(),
  ): Result<SyncPayloadDto> = withContext(Dispatchers.IO) {
    runCatching {
      val endpoint = SyncProtocolCodec.validateLocalPeerUrl(rawPeerUrl).getOrThrow()
      require(pairingToken.isNotBlank()) { "Pairing key is missing." }
      val encodedBody = SyncProtocolCodec.encodeSyncPayload(outgoingPayload, localTimestampFallbacks)
      val response = executeHttpRequestWithFallback(
        endpoint = endpoint,
        method = "POST",
        path = "/api/v1/sync",
        token = pairingToken.trim(),
        body = encodedBody,
        socketFactory = socketFactory,
      )
      when (response.statusCode) {
        in 200..299 -> Unit
        401 -> throw SyncExchangeException(
          statusCode = 401,
          message = "Pairing key rejected by desktop app (HTTP 401).",
        )
        400 -> throw SyncExchangeException(
          statusCode = 400,
          message = "Desktop app rejected sync payload (HTTP 400).",
        )
        404 -> throw SyncExchangeException(
          statusCode = 404,
          message = "POST /api/v1/sync not found on desktop app (HTTP 404).",
        )
        else -> throw SyncExchangeException(
          statusCode = response.statusCode,
          message = "Desktop sync error (HTTP ${response.statusCode}).",
        )
      }
      SyncProtocolCodec.decodeSyncPayload(response.body).getOrElse { err ->
        throw SyncExchangeException(
          statusCode = response.statusCode,
          message = "Invalid JSON response from desktop app: ${err.localizedMessage ?: "decode failed"}",
          cause = err,
        )
      }
    }
  }

  private data class HttpResponseFrame(
    val statusCode: Int,
    val body: String,
  )

  private fun createClientSocket(scheme: String, socketFactory: SocketFactory?): Socket {
    if (scheme == "https") {
      return SSLSocketFactory.getDefault().createSocket()
    }
    if (socketFactory != null) {
      try {
        return socketFactory.createSocket()
      } catch (_: Exception) {
      }
    }
    return Socket()
  }

  private fun executeHttpRequestWithFallback(
    endpoint: ValidatedPeerEndpoint,
    method: String,
    path: String,
    token: String?,
    body: String?,
    socketFactory: SocketFactory? = null,
    connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
  ): HttpResponseFrame {
    return try {
      executeHttpRequest(endpoint, method, path, token, body, socketFactory, connectTimeoutMs)
    } catch (e: SSLException) {
      if (endpoint.scheme == "https") {
        val httpFallback = endpoint.copy(
          scheme = "http",
          baseUrl = "http://${endpoint.host}:${endpoint.port}",
        )
        executeHttpRequest(httpFallback, method, path, token, body, socketFactory, connectTimeoutMs)
      } else {
        throw e
      }
    }
  }

  private fun executeHttpRequest(
    endpoint: ValidatedPeerEndpoint,
    method: String,
    path: String,
    token: String?,
    body: String?,
    socketFactory: SocketFactory? = null,
    connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
  ): HttpResponseFrame {
    val socket = createClientSocket(endpoint.scheme, socketFactory)

    return socket.use { sock ->
      sock.connect(InetSocketAddress(endpoint.host, endpoint.port), connectTimeoutMs)
      sock.soTimeout = READ_TIMEOUT_MS

      val bodyBytes = body?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
      val requestHeaders = buildString {
        append(method).append(' ').append(path).append(" HTTP/1.1\r\n")
        append("Host: ").append(endpoint.host).append(':').append(endpoint.port).append("\r\n")
        append("Accept: application/json\r\n")
        if (!token.isNullOrBlank()) {
          append("Authorization: Bearer ").append(token).append("\r\n")
          append("X-Cadence-Token: ").append(token).append("\r\n")
        }
        if (body != null) {
          append("Content-Type: application/json; charset=utf-8\r\n")
          append("Content-Length: ").append(bodyBytes.size).append("\r\n")
        }
        append("Connection: close\r\n")
        append("\r\n")
      }.toByteArray(Charsets.US_ASCII)

      val out = sock.getOutputStream()
      out.write(requestHeaders)
      if (bodyBytes.isNotEmpty()) {
        out.write(bodyBytes)
      }
      out.flush()

      val input = BufferedInputStream(sock.getInputStream())
      readHttpResponse(input)
    }
  }

  private fun readHttpResponse(input: BufferedInputStream): HttpResponseFrame {
    val headerBuffer = ByteArrayOutputStream()
    var prev3 = -1
    var prev2 = -1
    var prev1 = -1
    var headerComplete = false

    while (headerBuffer.size() < MAX_HEADER_BYTES) {
      val b = input.read()
      if (b == -1) break
      headerBuffer.write(b)
      if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
        headerComplete = true
        break
      }
      prev3 = prev2
      prev2 = prev1
      prev1 = b
    }

    if (!headerComplete) error("Incomplete response from desktop app.")
    val rawHeader = headerBuffer.toString(Charsets.UTF_8.name())
    val lines = rawHeader.split("\r\n").filter { it.isNotEmpty() }
    val statusLine = lines.firstOrNull().orEmpty()
    val statusCode = statusLine.split(' ').getOrNull(1)?.toIntOrNull()
      ?: error("Invalid HTTP status from desktop app.")

    val headers = linkedMapOf<String, String>()
    for (i in 1 until lines.size) {
      val colon = lines[i].indexOf(':')
      if (colon > 0) {
        headers[lines[i].substring(0, colon).trim().lowercase()] =
          lines[i].substring(colon + 1).trim()
      }
    }

    val contentLength = headers["content-length"]?.toIntOrNull()
    val transferEncoding = headers["transfer-encoding"].orEmpty().lowercase()

    val bodyBytes = when {
      transferEncoding.contains("chunked") -> readChunkedBody(input)
      contentLength != null -> {
        require(contentLength in 0..MAX_RESPONSE_BYTES) { "Desktop response too large." }
        val buf = ByteArray(contentLength)
        var readTotal = 0
        while (readTotal < contentLength) {
          val n = input.read(buf, readTotal, contentLength - readTotal)
          if (n == -1) break
          readTotal += n
        }
        if (readTotal == buf.size) buf else buf.copyOf(readTotal)
      }
      else -> {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (out.size() < MAX_RESPONSE_BYTES) {
          val n = input.read(buf)
          if (n == -1) break
          out.write(buf, 0, n)
        }
        out.toByteArray()
      }
    }

    return HttpResponseFrame(
      statusCode = statusCode,
      body = String(bodyBytes, Charsets.UTF_8),
    )
  }

  private fun readChunkedBody(input: BufferedInputStream): ByteArray {
    val out = ByteArrayOutputStream()
    while (out.size() < MAX_RESPONSE_BYTES) {
      val sizeLine = readLineCrLf(input) ?: break
      val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
      if (chunkSize == 0) break
      if (out.size() + chunkSize > MAX_RESPONSE_BYTES) error("Desktop chunked response too large.")
      val chunk = ByteArray(chunkSize)
      var total = 0
      while (total < chunkSize) {
        val n = input.read(chunk, total, chunkSize - total)
        if (n == -1) break
        total += n
      }
      out.write(chunk, 0, total)
      readLineCrLf(input) // trailing CRLF after chunk
    }
    return out.toByteArray()
  }

  private fun readLineCrLf(input: BufferedInputStream): String? {
    val buf = ByteArrayOutputStream()
    var prev = -1
    while (buf.size() < 4096) {
      val b = input.read()
      if (b == -1) return if (buf.size() == 0) null else buf.toString(Charsets.US_ASCII.name())
      if (prev == '\r'.code && b == '\n'.code) {
        val bytes = buf.toByteArray()
        return String(bytes, 0, (bytes.size - 1).coerceAtLeast(0), Charsets.US_ASCII)
      }
      buf.write(b)
      prev = b
    }
    return buf.toString(Charsets.US_ASCII.name())
  }

  companion object {
    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val FAST_DISCOVERY_TIMEOUT_MS = 900
    private const val READ_TIMEOUT_MS = 8_000
    private const val MAX_HEADER_BYTES = 16 * 1024
    private const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
  }
}

object SyncDiagnosticClassifier {
  fun classifyFailure(
    throwable: Throwable?,
    statusCode: Int?,
    targetHost: String,
    targetPort: Int,
  ): Pair<String, String> {
    val effectiveCode = statusCode ?: (throwable as? SyncExchangeException)?.statusCode
    val msg = throwable?.message.orEmpty().lowercase()

    return when {
      effectiveCode == 401 || effectiveCode == 403 -> {
        "Pairing key rejected (HTTP $effectiveCode)" to
          "Confirm your Windows 11 app sends the exact Pairing key in 'Authorization: Bearer <key>' or 'X-Cadence-Token'."
      }
      effectiveCode == 404 -> {
        "Sync route not found on desktop (HTTP 404)" to
          "Your PC server is reachable on port $targetPort, so Wi-Fi & Firewall are working! Check that your desktop app handles GET /api/v1/health and POST /api/v1/sync."
      }
      effectiveCode == 400 -> {
        "Desktop rejected sync JSON (HTTP 400)" to
          "Open 'Windows 11 App API Spec' below and verify your desktop app accepts tasks, timeBlocks, journalEntries, and deleted*Ids."
      }
      effectiveCode != null && effectiveCode >= 500 -> {
        "Desktop server error (HTTP $effectiveCode)" to
          "Your Windows 11 app received the sync request but returned HTTP $effectiveCode. Check your desktop app console/logs."
      }
      throwable is ConnectException || msg.contains("econnrefused") || msg.contains("refused") -> {
        "Connection refused at $targetHost:$targetPort" to
          "The Windows PC answered, but nothing accepted connections on port $targetPort. Start your desktop sync server bound to 0.0.0.0:$targetPort (not just 127.0.0.1), or switch to having your PC app call the Phone sync URL above."
      }
      throwable is SocketTimeoutException || msg.contains("timed out") || msg.contains("timeout") -> {
        "Connection timed out reaching $targetHost:$targetPort" to
          "Windows Defender Firewall is likely blocking inbound port $targetPort on the hotspot network. Allow TCP port $targetPort in Windows Firewall, or have your PC app connect to Cadence's Phone sync URL directly."
      }
      throwable is UnknownHostException || msg.contains("unresolved") -> {
        "Cannot resolve host '$targetHost'" to
          "Use the numeric hotspot gateway IP (usually 192.168.137.1) instead of a hostname."
      }
      else -> {
        (throwable?.localizedMessage ?: "Could not reach desktop app") to
          "Verify both devices are on the Windows Mobile Hotspot, your desktop server is listening on port $targetPort, and the Pairing key matches."
      }
    }
  }

  fun firewallRuleCommand(port: Int): String =
    "netsh advfirewall firewall add rule name=\"Cadence Sync\" dir=in action=allow protocol=TCP localport=$port"
}
