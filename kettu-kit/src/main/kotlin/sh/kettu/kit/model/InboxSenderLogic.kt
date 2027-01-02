package sh.kettu.kit.model

import sh.kettu.kit.core.HostRpcException
import java.net.URI
import kotlin.math.max

// ============================================================================
// Sender-grouped Inbox logic, tab dot precedence, auto-archive summary
// attachment/PR deduplication, and legacy unarchive fallback.
// Aligned with KettuAI/ios PRs #1095, #1187, and #1208.
// ============================================================================

/** Identifies one Inbox sender scoped to the computer it lives on. */
data class ScopedInboxSender(
    val hostId: String,
    val sender: AgentInboxSender,
) {
    val id: String get() = "$hostId/${sender.kind.rawValue}:${sender.id}"
}

/**
 * Indicator dot shown on the Overview/Inbox tab icon:
 * - [WAITING] (orange) when an unmuted `hand_off` waits for the user,
 * - [UNREAD] (blue) when any unmuted visible message is unread,
 * - [NONE] otherwise. Never displays a count.
 */
enum class InboxTabDot {
    NONE,
    UNREAD,
    WAITING,
}

/** One row in the Inbox list: all visible messages from a single sender on one computer, newest first. */
data class InboxSenderThread(
    val hostId: String,
    val sender: AgentInboxSender,
    val latest: AgentInboxItem,
    val earlier: List<AgentInboxItem>,
    val isMuted: Boolean,
    /** False when the host did not return `muted` in `agentInbox.list` (older host). */
    val supportsSenderActions: Boolean,
) {
    val scopedSender: ScopedInboxSender get() = ScopedInboxSender(hostId, sender)
    val id: String get() = scopedSender.id
    val allItems: List<AgentInboxItem> get() = buildList(earlier.size + 1) {
        add(latest)
        addAll(earlier)
    }

    /** True when an unmuted `hand_off` item is still open and waiting for the user. */
    val hasWaitingHandOff: Boolean
        get() = !isMuted && allItems.any { it.kind == AgentInboxKind.HAND_OFF && it.status == AgentInboxStatus.OPEN }

    /** True when this sender has any unread message and is neither muted nor waiting on a hand-off. */
    val hasUnread: Boolean
        get() = !isMuted && !hasWaitingHandOff && allItems.any { it.unread }

    /** True when the newest message is an unread failure from an unmuted sender. */
    val isUnreadFailure: Boolean
        get() = !isMuted && latest.kind == AgentInboxKind.FAILED && latest.unread

    /** Ordering timestamp across all computers (newest message or reply first; reading does not jump). */
    val sortTimestamp: Double
        get() = max(latest.createdAt, latest.done?.at ?: 0.0)
}

/** Updates local muted set for [hostId] (used by optimistic mute/unmute). */
fun applyAgentInboxSetMuted(
    state: AgentInboxStoreState,
    hostId: String,
    sender: AgentInboxSender,
    muted: Boolean,
): AgentInboxStoreState {
    val cur = state.mutedByHost[hostId].orEmpty()
    val nextSet = if (muted) cur + sender else cur - sender
    return state.copy(mutedByHost = state.mutedByHost + (hostId to nextSet))
}

data class AgentInboxRemoveSenderLocalResult(
    val state: AgentInboxStoreState,
    val removedItems: List<AgentInboxItem>,
)

/** Removes all local items of [sender] on [hostId] and returns the snapshot for rollback or Undo. */
fun applyAgentInboxRemoveSender(
    state: AgentInboxStoreState,
    hostId: String,
    sender: AgentInboxSender,
): AgentInboxRemoveSenderLocalResult {
    val removed = mutableListOf<AgentInboxItem>()
    val next = LinkedHashMap<String, HostedAgentInboxItem>(state.byKey.size)
    for ((key, entry) in state.byKey) {
        if (entry.hostId == hostId && entry.item.resolvedSender == sender) {
            removed.add(entry.item)
        } else {
            next[key] = entry
        }
    }
    return AgentInboxRemoveSenderLocalResult(
        state = if (removed.isEmpty()) state else state.copy(byKey = next),
        removedItems = removed,
    )
}

