package sh.kettu.android.ui.home

import android.net.Uri
import android.text.format.DateUtils
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.SessionRef
import sh.kettu.android.app.formatModelChoiceLabel
import sh.kettu.android.app.runCatchingActive
import sh.kettu.android.app.shouldApplyDeferredNavigation
import sh.kettu.android.app.words
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.ActionButton
import sh.kettu.android.ui.common.ActionKind
import sh.kettu.android.ui.common.ActionSize
import sh.kettu.android.ui.common.Bubble
import sh.kettu.android.ui.common.HorizontalDivider
import sh.kettu.android.ui.common.KettuCouiDialog
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuDrawer
import sh.kettu.android.ui.common.LastTouch
import sh.kettu.android.ui.common.LocalPutAway
import sh.kettu.android.ui.common.PinMenuDropdownEntry
import sh.kettu.android.ui.common.PopAnchor
import sh.kettu.android.ui.common.SessionIdCopyActions
import sh.kettu.android.ui.common.TypingDotsCapsule
import sh.kettu.android.ui.common.collectSliceAsState
import sh.kettu.android.ui.common.copyResumeCommandToClipboard
import sh.kettu.android.ui.common.copySessionIdToClipboard
import sh.kettu.android.ui.common.rememberLast
import sh.kettu.android.ui.projects.ProjectRpcActions
import sh.kettu.kit.client.runningWork
import sh.kettu.kit.model.PinMenuSpec
import sh.kettu.kit.model.PinPlace
import sh.kettu.kit.model.PinScope
import sh.kettu.kit.model.PinTargetKind
import sh.kettu.kit.model.Project
import sh.kettu.kit.model.RunningWork
import sh.kettu.kit.model.SessionSummary
import sh.kettu.kit.model.buildPinMenuSpec

/** Request payload for confirming archive of a session that has running sub-sessions. */
internal data class ArchiveSessionAsk(
    val host: HostModel,
    val summary: SessionSummary,
    val kids: List<SessionSummary>,
    /** Where it hangs from in a split layout. */
    val at: PopAnchor = LastTouch.anchor(),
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
    if (kids.any { it.hasOpenTurn }) {
        onAsk(ArchiveSessionAsk(host = host, summary = summary, kids = kids))
    } else {
        app.archive(host, summary)
    }
}

/** Archives [summary] (clearing any pin) and shows an Undo toast that restores the pin place. */
internal fun archiveSessionWithUndo(
    app: AppModel,
    host: HostModel,
    summary: SessionSummary,
    cascadeChildren: Boolean,
) {
    host.archiveSession(
        sessionId = summary.id,
        cascadeChildren = cascadeChildren,
        showUndoToast = true,
    )
}

/**
 * COUI menu-item variant of [HomeSessionContextMenuItems] for pages using `KettuCouiMoreMenu`.
 */
