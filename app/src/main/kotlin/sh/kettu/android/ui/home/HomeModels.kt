package sh.kettu.android.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.ClockText
import sh.kettu.android.ui.common.DashedFolderMark
import sh.kettu.android.ui.common.KettuRaise
import sh.kettu.android.ui.common.LazyListKeyUtils
import sh.kettu.android.ui.projects.ProjectRpcActions
import sh.kettu.android.ui.common.ProjectIconMark
import sh.kettu.android.ui.common.SegmentStepState
import sh.kettu.android.ui.common.kettuRaised
import sh.kettu.kit.model.BotChat
import sh.kettu.kit.model.BotChatKind
import sh.kettu.kit.model.BotView
import sh.kettu.kit.model.HOME_TREE_ROWS_SHOWN
import sh.kettu.kit.model.HomeSortableProject
import sh.kettu.kit.model.HomeTreeProjectMeta
import sh.kettu.kit.model.LastTurn
import sh.kettu.kit.model.PinScope
import sh.kettu.kit.model.Project
import sh.kettu.kit.model.ProjectIcon
import sh.kettu.kit.model.ProjectSessionGroup
import sh.kettu.kit.model.ProjectSessionOrder
import sh.kettu.kit.model.SessionAttention
import sh.kettu.kit.model.SessionSort
import sh.kettu.kit.model.SessionSummary
import sh.kettu.kit.model.StepState
import sh.kettu.kit.model.TaskStatus
import sh.kettu.kit.model.TaskSummary
import sh.kettu.kit.model.countedSteps
import sh.kettu.kit.model.homeProjectFoldKey
import java.util.Locale
import sh.kettu.kit.model.limitHomeTreeRows
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

// ============================================================================
// Pure Home domain models (1:1 with iOS HomeProjects.swift, HomeBotsSection.swift, RunLine.swift)
// ============================================================================

/** A Bot and the computer it lives on. */
@Immutable
internal data class HomeBotItem(
    val host: HostModel,
    val hostState: HostUiState,
    val bot: BotView,
) {
    val key: String get() = "${host.id}/${bot.id}"

    /** What it does now, which its row says and the filter goes by. */
    val line: HomeBotLine by lazy(LazyThreadSafetyMode.PUBLICATION) { HomeBotLine.of(this) }

    /** Its chats that are not put away, the main one first. */
    val openChats: List<BotChat> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val open = bot.chats.orEmpty().filter { !it.archived }
        val main = bot.defaultChatId ?: open.firstOrNull { it.kind == BotChatKind.MAIN }?.id
        open.filter { it.id == main } + open.filter { it.id != main }
    }

    /** Where Home keeps whether its chats are open under it. */
    val chatsFoldKey: String get() = "bot:$key"
}

/**
 * The user's own order of the Bots on Home, kept on this device.
 * Bots placed in [savedOrder] appear first in that order; remaining Bots follow oldest-created first.
 */
object HomeBotOrder {
    fun <T> ordered(
        items: List<T>,
        savedOrder: List<String>,
        keyOf: (T) -> String,
        createdAtOf: (T) -> Double,
    ): List<T> {
        val rank = HashMap<String, Int>()
        savedOrder.forEachIndexed { idx, id -> rank.putIfAbsent(id, idx) }
        return items.sortedWith { a, b ->
            val ka = keyOf(a)
            val kb = keyOf(b)
            val ra = rank[ka]
            val rb = rank[kb]
            when {
                ra != null && rb != null -> ra.compareTo(rb)
                ra != null -> -1
                rb != null -> 1
                else -> {
                    val ca = createdAtOf(a)
                    val cb = createdAtOf(b)
                    if (ca != cb) ca.compareTo(cb) else ka.compareTo(kb)
                }
            }
        }
    }

    /** Moves [movingKey] to [targetKey]'s slot within [shownKeys] while keeping hidden-host Bots in place. */
    fun move(
        movingKey: String,
        targetKey: String,
        shownKeys: List<String>,
        savedOrder: List<String>,
    ): List<String>? {
        val order = shownKeys.toMutableList()
        val from = order.indexOf(movingKey)
        val to = order.indexOf(targetKey)
        if (from < 0 || to < 0 || from == to) return null
        order.removeAt(from)
        order.add(to, movingKey)

        val all = savedOrder.toMutableList()
        for (id in shownKeys) {
            if (id !in all) all.add(id)
        }
        val shownSet = order.toSet()
        val next = order.iterator()
        for (i in all.indices) {
            if (all[i] in shownSet && next.hasNext()) {
                all[i] = next.next()
            }
        }
        return all
    }
}

