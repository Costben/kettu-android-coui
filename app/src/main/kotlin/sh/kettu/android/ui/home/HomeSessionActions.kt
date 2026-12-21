package sh.kettu.android.ui.home

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import sh.kettu.android.ui.common.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.SessionPanelKind
import sh.kettu.android.app.SessionRef
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.bots.BotAvatarView
import sh.kettu.android.ui.common.AlertDialog
import sh.kettu.android.ui.common.DotMatrix
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuCouiMoreMenu
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCard
import sh.kettu.android.ui.common.ModalBottomSheet
import sh.kettu.android.ui.common.SessionIdCopyActions
import sh.kettu.android.ui.common.copyResumeCommandToClipboard
import sh.kettu.android.ui.common.copySessionIdToClipboard
import sh.kettu.android.ui.projects.ProjectRpcActions
import sh.kettu.kit.client.runningWork
import sh.kettu.kit.model.BotRequestStatus
import sh.kettu.kit.model.Project
import sh.kettu.kit.model.RunningWork
import sh.kettu.kit.model.SessionSort
import sh.kettu.kit.model.SessionSummary

/** Request payload for confirming archive of a session that has running sub-sessions. */
internal data class ArchiveSessionAsk(
    val host: HostModel,
    val summary: SessionSummary,
    val kids: List<SessionSummary>,
)

/**
 * Resolves whether archiving [summary] requires confirmation (any descendant user sub-session
 * is currently working), or archives directly with an Undo toast.
 */
internal fun handleArchiveSessionRequest(
    app: AppModel,
    host: HostModel,
    summary: SessionSummary,
    onAsk: (ArchiveSessionAsk) -> Unit,
) {
    val kids = ProjectRpcActions.userSubSessionsOf(host.state.value, summary.id)
    if (kids.any { it.isWorking }) {
        onAsk(ArchiveSessionAsk(host = host, summary = summary, kids = kids))
    } else {
        archiveSessionWithUndo(app = app, host = host, summary = summary, cascadeChildren = true)
    }
}

/** Archives [summary] and shows an Undo toast. */
internal fun archiveSessionWithUndo(
    app: AppModel,
    host: HostModel,
    summary: SessionSummary,
    cascadeChildren: Boolean,
) {
    host.archiveSession(summary.id, cascadeChildren = cascadeChildren)
    app.showToast(
        message = KettuStrings.t("Archived"),
        actionLabel = KettuStrings.t("Undo"),
        onAction = { host.unarchiveSession(summary.id) },
    )
}

/**
 * Full session long-press menu:
 * Stop (while running), Pin/Unpin (top-level), Mark as read/unread, Rename…, Mute/Unmute
 * notifications, Fork, New sub-session, Pull request #N, Copy resume command, Copy session ID,
 * Archive (or Archive all + Archive only this session), and Delete….
 */