/** Restores previously removed items into local state. */
fun applyAgentInboxRestoreItems(
    state: AgentInboxStoreState,
    hostId: String,
    items: List<AgentInboxItem>,
): AgentInboxStoreState {
    if (items.isEmpty()) return state
    val next = LinkedHashMap<String, HostedAgentInboxItem>(state.byKey.size + items.size)
    next.putAll(state.byKey)
    for (item in items) {
        val hosted = HostedAgentInboxItem(hostId = hostId, item = item)
        next[hosted.compositeKey] = hosted
    }
    return state.copy(byKey = next)
}

/**
 * Whether [hosted] should appear in [selectInboxSenderThreads], [selectInboxSenderThread], and
 * [resolveInboxTabDot]. Excludes explicitly archived messages as well as messages whose backing
 * session or task is archived — except auto-archive summaries (`autoArchiveSummary == true`), which
 * stay visible so the user can read the summary and reply to restore the session.
 */
fun isVisibleInInbox(
    hosted: HostedAgentInboxItem,
    isSessionArchived: (hostId: String, sessionId: String) -> Boolean = { _, _ -> false },
    isTaskArchived: (hostId: String, taskId: String) -> Boolean = { _, _ -> false },
    taskIdForSession: (hostId: String, sessionId: String) -> String? = { _, _ -> null },
): Boolean {
    val item = hosted.item
    if (item.isArchivedInInbox) return false
    if (item.autoArchiveSummary != true) {
        if (isSessionArchived(hosted.hostId, item.sessionId)) return false
        val resolved = item.resolvedSender
        if (
            resolved.kind == AgentInboxSenderKind.SESSION &&
            resolved.id != item.sessionId &&
            isSessionArchived(hosted.hostId, resolved.id)
        ) {
            return false
        }
    }
    val resolvedTaskId = item.taskId
        ?: (if (item.resolvedSender.kind == AgentInboxSenderKind.TASK) item.resolvedSender.id else null)
        ?: taskIdForSession(hosted.hostId, item.sessionId)
    if (!resolvedTaskId.isNullOrEmpty() && isTaskArchived(hosted.hostId, resolvedTaskId)) {
        return false
    }
    return true
}

/** Groups visible Inbox items across all computers into one row per sender, newest first. */
fun selectInboxSenderThreads(
    state: AgentInboxStoreState,
    isSessionArchived: (hostId: String, sessionId: String) -> Boolean = { _, _ -> false },
    isTaskArchived: (hostId: String, taskId: String) -> Boolean = { _, _ -> false },
    taskIdForSession: (hostId: String, sessionId: String) -> String? = { _, _ -> null },
): List<InboxSenderThread> {
    val visible = state.byKey.values.filter {
        isVisibleInInbox(it, isSessionArchived, isTaskArchived, taskIdForSession)
    }
    val grouped = visible.groupBy { ScopedInboxSender(it.hostId, it.item.resolvedSender) }
    return grouped.mapNotNull { (scopedSender, entries) ->
        val sorted = entries.map { it.item }.sortedWith(
            compareByDescending<AgentInboxItem> { it.createdAt }
                .thenByDescending { it.updatedAt }
                .thenByDescending { it.id },
        )
        val latest = sorted.firstOrNull() ?: return@mapNotNull null
        InboxSenderThread(
            hostId = scopedSender.hostId,
            sender = scopedSender.sender,
            latest = latest,
            earlier = sorted.drop(1),
            isMuted = state.isMuted(scopedSender.hostId, scopedSender.sender),
            supportsSenderActions = state.supportsSenderActions(scopedSender.hostId),
        )
    }.sortedWith(
        compareByDescending<InboxSenderThread> { it.sortTimestamp }
            .thenBy { it.id },
    )
}

