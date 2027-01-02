package sh.kettu.android.ui.overview

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.RoutineRunRef
import sh.kettu.android.app.SessionRef
import sh.kettu.android.app.TaskRef
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.bots.BotAvatarView
import sh.kettu.android.ui.common.HorizontalDivider
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuCouiMoreMenu
import sh.kettu.android.ui.common.KettuMarkdown
import sh.kettu.android.ui.common.KettuTopBarIconButton
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.topSafeInsetPadding
import sh.kettu.kit.model.AgentInboxAnswer
import sh.kettu.kit.model.AgentInboxKind
import sh.kettu.kit.model.AgentInboxOptionSelection
import sh.kettu.kit.model.AgentInboxRenderKind
import sh.kettu.kit.model.AgentInboxSender
import sh.kettu.kit.model.AgentInboxSenderKind
import sh.kettu.kit.model.AgentInboxStatus
import sh.kettu.kit.model.InboxArchiveState
import sh.kettu.kit.model.InboxAttachmentResolver
import sh.kettu.kit.model.InboxDetailReadTracker
import sh.kettu.kit.model.InboxReplyDraft
import sh.kettu.kit.model.ResolvedInboxAttachmentItem

/**
 * Full message detail page for an Inbox sender thread (aligned with iOS `InboxDetailPage.swift`,
 * PRs #1095 & #1208):
 * - Centered sender title + subtitle + COUI `•••` menu (Mark unread / Mute / Remove)
 * - Auto-archive summary view (done context, PR states, links, artifacts, facts, `notDone` note,
 *   `"Session archived"` indicator, and reply-to-restore via `restoringArchived`)
 * - Interactive options / hand-off Done / approval actions
 * - Sent reply bubbles with live session-working indicator and `Earlier` history
 * - Structurally stable bottom COUI glass reply bar with suggested replies
 */
