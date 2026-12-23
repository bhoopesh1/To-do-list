package com.example.sync

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Locale

class LanSyncServer(
  private val tokenProvider: () -> String,
  private val onGetSnapshot: suspend () -> SyncPayloadDto,
  private val onSyncExchange: suspend (SyncPayloadDto) -> SyncPayloadDto,
  private val onActivityEvent: (SyncActivityEntry) -> Unit = {},
  private val onPeerSeen: (String) -> Unit = {},
  private val localFallbacksProvider: () -> Map<String, Long> = { emptyMap() },
) {
  private var serverSocket: ServerSocket? = null
  private var acceptJob: Job? = null
  @Volatile private var boundPort: Int = 0
  @Volatile var lastBindError: String? = null
    private set

  val isRunning: Boolean
    get() = acceptJob?.isActive == true && serverSocket?.isClosed == false

  val listeningPort: Int
    get() = boundPort

  fun start(scope: CoroutineScope, port: Int) {
    if (isRunning && boundPort == port) return
    stop()

    try {
      val server = ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress("0.0.0.0", port))
      }
      serverSocket = server
      boundPort = server.localPort
      lastBindError = null
      acceptJob = scope.launch(Dispatchers.IO) {
        while (isActive && !server.isClosed) {
          val client = try {
            server.accept()
          } catch (e: Exception) {
            if (!server.isClosed) Log.w(TAG, "Accept error", e)
            break
          }
          launch(Dispatchers.IO) {
            handleClient(client)
          }
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to bind LAN sync server on port $port", e)
      lastBindError = e.localizedMessage ?: "Port $port could not be opened."
      stop()
    }
  }

  fun stop() {
    acceptJob?.cancel()
    acceptJob = null
    try {
      serverSocket?.close()
    } catch (_: Exception) {
    }
    serverSocket = null
    boundPort = 0
  }

  private suspend fun handleClient(socket: Socket) {
    socket.use { sock ->
      sock.soTimeout = SOCKET_TIMEOUT_MS
      val peerIp = (sock.remoteSocketAddress as? InetSocketAddress)?.address?.hostAddress ?: "PC"
      val input = BufferedInputStream(sock.getInputStream())
      val output = sock.getOutputStream()

      try {
        val request = readHttpRequest(input) ?: return
        when (request.statusError) {
          413 -> {
            writeJsonResponse(output, 413, "Payload Too Large", """{"error":"Payload too large"}""")
            emitIncoming(request.method.ifBlank { "HTTP" }, request.path.ifBlank { "/" }, peerIp, 413, "Rejected: payload exceeded 2 MB limit", false)
            return
          }
          400 -> {
            writeJsonResponse(output, 400, "Bad Request", """{"error":"Malformed HTTP request"}""")
            emitIncoming(request.method.ifBlank { "HTTP" }, request.path.ifBlank { "/" }, peerIp, 400, "Rejected: malformed HTTP request", false)
            return
          }
        }

        val path = request.path.substringBefore('?')
        if (peerIp.isNotBlank() && peerIp != "127.0.0.1" && peerIp != "::1") {
          onPeerSeen(peerIp)
        }
        if (request.method == "GET" && path == "/api/v1/health") {
          val body = JSONObject().apply {
            put("app", "Cadence")
            put("protocolVersion", SyncPayloadDto.PROTOCOL_VERSION)
            put("platform", "android")
            put("requiresAuth", true)
            put("port", boundPort)
          }.toString()
          writeJsonResponse(output, 200, "OK", body)
          emitIncoming("GET", path, peerIp, 200, "Desktop checked health", true)
          return
        }

        val expectedToken = tokenProvider().trim()
        if (expectedToken.isEmpty() || !isAuthorized(request.headers, expectedToken)) {
          writeJsonResponse(output, 401, "Unauthorized", """{"error":"Invalid or missing pairing token"}""")
          emitIncoming(request.method, path, peerIp, 401, "Rejected: Bearer pairing key mismatch", false)
          return
        }

        when {
          request.method == "GET" && path == "/api/v1/snapshot" -> {
            val snapshot = onGetSnapshot()
            val body = SyncProtocolCodec.encodeSyncPayload(snapshot, localFallbacksProvider())
            writeJsonResponse(output, 200, "OK", body)
            emitIncoming("GET", path, peerIp, 200, "Desktop pulled ${snapshot.tasks.size}T/${snapshot.timeBlocks.size}B/${snapshot.journalEntries.size}J", true)
          }
          request.method == "POST" && path == "/api/v1/sync" -> {
            val decoded = SyncProtocolCodec.decodeSyncPayload(request.body)
            val incoming = decoded.getOrElse { err ->
              val msg = err.localizedMessage ?: "Invalid sync JSON payload"
              val errorJson = JSONObject().apply {
                put("error", msg)
              }.toString()
              writeJsonResponse(output, 400, "Bad Request", errorJson)
              emitIncoming("POST", path, peerIp, 400, "Rejected invalid JSON: $msg", false)
              return
            }
            val merged = onSyncExchange(incoming)
            val responseBody = SyncProtocolCodec.encodeSyncPayload(merged, localFallbacksProvider())
            writeJsonResponse(output, 200, "OK", responseBody)
            emitIncoming(
              "POST",
              path,
              peerIp,
              200,
              "Synced with desktop (${merged.tasks.size}T · ${merged.timeBlocks.size}B · ${merged.journalEntries.size}J)",
              true,
            )
          }
          else -> {
            writeJsonResponse(output, 404, "Not Found", """{"error":"Unknown endpoint"}""")
            emitIncoming(request.method, path, peerIp, 404, "Unknown route $path", false)
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Error handling LAN sync connection", e)
        emitIncoming("HTTP", "/api/v1/sync", peerIp, 500, "Server error: ${e.localizedMessage ?: "sync failed"}", false)
        try {
          writeJsonResponse(output, 500, "Internal Server Error", """{"error":"Sync failed"}""")
        } catch (_: Exception) {
        }
      }
    }
  }

  private fun emitIncoming(
    method: String,
    path: String,
    peerIp: String,
    statusCode: Int,
    summary: String,
    isSuccess: Boolean,
  ) {
    onActivityEvent(
      SyncActivityEntry(
        timestampMillis = System.currentTimeMillis(),
        direction = SyncActivityDirection.INCOMING,
        endpoint = "$method $path",
        peerAddress = peerIp,
        statusCode = statusCode,
        summary = summary,
        isSuccess = isSuccess,
      )
    )
  }

  private fun isAuthorized(headers: Map<String, String>, expectedToken: String): Boolean {
    val authHeader = headers["authorization"].orEmpty().trim()
    val bearerToken = if (authHeader.startsWith("Bearer ", ignoreCase = true)) {
      authHeader.substring(7).trim()
    } else ""
    val headerToken = headers["x-cadence-token"].orEmpty().trim()
    val supplied = bearerToken.ifEmpty { headerToken }.uppercase(Locale.US)
    val expectedNormalized = expectedToken.trim().uppercase(Locale.US)
    if (supplied.isEmpty() || expectedNormalized.isEmpty()) return false
    return MessageDigest.isEqual(
      supplied.toByteArray(Charsets.UTF_8),
      expectedNormalized.toByteArray(Charsets.UTF_8),
    )
  }

  private data class ParsedHttpRequest(
    val method: String = "",
    val path: String = "",
    val headers: Map<String, String> = emptyMap(),
    val body: String = "",
    val statusError: Int = 0,
  )

  private fun readHttpRequest(input: BufferedInputStream): ParsedHttpRequest? {
    val headerBytes = ByteArrayOutputStream()
    var prev3 = -1
    var prev2 = -1
    var prev1 = -1
    var headerComplete = false

    while (headerBytes.size() < MAX_HEADER_BYTES) {
      val b = input.read()
      if (b == -1) break
      headerBytes.write(b)
      if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
        headerComplete = true
        break
      }
      prev3 = prev2
      prev2 = prev1
      prev1 = b
    }

    if (headerBytes.size() == 0) return null
    if (!headerComplete) return ParsedHttpRequest(statusError = 400)

    val rawHeader = headerBytes.toString(Charsets.UTF_8.name())
    val lines = rawHeader.split("\r\n").filter { it.isNotEmpty() }
    if (lines.isEmpty()) return ParsedHttpRequest(statusError = 400)

    val requestParts = lines.first().split(' ')
    if (requestParts.size < 2) return ParsedHttpRequest(statusError = 400)
    val method = requestParts[0].trim().uppercase()
    val path = requestParts[1].trim()

    val headers = linkedMapOf<String, String>()
    for (i in 1 until lines.size) {
      val colon = lines[i].indexOf(':')
      if (colon > 0) {
        val name = lines[i].substring(0, colon).trim().lowercase()
        val value = lines[i].substring(colon + 1).trim()
        headers[name] = value
      }
    }

    val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
    if (contentLength < 0) return ParsedHttpRequest(statusError = 400)
    if (contentLength > MAX_BODY_BYTES) return ParsedHttpRequest(statusError = 413)

    val bodyText = if (contentLength > 0) {
      val buffer = ByteArray(contentLength)
      var totalRead = 0
      while (totalRead < contentLength) {
        val read = input.read(buffer, totalRead, contentLength - totalRead)
        if (read == -1) return ParsedHttpRequest(statusError = 400)
        totalRead += read
      }
      String(buffer, Charsets.UTF_8)
    } else ""

    return ParsedHttpRequest(
      method = method,
      path = path,
      headers = headers,
      body = bodyText,
    )
  }

  private fun writeJsonResponse(
    output: OutputStream,
    code: Int,
    reason: String,
    jsonBody: String,
  ) {
    val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
    val header = buildString {
      append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
      append("Content-Type: application/json; charset=utf-8\r\n")
      append("Content-Length: ").append(bodyBytes.size).append("\r\n")
      append("Cache-Control: no-store\r\n")
      append("Connection: close\r\n")
      append("\r\n")
    }.toByteArray(Charsets.US_ASCII)

    output.write(header)
    output.write(bodyBytes)
    output.flush()
  }

  companion object {
    private const val TAG = "LanSyncServer"
    private const val SOCKET_TIMEOUT_MS = 10_000
    private const val MAX_HEADER_BYTES = 16 * 1024
    private const val MAX_BODY_BYTES = 4 * 1024 * 1024
  }
}
