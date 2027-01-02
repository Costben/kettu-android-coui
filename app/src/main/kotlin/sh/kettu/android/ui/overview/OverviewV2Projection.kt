package sh.kettu.android.ui.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.OverviewV2Store
import sh.kettu.kit.model.BotView
import sh.kettu.kit.model.InboxSenderThread
import sh.kettu.kit.model.LastTurn
import sh.kettu.kit.model.OverviewBucket
import sh.kettu.kit.model.OverviewKind
import sh.kettu.kit.model.Routine
import sh.kettu.kit.model.SessionAttention
import sh.kettu.kit.model.SessionOrigin
import sh.kettu.kit.model.SessionStatus
import sh.kettu.kit.model.SessionSummary
import sh.kettu.kit.model.TaskStatus
import sh.kettu.kit.model.TaskSummary

internal sealed interface OverviewWorkPayload {
    data class Workflow(val task: TaskSummary) : OverviewWorkPayload
    data class Session(
        val summary: SessionSummary,
        val bot: BotView? = null,
        val subSessions: List<SessionSummary> = emptyList(),
    ) : OverviewWorkPayload
    data class RoutineItem(val routine: Routine) : OverviewWorkPayload
    data class InboxHandOff(val thread: InboxSenderThread) : OverviewWorkPayload
}

internal data class OverviewWorkItem(
    val id: String,
    val host: HostModel,
    val hostName: String,
    val projectPath: String?,
    val projectName: String,
    val kind: OverviewKind,
    val bucket: OverviewBucket,
    val title: String,
    val activityLine: String,
    val updatedAt: Double,
    val unread: Boolean,
    val payload: OverviewWorkPayload,
) {
    val task: TaskSummary? get() = (payload as? OverviewWorkPayload.Workflow)?.task
    val session: SessionSummary? get() = (payload as? OverviewWorkPayload.Session)?.summary
    val bot: BotView? get() = (payload as? OverviewWorkPayload.Session)?.bot
    val routine: Routine? get() = (payload as? OverviewWorkPayload.RoutineItem)?.routine
    val inboxHandOff: InboxSenderThread? get() = (payload as? OverviewWorkPayload.InboxHandOff)?.thread

    val canStop: Boolean
        get() = when (val p = payload) {
            is OverviewWorkPayload.Workflow -> p.task.status == TaskStatus.RUNNING
            is OverviewWorkPayload.Session -> bucket == OverviewBucket.RUNNING || bucket == OverviewBucket.WAITING
            is OverviewWorkPayload.RoutineItem -> p.routine.activity is Routine.Activity.Running || p.routine.activity is Routine.Activity.Starting
            is OverviewWorkPayload.InboxHandOff -> false
        }

    val canResume: Boolean
        get() {
            val s = (payload as? OverviewWorkPayload.Session)?.summary ?: return false
            if (s.interrupted != null) return true
            if (bucket == OverviewBucket.STOPPED && s.lastTurn?.reason == LastTurn.Reason.CANCELLED) return true
            return false
        }

    val canArchive: Boolean
        get() = when (val p = payload) {
            is OverviewWorkPayload.Workflow -> p.task.status != TaskStatus.RUNNING
            is OverviewWorkPayload.Session -> !canStop
            is OverviewWorkPayload.RoutineItem, is OverviewWorkPayload.InboxHandOff -> false
        }

    val stepProgress: Pair<Int, Int>?
        get() {
            val plan = (payload as? OverviewWorkPayload.Session)?.summary?.plan ?: return null
            if (plan.total <= 0) return null
            val current = minOf(
                plan.total,
                maxOf(plan.done + if (plan.done < plan.total) 1 else 0, (plan.current?.index ?: plan.done) + 1),
            )
            return current to plan.total
        }

    fun toBatchTarget(): OverviewV2Store.BatchTarget? = when (val p = payload) {
        is OverviewWorkPayload.Session -> OverviewV2Store.BatchTarget.Session(id, title, host, p.summary.id)
        is OverviewWorkPayload.Workflow -> OverviewV2Store.BatchTarget.Workflow(id, title, host, p.task.id)
        is OverviewWorkPayload.RoutineItem -> p.routine.activeRun?.sessionId?.let { sid ->
            OverviewV2Store.BatchTarget.RoutineRun(id, title, host, sid)
        }
        is OverviewWorkPayload.InboxHandOff -> null
    }
}