/** Live plan-step progress for a single running session on a Home project row. */
@Immutable
internal data class HomeRunPlan(
    val done: Int,
    val total: Int,
    val number: Int,
)

internal fun SessionSummary.activeRunPlan(): HomeRunPlan? {
    val p = plan ?: return null
    if (p.total <= 0 || p.done >= p.total) return null
    val num = (p.current?.index ?: (p.total - 1)) + 1
    return HomeRunPlan(done = p.done, total = p.total, number = num.coerceIn(1, p.total))
}

/**
 * One stable project row on Home: either a non-archived [Project] on a computer, or that
 * computer's `No project` scratch group (`project == null`).
 */
@Immutable
internal data class HomeProject(
    val host: HostModel,
    val hostState: HostUiState,
    /** Null for No project (scratch sessions). */
    val project: Project?,
    /** Top-level sessions & tasks ordered latest activity first. */
    val nodes: List<HomeNode>,
    /** Whether this project had any live nodes before pinned items were lifted into Pinned. */
    val hasUnliftedNodes: Boolean = nodes.isNotEmpty(),
) {
    val id: String = "${host.id}/${project?.path ?: ":none"}"

    val displayName: String get() = project?.name ?: KettuStrings.t("No project")

    /** The name to sort by. Without a project it is empty, which puts those sessions first. */
    val sortName: String get() = project?.name.orEmpty()

    /** Pin timestamp (ms) for this project or No project; null when unpinned. */
    val pinnedAt: Double? get() = if (project != null) project.pinnedAt else hostState.noProject?.pinnedAt

    /** Pin scope (`"sidebar"` for global; absent/other means on its computer). */
    val pinScope: PinScope? get() = if (project != null) project.pinScope else hostState.noProject?.pinScope

    /** Whether this project (or No project) is pinned at any place. */
    val isPinned: Boolean get() = pinnedAt != null

    /** Whether this project (or No project) is pinned globally in Pinned. */
    val isPinnedGlobally: Boolean get() = pinnedAt != null && pinScope == PinScope.SIDEBAR

    /** Whether this project (or No project) is pinned on its computer. */
    val isPinnedOnComputer: Boolean get() = pinnedAt != null && pinScope != PinScope.SIDEBAR

    /** Returns a copy excluding sessions/tasks already lifted into Pinned or computer-pinned. */
    fun withoutNodes(liftedNodeKeys: Set<String>): HomeProject {
        if (liftedNodeKeys.isEmpty() || nodes.none { it.stableListKey in liftedNodeKeys }) return this
        return copy(
            nodes = nodes.filterNot { it.stableListKey in liftedNodeKeys },
            hasUnliftedNodes = hasUnliftedNodes,
        )
    }

    /** Archived session count for this project (or No project). */
    val archivedCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val currentProject = project
        if (currentProject == null) {
            hostState.archivedSessions.count { it.scratch }
        } else {
            val ownedKeys = projectOwnedNormalizedPathKeys(currentProject)
            hostState.archivedSessions.count { s ->
                !s.scratch && (
                    normalizeProjectPathKey(s.projectPath) in ownedKeys ||
                        (s.projectOwner?.let { normalizeProjectPathKey(it) in ownedKeys } == true)
                    )
            }
        }
    }

    /** Per-project (or No project) session sort saved on the host. */
    val currentSessionSort: SessionSort
        get() = (if (project == null) hostState.noProject?.sessionSort else project.sessionSort)
            ?: SessionSort.ACTIVITY

    /** Whether this project has no active sessions or tasks (used by Show/Hide empty projects). */
    val isEmptyProject: Boolean get() = project != null && !hasUnliftedNodes

    /** 构造供 `HomeProjectSorter` 使用的轻量排序描述符（按需惰性缓存）。 */
    val sortable: HomeSortableProject by lazy(LazyThreadSafetyMode.PUBLICATION) {
        HomeSortableProject(
            id = id,
            isNoProject = project == null,
            name = sortName,
            updatedAt = updatedAt,
            isPinned = isPinned,
        )
    }

    /** How many requests wait for the user in it. */
    val waitingCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        nodes.sumOf { if (it.needsYou) maxOf(1, it.requestsCount) else 0 }
    }

    /** How many of its sessions and tasks run, whatever else waits. */
    val runningCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) { nodes.count { it.group == HomeGroup.Running } }

    val updatedAt: Double by lazy(LazyThreadSafetyMode.PUBLICATION) {
        nodes.firstOrNull()?.updatedAt ?: project?.lastOpenedAt ?: 0.0
    }

    /** Priority second line for [HomeProjectRow] (matches iOS `HomeProject.Line` 1:1). */
    @Immutable
    sealed class Line {
        @Immutable
        data class Waiting(val nodes: List<HomeNode>) : Line()
        @Immutable
        data class Running(val nodes: List<HomeNode>) : Line()
        @Immutable
        data class Stopped(val node: HomeNode, val summary: SessionSummary) : Line()
        @Immutable
        data class Unread(val node: HomeNode) : Line()
        @Immutable
        data class Latest(val node: HomeNode) : Line()
        data object Empty : Line()
    }

    val line: Line by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val waiting = nodes.filter { it.needsYou }
        if (waiting.isNotEmpty()) return@lazy Line.Waiting(waiting)
        val running = nodes.filter { it.group == HomeGroup.Running }
        if (running.isNotEmpty()) return@lazy Line.Running(running)
        stoppedEntry()?.let { (n, s) -> return@lazy Line.Stopped(n, s) }
        nodes.firstOrNull { it.isUnread }?.let { return@lazy Line.Unread(it) }
        nodes.firstOrNull()?.let { Line.Latest(it) } ?: Line.Empty
    }

    private fun stoppedEntry(): Pair<HomeNode, SessionSummary>? {
        nodes.forEachIndexed { idx, node ->
            val summary = node.session ?: return@forEachIndexed
            val reason = summary.lastTurn?.reason
            if (reason == LastTurn.Reason.LIMIT || reason == LastTurn.Reason.FAILED) {
                if (idx == 0 || summary.attention != SessionAttention.NONE) {
                    return node to summary
                }
            }
        }
        return null
    }

    val unreadSessions: List<SessionSummary>
        get() = buildList {
            for (node in nodes) {
                val main = node.session
                if (main != null && main.attention == SessionAttention.UNREAD) add(main)
                for (child in node.children) {
                    val childSession = child.session
                    if (childSession != null && childSession.attention == SessionAttention.UNREAD) add(childSession)
                }
            }
        }

    val unreadTasks: List<TaskSummary>
        get() = buildList {
            for (node in nodes) {
                val task = node.task
                if (task != null && task.unread) add(task)
            }
        }

    /** 零分配短路判断该项目是否存在未读会话或任务，避免触发临时列表分配。 */
    val hasUnread: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        for (node in nodes) {
            if (node.isUnread) return@lazy true
        }
        false
    }

    /** Latest session working in the project's primary folder (for opening Files/Changes/Artifacts). */
    val panelSession: SessionSummary? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        var firstSession: SessionSummary? = null
        for (node in nodes) {
            val s = node.session ?: continue
            if (s.worktree == null) return@lazy s
            if (firstSession == null) firstSession = s
        }
        firstSession
    }

    /**
     * Its sessions and tasks in the order its computer keeps for it, the pinned ones first, with one
     * row for each Bot that has several work sessions here.
     */
    val rows: List<HomeRow> by lazy(LazyThreadSafetyMode.PUBLICATION) { rowGroups().flatMap { it.items } }

    /** [rows] under the headings of a project's page: Pinned, then the days or everything else. */
    fun rowGroups(): List<ProjectSessionGroup<HomeRow>> = homeRowGroups(
        hostId = host.id,
        projectPath = project?.path,
        nodes = nodes,
        sort = currentSessionSort,
        order = if (project == null) hostState.noProject?.sessionOrder else project.sessionOrder,
        pinnedSort = hostState.noProject?.pinnedSessionSort ?: SessionSort.PIN,
        pinnedOrder = hostState.noProject?.pinnedSessionOrder,
    )

    /** The rows Home shows of it: the first five, and any other that waits for the user or runs. */
    val visibleRows: List<HomeRow> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        limitHomeTreeRows(rows, maxShown = HOME_TREE_ROWS_SHOWN) { row -> row.nodes.any { it.needsYou || it.group == HomeGroup.Running } }
    }

    /** Where Home keeps whether it is open. */
    val foldKey: String get() = homeProjectFoldKey(host.id, project?.path)

    val treeMeta: HomeTreeProjectMeta
        get() = HomeTreeProjectMeta(
            id = foldKey,
            isEmpty = nodes.isEmpty(),
            hasActiveAttention = nodes.any { it.needsYou || it.group == HomeGroup.Running },
        )

    companion object {
        /**
         * 生成单台主机的项目行（共享 [HostHomeDerivedCache]，同一状态快照下零重复建树与排序）。
         */
        fun rowsForHost(
            host: HostModel,
            state: HostUiState,
            shownBotIds: Set<String> = emptySet(),
        ): List<HomeProject> = hostHomeDerivedCache(host, state).projects(shownBotIds)

        internal fun computeRowsForHost(
            host: HostModel,
            state: HostUiState,
            tree: List<HomeNode>,
        ): List<HomeProject> {
            val activeProjects = LazyListKeyUtils.deduplicateByKey(
                state.projects.filter { it.archivedAt == null },
            ) { normalizeProjectPathKey(it.path).ifEmpty { it.path } }

            // Map every normalized folder path to its owning active project's primary path:
            // primary paths take precedence, followed by explicit extra folders, then discovered repos.
            val ownerByNormPath = HashMap<String, String>(activeProjects.size * 2)
            for (project in activeProjects) {
                val key = normalizeProjectPathKey(project.path)
                if (key.isNotEmpty()) ownerByNormPath[key] = project.path
            }
            for (project in activeProjects) {
                for (folder in project.folders.orEmpty()) {
                    val key = normalizeProjectPathKey(folder)
                    if (key.isNotEmpty()) ownerByNormPath.putIfAbsent(key, project.path)
                }
            }
            for (project in activeProjects) {
                for (repo in project.repositories.orEmpty()) {
                    val key = normalizeProjectPathKey(repo.path)
                    if (key.isNotEmpty()) ownerByNormPath.putIfAbsent(key, project.path)
                }
            }

            // Retain metadata for archived projects so live unarchived sessions still resolve their name/icon.
            val archivedByNormPath = HashMap<String, Project>()
            for (project in state.projects) {
                if (project.archivedAt == null) continue
                val key = normalizeProjectPathKey(project.path)
                if (key.isNotEmpty()) archivedByNormPath.putIfAbsent(key, project)
                for (folder in project.folders.orEmpty()) {
                    val fKey = normalizeProjectPathKey(folder)
                    if (fKey.isNotEmpty()) archivedByNormPath.putIfAbsent(fKey, project)
                }
            }
            val byPath = HashMap<String, MutableList<HomeNode>>()
            val unmatchedByNormKey = LinkedHashMap<String, Pair<String, MutableList<HomeNode>>>()
            val scratch = mutableListOf<HomeNode>()
            for (node in tree) {
                if (node.scratch) {
                    scratch.add(node)
                    continue
                }
                val normPath = normalizeProjectPathKey(node.projectPath)
                val normOwner = node.projectOwner?.let { normalizeProjectPathKey(it) }.orEmpty()
                val ownerPrimaryPath = ownerByNormPath[normPath] ?: ownerByNormPath[normOwner]
                if (ownerPrimaryPath != null) {
                    byPath.getOrPut(ownerPrimaryPath) { mutableListOf() }.add(node)
                } else {
                    val preferredRaw = node.projectOwner?.takeIf { it.isNotBlank() }
                        ?: node.projectPath.takeIf { it.isNotBlank() }
                    val fallbackNormKey = normOwner.ifEmpty { normPath }
                    if (preferredRaw != null && fallbackNormKey.isNotEmpty()) {
                        val bucket = unmatchedByNormKey.getOrPut(fallbackNormKey) {
                            preferredRaw to mutableListOf()
                        }
                        bucket.second.add(node)
                    } else {
                        scratch.add(node)
                    }
                }
            }

            val out = ArrayList<HomeProject>(activeProjects.size + unmatchedByNormKey.size + 1)
            if (scratch.isNotEmpty() || state.noProject?.pinnedAt != null) {
                out.add(
                    HomeProject(
                        host = host,
                        hostState = state,
                        project = null,
                        nodes = scratch.sortedWith(latestFirst),
                    ),
                )
            }
            val pinnedRaw = activeProjects.filter { it.pinnedAt != null }
            val unpinned = activeProjects.filter { it.pinnedAt == null }
            val pinnedOrder = state.noProject?.pinnedProjectOrder.orEmpty()
            val pinnedRank = HashMap<String, Int>(pinnedOrder.size * 2)
            pinnedOrder.forEachIndexed { idx, p -> pinnedRank.putIfAbsent(p, idx) }
            val pinned = pinnedRaw.sortedWith { a, b ->
                val ra = pinnedRank[a.path]
                val rb = pinnedRank[b.path]
                when {
                    ra != null && rb != null -> if (ra != rb) ra.compareTo(rb) else a.path.compareTo(b.path)
                    ra != null -> -1
                    rb != null -> 1
                    else -> {
                        val ax = a.pinnedAt ?: 0.0
                        val bx = b.pinnedAt ?: 0.0
                        if (ax != bx) ax.compareTo(bx) else a.path.compareTo(b.path)
                    }
                }
            }
            for (project in pinned + unpinned) {
                val list = byPath[project.path].orEmpty().sortedWith(latestFirst)
                out.add(HomeProject(host = host, hostState = state, project = project, nodes = list))
            }

            // Include fallback rows for live non-scratch sessions whose project is not yet in
            // active projects (e.g. sessions arrived before projects.list, or unregistered folder),
            // keeping Home consistent with the computer's All sessions list.
            if (unmatchedByNormKey.isNotEmpty()) {
                val fallbacks = unmatchedByNormKey.entries.map { (normKey, entry) ->
                    val (rawPath, nodes) = entry
                    val sortedNodes = nodes.sortedWith(latestFirst)
                    val archivedMatch = archivedByNormPath[normKey]
                    val fallbackProject = if (archivedMatch != null) {
                        archivedMatch.copy(archivedAt = null)
                    } else {
                        Project(
                            path = rawPath,
                            name = state.projectName(rawPath),
                            lastOpenedAt = sortedNodes.firstOrNull()?.updatedAt ?: 0.0,
                        )
                    }
                    HomeProject(
                        host = host,
                        hostState = state,
                        project = fallbackProject,
                        nodes = sortedNodes,
                    )
                }.sortedWith(
                    compareByDescending<HomeProject> { it.updatedAt }
                        .thenBy { it.project?.path.orEmpty() },
                )
                out.addAll(fallbacks)
            }
            return out
        }

        /**
         * 生成全部主机的平展项目行：`No project` 行在前，随后按主机顺序拼接各主机未归档项目。
         */
        fun rows(
            hostPairs: List<Pair<HostModel, HostUiState>>,
            shownBotIds: Set<String> = emptySet(),
        ): List<HomeProject> {
            val loose = mutableListOf<HomeProject>()
            val placed = mutableListOf<HomeProject>()
            for ((host, state) in hostPairs) {
                for (item in rowsForHost(host, state, shownBotIds)) {
                    if (item.project == null) loose.add(item) else placed.add(item)
                }
            }
            return loose + placed
        }

        private val latestFirst = Comparator<HomeNode> { a, b ->
            if (a.updatedAt != b.updatedAt) b.updatedAt.compareTo(a.updatedAt) else a.id.compareTo(b.id)
        }
    }
}

