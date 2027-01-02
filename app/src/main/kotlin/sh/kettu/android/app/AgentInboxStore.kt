package sh.kettu.android.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sh.kettu.kit.client.agentInboxAnswer
import sh.kettu.kit.client.agentInboxArchive
import sh.kettu.kit.client.agentInboxArchiveReports
import sh.kettu.kit.client.agentInboxLater
import sh.kettu.kit.client.agentInboxListResponse
import sh.kettu.kit.client.agentInboxMarkAllRead
import sh.kettu.kit.client.agentInboxMarkRead
import sh.kettu.kit.client.agentInboxMute
import sh.kettu.kit.client.agentInboxRemoveSender
import sh.kettu.kit.client.agentInboxReopen
import sh.kettu.kit.client.agentInboxRestoreSender
import sh.kettu.kit.core.HostRpcException
import sh.kettu.kit.model.AgentInboxAnswer
import sh.kettu.kit.model.AgentInboxChangedPayload
import sh.kettu.kit.model.AgentInboxConstants
import sh.kettu.kit.model.AgentInboxDone
import sh.kettu.kit.model.AgentInboxItem
import sh.kettu.kit.model.AgentInboxListStatus
import sh.kettu.kit.model.AgentInboxSender
import sh.kettu.kit.model.AgentInboxSenderKind
import sh.kettu.kit.model.AgentInboxStatus
import sh.kettu.kit.model.AgentInboxStoreState
import sh.kettu.kit.model.InboxArchiveState
import sh.kettu.kit.model.InboxSenderThread
import sh.kettu.kit.model.InboxTabDot
import sh.kettu.kit.model.ScopedInboxSender
import sh.kettu.kit.model.UserContent
import sh.kettu.kit.model.applyAgentInboxArchiveReports
import sh.kettu.kit.model.applyAgentInboxEvent
import sh.kettu.kit.model.applyAgentInboxList
import sh.kettu.kit.model.applyAgentInboxMarkAllRead
import sh.kettu.kit.model.applyAgentInboxRemoveSender
import sh.kettu.kit.model.applyAgentInboxRestoreItems
import sh.kettu.kit.model.applyAgentInboxSetMuted
import sh.kettu.kit.model.defaultAgentInboxAnswerLabel
import sh.kettu.kit.model.removeAgentInboxHost
import sh.kettu.kit.model.resolveInboxTabDot
import sh.kettu.kit.model.selectInboxSenderThread
import sh.kettu.kit.model.selectInboxSenderThreads
import java.util.UUID

/** One reply sent from the Inbox detail page, shown until a newer message arrives from that sender. */
data class InboxSentReply(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val at: Double,
    val restored: Boolean = false,
)

/** Locally captured record of a blocking decision or Bot worktree delivery resolved in this app session. */
data class DoneBlockingRecord(
    val key: String,
    val hostId: String,
    val sessionId: String?,
    val taskId: String?,
    val botId: String?,
    val agentId: String?,
    val projectPath: String?,
    val title: String,
    val answerLabel: String,
    val declined: Boolean,
    val note: String? = null,
    val answeredAtMs: Long,
)

/**
 * Multi-host reactive store for non-blocking `agentInbox.*` messages plus ephemeral Overview
 * workbench state (deferred blocking items, locally resolved blocking history, dismissed alerts).
 */
