package com.example.sync

import com.example.data.model.AimHorizon
import com.example.data.model.AimItem
import com.example.data.model.AimMilestoneItem
import com.example.data.model.AimStatus
import com.example.data.model.JournalEntryItem
import com.example.data.model.JournalMood
import com.example.data.model.LedgerEntryItem
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerInterestPeriod
import com.example.data.model.LedgerInterestType
import com.example.data.model.LedgerItemKind
import com.example.data.model.LedgerMathCalculator
import com.example.data.model.LedgerPaymentCycle
import com.example.data.model.LedgerStatus
import com.example.data.model.MotivationItem
import com.example.data.model.SubtaskItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TimeBlockFormatters
import com.example.data.model.TimeBlockItem
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.URI
import java.util.Calendar
import java.util.Date

data class ValidatedPeerEndpoint(
  val scheme: String,
  val host: String,
  val port: Int,
  val baseUrl: String,
)

object SyncProtocolCodec {
  private val VALID_ID_REGEX = Regex("[^a-zA-Z0-9_\\-]")
  private val DAY_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
  private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

  fun encodeSyncPayload(
    payload: SyncPayloadDto,
    localTimestampFallbacks: Map<String, Long> = emptyMap(),
  ): String {
    val root = JSONObject().apply {
      put("protocolVersion", payload.protocolVersion)
      put("clientDevice", payload.clientDevice)
      put("timestampMillis", payload.timestampMillis)
      put("appliedChanges", payload.appliedChanges)
      put("tasks", JSONArray().apply {
        payload.tasks.forEach { put(taskToJson(it, localTimestampFallbacks[it.id])) }
      })
      put("timeBlocks", JSONArray().apply {
        payload.timeBlocks.forEach { put(blockToJson(it, localTimestampFallbacks[it.id])) }
      })
      put("journalEntries", JSONArray().apply {
        payload.journalEntries.forEach { put(journalToJson(it, localTimestampFallbacks[it.id])) }
      })
      put("aims", JSONArray().apply {
        payload.aims.forEach { put(aimToJson(it, localTimestampFallbacks[it.id])) }
      })
      put("ledgerEntries", JSONArray().apply {
        payload.ledgerEntries.forEach { put(ledgerToJson(it, localTimestampFallbacks[it.id])) }
      })
      put("motivations", JSONArray().apply {
        payload.motivations.forEach { put(motivationToJson(it, localTimestampFallbacks[it.id])) }
      })
      put("deletedTaskIds", JSONObject(payload.deletedTaskIds))
      put("deletedBlockIds", JSONObject(payload.deletedBlockIds))
      put("deletedJournalIds", JSONObject(payload.deletedJournalIds))
      put("deletedAimIds", JSONObject(payload.deletedAimIds))
      put("deletedLedgerIds", JSONObject(payload.deletedLedgerIds))
      put("deletedMotivationIds", JSONObject(payload.deletedMotivationIds))
    }
    return root.toString()
  }

  fun decodeSyncPayload(rawJson: String): Result<SyncPayloadDto> = runCatching {
    val root = JSONObject(rawJson)
    val version = root.optInt("protocolVersion", SyncPayloadDto.PROTOCOL_VERSION)
    require(version in 1..10) { "Unsupported sync protocol version: $version" }

    val tasksArray = root.optJSONArray("tasks")
    val tasks = if (tasksArray != null) {
      buildList {
        for (i in 0 until tasksArray.length()) {
          val obj = tasksArray.optJSONObject(i) ?: continue
          jsonToTask(obj)?.let { add(it) }
        }
      }
    } else emptyList()

    val blocksArray = root.optJSONArray("timeBlocks")
    val blocks = if (blocksArray != null) {
      buildList {
        for (i in 0 until blocksArray.length()) {
          val obj = blocksArray.optJSONObject(i) ?: continue
          jsonToBlock(obj)?.let { add(it) }
        }
      }
    } else emptyList()

    val journalArray = root.optJSONArray("journalEntries")
    val entries = if (journalArray != null) {
      buildList {
        for (i in 0 until journalArray.length()) {
          val obj = journalArray.optJSONObject(i) ?: continue
          jsonToJournal(obj)?.let { add(it) }
        }
      }
    } else emptyList()

    val aimsArray = root.optJSONArray("aims")
    val aims = if (aimsArray != null) {
      buildList {
        for (i in 0 until aimsArray.length()) {
          val obj = aimsArray.optJSONObject(i) ?: continue
          jsonToAim(obj)?.let { add(it) }
        }
      }
    } else emptyList()

    val ledgerArray = root.optJSONArray("ledgerEntries")
    val ledgerEntries = if (ledgerArray != null) {
      buildList {
        for (i in 0 until ledgerArray.length()) {
          val obj = ledgerArray.optJSONObject(i) ?: continue
          jsonToLedger(obj)?.let { add(it) }
        }
      }
    } else emptyList()

    val motivationsArray = root.optJSONArray("motivations")
    val motivations = if (motivationsArray != null) {
      buildList {
        for (i in 0 until motivationsArray.length()) {
          val obj = motivationsArray.optJSONObject(i) ?: continue
          jsonToMotivation(obj)?.let { add(it) }
        }
      }
    } else emptyList()

    SyncPayloadDto(
      protocolVersion = version,
      clientDevice = root.optString("clientDevice", "").take(64),
      timestampMillis = root.optLong("timestampMillis", System.currentTimeMillis()),
      tasks = tasks,
      timeBlocks = blocks,
      journalEntries = entries,
      aims = aims,
      ledgerEntries = ledgerEntries,
      motivations = MotivationItem.capAndSort(motivations),
      deletedTaskIds = jsonToTombstones(root.optJSONObject("deletedTaskIds")),
      deletedBlockIds = jsonToTombstones(root.optJSONObject("deletedBlockIds")),
      deletedJournalIds = jsonToTombstones(root.optJSONObject("deletedJournalIds")),
      deletedAimIds = jsonToTombstones(root.optJSONObject("deletedAimIds")),
      deletedLedgerIds = jsonToTombstones(root.optJSONObject("deletedLedgerIds")),
      deletedMotivationIds = jsonToTombstones(root.optJSONObject("deletedMotivationIds")),
      appliedChanges = root.optInt("appliedChanges", 0),
    )
  }