/**
 * Normalizes a POSIX or Windows project path for cross-field matching (`project.path`,
 * `project.folders`, `project.repositories`, `session.projectPath`, and `session.projectOwner`).
 */
internal fun normalizeProjectPathKey(path: String): String {
    val trimmed = path.trim()
    if (trimmed.isEmpty()) return ""
    val isWindows = (trimmed.length >= 2 && trimmed[1] == ':' && trimmed[0].isLetter()) ||
        trimmed.startsWith("\\\\") ||
        ('\\' in trimmed && !trimmed.startsWith("/"))
    if (isWindows) {
        val unified = trimmed.replace('\\', '/')
        val collapsed = unified.trimEnd('/')
        val base = when {
            collapsed.length == 2 && collapsed[1] == ':' -> "$collapsed/"
            collapsed.isEmpty() -> "/"
            else -> collapsed
        }
        return base.lowercase(Locale.ROOT)
    }
    val collapsed = trimmed.trimEnd('/')
    return collapsed.ifEmpty { "/" }
}

private fun projectOwnedNormalizedPathKeys(project: Project): Set<String> {
    val keys = HashSet<String>()
    normalizeProjectPathKey(project.path).takeIf { it.isNotEmpty() }?.let(keys::add)
    for (folder in project.folders.orEmpty()) {
        normalizeProjectPathKey(folder).takeIf { it.isNotEmpty() }?.let(keys::add)
    }
    for (repo in project.repositories.orEmpty()) {
        normalizeProjectPathKey(repo.path).takeIf { it.isNotEmpty() }?.let(keys::add)
    }
    return keys
}