internal data class OverviewProjectGroup(
    val id: String,
    val name: String,
    val isNoProject: Boolean,
    val items: List<OverviewWorkItem>,
)

internal data class OverviewProjectedItems(
    val active: List<OverviewWorkItem>,
    val idle: List<OverviewWorkItem>,
    val quietProjects: Int,
) {
    fun kindCounts(): Map<OverviewKind, Int> {
        val counts = HashMap<OverviewKind, Int>()
        counts[OverviewKind.ALL] = active.size
        for (kind in OverviewKind.entries) {
            if (kind != OverviewKind.ALL) {
                counts[kind] = active.count { it.kind == kind }
            }
        }
        return counts
    }

    fun groups(kind: OverviewKind): List<OverviewProjectGroup> {
        val filtered = if (kind == OverviewKind.ALL) active else active.filter { it.kind == kind }
        val byProject = filtered.groupBy { item ->
            val key = item.projectName.ifBlank { NO_PROJECT_KEY }
            key to item.projectPath.isNullOrBlank()
        }
        return byProject.entries.map { (keyPair, list) ->
            val sorted = list.sortedWith(
                compareBy<OverviewWorkItem> { it.bucket.rank }
                    .thenByDescending { it.updatedAt }
                    .thenBy { it.id },
            )
            OverviewProjectGroup(
                id = if (keyPair.second) NO_PROJECT_KEY else keyPair.first,
                name = if (keyPair.second) KettuStrings.t("No project") else keyPair.first,
                isNoProject = keyPair.second,
                items = sorted,
            )
        }.sortedWith(
            compareBy<OverviewProjectGroup> { it.items.minOfOrNull { item -> item.bucket.rank } ?: 99 }
                .thenBy { it.isNoProject }
                .thenByDescending { it.items.maxOfOrNull { item -> item.updatedAt } ?: 0.0 },
        )
    }

    companion object {
        private const val NO_PROJECT_KEY = ":no-project"
    }
}

@Composable
internal fun rememberOverviewProjectedItems(app: AppModel): OverviewProjectedItems {
    val appState by app.state.collectAsState()
    val inboxState by app.agentInbox.state.collectAsState()
    val requestSnapshot by app.requests.state.collectAsState()
    val hosts = appState.hosts
    val hostStates: Map<String, HostUiState> = hosts.associate { it.id to it.state.collectAsState().value }

    return remember(hosts, hostStates, inboxState, requestSnapshot.routinesByHost) {
        projectOverviewItems(
            hosts = hosts,
            hostStates = hostStates,
            routinesByHost = requestSnapshot.routinesByHost,
            inboxThreads = app.agentInbox.senderThreads(inboxState),
        )
    }
}

