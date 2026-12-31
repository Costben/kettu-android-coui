package sh.kettu.android.ui.hosts
import sh.kettu.android.ui.common.PlainTextField
import sh.kettu.android.ui.common.clearsField
import sh.kettu.android.ui.common.keepsClosingTap
import sh.kettu.android.ui.common.rememberKept
import sh.kettu.android.ui.common.rememberKeptLive
import sh.kettu.android.ui.common.rememberKeptOpen
import sh.kettu.android.ui.common.rememberKeptScope
import sh.kettu.android.ui.common.rememberKeptState
import sh.kettu.android.ui.common.topSafeInsetPadding

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import sh.kettu.android.ui.common.kettuCouiHorizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonColors
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.chip.ChipTabButton
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.SessionRef
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.ThemeBackgroundLayer
import sh.kettu.android.ui.common.DashedFolderMark
import sh.kettu.android.ui.common.DustKey
import sh.kettu.android.ui.common.DustPart
import sh.kettu.android.ui.common.HorizontalDivider
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuBlurredOverlayScaffold
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCheckbox
import sh.kettu.android.ui.common.KettuChipTab
import sh.kettu.android.ui.common.KettuCouiDialog
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuCouiMoreMenu
import sh.kettu.android.ui.common.KettuRaise
import sh.kettu.android.ui.common.KettuSearchField
import sh.kettu.android.ui.common.KettuSectionHeader
import sh.kettu.android.ui.common.KettuTag
import sh.kettu.android.ui.common.LazyListKeyUtils
import sh.kettu.android.ui.common.LocalDustCoordinator
import sh.kettu.android.ui.common.ProjectIconMark
import sh.kettu.android.ui.common.SectionAction
import sh.kettu.android.ui.common.SessionIdCopyActions
import sh.kettu.android.ui.common.SwipeRevealRow
import sh.kettu.android.ui.common.SwipeRowAction
import sh.kettu.android.ui.common.copySessionIdToClipboard
import sh.kettu.android.ui.common.dustAnchor
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuCouiListPressFeedback
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.kettuRaised
import sh.kettu.android.ui.common.rememberKettuCouiBackdrop
import sh.kettu.android.ui.common.rememberLazyListScrolledState
import sh.kettu.android.ui.common.rememberMinScrollBottomPadding
import sh.kettu.android.ui.common.swipeRevealSemantics
import sh.kettu.android.ui.home.SessionAgentBubble
import sh.kettu.android.ui.home.displayTitle
import sh.kettu.android.ui.home.formatRelativeClock
import sh.kettu.android.ui.projects.formatYearMonthHeader
import sh.kettu.android.ui.session.SessionBackButton
import sh.kettu.kit.model.ArchivedDateBucket
import sh.kettu.kit.model.ArchivedProjectFilter
import sh.kettu.kit.model.ArchivedSessionsModel
import sh.kettu.kit.model.KettuThemeBackgroundRegion
import sh.kettu.kit.model.SessionSummary

/**
 * Redesigned Archived Sessions screen (1:1 parity with iOS `ArchivedSessionsView.swift` PR #122):
 * - Search bar (`Search N archived`) with highlighted matching query words
 * - Horizontal Project (`ProjectIconMark` / `No project` + counts) and Agent (`AgentMark` + counts) filter chips
 * - Date-grouped sections (`Today`, `Yesterday`, `Earlier this week`, Month)
 * - Compact rows with `AgentMark`, Bot tag, project mark, relative archive time, quiet Restore & Delete icon buttons
 * - RowDust dissolve on single & batch delete, read-only preview on tap
 * - `Select` batch mode (`N selected`, `All`/`None`, per-group select, floating bottom `Restore` / `Delete` bar)
 */