@Composable
internal fun rememberHomeSessionContextMenuItems(
    app: AppModel,
    host: HostModel,
    session: SessionSummary,
    hasKids: Boolean,
    online: Boolean,
    onNavigate: (AppRoute) -> Unit,
    onPinToggle: () -> Unit,
    onMarkReadToggle: () -> Unit,
    onRename: () -> Unit,
    onArchiveAll: () -> Unit,
    onArchiveOnlyThis: () -> Unit,
    onDelete: () -> Unit,
): List<KettuCouiMenuItem> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMuted = remember(host.cachedNotificationChoices.muted, session.id) {
        session.id in host.cachedNotificationChoices.muted
    }
    val copyActions = remember(session) { SessionIdCopyActions.contextActionsFor(session) }

    return buildList {
        var needsDivider = false
        if (session.isWorking) {
            add(
                KettuCouiMenuItem(
                    id = "stop",
                    label = KettuStrings.t("Stop"),
                    icon = KettuIcon.Stop,
                    enabled = online,
                    onClick = {
                        scope.launch {
                            runCatching { host.client.cancel(session.id) }
                                .onFailure { host.reportActionError(it.message) }
                        }
                    },
                ),
            )
            needsDivider = true
        }

        if (session.parentId == null) {
            add(
                KettuCouiMenuItem(
                    id = "pin",
                    label = if (session.isPinned) KettuStrings.t("Unpin") else KettuStrings.t("Pin"),
                    icon = if (session.isPinned) KettuIcon.Unpin else KettuIcon.Pin,
                    enabled = online,
                    dividerBefore = needsDivider,
                    onClick = onPinToggle,
                ),
            )
            needsDivider = false
        }

        add(
            KettuCouiMenuItem(
                id = "read",
                label = if (session.isUnread) KettuStrings.t("Mark as read") else KettuStrings.t("Mark as unread"),
                icon = if (session.isUnread) KettuIcon.Circle else KettuIcon.Inbox,
                enabled = online,
                dividerBefore = needsDivider,
                onClick = onMarkReadToggle,
            ),
        )

        add(
            KettuCouiMenuItem(
                id = "rename",
                label = KettuStrings.t("Rename…"),
                icon = KettuIcon.Edit,
                enabled = online,
                onClick = onRename,
            ),
        )

        add(
            KettuCouiMenuItem(
                id = "mute",
                label = if (isMuted) KettuStrings.t("Unmute notifications") else KettuStrings.t("Mute notifications"),
                icon = if (isMuted) KettuIcon.Bell else KettuIcon.BellOff,
                enabled = online,
                onClick = {
                    scope.launch {
                        ProjectRpcActions.setSessionMuted(host, session.id, !isMuted)
                            .onSuccess { mutedNow ->
                                app.showToast(
                                    if (mutedNow) KettuStrings.t("Notifications muted") else KettuStrings.t("Notifications unmuted"),
                                )
                            }
                            .onFailure { host.reportActionError(it.message) }
                    }
                },
            ),
        )

        add(
            KettuCouiMenuItem(
                id = "fork",
                label = KettuStrings.t("Fork"),
                icon = KettuIcon.GitFork,
                enabled = online,
                dividerBefore = true,
                onClick = {
                    scope.launch {
                        runCatching { host.client.fork(session.id) }
                            .onSuccess { forked ->
                                host.refreshAll()
                                onNavigate(AppRoute.Session(SessionRef(host.id, forked.id)))
                            }
                            .onFailure { host.reportActionError(it.message) }
                    }
                },
            ),
        )

        add(
            KettuCouiMenuItem(
                id = "subsession",
                label = KettuStrings.t("New sub-session"),
                icon = KettuIcon.Subsession,
                enabled = online,
                onClick = { onNavigate(AppRoute.NewSubSession(SessionRef(host.id, session.id))) },
            ),
        )

        if (copyActions.hasAnyAction) {
            var copyDivider = true
            if (copyActions.hasPullRequest) {
                val prUrl = copyActions.pullRequestUrl!!
                val prNumber = copyActions.pullRequestNumber!!
                add(
                    KettuCouiMenuItem(
                        id = "pr",
                        label = KettuStrings.tf("Pull request #%@", prNumber.toString()),
                        icon = KettuIcon.Pr,
                        dividerBefore = copyDivider,
                        onClick = {
                            runCatching {
                                CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(prUrl))
                            }
                        },
                    ),
                )
                copyDivider = false
            }
            if (copyActions.hasCopyResumeCommand) {
                val resumeCmd = copyActions.resumeCommand!!
                add(
                    KettuCouiMenuItem(
                        id = "copy_resume",
                        label = KettuStrings.t("Copy resume command"),
                        icon = KettuIcon.Terminal,
                        dividerBefore = copyDivider,
                        onClick = {
                            copyResumeCommandToClipboard(context = context, app = app, resumeCommand = resumeCmd)
                        },
                    ),
                )
                copyDivider = false
            }
            if (copyActions.hasCopySessionId) {
                val copySessionId = copyActions.sessionId!!
                add(
                    KettuCouiMenuItem(
                        id = "copy_id",
                        label = KettuStrings.t("Copy session ID"),
                        icon = KettuIcon.Copy,
                        dividerBefore = copyDivider,
                        onClick = {
                            copySessionIdToClipboard(context = context, app = app, sessionId = copySessionId)
                        },
                    ),
                )
            }
        }

        var archiveDivider = true
        if (session.parentId == null) {
            if (hasKids) {
                add(
                    KettuCouiMenuItem(
                        id = "archive_all",
                        label = KettuStrings.t("Archive all"),
                        icon = KettuIcon.Archive,
                        enabled = online,
                        dividerBefore = archiveDivider,
                        onClick = onArchiveAll,
                    ),
                )
                archiveDivider = false
                add(
                    KettuCouiMenuItem(
                        id = "archive_only",
                        label = KettuStrings.t("Archive only this session"),
                        icon = KettuIcon.Doc,
                        enabled = online,
                        onClick = onArchiveOnlyThis,
                    ),
                )
            } else {
                add(
                    KettuCouiMenuItem(
                        id = "archive",
                        label = KettuStrings.t("Archive"),
                        icon = KettuIcon.Archive,
                        enabled = online,
                        dividerBefore = archiveDivider,
                        onClick = onArchiveAll,
                    ),
                )
                archiveDivider = false
            }
        }

        add(
            KettuCouiMenuItem(
                id = "delete",
                label = KettuStrings.t("Delete…"),
                icon = KettuIcon.Trash,
                isDestructive = true,
                enabled = online,
                dividerBefore = archiveDivider,
                onClick = onDelete,
            ),
        )
    }
}