internal val HomeNode.waitingTitle: String
    get() {
        if (ownWaits) return title
        val askingChild = children.firstOrNull { it.waits }
        return askingChild?.session?.displayTitle ?: title
    }

internal val HomeNode.runningSession: SessionSummary?
    get() {
        if (session != null && session.isWorking) return session
        return children.firstOrNull { it.running }?.session ?: session
    }

// ============================================================================
// Shared UI tiles & formatting helpers (reused across Home, ProjectPage,
// Overview, Search, NewSession, Bots)
// ============================================================================

private val ProjectTileShape = RoundedCornerShape(10.dp)

/** Leading white raised tile for a project (or dashed folder for No project). */
@Composable
internal fun ProjectTile(
    project: Project?,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    Box(
        modifier = modifier
            .size(size)
            .kettuRaised(
                raise = KettuRaise.Card,
                shape = ProjectTileShape,
                fill = colors.card,
                borderColor = colors.line,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (project != null) {
            ProjectIconMark(
                icon = project.icon,
                size = 19.dp,
                imageSize = (size * 0.70f).coerceAtLeast(19.dp),
                isRepository = project.isRepository,
            )
        } else {
            DashedFolderMark(size = 18.dp, color = colors.iconInk)
        }
    }
}

@Composable
internal fun SessionAgentBubble(agentId: String) {
    val colors = Palette.colors
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(colors.subtle),
        contentAlignment = Alignment.Center,
    ) {
        AgentMark(agentId = agentId, size = 17.dp)
    }
}

