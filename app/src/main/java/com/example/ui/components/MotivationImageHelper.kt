package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.data.model.MotivationItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses a user-selected Photo Picker image into a compact base64 JPEG data URL
 * guaranteed to fit within Firestore's document size budget and desktop sync rules
 * (target <= 220KB, hard max <= 260KB).
 */
object MotivationImageHelper {
  private val MAX_DIMENSIONS = intArrayOf(1024, 800, 640, 480)
  private val JPEG_QUALITIES = intArrayOf(82, 72, 60, 50, 40, 32)

  suspend fun compressUriToDataUrl(context: Context, uri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: error("Unable to read selected image.")

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        require(srcW > 0 && srcH > 0) { "Selected file is not a valid image." }

        val longest = max(srcW, srcH)
        var inSampleSize = 1
        while (longest / inSampleSize > 1280) {
          inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
          this.inSampleSize = inSampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Unable to decode image.")

        try {
          var bestDataUrl: String? = null
          for (maxDim in MAX_DIMENSIONS) {
            val scale = if (max(decoded.width, decoded.height) > maxDim) {
              maxDim.toFloat() / max(decoded.width, decoded.height).toFloat()
            } else 1f
            val targetW = max(1, (decoded.width * scale).roundToInt())
            val targetH = max(1, (decoded.height * scale).roundToInt())
            val scaled = if (targetW != decoded.width || targetH != decoded.height) {
              Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            } else {
              decoded
            }
            try {
              for (quality in JPEG_QUALITIES) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                val dataUrl = "data:image/jpeg;base64,$b64"
                bestDataUrl = dataUrl
                if (dataUrl.length <= MotivationItem.TARGET_IMAGE_DATA_URL_LENGTH) {
                  return@runCatching dataUrl
                }
              }
            } finally {
              if (scaled !== decoded) scaled.recycle()
            }
          }
          val finalUrl = bestDataUrl ?: error("Failed to encode image.")
          require(finalUrl.length <= MotivationItem.MAX_IMAGE_DATA_URL_LENGTH) {
            "Image is too large even after compression. Please pick a smaller image."
          }
          finalUrl
        } finally {
          decoded.recycle()
        }
      }
    }

  fun decodeDataUrlToBitmap(dataUrl: String?): Bitmap? {
    if (dataUrl.isNullOrBlank()) return null
    val commaIdx = dataUrl.indexOf(',')
    if (commaIdx <= 0 || commaIdx >= dataUrl.lastIndex) return null
    return runCatching {
      val b64 = dataUrl.substring(commaIdx + 1)
      val bytes = Base64.decode(b64, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
  }
}