/**
 * Confirmation bottom sheet shown before archiving a session whose sub-sessions are still running
 * (1:1 parity with iOS `ArchiveSheet`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArchiveSessionConfirmSheet(
    ask: ArchiveSessionAsk,
    app: AppModel,
    onDismiss: () -> Unit,
) {
    val colors = Palette.colors
    var workById by remember(ask.summary.id) { mutableStateOf<Map<String, RunningWork>>(emptyMap()) }

    LaunchedEffect(ask.summary.id, ask.kids) {
        val ids = ask.kids.map { it.id }
        if (ids.isEmpty()) return@LaunchedEffect
        val list = runCatching { ask.host.client.runningWork(ids) }.getOrNull().orEmpty()
        workById = list.associateBy { it.sessionId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.desk,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = KettuStrings.tf("Archive “%@”?", ask.summary.displayTitle),
                style = KettuType.navTitle.copy(fontSize = 20.sp),
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = KettuStrings.tf("It has %lld sub-sessions:", ask.kids.size),
                style = KettuType.facts.copy(fontSize = 14.5.sp),
                color = colors.ink2,
            )

            KettuCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 14.dp,
                padding = PaddingValues(0.dp),
            ) {
                ask.kids.forEachIndexed { idx, kid ->
                    if (idx > 0) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)
                    }
                    val rw = workById[kid.id]
                    val hasWork = rw != null && (
                        rw.turn || rw.waiting > 0 || rw.commands.isNotEmpty() ||
                            rw.tasks.isNotEmpty() || rw.subagents.isNotEmpty()
                        )
                    val live = kid.isWorking || hasWork
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AgentMark(agentId = kid.agentId, size = 18.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = kid.displayTitle,
                                style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val detail = buildRunningWorkDetail(rw, kid.isWorking)
                            if (detail != null) {
                                Text(
                                    text = detail,
                                    style = KettuType.tag,
                                    color = if (live) colors.att else colors.ink3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (live) {
                            DotMatrix(size = 12.dp, color = colors.fox, animated = true)
                        }
                    }
                }
            }

            // Amber warning banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.warningTint)
                    .border(0.5.dp, colors.warning.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KettuIconView(icon = KettuIcon.Alert, size = 16.dp, tint = colors.warning)
                Text(
                    text = KettuStrings.t("Archiving all stops running sub-sessions."),
                    style = KettuType.facts,
                    color = colors.ink,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KettuButton(
                    text = KettuStrings.t("Archive only this"),
                    style = KettuButtonStyle.Subtle,
                    onClick = {
                        archiveSessionWithUndo(app, ask.host, ask.summary, cascadeChildren = false)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            archiveSessionWithUndo(app, ask.host, ask.summary, cascadeChildren = true)
                            onDismiss()
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.danger,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = KettuStrings.t("Stop and archive all"),
                            style = KettuType.button.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                }
                KettuButton(
                    text = KettuStrings.t("Cancel"),
                    style = KettuButtonStyle.Ghost,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun buildRunningWorkDetail(rw: RunningWork?, working: Boolean): String? {
    if (rw != null) {
        val parts = mutableListOf<String>()
        if (rw.waiting > 0) parts.add(KettuStrings.tf("%lld waiting", rw.waiting))
        if (rw.turn) parts.add(KettuStrings.t("Running"))
        if (rw.commands.isNotEmpty()) parts.add(rw.commands.first())
        if (rw.subagents.isNotEmpty()) parts.add(KettuStrings.tf("%d sub-agents", rw.subagents.size))
        if (rw.tasks.isNotEmpty()) parts.add(KettuStrings.tf("%d tasks", rw.tasks.size))
        if (parts.isNotEmpty()) return parts.joinToString(" · ")
    }
    return if (working) KettuStrings.t("Running") else null
}

/**
 * Full iOS-parity project context menu for Home project rows (both Project List & Tree modes).
 */