internal fun greetingForNow(name: String?): String {
    val hour = LocalTime.now().hour
    val base = when (hour) {
        in 5..11 -> KettuStrings.t("Good morning")
        in 12..17 -> KettuStrings.t("Good afternoon")
        in 18..22 -> KettuStrings.t("Good evening")
        else -> KettuStrings.t("Up late")
    }
    val clean = name?.trim()?.takeIf { it.isNotEmpty() } ?: return base
    return KettuStrings.tf("%@, %@", base, clean)
}

internal fun TaskSummary.toSegmentStates(): List<SegmentStepState> =
    if (countedSteps.isEmpty()) {
        listOf(if (endedEarly) SegmentStepState.Done else SegmentStepState.Pending)
    } else {
        countedSteps.map { step ->
            when {
                step.state == StepState.DONE -> SegmentStepState.Done
                step.heldByUser != null || status == TaskStatus.CANCELLED -> SegmentStepState.Pending
                step.state == StepState.RUNNING -> SegmentStepState.Running
                step.state == StepState.NEEDS_YOU -> SegmentStepState.Waiting
                step.state == StepState.ERROR -> SegmentStepState.Failed
                else -> SegmentStepState.Pending
            }
        }
    }

/** The time of day today, "Yesterday", else the day: for rows where how long ago matters less. */
@JvmOverloads
internal fun formatRelativeClock(
    epochMs: Double,
    nowMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    if (epochMs <= 0.0) return ""
    val at = Instant.ofEpochMilli(epochMs.toLong()).atZone(zoneId)
    val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
    return when (at.toLocalDate()) {
        today -> ClockText.time(at)
        today.minusDays(1) -> KettuStrings.t("Yesterday")
        else -> ClockText.day(at)
    }
}

