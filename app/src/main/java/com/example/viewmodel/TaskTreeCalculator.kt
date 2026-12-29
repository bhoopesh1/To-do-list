package com.example.viewmodel

import com.example.data.model.AimItem
import com.example.data.model.JournalEntryItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TimeBlockItem
import com.example.data.repository.ReparentBlockPatch
import com.example.data.repository.ReparentJournalPatch
import com.example.data.repository.ReparentTaskPatch

data class TaskTreeProgress(
  val directDone: Int,
  val directTotal: Int,
  val subtreeDone: Int,
  val subtreeTotal: Int,
  val hasIncompleteChildren: Boolean,
  val hasIncompleteLegacySubtasks: Boolean,
  val hasIncompleteAny: Boolean,
)

sealed interface ReparentTarget {
  val aimId: String?
  val milestoneId: String?

  data class General(
    override val aimId: String? = null,
    override val milestoneId: String? = null,
  ) : ReparentTarget

  data class AimRoot(
    override val aimId: String,
    val aimOnly: Boolean? = null,
  ) : ReparentTarget {
    override val milestoneId: String? = null
  }

  data class Milestone(
    override val aimId: String,
    override val milestoneId: String,
    val aimOnly: Boolean? = null,
  ) : ReparentTarget

  data class ChildTask(
    val parentTaskId: String,
    override val aimId: String?,
    override val milestoneId: String?,
    val aimOnly: Boolean? = null,
  ) : ReparentTarget
}

data class ReparentPlan(
  val valid: Boolean,
  val isSameLocation: Boolean,
  val errorMessage: String? = null,
  val taskUpdates: List<ReparentTaskPatch> = emptyList(),
  val journalUpdates: List<ReparentJournalPatch> = emptyList(),
  val blockUpdates: List<ReparentBlockPatch> = emptyList(),
  val descendantCount: Int = 0,
  val reopenedAncestorCount: Int = 0,
)

data class TaskTreeRow(
  val task: TaskItem,
  val depth: Int,
  val siblingIndex: Int,
  val siblingCount: Int,
  val childCount: Int,
  val treeProgress: TaskTreeProgress,
  val isExpanded: Boolean,
  val isAncestorMatchOnly: Boolean = false,
)

object TaskTreeCalculator {
  private val PRIORITY_RANK = mapOf(
    TaskPriority.HIGH to 0,
    TaskPriority.MEDIUM to 1,
    TaskPriority.LOW to 2,
  )

  fun taskCreatedMillis(task: TaskItem): Long =
    task.createdAt?.toDate()?.time ?: Long.MAX_VALUE

  fun sortSiblings(tasks: List<TaskItem>): List<TaskItem> {
    return tasks.sortedWith(
      Comparator { a, b ->
        if (a.completed != b.completed) return@Comparator if (a.completed) 1 else -1
        val aOrder = a.sortOrder
        val bOrder = b.sortOrder
        if (aOrder != null && bOrder != null && aOrder != bOrder) {
          return@Comparator aOrder.compareTo(bOrder)
        }
        if (aOrder != null && bOrder == null) return@Comparator -1
        if (aOrder == null && bOrder != null) return@Comparator 1
        val aP = PRIORITY_RANK[a.priorityTier] ?: 1
        val bP = PRIORITY_RANK[b.priorityTier] ?: 1
        if (aP != bP) return@Comparator aP.compareTo(bP)
        val cDiff = taskCreatedMillis(a).compareTo(taskCreatedMillis(b))
        if (cDiff != 0) return@Comparator cDiff
        a.title.compareTo(b.title, ignoreCase = true)
      }
    )
  }

  fun buildTaskByIdMap(allTasks: List<TaskItem>): Map<String, TaskItem> =
    allTasks.associateBy { it.id }

  fun buildChildrenMap(allTasks: List<TaskItem>): Map<String, List<TaskItem>> {
    val taskIds = allTasks.asSequence().map { it.id }.toHashSet()
    val grouped = LinkedHashMap<String, MutableList<TaskItem>>()
    for (task in allTasks) {
      val parentId = task.parentTaskId?.takeIf { it.isNotBlank() && it != task.id && it in taskIds }
        ?: continue
      grouped.getOrPut(parentId) { mutableListOf() }.add(task)
    }
    val sorted = LinkedHashMap<String, List<TaskItem>>(grouped.size)
    for ((parentId, children) in grouped) {
      sorted[parentId] = sortSiblings(children)
    }
    return sorted
  }

