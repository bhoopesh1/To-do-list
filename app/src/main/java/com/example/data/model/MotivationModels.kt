package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Immutable
@Keep
@IgnoreExtraProperties
data class MotivationItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val body: String = "",
  val imageDataUrl: String? = null,
  val imageUrl: String? = null,
  val slotOrder: Int = 0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val hasImage: Boolean
    get() = !imageDataUrl.isNullOrBlank() || !imageUrl.isNullOrBlank()

  val displayImageSource: String?
    get() = imageDataUrl?.takeIf { it.isNotBlank() } ?: imageUrl?.takeIf { it.isNotBlank() }

  companion object {
    const val MAX_ITEMS = 3
    const val MAX_TITLE_LENGTH = 100
    const val MAX_BODY_LENGTH = 1000
    const val MAX_IMAGE_DATA_URL_LENGTH = 260_000
    const val TARGET_IMAGE_DATA_URL_LENGTH = 220_000
    const val MAX_IMAGE_URL_LENGTH = 1000
    const val DEFAULT_LABEL = "Motivation"
    const val MAX_LABEL_LENGTH = 32

    private val DATA_URL_REGEX = Regex("^data:image/(jpeg|jpg|webp|png);base64,[A-Za-z0-9+/=]+$")
    private val HTTP_URL_REGEX = Regex("^https?://.+", RegexOption.IGNORE_CASE)

    fun isValidImageDataUrl(raw: String?): Boolean {
      if (raw.isNullOrBlank()) return false
      return raw.length <= MAX_IMAGE_DATA_URL_LENGTH && DATA_URL_REGEX.matches(raw)
    }

    fun sanitizeImageDataUrl(raw: String?): String? {
      val trimmed = raw?.trim().orEmpty()
      return trimmed.takeIf { isValidImageDataUrl(it) }
    }

    fun isValidImageUrl(raw: String?): Boolean {
      if (raw.isNullOrBlank()) return false
      val trimmed = raw.trim()
      return trimmed.length <= MAX_IMAGE_URL_LENGTH && HTTP_URL_REGEX.matches(trimmed)
    }

    fun sanitizeImageUrl(raw: String?): String? {
      val trimmed = raw?.trim().orEmpty()
      return trimmed.takeIf { isValidImageUrl(it) }
    }

    fun normalizeLabel(raw: String?): String {
      val clean = raw?.trim()?.replace(Regex("\\s+"), " ")?.take(MAX_LABEL_LENGTH).orEmpty()
      return clean.ifEmpty { DEFAULT_LABEL }
    }

    fun capAndSort(items: List<MotivationItem>): List<MotivationItem> {
      val deduped = LinkedHashMap<String, MotivationItem>()
      for (item in items) {
        if (item.id.isBlank() || item.title.isBlank()) continue
        val prev = deduped[item.id]
        val prevTs = prev?.updatedAt?.toDate()?.time ?: 0L
        val curTs = item.updatedAt?.toDate()?.time ?: 0L
        if (prev == null || curTs >= prevTs) {
          deduped[item.id] = item
        }
      }
      return deduped.values
        .sortedWith(
          compareByDescending<MotivationItem> { it.updatedAt?.toDate()?.time ?: 0L }
            .thenBy { it.slotOrder },
        )
        .take(MAX_ITEMS)
        .sortedWith(
          compareBy<MotivationItem> { it.slotOrder }
            .thenBy { it.createdAt?.toDate()?.time ?: 0L },
        )
    }
  }
}