/** Looks up one visible sender thread by host and sender. */
fun selectInboxSenderThread(
    state: AgentInboxStoreState,
    hostId: String,
    sender: AgentInboxSender,
    isSessionArchived: (hostId: String, sessionId: String) -> Boolean = { _, _ -> false },
    isTaskArchived: (hostId: String, taskId: String) -> Boolean = { _, _ -> false },
    taskIdForSession: (hostId: String, sessionId: String) -> String? = { _, _ -> null },
): InboxSenderThread? {
    val matching = state.byKey.values
        .filter {
            it.hostId == hostId &&
                it.item.resolvedSender == sender &&
                isVisibleInInbox(it, isSessionArchived, isTaskArchived, taskIdForSession)
        }
        .map { it.item }
        .sortedWith(
            compareByDescending<AgentInboxItem> { it.createdAt }
                .thenByDescending { it.updatedAt }
                .thenByDescending { it.id },
        )
    val latest = matching.firstOrNull() ?: return null
    return InboxSenderThread(
        hostId = hostId,
        sender = sender,
        latest = latest,
        earlier = matching.drop(1),
        isMuted = state.isMuted(hostId, sender),
        supportsSenderActions = state.supportsSenderActions(hostId),
    )
}

/**
 * Resolves the Overview/Inbox tab dot: orange ([InboxTabDot.WAITING]) when an unmuted hand-off
 * waits, else blue ([InboxTabDot.UNREAD]) when an unmuted visible message is unread, else [InboxTabDot.NONE].
 */
fun resolveInboxTabDot(
    state: AgentInboxStoreState,
    isSessionArchived: (hostId: String, sessionId: String) -> Boolean = { _, _ -> false },
    isTaskArchived: (hostId: String, taskId: String) -> Boolean = { _, _ -> false },
    taskIdForSession: (hostId: String, sessionId: String) -> String? = { _, _ -> null },
): InboxTabDot {
    var anyUnread = false
    for (hosted in state.byKey.values) {
        if (!isVisibleInInbox(hosted, isSessionArchived, isTaskArchived, taskIdForSession)) continue
        val sender = hosted.item.resolvedSender
        if (state.isMuted(hosted.hostId, sender)) continue
        if (hosted.item.kind == AgentInboxKind.HAND_OFF && hosted.item.status == AgentInboxStatus.OPEN) {
            return InboxTabDot.WAITING
        }
        if (hosted.item.unread) {
            anyUnread = true
        }
    }
    return if (anyUnread) InboxTabDot.UNREAD else InboxTabDot.NONE
}

/** Pure read-state tracker for an open Inbox message detail page. */
class InboxDetailReadTracker {
    var activeSender: ScopedInboxSender? = null
        private set
    var suppressedLatestItemId: String? = null
        private set
    private val attemptedUnreadIds = HashSet<String>()

    fun reset() {
        activeSender = null
        suppressedLatestItemId = null
        attemptedUnreadIds.clear()
    }

    fun didMarkUnread(sender: ScopedInboxSender, latestItemId: String) {
        activeSender = sender
        suppressedLatestItemId = latestItemId
        attemptedUnreadIds.clear()
    }

    fun shouldAutoMarkSenderRead(
        thread: InboxSenderThread?,
        isPageVisible: Boolean,
        isAppForeground: Boolean,
    ): Boolean {
        if (!isPageVisible || !isAppForeground) {
            attemptedUnreadIds.clear()
            return false
        }
        if (thread == null) return false
        val scoped = thread.scopedSender
        if (activeSender != scoped) {
            activeSender = scoped
            suppressedLatestItemId = null
            attemptedUnreadIds.clear()
        }
        val unreadIds = thread.allItems.filter { it.unread }.mapTo(HashSet()) { it.id }
        if (unreadIds.isEmpty()) {
            attemptedUnreadIds.clear()
            return false
        }
        val suppressed = suppressedLatestItemId
        if (suppressed != null) {
            if (thread.latest.id == suppressed) return false
            suppressedLatestItemId = null
        }
        if (attemptedUnreadIds.containsAll(unreadIds)) return false
        attemptedUnreadIds.addAll(unreadIds)
        return true
    }
}

