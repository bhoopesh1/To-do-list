package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class AimHorizon(
  val label: String,
  val shortLabel: String,
  val sortRank: Int,
) {
  THIS_MONTH("This Month", "1M", 0),
  QUARTER("Quarterly", "Quarter", 1),
  SIX_MONTHS("6 Months", "6M", 2),
  THIS_YEAR("Annual", "Year", 3),
  LONG_TERM("Long-Term", "Multi-Yr", 4);

  companion object {
    fun fromRaw(raw: String?): AimHorizon {
      if (raw.isNullOrBlank()) return QUARTER
      return entries.firstOrNull {
        it.name.equals(raw, ignoreCase = true) ||
          it.label.equals(raw, ignoreCase = true) ||
          it.shortLabel.equals(raw, ignoreCase = true)
      } ?: when (raw.trim().lowercase(Locale.US)) {
        "month", "monthly" -> THIS_MONTH
        "quarter", "3m", "3_months" -> QUARTER
        "6m", "six_months", "half_year" -> SIX_MONTHS
        "year", "yearly", "annual", "1y" -> THIS_YEAR
        "multi_year", "multi-year", "longterm", "long_term" -> LONG_TERM
        else -> QUARTER
      }
    }
  }
}

enum class AimStatus(
  val label: String,
  val sortRank: Int,
) {
  ACTIVE("Active", 0),
  PAUSED("Paused", 1),
  COMPLETED("Completed", 2),
  ARCHIVED("Archived", 3);

  companion object {
    fun fromRaw(raw: String?): AimStatus {
      if (raw.isNullOrBlank()) return ACTIVE
      return entries.firstOrNull {
        it.name.equals(raw, ignoreCase = true) ||
          it.label.equals(raw, ignoreCase = true)
      } ?: ACTIVE
    }
  }
}

enum class AimsViewMode(val label: String) {
  BY_CATEGORY("By Category"),
  ALL("All"),
}

@Immutable
@Keep
@IgnoreExtraProperties
data class AimMilestoneItem(
  val id: String = "",
  val title: String = "",
  val completed: Boolean = false,
) {
  companion object {
    const val MAX_ID_LENGTH = 64
    const val MAX_TITLE_LENGTH = 120
  }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class AimItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val description: String = "",
  val category: String = TaskItem.DEFAULT_CATEGORIES.first(),
  val horizon: String = AimHorizon.QUARTER.name,
  val status: String = AimStatus.ACTIVE.name,
  val targetAtMillis: Long? = null,
  val milestones: List<AimMilestoneItem> = emptyList(),
  val completedAtMillis: Long? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val horizonTier: AimHorizon
    get() = AimHorizon.fromRaw(horizon)

  val statusTier: AimStatus
    get() = AimStatus.fromRaw(status)

  val isActive: Boolean
    get() = statusTier == AimStatus.ACTIVE

  val isCompleted: Boolean
    get() = statusTier == AimStatus.COMPLETED

  val hasMilestones: Boolean
    get() = milestones.isNotEmpty()

  val completedMilestoneCount: Int
    get() = milestones.count { it.completed }

  val milestoneProgress: Float
    get() = when {
      milestones.isNotEmpty() -> (completedMilestoneCount.toFloat() / milestones.size.toFloat()).coerceIn(0f, 1f)
      isCompleted -> 1f
      else -> 0f
    }

  val milestoneProgressPercent: Int
    get() = (milestoneProgress * 100f).roundToInt().coerceIn(0, 100)

  companion object {
    val DEFAULT_CATEGORIES = TaskItem.DEFAULT_CATEGORIES
    const val MAX_TITLE_LENGTH = 140
    const val MAX_DESCRIPTION_LENGTH = 2000
    const val MAX_CATEGORY_LENGTH = 40
    const val MAX_MILESTONES = 30
    const val MAX_MILESTONE_TITLE_LENGTH = AimMilestoneItem.MAX_TITLE_LENGTH

    fun reorderMilestone(
      milestones: List<AimMilestoneItem>,
      fromIndex: Int,
      toIndex: Int,
    ): List<AimMilestoneItem> {
      if (fromIndex == toIndex) return milestones
      if (fromIndex !in milestones.indices || toIndex !in milestones.indices) return milestones
      val mutable = milestones.toMutableList()
      val moved = mutable.removeAt(fromIndex)
      mutable.add(toIndex, moved)
      return mutable
    }
  }
}

@Immutable
data class AimLinkedStats(
  val activeTasks: Int = 0,
  val completedTasks: Int = 0,
  val totalTasks: Int = 0,
  val blockCount: Int = 0,
  val blockMinutes: Int = 0,
)

@Immutable
data class AimCategoryGroup(
  val category: String,
  val aims: List<AimItem>,
  val activeCount: Int,
  val completedCount: Int,
)