  fun collectDescendantIds(
    taskId: String,
    childrenMap: Map<String, List<TaskItem>>,
  ): List<String> {
    val visited = HashSet<String>().apply { add(taskId) }
    val result = mutableListOf<String>()
    val queue = ArrayDeque<String>().apply { add(taskId) }
    while (queue.isNotEmpty()) {
      val currentId = queue.removeFirst()
      val children = childrenMap[currentId] ?: continue
      for (child in children) {
        if (!visited.add(child.id)) continue
        result.add(child.id)
        queue.add(child.id)
      }
    }
    return result
  }

  fun getAncestorIds(
    task: TaskItem,
    taskById: Map<String, TaskItem>,
  ): List<String> {
    val visited = HashSet<String>().apply { add(task.id) }
    val ancestors = mutableListOf<String>()
    var cursor = task.parentTaskId?.takeIf { it.isNotBlank() }
    while (cursor != null && visited.add(cursor)) {
      val parent = taskById[cursor] ?: break
      ancestors.add(parent.id)
      cursor = parent.parentTaskId?.takeIf { it.isNotBlank() }
    }
    return ancestors
  }

  fun computeTaskDepth(
    task: TaskItem,
    taskById: Map<String, TaskItem>,
  ): Int = getAncestorIds(task, taskById).size

  fun getTaskTreeProgress(
    task: TaskItem,
    childrenMap: Map<String, List<TaskItem>>,
  ): TaskTreeProgress {
    val directChildren = childrenMap[task.id].orEmpty()
    val directTotal = directChildren.size
    val directDone = directChildren.count { it.completed }
    var subtreeTotal = 0
    var subtreeDone = 0
    var hasIncompleteChildren = false
    val visited = HashSet<String>().apply { add(task.id) }
    val stack = ArrayDeque<TaskItem>().apply { addAll(directChildren) }
    while (stack.isNotEmpty()) {
      val node = stack.removeLast()
      if (!visited.add(node.id)) continue
      subtreeTotal += 1
      if (node.completed) {
        subtreeDone += 1
      } else {
        hasIncompleteChildren = true
      }
      if (node.subtasks.any { !it.completed }) {
        hasIncompleteChildren = true
      }
      val next = childrenMap[node.id]
      if (!next.isNullOrEmpty()) {
        for (child in next) {
          if (child.id !in visited) stack.add(child)
        }
      }
    }
    val hasIncompleteLegacy = task.subtasks.any { !it.completed }
    return TaskTreeProgress(
      directDone = directDone,
      directTotal = directTotal,
      subtreeDone = subtreeDone,
      subtreeTotal = subtreeTotal,
      hasIncompleteChildren = hasIncompleteChildren,
      hasIncompleteLegacySubtasks = hasIncompleteLegacy,
      hasIncompleteAny = hasIncompleteChildren || hasIncompleteLegacy,
    )
  }