@Composable
fun InboxDetailScreen(
    app: AppModel,
    route: AppRoute.InboxDetail,
    onBack: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    LocalLanguageVersion.current
    val colors = Palette.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val appState by app.state.collectAsState()
    val inboxState by app.agentInbox.state.collectAsState()
    val sentReplies by app.agentInbox.sentReplies.collectAsState()
    val inboxErrors by app.agentInbox.errors.collectAsState()
    val requestSnapshot by app.requests.state.collectAsState()

    val hostsById = remember(appState.hosts) { appState.hosts.associateBy { it.id } }
    val hostStates = appState.hosts.associate { it.id to it.state.collectAsState().value }
    val host = hostsById[route.hostId]
    val hostOnline = hostStates[route.hostId]?.linkVisual == HostLinkVisual.Online

    val sender = remember(route.senderKind, route.senderId) {
        AgentInboxSender(
            kind = AgentInboxSenderKind.fromRaw(route.senderKind),
            id = route.senderId,
        )
    }

    val thread = remember(inboxState, route, hostStates) {
        app.agentInbox.senderThread(route.hostId, sender, inboxState)
            ?: route.itemId?.let { id ->
                inboxState.itemFor(route.hostId, id)?.let { item ->
                    app.agentInbox.senderThread(route.hostId, item.resolvedSender, inboxState)
                }
            }
            ?: route.sessionId?.takeIf { it.isNotBlank() }?.let { sid ->
                app.agentInbox.senderThreadForSession(route.hostId, sid, inboxState)
            }
    }

    var loadingMissing by remember(route) { mutableStateOf(false) }
    var replyText by remember(route) { mutableStateOf("") }
    var optionSelection by remember(route) { mutableStateOf(AgentInboxOptionSelection()) }
    var busy by remember(route) { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val menuAnchor = rememberCouiMenuAnchor()
    val readTracker = remember(route) { InboxDetailReadTracker() }

    // Cold-start backfill when opened from a notification before Inbox sync finishes.
    LaunchedEffect(route, hostOnline, thread == null) {
        if (thread == null && host != null) {
            loadingMissing = true
            try {
                if (!hostOnline) {
                    val deadline = System.currentTimeMillis() + 5_000L
                    while (System.currentTimeMillis() < deadline && host.state.value.linkVisual != HostLinkVisual.Online) {
                        delay(250L)
                    }
                }
                if (host.state.value.linkVisual == HostLinkVisual.Online) {
                    app.agentInbox.load(host)
                }
            } finally {
                loadingMissing = false
            }
        }
    }

    // Clear stale offline refusal errors when the host reconnects (matching iOS PR #1208).
    LaunchedEffect(hostOnline, thread?.latest?.id) {
        if (hostOnline && thread != null) {
            app.agentInbox.forgetError("${thread.hostId}/${thread.latest.id}")
            app.agentInbox.forgetError(thread.id)
        }
    }

    // Auto-mark sender read when visible while respecting explicit "Mark as unread".
    LaunchedEffect(thread?.latest?.id, thread?.allItems?.count { it.unread }) {
        if (
            host != null &&
            readTracker.shouldAutoMarkSenderRead(
                thread = thread,
                isPageVisible = true,
                isAppForeground = true,
            )
        ) {
            app.agentInbox.markSenderRead(host, thread!!.sender, unread = false)
        }
    }

    LaunchedEffect(thread?.latest?.id) {
        optionSelection = optionSelection.sync(thread?.latest?.id)
    }

    DisposableEffect(Unit) {
        onDispose { readTracker.reset() }
    }

    fun openExternalUrl(rawUrl: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl))
            context.startActivity(intent)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.app)
            .topSafeInsetPadding()
            .imePadding(),
    ) {
        val meta = remember(thread, hostsById, hostStates, requestSnapshot.routinesByHost) {
            thread?.let { resolveInboxSenderMeta(it, hostsById, hostStates, requestSnapshot.routinesByHost) }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KettuTopBarIconButton(
                icon = KettuIcon.ChevronLeft,
                contentDescription = KettuStrings.t("Back"),
                onClick = onBack,
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = meta?.name ?: KettuStrings.t("Inbox"),
                    style = KettuType.rowTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!meta?.subtitle.isNullOrBlank()) {
                    Text(
                        text = meta!!.subtitle,
                        style = KettuType.facts.copy(fontSize = 12.sp),
                        color = colors.ink3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (thread != null && host != null) {
                Box {
                    KettuTopBarIconButton(
                        icon = KettuIcon.More,
                        contentDescription = KettuStrings.t("More"),
                        modifier = Modifier.couiMenuAnchor(menuAnchor),
                        onClick = { menuOpen = true },
                    )
                    val items = buildList {
                        add(
                            KettuCouiMenuItem(
                                id = "inbox-detail:unread",
                                label = KettuStrings.t("Mark as unread"),
                                icon = KettuIcon.Inbox,
                                onClick = {
                                    menuOpen = false
                                    readTracker.didMarkUnread(thread.scopedSender, thread.latest.id)
                                    app.agentInbox.markSenderRead(host, thread.sender, unread = true)
                                    onBack()
                                },
                            ),
                        )
                        if (thread.supportsSenderActions) {
                            add(
                                KettuCouiMenuItem(
                                    id = "inbox-detail:mute",
                                    label = KettuStrings.t(if (thread.isMuted) "Unmute this sender" else "Mute this sender"),
                                    icon = if (thread.isMuted) KettuIcon.Bell else KettuIcon.BellOff,
                                    onClick = {
                                        menuOpen = false
                                        scope.launch { app.agentInbox.setMuted(host, thread.sender, !thread.isMuted) }
                                    },
                                ),
                            )
                            add(
                                KettuCouiMenuItem(
                                    id = "inbox-detail:remove",
                                    label = KettuStrings.t("Remove from Inbox"),
                                    icon = KettuIcon.Trash,
                                    isDestructive = true,
                                    onClick = {
                                        menuOpen = false
                                        scope.launch {
                                            val snap = app.agentInbox.removeSender(host, thread.sender)
                                            if (snap != null) {
                                                app.showToast(
                                                    message = KettuStrings.t("Removed from Inbox"),
                                                    actionLabel = KettuStrings.t("Undo"),
                                                    onAction = {
                                                        scope.launch { app.agentInbox.restoreSender(host, thread.sender, snap) }
                                                    },
                                                )
                                                onBack()
                                            }
                                        }
                                    },
                                ),
                            )
                        }
                    }
                    KettuCouiMoreMenu(
                        expanded = menuOpen,
                        anchor = menuAnchor,
                        onDismissRequest = { menuOpen = false },
                        items = items,
                    )
                }
            } else {
                Spacer(Modifier.size(40.dp))
            }
        }

        if (thread == null) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (loadingMissing) {
                    CircularProgressIndicator(color = colors.control)
                } else {
                    Text(
                        text = KettuStrings.t("Message no longer available"),
                        style = KettuType.body,
                        color = colors.ink3,
                    )
                }
            }
            return@Column
        }

        val item = thread.latest
        val replies = remember(thread, sentReplies) { app.agentInbox.repliesFor(thread, sentReplies) }
        val restored = remember(thread, sentReplies) { app.agentInbox.restoredSessionFor(thread, sentReplies) }
        val activeOption = optionSelection.activeOption(item)
        val isSessionArchived = replies.isEmpty() && InboxArchiveState.isSessionArchived(meta?.summary, item)
        val errorMessage = inboxErrors["${thread.hostId}/${item.id}"] ?: inboxErrors[thread.id]
        val sessionRunning = meta?.summary?.status?.isRunning == true
        val hasSessionTarget = item.sessionId.isNotBlank()
        val attachments = remember(item, meta?.summary, hasSessionTarget) {
            InboxAttachmentResolver.resolve(item, meta?.summary, hasSessionTarget)
        }

        fun openBackingSession() {
            when (thread.sender.kind) {
                AgentInboxSenderKind.ROUTINE -> {
                    val r = meta?.routine
                    if (r != null && item.sessionId.isNotBlank()) {
                        onNavigate(
                            AppRoute.RoutineRun(
                                RoutineRunRef(
                                    hostId = thread.hostId,
                                    routineId = r.id,
                                    sessionId = item.sessionId,
                                    routineName = r.name,
                                ),
                            ),
                        )
                    } else if (item.sessionId.isNotBlank()) {
                        onNavigate(AppRoute.Session(SessionRef(thread.hostId, item.sessionId)))
                    }
                }
                AgentInboxSenderKind.TASK -> {
                    val tid = item.taskId ?: thread.sender.id
                    onNavigate(AppRoute.Task(TaskRef(thread.hostId, tid)))
                }
                else -> {
                    if (item.sessionId.isNotBlank()) {
                        onNavigate(AppRoute.Session(SessionRef(thread.hostId, item.sessionId)))
                    }
                }
            }
        }

        fun submitReply(textToSend: String, optionId: String? = activeOption?.id) {
            val targetHost = host ?: return
            if (busy) return
            val sendingText = textToSend.trim()
            if (sendingText.isEmpty() && optionId.isNullOrEmpty()) return
            val previousDraft = replyText
            if (textToSend == replyText) replyText = ""
            busy = true
            scope.launch {
                val ok = app.agentInbox.sendReply(
                    host = targetHost,
                    thread = thread,
                    text = sendingText,
                    optionId = optionId,
                )
                busy = false
                if (!ok && textToSend == previousDraft) {
                    replyText = InboxReplyDraft.reconcileAfterFailedSend(
                        currentText = replyText,
                        sentText = sendingText,
                        sameTarget = true,
                    )
                }
                runCatching { listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1) }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Bot attribution header when this summary belongs to a Bot's work
            if (meta?.bot != null && host != null) {
                item(key = "bot-chip") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BotAvatarView(
                            avatar = meta.bot.avatar,
                            name = meta.bot.name,
                            size = 24.dp,
                            host = host,
                            botId = meta.bot.id,
                        )
                        Text(
                            text = meta.bot.name,
                            style = KettuType.rowTitle.copy(fontSize = 14.sp),
                            color = colors.ink,
                        )
                    }
                }
            }

            // Timestamp + Session archived label + Headline
            item(key = "headline") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = InboxTimeFormatter.messageTime(item.createdAt),
                            style = KettuType.facts.copy(fontSize = 13.5.sp),
                            color = colors.ink3,
                        )
                        if (isSessionArchived) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                KettuIconView(KettuIcon.Archive, size = 13.dp, tint = colors.ink3)
                                Text(
                                    text = KettuStrings.t("Session archived"),
                                    style = KettuType.facts.copy(fontSize = 13.sp),
                                    color = colors.ink3,
                                )
                            }
                        }
                    }
                    Text(
                        text = item.title,
                        style = KettuType.navTitle.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                }
            }

            // Body context (Markdown)
            if (!item.context.isNullOrBlank()) {
                item(key = "context") {
                    KettuMarkdown(
                        markdown = item.context!!,
                        onLinkClick = ::openExternalUrl,
                    )
                }
            }

            // What was intentionally left out (`notDone`) on auto-archive summaries
            if (!item.notDone.isNullOrBlank()) {
                item(key = "not-done") {
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(colors.card, shape)
                            .border(0.5.dp, colors.lineSubtle, shape)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = KettuStrings.t("Not done"),
                            style = KettuType.facts.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.ink3,
                        )
                        Text(
                            text = item.notDone!!,
                            style = KettuType.body.copy(fontSize = 14.sp),
                            color = colors.ink2,
                        )
                    }
                }
            }

            // Selectable options for open items
            if (item.status == AgentInboxStatus.OPEN && !item.options.isNullOrEmpty()) {
                item(key = "options") {
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(colors.card, shape)
                            .border(0.5.dp, colors.lineSubtle, shape),
                    ) {
                        item.options!!.forEachIndexed { idx, opt ->
                            if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)
                            val picked = activeOption?.id == opt.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.RadioButton) {
                                        optionSelection = optionSelection.select(opt.id, item.id)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (picked) 5.dp else 1.5.dp,
                                            color = if (picked) colors.control else colors.line,
                                            shape = CircleShape,
                                        ),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = opt.title,
                                        style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
                                        color = colors.ink,
                                    )
                                    if (!opt.summary.isNullOrBlank()) {
                                        Text(
                                            text = opt.summary!!,
                                            style = KettuType.facts.copy(fontSize = 12.5.sp),
                                            color = colors.ink3,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Approval quick buttons when open approval item
            if (item.status == AgentInboxStatus.OPEN && item.renderKind == AgentInboxRenderKind.APPROVAL && host != null) {
                item(key = "approval-actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        KettuButton(
                            text = KettuStrings.t("Decline"),
                            style = KettuButtonStyle.Subtle,
                            enabled = !busy && hostOnline,
                            onClick = {
                                busy = true
                                scope.launch {
                                    app.agentInbox.answer(host, item.id, AgentInboxAnswer.Decline, "Declined")
                                    busy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        KettuButton(
                            text = KettuStrings.t("Approve"),
                            style = KettuButtonStyle.Primary,
                            enabled = !busy && hostOnline,
                            onClick = {
                                busy = true
                                scope.launch {
                                    app.agentInbox.answer(host, item.id, AgentInboxAnswer.Approve, "Approved")
                                    busy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Grouped COUI Attachments card (PRs, external links, artifacts, facts, + Full session / Last run)
            if (attachments.isNotEmpty() || hasSessionTarget) {
                item(key = "attachments-card") {
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(colors.card, shape)
                            .border(0.5.dp, colors.lineSubtle, shape),
                    ) {
                        attachments.forEachIndexed { idx, att ->
                            if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)
                            when (att) {
                                is ResolvedInboxAttachmentItem.PullRequest -> {
                                    val pr = att.pr
                                    val stateColor = when (pr.state) {
                                        "merged" -> Color(0xFF8B5CF6)
                                        "open" -> Color(0xFF16A34A)
                                        "closed" -> colors.dangerStrong
                                        else -> colors.ink3
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { openExternalUrl(pr.url) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        KettuIconView(KettuIcon.Pr, size = 16.dp, tint = stateColor)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${pr.repo} #${pr.number}",
                                                style = KettuType.rowTitle.copy(fontSize = 14.sp),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (!pr.state.isNullOrBlank()) {
                                                Text(
                                                    text = pr.state!!.replaceFirstChar { it.uppercase() },
                                                    style = KettuType.facts.copy(fontSize = 12.sp),
                                                    color = stateColor,
                                                )
                                            }
                                        }
                                        KettuIconView(KettuIcon.External, size = 14.dp, tint = colors.faint)
                                    }
                                }
                                is ResolvedInboxAttachmentItem.Link -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { openExternalUrl(att.url) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        KettuIconView(KettuIcon.Globe, size = 16.dp, tint = colors.control)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = att.title,
                                                style = KettuType.rowTitle.copy(fontSize = 14.sp),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val linkSub = att.subtitle
                                            if (!linkSub.isNullOrBlank()) {
                                                Text(
                                                    text = linkSub,
                                                    style = KettuType.facts.copy(fontSize = 12.sp),
                                                    color = colors.ink3,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        KettuIconView(KettuIcon.External, size = 14.dp, tint = colors.faint)
                                    }
                                }
                                is ResolvedInboxAttachmentItem.Artifact -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onNavigate(AppRoute.Artifact(thread.hostId, att.artifact.id)) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        KettuIconView(KettuIcon.Doc, size = 16.dp, tint = colors.control)
                                        Text(
                                            text = att.artifact.title.ifBlank { att.artifact.id },
                                            style = KettuType.rowTitle.copy(fontSize = 14.sp),
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        KettuIconView(KettuIcon.ChevronRight, size = 13.dp, tint = colors.faint)
                                    }
                                }
                                is ResolvedInboxAttachmentItem.Fact -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (att.opensSession) Modifier.clickable { openBackingSession() } else Modifier)
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = att.label,
                                            style = KettuType.facts.copy(fontSize = 13.5.sp),
                                            color = colors.ink2,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (att.value.isNotEmpty()) {
                                            Text(
                                                text = att.value,
                                                style = KettuType.facts.copy(
                                                    fontSize = 13.sp,
                                                    fontFamily = if (att.mono) FontFamily.Monospace else FontFamily.Default,
                                                ),
                                                color = colors.ink3,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (hasSessionTarget) {
                            if (attachments.isNotEmpty()) HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)
                            val label = if (thread.sender.kind == AgentInboxSenderKind.ROUTINE) {
                                KettuStrings.t("Last run")
                            } else {
                                KettuStrings.t("Full session")
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button, onClick = ::openBackingSession)
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                KettuIconView(KettuIcon.Message, size = 16.dp, tint = colors.control)
                                Text(
                                    text = label,
                                    style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
                                    color = colors.control,
                                    modifier = Modifier.weight(1f),
                                )
                                KettuIconView(KettuIcon.ChevronRight, size = 13.dp, tint = colors.faint)
                            }
                        }
                    }
                }
            }

            // Sent replies + restored session badge + working indicator
            if (replies.isNotEmpty()) {
                item(key = "sent-replies") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (restored) {
                            Text(
                                text = KettuStrings.t("Session restored"),
                                style = KettuType.facts.copy(fontSize = 12.sp),
                                color = colors.ink3,
                            )
                        }
                        replies.forEach { reply ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.control)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = reply,
                                    style = KettuType.body.copy(fontSize = 14.5.sp),
                                    color = Color.White,
                                )
                            }
                        }
                        if (sessionRunning) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.6.dp,
                                    color = colors.ink3,
                                )
                                Text(
                                    text = KettuStrings.t("Working…"),
                                    style = KettuType.facts.copy(fontSize = 12.sp),
                                    color = colors.ink3,
                                )
                            }
                        }
                    }
                }
            }

            // Inline send error banner
            if (!errorMessage.isNullOrBlank()) {
                item(key = "error") {
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(colors.dangerTint, shape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        KettuIconView(KettuIcon.AlertCircle, size = 15.dp, tint = colors.dangerStrong)
                        Text(
                            text = errorMessage,
                            style = KettuType.facts.copy(fontSize = 13.sp),
                            color = colors.dangerStrong,
                        )
                    }
                }
            }

            // Earlier messages from this sender
            if (thread.earlier.isNotEmpty()) {
                item(key = "earlier-header") {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = KettuStrings.t("Earlier"),
                        style = KettuType.facts.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.ink3,
                    )
                }
                items(thread.earlier, key = { "earlier-${it.id}" }) { prev ->
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(colors.card, shape)
                            .border(0.5.dp, colors.lineSubtle, shape)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = prev.title,
                                style = KettuType.rowTitle.copy(fontSize = 14.sp),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = InboxTimeFormatter.messageTime(prev.createdAt),
                                style = KettuType.facts.copy(fontSize = 12.sp),
                                color = colors.ink3,
                            )
                        }
                        if (!prev.context.isNullOrBlank()) {
                            Text(
                                text = prev.context!!,
                                style = KettuType.facts.copy(fontSize = 12.5.sp),
                                color = colors.ink3,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Persistent COUI glass bottom reply footer with suggested replies & Done button for hand-offs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.app)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val suggestions = item.suggestions.orEmpty().filter { it.isNotBlank() }
            if (suggestions.isNotEmpty() && replies.isEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(suggestions, key = { it }) { suggestion ->
                        Box(
                            modifier = Modifier
                                .kettuCouiPressMotion()
                                .clip(CircleShape)
                                .background(colors.card)
                                .border(0.5.dp, colors.line, CircleShape)
                                .clickable(enabled = !busy) { submitReply(suggestion) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = suggestion,
                                style = KettuType.facts.copy(fontSize = 13.sp),
                                color = colors.ink,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .kettuCouiGlassCapsule(cornerRadius = 24.dp, shadowElevation = 6.dp)
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (replyText.isEmpty()) {
                            Text(
                                text = if (isSessionArchived) {
                                    KettuStrings.t("Reply to restore session…")
                                } else {
                                    KettuStrings.t("Reply…")
                                },
                                style = KettuType.body.copy(fontSize = 15.sp),
                                color = colors.ink3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            textStyle = KettuType.body.copy(fontSize = 15.sp, color = colors.ink),
                            cursorBrush = SolidColor(colors.control),
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val canSend = !busy && (replyText.isNotBlank() || activeOption != null)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (canSend) colors.control else colors.selected)
                            .clickable(enabled = canSend, role = Role.Button) { submitReply(replyText) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            KettuIconView(
                                KettuIcon.ArrowUp,
                                size = 16.dp,
                                tint = if (canSend) Color.White else colors.ink3,
                            )
                        }
                    }
                }

                if (item.status == AgentInboxStatus.OPEN && item.kind == AgentInboxKind.HAND_OFF && host != null) {
                    KettuButton(
                        text = KettuStrings.t("Done"),
                        style = KettuButtonStyle.Primary,
                        enabled = !busy && hostOnline,
                        onClick = {
                            busy = true
                            scope.launch {
                                val ans = if (activeOption != null) {
                                    AgentInboxAnswer.Response(option = activeOption.id)
                                } else {
                                    AgentInboxAnswer.Approve
                                }
                                app.agentInbox.answer(host, item.id, ans, if (activeOption == null) "Done" else null)
                                busy = false
                            }
                        },
                    )
                }
            }
        }
    }
}