@Immutable
data class AimDashboardMetrics(
  val activeCount: Int = 0,
  val pausedCount: Int = 0,
  val completedCount: Int = 0,
  val totalCount: Int = 0,
  val averageMilestoneProgress: Float = 0f,
  val linkedActiveTasksCount: Int = 0,
  val spotlightAims: List<AimItem> = emptyList(),
)

object AimMetricsCalculator {

  fun filterAndSortAims(
    aims: List<AimItem>,
    selectedStatus: AimStatus? = null,
    selectedCategory: String? = null,
    selectedHorizon: AimHorizon? = null,
    searchQuery: String = "",
  ): List<AimItem> {
    val cleanQuery = searchQuery.trim().lowercase(Locale.getDefault())
    return aims
      .asSequence()
      .filter { aim ->
        if (selectedStatus != null) {
          aim.statusTier == selectedStatus
        } else {
          // By default hide archived goals unless explicitly filtered or searched.
          cleanQuery.isNotEmpty() || aim.statusTier != AimStatus.ARCHIVED
        }
      }
      .filter { aim ->
        selectedCategory == null || aim.category.equals(selectedCategory, ignoreCase = true)
      }
      .filter { aim ->
        selectedHorizon == null || aim.horizonTier == selectedHorizon
      }
      .filter { aim ->
        cleanQuery.isEmpty() ||
          aim.title.lowercase(Locale.getDefault()).contains(cleanQuery) ||
          aim.description.lowercase(Locale.getDefault()).contains(cleanQuery) ||
          aim.category.lowercase(Locale.getDefault()).contains(cleanQuery) ||
          aim.milestones.any { it.title.lowercase(Locale.getDefault()).contains(cleanQuery) }
      }
      .sortedWith(
        compareBy<AimItem>(
          { it.statusTier.sortRank },
          { it.targetAtMillis ?: Long.MAX_VALUE },
          { it.horizonTier.sortRank },
          { -(it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L) },
          { it.title.lowercase(Locale.getDefault()) },
        ),
      )
      .toList()
  }

  fun groupByCategory(aims: List<AimItem>): List<AimCategoryGroup> {
    if (aims.isEmpty()) return emptyList()
    val grouped = linkedMapOf<String, MutableList<AimItem>>()
    aims.forEach { aim ->
      val key = aim.category.trim().ifEmpty { TaskItem.DEFAULT_CATEGORIES.first() }
      grouped.getOrPut(key) { mutableListOf() }.add(aim)
    }
    val preferredOrder = TaskItem.DEFAULT_CATEGORIES.withIndex().associate { it.value.lowercase(Locale.US) to it.index }
    return grouped.entries
      .sortedWith(
        compareBy<Map.Entry<String, MutableList<AimItem>>>(
          { preferredOrder[it.key.lowercase(Locale.US)] ?: Int.MAX_VALUE },
          { it.key.lowercase(Locale.getDefault()) },
        ),
      )
      .map { (category, list) ->
        AimCategoryGroup(
          category = category,
          aims = list,
          activeCount = list.count { it.statusTier == AimStatus.ACTIVE },
          completedCount = list.count { it.statusTier == AimStatus.COMPLETED },
        )
      }
  }

  fun computeLinkedStats(
    aims: List<AimItem>,
    tasks: List<TaskItem>,
    blocks: List<TimeBlockItem>,
  ): Map<String, AimLinkedStats> {
    if (aims.isEmpty()) return emptyMap()
    val tasksByAim = tasks.filter { !it.aimId.isNullOrBlank() }.groupBy { it.aimId!! }
    val taskAimByTaskId = tasks.mapNotNull { task ->
      val cleanAimId = task.aimId?.takeIf { it.isNotBlank() }
      if (cleanAimId != null) task.id to cleanAimId else null
    }.toMap()
    val blocksByAim = mutableMapOf<String, MutableList<TimeBlockItem>>()
    blocks.forEach { block ->
      val resolvedAimId = block.aimId?.takeIf { it.isNotBlank() }
        ?: block.linkedTaskId?.let { taskAimByTaskId[it] }
      if (!resolvedAimId.isNullOrBlank()) {
        blocksByAim.getOrPut(resolvedAimId) { mutableListOf() }.add(block)
      }
    }

    return aims.associate { aim ->
      val linkedTasks = tasksByAim[aim.id].orEmpty()
      val linkedBlocks = blocksByAim[aim.id].orEmpty()
      val completedTasks = linkedTasks.count { it.completed }
      aim.id to AimLinkedStats(
        activeTasks = linkedTasks.size - completedTasks,
        completedTasks = completedTasks,
        totalTasks = linkedTasks.size,
        blockCount = linkedBlocks.size,
        blockMinutes = linkedBlocks.sumOf { it.durationMinutes.coerceAtLeast(0) },
      )
    }
  }