  fun buildReparentPlan(
    sourceTask: TaskItem,
    target: ReparentTarget,
    allTasks: List<TaskItem>,
    allJournalEntries: List<JournalEntryItem>,
    allBlocks: List<TimeBlockItem>,
  ): ReparentPlan {
    val taskById = buildTaskByIdMap(allTasks)
    val childrenMap = buildChildrenMap(allTasks)
    val descendantIds = collectDescendantIds(sourceTask.id, childrenMap)
    val descendantSet = descendantIds.toHashSet()

    val curAimId = sourceTask.aimId?.takeIf { it.isNotBlank() }
    val curMilestoneId = sourceTask.milestoneId?.takeIf { it.isNotBlank() }
    val curParentId = sourceTask.parentTaskId?.takeIf { it.isNotBlank() }

    val nextAimId = target.aimId?.takeIf { it.isNotBlank() }
    val nextMilestoneId = if (nextAimId != null) target.milestoneId?.takeIf { it.isNotBlank() } else null
    val nextParentId = if (target is ReparentTarget.ChildTask) target.parentTaskId.takeIf { it.isNotBlank() } else null
    val requestedAimOnly = when (target) {
      is ReparentTarget.General -> false
      is ReparentTarget.AimRoot -> target.aimOnly
      is ReparentTarget.Milestone -> target.aimOnly
      is ReparentTarget.ChildTask -> target.aimOnly
    }

    if (target is ReparentTarget.ChildTask) {
      if (target.parentTaskId == sourceTask.id || target.parentTaskId in descendantSet) {
        return ReparentPlan(
          valid = false,
          isSameLocation = false,
          errorMessage = "A task cannot be moved inside itself or one of its own subtasks.",
          descendantCount = descendantIds.size,
        )
      }
      if (target.parentTaskId !in taskById) {
        return ReparentPlan(
          valid = false,
          isSameLocation = false,
          errorMessage = "Selected parent task is no longer available.",
          descendantCount = descendantIds.size,
        )
      }
    }

    val isSameLocation = curAimId == nextAimId &&
      curMilestoneId == nextMilestoneId &&
      curParentId == nextParentId &&
      (requestedAimOnly == null || requestedAimOnly == sourceTask.aimOnly)

    if (isSameLocation) {
      return ReparentPlan(
        valid = false,
        isSameLocation = true,
        errorMessage = "This task is already in that location.",
        descendantCount = descendantIds.size,
      )
    }

    val subtreeSet = HashSet<String>(descendantIds.size + 1).apply {
      add(sourceTask.id)
      addAll(descendantIds)
    }
    var subtreeHasIncomplete = !sourceTask.completed || sourceTask.subtasks.any { !it.completed }
    if (!subtreeHasIncomplete) {
      for (id in descendantIds) {
        val desc = taskById[id] ?: continue
        if (!desc.completed || desc.subtasks.any { !it.completed }) {
          subtreeHasIncomplete = true
          break
        }
      }
    }

    val taskUpdates = mutableListOf(
      ReparentTaskPatch(
        taskId = sourceTask.id,
        aimId = nextAimId,
        milestoneId = nextMilestoneId,
        parentTaskId = nextParentId,
        aimOnly = requestedAimOnly,
      )
    )

    val changedAimOrMsIds = HashSet<String>()
    val changedAimIds = HashSet<String>()
    if (curAimId != nextAimId || curMilestoneId != nextMilestoneId) {
      changedAimOrMsIds.add(sourceTask.id)
    }
    if (curAimId != nextAimId) {
      changedAimIds.add(sourceTask.id)
    }

    for (descId in descendantIds) {
      val desc = taskById[descId] ?: continue
      val descAimId = desc.aimId?.takeIf { it.isNotBlank() }
      val descMsId = desc.milestoneId?.takeIf { it.isNotBlank() }
      if (descAimId != nextAimId || descMsId != nextMilestoneId || requestedAimOnly != null) {
        taskUpdates.add(
          ReparentTaskPatch(
            taskId = desc.id,
            aimId = nextAimId,
            milestoneId = nextMilestoneId,
            parentTaskId = desc.parentTaskId?.takeIf { it.isNotBlank() },
            aimOnly = requestedAimOnly,
          )
        )
        if (descAimId != nextAimId || descMsId != nextMilestoneId) {
          changedAimOrMsIds.add(desc.id)
        }
        if (descAimId != nextAimId) {
          changedAimIds.add(desc.id)
        }
      }
    }

    var reopenedAncestorCount = 0
    if (target is ReparentTarget.ChildTask && subtreeHasIncomplete) {
      val targetParent = taskById[target.parentTaskId]
      if (targetParent != null) {
        val chain = listOf(targetParent.id) + getAncestorIds(targetParent, taskById)
        for (ancId in chain) {
          val anc = taskById[ancId] ?: continue
          if (!anc.completed || anc.id in subtreeSet) continue
          taskUpdates.add(
            ReparentTaskPatch(
              taskId = anc.id,
              aimId = anc.aimId?.takeIf { it.isNotBlank() },
              milestoneId = anc.milestoneId?.takeIf { it.isNotBlank() },
              parentTaskId = anc.parentTaskId?.takeIf { it.isNotBlank() },
              reopen = true,
            )
          )
          reopenedAncestorCount += 1
        }
      }
    }

    val journalUpdates = mutableListOf<ReparentJournalPatch>()
    if (changedAimOrMsIds.isNotEmpty()) {
      for (entry in allJournalEntries) {
        val tId = entry.taskId?.takeIf { it.isNotBlank() } ?: continue
        if (tId !in changedAimOrMsIds) continue
        if (entry.aimId?.takeIf { it.isNotBlank() } == nextAimId &&
          entry.milestoneId?.takeIf { it.isNotBlank() } == nextMilestoneId
        ) continue
        journalUpdates.add(
          ReparentJournalPatch(
            entryId = entry.id,
            aimId = nextAimId,
            milestoneId = nextMilestoneId,
          )
        )
      }
    }

    val blockUpdates = mutableListOf<ReparentBlockPatch>()
    if (changedAimIds.isNotEmpty()) {
      for (block in allBlocks) {
        val tId = block.linkedTaskId?.takeIf { it.isNotBlank() } ?: continue
        if (tId !in changedAimIds) continue
        if (block.aimId?.takeIf { it.isNotBlank() } == nextAimId) continue
        blockUpdates.add(
          ReparentBlockPatch(
            blockId = block.id,
            aimId = nextAimId,
          )
        )
      }
    }

    return ReparentPlan(
      valid = true,
      isSameLocation = false,
      errorMessage = null,
      taskUpdates = taskUpdates,
      journalUpdates = journalUpdates,
      blockUpdates = blockUpdates,
      descendantCount = descendantIds.size,
      reopenedAncestorCount = reopenedAncestorCount,
    )
  }