  private fun taskToJson(task: TaskItem, fallbackMillis: Long?): JSONObject {
    val created = task.createdAt?.toDate()?.time ?: fallbackMillis ?: 0L
    val updated = task.updatedAt?.toDate()?.time ?: fallbackMillis ?: created
    return JSONObject().apply {
      put("id", task.id)
      put("title", task.title)
      put("notes", task.notes)
      put("priority", task.priorityTier.name)
      put("category", task.category)
      if (!task.aimId.isNullOrBlank()) put("aimId", task.aimId)
      if (!task.milestoneId.isNullOrBlank()) put("milestoneId", task.milestoneId)
      if (!task.parentTaskId.isNullOrBlank()) put("parentTaskId", task.parentTaskId)
      if (task.sortOrder != null) put("sortOrder", task.sortOrder.coerceIn(0, 1_000_000))
      if (task.aimOnly) put("aimOnly", true)
      if (task.manualActive) put("manualActive", true)
      if (task.dueAtMillis != null) put("dueAtMillis", task.dueAtMillis)
      put("reminderEnabled", task.reminderEnabled)
      put("dailyReminderEnabled", task.dailyReminderEnabled)
      put("dailyReminderHour", task.dailyReminderHour)
      put("dailyReminderMinute", task.dailyReminderMinute)
      put("dailyReminderRandomEnabled", task.dailyReminderRandomEnabled)
      put("dailyReminderRandomCount", task.dailyReminderRandomCount)
      put("dailyReminderRandomStartHour", task.dailyReminderRandomStartHour)
      put("dailyReminderRandomEndHour", task.dailyReminderRandomEndHour)
      put("completed", task.completed)
      if (task.completedAtMillis != null) put("completedAtMillis", task.completedAtMillis)
      put("taskType", task.taskTypeEnum.name)
      put("priorityBySubtasks", task.priorityBySubtasks)
      if (task.dailyLogs.isNotEmpty()) {
        put("dailyLogs", JSONArray().apply {
          task.dailyLogs.forEach { lg ->
            put(JSONObject().apply {
              put("dayKey", lg.dayKey)
              put("note", lg.note)
              put("completed", lg.completed)
              if (lg.completedSubtaskIds.isNotEmpty()) put("completedSubtaskIds", JSONArray(lg.completedSubtaskIds))
              if (lg.completedChildKeys.isNotEmpty()) put("completedChildKeys", JSONArray(lg.completedChildKeys))
              if (lg.updatedAtMillis != null) put("updatedAtMillis", lg.updatedAtMillis)
            })
          }
        })
      }
      put("subtasks", JSONArray().apply {
        task.subtasks.forEach { sub ->
          put(JSONObject().apply {
            put("id", sub.id)
            put("title", sub.title)
            put("completed", sub.completed)
            if (sub.notes.isNotEmpty()) put("notes", sub.notes)
            if (sub.priority != null) put("priority", sub.priority)
            if (!sub.category.isNullOrBlank()) put("category", sub.category)
            if (sub.dueAtMillis != null) put("dueAtMillis", sub.dueAtMillis)
            if (sub.reminderEnabled) put("reminderEnabled", true)
            if (sub.dailyReminderEnabled) {
              put("dailyReminderEnabled", true)
              put("dailyReminderHour", sub.dailyReminderHour)
              put("dailyReminderMinute", sub.dailyReminderMinute)
            }
            if (sub.dailyReminderRandomEnabled) {
              put("dailyReminderRandomEnabled", true)
              put("dailyReminderRandomCount", sub.dailyReminderRandomCount)
              put("dailyReminderRandomStartHour", sub.dailyReminderRandomStartHour)
              put("dailyReminderRandomEndHour", sub.dailyReminderRandomEndHour)
            }
            if (sub.completedAtMillis != null) put("completedAtMillis", sub.completedAtMillis)
            if (sub.children.isNotEmpty()) {
              put("children", JSONArray().apply {
                sub.children.forEach { ch ->
                  put(JSONObject().apply {
                    put("id", ch.id)
                    put("title", ch.title)
                    put("completed", ch.completed)
                    if (ch.notes.isNotEmpty()) put("notes", ch.notes)
                    if (ch.priority != null) put("priority", ch.priority)
                    if (!ch.category.isNullOrBlank()) put("category", ch.category)
                    if (ch.dueAtMillis != null) put("dueAtMillis", ch.dueAtMillis)
                    if (ch.completedAtMillis != null) put("completedAtMillis", ch.completedAtMillis)
                  })
                }
              })
            }
          })
        }
      })
      put("createdAtMillis", created)
      put("updatedAtMillis", updated)
    }
  }

