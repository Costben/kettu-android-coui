package sh.kettu.android.ui.overview

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.bots.BotAvatarView
import sh.kettu.android.ui.common.HorizontalDivider
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuCouiMoreMenu
import sh.kettu.android.ui.common.LocalTopBarOverlayPadding
import sh.kettu.android.ui.main.TabTitle
import sh.kettu.android.ui.main.rememberBottomBarRoom
import sh.kettu.kit.model.AgentInboxSenderKind
import sh.kettu.kit.model.BotView
import sh.kettu.kit.model.InboxArchiveState
import sh.kettu.kit.model.InboxSenderThread
import sh.kettu.kit.model.Routine
import sh.kettu.kit.model.SessionSummary
import sh.kettu.kit.model.TaskSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal data class ResolvedInboxSenderMeta(
    val name: String,
    val subtitle: String,
    val agentId: String?,
    val bot: BotView?,
    val host: HostModel?,
    val summary: SessionSummary?,
    val routine: Routine?,
    val task: TaskSummary?,
)

internal fun resolveInboxSenderMeta(
    thread: InboxSenderThread,
    hostsById: Map<String, HostModel>,
    hostStates: Map<String, HostUiState>,
    routinesByHost: Map<String, List<Routine>>,
): ResolvedInboxSenderMeta {
    val host = hostsById[thread.hostId]
    val hostState = hostStates[thread.hostId]
    val latest = thread.latest
    val summary = hostState?.sessions?.firstOrNull { it.id == latest.sessionId }
    val routineId = if (thread.sender.kind == AgentInboxSenderKind.ROUTINE) thread.sender.id else latest.routineId
    val routine = routineId?.let { rid -> routinesByHost[thread.hostId]?.firstOrNull { it.id == rid } }
    val taskId = if (thread.sender.kind == AgentInboxSenderKind.TASK) thread.sender.id else latest.taskId
    val task = taskId?.let { tid -> hostState?.tasks?.firstOrNull { it.id == tid } }
    val botId = if (thread.sender.kind == AgentInboxSenderKind.BOT) thread.sender.id else (latest.botId ?: summary?.bot?.botId)
    val bot = botId?.let { bid -> hostState?.bots?.firstOrNull { it.id == bid } }

    val name = when (thread.sender.kind) {
        AgentInboxSenderKind.BOT -> bot?.name ?: latest.agentName ?: latest.taskTitle.ifBlank { latest.title }
        AgentInboxSenderKind.ROUTINE -> routine?.name?.takeIf { it.isNotBlank() } ?: latest.taskTitle.ifBlank { latest.title }
        AgentInboxSenderKind.TASK -> task?.title?.takeIf { it.isNotBlank() } ?: latest.taskTitle.ifBlank { latest.title }
        AgentInboxSenderKind.SESSION -> {
            val workTitle = latest.taskTitle.ifBlank { summary?.title?.takeIf { it.isNotBlank() } ?: latest.title }
            if (bot != null) {
                when {
                    workTitle.isBlank() || workTitle == bot.name -> bot.name
                    workTitle.startsWith("${bot.name} · ") || workTitle.startsWith("${bot.name}·") -> workTitle
                    else -> "${bot.name} · $workTitle"
                }
            } else workTitle
        }
    }

    val hostName = hostState?.name
    val subtitle = when (thread.sender.kind) {
        AgentInboxSenderKind.BOT -> hostName.orEmpty()
        AgentInboxSenderKind.ROUTINE -> listOfNotNull(KettuStrings.t("Routine"), hostName).joinToString(", ")
        AgentInboxSenderKind.TASK, AgentInboxSenderKind.SESSION -> {
            val projectPath = latest.projectPath ?: task?.projectPath ?: summary?.projectPath
            val projectName = projectPath?.takeIf { it.isNotBlank() }?.let { path ->
                hostState?.projects?.firstOrNull { it.path == path }?.name
                    ?: path.substringAfterLast('/')
            }
            listOfNotNull(projectName, hostName).joinToString(", ")
        }
    }

    val agentId = latest.agentId ?: latest.harness ?: summary?.agentId ?: routine?.agentId
    return ResolvedInboxSenderMeta(
        name = name,
        subtitle = subtitle,
        agentId = agentId,
        bot = bot,
        host = host,
        summary = summary,
        routine = routine,
        task = task,
    )
}

internal object InboxTimeFormatter {
    fun listTime(ms: Double): String {
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(ms.toLong()).atZone(zone)
        val now = Instant.now().atZone(zone)
        val days = ChronoUnit.DAYS.between(dt.toLocalDate(), now.toLocalDate())
        return when {
            days <= 0L -> dt.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
            days in 1L..6L -> dt.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
            else -> dt.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
        }
    }