/** Tracks an explicit option pick scoped to a single [AgentInboxItem.id]. */
data class AgentInboxOptionSelection(
    val itemId: String? = null,
    val optionId: String? = null,
) {
    fun select(optionId: String, forItemId: String): AgentInboxOptionSelection =
        AgentInboxOptionSelection(itemId = forItemId, optionId = optionId)

    fun sync(toItemId: String?): AgentInboxOptionSelection =
        if (itemId != toItemId) AgentInboxOptionSelection(itemId = toItemId, optionId = null) else this

    fun activeOption(forItem: AgentInboxItem): AgentInboxOption? {
        val options = forItem.options
        if (forItem.status != AgentInboxStatus.OPEN || options.isNullOrEmpty()) return null
        if (itemId == forItem.id && !optionId.isNullOrEmpty()) {
            options.firstOrNull { it.id == optionId }?.let { return it }
        }
        return forItem.recommendedOption
    }
}

/** Pure reconciliation helpers for Inbox detail reply drafts. */
object InboxReplyDraft {
    fun reconcileAfterFailedSend(
        currentText: String,
        sentText: String,
        sameTarget: Boolean,
    ): String {
        if (!sameTarget) return currentText
        return if (currentText.trim().isEmpty()) sentText else currentText
    }
}

/** Resolves whether an Inbox message's backing session is currently archived. */
object InboxArchiveState {
    fun isSessionArchived(summary: SessionSummary?, item: AgentInboxItem): Boolean =
        if (summary != null) summary.archivedAt != null else item.sessionArchived == true
}

/** Resolved pull request row for an Inbox detail attachments card (deduplicated). */
data class ResolvedInboxPullRequest(
    val key: String,
    val url: String,
    val repo: String,
    val number: Int,
    /** Effective lowercase state (`"open"`, `"draft"`, `"merged"`, `"closed"`, or null). */
    val state: String?,
) {
    val isMerged: Boolean get() = state == "merged"
}

/** Resolved attachment row for an Inbox detail attachments card. */
sealed interface ResolvedInboxAttachmentItem {
    data class PullRequest(val pr: ResolvedInboxPullRequest) : ResolvedInboxAttachmentItem
    data class Link(val id: String, val title: String, val subtitle: String?, val url: String) : ResolvedInboxAttachmentItem
    data class Artifact(val artifact: AgentInboxArtifact) : ResolvedInboxAttachmentItem
    data class Fact(
        val index: Int,
        val label: String,
        val value: String,
        val mono: Boolean,
        val opensSession: Boolean,
    ) : ResolvedInboxAttachmentItem
}

/**
 * Pure resolver for Inbox detail attachments: deduplicates GitHub PRs across `finished.pullRequests`,
 * `link`, and `facts`; prefers live `SessionSummary.prs` state; turns safe `facts[].url` entries
 * into clickable links; and preserves empty `facts[].value`.
 */
object InboxAttachmentResolver {
    data class ParsedGitHubPr(
        val key: String,
        val repo: String,
        val number: Int,
        val canonicalUrl: String,
    )