@Composable
internal fun HomeProjectContextMenu(
    item: HomeProject,
    expanded: Boolean,
    showOpenProject: Boolean,
    online: Boolean,
    onDismiss: () -> Unit,
    onOpenProject: () -> Unit,
    onNewSession: () -> Unit,
    onMarkAllRead: () -> Unit,
    onPinToggle: () -> Unit,
    onChangeSessionSort: (SessionSort) -> Unit,
    onEditProject: () -> Unit,
    onWorktreeSettings: () -> Unit,
    onImportSessions: () -> Unit,
    onShowArchived: () -> Unit,
    onOpenPanel: (SessionPanelKind) -> Unit,
    onOpenTerminal: () -> Unit,
    onArchiveProject: () -> Unit,
    onRemoveProject: () -> Unit,
) {
    val colors = Palette.colors
    var sortSubmenuOpen by remember(item.id) { mutableStateOf(false) }

    val projectMenuItems = buildList {
        if (showOpenProject) {
            add(
                KettuCouiMenuItem(
                    id = "open_project",
                    label = KettuStrings.t("Open project"),
                    icon = KettuIcon.FolderOpen,
                    onClick = onOpenProject,
                ),
            )
        }
        add(
            KettuCouiMenuItem(
                id = "new_session",
                label = KettuStrings.t("New session"),
                icon = KettuIcon.NewSession,
                enabled = online && item.project?.missing != true,
                onClick = onNewSession,
            ),
        )
        add(
            KettuCouiMenuItem(
                id = "mark_all_read",
                label = KettuStrings.t("Mark all as read"),
                icon = KettuIcon.CheckDouble,
                enabled = item.hasUnread,
                onClick = onMarkAllRead,
            ),
        )
        if (item.project != null) {
            add(
                KettuCouiMenuItem(
                    id = "pin_project",
                    label = if (item.isPinned) KettuStrings.t("Unpin project") else KettuStrings.t("Pin project"),
                    icon = if (item.isPinned) KettuIcon.Unpin else KettuIcon.Pin,
                    enabled = online,
                    dividerBefore = true,
                    onClick = onPinToggle,
                ),
            )
        }
        add(
            KettuCouiMenuItem(
                id = "sort_by",
                label = KettuStrings.t("Sort by"),
                subtitle = sessionSortLabel(item.currentSessionSort),
                icon = KettuIcon.Sort,
                trailingContent = {
                    KettuIconView(icon = KettuIcon.ChevronRight, size = 14.dp, tint = colors.faint)
                },
                enabled = online,
                dividerBefore = item.project == null,
                onClick = { sortSubmenuOpen = true },
            ),
        )
        if (item.project != null) {
            add(
                KettuCouiMenuItem(
                    id = "edit_project",
                    label = KettuStrings.t("Edit project…"),
                    icon = KettuIcon.Edit,
                    enabled = online,
                    onClick = onEditProject,
                ),
            )
            if (item.project.isRepository) {
                add(
                    KettuCouiMenuItem(
                        id = "worktree_settings",
                        label = KettuStrings.t("Worktree settings…"),
                        icon = KettuIcon.GitFork,
                        enabled = online && !item.project.missing,
                        onClick = onWorktreeSettings,
                    ),
                )
            }
            add(
                KettuCouiMenuItem(
                    id = "import_sessions",
                    label = KettuStrings.t("Import sessions…"),
                    icon = KettuIcon.Download,
                    enabled = online && !item.project.missing,
                    onClick = onImportSessions,
                ),
            )
        }
        if (item.archivedCount > 0) {
            add(
                KettuCouiMenuItem(
                    id = "archived",
                    label = "${KettuStrings.t("Archived sessions")} (${item.archivedCount})",
                    icon = KettuIcon.Archive,
                    onClick = onShowArchived,
                ),
            )
        }
        if (item.project != null) {
            add(
                KettuCouiMenuItem(
                    id = "files",
                    label = KettuStrings.t("Files"),
                    icon = KettuIcon.Folder,
                    enabled = online,
                    dividerBefore = true,
                    onClick = { onOpenPanel(SessionPanelKind.Files) },
                ),
            )
            add(
                KettuCouiMenuItem(
                    id = "changes",
                    label = KettuStrings.t("Changes"),
                    icon = KettuIcon.Branch,
                    enabled = online,
                    onClick = { onOpenPanel(SessionPanelKind.Changes) },
                ),
            )
            if (item.panelSession != null) {
                add(
                    KettuCouiMenuItem(
                        id = "artifacts",
                        label = KettuStrings.t("Artifacts"),
                        icon = KettuIcon.Artifacts,
                        enabled = online,
                        onClick = { onOpenPanel(SessionPanelKind.Artifacts) },
                    ),
                )
                if (item.hostState.terminalAllowed && !item.project.missing) {
                    add(
                        KettuCouiMenuItem(
                            id = "terminal",
                            label = KettuStrings.t("Open in terminal"),
                            icon = KettuIcon.Terminal,
                            enabled = online,
                            onClick = onOpenTerminal,
                        ),
                    )
                }
            }
            add(
                KettuCouiMenuItem(
                    id = "archive_project",
                    label = KettuStrings.t("Archive project…"),
                    icon = KettuIcon.Archive,
                    enabled = online,
                    dividerBefore = true,
                    onClick = onArchiveProject,
                ),
            )
            add(
                KettuCouiMenuItem(
                    id = "remove_project",
                    label = KettuStrings.t("Remove project…"),
                    icon = KettuIcon.Trash,
                    isDestructive = true,
                    enabled = online,
                    onClick = onRemoveProject,
                ),
            )
        }
    }
    KettuCouiMoreMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        items = projectMenuItems,
    )

    if (sortSubmenuOpen) {
        KettuCouiMoreMenu(
            expanded = sortSubmenuOpen,
            onDismissRequest = { sortSubmenuOpen = false },
            showSelectionCheckmark = true,
            items = listOf(
                SessionSort.ACTIVITY to KettuStrings.t("Recent activity"),
                SessionSort.CREATED to KettuStrings.t("Created"),
                SessionSort.NAME to KettuStrings.t("Name"),
                SessionSort.CUSTOM to KettuStrings.t("Custom"),
            ).map { (option, label) ->
                KettuCouiMenuItem(
                    id = option.name,
                    label = label,
                    selected = item.currentSessionSort == option,
                    onClick = { onChangeSessionSort(option) },
                )
            },
        )
    }
}

