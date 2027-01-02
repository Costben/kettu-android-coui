package sh.kettu.android.ui.overview

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.SessionRef
import sh.kettu.android.app.TaskRef
import sh.kettu.android.app.failureWords
import sh.kettu.android.theme.AgentMark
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
import sh.kettu.android.ui.common.KettuCouiDialog
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuCouiMoreMenu
import sh.kettu.android.ui.common.WorkflowSegmentedRing
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.LocalTopBarOverlayPadding
import sh.kettu.android.ui.home.toSegmentStates
import sh.kettu.android.ui.main.TabTitle
import sh.kettu.android.ui.main.rememberBottomBarRoom
import sh.kettu.android.ui.requests.rememberGlobalWaitingEntries
import sh.kettu.kit.client.cancelTask
import sh.kettu.kit.model.AgentInboxSenderKind
import sh.kettu.kit.model.OverviewBucket
import sh.kettu.kit.model.OverviewKind
import sh.kettu.kit.model.OverviewSide
import sh.kettu.kit.model.OverviewWaitingDeduplicator
import sh.kettu.kit.model.OverviewWaitingKey
import sh.kettu.kit.model.StepState
import sh.kettu.kit.model.UserContent
import java.util.UUID

/**
 * Root container for the 2nd bottom tab: switches between [OverviewTabView] and [InboxTabView]
 * controlled by the thumb-reachable COUI liquid-glass [OverviewBottomAccessory] sitting above
 * the bottom navigation bar.
 */
@Composable
fun OverviewTabRootScreen(
    app: AppModel,
    onNavigate: (AppRoute) -> Unit,
) {
    val overviewState by app.overviewStore.state.collectAsState()

    BackHandler(enabled = overviewState.editing) {
        app.overviewStore.setEditing(false)
    }

    AnimatedContent(
        targetState = overviewState.side,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "overviewInboxTabRoot",
        modifier = Modifier.fillMaxSize(),
    ) { side ->
        when (side) {
            OverviewSide.OVERVIEW -> OverviewTabView(app = app, onNavigate = onNavigate)
            OverviewSide.INBOX -> InboxTabView(app = app, onNavigate = onNavigate)
        }
    }
}