  private fun jsonToTask(obj: JSONObject): TaskItem? {
    val id = sanitizeId(obj.optString("id")) ?: return null
    val title = obj.optString("title").trim().take(TaskItem.MAX_TITLE_LENGTH)
    if (title.isEmpty()) return null
    val createdMillis = obj.optLong("createdAtMillis", 0L).takeIf { it > 0L }
    val updatedMillis = obj.optLong("updatedAtMillis", 0L).takeIf { it > 0L }
      ?: createdMillis
      ?: System.currentTimeMillis()
    val subtasksArray = obj.optJSONArray("subtasks")
    val subtasks = if (subtasksArray != null) {
      buildList {
        for (i in 0 until subtasksArray.length()) {
          val s = subtasksArray.optJSONObject(i) ?: continue
          val sTitle = s.optString("title").trim().take(TaskItem.MAX_SUBTASK_TITLE_LENGTH)
          if (sTitle.isEmpty()) continue
          val sId = sanitizeId(s.optString("id"))?.take(SubtaskItem.MAX_ID_LENGTH) ?: "sub_${i + 1}"
          val sDue = if (s.has("dueAtMillis") && !s.isNull("dueAtMillis")) {
            s.optLong("dueAtMillis", -1L).takeIf { it >= 0L }
          } else null
          val sPrio = if (s.has("priority") && !s.isNull("priority")) {
            s.optString("priority").trim().takeIf { it.isNotEmpty() }?.let { TaskPriority.fromRaw(it).name }
          } else null
          val sCat = if (s.has("category") && !s.isNull("category")) {
            s.optString("category").trim().take(TaskItem.MAX_CATEGORY_LENGTH).takeIf { it.isNotEmpty() }
          } else null
          val sCompleted = s.optBoolean("completed", false)
          val sCompletedAt = if (sCompleted && s.has("completedAtMillis") && !s.isNull("completedAtMillis")) {
            s.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
          } else null
          val sRandStart = s.optInt("dailyReminderRandomStartHour", 9).coerceIn(0, 23)
          val sRandEnd = s.optInt("dailyReminderRandomEndHour", 21).coerceIn(sRandStart, 23)
          val childrenArr = s.optJSONArray("children")
          val children = if (childrenArr != null) {
            buildList {
              for (j in 0 until childrenArr.length()) {
                val c = childrenArr.optJSONObject(j) ?: continue
                val cTitle = c.optString("title").trim().take(com.example.data.model.SubtaskChildItem.MAX_TITLE_LENGTH)
                if (cTitle.isEmpty()) continue
                val cId = sanitizeId(c.optString("id"))?.take(com.example.data.model.SubtaskChildItem.MAX_ID_LENGTH)
                  ?: "ch_${j + 1}"
                val cDue = if (c.has("dueAtMillis") && !c.isNull("dueAtMillis")) {
                  c.optLong("dueAtMillis", -1L).takeIf { it >= 0L }
                } else null
                val cPrio = if (c.has("priority") && !c.isNull("priority")) {
                  c.optString("priority").trim().takeIf { it.isNotEmpty() }?.let { TaskPriority.fromRaw(it).name }
                } else null
                val cCat = if (c.has("category") && !c.isNull("category")) {
                  c.optString("category").trim().take(TaskItem.MAX_CATEGORY_LENGTH).takeIf { it.isNotEmpty() }
                } else null
                val cCompleted = c.optBoolean("completed", false)
                val cCompletedAt = if (cCompleted && c.has("completedAtMillis") && !c.isNull("completedAtMillis")) {
                  c.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
                } else null
                add(
                  com.example.data.model.SubtaskChildItem(
                    id = cId,
                    title = cTitle,
                    completed = cCompleted,
                    notes = c.optString("notes", "").trim().take(com.example.data.model.SubtaskChildItem.MAX_NOTES_LENGTH),
                    priority = cPrio,
                    category = cCat,
                    dueAtMillis = cDue,
                    completedAtMillis = cCompletedAt,
                  )
                )
              }
            }.take(com.example.data.model.SubtaskChildItem.MAX_CHILDREN)
          } else emptyList()

          add(
            SubtaskItem(
              id = sId,
              title = sTitle,
              completed = sCompleted,
              notes = s.optString("notes", "").trim().take(SubtaskItem.MAX_NOTES_LENGTH),
              priority = sPrio,
              category = sCat,
              dueAtMillis = sDue,
              reminderEnabled = s.optBoolean("reminderEnabled", false) && sDue != null,
              dailyReminderEnabled = s.optBoolean("dailyReminderEnabled", false),
              dailyReminderHour = s.optInt("dailyReminderHour", 9).coerceIn(0, 23),
              dailyReminderMinute = s.optInt("dailyReminderMinute", 0).coerceIn(0, 59),
              dailyReminderRandomEnabled = s.optBoolean("dailyReminderRandomEnabled", false),
              dailyReminderRandomCount = s.optInt("dailyReminderRandomCount", 2).coerceIn(
                TaskItem.MIN_RANDOM_DAILY_COUNT,
                TaskItem.MAX_RANDOM_DAILY_COUNT,
              ),
              dailyReminderRandomStartHour = sRandStart,
              dailyReminderRandomEndHour = sRandEnd,
              completedAtMillis = sCompletedAt,
              children = children,
            )
          )
        }
      }.take(TaskItem.MAX_SUBTASKS)
    } else emptyList()

    val logsArr = obj.optJSONArray("dailyLogs")
    val dailyLogs = if (logsArr != null) {
      val byDay = LinkedHashMap<String, com.example.data.model.DailyTaskLogEntry>()
      for (i in 0 until logsArr.length()) {
        val l = logsArr.optJSONObject(i) ?: continue
        val dk = l.optString("dayKey").trim()
        if (!DAY_KEY_REGEX.matches(dk)) continue
        val subIdsArr = l.optJSONArray("completedSubtaskIds")
        val subIds = if (subIdsArr != null) {
          buildList {
            for (j in 0 until subIdsArr.length()) {
              val v = subIdsArr.optString(j).trim().take(SubtaskItem.MAX_ID_LENGTH)
              if (v.isNotEmpty() && !contains(v)) add(v)
            }
          }.take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_SUBTASK_IDS)
        } else emptyList()
        val chKeysArr = l.optJSONArray("completedChildKeys")
        val chKeys = if (chKeysArr != null) {
          buildList {
            for (j in 0 until chKeysArr.length()) {
              val v = chKeysArr.optString(j).trim().take(140)
              if (v.isNotEmpty() && !contains(v)) add(v)
            }
          }.take(com.example.data.model.DailyTaskLogEntry.MAX_COMPLETED_CHILD_KEYS)
        } else emptyList()
        byDay[dk] = com.example.data.model.DailyTaskLogEntry(
          dayKey = dk,
          note = l.optString("note", "").trim().take(com.example.data.model.DailyTaskLogEntry.MAX_NOTE_LENGTH),
          completed = l.optBoolean("completed", false),
          completedSubtaskIds = subIds,
          completedChildKeys = chKeys,
          updatedAtMillis = if (l.has("updatedAtMillis") && !l.isNull("updatedAtMillis")) {
            l.optLong("updatedAtMillis", -1L).takeIf { it >= 0L }
          } else null,
        )
      }
      byDay.values.sortedByDescending { it.dayKey }.take(com.example.data.model.DailyTaskLogEntry.MAX_LOGS)
    } else emptyList()

    val dueAt = if (obj.has("dueAtMillis") && !obj.isNull("dueAtMillis")) {
      obj.optLong("dueAtMillis", -1L).takeIf { it >= 0L }
    } else null
    val completed = obj.optBoolean("completed", false)
    val completedAt = if (completed && obj.has("completedAtMillis") && !obj.isNull("completedAtMillis")) {
      obj.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
    } else null

    val aimId = if (obj.has("aimId") && !obj.isNull("aimId")) {
      sanitizeId(obj.optString("aimId"))
    } else null
    val milestoneId = if (aimId != null && obj.has("milestoneId") && !obj.isNull("milestoneId")) {
      sanitizeId(obj.optString("milestoneId"))?.take(64)
    } else null
    val parentTaskId = if (obj.has("parentTaskId") && !obj.isNull("parentTaskId")) {
      sanitizeId(obj.optString("parentTaskId"))?.take(128)
    } else null
    val sortOrder = if (obj.has("sortOrder") && !obj.isNull("sortOrder")) {
      obj.optInt("sortOrder", -1).takeIf { it in 0..1_000_000 }
    } else null