  /**
   * Flattens a hierarchical task tree into indented rows for Compose LazyColumn rendering.
   * When [matchedIds] is provided (e.g., after search/status filtering), matched tasks AND their
   * ancestor chains remain visible so nested matches stay grounded in their parent context.
   */
  fun flattenVisibleTree(
    scopeTasks: List<TaskItem>,
    matchedIds: Set<String>? = null,
    expandedIds: Set<String> = emptySet(),
    autoExpandAllWhenFiltered: Boolean = true,
  ): List<TaskTreeRow> {
    if (scopeTasks.isEmpty()) return emptyList()
    val byId = buildTaskByIdMap(scopeTasks)
    val childrenMap = buildChildrenMap(scopeTasks)
    val visibleSet: Set<String> = if (matchedIds == null) {
      byId.keys
    } else {
      val keep = HashSet<String>()
      for (id in matchedIds) {
        val task = byId[id] ?: continue
        keep.add(id)
        for (anc in getAncestorIds(task, byId)) {
          keep.add(anc)
        }
      }
      keep
    }

    val roots = sortSiblings(
      scopeTasks.filter { task ->
        task.id in visibleSet &&
          (task.parentTaskId.isNullOrBlank() || task.parentTaskId !in visibleSet)
      }
    )

    val rows = mutableListOf<TaskTreeRow>()
    val visited = HashSet<String>()
    val forceExpand = matchedIds != null && autoExpandAllWhenFiltered

    fun walk(nodes: List<TaskItem>, depth: Int) {
      val count = nodes.size
      nodes.forEachIndexed { idx, task ->
        if (!visited.add(task.id)) return@forEachIndexed
        val allChildren = childrenMap[task.id].orEmpty()
        val visibleChildren = allChildren.filter { it.id in visibleSet }
        val hasChildren = visibleChildren.isNotEmpty()
        val isExpanded = forceExpand || task.id in expandedIds
        val progress = getTaskTreeProgress(task, childrenMap)
        val isAncestorOnly = matchedIds != null && task.id !in matchedIds
        rows.add(
          TaskTreeRow(
            task = task,
            depth = depth,
            siblingIndex = idx,
            siblingCount = count,
            childCount = allChildren.size,
            treeProgress = progress,
            isExpanded = isExpanded && hasChildren,
            isAncestorMatchOnly = isAncestorOnly,
          )
        )
        if (hasChildren && isExpanded) {
          walk(visibleChildren, depth + 1)
        }
      }
    }

    walk(roots, 0)
    return rows
  }

  /**
   * Computes dense `sortOrder` updates after moving [taskId] up or down within [orderedSiblingIds].
   */
  fun computeSiblingReorderUpdates(
    orderedSiblingIds: List<String>,
    taskId: String,
    moveUp: Boolean,
  ): List<Pair<String, Int>> {
    val idx = orderedSiblingIds.indexOf(taskId)
    if (idx < 0) return emptyList()
    val targetIdx = if (moveUp) idx - 1 else idx + 1
    if (targetIdx !in orderedSiblingIds.indices) return emptyList()
    val reordered = orderedSiblingIds.toMutableList()
    val item = reordered.removeAt(idx)
    reordered.add(targetIdx, item)
    return reordered.mapIndexed { i, id -> id to i }
  }

  /**
   * Returns a human-friendly target label for MoveTaskSheet previews.
   */
  fun describeLocation(
    target: ReparentTarget,
    aims: List<AimItem>,
    allTasks: List<TaskItem>,
  ): String {
    return when (target) {
      is ReparentTarget.General -> "General Tasks"
      is ReparentTarget.AimRoot -> {
        val aimTitle = aims.firstOrNull { it.id == target.aimId }?.title ?: "Aim"
        if (target.aimOnly == true) "$aimTitle (Aim only)" else aimTitle
      }
      is ReparentTarget.Milestone -> {
        val aim = aims.firstOrNull { it.id == target.aimId }
        val ms = aim?.milestones?.firstOrNull { it.id == target.milestoneId }
        "${aim?.title ?: "Aim"} › ${ms?.title ?: "Milestone"}"
      }
      is ReparentTarget.ChildTask -> {
        val parent = allTasks.firstOrNull { it.id == target.parentTaskId }
        "Under \"${parent?.title ?: "Task"}\""
      }
    }
  }
}