/**
 * Main Overview screen (aligned with iOS `OverviewView.swift` / PR #1187):
 * - Kind filter pills (`All`, `Workflows`, `Sessions`, `Bots`, `Routines`) with live counts
 * - "While you were away" summary card with canonical deduplicated waiting count & Review CTA
 * - Unified Review queue banner opening the swipeable RequestSheet
 * - Project-grouped active work cards (inline horizontal workflow flowcharts, sessions, Bots,
 *   routines, Inbox hand-offs) with COUI grouped cards
 * - Edit Mode multi-select synced with the bottom COUI glass `Stop N / Archive M` batch toolbar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverviewTabView(
    app: AppModel,
    onNavigate: (AppRoute) -> Unit,
) {
    LocalLanguageVersion.current
    val colors = Palette.colors
    val scope = rememberCoroutineScope()
    val appState by app.state.collectAsState()
    val overviewState by app.overviewStore.state.collectAsState()
    val inboxState by app.agentInbox.state.collectAsState()
    val (waitingEntries, _) = rememberGlobalWaitingEntries(app)

    val hosts = appState.hosts
    val hostStates = hosts.associate { it.id to it.state.collectAsState().value }
    val onlineHosts = hosts.filter { hostStates[it.id]?.linkVisual == HostLinkVisual.Online }
    val onlineKey = onlineHosts.joinToString(",") { it.id }

    LaunchedEffect(onlineKey) {
        if (onlineHosts.isNotEmpty()) {
            app.agentInbox.loadAll(onlineHosts)
        }
    }

    val projected = rememberOverviewProjectedItems(app)
    val kindCounts = remember(projected) { projected.kindCounts() }
    val groups = remember(projected, overviewState.kind) { projected.groups(overviewState.kind) }
    val idleItems = if (overviewState.kind == OverviewKind.SESSION) projected.idle else emptyList()
    val visibleIds = remember(groups, idleItems) {
        groups.flatMap { g -> g.items.map { it.id } } + idleItems.map { it.id }
    }
    val isEmpty = groups.isEmpty() && idleItems.isEmpty()

    // Canonical deduplicated waiting keys across blocking requests & Inbox hand-offs.
    val inboxThreads = remember(inboxState, hostStates) { app.agentInbox.senderThreads(inboxState) }
    val uniqueWaitingCount = remember(waitingEntries, inboxThreads) {
        val blockingKeys = waitingEntries.map { entry ->
            when (val k = entry.needItem.kind) {
                is sh.kettu.android.app.NeedItem.Kind.Task -> OverviewWaitingKey.Task(entry.host.id, k.task.id)
                is sh.kettu.android.app.NeedItem.Kind.Run -> OverviewWaitingKey.Routine(entry.host.id, k.routine.id)
                is sh.kettu.android.app.NeedItem.Kind.Session -> OverviewWaitingKey.Session(entry.host.id, k.summary.id)
                is sh.kettu.android.app.NeedItem.Kind.BotMain -> OverviewWaitingKey.Bot(entry.host.id, k.bot.id)
            }
        }
        val handOffKeys = inboxThreads.filter { it.hasWaitingHandOff }.map { t ->
            OverviewWaitingKey.fromInboxSender(
                hostId = t.hostId,
                sender = t.sender,
                taskId = t.latest.taskId,
                routineId = t.latest.routineId,
                sessionId = t.latest.sessionId,
            )
        }
        OverviewWaitingDeduplicator.uniqueKeys(blockingKeys, handOffKeys).size
    }

    // "While you were away" summary batch key
    val awaySince = overviewState.awayTracker.awaySinceMs
    val awaySummaryIds = remember(inboxThreads, awaySince) {
        if (awaySince == null) emptyList()
        else inboxThreads.filter { it.sortTimestamp >= awaySince && !it.isMuted }.map { it.id }
    }
    val awayBatchKey = remember(overviewState.awayTracker, waitingEntries, awaySummaryIds) {
        overviewState.awayTracker.activeBatchKey(
            waitingIds = waitingEntries.map { it.id },
            summaryIds = awaySummaryIds,
        )
    }

    var refreshing by remember { mutableStateOf(false) }
    var pendingStopWorkflow by remember { mutableStateOf<OverviewWorkItem?>(null) }

    val topPadding = LocalTopBarOverlayPadding.current
    val bottomPadding = rememberBottomBarRoom(app) + 24.dp

    if (pendingStopWorkflow != null) {
        val target = pendingStopWorkflow!!
        KettuCouiDialog(
            onDismissRequest = { pendingStopWorkflow = null },
            title = KettuStrings.t("Stop workflow?"),
            confirmLabel = KettuStrings.t("Stop"),
            onConfirm = {
                val task = target.task
                pendingStopWorkflow = null
                if (task != null) {
                    scope.launch {
                        runCatching { target.host.client.cancelTask(task.id) }
                            .onFailure { app.showToast(failureWords(it, target.hostName)) }
                    }
                }
            },
            dismissLabel = KettuStrings.t("Cancel"),
            onDismissAction = { pendingStopWorkflow = null },
        ) {
            Text(
                text = KettuStrings.tf("Stopping \"%@\" ends the workflow permanently.", target.title),
                style = KettuType.body,
                color = colors.ink2,
            )
        }
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            scope.launch {
                refreshing = true
                try {
                    app.agentInbox.loadAll(hosts)
                    app.requests.syncRoutineHosts(hosts)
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
            item(key = "overview-header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        TabTitle(KettuStrings.t("Overview"))
                    }
                    if (overviewState.editing && visibleIds.isNotEmpty()) {
                        val allSelected = visibleIds.all { it in overviewState.selectedIds }
                        Text(
                            text = KettuStrings.t(if (allSelected) "Deselect all" else "Select all"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.control,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { app.overviewStore.selectAll(visibleIds) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Kind filter pills (All, Workflows, Sessions, Bots, Routines)
            if (projected.active.isNotEmpty() || overviewState.kind != OverviewKind.ALL) {
                item(key = "overview-filters") {
                    OverviewKindFilterBar(
                        counts = kindCounts,
                        selected = overviewState.kind,
                        onSelect = { app.overviewStore.setKind(it) },
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            // Deferred background send failure banners
            if (overviewState.deferredFailures.isNotEmpty()) {
                items(overviewState.deferredFailures, key = { "defer-fail-${it.id}" }) { failure ->
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(shape)
                            .background(colors.dangerTint, shape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        KettuIconView(KettuIcon.AlertCircle, size = 16.dp, tint = colors.dangerStrong)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${failure.title} · ${failure.actionLabel}",
                                style = KettuType.rowTitle.copy(fontSize = 13.5.sp),
                                color = colors.dangerStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = failure.reason,
                                style = KettuType.facts.copy(fontSize = 12.sp),
                                color = colors.dangerStrong,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = KettuStrings.t("Dismiss"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.dangerStrong,
                            modifier = Modifier.clickable { app.overviewStore.dismissDeferredFailure(failure.id) },
                        )
                    }
                }
            }

            // "While you were away" summary card
            if (overviewState.kind == OverviewKind.ALL && !overviewState.editing && awayBatchKey != null) {
                item(key = "overview-away") {
                    OverviewAwayCard(
                        awayDurationMs = overviewState.awayTracker.awayDurationMs ?: 0.0,
                        waitingCount = uniqueWaitingCount,
                        summaryCount = awaySummaryIds.size,
                        onReview = {
                            if (waitingEntries.isNotEmpty()) {
                                app.requests.openSheet()
                            } else {
                                app.overviewStore.setSide(OverviewSide.INBOX)
                            }
                        },
                        onDismiss = { app.overviewStore.dismissAway(awayBatchKey) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }

            // Unified Review queue banner when blocking requests are waiting
            if (!overviewState.editing && waitingEntries.isNotEmpty()) {
                item(key = "overview-review-queue") {
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .kettuCouiPressMotion()
                            .clip(shape)
                            .background(colors.att.copy(alpha = 0.12f), shape)
                            .border(0.5.dp, colors.att.copy(alpha = 0.35f), shape)
                            .clickable(role = Role.Button) { app.requests.openSheet() }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(colors.attDot),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = waitingEntries.size.toString(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = KettuStrings.tf("%d waiting for your review", waitingEntries.size),
                                style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
                                color = colors.ink,
                            )
                            Text(
                                text = KettuStrings.t("Tap to review and answer step by step"),
                                style = KettuType.facts.copy(fontSize = 12.5.sp),
                                color = colors.ink3,
                            )
                        }
                        KettuIconView(KettuIcon.ChevronRight, size = 14.dp, tint = colors.att)
                    }
                }
            }

            // Empty state
            if (isEmpty) {
                item(key = "overview-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 68.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.selected),
                            contentAlignment = Alignment.Center,
                        ) {
                            KettuIconView(KettuIcon.Overview, size = 26.dp, tint = colors.ink3)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (overviewState.kind == OverviewKind.ALL) {
                                KettuStrings.t("Everything is quiet")
                            } else {
                                KettuStrings.t("Nothing active here")
                            },
                            style = KettuType.rowTitle.copy(fontSize = 17.sp),
                            color = colors.ink,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = KettuStrings.t("Running workflows, sessions, and items waiting for you show up here."),
                            style = KettuType.facts,
                            color = colors.ink3,
                        )
                        Spacer(Modifier.height(16.dp))
                        KettuButton(
                            text = if (overviewState.kind == OverviewKind.ALL) {
                                KettuStrings.t("New session")
                            } else {
                                KettuStrings.t("Show all")
                            },
                            style = KettuButtonStyle.Primary,
                            onClick = {
                                if (overviewState.kind == OverviewKind.ALL) {
                                    onNavigate(AppRoute.NewSession())
                                } else {
                                    app.overviewStore.setKind(OverviewKind.ALL)
                                }
                            },
                        )
                    }
                }
            } else {
                // Project-grouped COUI cards
                groups.forEach { group ->
                    val folded = group.id in overviewState.foldedGroups
                    item(key = "group-head-${group.id}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { app.overviewStore.toggleFold(group.id) }
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = group.name,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = group.items.size.toString(),
                                    fontSize = 13.sp,
                                    color = colors.ink3,
                                )
                            }
                            KettuIconView(
                                icon = if (folded) KettuIcon.ChevronRight else KettuIcon.ChevronDown,
                                size = 13.dp,
                                tint = colors.faint,
                            )
                        }
                    }

                    if (!folded) {
                        item(key = "group-card-${group.id}") {
                            val shape = RoundedCornerShape(18.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(shape)
                                    .background(colors.card, shape)
                                    .border(0.5.dp, colors.lineSubtle, shape),
                            ) {
                                group.items.forEachIndexed { idx, workItem ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = colors.lineSubtle,
                                            modifier = Modifier.padding(start = 52.dp),
                                        )
                                    }
                                    OverviewWorkRow(
                                        app = app,
                                        item = workItem,
                                        expandedFlow = overviewState.kind == OverviewKind.WORKFLOW,
                                        editing = overviewState.editing,
                                        selected = workItem.id in overviewState.selectedIds,
                                        showHost = hosts.size > 1,
                                        onToggleSelect = { app.overviewStore.toggleSelected(workItem.id) },
                                        onOpen = { openWorkItem(workItem, onNavigate) },
                                        onStop = {
                                            if (workItem.task != null) {
                                                pendingStopWorkflow = workItem
                                            } else {
                                                scope.launch {
                                                    workItem.toBatchTarget()?.let { target ->
                                                        app.overviewStore.executeBatchStop(listOf(target))
                                                    }
                                                }
                                            }
                                        },
                                        onResume = {
                                            val sid = workItem.session?.id ?: return@OverviewWorkRow
                                            scope.launch {
                                                runCatching {
                                                    workItem.host.client.queue(
                                                        sid,
                                                        listOf(UserContent.Text(KettuStrings.t("Continue"))),
                                                        requestId = UUID.randomUUID().toString(),
                                                    )
                                                }.onFailure {
                                                    app.showToast(failureWords(it, workItem.hostName))
                                                }
                                            }
                                        },
                                        onArchive = {
                                            scope.launch {
                                                workItem.toBatchTarget()?.let { target ->
                                                    app.overviewStore.executeBatchArchive(listOf(target))
                                                }
                                            }
                                        },
                                        onNavigate = onNavigate,
                                    )
                                }
                            }
                        }
                    }
                }

                // Quiet sessions under Sessions filter
                if (idleItems.isNotEmpty()) {
                    item(key = "quiet-sessions-header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = KettuStrings.t("Quiet sessions"),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ink2,
                            )
                            Text(
                                text = idleItems.size.toString(),
                                fontSize = 13.sp,
                                color = colors.ink3,
                            )
                        }
                    }
                    item(key = "quiet-sessions-card") {
                        val shape = RoundedCornerShape(18.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .alpha(0.8f)
                                .clip(shape)
                                .background(colors.card, shape)
                                .border(0.5.dp, colors.lineSubtle, shape),
                        ) {
                            idleItems.forEachIndexed { idx, workItem ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = colors.lineSubtle,
                                        modifier = Modifier.padding(start = 52.dp),
                                    )
                                }
                                OverviewWorkRow(
                                    app = app,
                                    item = workItem,
                                    expandedFlow = false,
                                    editing = overviewState.editing,
                                    selected = workItem.id in overviewState.selectedIds,
                                    showHost = hosts.size > 1,
                                    onToggleSelect = { app.overviewStore.toggleSelected(workItem.id) },
                                    onOpen = { openWorkItem(workItem, onNavigate) },
                                    onStop = {},
                                    onResume = {},
                                    onArchive = {
                                        scope.launch {
                                            workItem.toBatchTarget()?.let { target ->
                                                app.overviewStore.executeBatchArchive(listOf(target))
                                            }
                                        }
                                    },
                                    onNavigate = onNavigate,
                                )
                            }
                        }
                    }
                }

                // Quiet projects summary footer in All mode
                if (overviewState.kind == OverviewKind.ALL && projected.quietProjects > 0) {
                    item(key = "quiet-projects-footer") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { app.overviewStore.setKind(OverviewKind.SESSION) }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (projected.quietProjects == 1) {
                                    KettuStrings.t("1 other project is quiet")
                                } else {
                                    KettuStrings.tf("%d other projects are quiet", projected.quietProjects)
                                },
                                style = KettuType.facts.copy(fontSize = 14.sp),
                                color = colors.ink3,
                                modifier = Modifier.weight(1f),
                            )
                            KettuIconView(KettuIcon.ChevronRight, size = 13.dp, tint = colors.faint)
                        }
                    }
                }
            }
        }
    }
}

private fun openWorkItem(item: OverviewWorkItem, onNavigate: (AppRoute) -> Unit) {
    when (val p = item.payload) {
        is OverviewWorkPayload.Workflow -> onNavigate(AppRoute.Task(TaskRef(item.host.id, p.task.id)))
        is OverviewWorkPayload.Session -> {
            val bot = p.bot
            if (bot != null && p.summary.isBotMain) {
                onNavigate(AppRoute.BotChat(item.host.id, bot.id))
            } else {
                onNavigate(AppRoute.Session(SessionRef(item.host.id, p.summary.id)))
            }
        }
        is OverviewWorkPayload.RoutineItem -> onNavigate(AppRoute.RoutineDetail(item.host.id, p.routine.id))
        is OverviewWorkPayload.InboxHandOff -> {
            val t = p.thread
            if (t.sender.kind == AgentInboxSenderKind.BOT) {
                onNavigate(AppRoute.BotChat(t.hostId, t.sender.id))
            } else {
                onNavigate(
                    AppRoute.InboxDetail(
                        hostId = t.hostId,
                        senderKind = t.sender.kind.rawValue,
                        senderId = t.sender.id,
                        itemId = t.latest.id,
                        sessionId = t.latest.sessionId,
                    ),
                )
            }
        }
    }
}

@Composable
private fun OverviewKindFilterBar(
    counts: Map<OverviewKind, Int>,
    selected: OverviewKind,
    onSelect: (OverviewKind) -> Unit,
) {
    val colors = Palette.colors
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(OverviewKind.entries, key = { it.rawValue }) { kind ->
            val count = counts[kind] ?: 0
            val active = selected == kind
            val label = when (kind) {
                OverviewKind.ALL -> KettuStrings.t("All")
                OverviewKind.WORKFLOW -> KettuStrings.t("Workflows")
                OverviewKind.SESSION -> KettuStrings.t("Sessions")
                OverviewKind.BOT -> KettuStrings.t("Bots")
                OverviewKind.ROUTINE -> KettuStrings.t("Routines")
            }
            Row(
                modifier = Modifier
                    .kettuCouiPressMotion()
                    .clip(CircleShape)
                    .background(if (active) colors.ink else colors.card)
                    .border(0.5.dp, if (active) Color.Transparent else colors.lineSubtle, CircleShape)
                    .clickable(role = Role.Tab) { onSelect(kind) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 13.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) colors.app else colors.ink2,
                    maxLines = 1,
                )
                if (count > 0 && kind != OverviewKind.ALL) {
                    Text(
                        text = count.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (active) colors.app.copy(alpha = 0.78f) else colors.ink3,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewAwayCard(
    awayDurationMs: Double,
    waitingCount: Int,
    summaryCount: Int,
    onReview: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val minutes = (awayDurationMs / 60_000.0).toInt().coerceAtLeast(1)
    val durationText = if (minutes >= 60) {
        KettuStrings.tf("%d h", minutes / 60)
    } else {
        KettuStrings.tf("%d min", minutes)
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card, shape)
            .border(0.5.dp, colors.lineSubtle, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = KettuStrings.tf("While you were away (%@)", durationText),
            style = KettuType.rowTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = colors.ink,
        )
        val details = buildList {
            if (waitingCount > 0) add(KettuStrings.tf("%d waiting for you", waitingCount))
            if (summaryCount > 0) add(KettuStrings.tf("%d new updates", summaryCount))
        }.joinToString(" · ")
        if (details.isNotEmpty()) {
            Text(
                text = details,
                style = KettuType.facts.copy(fontSize = 13.5.sp),
                color = colors.ink2,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KettuButton(
                text = KettuStrings.t("Review"),
                style = KettuButtonStyle.Primary,
                onClick = onReview,
            )
            KettuButton(
                text = KettuStrings.t("Got it"),
                style = KettuButtonStyle.Subtle,
                onClick = onDismiss,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OverviewWorkRow(
    app: AppModel,
    item: OverviewWorkItem,
    expandedFlow: Boolean,
    editing: Boolean,
    selected: Boolean,
    showHost: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    onResume: () -> Unit,
    onArchive: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    val colors = Palette.colors
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    val anchor = rememberCouiMenuAnchor()

    val statusColor = when (item.bucket) {
        OverviewBucket.WAITING -> colors.att
        OverviewBucket.STOPPED -> colors.dangerStrong
        OverviewBucket.RUNNING -> colors.control
        OverviewBucket.DONE_UNREAD -> colors.ink2
        OverviewBucket.IDLE -> colors.ink3
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .couiMenuAnchor(anchor)
            .combinedClickable(
                onClick = { if (editing) onToggleSelect() else onOpen() },
                onLongClick = { if (!editing) menuOpen = true },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (editing) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.control else Color.Transparent)
                            .border(1.5.dp, if (selected) colors.control else colors.line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            KettuIconView(KettuIcon.Check, size = 12.dp, tint = Color.White)
                        }
                    }
                } else {
                    OverviewLeadingGlyph(item)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.title,
                            style = KettuType.rowTitle.copy(
                                fontSize = 15.sp,
                                fontWeight = if (item.unread || item.bucket == OverviewBucket.WAITING) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        item.stepProgress?.let { (cur, total) ->
                            Text(
                                text = "$cur/$total",
                                style = KettuType.facts.copy(fontSize = 12.sp),
                                color = colors.ink3,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    val subline = listOfNotNull(
                        item.activityLine,
                        item.hostName.takeIf { showHost && it.isNotBlank() },
                    ).joinToString(" · ")
                    Text(
                        text = subline,
                        style = KettuType.facts.copy(fontSize = 12.5.sp),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!editing && item.canResume) {
                    KettuButton(
                        text = KettuStrings.t("Resume"),
                        style = KettuButtonStyle.Subtle,
                        onClick = onResume,
                    )
                } else if (!editing) {
                    when (item.bucket) {
                        OverviewBucket.RUNNING -> CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.8.dp,
                            color = colors.control,
                        )
                        OverviewBucket.WAITING -> Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.attDot),
                        )
                        else -> KettuIconView(KettuIcon.ChevronRight, size = 13.dp, tint = colors.faint)
                    }
                }
            }

            // Inline horizontal workflow flowchart + quick stuck-step recovery actions
            val task = item.task
            if (task != null && task.steps.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                OverviewHorizontalFlowchart(
                    task = task,
                    expanded = expandedFlow,
                    onStepClick = { step ->
                        onNavigate(AppRoute.Task(TaskRef(item.host.id, task.id), stepId = step.id))
                    },
                )
                val stuckStep = task.steps.firstOrNull { it.state == StepState.ERROR }
                if (!editing && stuckStep != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KettuButton(
                            text = KettuStrings.t("Extend limit"),
                            style = KettuButtonStyle.Subtle,
                            onClick = {
                                scope.launch {
                                    app.overviewStore.extendSendBackLimit(item.host, task.id, stuckStep.id)
                                        .onFailure {
                                            app.showToast(failureWords(it, item.hostName))
                                        }
                                }
                            },
                        )
                        KettuButton(
                            text = KettuStrings.t("Skip step"),
                            style = KettuButtonStyle.Subtle,
                            onClick = {
                                scope.launch {
                                    app.overviewStore.skipWorkflowStep(item.host, task.id, stuckStep.id, skip = true)
                                        .onFailure {
                                            app.showToast(failureWords(it, item.hostName))
                                        }
                                }
                            },
                        )
                    }
                }
            }
        }

        val menuItems = buildList {
            add(
                KettuCouiMenuItem(
                    id = "ov:open:${item.id}",
                    label = KettuStrings.t("Open"),
                    icon = KettuIcon.External,
                    onClick = {
                        menuOpen = false
                        onOpen()
                    },
                ),
            )
            if (item.canResume) {
                add(
                    KettuCouiMenuItem(
                        id = "ov:resume:${item.id}",
                        label = KettuStrings.t("Resume"),
                        icon = KettuIcon.Play,
                        onClick = {
                            menuOpen = false
                            onResume()
                        },
                    ),
                )
            }
            if (item.canStop) {
                add(
                    KettuCouiMenuItem(
                        id = "ov:stop:${item.id}",
                        label = KettuStrings.t("Stop"),
                        icon = KettuIcon.StopCircle,
                        isDestructive = true,
                        onClick = {
                            menuOpen = false
                            onStop()
                        },
                    ),
                )
            }
            if (item.canArchive) {
                add(
                    KettuCouiMenuItem(
                        id = "ov:archive:${item.id}",
                        label = KettuStrings.t("Archive"),
                        icon = KettuIcon.Archive,
                        onClick = {
                            menuOpen = false
                            onArchive()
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

@Composable
private fun OverviewLeadingGlyph(item: OverviewWorkItem) {
    val colors = Palette.colors
    when (val p = item.payload) {
        is OverviewWorkPayload.Workflow -> WorkflowSegmentedRing(
            steps = p.task.toSegmentStates(),
            size = 26.dp,
            strokeWidth = 2.5.dp,
        )
        is OverviewWorkPayload.Session -> {
            if (p.bot != null) {
                BotAvatarView(
                    avatar = p.bot.avatar,
                    name = p.bot.name,
                    size = 28.dp,
                    host = item.host,
                    botId = p.bot.id,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.selected),
                    contentAlignment = Alignment.Center,
                ) {
                    AgentMark(agentId = p.summary.agentId, size = 17.dp)
                }
            }
        }
        is OverviewWorkPayload.RoutineItem -> Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (item.bucket == OverviewBucket.STOPPED) colors.dangerTint else colors.selected),
            contentAlignment = Alignment.Center,
        ) {
            KettuIconView(
                KettuIcon.Routines,
                size = 15.dp,
                tint = if (item.bucket == OverviewBucket.STOPPED) colors.dangerStrong else colors.ink2,
            )
        }
        is OverviewWorkPayload.InboxHandOff -> Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.att.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            KettuIconView(KettuIcon.Inbox, size = 15.dp, tint = colors.att)
        }
    }
}