private fun projectOverviewItems(
    hosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    routinesByHost: Map<String, List<Routine>>,
    inboxThreads: List<InboxSenderThread>,
): OverviewProjectedItems {
    val active = mutableListOf<OverviewWorkItem>()
    val idle = mutableListOf<OverviewWorkItem>()
    val allProjectKeys = HashSet<String>()
    val activeProjectKeys = HashSet<String>()
    val coveredSessionIds = HashSet<String>()
    val coveredTaskIds = HashSet<String>()

    for (host in hosts) {
        val st = hostStates[host.id] ?: continue
        val hostName = st.name
        val projectNames = st.projects.associate { it.path to it.name }
        val botsById = st.bots.associateBy { it.id }

        fun resolveProjectName(path: String?): String {
            if (path.isNullOrBlank()) return ""
            return projectNames[path] ?: path.substringAfterLast('/')
        }

        for (p in st.projects) {
            if (p.archivedAt == null) allProjectKeys.add(p.name)
        }

        // 1. Workflow tasks
        for (task in st.tasks) {
            if (task.archivedAt != null) continue
            val bucket = when {
                task.needsYou -> OverviewBucket.WAITING
                task.error || task.status == TaskStatus.CANCELLED -> OverviewBucket.STOPPED
                task.status == TaskStatus.RUNNING -> OverviewBucket.RUNNING
                task.unread -> OverviewBucket.DONE_UNREAD
                else -> OverviewBucket.IDLE
            }
            if (bucket == OverviewBucket.IDLE) continue
            coveredTaskIds.add("${host.id}/${task.id}")
            task.steps.forEach { step -> step.sessionId?.let { coveredSessionIds.add("${host.id}/$it") } }

            val pName = resolveProjectName(task.projectPath)
            if (pName.isNotEmpty()) activeProjectKeys.add(pName)
            val activity = when {
                task.needsYou -> KettuStrings.t("Needs your review")
                task.error -> KettuStrings.t("Error")
                task.status == TaskStatus.CANCELLED -> KettuStrings.t("Stopped")
                task.status == TaskStatus.RUNNING -> task.steps.firstOrNull { it.state.name == "RUNNING" }?.shownName
                    ?: KettuStrings.t("Running")
                else -> task.result?.takeIf { it.isNotBlank() } ?: KettuStrings.t("Done")
            }
            active.add(
                OverviewWorkItem(
                    id = "task:${host.id}/${task.id}",
                    host = host,
                    hostName = hostName,
                    projectPath = task.projectPath.takeIf { it.isNotBlank() },
                    projectName = pName,
                    kind = OverviewKind.WORKFLOW,
                    bucket = bucket,
                    title = task.title.ifBlank { task.workflowName },
                    activityLine = activity,
                    updatedAt = task.updatedAt,
                    unread = task.unread,
                    payload = OverviewWorkPayload.Workflow(task),
                ),
            )
        }

        // 2. Sessions & Bots
        val childrenByParent = st.sessions
            .filter { it.archivedAt == null && !it.parentId.isNullOrBlank() }
            .groupBy { it.parentId!! }

        for (session in st.sessions) {
            if (session.archivedAt != null || session.prepared != null) continue
            if (!session.parentId.isNullOrBlank()) continue
            if (session.origin == SessionOrigin.ROUTINE || session.origin == SessionOrigin.TASK) continue
            if ("${host.id}/${session.id}" in coveredSessionIds) continue

            val bot = session.bot?.botId?.let { botsById[it] }
            val isBot = bot != null || session.origin == SessionOrigin.BOT_MAIN || session.origin == SessionOrigin.BOT_WORK
            val kind = if (isBot) OverviewKind.BOT else OverviewKind.SESSION
            val waiting = session.permissionCount > 0 || session.status == SessionStatus.AWAITING_PERMISSION
            val stopped = session.interrupted != null ||
                session.status == SessionStatus.FAILED ||
                session.lastTurn?.reason == LastTurn.Reason.FAILED ||
                session.lastTurn?.reason == LastTurn.Reason.LIMIT
            val running = session.status == SessionStatus.RUNNING || session.status == SessionStatus.STARTING
            val unread = session.attention != SessionAttention.NONE

            val bucket = when {
                waiting -> OverviewBucket.WAITING
                stopped -> OverviewBucket.STOPPED
                running -> OverviewBucket.RUNNING
                unread -> OverviewBucket.DONE_UNREAD
                else -> OverviewBucket.IDLE
            }

            val pPath = session.projectPath.takeIf { !session.scratch && it.isNotBlank() }
            val pName = resolveProjectName(pPath)
            val activity = when {
                waiting -> KettuStrings.t("Waiting for you")
                session.interrupted != null -> KettuStrings.t("Interrupted")
                session.lastTurn?.reason == LastTurn.Reason.LIMIT -> KettuStrings.t("Reached limit")
                stopped -> KettuStrings.t("Stopped")
                running -> KettuStrings.t("Running")
                unread -> KettuStrings.t("Finished")
                else -> KettuStrings.t("Idle")
            }

            val item = OverviewWorkItem(
                id = "session:${host.id}/${session.id}",
                host = host,
                hostName = hostName,
                projectPath = pPath,
                projectName = pName,
                kind = kind,
                bucket = bucket,
                title = session.title?.takeIf { it.isNotBlank() } ?: bot?.name ?: session.agentId,
                activityLine = activity,
                updatedAt = session.updatedAt,
                unread = unread,
                payload = OverviewWorkPayload.Session(
                    summary = session,
                    bot = bot,
                    subSessions = childrenByParent[session.id].orEmpty(),
                ),
            )
            if (bucket == OverviewBucket.IDLE) {
                if (!isBot) idle.add(item)
            } else {
                if (pName.isNotEmpty()) activeProjectKeys.add(pName)
                active.add(item)
                coveredSessionIds.add("${host.id}/${session.id}")
            }
        }

        // 3. Active / failed Routines
        for (routine in routinesByHost[host.id].orEmpty()) {
            val running = routine.activity is Routine.Activity.Running || routine.activity is Routine.Activity.Starting
            val failed = routine.enabled && routine.lastRun?.status?.isFailed == true
            if (!running && !failed) continue
            val bucket = if (failed) OverviewBucket.STOPPED else OverviewBucket.RUNNING
            val pName = resolveProjectName(routine.projectPath)
            if (pName.isNotEmpty()) activeProjectKeys.add(pName)
            active.add(
                OverviewWorkItem(
                    id = "routine:${host.id}/${routine.id}",
                    host = host,
                    hostName = hostName,
                    projectPath = routine.projectPath,
                    projectName = pName,
                    kind = OverviewKind.ROUTINE,
                    bucket = bucket,
                    title = routine.name,
                    activityLine = if (failed) KettuStrings.t("Last run failed") else KettuStrings.t("Running"),
                    updatedAt = routine.lastRun?.startedAt ?: routine.updatedAt,
                    unread = routine.unseen.failed > 0 || routine.unseen.ended > 0,
                    payload = OverviewWorkPayload.RoutineItem(routine),
                ),
            )
        }
    }

    // 4. Waiting Inbox hand-offs not already represented by an active session/task row
    val hostsById = hosts.associateBy { it.id }
    for (thread in inboxThreads) {
        if (!thread.hasWaitingHandOff) continue
        val host = hostsById[thread.hostId] ?: continue
        val st = hostStates[thread.hostId]
        val latest = thread.latest
        if ("${thread.hostId}/${latest.sessionId}" in coveredSessionIds) continue
        if (latest.taskId != null && "${thread.hostId}/${latest.taskId}" in coveredTaskIds) continue
        val pName = latest.projectPath?.takeIf { it.isNotBlank() }?.let { path ->
            st?.projects?.firstOrNull { it.path == path }?.name ?: path.substringAfterLast('/')
        }.orEmpty()
        if (pName.isNotEmpty()) activeProjectKeys.add(pName)
        active.add(
            OverviewWorkItem(
                id = "inbox:${thread.id}",
                host = host,
                hostName = st?.name ?: host.id,
                projectPath = latest.projectPath,
                projectName = pName,
                kind = OverviewKind.SESSION,
                bucket = OverviewBucket.WAITING,
                title = latest.title,
                activityLine = KettuStrings.t("Hand-off waiting"),
                updatedAt = thread.sortTimestamp,
                unread = true,
                payload = OverviewWorkPayload.InboxHandOff(thread),
            ),
        )
    }

    val quietProjects = (allProjectKeys - activeProjectKeys).size.coerceAtLeast(0)
    return OverviewProjectedItems(
        active = active,
        idle = idle.sortedByDescending { it.updatedAt },
        quietProjects = quietProjects,
    )
}