    val randomCount = obj.optInt("dailyReminderRandomCount", 2).coerceIn(
      TaskItem.MIN_RANDOM_DAILY_COUNT,
      TaskItem.MAX_RANDOM_DAILY_COUNT,
    )
    val randomStartHr = obj.optInt("dailyReminderRandomStartHour", 9).coerceIn(0, 23)
    val randomEndHr = obj.optInt("dailyReminderRandomEndHour", 21).coerceIn(randomStartHr, 23)

    return TaskItem(
      id = id,
      title = title,
      notes = obj.optString("notes", "").trim().take(TaskItem.MAX_NOTES_LENGTH),
      priority = TaskPriority.fromRaw(obj.optString("priority")).name,
      category = obj.optString("category", "").trim().take(TaskItem.MAX_CATEGORY_LENGTH)
        .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
      aimId = aimId,
      milestoneId = milestoneId,
      parentTaskId = parentTaskId,
      sortOrder = sortOrder,
      aimOnly = obj.optBoolean("aimOnly", false),
      manualActive = obj.optBoolean("manualActive", false),
      dueAtMillis = dueAt,
      reminderEnabled = obj.optBoolean("reminderEnabled", false) && dueAt != null && !completed,
      dailyReminderEnabled = obj.optBoolean("dailyReminderEnabled", false),
      dailyReminderHour = obj.optInt("dailyReminderHour", 9).coerceIn(0, 23),
      dailyReminderMinute = obj.optInt("dailyReminderMinute", 0).coerceIn(0, 59),
      dailyReminderRandomEnabled = obj.optBoolean("dailyReminderRandomEnabled", false),
      dailyReminderRandomCount = randomCount,
      dailyReminderRandomStartHour = randomStartHr,
      dailyReminderRandomEndHour = randomEndHr,
      completed = completed,
      completedAtMillis = completedAt,
      taskType = com.example.data.model.TaskType.fromRaw(obj.optString("taskType")).name,
      priorityBySubtasks = obj.optBoolean("priorityBySubtasks", false),
      dailyLogs = dailyLogs,
      subtasks = subtasks,
      createdAt = createdMillis?.let { Timestamp(Date(it)) },
      updatedAt = Timestamp(Date(updatedMillis)),
    )
  }

  private fun blockToJson(block: TimeBlockItem, fallbackMillis: Long?): JSONObject {
    val created = block.createdAt?.toDate()?.time ?: fallbackMillis ?: 0L
    val updated = block.updatedAt?.toDate()?.time ?: fallbackMillis ?: created
    return JSONObject().apply {
      put("id", block.id)
      put("title", block.title)
      put("notes", block.notes)
      put("dayKey", block.dayKey)
      put("startMinuteOfDay", block.startMinuteOfDay)
      put("durationMinutes", block.durationMinutes)
      put("priority", block.priorityTier.name)
      put("category", block.category)
      if (!block.linkedTaskId.isNullOrBlank()) put("linkedTaskId", block.linkedTaskId)
      if (!block.linkedSubtaskId.isNullOrBlank()) put("linkedSubtaskId", block.linkedSubtaskId)
      if (!block.aimId.isNullOrBlank()) put("aimId", block.aimId)
      put("completed", block.completed)
      put("createdAtMillis", created)
      put("updatedAtMillis", updated)
    }
  }

  private fun jsonToBlock(obj: JSONObject): TimeBlockItem? {
    val id = sanitizeId(obj.optString("id")) ?: return null
    val title = obj.optString("title").trim().take(TimeBlockItem.MAX_TITLE_LENGTH)
    if (title.isEmpty()) return null
    val dayKey = obj.optString("dayKey").trim().takeIf { DAY_KEY_REGEX.matches(it) }
      ?: TimeBlockFormatters.dayKeyForMillis()
    val createdMillis = obj.optLong("createdAtMillis", 0L).takeIf { it > 0L }
    val updatedMillis = obj.optLong("updatedAtMillis", 0L).takeIf { it > 0L }
      ?: createdMillis
      ?: System.currentTimeMillis()
    val linked = if (obj.has("linkedTaskId") && !obj.isNull("linkedTaskId")) {
      sanitizeId(obj.optString("linkedTaskId"))
    } else null
    val linkedSub = if (obj.has("linkedSubtaskId") && !obj.isNull("linkedSubtaskId")) {
      sanitizeId(obj.optString("linkedSubtaskId"))?.take(SubtaskItem.MAX_ID_LENGTH)
    } else null
    val aimId = if (obj.has("aimId") && !obj.isNull("aimId")) {
      sanitizeId(obj.optString("aimId"))
    } else null

    return TimeBlockItem(
      id = id,
      title = title,
      notes = obj.optString("notes", "").trim().take(TimeBlockItem.MAX_NOTES_LENGTH),
      dayKey = dayKey,
      startMinuteOfDay = obj.optInt("startMinuteOfDay", 540).coerceIn(0, 1439),
      durationMinutes = obj.optInt("durationMinutes", 60).coerceIn(
        TimeBlockItem.MIN_DURATION_MINUTES,
        TimeBlockItem.MAX_DURATION_MINUTES,
      ),
      priority = TaskPriority.fromRaw(obj.optString("priority")).name,
      category = obj.optString("category", "").trim().take(TimeBlockItem.MAX_CATEGORY_LENGTH)
        .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
      linkedTaskId = linked,
      linkedSubtaskId = linkedSub,
      aimId = aimId,
      completed = obj.optBoolean("completed", false),
      createdAt = createdMillis?.let { Timestamp(Date(it)) },
      updatedAt = Timestamp(Date(updatedMillis)),
    )
  }

  private fun journalToJson(entry: JournalEntryItem, fallbackMillis: Long?): JSONObject {
    val created = entry.createdAt?.toDate()?.time ?: fallbackMillis ?: 0L
    val updated = entry.updatedAt?.toDate()?.time ?: fallbackMillis ?: created
    return JSONObject().apply {
      put("id", entry.id)
      put("dayKey", entry.dayKey)
      put("title", entry.title)
      put("content", entry.content)
      put("mood", entry.moodTier.name)
      val cleanCustomMood = JournalMood.normalizeCustomLabel(entry.customMood)
      if (entry.moodTier == JournalMood.OTHER && cleanCustomMood != null) {
        put("customMood", cleanCustomMood)
      }
      put("energyLevel", entry.energyLevel)
      put("gratitude", entry.gratitude)
      put("promptQuestion", entry.promptQuestion)
      put("promptAnswer", entry.promptAnswer)
      put("tags", JSONArray(entry.tags))
      put("pinned", entry.pinned)
      if (!entry.aimId.isNullOrBlank()) put("aimId", entry.aimId)
      if (!entry.milestoneId.isNullOrBlank()) put("milestoneId", entry.milestoneId)
      if (!entry.taskId.isNullOrBlank()) put("taskId", entry.taskId)
      if (!entry.subtaskId.isNullOrBlank()) put("subtaskId", entry.subtaskId)
      if (entry.progressPercent != null) put("progressPercent", entry.progressPercent.coerceIn(0, 100))
      put("createdAtMillis", created)
      put("updatedAtMillis", updated)
    }
  }

  private fun jsonToJournal(obj: JSONObject): JournalEntryItem? {
    val id = sanitizeId(obj.optString("id")) ?: return null
    val title = obj.optString("title").trim().take(JournalEntryItem.MAX_TITLE_LENGTH)
    if (title.isEmpty()) return null
    val dayKey = obj.optString("dayKey").trim().takeIf { DAY_KEY_REGEX.matches(it) }
      ?: TimeBlockFormatters.dayKeyForMillis()
    val tagsArray = obj.optJSONArray("tags")
    val tags = if (tagsArray != null) {
      buildList {
        for (i in 0 until tagsArray.length()) {
          val tag = tagsArray.optString(i).trim().take(JournalEntryItem.MAX_TAG_LENGTH)
          if (tag.isNotEmpty() && !contains(tag)) add(tag)
        }
      }.take(JournalEntryItem.MAX_TAGS)
    } else emptyList()
    val createdMillis = obj.optLong("createdAtMillis", 0L).takeIf { it > 0L }
    val updatedMillis = obj.optLong("updatedAtMillis", 0L).takeIf { it > 0L }
      ?: createdMillis
      ?: System.currentTimeMillis()

    val aimId = if (obj.has("aimId") && !obj.isNull("aimId")) {
      sanitizeId(obj.optString("aimId"))
    } else null
    val milestoneId = if (aimId != null && obj.has("milestoneId") && !obj.isNull("milestoneId")) {
      sanitizeId(obj.optString("milestoneId"))?.take(64)
    } else null
    val taskId = if (obj.has("taskId") && !obj.isNull("taskId")) {
      sanitizeId(obj.optString("taskId"))?.take(128)
    } else null
    val subtaskId = if (taskId != null && obj.has("subtaskId") && !obj.isNull("subtaskId")) {
      sanitizeId(obj.optString("subtaskId"))?.take(64)
    } else null
    val progressPercent = if (obj.has("progressPercent") && !obj.isNull("progressPercent")) {
      obj.optInt("progressPercent", -1).takeIf { it in 0..100 }
    } else null

    val parsedMood = JournalMood.fromRaw(obj.optString("mood"))
    val parsedCustomMood = if (parsedMood == JournalMood.OTHER && obj.has("customMood") && !obj.isNull("customMood")) {
      JournalMood.normalizeCustomLabel(obj.optString("customMood"))
    } else null

    return JournalEntryItem(
      id = id,
      dayKey = dayKey,
      title = title,
      content = obj.optString("content", "").trim().take(JournalEntryItem.MAX_CONTENT_LENGTH),
      mood = parsedMood.name,
      customMood = parsedCustomMood,
      energyLevel = obj.optInt("energyLevel", 3).coerceIn(1, 5),
      gratitude = obj.optString("gratitude", "").trim().take(JournalEntryItem.MAX_GRATITUDE_LENGTH),
      promptQuestion = obj.optString("promptQuestion", "").trim()
        .take(JournalEntryItem.MAX_PROMPT_QUESTION_LENGTH),
      promptAnswer = obj.optString("promptAnswer", "").trim()
        .take(JournalEntryItem.MAX_PROMPT_ANSWER_LENGTH),
      tags = tags,
      pinned = obj.optBoolean("pinned", false),
      aimId = aimId,
      milestoneId = milestoneId,
      taskId = taskId,
      subtaskId = subtaskId,
      progressPercent = progressPercent,
      createdAt = createdMillis?.let { Timestamp(Date(it)) },
      updatedAt = Timestamp(Date(updatedMillis)),
    )
  }

  private fun aimToJson(aim: AimItem, fallbackMillis: Long?): JSONObject {
    val created = aim.createdAt?.toDate()?.time ?: fallbackMillis ?: 0L
    val updated = aim.updatedAt?.toDate()?.time ?: fallbackMillis ?: created
    val customYears = aim.customHorizonYears
    val wireHorizon = when (aim.horizonTier) {
      AimHorizon.THIS_MONTH -> "1M"
      AimHorizon.QUARTER -> "3M"
      AimHorizon.SIX_MONTHS -> "6M"
      AimHorizon.THIS_YEAR -> "1Y"
      AimHorizon.LONG_TERM -> if (customYears != null) "YEARS" else "ONGOING"
    }
    val wireStatus = when (aim.statusTier) {
      AimStatus.ACTIVE -> "ACTIVE"
      AimStatus.PAUSED -> "PAUSED"
      AimStatus.COMPLETED, AimStatus.ARCHIVED -> "ACHIEVED"
    }
    return JSONObject().apply {
      put("id", aim.id)
      put("title", aim.title)
      put("description", aim.description)
      put("category", aim.category)
      put("priority", "MEDIUM")
      put("horizon", wireHorizon)
      if (customYears != null) put("horizonYears", customYears)
      put("status", wireStatus)
      if (aim.targetAtMillis != null) {
        put("targetAtMillis", aim.targetAtMillis)
        put("targetDateKey", TimeBlockFormatters.dayKeyForMillis(aim.targetAtMillis))
      }
      if (aim.completedAtMillis != null) {
        put("completedAtMillis", aim.completedAtMillis)
        put("achievedAtMillis", aim.completedAtMillis)
      }
      put(
        "milestones",
        JSONArray().apply {
          aim.milestones.forEach { milestone ->
            put(
              JSONObject().apply {
                put("id", milestone.id)
                put("title", milestone.title)
                put("completed", milestone.completed)
                if (milestone.notes.isNotBlank()) put("notes", milestone.notes.trim().take(AimMilestoneItem.MAX_NOTES_LENGTH))
                milestone.targetDateKey?.trim()?.takeIf { DAY_KEY_REGEX.matches(it) }?.let { put("targetDateKey", it) }
                milestone.completedAtMillis?.takeIf { it >= 0L }?.let { put("completedAtMillis", it) }
              },
            )
          }
        },
      )
      put("createdAtMillis", created)
      put("updatedAtMillis", updated)
    }
  }

  private fun jsonToAim(obj: JSONObject): AimItem? {
    val id = sanitizeId(obj.optString("id")) ?: return null
    val title = obj.optString("title").trim().take(AimItem.MAX_TITLE_LENGTH)
    if (title.isEmpty()) return null
    val createdMillis = obj.optLong("createdAtMillis", 0L).takeIf { it > 0L }
    val updatedMillis = obj.optLong("updatedAtMillis", 0L).takeIf { it > 0L }
      ?: createdMillis
      ?: System.currentTimeMillis()
    val milestonesArray = obj.optJSONArray("milestones")
    val milestones = if (milestonesArray != null) {
      buildList {
        for (i in 0 until milestonesArray.length()) {
          val m = milestonesArray.optJSONObject(i) ?: continue
          val mTitle = m.optString("title").trim().take(AimItem.MAX_MILESTONE_TITLE_LENGTH)
          if (mTitle.isEmpty()) continue
          val mId = sanitizeId(m.optString("id"))?.take(AimMilestoneItem.MAX_ID_LENGTH) ?: "m_${i + 1}"
          val mCompleted = m.optBoolean("completed", false)
          val mNotes = m.optString("notes", "").trim().take(AimMilestoneItem.MAX_NOTES_LENGTH)
          val mTargetDateKey = if (m.has("targetDateKey") && !m.isNull("targetDateKey")) {
            m.optString("targetDateKey").trim().takeIf { DAY_KEY_REGEX.matches(it) }
          } else null
          val mCompletedAt = if (mCompleted && m.has("completedAtMillis") && !m.isNull("completedAtMillis")) {
            m.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
          } else null
          add(
            AimMilestoneItem(
              id = mId,
              title = mTitle,
              completed = mCompleted,
              notes = mNotes,
              targetDateKey = mTargetDateKey,
              completedAtMillis = mCompletedAt,
            ),
          )
        }
      }.take(AimItem.MAX_MILESTONES)
    } else emptyList()

    val rawTargetAt = if (obj.has("targetAtMillis") && !obj.isNull("targetAtMillis")) {
      obj.optLong("targetAtMillis", -1L).takeIf { it >= 0L }
    } else null
    val rawTargetDateKey = obj.optString("targetDateKey", "").trim()
      .ifEmpty { obj.optString("targetDayKey", "").trim() }
    val targetAt = rawTargetAt ?: rawTargetDateKey.takeIf { DAY_KEY_REGEX.matches(it) }?.let { key ->
      TimeBlockFormatters.parseDayKey(key)?.let { (y, m, d) ->
        Calendar.getInstance().apply {
          set(y, m, d, 12, 0, 0)
          set(Calendar.MILLISECOND, 0)
        }.timeInMillis
      }
    }

    val status = AimStatus.fromRaw(obj.optString("status"))
    val completedAt = if (status == AimStatus.COMPLETED) {
      val primaryCompleted = if (obj.has("completedAtMillis") && !obj.isNull("completedAtMillis")) {
        obj.optLong("completedAtMillis", -1L).takeIf { it >= 0L }
      } else null
      val fallbackAchieved = if (obj.has("achievedAtMillis") && !obj.isNull("achievedAtMillis")) {
        obj.optLong("achievedAtMillis", -1L).takeIf { it >= 0L }
      } else null
      primaryCompleted ?: fallbackAchieved
    } else null

    val explicitYears = if (obj.has("horizonYears") && !obj.isNull("horizonYears")) {
      obj.optInt("horizonYears", -1).takeIf { it > 0 }
    } else null
    val (parsedHorizon, parsedYears) = AimHorizon.parseHorizonAndYears(
      rawHorizon = obj.optString("horizon"),
      explicitHorizonYears = explicitYears,
    )

    return AimItem(
      id = id,
      title = title,
      description = obj.optString("description", "").trim().take(AimItem.MAX_DESCRIPTION_LENGTH),
      category = obj.optString("category", "").trim().take(AimItem.MAX_CATEGORY_LENGTH)
        .ifBlank { TaskItem.DEFAULT_CATEGORIES.first() },
      horizon = parsedHorizon.name,
      horizonYears = parsedYears,
      status = status.name,
      targetAtMillis = targetAt,
      milestones = milestones,
      completedAtMillis = completedAt,
      createdAt = createdMillis?.let { Timestamp(Date(it)) },
      updatedAt = Timestamp(Date(updatedMillis)),
    )
  }

  private fun ledgerToJson(entry: LedgerEntryItem, fallbackMillis: Long?): JSONObject {
    val created = entry.createdAt?.toDate()?.time ?: fallbackMillis ?: 0L
    val updated = entry.updatedAt?.toDate()?.time ?: fallbackMillis ?: created
    return JSONObject().apply {
      put("id", entry.id)
      put("type", entry.entryType.name)
      put("itemKind", entry.kind.name)
      put("title", entry.title)
      put("counterparty", entry.counterparty)
      put("notes", entry.notes)
      put("principalAmount", entry.principalAmount)
      if (!entry.currencySymbol.isNullOrBlank()) put("currencySymbol", entry.currencySymbol)
      put("startDateKey", entry.startDateKey)
      put("dueDateKey", entry.dueDateKey)
      if (entry.dueTimeMinutes != null) put("dueTimeMinutes", entry.dueTimeMinutes)
      put("dueAtMillis", entry.dueAtMillis)
      if (!entry.returnedDateKey.isNullOrBlank()) put("returnedDateKey", entry.returnedDateKey)
      put("status", entry.entryStatus.name)
      put("paymentCycle", entry.cycle.name)
      put("interestEnabled", entry.interestEnabled)
      put("interestType", entry.interestCalcType.name)
      put("interestRatePercent", entry.interestRatePercent)
      put("interestRatePeriod", entry.ratePeriod.name)
      put("compoundFrequency", entry.compoundPeriod.name)
      put("reminderEnabled", entry.reminderEnabled)
      put("createdAtMillis", created)
      put("updatedAtMillis", updated)
    }
  }

  private fun jsonToLedger(obj: JSONObject): LedgerEntryItem? {
    val id = sanitizeId(obj.optString("id")) ?: return null
    val title = obj.optString("title").trim().take(LedgerEntryItem.MAX_TITLE_LENGTH)
    if (title.isEmpty()) return null
    val createdMillis = obj.optLong("createdAtMillis", 0L).takeIf { it > 0L }
    val updatedMillis = obj.optLong("updatedAtMillis", 0L).takeIf { it > 0L }
      ?: createdMillis
      ?: System.currentTimeMillis()
    val fallbackDay = LedgerMathCalculator.todayDayKey()
    val startDateKey = obj.optString("startDateKey").trim().takeIf { DAY_KEY_REGEX.matches(it) } ?: fallbackDay
    val dueDateKey = obj.optString("dueDateKey").trim().takeIf { DAY_KEY_REGEX.matches(it) } ?: startDateKey
    val dueTimeMinutes = if (obj.has("dueTimeMinutes") && !obj.isNull("dueTimeMinutes")) {
      obj.optInt("dueTimeMinutes").coerceIn(0, 1439)
    } else null
    val dueAtMillis = obj.optLong("dueAtMillis", -1L).takeIf { it >= 0L }
      ?: LedgerMathCalculator.computeDueAtMillis(dueDateKey, dueTimeMinutes, fallbackDay)
    val returnedDateKey = if (obj.has("returnedDateKey") && !obj.isNull("returnedDateKey")) {
      obj.optString("returnedDateKey").trim().takeIf { DAY_KEY_REGEX.matches(it) }
    } else null
    val currencySymbol = if (obj.has("currencySymbol") && !obj.isNull("currencySymbol")) {
      obj.optString("currencySymbol").trim().take(LedgerEntryItem.MAX_CURRENCY_LENGTH).ifEmpty { null }
    } else null
    val principal = obj.optDouble("principalAmount", 0.0)
      .takeIf { it.isFinite() }?.coerceIn(0.0, LedgerEntryItem.MAX_PRINCIPAL_AMOUNT) ?: 0.0
    val rate = obj.optDouble("interestRatePercent", 0.0)
      .takeIf { it.isFinite() }?.coerceIn(0.0, LedgerEntryItem.MAX_INTEREST_RATE) ?: 0.0

    return LedgerEntryItem(
      id = id,
      type = LedgerEntryType.fromRaw(obj.optString("type")).name,
      itemKind = LedgerItemKind.fromRaw(obj.optString("itemKind")).name,
      title = title,
      counterparty = obj.optString("counterparty", "").trim().take(LedgerEntryItem.MAX_COUNTERPARTY_LENGTH),
      notes = obj.optString("notes", "").trim().take(LedgerEntryItem.MAX_NOTES_LENGTH),
      principalAmount = principal,
      currencySymbol = currencySymbol,
      startDateKey = startDateKey,
      dueDateKey = dueDateKey,
      dueTimeMinutes = dueTimeMinutes,
      dueAtMillis = dueAtMillis,
      returnedDateKey = returnedDateKey,
      status = LedgerStatus.fromRaw(obj.optString("status")).name,
      paymentCycle = LedgerPaymentCycle.fromRaw(obj.optString("paymentCycle")).name,
      interestEnabled = obj.optBoolean("interestEnabled", false),
      interestType = LedgerInterestType.fromRaw(obj.optString("interestType")).name,
      interestRatePercent = rate,
      interestRatePeriod = LedgerInterestPeriod.fromRaw(obj.optString("interestRatePeriod")).name,
      compoundFrequency = LedgerInterestPeriod.fromRaw(obj.optString("compoundFrequency")).name,
      reminderEnabled = obj.optBoolean("reminderEnabled", true),
      createdAt = createdMillis?.let { Timestamp(Date(it)) },
      updatedAt = Timestamp(Date(updatedMillis)),
    )
  }

  private fun motivationToJson(item: MotivationItem, fallbackMillis: Long?): JSONObject {
    val created = item.createdAt?.toDate()?.time ?: fallbackMillis ?: 0L
    val updated = item.updatedAt?.toDate()?.time ?: fallbackMillis ?: created
    return JSONObject().apply {
      put("id", item.id)
      put("title", item.title)
      put("body", item.body)
      MotivationItem.sanitizeImageDataUrl(item.imageDataUrl)?.let { put("imageDataUrl", it) }
      MotivationItem.sanitizeImageUrl(item.imageUrl)?.let { put("imageUrl", it) }
      put("slotOrder", item.slotOrder.coerceIn(0, MotivationItem.MAX_ITEMS - 1))
      put("createdAtMillis", created)
      put("updatedAtMillis", updated)
    }
  }

  private fun jsonToMotivation(obj: JSONObject): MotivationItem? {
    val id = sanitizeId(obj.optString("id")) ?: return null
    val title = obj.optString("title").trim().take(MotivationItem.MAX_TITLE_LENGTH)
    if (title.isEmpty()) return null
    val createdMillis = obj.optLong("createdAtMillis", 0L).takeIf { it > 0L }
    val updatedMillis = obj.optLong("updatedAtMillis", 0L).takeIf { it > 0L }
      ?: createdMillis
      ?: System.currentTimeMillis()
    val dataUrl = if (obj.has("imageDataUrl") && !obj.isNull("imageDataUrl")) {
      MotivationItem.sanitizeImageDataUrl(obj.optString("imageDataUrl"))
    } else null
    val imageUrl = if (obj.has("imageUrl") && !obj.isNull("imageUrl")) {
      MotivationItem.sanitizeImageUrl(obj.optString("imageUrl"))
    } else null
    return MotivationItem(
      id = id,
      title = title,
      body = obj.optString("body", "").trim().take(MotivationItem.MAX_BODY_LENGTH),
      imageDataUrl = dataUrl,
      imageUrl = imageUrl,
      slotOrder = obj.optInt("slotOrder", 0).coerceIn(0, MotivationItem.MAX_ITEMS - 1),
      createdAt = createdMillis?.let { Timestamp(Date(it)) },
      updatedAt = Timestamp(Date(updatedMillis)),
    )
  }

  private fun jsonToTombstones(obj: JSONObject?): Map<String, Long> {
    if (obj == null) return emptyMap()
    val out = linkedMapOf<String, Long>()
    val keys = obj.keys()
    while (keys.hasNext()) {
      val id = sanitizeId(keys.next()) ?: continue
      val deletedAt = obj.optLong(id, 0L)
      if (deletedAt > 0L) {
        out[id] = deletedAt
      }
    }
    return out
  }

  private fun sanitizeId(raw: String): String? {
    val clean = raw.trim().replace(VALID_ID_REGEX, "_").take(128)
    return clean.takeIf { it.isNotEmpty() }
  }

  fun validateLocalPeerUrl(rawUrl: String): Result<ValidatedPeerEndpoint> = runCatching {
    val trimmed = rawUrl.trim()
    require(trimmed.isNotEmpty()) { "Enter your Windows desktop sync address." }
    val normalized = if ("://" in trimmed) trimmed else "http://$trimmed"
    val uri = URI(normalized)
    val scheme = uri.scheme?.lowercase() ?: ""
    require(scheme == "http" || scheme == "https") {
      "Sync URL must start with http:// or https://."
    }
    require(uri.userInfo.isNullOrEmpty() && uri.rawQuery.isNullOrEmpty() && uri.rawFragment.isNullOrEmpty()) {
      "Sync URL must be a plain host and port (no query parameters)."
    }
    val host = uri.host?.trim().orEmpty()
    require(host.isNotEmpty()) { "Invalid host address." }
    val port = if (uri.port != -1) uri.port else if (scheme == "https") 443 else 8765
    require(port in 1024..65535 || (scheme == "https" && port == 443)) {
      "Port must be between 1024 and 65535."
    }
    require(isPrivateOrLocalHost(host)) {
      "Only local Wi-Fi or Windows Hotspot IP addresses (such as 192.168.137.1) are allowed."
    }
    ValidatedPeerEndpoint(
      scheme = scheme,
      host = host,
      port = port,
      baseUrl = "$scheme://$host:$port",
    )
  }

  fun isPrivateOrLocalHost(host: String): Boolean {
    val clean = host.trim().lowercase()
    if (clean == "localhost" || clean.endsWith(".local")) return true
    val ipMatch = IPV4_REGEX.matchEntire(clean)
    if (ipMatch != null) {
      val a = ipMatch.groupValues[1].toIntOrNull() ?: return false
      val b = ipMatch.groupValues[2].toIntOrNull() ?: return false
      val c = ipMatch.groupValues[3].toIntOrNull() ?: return false
      val d = ipMatch.groupValues[4].toIntOrNull() ?: return false
      if (a !in 0..255 || b !in 0..255 || c !in 0..255 || d !in 0..255) return false
      // RFC 1918 private LAN + 169.254 link-local + 127.0.0.1 loopback (blocks 169.254.169.254 metadata)
      if (a == 10) return true
      if (a == 192 && b == 168) return true
      if (a == 172 && b in 16..31) return true
      if (a == 127) return true
      if (a == 169 && b == 254 && !(c == 169 && d == 254)) return true
      return false
    }
    return false
  }

  fun isPrivateLanAddress(address: Inet4Address): Boolean {
    val host = address.hostAddress ?: return false
    return isPrivateOrLocalHost(host)
  }

  fun buildDesktopIntegrationSpec(
    phoneUrl: String?,
    hotspotHostUrl: String?,
    pairingToken: String,
    port: Int,
  ): String {
    val targetPhone = phoneUrl ?: "http://<PHONE_WIFI_IP>:$port"
    val targetPc = hotspotHostUrl ?: "http://192.168.137.1:$port"
    return """
Cadence Local Wi-Fi / Windows 11 Hotspot Sync Protocol (v1)
============================================================
1. Connect mobile Wi-Fi to your Windows 11 Mobile Hotspot.
2. Authentication Header (required for /snapshot & /sync):
   Authorization: Bearer $pairingToken

Option A — Windows 11 App connects to Android Phone (no PC firewall rules needed):
  Android URL : $targetPhone
  mDNS Type   : _cadence-sync._tcp.local.
  GET  $targetPhone/api/v1/health
  GET  $targetPhone/api/v1/snapshot
  POST $targetPhone/api/v1/sync

Option B — Android pushes/pulls automatically to Windows 11 App:
  Run an HTTP server on Windows PC at $targetPc implementing:
  POST /api/v1/sync

Sync JSON Body (used for both POST request & response):
{
  "protocolVersion": 1,
  "clientDevice": "Windows11Desktop",
  "timestampMillis": 1733600000000,
  "tasks": [
    {
      "id": "win_task_1",
      "title": "Prepare slides",
      "notes": "",
      "priority": "HIGH",
      "category": "Work",
      "aimId": "win_aim_1",
      "dueAtMillis": null,
      "reminderEnabled": false,
      "dailyReminderEnabled": false,
      "dailyReminderHour": 9,
      "dailyReminderMinute": 0,
      "dailyReminderRandomEnabled": false,
      "dailyReminderRandomCount": 2,
      "dailyReminderRandomStartHour": 9,
      "dailyReminderRandomEndHour": 21,
      "completed": false,
      "completedAtMillis": null,
      "taskType": "STANDARD",
      "priorityBySubtasks": false,
      "dailyLogs": [],
      "subtasks": [
        {
          "id": "sub_1",
          "title": "Draft outline",
          "completed": false,
          "dueAtMillis": null,
          "reminderEnabled": false,
          "children": []
        }
      ],
      "createdAtMillis": 1733600000000,
      "updatedAtMillis": 1733600000000
    }
  ],
  "timeBlocks": [
    {
      "id": "win_blk_1",
      "title": "Deep Work",
      "notes": "",
      "dayKey": "2026-12-08",
      "startMinuteOfDay": 540,
      "durationMinutes": 120,
      "priority": "HIGH",
      "category": "Work",
      "linkedTaskId": "win_task_1",
      "linkedSubtaskId": "sub_1",
      "aimId": "win_aim_1",
      "completed": false,
      "createdAtMillis": 1733600000000,
      "updatedAtMillis": 1733600000000
    }
  ],
  "journalEntries": [],
  "aims": [
    {
      "id": "win_aim_1",
      "title": "Launch Product Milestone",
      "description": "Long-term quarterly goal",
      "category": "Work",
      "priority": "MEDIUM",
      "horizon": "3M",
      "horizonYears": null,
      "status": "ACTIVE",
      "targetDateKey": null,
      "milestones": [
        { "id": "m_1", "title": "Define scope", "completed": true }
      ],
      "createdAtMillis": 1733600000000,
      "updatedAtMillis": 1733600000000
    }
  ],
  "ledgerEntries": [],
  "deletedTaskIds": {},
  "deletedBlockIds": {},
  "deletedJournalIds": {},
  "deletedAimIds": {},
  "deletedLedgerIds": {}
}
""".trimIndent()
  }
}