internal fun sessionSortLabel(sort: SessionSort): String = when (sort) {
    SessionSort.ACTIVITY -> KettuStrings.t("Recent activity")
    SessionSort.CREATED -> KettuStrings.t("Created")
    SessionSort.NAME -> KettuStrings.t("Name")
    SessionSort.CUSTOM -> KettuStrings.t("Custom")
    SessionSort.PIN -> KettuStrings.t("Pinned")
}

/** Confirmation dialog for archiving a project on its host (with Undo toast support). */
@Composable
internal fun ArchiveProjectConfirmDialog(
    app: AppModel,
    host: HostModel,
    project: Project,
    onDismiss: () -> Unit,
    onArchived: () -> Unit = {},
) {
    val colors = Palette.colors
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        containerColor = colors.card,
        title = {
            Text(
                text = KettuStrings.tf("Archive “%@”?", project.name),
                style = KettuType.navTitle,
                color = colors.ink,
            )
        },
        text = {
            Text(
                text = KettuStrings.t("Hides the project and its sessions from Home. Your files on disk stay untouched."),
                style = KettuType.body,
                color = colors.ink2,
            )
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) {
                Text(KettuStrings.t("Cancel"), color = colors.ink2)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !working,
                onClick = {
                    working = true
                    scope.launch {
                        ProjectRpcActions.archiveProject(host, project.path)
                            .onSuccess {
                                working = false
                                onDismiss()
                                onArchived()
                                app.showAsyncToast(
                                    message = KettuStrings.t("Project archived"),
                                    actionLabel = KettuStrings.t("Undo"),
                                    onAction = {
                                        ProjectRpcActions.unarchiveProject(host, project.path)
                                            .onFailure { err ->
                                                app.showToast(
                                                    err.message?.takeIf { it.isNotBlank() }
                                                        ?: KettuStrings.t("Undo failed"),
                                                )
                                            }
                                    },
                                )
                            }
                            .onFailure { err ->
                                working = false
                                host.reportActionError(err.message)
                            }
                    }
                },
            ) {
                if (working) {
                    DotMatrix(size = 13.dp, color = colors.control, animated = true)
                } else {
                    Text(KettuStrings.t("Archive"), color = colors.control)
                }
            }
        },
    )
}