/** How long ago within the hour and today, "Yesterday", else the day. */
@JvmOverloads
internal fun formatShortAgo(
    epochMs: Double,
    nowMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    if (epochMs <= 0.0) return ""
    val seconds = ((nowMs - epochMs.toLong()) / 1000L).coerceAtLeast(0L)
    val at = Instant.ofEpochMilli(epochMs.toLong()).atZone(zoneId)
    val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
    return when {
        seconds < 60L -> KettuStrings.t("Now")
        seconds < 3600L -> KettuStrings.tf("%lld min", seconds / 60L)
        at.toLocalDate() == today -> KettuStrings.tf("%lld h", seconds / 3600L)
        at.toLocalDate() == today.minusDays(1) -> KettuStrings.t("Yesterday")
        else -> ClockText.day(at)
    }
}

internal fun formatElapsedSince(startedAtMs: Double): String {
    val diffSec = ((System.currentTimeMillis() - startedAtMs.toLong()) / 1000L).coerceAtLeast(0L)
    val mins = diffSec / 60L
    val secs = diffSec % 60L
    val isZh = KettuStrings.isChinese()
    return when {
        mins >= 60L -> if (isZh) "${mins / 60L} 小时 ${mins % 60L} 分钟" else "${mins / 60L}h ${mins % 60L}m"
        mins > 0L -> if (isZh) "${mins} 分 ${secs} 秒" else "${mins}m ${secs}s"
        else -> if (isZh) "${secs} 秒" else "${secs}s"
    }
}