@Composable
fun ArchivedSessionsRedesignScreen(
    app: AppModel,
    host: HostModel,
    initialProjectPath: String? = null,
    initialNoProject: Boolean = false,
    onBack: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    @Suppress("UNUSED_VARIABLE")
    val langVersion = LocalLanguageVersion.current
    val colors = Palette.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberKeptScope()
    val dustCoordinator = LocalDustCoordinator.current

    val hostState by host.state.collectAsState()
    val online = hostState.effectiveLinkVisual() == HostLinkVisual.Online
    val allArchived = hostState.archivedSessions

    var projectFilter by rememberKept("project-filter") {
        mutableStateOf<ArchivedProjectFilter>(
            when {
                initialNoProject -> ArchivedProjectFilter.NoProject
                !initialProjectPath.isNullOrBlank() -> ArchivedProjectFilter.Project(initialProjectPath)
                else -> ArchivedProjectFilter.All
            },
        )
    }
    var agentFilter by rememberKeptState<String?>("agent-filter") { null }
    var query by rememberKeptState("query") { "" }
    val listState = rememberLazyListState()
    val topBarScrolled by rememberLazyListScrolledState(listState)
    val topBarVeilAlpha by animateFloatAsState(
        targetValue = if (allArchived.isNotEmpty() && topBarScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "archivedCouiTopBarVeil",
    )
    var selecting by rememberKeptState("selecting:${host.id}") { false }
    var selectedIds by rememberKeptState("selected:${host.id}") { emptySet<String>() }
    var deletingOne by rememberKeptLive<SessionSummary?>("delete") { null }
    var confirmingBatchDelete by rememberKeptOpen("delete-selected")
    var openedSwipeKey by remember { mutableStateOf<String?>(null) }
    var projectMenuOpen by rememberKeptOpen("project-menu")
    var agentMenuOpen by rememberKeptOpen("agent-menu")

    val searchWords = remember(query) { ArchivedSessionsModel.queryWords(query) }
    val shown = remember(allArchived, projectFilter, agentFilter, query, hostState.projects, hostState.agents) {
        ArchivedSessionsModel.filter(
            sessions = allArchived,
            project = projectFilter,
            agentId = agentFilter,
            query = query,
            projectName = { hostState.projectName(it) },
            agentName = { hostState.agentName(it) },
        )
    }
    val groups = remember(shown) { ArchivedSessionsModel.groupByDate(shown) }
    val projectFacets = remember(allArchived, hostState.projects) {
        ArchivedSessionsModel.projectFacets(
            sessions = allArchived,
            projectName = { hostState.projectName(it) },
            noProjectLabel = KettuStrings.t("No project"),
        )
    }
    val agentFacets = remember(allArchived, projectFilter, hostState.projects, hostState.agents) {
        val scoped = ArchivedSessionsModel.filter(
            sessions = allArchived,
            project = projectFilter,
            agentId = null,
            query = "",
            projectName = { hostState.projectName(it) },
            agentName = { hostState.agentName(it) },
        )
        ArchivedSessionsModel.agentFacets(scoped, agentName = { hostState.agentName(it) })
    }

    val visibleIds = remember(shown) { shown.map { it.id }.toSet() }
    val activeSelectedIds = remember(selectedIds, visibleIds) { selectedIds.intersect(visibleIds) }
    val hasActiveFilter = projectFilter != ArchivedProjectFilter.All || agentFilter != null || searchWords.isNotEmpty()

    LaunchedEffect(online, allArchived.isEmpty()) {
        if (online && allArchived.isEmpty() && selecting) {
            selecting = false
            selectedIds = emptySet()
        }
    }

    fun exitSelection() {
        selecting = false
        selectedIds = emptySet()
    }

    fun restoreSessions(ids: List<String>) {
        if (ids.isEmpty()) return
        scope.launch {
            var restored = 0
            for (sid in ids) {
                runCatching { host.client.unarchive(sid) }.onSuccess { restored++ }
            }
            host.refreshAll()
            if (restored > 0) {
                app.showToast(
                    message = if (restored == 1) {
                        KettuStrings.t("Session restored")
                    } else {
                        KettuStrings.tf("Restored %d sessions", restored)
                    },
                    actionLabel = if (restored == 1) KettuStrings.t("Undo") else null,
                    onAction = if (restored == 1) {
                        { host.archiveSession(ids.first()) }
                    } else null,
                )
            }
        }
    }

    fun deleteSingle(summary: SessionSummary) {
        if (dustCoordinator != null) {
            dustCoordinator.deleteSession(host, summary.id, context)
        } else {
            host.deleteSession(summary.id)
        }
    }

    fun deleteBatch(ids: List<String>) {
        exitSelection()
        ids.forEach { sid ->
            if (dustCoordinator != null) {
                dustCoordinator.deleteSession(host, sid, context)
            } else {
                host.deleteSession(sid)
            }
        }
    }

    KettuBlurredOverlayScaffold(
        surfaceColor = colors.app,
        backgroundAlpha = topBarVeilAlpha,
        topBar = {
            ArchivedTitleBetween(
                modifier = Modifier
                    .fillMaxWidth()
                    .topSafeInsetPadding()
                    .height(54.dp)
                    .padding(horizontal = 8.dp),
                leading = {
                    if (selecting) {
                        ArchivedTopBarPill(
                            label = KettuStrings.t("Cancel"),
                            color = colors.ink2,
                            onClick = ::exitSelection,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    } else {
                        SessionBackButton(otherWaitingCount = 0, onClick = onBack)
                    }
                },
                title = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (selecting) {
                                if (activeSelectedIds.isNotEmpty()) {
                                    KettuStrings.tf("%d selected", activeSelectedIds.size)
                                } else {
                                    KettuStrings.t("Select sessions")
                                }
                            } else {
                                KettuStrings.t("Archived sessions")
                            },
                            style = KettuType.navTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            HostSystemIcon(system = hostState.platform, size = 11.dp, tint = colors.ink3)
                            val countSuffix = when {
                                selecting -> when (val pf = projectFilter) {
                                    ArchivedProjectFilter.All -> null
                                    ArchivedProjectFilter.NoProject -> KettuStrings.t("No project")
                                    is ArchivedProjectFilter.Project -> hostState.projectName(pf.path)
                                }
                                hasActiveFilter -> KettuStrings.tf("%d matches", shown.size)
                                else -> allArchived.size.toString()
                            }
                            Text(
                                text = if (countSuffix != null) "${hostState.name} · $countSuffix" else hostState.name,
                                style = KettuType.tag,
                                color = colors.ink3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                trailing = {
                    if (selecting) {
                        val allSelected = shown.isNotEmpty() && activeSelectedIds.size == shown.size
                        ArchivedTopBarPill(
                            label = if (allSelected) KettuStrings.t("None") else KettuStrings.t("All"),
                            color = if (shown.isNotEmpty()) colors.primaryInk else colors.faint,
                            enabled = shown.isNotEmpty(),
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else shown.map { it.id }.toSet()
                            },
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    } else if (allArchived.isNotEmpty()) {
                        ArchivedTopBarPill(
                            label = KettuStrings.t("Select"),
                            color = colors.primaryInk,
                            onClick = {
                                selectedIds = emptySet()
                                selecting = true
                            },
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                },
            )
        },
        overlayContent = {
            if (selecting) {
                val count = activeSelectedIds.size
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .kettuCouiGlassCapsule(shadowElevation = 8.dp, cornerRadius = 25.dp, continuousCorners = true)
                        .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = KettuStrings.tf("%d selected", count),
                        style = KettuType.buttonSmall,
                        color = colors.ink2,
                        modifier = Modifier.weight(1f),
                    )
                    KettuButton(
                        text = if (count > 0) KettuStrings.tf("Restore %d", count) else KettuStrings.t("Restore"),
                        style = KettuButtonStyle.Subtle,
                        compact = true,
                        enabled = online && count > 0,
                        onClick = {
                            val ids = activeSelectedIds.toList()
                            exitSelection()
                            restoreSessions(ids)
                        },
                    )
                    KettuButton(
                        text = if (count > 0) KettuStrings.tf("Delete %d", count) else KettuStrings.t("Delete"),
                        style = KettuButtonStyle.Danger,
                        compact = true,
                        enabled = online && count > 0,
                        onClick = { confirmingBatchDelete = true },
                    )
                }
            }
        },
    ) { topOverlayPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            ThemeBackgroundLayer(region = KettuThemeBackgroundRegion.WINDOW)
            if (allArchived.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topOverlayPadding, start = 24.dp, end = 24.dp, bottom = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        KettuIconView(
                            icon = KettuIcon.Archive,
                            size = 30.dp,
                            tint = colors.ink3,
                        )
                        Text(
                            text = KettuStrings.t("No archived sessions"),
                            style = KettuType.rowTitle,
                            color = colors.ink,
                        )
                    }
                }
            } else {
                val baseBottomPadding = if (selecting) 104.dp else 28.dp
                val extraBottomPadding = rememberMinScrollBottomPadding(listState, baseBottomPadding)
                val cardRadius = if (Palette.radii.hasCustomRadius) Palette.radii.card.dp else 20.dp
                LazyColumn(
                    state = listState,
                    overscrollEffect = rememberCouiOverscrollEffect(),
                    modifier = Modifier
                        .fillMaxSize()
                        .keepsClosingTap(),
                    contentPadding = PaddingValues(
                        top = topOverlayPadding + 4.dp,
                        bottom = baseBottomPadding + extraBottomPadding,
                    ),
                ) {
                    // Scrollable COUI SearchBar glides smoothly under progressive-blur TopAppBarSurface
                    // (CouiSearchBar already applies 16dp horizontal margin and 6dp vertical margin)
                    item(key = "search_bar", contentType = "search_bar") {
                        KettuSearchField(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = KettuStrings.tf("Search %d archived", allArchived.size),
                            surfaceColor = colors.app,
                        )
                    }

                    // Horizontal Project & Agent filter chips (hidden in batch select mode)
                    if (!selecting) {
                        val showProjectChip = projectFacets.size > 1 ||
                            projectFacets.firstOrNull()?.filter == ArchivedProjectFilter.NoProject ||
                            projectFilter != ArchivedProjectFilter.All
                        val showAgentChip = agentFacets.size > 1 || agentFilter != null
                        if (showProjectChip || showAgentChip) {
                            item(key = "filter_chips", contentType = "filter_chips") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .kettuCouiHorizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Project filter chip + DropdownMenu
                                    if (showProjectChip) {
                                        val active = projectFilter != ArchivedProjectFilter.All
                                        val projectAnchor = rememberCouiMenuAnchor()
                                        Box(modifier = Modifier.couiMenuAnchor(projectAnchor)) {
                                            ArchivedFilterChip(
                                                active = active,
                                                label = when (val pf = projectFilter) {
                                                    ArchivedProjectFilter.All -> KettuStrings.t("Project")
                                                    ArchivedProjectFilter.NoProject -> KettuStrings.t("No project")
                                                    is ArchivedProjectFilter.Project -> hostState.projectName(pf.path)
                                                },
                                                leading = {
                                                    when (val pf = projectFilter) {
                                                        ArchivedProjectFilter.All -> KettuIconView(icon = KettuIcon.Folder, size = 14.dp, tint = colors.ink2)
                                                        ArchivedProjectFilter.NoProject -> DashedFolderMark(size = 14.dp, color = colors.primaryInk)
                                                        is ArchivedProjectFilter.Project -> ProjectIconMark(
                                                            icon = hostState.projectIcon(pf.path),
                                                            size = 14.dp,
                                                            isRepository = hostState.project(pf.path)?.isRepository == true,
                                                        )
                                                    }
                                                },
                                                onClick = { projectMenuOpen = true },
                                                onClear = if (active) {
                                                    { projectFilter = ArchivedProjectFilter.All }
                                                } else null,
                                            )
                                            KettuCouiMoreMenu(
                                                expanded = projectMenuOpen,
                                                onDismissRequest = { projectMenuOpen = false },
                                                anchor = projectAnchor,
                                                showSelectionCheckmark = true,
                                                items = buildList {
                                                    add(
                                                        KettuCouiMenuItem(
                                                            id = "__all__",
                                                            label = KettuStrings.tf("All projects (%d)", allArchived.size),
                                                            selected = projectFilter == ArchivedProjectFilter.All,
                                                            onClick = { projectFilter = ArchivedProjectFilter.All },
                                                        ),
                                                    )
                                                    projectFacets.forEachIndexed { idx, facet ->
                                                        add(
                                                            KettuCouiMenuItem(
                                                                id = "proj_${idx}_${facet.name}",
                                                                label = "${facet.name} (${facet.count})",
                                                                selected = projectFilter == facet.filter,
                                                                dividerBefore = idx == 0,
                                                                leadingContent = { size ->
                                                                    when (val f = facet.filter) {
                                                                        ArchivedProjectFilter.NoProject -> DashedFolderMark(
                                                                            size = 15.dp.coerceAtMost(size),
                                                                            color = colors.iconInk,
                                                                        )
                                                                        is ArchivedProjectFilter.Project -> ProjectIconMark(
                                                                            icon = hostState.projectIcon(f.path),
                                                                            size = 15.dp.coerceAtMost(size),
                                                                            isRepository = hostState.project(f.path)?.isRepository == true,
                                                                        )
                                                                        ArchivedProjectFilter.All -> KettuIconView(
                                                                            icon = KettuIcon.Folder,
                                                                            size = 15.dp.coerceAtMost(size),
                                                                            tint = colors.ink2,
                                                                        )
                                                                    }
                                                                },
                                                                onClick = { projectFilter = facet.filter },
                                                            ),
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    // Agent filter chip + DropdownMenu
                                    if (showAgentChip) {
                                        val active = agentFilter != null
                                        val agentAnchor = rememberCouiMenuAnchor()
                                        Box(modifier = Modifier.couiMenuAnchor(agentAnchor)) {
                                            ArchivedFilterChip(
                                                active = active,
                                                label = agentFilter?.let { hostState.agentName(it) } ?: KettuStrings.t("Agent"),
                                                leading = {
                                                    val af = agentFilter
                                                    if (af != null) {
                                                        AgentMark(agentId = af, size = 14.dp)
                                                    } else {
                                                        KettuIconView(icon = KettuIcon.Bot, size = 14.dp, tint = colors.ink2)
                                                    }
                                                },
                                                onClick = { agentMenuOpen = true },
                                                onClear = if (active) {
                                                    { agentFilter = null }
                                                } else null,
                                            )
                                            KettuCouiMoreMenu(
                                                expanded = agentMenuOpen,
                                                onDismissRequest = { agentMenuOpen = false },
                                                anchor = agentAnchor,
                                                showSelectionCheckmark = true,
                                                items = buildList {
                                                    add(
                                                        KettuCouiMenuItem(
                                                            id = "__all_agents__",
                                                            label = KettuStrings.t("All agents"),
                                                            selected = agentFilter == null,
                                                            onClick = { agentFilter = null },
                                                        ),
                                                    )
                                                    agentFacets.forEachIndexed { idx, facet ->
                                                        add(
                                                            KettuCouiMenuItem(
                                                                id = facet.agentId,
                                                                label = "${facet.name} (${facet.count})",
                                                                selected = agentFilter == facet.agentId,
                                                                dividerBefore = idx == 0,
                                                                leadingContent = { size ->
                                                                    AgentMark(agentId = facet.agentId, size = 15.dp.coerceAtMost(size))
                                                                },
                                                                onClick = { agentFilter = facet.agentId },
                                                            ),
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (shown.isEmpty()) {
                        item(key = "empty_state", contentType = "empty_state") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 72.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    KettuIconView(
                                        icon = if (hasActiveFilter) KettuIcon.Search else KettuIcon.Archive,
                                        size = 30.dp,
                                        tint = colors.ink3,
                                    )
                                    Text(
                                        text = if (hasActiveFilter) {
                                            KettuStrings.t("No matching archived sessions")
                                        } else {
                                            KettuStrings.t("No archived sessions")
                                        },
                                        style = KettuType.rowTitle,
                                        color = colors.ink,
                                    )
                                    if (hasActiveFilter) {
                                        KettuButton(
                                            text = KettuStrings.t("Clear filters"),
                                            style = KettuButtonStyle.Subtle,
                                            compact = true,
                                            onClick = {
                                                projectFilter = ArchivedProjectFilter.All
                                                agentFilter = null
                                                query = ""
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val uniqueGroups = LazyListKeyUtils.deduplicateAcrossSections(
                            sections = groups.map { it.bucket to it.sessions },
                            keyOf = { it.id },
                        )
                        uniqueGroups.forEach { (bucket, groupSessions) ->
                            item(key = "grp_$bucket", contentType = "section_header") {
                                KettuSectionHeader(
                                    title = archivedBucketTitle(bucket),
                                    count = groupSessions.size,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                                    trailing = if (selecting) {
                                        {
                                            val groupIds = groupSessions.map { it.id }.toSet()
                                            val allInGroup = groupIds.all { it in selectedIds }
                                            SectionAction(
                                                text = if (allInGroup) KettuStrings.t("Deselect") else KettuStrings.t("Select"),
                                                onClick = {
                                                    selectedIds = if (allInGroup) {
                                                        selectedIds - groupIds
                                                    } else {
                                                        selectedIds + groupIds
                                                    }
                                                },
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }

                            itemsIndexed(
                                items = groupSessions,
                                key = { _, s -> "arch_${bucket}_${s.id}" },
                                contentType = { _, _ -> "archived_row" },
                            ) { idx, summary ->
                                val isSelected = summary.id in selectedIds
                                ArchivedSessionRowItem(
                                    host = host,
                                    summary = summary,
                                    projectLabel = if (summary.scratch) KettuStrings.t("No project") else hostState.projectName(summary.projectPath),
                                    projectIcon = if (summary.scratch) null else hostState.projectIcon(summary.projectPath),
                                    projectIsRepository = !summary.scratch && hostState.projects.firstOrNull { it.path == summary.projectPath }?.isRepository == true,
                                    searchWords = searchWords,
                                    online = online,
                                    selecting = selecting,
                                    selected = isSelected,
                                    isFirstInGroup = idx == 0,
                                    isLastInGroup = idx == groupSessions.lastIndex,
                                    cardRadius = cardRadius,
                                    openedSwipeKey = openedSwipeKey,
                                    onOpenedSwipeKeyChange = { openedSwipeKey = it },
                                    onTap = {
                                        if (selecting) {
                                            selectedIds = if (isSelected) selectedIds - summary.id else selectedIds + summary.id
                                        } else {
                                            onNavigate(AppRoute.Session(SessionRef(host.id, summary.id)))
                                        }
                                    },
                                    onRestore = { restoreSessions(listOf(summary.id)) },
                                    onDelete = { deletingOne = summary },
                                    onCopySessionId = SessionIdCopyActions.sessionIdToCopy(summary)?.let { sid ->
                                        { copySessionIdToClipboard(context = context, app = app, sessionId = sid) }
                                    },
                                    onStartSelect = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selecting = true
                                        selectedIds = setOf(summary.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Single delete confirmation
    deletingOne?.let { target ->
        KettuCouiDialog(
            onDismissRequest = { deletingOne = null },
            title = KettuStrings.tf("Delete “%@”?", target.displayTitle),
            message = KettuStrings.tf("The conversation is deleted from %@. This can’t be undone.", hostState.name),
            confirmLabel = KettuStrings.t("Delete"),
            confirmDestructive = true,
            dismissLabel = KettuStrings.t("Cancel"),
            onConfirm = {
                val s = target
                deletingOne = null
                deleteSingle(s)
            },
        )
    }

    // Batch delete confirmation
    if (confirmingBatchDelete) {
        val count = activeSelectedIds.size
        KettuCouiDialog(
            onDismissRequest = { confirmingBatchDelete = false },
            title = KettuStrings.tf("Delete %d archived sessions?", count),
            message = KettuStrings.tf("These conversations are permanently deleted from %@. This can’t be undone.", hostState.name),
            confirmLabel = KettuStrings.t("Delete"),
            confirmDestructive = true,
            dismissLabel = KettuStrings.t("Cancel"),
            onConfirm = {
                val ids = activeSelectedIds.toList()
                confirmingBatchDelete = false
                deleteBatch(ids)
            },
        )
    }
}

/** Keeps the title centered between asymmetric glass controls (e.g. circle back button vs pill). */
@Composable
private fun ArchivedTitleBetween(
    modifier: Modifier,
    leading: @Composable () -> Unit,
    title: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) = Layout(listOf(leading, title, trailing), modifier) { (lead, name, trail), constraints ->
    val gap = 8.dp.roundToPx()
    val width = constraints.maxWidth
    val loose = Constraints(maxWidth = width)
    val start = lead.first().measure(loose)
    val end = trail.first().measure(loose)
    val room = (width - start.width - end.width - gap * 2).coerceAtLeast(0)
    val middle = name.first().measure(Constraints(maxWidth = room))
    val height = maxOf(48.dp.roundToPx(), start.height, middle.height, end.height)
    layout(width, height) {
        val first = start.width + gap
        val last = (width - end.width - gap - middle.width).coerceAtLeast(first)
        start.placeRelative(0, (height - start.height) / 2)
        middle.placeRelative(((width - middle.width) / 2).coerceIn(first, last), (height - middle.height) / 2)
        end.placeRelative(width - end.width, (height - end.height) / 2)
    }
}

/** Frosted COUI glass action capsule aligned to `SessionBackButton`'s `40.dp` visual height. */
@Composable
private fun ArchivedTopBarPill(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val pillHeight = 40.dp
    Box(
        modifier = modifier
            .kettuCouiPressMotion(enabled = enabled)
            .kettuCouiGlassCapsule(
                shadowElevation = 4.dp,
                cornerRadius = pillHeight / 2,
                continuousCorners = false,
            )
            .heightIn(min = pillHeight)
            .clip(CouiCapsuleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = KettuType.buttonSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            color = if (enabled) color else color.copy(alpha = 0.45f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun groupedRowShape(radius: Dp, isFirst: Boolean, isLast: Boolean): Shape = when {
    isFirst && isLast -> CouiShape(radius, 2.2f)
    isFirst -> RoundedCornerShape(topStart = radius, topEnd = radius)
    isLast -> RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
    else -> RectangleShape
}

@Composable
private fun ArchivedFilterChip(
    active: Boolean,
    label: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    onClear: (() -> Unit)?,
) {
    val colors = Palette.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        KettuChipTab(
            label = label,
            selected = active,
            onClick = onClick,
            leading = leading,
        )
        if (onClear != null) {
            val clearLabel = KettuStrings.t("Clear")
            if (Build.VERSION.SDK_INT >= 34) {
                val clearBackdrop = rememberKettuCouiBackdrop(colors.app)
                val renderer = remember(clearBackdrop) {
                    runCatching { CouiFloatingRenderer.standalone() }.getOrNull()
                }
                if (renderer != null) {
                    Box {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(CircleShape)
                                .couiBackdrop(clearBackdrop)
                                .background(colors.app),
                        )
                        ChipTabButton(
                            onClick = onClear,
                            contentDescription = clearLabel,
                            backdrop = clearBackdrop,
                            dark = colors.isDark,
                            contentColor = colors.ink2,
                            renderer = renderer,
                        ) {
                            KettuIconView(icon = KettuIcon.Close, size = 13.dp, tint = colors.ink2)
                        }
                    }
                    return@Row
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .kettuCouiPressMotion()
                    .kettuRaised(raise = KettuRaise.Control, shape = CircleShape, fill = colors.card)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onClear,
                    )
                    .semantics {
                        contentDescription = clearLabel
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                KettuIconView(icon = KettuIcon.Close, size = 13.dp, tint = colors.ink2)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArchivedSessionRowItem(
    host: HostModel,
    summary: SessionSummary,
    projectLabel: String,
    projectIcon: sh.kettu.kit.model.ProjectIcon?,
    projectIsRepository: Boolean,
    searchWords: List<String>,
    online: Boolean,
    selecting: Boolean,
    selected: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    cardRadius: Dp,
    openedSwipeKey: String?,
    onOpenedSwipeKeyChange: (String?) -> Unit,
    onTap: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    onCopySessionId: (() -> Unit)?,
    onStartSelect: () -> Unit,
) {
    val colors = Palette.colors
    var menuOpen by rememberKeptOpen("menu:${summary.id}")
    val rowMenuAnchor = rememberCouiMenuAnchor()
    val press = remember { MutableInteractionSource() }
    val dustKey = DustKey.session(host.id, summary.id)
    val rowShape = remember(cardRadius, isFirstInGroup, isLastInGroup) {
        groupedRowShape(cardRadius, isFirstInGroup, isLastInGroup)
    }
    val restoreColors = remember(colors.subtle, colors.ink2) {
        CouiButtonColors(
            surface = colors.subtle,
            content = colors.ink2,
            disabledSurface = colors.subtle.copy(alpha = colors.subtle.alpha * 0.45f),
            disabledContent = colors.ink2.copy(alpha = 0.45f),
        )
    }
    val deleteColors = remember(colors.dangerTint, colors.dangerStrong) {
        CouiButtonColors(
            surface = colors.dangerTint,
            content = colors.dangerStrong,
            disabledSurface = colors.dangerTint.copy(alpha = colors.dangerTint.alpha * 0.45f),
            disabledContent = colors.dangerStrong.copy(alpha = 0.45f),
        )
    }

    val trailingSwipe = if (!selecting && online) {
        listOf(
            SwipeRowAction(
                icon = KettuIcon.Undo,
                label = KettuStrings.t("Restore"),
                backgroundColor = colors.control,
                onClick = onRestore,
            ),
            SwipeRowAction(
                icon = KettuIcon.Trash,
                label = KettuStrings.t("Delete"),
                backgroundColor = colors.danger,
                onClick = onDelete,
            ),
        )
    } else emptyList()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(rowShape)
            .background(colors.card),
    ) {
        if (!isFirstInGroup) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.lineSubtle,
                modifier = Modifier.padding(start = if (selecting) 90.dp else 58.dp, end = 16.dp),
            )
        }
        SwipeRevealRow(
            itemKey = "arch_${summary.id}",
            openedKey = openedSwipeKey,
            onOpenedKeyChange = onOpenedSwipeKeyChange,
            trailingActions = trailingSwipe,
            contentBackground = colors.card,
            idleBackground = colors.card,
            modifier = Modifier.dustAnchor(key = dustKey, part = DustPart.Primary, background = colors.card),
        ) { isRevealed, close ->
            Box(modifier = Modifier.couiMenuAnchor(rowMenuAnchor)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .kettuCouiListPressFeedback(interactionSource = press)
                        .swipeRevealSemantics()
                        .combinedClickable(
                            interactionSource = press,
                            indication = null,
                            onClick = {
                                if (isRevealed || openedSwipeKey != null) {
                                    close()
                                    onOpenedSwipeKeyChange(null)
                                } else {
                                    onTap()
                                }
                            },
                            onLongClick = {
                                if (selecting) {
                                    onTap()
                                } else {
                                    menuOpen = true
                                }
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (selecting) {
                        KettuCheckbox(
                            checked = selected,
                            onCheckedChange = null,
                        )
                    }

                    SessionAgentBubble(summary.agentId)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = highlightQuery(summary.displayTitle, searchWords, colors.attTint, colors.ink),
                            style = KettuType.rowTitle.copy(fontSize = 15.sp),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (summary.isBotWork) {
                                KettuTag(text = summary.bot?.botName ?: KettuStrings.t("Bot"))
                            }
                            if (summary.scratch) {
                                DashedFolderMark(size = 12.dp, color = colors.ink3)
                            } else {
                                ProjectIconMark(
                                    icon = projectIcon,
                                    size = 12.dp,
                                    defaultTint = colors.ink3,
                                    isRepository = projectIsRepository,
                                )
                            }
                            Text(
                                text = highlightQuery(projectLabel, searchWords, colors.attTint, colors.ink3),
                                style = KettuType.facts,
                                color = colors.ink3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text("·", style = KettuType.facts, color = colors.faint)
                            Text(
                                text = formatRelativeClock(summary.archivedAt ?: summary.updatedAt),
                                style = KettuType.facts,
                                color = colors.ink3,
                                maxLines = 1,
                            )
                        }
                    }

                    // COUI borderless circular Restore & Delete buttons when not in batch selection mode
                    if (!selecting) {
                        val restoreLabel = KettuStrings.t("Restore")
                        val deleteLabel = KettuStrings.t("Delete")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CouiButton(
                                onClick = onRestore,
                                modifier = Modifier
                                    .size(34.dp)
                                    .semantics {
                                        contentDescription = restoreLabel
                                        role = Role.Button
                                    },
                                enabled = online,
                                backdrop = null,
                                dark = colors.isDark,
                                style = CouiButtonStyle.Secondary,
                                colors = restoreColors,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                KettuIconView(
                                    icon = KettuIcon.Undo,
                                    size = 16.dp,
                                    tint = if (online) colors.ink2 else colors.ink2.copy(alpha = 0.45f),
                                )
                            }
                            CouiButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(34.dp)
                                    .semantics {
                                        contentDescription = deleteLabel
                                        role = Role.Button
                                    },
                                enabled = online,
                                backdrop = null,
                                dark = colors.isDark,
                                style = CouiButtonStyle.Secondary,
                                colors = deleteColors,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                KettuIconView(
                                    icon = KettuIcon.Trash,
                                    size = 16.dp,
                                    tint = if (online) colors.dangerStrong else colors.dangerStrong.copy(alpha = 0.45f),
                                )
                            }
                        }
                    }
                }

                // Long-press anchored COUI context menu
                KettuCouiMoreMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    anchor = rowMenuAnchor,
                    items = buildList {
                        add(
                            KettuCouiMenuItem(
                                id = "open_readonly",
                                label = KettuStrings.t("Open read-only"),
                                icon = KettuIcon.External,
                                onClick = onTap,
                            ),
                        )
                        add(
                            KettuCouiMenuItem(
                                id = "restore",
                                label = KettuStrings.t("Restore"),
                                icon = KettuIcon.Undo,
                                enabled = online,
                                onClick = onRestore,
                            ),
                        )
                        add(
                            KettuCouiMenuItem(
                                id = "select",
                                label = KettuStrings.t("Select"),
                                icon = KettuIcon.Check,
                                onClick = onStartSelect,
                            ),
                        )
                        if (onCopySessionId != null) {
                            add(
                                KettuCouiMenuItem(
                                    id = "copy_id",
                                    label = KettuStrings.t("Copy session ID"),
                                    icon = KettuIcon.Copy,
                                    onClick = onCopySessionId,
                                ),
                            )
                        }
                        add(
                            KettuCouiMenuItem(
                                id = "delete",
                                label = KettuStrings.t("Delete…"),
                                icon = KettuIcon.Trash,
                                isDestructive = true,
                                enabled = online,
                                dividerBefore = true,
                                onClick = onDelete,
                            ),
                        )
                    },
                )
            }
        }
    }
}

private fun archivedBucketTitle(bucket: ArchivedDateBucket): String = when (bucket) {
    ArchivedDateBucket.Today -> KettuStrings.t("Today")
    ArchivedDateBucket.Yesterday -> KettuStrings.t("Yesterday")
    ArchivedDateBucket.ThisWeek -> KettuStrings.t("Earlier this week")
    is ArchivedDateBucket.Month -> formatYearMonthHeader(bucket.yearMonth)
}

private fun highlightQuery(
    text: String,
    words: List<String>,
    highlightBg: Color,
    highlightFg: Color,
): AnnotatedString {
    if (words.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val ranges = ArchivedSessionsModel.matchRanges(text, words)
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        for (range in ranges) {
            val start = range.first.coerceIn(0, text.length)
            val end = (range.last + 1).coerceIn(start, text.length)
            if (start < end) {
                addStyle(
                    style = SpanStyle(
                        background = highlightBg,
                        color = highlightFg,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    start = start,
                    end = end,
                )
            }
        }
    }
}