@Composable
internal fun rememberHomeSessionContextMenuItems(
    app: AppModel,
    host: HostModel,
    session: SessionSummary,
    hasKids: Boolean,
    online: Boolean,
    showComputerPlace: Boolean,
    onNavigate: (AppRoute) -> Unit,
    onOpenPinPlaces: () -> Unit,
    onPinDirect: (PinPlace?) -> Unit,
    onMarkReadToggle: () -> Unit,
    onRename: () -> Unit,
    onArchiveAll: () -> Unit,
    onArchiveOnlyThis: () -> Unit,
    onDelete: () -> Unit,
): List<KettuCouiMenuItem> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hostState = host.state.value
    val isMuted = host.knownNotificationChoices?.let { session.id in it.muted }
    val copyActions = remember(session) { SessionIdCopyActions.contextActionsFor(session) }
    val canPin = session.parentId == null && !session.isBotWork && !session.isBotMain
    val pinSpec = remember(
        canPin,
        session.pinnedAt,
        session.pinScope,
        session.scratch,
        showComputerPlace,
        hostState.supportsSidebarPins,
    ) {
        if (!canPin) {
            null
        } else {
            buildPinMenuSpec(
                kind = if (session.scratch) PinTargetKind.SCRATCH_SESSION else PinTargetKind.SESSION,
                isPinned = session.isPinned,
                rawScope = session.pinScope,
                showComputerPlace = showComputerPlace,
                hostSupportsSidebarPins = hostState.supportsSidebarPins,
            )
        }
    }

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
                                .onFailure { host.reportActionError(it) }
                        }
                    },
                ),
            )
            needsDivider = true
        }

        when (pinSpec) {
            is PinMenuSpec.PlainToggle -> {
                add(
                    KettuCouiMenuItem(
                        id = "pin",
                        label = if (pinSpec.isPinned) KettuStrings.t("Unpin") else KettuStrings.t("Pin"),
                        icon = if (pinSpec.isPinned) KettuIcon.Unpin else KettuIcon.Pin,
                        enabled = online,
                        dividerBefore = needsDivider,
                        onClick = { onPinDirect(if (pinSpec.isPinned) null else pinSpec.targetPlace) },
                    ),
                )
                needsDivider = false
            }
            is PinMenuSpec.Places -> {
                add(
                    KettuCouiMenuItem(
                        id = "pin",
                        label = KettuStrings.t("Pin"),
                        icon = KettuIcon.Pin,
                        enabled = online,
                        dividerBefore = needsDivider,
                        onClick = onOpenPinPlaces,
                    ),
                )
                needsDivider = false
            }
            null -> Unit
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

        if (isMuted != null) {
            add(
                KettuCouiMenuItem(
                    id = "mute",
                    label = if (isMuted) KettuStrings.t("Unmute notifications") else KettuStrings.t("Mute notifications"),
                    icon = if (isMuted) KettuIcon.Bell else KettuIcon.BellOff,
                    enabled = online,
                    onClick = {
                        scope.launch {
                            host.setSessionMuted(session.id, !isMuted)
                                .onSuccess {
                                    app.showToast(
                                        if (isMuted) KettuStrings.t("Notifications unmuted") else KettuStrings.t("Notifications muted"),
                                    )
                                }
                                .onFailure { host.reportActionError(it) }
                        }
                    },
                ),
            )
        }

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
                            .onFailure { host.reportActionError(it) }
                    }
                },
            ),
        )

        add(
            KettuCouiMenuItem(
                id = "new_subsession",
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
                        id = "pull_request",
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
                        onClick = { copyResumeCommandToClipboard(context = context, app = app, resumeCommand = resumeCmd) },
                    ),
                )
                copyDivider = false
            }
            if (copyActions.hasCopySessionId) {
                val copySessionId = copyActions.sessionId!!
                add(
                    KettuCouiMenuItem(
                        id = "copy_session_id",
                        label = KettuStrings.t("Copy session ID"),
                        icon = KettuIcon.Copy,
                        dividerBefore = copyDivider,
                        onClick = { copySessionIdToClipboard(context = context, app = app, sessionId = copySessionId) },
                    ),
                )
            }
        }

        var tailDivider = true
        if (session.parentId == null) {
            if (hasKids) {
                add(
                    KettuCouiMenuItem(
                        id = "archive_all",
                        label = KettuStrings.t("Archive all"),
                        icon = KettuIcon.Archive,
                        enabled = online,
                        dividerBefore = tailDivider,
                        onClick = onArchiveAll,
                    ),
                )
                add(
                    KettuCouiMenuItem(
                        id = "archive_only_this",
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
                        dividerBefore = tailDivider,
                        onClick = onArchiveAll,
                    ),
                )
            }
            tailDivider = false
        }

        add(
            KettuCouiMenuItem(
                id = "delete",
                label = KettuStrings.t("Delete…"),
                icon = KettuIcon.Trash,
                enabled = online,
                isDestructive = true,
                dividerBefore = tailDivider,
                onClick = onDelete,
            ),
        )
    }
}

/**
 * Full session long-press menu items for `DropdownMenu` callers (e.g. `HomePinnedSection`).
 */