/**
 * Formats a future plan-limit reset timestamp in [zoneId] and the active app locale.
 * Same-day resets say the time; others say the localized date before it.
 * Returns `null` when [resetsAtMs] is invalid or not strictly after [nowMs].
 */
internal fun formatLimitResetTime(
    resetsAtMs: Double,
    nowMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    isChinese: Boolean = KettuStrings.isChinese(),
): String? {
    if (
        !resetsAtMs.isFinite() ||
        resetsAtMs <= 0.0 ||
        resetsAtMs <= nowMs.toDouble() ||
        resetsAtMs >= Long.MAX_VALUE.toDouble()
    ) {
        return null
    }
    val resetEpochMs = resetsAtMs.toLong()
    if (resetEpochMs <= nowMs) return null
    return runCatching {
        timeOrDay(
            Instant.ofEpochMilli(resetEpochMs).atZone(zoneId),
            Instant.ofEpochMilli(nowMs).atZone(zoneId),
            isChinese,
        )
    }.getOrNull()
}

internal fun formatAbnormalTurnLine(
    lastTurn: LastTurn?,
    nowMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): Pair<String, Boolean>? {
    if (lastTurn == null) return null
    return when (lastTurn.reason) {
        LastTurn.Reason.LIMIT -> {
            val label = lastTurn.limit?.label?.takeIf { it.isNotBlank() } ?: KettuStrings.t("Subscription plan")
            val reset = lastTurn.limit?.resetsAt
                ?.let { formatLimitResetTime(it, nowMs = nowMs, zoneId = zoneId) }
                ?.takeIf { it.isNotBlank() }
            val text = if (reset != null) {
                KettuStrings.tf("%@ full until %@", label, reset)
            } else {
                KettuStrings.tf("%@ limit reached", label)
            }
            text to true
        }
        LastTurn.Reason.FAILED -> {
            val firstLine = lastTurn.error?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                ?: KettuStrings.t("The last turn failed")
            firstLine to true
        }
        LastTurn.Reason.CANCELLED -> KettuStrings.t("Cancelled") to false
        else -> null
    }
}

/** The time today, else the day before it. */
private fun timeOrDay(at: ZonedDateTime, now: ZonedDateTime, chinese: Boolean): String {
    val time = ClockText.time(at, chinese)
    return when {
        at.toLocalDate() == now.toLocalDate() -> time
        chinese -> "${ClockText.day(at, chinese)} $time"
        else -> "${ClockText.day(at, chinese)}, $time"
    }
}

internal fun formatLimitResetShort(
    resetsAtMs: Double,
    nowMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val target = Instant.ofEpochMilli(resetsAtMs.toLong()).atZone(zoneId)
    val now = Instant.ofEpochMilli(nowMs).atZone(zoneId)
    return KettuStrings.tf("resets %@", timeOrDay(target, now, KettuStrings.isChinese()))
}