    fun messageTime(ms: Double): String {
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(ms.toLong()).atZone(zone)
        val now = Instant.now().atZone(zone)
        val days = ChronoUnit.DAYS.between(dt.toLocalDate(), now.toLocalDate())
        return when {
            days <= 0L -> dt.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
            days in 1L..6L -> dt.format(DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault()))
            else -> dt.format(DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault()))
        }
    }
}

/**
 * Sender-grouped Inbox tab view (aligned with iOS `InboxView.swift` / PRs #1095 & #1208):
 * - Cross-computer sender rows, newest first, styled in COUI grouped card containers
 * - Unread bolding & blue dot, waiting hand-off orange dot, red unread failure preview, `You:` reply preview
 * - Auto-archive summary `"Archived"` indicator
 * - Long-press COUI menu for Mark read/unread, Mute/Unmute, and Remove with Undo toast
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxTabView(
    app: AppModel,
    onNavigate: (AppRoute) -> Unit,
) {
    LocalLanguageVersion.current
    val colors = Palette.colors
    val scope = rememberCoroutineScope()
    val appState by app.state.collectAsState()
    val inboxState by app.agentInbox.state.collectAsState()
    val sentReplies by app.agentInbox.sentReplies.collectAsState()
    val requestSnapshot by app.requests.state.collectAsState()

    val hosts = appState.hosts
    val hostsById = remember(hosts) { hosts.associateBy { it.id } }
    val hostStates = hosts.associate { it.id to it.state.collectAsState().value }
    val onlineHosts = hosts.filter { hostStates[it.id]?.linkVisual == HostLinkVisual.Online }
    val onlineKey = onlineHosts.joinToString(",") { it.id }

    var refreshing by remember { mutableStateOf(false) }

    LaunchedEffect(onlineKey) {
        if (onlineHosts.isNotEmpty()) {
            app.agentInbox.loadAll(onlineHosts)
        }
    }

    val threads = remember(inboxState, hostStates) {
        app.agentInbox.senderThreads(inboxState)
    }

    val topPadding = LocalTopBarOverlayPadding.current
    val bottomPadding = rememberBottomBarRoom(app) + 24.dp

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            scope.launch {
                refreshing = true
                try {
                    app.agentInbox.loadAll(hosts)
                } finally {
                    refreshing = false
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .background(colors.app),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding),
        ) {
            item(key = "inbox-title") {
                TabTitle(KettuStrings.t("Inbox"))
            }

            if (threads.isEmpty()) {
                item(key = "inbox-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 72.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.selected),
                            contentAlignment = Alignment.Center,
                        ) {
                            KettuIconView(KettuIcon.Inbox, size = 26.dp, tint = colors.ink3)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = KettuStrings.t("All caught up"),
                            style = KettuType.rowTitle.copy(fontSize = 17.sp),
                            color = colors.ink,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = KettuStrings.t("Finished turns, hand-offs, and summaries from your agents appear here."),
                            style = KettuType.facts,
                            color = colors.ink3,
                        )
                    }
                }
            } else {
                item(key = "inbox-card-list") {
                    val cardShape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(cardShape)
                            .background(colors.card, cardShape)
                            .border(0.5.dp, colors.lineSubtle, cardShape),
                    ) {
                        threads.forEachIndexed { index, thread ->
                            if (index > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colors.lineSubtle,
                                    modifier = Modifier.padding(start = 60.dp),
                                )
                            }
                            val meta = remember(thread, hostsById, hostStates, requestSnapshot.routinesByHost) {
                                resolveInboxSenderMeta(thread, hostsById, hostStates, requestSnapshot.routinesByHost)
                            }
                            val replies = remember(thread, sentReplies) {
                                app.agentInbox.repliesFor(thread, sentReplies)
                            }
                            InboxSenderRow(
                                thread = thread,
                                meta = meta,
                                replies = replies,
                                onOpen = {
                                    if (thread.sender.kind == AgentInboxSenderKind.BOT) {
                                        meta.host?.let { app.agentInbox.markSenderRead(it, thread.sender, unread = false) }
                                        onNavigate(AppRoute.BotChat(hostId = thread.hostId, botId = thread.sender.id))
                                    } else {
                                        onNavigate(
                                            AppRoute.InboxDetail(
                                                hostId = thread.hostId,
                                                senderKind = thread.sender.kind.rawValue,
                                                senderId = thread.sender.id,
                                                itemId = thread.latest.id,
                                                sessionId = thread.latest.sessionId,
                                            ),
                                        )
                                    }
                                },
                                onToggleUnread = {
                                    meta.host?.let {
                                        app.agentInbox.markSenderRead(it, thread.sender, unread = !thread.hasUnread)
                                    }
                                },
                                onToggleMute = {
                                    val host = meta.host ?: return@InboxSenderRow
                                    scope.launch {
                                        val ok = app.agentInbox.setMuted(host, thread.sender, muted = !thread.isMuted)
                                        if (!ok) {
                                            app.showToast(KettuStrings.t("Couldn't update mute"))
                                        }
                                    }
                                },
                                onRemove = {
                                    val host = meta.host ?: return@InboxSenderRow
                                    scope.launch {
                                        val snapshot = app.agentInbox.removeSender(host, thread.sender)
                                        if (snapshot != null) {
                                            app.showToast(
                                                message = KettuStrings.t("Removed from Inbox"),
                                                actionLabel = KettuStrings.t("Undo"),
                                                onAction = {
                                                    scope.launch {
                                                        app.agentInbox.restoreSender(host, thread.sender, snapshot)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InboxSenderRow(
    thread: InboxSenderThread,
    meta: ResolvedInboxSenderMeta,
    replies: List<String>,
    onOpen: () -> Unit,
    onToggleUnread: () -> Unit,
    onToggleMute: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = Palette.colors
    var menuOpen by remember { mutableStateOf(false) }
    val anchor = rememberCouiMenuAnchor()

    val latest = thread.latest
    val isArchivedSummary = latest.autoArchiveSummary == true &&
        replies.isEmpty() &&
        InboxArchiveState.isSessionArchived(meta.summary, latest)

    val previewText = when {
        replies.isNotEmpty() -> "${KettuStrings.t("You")}: ${replies.last()}"
        latest.title.isNotBlank() && latest.title != meta.name -> latest.title
        !latest.context.isNullOrBlank() -> latest.context!!
        else -> meta.subtitle
    }
    val previewColor = when {
        thread.isUnreadFailure -> colors.dangerStrong
        else -> colors.ink3
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .couiMenuAnchor(anchor)
            .combinedClickable(
                onClick = onOpen,
                onLongClick = { menuOpen = true },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Leading Bot squircle avatar or 28dp AgentMark.
            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (meta.bot != null && meta.host != null) {
                    BotAvatarView(
                        avatar = meta.bot.avatar,
                        name = meta.bot.name,
                        size = 34.dp,
                        host = meta.host,
                        botId = meta.bot.id,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.selected),
                        contentAlignment = Alignment.Center,
                    ) {
                        AgentMark(
                            agentId = meta.agentId ?: "claude",
                            size = 20.dp,
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = meta.name,
                        style = KettuType.rowTitle.copy(
                            fontSize = 15.5.sp,
                            fontWeight = if (thread.hasUnread || thread.hasWaitingHandOff) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (thread.isMuted) colors.ink3 else colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (thread.isMuted) {
                        KettuIconView(KettuIcon.BellOff, size = 12.dp, tint = colors.faint)
                    }
                    Text(
                        text = InboxTimeFormatter.listTime(thread.sortTimestamp),
                        style = KettuType.facts.copy(fontSize = 12.sp),
                        color = colors.ink3,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = previewText,
                        style = KettuType.facts.copy(
                            fontSize = 13.5.sp,
                            fontWeight = if (thread.isUnreadFailure) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = previewColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isArchivedSummary) {
                        Text(
                            text = KettuStrings.t("Archived"),
                            style = KettuType.facts.copy(fontSize = 11.5.sp),
                            color = colors.ink3,
                            maxLines = 1,
                        )
                    }
                    when {
                        thread.hasWaitingHandOff -> Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.attDot),
                        )
                        thread.hasUnread -> Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.control),
                        )
                    }
                }
            }
        }

        val menuItems = buildList {
            add(
                KettuCouiMenuItem(
                    id = "inbox:unread:${thread.id}",
                    label = KettuStrings.t(if (thread.hasUnread) "Mark as read" else "Mark as unread"),
                    icon = KettuIcon.Check,
                    onClick = {
                        menuOpen = false
                        onToggleUnread()
                    },
                ),
            )
            if (thread.supportsSenderActions) {
                add(
                    KettuCouiMenuItem(
                        id = "inbox:mute:${thread.id}",
                        label = KettuStrings.t(if (thread.isMuted) "Unmute" else "Mute"),
                        icon = if (thread.isMuted) KettuIcon.Bell else KettuIcon.BellOff,
                        onClick = {
                            menuOpen = false
                            onToggleMute()
                        },
                    ),
                )
                add(
                    KettuCouiMenuItem(
                        id = "inbox:remove:${thread.id}",
                        label = KettuStrings.t("Remove"),
                        icon = KettuIcon.Trash,
                        isDestructive = true,
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    ),
                )
            }
        }
        KettuCouiMoreMenu(
            expanded = menuOpen,
            anchor = anchor,
            onDismissRequest = { menuOpen = false },
            items = menuItems,
        )
    }
}