/**
 * Bot long-press peek preview & context actions sheet (opened when holding a Bot tile without
 * dragging it to reorder; no standalone `Edit order` entry).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BotPeekContextSheet(
    item: HomeBotItem,
    onDismiss: () -> Unit,
    onOpenBot: () -> Unit,
    onNewChat: () -> Unit,
    onOpenTasks: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = Palette.colors
    val bot = item.bot
    val hostState = item.hostState
    val online = hostState.effectiveLinkVisual() == HostLinkVisual.Online
    val botRequests = remember(hostState.botRequests, bot.id) {
        hostState.botRequests.filter { it.botId == bot.id }
    }
    val workingReqs = remember(botRequests) {
        botRequests.filter { it.status == BotRequestStatus.Running }
    }
    val queuedReqs = remember(botRequests) {
        botRequests.filter {
            it.status == BotRequestStatus.Queued || it.status == BotRequestStatus.WaitingHost
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.desk,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Peek summary card
            KettuCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                padding = PaddingValues(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BotAvatarView(
                        avatar = bot.avatar,
                        name = bot.name,
                        size = 46.dp,
                        botId = bot.id,
                        host = item.host,
                        status = bot.effectiveStatus,
                        isPrivate = bot.isPrivate,
                        offline = !online,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = bot.name,
                            style = KettuType.navTitle.copy(fontSize = 16.5.sp),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            HostSystemIcon(system = hostState.platform, size = 11.dp, tint = colors.ink3)
                            val meta = listOfNotNull(
                                hostState.name,
                                bot.model?.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                            Text(
                                text = meta,
                                style = KettuType.facts,
                                color = colors.ink3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)
                Spacer(Modifier.height(10.dp))

                when {
                    bot.paused -> {
                        Text(
                            text = KettuStrings.t("Paused"),
                            style = KettuType.facts,
                            color = colors.ink3,
                        )
                    }
                    workingReqs.isNotEmpty() || queuedReqs.isNotEmpty() -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (workingReqs.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DotMatrix(size = 11.dp, color = colors.fox, animated = online)
                                    Text(
                                        text = KettuStrings.tf("%d running", workingReqs.size),
                                        style = KettuType.facts.copy(fontWeight = FontWeight.Medium),
                                        color = colors.ink,
                                    )
                                }
                                workingReqs.take(2).forEach { req ->
                                    Text(
                                        text = req.title.ifBlank { req.prompt },
                                        style = KettuType.facts,
                                        color = colors.ink2,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (queuedReqs.isNotEmpty()) {
                                Text(
                                    text = KettuStrings.tf("%lld queued", queuedReqs.size),
                                    style = KettuType.tag,
                                    color = colors.ink3,
                                )
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = KettuStrings.t("Nothing to do right now"),
                            style = KettuType.facts,
                            color = colors.ink3,
                        )
                    }
                }
            }

            // Action menu card
            KettuCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                padding = PaddingValues(0.dp),
            ) {
                BotPeekActionRow(
                    icon = KettuIcon.Chat,
                    title = KettuStrings.t("Open Bot"),
                    enabled = true,
                    onClick = {
                        onDismiss()
                        onOpenBot()
                    },
                )
                HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle, modifier = Modifier.padding(start = 46.dp))
                BotPeekActionRow(
                    icon = KettuIcon.NewSession,
                    title = KettuStrings.t("New chat"),
                    enabled = online,
                    onClick = {
                        onDismiss()
                        onNewChat()
                    },
                )
                HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle, modifier = Modifier.padding(start = 46.dp))
                BotPeekActionRow(
                    icon = KettuIcon.TaskDaily,
                    title = KettuStrings.t("Tasks"),
                    enabled = true,
                    onClick = {
                        onDismiss()
                        onOpenTasks()
                    },
                )
                HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle, modifier = Modifier.padding(start = 46.dp))
                BotPeekActionRow(
                    icon = if (bot.paused) KettuIcon.Play else KettuIcon.Pause,
                    title = if (bot.paused) KettuStrings.t("Resume") else KettuStrings.t("Pause"),
                    enabled = online,
                    onClick = {
                        onDismiss()
                        onTogglePause()
                    },
                )
                HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle, modifier = Modifier.padding(start = 46.dp))
                BotPeekActionRow(
                    icon = KettuIcon.Settings,
                    title = KettuStrings.t("Bot settings"),
                    enabled = online,
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                )
            }
        }
    }
}

@Composable
private fun BotPeekActionRow(
    icon: KettuIcon,
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = Palette.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KettuIconView(icon = icon, size = 18.dp, tint = colors.ink)
        Text(
            text = title,
            style = KettuType.rowTitle.copy(fontSize = 15.sp),
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
    }
}
