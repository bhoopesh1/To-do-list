package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class JournalMood(
  val label: String,
  val subtitle: String,
) {
  RADIANT("Radiant", "Inspired & thriving"),
  GOOD("Good", "Steady & positive"),
  CALM("Calm", "Grounded & clear"),
  REFLECTIVE("Reflective", "Thoughtful & quiet"),
  TIRED("Tired", "Low battery"),
  STRESSED("Stressed", "Heavy & tense"),
  OTHER("Other", "Custom mood");

  companion object {
    val PRESET_MOODS: List<JournalMood> = listOf(RADIANT, GOOD, CALM, REFLECTIVE, TIRED, STRESSED)

    fun fromRaw(raw: String?): JournalMood =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CALM

    fun normalizeCustomLabel(raw: String?): String {
      val trimmed = raw?.trim()?.replace(Regex("\\s+"), " ")?.take(JournalEntryItem.MAX_CUSTOM_MOOD_LENGTH).orEmpty()
      if (trimmed.isEmpty()) return ""
      return trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    fun resolveLabel(mood: JournalMood, customMood: String? = null): String {
      if (mood == OTHER) {
        val clean = customMood?.trim().orEmpty()
        return clean.ifEmpty { OTHER.label }
      }
      return mood.label
    }
  }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class JournalEntryItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val dayKey: String = "",
  val title: String = "",
  val content: String = "",
  val mood: String = JournalMood.CALM.name,
  val customMood: String? = null,
  val energyLevel: Int = 3,
  val gratitude: String = "",
  val promptQuestion: String = "",
  val promptAnswer: String = "",
  val tags: List<String> = emptyList(),
  val pinned: Boolean = false,
  val aimId: String? = null,
  val milestoneId: String? = null,
  val taskId: String? = null,
  val subtaskId: String? = null,
  val progressPercent: Int? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val moodTier: JournalMood
    get() = JournalMood.fromRaw(mood)

  val resolvedMoodLabel: String
    get() = JournalMood.resolveLabel(moodTier, customMood)

  val wordCount: Int
    get() = countWords(title) + countWords(content) + countWords(gratitude) + countWords(promptAnswer)

  companion object {
    const val MAX_TITLE_LENGTH = 140
    const val MAX_CONTENT_LENGTH = 5000
    const val MAX_CUSTOM_MOOD_LENGTH = 32
    const val MAX_CUSTOM_MOODS = 30
    const val MAX_GRATITUDE_LENGTH = 600
    const val MAX_PROMPT_QUESTION_LENGTH = 220
    const val MAX_PROMPT_ANSWER_LENGTH = 1500
    const val MAX_TAGS = 10
    const val MAX_TAG_LENGTH = 24
    val DEFAULT_TAGS = listOf(
      "Focus",
      "Gratitude",
      "Wins",
      "Clarity",
      "Mindset",
      "Health",
      "Work",
      "Evening",
    )

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun countWords(text: String): Int {
      val trimmed = text.trim()
      if (trimmed.isEmpty()) return 0
      return trimmed.split(WHITESPACE_REGEX).size
    }
  }
}

object JournalPrompts {
  val ALL_PROMPTS = listOf(
    "What gave you the most energy today?",
    "What is one small win worth celebrating from today?",
    "What felt heavy today, and what can you gently set down tonight?",
    "Who or what made your day noticeably brighter?",
    "Where did you spend your best focus, and how did it feel?",
    "What surprised you or shifted your perspective today?",
    "If you could repeat one moment from today, which one would it be?",
    "What single priority deserves your calm attention tomorrow?",
    "What did your mind or body ask for today?",
    "What lesson did a friction point teach you today?",
    "What are you quietly proud of handling well recently?",
    "What conversation or idea lingered with you today?",
    "How did you protect your peace or boundaries today?",
    "What would make tomorrow feel lighter and more intentional?",
  )

  fun promptForDay(dayKey: String, offset: Int = 0): String {
    val parsed = TimeBlockFormatters.parseDayKey(dayKey)
    val baseIndex = if (parsed != null) {
      kotlin.math.abs(parsed.first * 372 + parsed.second * 31 + parsed.third)
    } else {
      0
    }
    val idx = ((baseIndex + offset) % ALL_PROMPTS.size + ALL_PROMPTS.size) % ALL_PROMPTS.size
    return ALL_PROMPTS[idx]
  }
}

@Immutable
data class JournalMetrics(
  val totalEntries: Int = 0,
  val currentStreak: Int = 0,
  val longestStreak: Int = 0,
  val entriesThisWeek: Int = 0,
  val hasTodayEntry: Boolean = false,
  val averageEnergy: Float = 0f,
  val totalWords: Int = 0,
  val pinnedCount: Int = 0,
  val moodCounts: Map<JournalMood, Int> = emptyMap(),
)

object JournalMetricsCalculator {
  fun computeMetrics(
    entries: List<JournalEntryItem>,
    todayKey: String = TimeBlockFormatters.dayKeyForMillis(),
  ): JournalMetrics {
    if (entries.isEmpty()) return JournalMetrics()

    val distinctDays = entries.mapNotNull { entry ->
      entry.dayKey.takeIf { TimeBlockFormatters.parseDayKey(it) != null }
    }.toHashSet()

    val hasTodayEntry = todayKey in distinctDays
    val yesterdayKey = TimeBlockFormatters.shiftDayKey(todayKey, -1)

    // Current streak counts back from today if journaled today, otherwise from yesterday
    var currentStreak = 0
    val anchorKey = when {
      todayKey in distinctDays -> todayKey
      yesterdayKey in distinctDays -> yesterdayKey
      else -> null
    }
    if (anchorKey != null) {
      var cursor: String = anchorKey
      while (cursor in distinctDays) {
        currentStreak++
        cursor = TimeBlockFormatters.shiftDayKey(cursor, -1)
      }
    }

    // Longest streak over all distinct recorded dayKeys
    val sortedEpochDays = distinctDays.mapNotNull { key ->
      val (y, m, d) = TimeBlockFormatters.parseDayKey(key) ?: return@mapNotNull null
      epochDay(y, m, d)
    }.sorted()
    var longestStreak = 0
    var running = 0
    var prevEpoch: Long? = null
    for (epoch in sortedEpochDays) {
      running = if (prevEpoch != null && epoch == prevEpoch + 1L) running + 1 else 1
      if (running > longestStreak) longestStreak = running
      prevEpoch = epoch
    }

    val parsedToday = TimeBlockFormatters.parseDayKey(todayKey)
    val weekStartKey = if (parsedToday != null) {
      val cal = java.util.Calendar.getInstance().apply {
        set(parsedToday.first, parsedToday.second, parsedToday.third, 12, 0, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }
      val offset = cal.get(java.util.Calendar.DAY_OF_WEEK) - java.util.Calendar.SUNDAY
      TimeBlockFormatters.shiftDayKey(todayKey, -offset)
    } else {
      TimeBlockFormatters.shiftDayKey(todayKey, -6)
    }
    val weekEndKey = TimeBlockFormatters.shiftDayKey(weekStartKey, 6)
    val entriesThisWeek = entries.count { it.dayKey in weekStartKey..weekEndKey }

    val moodCounts = entries.groupingBy { it.moodTier }.eachCount()
    val avgEnergy = entries.map { it.energyLevel.coerceIn(1, 5) }.average().toFloat()
    val totalWords = entries.sumOf { it.wordCount }
    val pinnedCount = entries.count { it.pinned }

    return JournalMetrics(
      totalEntries = entries.size,
      currentStreak = currentStreak,
      longestStreak = longestStreak,
      entriesThisWeek = entriesThisWeek,
      hasTodayEntry = hasTodayEntry,
      averageEnergy = avgEnergy,
      totalWords = totalWords,
      pinnedCount = pinnedCount,
      moodCounts = moodCounts,
    )
  }

  fun filterAndSortEntries(
    entries: List<JournalEntryItem>,
    selectedMood: JournalMood? = null,
    pinnedOnly: Boolean = false,
    searchQuery: String = "",
  ): List<JournalEntryItem> {
    val cleanQuery = searchQuery.trim().lowercase()
    return entries.filter { entry ->
      val moodMatch = selectedMood == null || entry.moodTier == selectedMood
      val pinMatch = !pinnedOnly || entry.pinned
      val queryMatch = cleanQuery.isEmpty() ||
        entry.title.lowercase().contains(cleanQuery) ||
        entry.content.lowercase().contains(cleanQuery) ||
        entry.gratitude.lowercase().contains(cleanQuery) ||
        entry.promptQuestion.lowercase().contains(cleanQuery) ||
        entry.promptAnswer.lowercase().contains(cleanQuery) ||
        entry.customMood?.lowercase()?.contains(cleanQuery) == true ||
        entry.tags.any { it.lowercase().contains(cleanQuery) } ||
        entry.dayKey.contains(cleanQuery)
      moodMatch && pinMatch && queryMatch
    }.sortedWith(
      compareByDescending<JournalEntryItem> { it.pinned }
        .thenByDescending { it.dayKey }
        .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
    )
  }

  private fun epochDay(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
      set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis / 86_400_000L
  }
}