    private val GITHUB_PR_FULL_REGEX = Regex(
        """^https?://github\.com/([^/\s]+/[^/\s]+)/pull/(\d+)(?:[/?#].*)?$""",
        RegexOption.IGNORE_CASE,
    )
    private val GITHUB_PR_INLINE_REGEX = Regex(
        """https?://github\.com/([^/\s]+/[^/\s]+)/pull/(\d+)""",
        RegexOption.IGNORE_CASE,
    )
    private val PR_LABEL_NUM_REGEX = Regex(
        """^(?:(?:合并请求|pull\s*request|pr)\s*)?#(\d+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val REPO_REF_REGEX = Regex("""\b([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)(?:#(\d+))?\b""")

    fun safeExternalUrl(raw: String?): URI? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!isSafeAgentInboxUrl(trimmed)) return null
        return runCatching { URI(trimmed) }.getOrNull()
    }

    fun linkHost(raw: String): String {
        val host = safeExternalUrl(raw)?.host ?: return raw
        return if (host.startsWith("www.", ignoreCase = true)) host.substring(4) else host
    }

    fun parseGitHubPr(raw: String): ParsedGitHubPr? {
        val m = GITHUB_PR_FULL_REGEX.matchEntire(raw.trim()) ?: return null
        val repo = m.groupValues[1]
        val number = m.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
        val lowerRepo = repo.lowercase()
        return ParsedGitHubPr(
            key = "$lowerRepo#$number",
            repo = repo,
            number = number,
            canonicalUrl = "https://github.com/$lowerRepo/pull/$number",
        )
    }

    fun livePullRequestState(
        url: String,
        repo: String,
        number: Int,
        summary: SessionSummary?,
    ): String? {
        if (summary == null) return null
        val parsed = parseGitHubPr(url)
        val targetUrl = parsed?.canonicalUrl ?: url.trim().lowercase()
        val targetRepo = (parsed?.repo ?: repo).trim().lowercase()

        summary.prs?.forEach { live ->
            val liveParsed = parseGitHubPr(live.url)
            val liveUrl = liveParsed?.canonicalUrl ?: live.url.trim().lowercase()
            if (liveUrl == targetUrl) return normalizedState(live.state)
            val liveRepo = "${live.owner}/${live.repo}".lowercase()
            if (targetRepo.isNotEmpty() && liveRepo == targetRepo && live.number == number) {
                return normalizedState(live.state)
            }
        }
        summary.pr?.let { single ->
            val singleParsed = parseGitHubPr(single.url)
            val singleUrl = singleParsed?.canonicalUrl ?: single.url.trim().lowercase()
            if (
                singleUrl == targetUrl ||
                (single.number == number && (targetRepo.isEmpty() || singleParsed?.repo?.lowercase() == targetRepo))
            ) {
                return normalizedState(single.state)
            }
        }
        return null
    }

    fun factDuplicatesKnownPr(
        label: String,
        value: String,
        knownPrs: List<ResolvedInboxPullRequest>,
    ): Boolean {
        if (knownPrs.isEmpty()) return false
        for (text in listOf(label, value)) {
            val match = GITHUB_PR_INLINE_REGEX.find(text)
            if (match != null) {
                val num = match.groupValues[2].toIntOrNull()
                if (num != null) {
                    val key = "${match.groupValues[1].lowercase()}#$num"
                    if (knownPrs.any { it.key == key }) return true
                }
            }
        }
        val numMatch = PR_LABEL_NUM_REGEX.matchEntire(label.trim()) ?: return false
        val number = numMatch.groupValues[1].toIntOrNull() ?: return false
        val sameNum = knownPrs.filter { it.number == number }
        if (sameNum.isEmpty()) return false
        val repoMatch = REPO_REF_REGEX.find(value)
        if (repoMatch != null) {
            val mentionedRepo = repoMatch.groupValues[1].lowercase()
            return sameNum.any { it.repo.lowercase() == mentionedRepo }
        }
        return sameNum.size == 1
    }

    fun resolve(
        item: AgentInboxItem,
        summary: SessionSummary?,
        hasSessionTarget: Boolean,
    ): List<ResolvedInboxAttachmentItem> {
        val out = mutableListOf<ResolvedInboxAttachmentItem>()
        val knownPrs = mutableListOf<ResolvedInboxPullRequest>()
        val seenPrKeys = HashSet<String>()

        fun pushPr(url: String, repo: String, number: Int, fallbackState: String?) {
            val parsed = parseGitHubPr(url)
            val resolvedRepo = (parsed?.repo ?: repo).trim()
            val key = parsed?.key ?: "${resolvedRepo.lowercase()}#$number"
            if (!seenPrKeys.add(key)) return
            val liveState = livePullRequestState(url, resolvedRepo, number, summary)
            val effectiveState = liveState ?: normalizedState(fallbackState)
            val resolved = ResolvedInboxPullRequest(
                key = key,
                url = url,
                repo = resolvedRepo,
                number = number,
                state = effectiveState,
            )
            knownPrs.add(resolved)
            out.add(ResolvedInboxAttachmentItem.PullRequest(resolved))
        }

        val finishedPrs = item.finished?.pullRequests
        when {
            !finishedPrs.isNullOrEmpty() -> finishedPrs.forEach { pr ->
                pushPr(pr.url, pr.repo, pr.number, pr.state)
            }
            !summary?.prs.isNullOrEmpty() -> summary!!.prs!!.forEach { pr ->
                pushPr(pr.url, "${pr.owner}/${pr.repo}", pr.number, pr.state)
            }
            summary?.pr != null -> {
                val single = summary.pr
                val parsed = parseGitHubPr(single.url)
                pushPr(single.url, parsed?.repo.orEmpty(), single.number, single.state)
            }
        }

        item.link?.let { link ->
            val parsedPr = parseGitHubPr(link.url)
            if (parsedPr != null) {
                pushPr(link.url, parsedPr.repo, parsedPr.number, null)
            } else {
                val host = linkHost(link.url)
                val subtitle = link.subtitle?.trim()?.takeIf { it.isNotEmpty() }
                    ?: host.takeIf { it != link.label }
                out.add(
                    ResolvedInboxAttachmentItem.Link(
                        id = "link:${link.url}",
                        title = link.label,
                        subtitle = subtitle,
                        url = link.url,
                    ),
                )
            }
        }

        item.artifacts?.forEach { artifact ->
            out.add(ResolvedInboxAttachmentItem.Artifact(artifact))
        }

        val isAutoSummary = item.autoArchiveSummary == true
        item.facts?.forEachIndexed { idx, fact ->
            val safeUrl = safeExternalUrl(fact.url)
            if (safeUrl != null) {
                val rawUrl = safeUrl.toString()
                val parsedPr = parseGitHubPr(rawUrl)
                if (parsedPr != null) {
                    pushPr(rawUrl, parsedPr.repo, parsedPr.number, null)
                } else {
                    val host = linkHost(rawUrl)
                    val trimmedVal = fact.value.trim()
                    val subtitle = trimmedVal.takeIf { it.isNotEmpty() }
                        ?: host.takeIf { it != fact.label }
                    out.add(
                        ResolvedInboxAttachmentItem.Link(
                            id = "fact:$idx:$rawUrl",
                            title = fact.label,
                            subtitle = subtitle,
                            url = rawUrl,
                        ),
                    )
                }
            } else if (!factDuplicatesKnownPr(fact.label, fact.value, knownPrs)) {
                out.add(
                    ResolvedInboxAttachmentItem.Fact(
                        index = idx,
                        label = fact.label,
                        value = fact.value.trim(),
                        mono = fact.mono == true,
                        opensSession = isAutoSummary && hasSessionTarget,
                    ),
                )
            }
        }

        return out
    }

    private fun normalizedState(raw: String?): String? =
        raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
}

/**
 * Identifies host errors returned by older daemons that do not support atomic `unarchive: true`
 * on `sessions.prompt` / `sessions.queue` / `sessions.switchAgent` or `agentInbox.answer`.
 */
object LegacyUnarchiveFallback {
    fun shouldFallback(error: Throwable): Boolean {
        val hostError = error as? HostRpcException ?: return false
        val code = hostError.code.lowercase()
        if (code == "unknown_method" || code == "method_not_found" || code == "not_implemented") return true
        val message = hostError.message.lowercase()
        if (code == "invalid_params" && "unarchive" in message) return true
        if (code == "restricted") {
            // Never auto-unarchive a session whose project itself is archived.
            if ("project" in message || "项目" in hostError.message) return false
            if ("archived" in message || "已归档" in hostError.message) return true
        }
        return false
    }
}