  fun computeDashboardMetrics(
    aims: List<AimItem>,
    tasks: List<TaskItem>,
    blocks: List<TimeBlockItem>,
  ): AimDashboardMetrics {
    val activeAims = aims.filter { it.statusTier == AimStatus.ACTIVE }
    val pausedCount = aims.count { it.statusTier == AimStatus.PAUSED }
    val completedCount = aims.count { it.statusTier == AimStatus.COMPLETED }
    val progressPool = activeAims.filter { it.hasMilestones }
    val averageProgress = if (progressPool.isEmpty()) {
      0f
    } else {
      progressPool.sumOf { it.milestoneProgress.toDouble() }.toFloat() / progressPool.size.toFloat()
    }
    val activeAimIds = activeAims.map { it.id }.toSet()
    val linkedActiveTasksCount = tasks.count { !it.completed && it.aimId in activeAimIds }
    val statsByAim = computeLinkedStats(activeAims, tasks, blocks)
    val spotlight = activeAims
      .sortedWith(
        compareBy<AimItem>(
          { it.targetAtMillis ?: Long.MAX_VALUE },
          { it.horizonTier.sortRank },
          { -(statsByAim[it.id]?.activeTasks ?: 0) },
          { -it.milestoneProgressPercent },
        ),
      )
      .take(4)

    return AimDashboardMetrics(
      activeCount = activeAims.size,
      pausedCount = pausedCount,
      completedCount = completedCount,
      totalCount = aims.size,
      averageMilestoneProgress = averageProgress,
      linkedActiveTasksCount = linkedActiveTasksCount,
      spotlightAims = spotlight,
    )
  }

  fun exportAimsAsJson(
    aims: List<AimItem>,
    linkedStats: Map<String, AimLinkedStats> = emptyMap(),
    exportedAtMillis: Long = System.currentTimeMillis(),
  ): String {
    val root = JSONObject().apply {
      put("app", "Cadence")
      put("exportVersion", 1)
      put("exportedAtMillis", exportedAtMillis)
      put("count", aims.size)
      put(
        "aims",
        JSONArray().apply {
          aims.forEach { aim ->
            val stats = linkedStats[aim.id]
            put(
              JSONObject().apply {
                put("id", aim.id)
                put("title", aim.title)
                put("description", aim.description)
                put("category", aim.category)
                put("horizon", aim.horizonTier.name)
                put("status", aim.statusTier.name)
                if (aim.targetAtMillis != null) put("targetAtMillis", aim.targetAtMillis)
                if (aim.completedAtMillis != null) put("completedAtMillis", aim.completedAtMillis)
                put("milestoneProgressPercent", aim.milestoneProgressPercent)
                put(
                  "milestones",
                  JSONArray().apply {
                    aim.milestones.forEach { milestone ->
                      put(
                        JSONObject().apply {
                          put("id", milestone.id)
                          put("title", milestone.title)
                          put("completed", milestone.completed)
                        },
                      )
                    }
                  },
                )
                if (stats != null) {
                  put("linkedActiveTasks", stats.activeTasks)
                  put("linkedCompletedTasks", stats.completedTasks)
                  put("linkedBlockMinutes", stats.blockMinutes)
                }
              },
            )
          }
        },
      )
    }
    return root.toString(2)
  }

  fun exportAimsAsMarkdown(
    aims: List<AimItem>,
    linkedStats: Map<String, AimLinkedStats> = emptyMap(),
  ): String {
    if (aims.isEmpty()) return "# Cadence Aims\n\nNo aims recorded yet."
    val dateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    val groups = groupByCategory(aims)
    return buildString {
      appendLine("# Cadence Aims (${aims.size})")
      appendLine()
      groups.forEach { group ->
        appendLine("## ${group.category} (${group.aims.size})")
        group.aims.forEach { aim ->
          val statusText = aim.statusTier.label
          val horizonText = aim.horizonTier.label
          val targetText = aim.targetAtMillis?.let { " · Target ${dateFmt.format(Date(it))}" }.orEmpty()
          val stats = linkedStats[aim.id]
          val statsText = if (stats != null && (stats.totalTasks > 0 || stats.blockCount > 0)) {
            " · ${stats.activeTasks} active / ${stats.completedTasks} done tasks · ${TimeBlockDuration.formatMinutes(stats.blockMinutes.coerceAtLeast(0))} blocked"
          } else {
            ""
          }
          appendLine("### ${aim.title} [$statusText · $horizonText$targetText]")
          if (aim.description.isNotBlank()) {
            appendLine(aim.description.trim())
          }
          if (aim.hasMilestones) {
            appendLine("Progress: ${aim.completedMilestoneCount}/${aim.milestones.size} (${aim.milestoneProgressPercent}%)$statsText")
            aim.milestones.forEach { m ->
              appendLine(if (m.completed) "- [x] ${m.title}" else "- [ ] ${m.title}")
            }
          } else if (statsText.isNotEmpty()) {
            appendLine("Linked:$statsText")
          }
          appendLine()
        }
      }
    }.trimEnd()
  }
}
