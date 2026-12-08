package com.example.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocketFactory

class LanSyncClient {

  suspend fun checkHealth(rawPeerUrl: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val endpoint = SyncProtocolCodec.validateLocalPeerUrl(rawPeerUrl).getOrThrow()
      val response = executeHttpRequest(
        endpoint = endpoint,
        method = "GET",
        path = "/api/v1/health",
        token = null,
        body = null,
      )
      require(response.statusCode in 200..299) {
        "Desktop responded with HTTP ${response.statusCode}"
      }
      response.body
    }
  }

  suspend fun exchangeSync(
    rawPeerUrl: String,
    pairingToken: String,
    outgoingPayload: SyncPayloadDto,
  ): Result<SyncPayloadDto> = withContext(Dispatchers.IO) {
    runCatching {
      val endpoint = SyncProtocolCodec.validateLocalPeerUrl(rawPeerUrl).getOrThrow()
      require(pairingToken.isNotBlank()) { "Pairing key is missing." }
      val encodedBody = SyncProtocolCodec.encodeSyncPayload(outgoingPayload)
      val response = executeHttpRequest(
        endpoint = endpoint,
        method = "POST",
        path = "/api/v1/sync",
        token = pairingToken.trim(),
        body = encodedBody,
      )
      when (response.statusCode) {
        in 200..299 -> Unit
        401 -> error("Pairing key rejected by desktop app (HTTP 401).")
        else -> error("Desktop sync error (HTTP ${response.statusCode}).")
      }
      SyncProtocolCodec.decodeSyncPayload(response.body).getOrThrow()
    }
  }

  private data class HttpResponseFrame(
    val statusCode: Int,
    val body: String,
  )

  private fun executeHttpRequest(
    endpoint: ValidatedPeerEndpoint,
    method: String,
    path: String,
    token: String?,
    body: String?,
  ): HttpResponseFrame {
    val socket = if (endpoint.scheme == "https") {
      SSLSocketFactory.getDefault().createSocket()
    } else {
      Socket()
    }

    return socket.use { sock ->
      sock.connect(InetSocketAddress(endpoint.host, endpoint.port), CONNECT_TIMEOUT_MS)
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
    private const val READ_TIMEOUT_MS = 8_000
    private const val MAX_HEADER_BYTES = 16 * 1024
    private const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
  }
}