@Composable
internal fun ColumnScope.HomeSessionContextMenuItems(
    app: AppModel,
    host: HostModel,
    session: SessionSummary,
    hasKids: Boolean,
    online: Boolean,
    showComputerPlace: Boolean,
    onDismiss: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onOpenPinPlaces: () -> Unit,
    onPinDirect: (PinPlace?) -> Unit,
    onMarkReadToggle: () -> Unit,
    onRename: () -> Unit,
    onArchiveAll: () -> Unit,
    onArchiveOnlyThis: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = Palette.colors
    val context = LocalContext.current
    val hostState = host.state.value
    val isMuted = host.knownNotificationChoices?.let { session.id in it.muted }
    val copyActions = remember(session) { SessionIdCopyActions.contextActionsFor(session) }
    val canPin = session.parentId == null && !session.isBotWork && !session.isBotMain
    val pinSpec = remember(
        canPin,
        session.pinnedAt,
        session.pinScope,
        session.scratch,
        showComputerPlace,
        hostState.supportsSidebarPins,
    ) {
        if (!canPin) {
            null
        } else {
            buildPinMenuSpec(
                kind = if (session.scratch) PinTargetKind.SCRATCH_SESSION else PinTargetKind.SESSION,
                isPinned = session.isPinned,
                rawScope = session.pinScope,
                showComputerPlace = showComputerPlace,
                hostSupportsSidebarPins = hostState.supportsSidebarPins,
            )
        }
    }

    if (session.hasOpenTurn) {
        DropdownMenuItem(
            text = { Text(KettuStrings.t("Stop"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
            leadingIcon = { KettuIconView(icon = KettuIcon.Stop, size = 16.dp, tint = colors.ink) },
            enabled = online,
            onClick = {
                onDismiss()
                app.launchPersistentAction {
                    runCatchingActive { host.client.cancel(session.id) }
                        .onFailure { host.reportActionError(it) }
                }
            },
        )
        HorizontalDivider(thickness = 0.5.dp, color = colors.line)
    }

    if (pinSpec != null) {
        PinMenuDropdownEntry(
            spec = pinSpec,
            enabled = online,
            onDismissParent = onDismiss,
            onOpenPlaces = onOpenPinPlaces,
            onPickPlace = { place -> onPinDirect(place) },
            onUnpin = { onPinDirect(null) },
        )
    }

    DropdownMenuItem(
        text = {
            Text(
                text = if (session.isUnread) KettuStrings.t("Mark as read") else KettuStrings.t("Mark as unread"),
                style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
                color = colors.ink,
            )
        },
        leadingIcon = {
            KettuIconView(
                icon = if (session.isUnread) KettuIcon.Circle else KettuIcon.Inbox,
                size = 16.dp,
                tint = colors.ink,
            )
        },
        enabled = online,
        onClick = {
            onDismiss()
            onMarkReadToggle()
        },
    )

    DropdownMenuItem(
        text = { Text(KettuStrings.t("Rename…"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
        leadingIcon = { KettuIconView(icon = KettuIcon.Edit, size = 16.dp, tint = colors.ink) },
        enabled = online,
        onClick = {
            onDismiss()
            onRename()
        },
    )

    if (isMuted != null) {
        DropdownMenuItem(
            text = {
                Text(
                    text = if (isMuted) KettuStrings.t("Unmute notifications") else KettuStrings.t("Mute notifications"),
                    style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
                    color = colors.ink,
                )
            },
            leadingIcon = {
                KettuIconView(
                    icon = if (isMuted) KettuIcon.Bell else KettuIcon.BellOff,
                    size = 16.dp,
                    tint = colors.ink,
                )
            },
            enabled = online,
            onClick = {
                onDismiss()
                app.launchPersistentAction {
                    host.setSessionMuted(session.id, !isMuted)
                        .onSuccess {
                            app.showToast(
                                if (isMuted) KettuStrings.t("Notifications unmuted") else KettuStrings.t("Notifications muted"),
                            )
                        }
                        .onFailure { host.reportActionError(it) }
                }
            },
        )
    }

    HorizontalDivider(thickness = 0.5.dp, color = colors.line)

    DropdownMenuItem(
        text = { Text(KettuStrings.t("Fork"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
        leadingIcon = { KettuIconView(icon = KettuIcon.GitFork, size = 16.dp, tint = colors.ink) },
        enabled = online,
        onClick = {
            val originPlace = app.currentNavigationPlace()
            onDismiss()
            app.launchPersistentAction {
                runCatchingActive { host.client.fork(session.id) }
                    .onSuccess { forked ->
                        host.refreshAll()
                        if (shouldApplyDeferredNavigation(originPlace, app.currentNavigationPlace())) {
                            onNavigate(AppRoute.Session(SessionRef(host.id, forked.id)))
                        }
                    }
                    .onFailure { host.reportActionError(it) }
            }
        },
    )

    DropdownMenuItem(
        text = { Text(KettuStrings.t("New sub-session"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
        leadingIcon = { KettuIconView(icon = KettuIcon.Subsession, size = 16.dp, tint = colors.ink) },
        enabled = online,
        onClick = {
            onDismiss()
            onNavigate(AppRoute.NewSubSession(SessionRef(host.id, session.id)))
        },
    )

    if (copyActions.hasAnyAction) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.line)
        if (copyActions.hasPullRequest) {
            val prUrl = copyActions.pullRequestUrl!!
            val prNumber = copyActions.pullRequestNumber!!
            DropdownMenuItem(
                text = {
                    Text(
                        text = KettuStrings.tf("Pull request #%@", prNumber.toString()),
                        style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
                        color = colors.ink,
                    )
                },
                leadingIcon = { KettuIconView(icon = KettuIcon.Pr, size = 16.dp, tint = colors.ink) },
                onClick = {
                    onDismiss()
                    runCatching {
                        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(prUrl))
                    }
                },
            )
        }
        if (copyActions.hasCopyResumeCommand) {
            val resumeCmd = copyActions.resumeCommand!!
            DropdownMenuItem(
                text = { Text(KettuStrings.t("Copy resume command"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
                leadingIcon = { KettuIconView(icon = KettuIcon.Terminal, size = 16.dp, tint = colors.ink) },
                onClick = {
                    onDismiss()
                    copyResumeCommandToClipboard(context = context, app = app, resumeCommand = resumeCmd)
                },
            )
        }
        if (copyActions.hasCopySessionId) {
            val copySessionId = copyActions.sessionId!!
            DropdownMenuItem(
                text = { Text(KettuStrings.t("Copy session ID"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
                leadingIcon = { KettuIconView(icon = KettuIcon.Copy, size = 16.dp, tint = colors.ink) },
                onClick = {
                    onDismiss()
                    copySessionIdToClipboard(context = context, app = app, sessionId = copySessionId)
                },
            )
        }
    }

    HorizontalDivider(thickness = 0.5.dp, color = colors.line)

    if (session.parentId == null) {
        if (hasKids) {
            DropdownMenuItem(
                text = { Text(KettuStrings.t("Archive all"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
                leadingIcon = { KettuIconView(icon = KettuIcon.Archive, size = 16.dp, tint = colors.ink) },
                enabled = online,
                onClick = {
                    onDismiss()
                    onArchiveAll()
                },
            )
            DropdownMenuItem(
                text = { Text(KettuStrings.t("Archive only this session"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
                leadingIcon = { KettuIconView(icon = KettuIcon.Doc, size = 16.dp, tint = colors.ink) },
                enabled = online,
                onClick = {
                    onDismiss()
                    onArchiveOnlyThis()
                },
            )
        } else {
            DropdownMenuItem(
                text = { Text(KettuStrings.t("Archive"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.ink) },
                leadingIcon = { KettuIconView(icon = KettuIcon.Archive, size = 16.dp, tint = colors.ink) },
                enabled = online,
                onClick = {
                    onDismiss()
                    onArchiveAll()
                },
            )
        }
    }

    DropdownMenuItem(
        text = { Text(KettuStrings.t("Delete…"), style = KettuType.rowTitle.copy(fontSize = 14.5.sp), color = colors.danger) },
        leadingIcon = { KettuIconView(icon = KettuIcon.Trash, size = 16.dp, tint = colors.danger) },
        enabled = online,
        onClick = {
            onDismiss()
            onDelete()
        },
    )
}

/**
 * Asks before archiving a session whose sub-sessions still run: each of them with what it runs, a
 * warning that archiving all stops it, then what to do.
 */
@Composable
internal fun ArchiveSheet(ask: ArchiveSessionAsk?, app: AppModel, onDismiss: () -> Unit) {
    KettuDrawer(ask, onDismiss, anchor = rememberLast(ask)?.at) { ArchiveSheetContent(it, app) }
}

@Composable
private fun ArchiveSheetContent(ask: ArchiveSessionAsk, app: AppModel) {
    val colors = Palette.colors
    val putAway = LocalPutAway.current
    var work by remember(ask) { mutableStateOf<Map<String, RunningWork>>(emptyMap()) }
    LaunchedEffect(ask) {
        work = runCatching { ask.host.client.runningWork(ask.kids.map { it.id }) }.getOrNull().orEmpty().associateBy { it.sessionId }
    }
    fun answer(act: () -> Unit) {
        act()
        putAway()
    }

    Text(
        KettuStrings.tf("Archive “%@”?", ask.summary.displayTitle),
        Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp).semantics { heading() },
        style = listText(20f, FontWeight.SemiBold),
        color = colors.ink,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        KettuStrings.tf("It has %lld sub-sessions:", ask.kids.size),
        Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
        style = listText(15f),
        color = colors.ink2,
    )
    Column(
        Modifier
            .padding(start = 20.dp, end = 20.dp, top = 8.dp)
            .background(colors.subtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        ask.kids.forEachIndexed { index, kid ->
            if (index > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.line)
            KidRow(kid, work[kid.id])
        }
    }
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, top = 12.dp)
            .fillMaxWidth()
            .background(colors.warningTint, RoundedCornerShape(14.dp))
            .padding(horizontal = 13.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KettuIconView(KettuIcon.Alert, size = 17.dp, tint = colors.warning)
        Text(
            KettuStrings.t("Archiving all stops what the sub-sessions are running, and Undo does not bring it back."),
            style = listText(14f),
            color = colors.warning,
        )
    }
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActionButton(
            KettuStrings.t("Archive only this"),
            { answer { app.archive(ask.host, ask.summary, subSessions = false) } },
            size = ActionSize.Large,
            fill = true,
        )
        ActionButton(
            KettuStrings.t("Stop and archive all"),
            { answer { app.archive(ask.host, ask.summary) } },
            kind = ActionKind.Danger,
            size = ActionSize.Large,
            fill = true,
        )
        ActionButton(KettuStrings.t("Cancel"), putAway, kind = ActionKind.Ghost, size = ActionSize.Large, fill = true)
    }
}

@Composable
private fun KidRow(kid: SessionSummary, work: RunningWork?) {
    val colors = Palette.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Bubble(24.dp) { AgentMark(kid.agentId, size = 13.dp) }
            if (kid.isWorking) TypingDotsCapsule(Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp), compact = true)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            LineText(kid.displayTitle, listText(15f), colors.ink)
            Text(kidLine(kid, work), style = listText(12.5f), color = colors.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** "Running pnpm bench", "Running", or "Idle · finished 4 min ago". */
@Composable
private fun kidLine(kid: SessionSummary, work: RunningWork?, nowMs: Long = System.currentTimeMillis()): AnnotatedString {
    val command = work?.commands?.firstOrNull()
    if (command != null) {
        val line = KettuStrings.tf("Running %@", command)
        val from = line.indexOf(command)
        return buildAnnotatedString {
            append(line)
            if (from >= 0) addStyle(SpanStyle(fontFamily = KettuType.mono.fontFamily), from, from + command.length)
        }
    }
    val age = nowMs - kid.updatedAt
    return AnnotatedString(
        when {
            kid.isWorking || work?.turn == true -> KettuStrings.t("Running")
            age < 60_000 -> KettuStrings.t("Idle")
            age < 3_600_000 || DateUtils.isToday(kid.updatedAt.toLong()) ->
                KettuStrings.tf("Idle · finished %@ ago", formatShortAgo(kid.updatedAt, nowMs))
            // A day names itself, where "ago" would not fit.
            else -> KettuStrings.tf("Idle · %@", formatShortAgo(kid.updatedAt, nowMs))
        },
    )
}

/**
 * Asks before a project is archived on its computer, which can be undone from the note after it.
 * Answering closes it at once; what goes wrong then shows as any of the computer's errors.
 */
@Composable
internal fun ArchiveProjectConfirmDialog(
    app: AppModel,
    host: HostModel,
    project: Project,
    onDismiss: () -> Unit,
    onArchived: () -> Unit = {},
) {
    val hostName by host.state.collectSliceAsState { it.name }
    KettuCouiDialog(
        onDismissRequest = onDismiss,
        title = KettuStrings.tf("Archive “%@”?", project.name),
        message = KettuStrings.tf(
            "Its sessions are archived and hidden from Home. The folder on %@ stays.",
            hostName,
        ),
        confirmLabel = KettuStrings.t("Archive"),
        confirmDestructive = true,
        dismissLabel = KettuStrings.t("Cancel"),
        onDismissAction = onDismiss,
        onConfirm = {
            val prevPinned = project.isPinned
            val prevScope = project.pinScope
            onDismiss()
            app.launchPersistentAction {
                ProjectRpcActions.archiveProject(host, project.path)
                    .onSuccess {
                        onArchived()
                        app.showAsyncToast(
                            message = KettuStrings.t("Project archived"),
                            actionLabel = KettuStrings.t("Undo"),
                            onAction = {
                                ProjectRpcActions.unarchiveProject(host, project.path)
                                    .onSuccess {
                                        if (prevPinned) {
                                            val restoreScope = if (
                                                prevScope == PinScope.SIDEBAR &&
                                                host.state.value.supportsSidebarPins
                                            ) {
                                                PinScope.SIDEBAR
                                            } else {
                                                PinScope.GLOBAL
                                            }
                                            ProjectRpcActions.pinProject(
                                                host = host,
                                                path = project.path,
                                                pinned = true,
                                                scope = restoreScope,
                                            )
                                        }
                                    }
                                    .onFailure { err ->
                                        app.showToast(
                                            host.words(err)
                                                ?: KettuStrings.t("Undo failed"),
                                        )
                                    }
                            },
                        )
                    }
                    .onFailure { err -> host.reportActionError(err) }
            }
        },
    )
}