class AgentInboxStore(
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow(AgentInboxStoreState())
    val state: StateFlow<AgentInboxStoreState> = _state.asStateFlow()

    private val _deferredBlocking = MutableStateFlow<Map<String, Long>>(emptyMap())
    val deferredBlocking: StateFlow<Map<String, Long>> = _deferredBlocking.asStateFlow()

    private val _recentDoneBlocking = MutableStateFlow<List<DoneBlockingRecord>>(emptyList())
    val recentDoneBlocking: StateFlow<List<DoneBlockingRecord>> = _recentDoneBlocking.asStateFlow()

    private val _dismissedAlerts = MutableStateFlow<Set<String>>(emptySet())
    val dismissedAlerts: StateFlow<Set<String>> = _dismissedAlerts.asStateFlow()

    private val _sentReplies = MutableStateFlow<Map<String, List<InboxSentReply>>>(emptyMap())
    val sentReplies: StateFlow<Map<String, List<InboxSentReply>>> = _sentReplies.asStateFlow()

    private val _errors = MutableStateFlow<Map<String, String>>(emptyMap())
    val errors: StateFlow<Map<String, String>> = _errors.asStateFlow()

    @Volatile
    private var archiveHostLookup: ((String) -> HostModel?)? = null

    fun bindHostLookup(lookup: (String) -> HostModel?) {
        archiveHostLookup = lookup
    }

    private fun isSessionArchived(hostId: String, sessionId: String): Boolean {
        val st = archiveHostLookup?.invoke(hostId)?.state?.value ?: return false
        return st.sessions.firstOrNull { it.id == sessionId }?.archivedAt != null
    }

    private fun isTaskArchived(hostId: String, taskId: String): Boolean {
        val st = archiveHostLookup?.invoke(hostId)?.state?.value ?: return false
        return st.tasks.firstOrNull { it.id == taskId }?.archivedAt != null
    }

    private fun taskIdForSession(hostId: String, sessionId: String): String? {
        val st = archiveHostLookup?.invoke(hostId)?.state?.value ?: return null
        return st.sessions.firstOrNull { it.id == sessionId }?.task?.taskId
    }

    /** Loads all open + done non-blocking inbox items and muted senders from [host]. */
    suspend fun load(host: HostModel) {
        if (!host.isOnline && host.remote != null) return
        val response = try {
            host.client.agentInboxListResponse(status = AgentInboxListStatus.ALL, finished = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return
        }
        _state.update { cur -> applyAgentInboxList(cur, host.id, response.items, response.muted) }
    }

    /** Refreshes non-blocking inbox items across every online host in [hosts]. */
    suspend fun loadAll(hosts: List<HostModel>) = coroutineScope {
        hosts.filter { it.isOnline || it.remote == null }
            .map { host -> async { load(host) } }
            .awaitAll()
    }

    /** Triggers a background load for [host]. */
    fun scheduleLoad(host: HostModel) {
        scope.launch { load(host) }
    }

    /** Applies one live `agentInbox.changed` event emitted by [hostId]. */
    fun receive(hostId: String, payload: AgentInboxChangedPayload) {
        _state.update { cur -> applyAgentInboxEvent(cur, hostId, payload) }
    }

    /** Drops cached inbox items and ephemeral state belonging to a removed host. */
    fun removeHost(hostId: String) {
        _state.update { cur -> removeAgentInboxHost(cur, hostId) }
        _recentDoneBlocking.update { list -> list.filterNot { it.hostId == hostId } }
        _sentReplies.update { map -> map.filterKeys { !it.startsWith("$hostId/") } }
        _errors.update { map -> map.filterKeys { !it.startsWith("$hostId/") } }
    }

    /** All visible Inbox rows grouped by sender across all computers, newest first. */
    fun senderThreads(currentState: AgentInboxStoreState = _state.value): List<InboxSenderThread> =
        selectInboxSenderThreads(
            state = currentState,
            isSessionArchived = ::isSessionArchived,
            isTaskArchived = ::isTaskArchived,
            taskIdForSession = ::taskIdForSession,
        )

    fun senderThread(
        hostId: String,
        sender: AgentInboxSender,
        currentState: AgentInboxStoreState = _state.value,
    ): InboxSenderThread? = selectInboxSenderThread(
        state = currentState,
        hostId = hostId,
        sender = sender,
        isSessionArchived = ::isSessionArchived,
        isTaskArchived = ::isTaskArchived,
        taskIdForSession = ::taskIdForSession,
    )

    fun senderThreadForSession(
        hostId: String,
        sessionId: String,
        currentState: AgentInboxStoreState = _state.value,
    ): InboxSenderThread? {
        senderThread(hostId, AgentInboxSender(AgentInboxSenderKind.SESSION, sessionId), currentState)?.let { return it }
        val matching = currentState.byKey.values
            .filter { it.hostId == hostId && it.item.sessionId == sessionId }
            .sortedWith(
                compareByDescending<sh.kettu.kit.model.HostedAgentInboxItem> { it.item.autoArchiveSummary == true }
                    .thenByDescending { it.item.createdAt },
            )
        val first = matching.firstOrNull() ?: return null
        return senderThread(hostId, first.item.resolvedSender, currentState)
    }

    fun tabDot(currentState: AgentInboxStoreState = _state.value): InboxTabDot =
        resolveInboxTabDot(
            state = currentState,
            isSessionArchived = ::isSessionArchived,
            isTaskArchived = ::isTaskArchived,
            taskIdForSession = ::taskIdForSession,
        )

    fun repliesFor(thread: InboxSenderThread, localMap: Map<String, List<InboxSentReply>> = _sentReplies.value): List<String> {
        val out = mutableListOf<String>()
        val resp = thread.latest.done?.answer as? AgentInboxAnswer.Response
        if (resp != null) {
            val trimmed = resp.text?.trim().orEmpty()
            val optId = resp.option
            if (trimmed.isNotEmpty()) {
                out.add(trimmed)
            } else if (!optId.isNullOrEmpty()) {
                val title = thread.latest.options?.firstOrNull { it.id == optId }?.title?.trim()
                out.add(title?.takeIf { it.isNotEmpty() } ?: optId)
            }
        }
        val local = localMap[thread.id].orEmpty()
            .filter { it.at >= thread.latest.createdAt }
            .map { it.text }
        for (text in local) {
            if (out.lastOrNull() != text) out.add(text)
        }
        return out
    }

    fun restoredSessionFor(thread: InboxSenderThread, localMap: Map<String, List<InboxSentReply>> = _sentReplies.value): Boolean =
        localMap[thread.id].orEmpty().any { it.at >= thread.latest.createdAt && it.restored }

    fun lastReplySentAt(thread: InboxSenderThread, localMap: Map<String, List<InboxSentReply>> = _sentReplies.value): Double? =
        localMap[thread.id].orEmpty().filter { it.at >= thread.latest.createdAt }.maxOfOrNull { it.at }

    fun forgetError(key: String) {
        _errors.update { it - key }
    }

    /** Marks every visible unread message of a sender as read, or marks its latest message unread. */
    fun markSenderRead(host: HostModel, sender: AgentInboxSender, unread: Boolean = false) {
        val thread = senderThread(host.id, sender) ?: return
        if (unread) {
            markRead(host, thread.latest.id, unread = true)
            return
        }
        for (item in thread.allItems) {
            if (item.unread) markRead(host, item.id, unread = false)
        }
    }

    /** Mutes or unmutes a sender in the Inbox with optimistic update and rollback on failure. */
    suspend fun setMuted(host: HostModel, sender: AgentInboxSender, muted: Boolean): Boolean {
        val key = ScopedInboxSender(host.id, sender).id
        _errors.update { it - key }
        val prev = _state.value.isMuted(host.id, sender)
        if (prev == muted) return true
        _state.update { applyAgentInboxSetMuted(it, host.id, sender, muted) }
        if (!host.isOnline && host.remote != null) {
            _state.update { applyAgentInboxSetMuted(it, host.id, sender, prev) }
            _errors.update { it + (key to KettuStrings.t("Computer is offline")) }
            return false
        }
        return try {
            val updated = host.client.agentInboxMute(sender, muted)
            _state.update { applyAgentInboxEvent(it, host.id, AgentInboxChangedPayload(muted = updated)) }
            true
        } catch (e: CancellationException) {
            _state.update { applyAgentInboxSetMuted(it, host.id, sender, prev) }
            throw e
        } catch (t: Throwable) {
            _state.update { applyAgentInboxSetMuted(it, host.id, sender, prev) }
            _errors.update { it + (key to failureWords(t, host.state.value.name)) }
            false
        }
    }

    /** Removes a sender from Inbox on the host, returning the removed items snapshot for Undo. */
    suspend fun removeSender(host: HostModel, sender: AgentInboxSender): List<AgentInboxItem>? {
        val key = ScopedInboxSender(host.id, sender).id
        _errors.update { it - key }
        val local = applyAgentInboxRemoveSender(_state.value, host.id, sender)
        _state.value = local.state
        if (!host.isOnline && host.remote != null) {
            _state.update { applyAgentInboxRestoreItems(it, host.id, local.removedItems) }
            _errors.update { it + (key to KettuStrings.t("Computer is offline")) }
            return null
        }
        return try {
            host.client.agentInboxRemoveSender(sender)
            local.removedItems
        } catch (e: CancellationException) {
            _state.update { applyAgentInboxRestoreItems(it, host.id, local.removedItems) }
            throw e
        } catch (t: Throwable) {
            _state.update { applyAgentInboxRestoreItems(it, host.id, local.removedItems) }
            _errors.update { it + (key to failureWords(t, host.state.value.name)) }
            null
        }
    }

    /** Restores a recently removed sender's messages (Undo action). */
    suspend fun restoreSender(
        host: HostModel,
        sender: AgentInboxSender,
        fallbackItems: List<AgentInboxItem>,
    ): Boolean {
        val key = ScopedInboxSender(host.id, sender).id
        _errors.update { it - key }
        _state.update { applyAgentInboxRestoreItems(it, host.id, fallbackItems) }
        if (!host.isOnline && host.remote != null) {
            _state.update { applyAgentInboxRemoveSender(it, host.id, sender).state }
            _errors.update { it + (key to KettuStrings.t("Computer is offline")) }
            return false
        }
        return try {
            val restored = host.client.agentInboxRestoreSender(sender)
            _state.update { applyAgentInboxRestoreItems(it, host.id, restored.ifEmpty { fallbackItems }) }
            true
        } catch (e: CancellationException) {
            _state.update { applyAgentInboxRemoveSender(it, host.id, sender).state }
            throw e
        } catch (t: Throwable) {
            _state.update { applyAgentInboxRemoveSender(it, host.id, sender).state }
            _errors.update { it + (key to failureWords(t, host.state.value.name)) }
            false
        }
    }

    /**
     * Sends a reply from the Inbox detail page into the session. Uses `agentInbox.answer` for open
     * items and `sessions.queue` when the newest item is already done, automatically restoring
     * archived sessions (including auto-archived summaries) via `restoringArchived`.
     */
    suspend fun sendReply(
        host: HostModel,
        thread: InboxSenderThread,
        text: String,
        optionId: String? = null,
    ): Boolean {
        val trimmed = text.trim()
        val selectedOption = if (thread.latest.status == AgentInboxStatus.OPEN && !optionId.isNullOrEmpty()) {
            thread.latest.options?.firstOrNull { it.id == optionId }
        } else null
        if (trimmed.isEmpty() && selectedOption == null) return false

        val key = "${host.id}/${thread.latest.id}"
        _errors.update { it - key }
        val optionLabel = selectedOption?.title?.trim()?.takeIf { it.isNotEmpty() }
        val displayText = trimmed.ifEmpty { optionLabel ?: selectedOption?.id.orEmpty() }
        val sessionId = thread.latest.sessionId
        val summary = host.state.value.sessions.firstOrNull { it.id == sessionId }
        val isArchived = InboxArchiveState.isSessionArchived(summary, thread.latest) ||
            isSessionArchived(host.id, sessionId)
        val entry = displayText.takeIf { it.isNotEmpty() }?.let {
            InboxSentReply(text = it, at = nowMs().toDouble(), restored = isArchived)
        }
        if (entry != null) {
            _sentReplies.update { map -> map + (thread.id to (map[thread.id].orEmpty() + entry)) }
        }

        if (!host.isOnline && host.remote != null) {
            if (entry != null) {
                _sentReplies.update { map -> map + (thread.id to map[thread.id].orEmpty().filterNot { it.id == entry.id }) }
            }
            _errors.update { it + (key to KettuStrings.t("Computer is offline")) }
            return false
        }

        if (thread.latest.status == AgentInboxStatus.OPEN) {
            val prev = thread.latest
            val at = nowMs().toDouble()
            val ans = AgentInboxAnswer.Response(
                option = selectedOption?.id,
                text = trimmed.takeIf { it.isNotEmpty() },
            )
            val optimistic = prev.copy(
                status = AgentInboxStatus.DONE,
                unread = false,
                laterAt = null,
                updatedAt = at,
                sessionArchived = if (isArchived) false else prev.sessionArchived,
                done = AgentInboxDone(
                    answer = ans,
                    at = at,
                    label = defaultAgentInboxAnswerLabel(prev, ans),
                    artifacts = prev.artifacts?.takeIf { it.isNotEmpty() },
                ),
            )
            _state.update { applyAgentInboxEvent(it, host.id, AgentInboxChangedPayload(item = optimistic)) }
            return try {
                val updated = host.client.restoringArchived(sessionId, unarchive = isArchived) { _ ->
                    host.client.agentInboxAnswer(prev.id, ans, null)
                }
                _state.update { applyAgentInboxEvent(it, host.id, AgentInboxChangedPayload(item = updated)) }
                true
            } catch (e: CancellationException) {
                _state.update { applyAgentInboxEvent(it, host.id, AgentInboxChangedPayload(item = prev)) }
                if (entry != null) {
                    _sentReplies.update { map -> map + (thread.id to map[thread.id].orEmpty().filterNot { it.id == entry.id }) }
                }
                throw e
            } catch (t: Throwable) {
                val code = (t as? HostRpcException)?.code
                if (code == "not_found" || code == "conflict") return true
                _state.update { applyAgentInboxEvent(it, host.id, AgentInboxChangedPayload(item = prev)) }
                if (entry != null) {
                    _sentReplies.update { map -> map + (thread.id to map[thread.id].orEmpty().filterNot { it.id == entry.id }) }
                }
                _errors.update { it + (key to failureWords(t, host.state.value.name)) }
                false
            }
        }

        val requestId = UUID.randomUUID().toString()
        return try {
            host.client.restoringArchived(sessionId, unarchive = isArchived) { unarchive ->
                host.client.queue(
                    sessionId = sessionId,
                    content = listOf(UserContent.Text(trimmed)),
                    requestId = requestId,
                    unarchive = unarchive,
                )
            }
            true
        } catch (e: CancellationException) {
            if (entry != null) {
                _sentReplies.update { map -> map + (thread.id to map[thread.id].orEmpty().filterNot { it.id == entry.id }) }
            }
            throw e
        } catch (t: Throwable) {
            if (entry != null) {
                _sentReplies.update { map -> map + (thread.id to map[thread.id].orEmpty().filterNot { it.id == entry.id }) }
            }
            _errors.update { it + (key to failureWords(t, host.state.value.name)) }
            false
        }
    }

    /** Answers a non-blocking inbox item with optimistic state transition and rollback on failure. */
    suspend fun answer(
        host: HostModel,
        itemId: String,
        answer: AgentInboxAnswer,
        label: String? = null,
    ): Result<AgentInboxItem> {
        val prev = _state.value.itemFor(host.id, itemId)
        val at = nowMs().toDouble()
        if (prev != null) {
            val optimistic = prev.copy(
                status = AgentInboxStatus.DONE,
                unread = false,
                laterAt = null,
                updatedAt = at,
                done = AgentInboxDone(
                    answer = answer,
                    at = at,
                    label = label?.trim()?.takeIf { it.isNotEmpty() }
                        ?: defaultAgentInboxAnswerLabel(prev, answer),
                    artifacts = prev.artifacts?.takeIf { it.isNotEmpty() },
                ),
            )
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = optimistic)) }
        }
        return try {
            val updated = host.client.agentInboxAnswer(itemId, answer, label)
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = updated)) }
            Result.success(updated)
        } catch (e: CancellationException) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            throw e
        } catch (t: Throwable) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            Result.failure(t)
        }
    }

    /** Marks a single item read/unread with optimistic update and rollback on failure. */
    fun markRead(host: HostModel, itemId: String, unread: Boolean = false) {
        val prev = _state.value.itemFor(host.id, itemId) ?: return
        if (prev.unread == unread) return
        _state.update { cur ->
            applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev.copy(unread = unread)))
        }
        scope.launch {
            try {
                val updated = host.client.agentInboxMarkRead(itemId, unread)
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = updated)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
        }
    }

    /** Marks all unread inbox items across [hosts] (or scoped to [hostFilter]) as read. */
    suspend fun markAllRead(hosts: List<HostModel>, hostFilter: String? = null) {
        val result = applyAgentInboxMarkAllRead(_state.value, hostFilter = hostFilter)
        if (result.affectedHosts.isEmpty()) return
        _state.value = result.state
        val hostsById = hosts.associateBy { it.id }
        val failedHosts = mutableListOf<HostModel>()
        coroutineScope {
            result.affectedHosts.mapNotNull { hid -> hostsById[hid] }.map { host ->
                async {
                    try {
                        host.client.agentInboxMarkAllRead()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        synchronized(failedHosts) { failedHosts.add(host) }
                    }
                }
            }.awaitAll()
        }
        if (failedHosts.isNotEmpty()) {
            loadAll(failedHosts)
        }
    }

    /** Defers an open inbox item (`agentInbox.later`) with optimistic state update. */
    suspend fun later(
        host: HostModel,
        itemId: String,
        untilMs: Long? = null,
    ): Result<AgentInboxItem> {
        val prev = _state.value.itemFor(host.id, itemId)
        val now = nowMs()
        val targetUntil = (untilMs ?: (now + AgentInboxConstants.DEFAULT_LATER_MS)).toDouble()
        if (prev != null) {
            val optimistic = prev.copy(
                unread = false,
                laterAt = targetUntil,
                updatedAt = now.toDouble(),
            )
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = optimistic)) }
        }
        return try {
            val updated = host.client.agentInboxLater(itemId, untilMs)
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = updated)) }
            Result.success(updated)
        } catch (e: CancellationException) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            throw e
        } catch (t: Throwable) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            Result.failure(t)
        }
    }

    /** Reopens a resolved inbox item back to open status (`agentInbox.reopen`). */
    suspend fun reopen(host: HostModel, itemId: String): Result<AgentInboxItem> {
        val prev = _state.value.itemFor(host.id, itemId)
        if (prev != null) {
            val optimistic = prev.copy(
                status = AgentInboxStatus.OPEN,
                done = null,
                laterAt = null,
                updatedAt = nowMs().toDouble(),
            )
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = optimistic)) }
        }
        return try {
            val updated = host.client.agentInboxReopen(itemId)
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = updated)) }
            Result.success(updated)
        } catch (e: CancellationException) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            throw e
        } catch (t: Throwable) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            Result.failure(t)
        }
    }

    /** Silently archives a single open inbox item (`agentInbox.archive`). */
    suspend fun archive(host: HostModel, itemId: String): Result<AgentInboxItem> {
        val prev = _state.value.itemFor(host.id, itemId)
        val at = nowMs().toDouble()
        if (prev != null) {
            val optimistic = prev.copy(
                status = AgentInboxStatus.DONE,
                unread = false,
                laterAt = null,
                updatedAt = at,
                done = AgentInboxDone(
                    answer = AgentInboxAnswer.Archive,
                    at = at,
                    label = "Archived",
                    outcome = "Archived",
                    artifacts = prev.artifacts?.takeIf { it.isNotEmpty() },
                ),
            )
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = optimistic)) }
        }
        return try {
            val updated = host.client.agentInboxArchive(itemId)
            _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = updated)) }
            Result.success(updated)
        } catch (e: CancellationException) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            throw e
        } catch (t: Throwable) {
            if (prev != null) {
                _state.update { cur -> applyAgentInboxEvent(cur, host.id, AgentInboxChangedPayload(item = prev)) }
            }
            Result.failure(t)
        }
    }

    /** Bulk-archives open report notices across [hosts] (or scoped to [hostFilter]). */
    suspend fun archiveReports(
        hosts: List<HostModel>,
        hostFilter: String? = null,
        autoGeneratedOnly: Boolean = false,
    ): Int {
        val optimistic = applyAgentInboxArchiveReports(
            state = _state.value,
            autoGeneratedOnly = autoGeneratedOnly,
            hostFilter = hostFilter,
            atMs = nowMs(),
        )
        if (optimistic.affectedHosts.isEmpty()) return 0
        _state.value = optimistic.state
        val hostsById = hosts.associateBy { it.id }
        var total = 0
        val failedHosts = mutableListOf<HostModel>()
        coroutineScope {
            optimistic.affectedHosts.mapNotNull { hid -> hostsById[hid] }.map { host ->
                async {
                    try {
                        val archived = host.client.agentInboxArchiveReports(autoGeneratedOnly)
                        synchronized(failedHosts) { total += archived }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        synchronized(failedHosts) { failedHosts.add(host) }
                    }
                }
            }.awaitAll()
        }
        if (failedHosts.isNotEmpty()) {
            loadAll(failedHosts)
        }
        return if (total > 0) total else optimistic.count
    }

    /** Moves a blocking request key to the bottom of the blocking tier for this session. */
    fun deferBlocking(key: String) {
        _deferredBlocking.update { cur -> cur + (key to nowMs()) }
    }

    /** Records a resolved blocking request or Bot worktree delivery for View 3 (`Resolved`). */
    fun recordDoneBlocking(record: DoneBlockingRecord) {
        _recentDoneBlocking.update { cur ->
            (listOf(record) + cur.filterNot { it.key == record.key }).take(MAX_DONE_BLOCKING_RECORDS)
        }
    }

    /** Dismisses an alert strip entry for the current session. */
    fun dismissAlert(alertId: String) {
        _dismissedAlerts.update { cur ->
            if (alertId in cur) cur else (cur + alertId).toList().takeLast(30).toSet()
        }
    }

    private companion object {
        const val MAX_DONE_BLOCKING_RECORDS = 50
    }
}
