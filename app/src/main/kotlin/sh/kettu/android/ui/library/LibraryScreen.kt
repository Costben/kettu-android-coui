package sh.kettu.android.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.MarketTabKind
import sh.kettu.android.app.TaskRef
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.HorizontalDivider
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuCouiMoreMenu
import sh.kettu.android.ui.common.KettuTopBarIconButton
import sh.kettu.android.ui.common.ProjectIconMark
import sh.kettu.android.ui.common.WorkflowSegmentedRing
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.topSafeInsetPadding
import sh.kettu.android.ui.common.LocalTopBarOverlayPadding
import sh.kettu.android.ui.home.toSegmentStates
import sh.kettu.android.ui.main.TabTitle
import sh.kettu.android.ui.main.rememberBottomBarRoom
import sh.kettu.kit.client.artifacts
import sh.kettu.kit.client.plugins
import sh.kettu.kit.model.ArtifactKind
import sh.kettu.kit.model.ArtifactSummary
import sh.kettu.kit.model.Routine
import sh.kettu.kit.model.TaskStatus
import sh.kettu.kit.model.TaskSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private data class LibraryScope(
    val hostId: String? = null,
    val projectPath: String? = null,
)

private data class ScopedArtifactEntry(
    val host: HostModel,
    val artifact: ArtifactSummary,
)

private data class ScopedTaskEntry(
    val host: HostModel,
    val task: TaskSummary,
) {
    val standRank: Int
        get() = when {
            task.needsYou -> 0
            task.status == TaskStatus.RUNNING -> 1
            task.error -> 2
            task.status == TaskStatus.CANCELLED -> 3
            else -> 4
        }
}

private data class ScopedRoutineEntry(
    val host: HostModel,
    val routine: Routine,
) {
    val isOff: Boolean
        get() = !routine.enabled || routine.state == Routine.State.Off || routine.state == Routine.State.Done

    val isFailed: Boolean
        get() = !isOff && routine.lastRun?.status?.isFailed == true

    val sortRank: Int
        get() = when {
            isFailed -> 0
            isOff -> 2
            else -> 1
        }
}

/**
 * Unified COUI Library root tab (aligned with iOS `LibraryView.swift` / PR #1095):
 * - Top title + COUI glass scope filter pill (`All projects` / single computer / single project)
 * - Horizontal Artifacts preview strip + `See all` -> `AppRoute.Artifacts`
 * - Workflow tasks COUI grouped card (needs-you & active first, fallback to recent finished) + `See all` -> `AppRoute.WorkflowTasks`
 * - Routines COUI grouped card (failed routines first with red consecutive failure counts, capped at 3) + `See all` -> `AppRoute.Routines`
 * - Marketplace COUI grouped card (installed summary & Browse entry, hidden when scoped to a single project)
 */
@Composable
fun LibraryTabScreen(
    app: AppModel,
    onNavigate: (AppRoute) -> Unit,
) {
    LocalLanguageVersion.current
    val colors = Palette.colors
    val appState by app.state.collectAsState()
    val requestSnapshot by app.requests.state.collectAsState()
    val allHosts = appState.hosts
    val hostStates = allHosts.associate { it.id to it.state.collectAsState().value }

    var scope by remember { mutableStateOf(LibraryScope()) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    val filterAnchor = rememberCouiMenuAnchor()

    // Reset stale scope if a host was removed.
    val scopedHosts = remember(allHosts, scope.hostId) {
        val target = scope.hostId?.let { id -> allHosts.firstOrNull { it.id == id } }
        if (target != null) listOf(target) else allHosts
    }
    val onlineHosts = scopedHosts.filter { hostStates[it.id]?.linkVisual == HostLinkVisual.Online }
    val onlineKey = onlineHosts.joinToString(",") { it.id }

    // Live per-host artifacts & installed extension counts fetched while Library is visible.
    val artifactsByHost = remember { mutableStateMapOf<String, List<ArtifactSummary>>() }
    val artifactsLoaded = remember { mutableStateMapOf<String, Boolean>() }
    val installedCountByHost = remember { mutableStateMapOf<String, Int>() }
    val installedLoaded = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(onlineKey) {
        if (onlineHosts.isEmpty()) return@LaunchedEffect
        coroutineScope {
            onlineHosts.map { host ->
                async {
                    val arts = runCatching { host.client.artifacts(deleted = false) }.getOrNull()
                    if (arts != null) {
                        artifactsByHost[host.id] = arts
                    }
                    artifactsLoaded[host.id] = true
                }
            }.awaitAll()
            onlineHosts.map { host ->
                async {
                    runCatching { app.requests.syncRoutineHosts(listOf(host)) }
                    val plugins = runCatching { host.client.plugins() }.getOrNull()
                    if (plugins != null) {
                        installedCountByHost[host.id] = plugins.size
                    }
                    installedLoaded[host.id] = true
                }
            }.awaitAll()
        }
    }

    val topPadding = LocalTopBarOverlayPadding.current
    val bottomPadding = rememberBottomBarRoom(app) + 24.dp

    val filterLabel = remember(scope, allHosts, hostStates) {
        val h = scope.hostId?.let { id -> allHosts.firstOrNull { it.id == id } }
        when {
            scope.projectPath != null && h != null -> {
                hostStates[h.id]?.projects?.firstOrNull { it.path == scope.projectPath }?.name
                    ?: scope.projectPath!!.substringAfterLast('/')
            }
            h != null -> hostStates[h.id]?.name ?: h.id
            else -> KettuStrings.t("All projects")
        }
    }
    val filterIcon = when {
        scope.projectPath != null -> KettuIcon.Folder
        scope.hostId != null -> KettuIcon.Laptop
        else -> KettuIcon.Library
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.desk),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding),
    ) {
        item(key = "library-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    TabTitle(KettuStrings.t("Library"))
                }
                if (allHosts.isNotEmpty()) {
                    Box {
                        Row(
                            modifier = Modifier
                                .couiMenuAnchor(filterAnchor)
                                .kettuCouiPressMotion()
                                .kettuCouiGlassCapsule(cornerRadius = 18.dp, shadowElevation = 4.dp)
                                .clickable(role = Role.Button) { filterMenuOpen = true }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            KettuIconView(filterIcon, size = 14.dp, tint = colors.ink2)
                            Text(
                                text = filterLabel,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.ink2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 140.dp),
                            )
                            KettuIconView(KettuIcon.ChevronDown, size = 12.dp, tint = colors.faint)
                        }
                        LibraryScopeMenu(
                            expanded = filterMenuOpen,
                            anchor = filterAnchor,
                            scope = scope,
                            hosts = allHosts,
                            hostStates = hostStates,
                            onSelect = {
                                scope = it
                                filterMenuOpen = false
                            },
                            onDismiss = { filterMenuOpen = false },
                        )
                    }
                }
            }
        }

        if (allHosts.isEmpty()) {
            item(key = "library-blank") {
                LibraryEmptyCard(
                    icon = KettuIcon.Library,
                    title = KettuStrings.t("Add a computer"),
                    body = KettuStrings.t("What your agents make on it, its workflow tasks and its Marketplace show here."),
                    actionLabel = KettuStrings.t("Add a computer"),
                    onAction = { onNavigate(AppRoute.AddComputer) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                )
            }
            return@LazyColumn
        }

        // 1. Artifacts preview strip
        item(key = "library-artifacts") {
            val artifactEntries = remember(scopedHosts, artifactsByHost.toMap(), scope.projectPath) {
                scopedHosts.flatMap { host ->
                    artifactsByHost[host.id].orEmpty()
                        .filter { art -> scope.projectPath == null || (art.project == scope.projectPath && !art.scratch) }
                        .map { ScopedArtifactEntry(host, it) }
                }.sortedByDescending { it.artifact.updatedAt }
            }
            val readingArtifacts = scopedHosts.any { h ->
                hostStates[h.id]?.linkVisual == HostLinkVisual.Online && artifactsLoaded[h.id] != true
            }
            val allOffline = scopedHosts.all { hostStates[it.id]?.linkVisual != HostLinkVisual.Online }

            LibrarySectionHeader(
                title = KettuStrings.t("Artifacts"),
                count = artifactEntries.size.takeIf { it > 0 },
                actionLabel = if (artifactEntries.isNotEmpty()) KettuStrings.t("See all") else null,
                onAction = { onNavigate(AppRoute.Artifacts) },
            )
            if (artifactEntries.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(artifactEntries.take(8), key = { "${it.host.id}/${it.artifact.id}" }) { entry ->
                        val offline = hostStates[entry.host.id]?.linkVisual != HostLinkVisual.Online
                        LibraryArtifactPreviewCard(
                            entry = entry,
                            offline = offline,
                            onClick = { onNavigate(AppRoute.Artifact(entry.host.id, entry.artifact.id)) },
                        )
                    }
                }
            } else {
                LibraryGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                    when {
                        readingArtifacts -> LibraryLoadingRow()
                        allOffline -> LibraryCardEmptyRow(KettuStrings.t("Shown once a computer is back online."))
                        else -> LibraryCardEmptyRow(
                            text = KettuStrings.t("Pages, documents and slides your agents make for you."),
                            actionLabel = KettuStrings.t("Ask for one"),
                            onAction = { onNavigate(AppRoute.NewSession()) },
                        )
                    }
                }
            }
        }

        // 2. Workflow tasks preview card
        item(key = "library-tasks") {
            val allTasks = remember(scopedHosts, hostStates, scope.projectPath) {
                scopedHosts.flatMap { host ->
                    hostStates[host.id]?.tasks.orEmpty()
                        .filter { it.archivedAt == null }
                        .filter { scope.projectPath == null || it.projectPath == scope.projectPath }
                        .map { ScopedTaskEntry(host, it) }
                }.sortedWith(
                    compareBy<ScopedTaskEntry> { it.standRank }
                        .thenByDescending { it.task.updatedAt },
                )
            }
            val liveTasks = allTasks.filter { it.task.status == TaskStatus.RUNNING || it.task.needsYou }
            val shownTasks = if (liveTasks.isEmpty()) allTasks.take(2) else liveTasks.take(4)

            Spacer(Modifier.height(16.dp))
            LibrarySectionHeader(
                title = KettuStrings.t("Workflow tasks"),
                count = liveTasks.size.takeIf { it > 0 },
                actionLabel = if (allTasks.isNotEmpty()) KettuStrings.t("See all") else null,
                onAction = { onNavigate(AppRoute.WorkflowTasks) },
            )
            LibraryGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                if (shownTasks.isEmpty()) {
                    LibraryCardEmptyRow(
                        text = KettuStrings.t("Work carried through steps, from a plan to a pull request."),
                        actionLabel = KettuStrings.t("Start one"),
                        onAction = { onNavigate(AppRoute.NewSession()) },
                    )
                } else {
                    shownTasks.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle, modifier = Modifier.padding(start = 52.dp))
                        LibraryTaskRow(
                            entry = entry,
                            hostName = hostStates[entry.host.id]?.name,
                            showHost = scopedHosts.size > 1,
                            onClick = { onNavigate(AppRoute.Task(TaskRef(entry.host.id, entry.task.id))) },
                        )
                    }
                }
            }
        }

        // 3. Routines preview card (moved from bottom tab into Library, matching iOS PR #1095)
        item(key = "library-routines") {
            val allRoutines = remember(scopedHosts, requestSnapshot.routinesByHost, scope.projectPath) {
                scopedHosts.flatMap { host ->
                    requestSnapshot.routinesByHost[host.id].orEmpty()
                        .filter { scope.projectPath == null || it.projectPath == scope.projectPath }
                        .map { ScopedRoutineEntry(host, it) }
                }.sortedWith(
                    compareBy<ScopedRoutineEntry> { it.sortRank }
                        .thenBy { it.routine.nextRunAt ?: Double.POSITIVE_INFINITY }
                        .thenBy { it.routine.name.lowercase(Locale.ROOT) },
                )
            }
            val shownRoutines = allRoutines.take(3)
            val onlyHostId = if (scopedHosts.size == 1 && allHosts.size > 1) scopedHosts[0].id else null
            val loadingRoutines = scopedHosts.any { h ->
                hostStates[h.id]?.linkVisual == HostLinkVisual.Online && requestSnapshot.routinesByHost[h.id] == null
            }
            val allOffline = scopedHosts.all { hostStates[it.id]?.linkVisual != HostLinkVisual.Online }

            Spacer(Modifier.height(16.dp))
            LibrarySectionHeader(
                title = KettuStrings.t("Routines"),
                count = allRoutines.size.takeIf { it > 0 },
                actionLabel = if (allRoutines.isNotEmpty()) KettuStrings.t("See all") else null,
                onAction = { onNavigate(AppRoute.Routines(onlyHostId)) },
            )
            LibraryGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                if (shownRoutines.isEmpty()) {
                    when {
                        loadingRoutines -> LibraryLoadingRow()
                        allOffline -> LibraryCardEmptyRow(KettuStrings.t("Shown once a computer is back online."))
                        else -> LibraryCardEmptyRow(
                            text = KettuStrings.t("Prompts sent to an agent on a schedule."),
                            actionLabel = KettuStrings.t("New"),
                            onAction = { onNavigate(AppRoute.NewRoutine(onlyHostId)) },
                        )
                    }
                } else {
                    shownRoutines.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle, modifier = Modifier.padding(start = 52.dp))
                        val offline = hostStates[entry.host.id]?.linkVisual != HostLinkVisual.Online
                        LibraryRoutineRow(
                            entry = entry,
                            offline = offline,
                            onClick = { onNavigate(AppRoute.RoutineDetail(entry.host.id, entry.routine.id)) },
                        )
                    }
                }
            }
        }

        // 4. Marketplace summary card (hidden when scoped to a single project)
        if (scope.projectPath == null) {
            item(key = "library-marketplace") {
                val targetHost = onlineHosts.firstOrNull() ?: scopedHosts.firstOrNull()
                val installedTotal = scopedHosts.sumOf { installedCountByHost[it.id] ?: 0 }
                val anyRead = scopedHosts.any { installedLoaded[it.id] == true }
                val anyOnline = onlineHosts.isNotEmpty()

                Spacer(Modifier.height(16.dp))
                LibrarySectionHeader(
                    title = KettuStrings.t("Marketplace"),
                    count = installedTotal.takeIf { it > 0 },
                    actionLabel = if (targetHost != null) KettuStrings.t("Browse") else null,
                    onAction = {
                        if (targetHost != null) {
                            onNavigate(AppRoute.Marketplace(targetHost.id, MarketTabKind.Discover))
                        }
                    },
                )
                LibraryGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                    when {
                        installedTotal == 0 && !anyOnline -> LibraryCardEmptyRow(
                            KettuStrings.t("Shown once a computer is back online."),
                        )
                        installedTotal == 0 && !anyRead -> LibraryLoadingRow()
                        installedTotal == 0 -> LibraryCardEmptyRow(
                            text = KettuStrings.t("Plugins, MCP servers and skills your agents can use."),
                            actionLabel = KettuStrings.t("Browse"),
                            onAction = {
                                if (targetHost != null) {
                                    onNavigate(AppRoute.Marketplace(targetHost.id, MarketTabKind.Discover))
                                }
                            },
                        )
                        else -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) {
                                        if (targetHost != null) {
                                            onNavigate(AppRoute.Marketplace(targetHost.id, MarketTabKind.Installed))
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                KettuIconView(KettuIcon.Marketplace, size = 20.dp, tint = colors.ink)
                                Text(
                                    text = KettuStrings.t("Installed"),
                                    style = KettuType.rowTitle,
                                    color = colors.ink,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = installedTotal.toString(),
                                    style = KettuType.facts,
                                    color = colors.ink3,
                                )
                                KettuIconView(KettuIcon.ChevronRight, size = 13.dp, tint = colors.faint)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryScopeMenu(
    expanded: Boolean,
    anchor: com.itos.coui.menu.CouiMenuAnchor,
    scope: LibraryScope,
    hosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    onSelect: (LibraryScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val items = buildList {
        add(
            KettuCouiMenuItem(
                id = "scope:all",
                label = KettuStrings.t("All projects"),
                icon = KettuIcon.Library,
                checked = scope == LibraryScope(),
                onClick = { onSelect(LibraryScope()) },
            ),
        )
        if (hosts.size > 1) {
            hosts.forEach { host ->
                val name = hostStates[host.id]?.name ?: host.id
                add(
                    KettuCouiMenuItem(
                        id = "scope:host:${host.id}",
                        label = name,
                        icon = KettuIcon.Laptop,
                        checked = scope == LibraryScope(hostId = host.id),
                        onClick = { onSelect(LibraryScope(hostId = host.id)) },
                    ),
                )
            }
        }
        hosts.forEach { host ->
            val projects = hostStates[host.id]?.projects.orEmpty().filter { it.archivedAt == null }.take(10)
            projects.forEach { project ->
                val next = LibraryScope(hostId = host.id, projectPath = project.path)
                add(
                    KettuCouiMenuItem(
                        id = "scope:proj:${host.id}:${project.path}",
                        label = project.name,
                        icon = KettuIcon.Folder,
                        checked = scope == next,
                        onClick = { onSelect(next) },
                    ),
                )
            }
        }
    }
    KettuCouiMoreMenu(
        expanded = expanded,
        anchor = anchor,
        onDismissRequest = onDismiss,
        items = items,
    )
}

@Composable
private fun LibrarySectionHeader(
    title: String,
    count: Int?,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    val colors = Palette.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
        )
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = count.toString(),
                fontSize = 13.5.sp,
                color = colors.ink3,
            )
        }
        Spacer(Modifier.weight(1f))
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.control,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun LibraryGroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = Palette.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card, shape)
            .border(0.5.dp, colors.lineSubtle, shape),
    ) {
        content()
    }
}

@Composable
private fun LibraryArtifactPreviewCard(
    entry: ScopedArtifactEntry,
    offline: Boolean,
    onClick: () -> Unit,
) {
    val colors = Palette.colors
    val shape = RoundedCornerShape(16.dp)
    val kindIcon = when (entry.artifact.kind) {
        ArtifactKind.DOCUMENT -> KettuIcon.Doc
        ArtifactKind.SLIDES -> KettuIcon.Layers
        ArtifactKind.SHEET -> KettuIcon.Grid
        ArtifactKind.CANVAS -> KettuIcon.Board
        ArtifactKind.DIAGRAM -> KettuIcon.Branch
        else -> KettuIcon.Globe
    }
    val kindLabel = when (entry.artifact.kind) {
        ArtifactKind.DOCUMENT -> KettuStrings.t("Document")
        ArtifactKind.SLIDES -> KettuStrings.t("Slides")
        ArtifactKind.SHEET -> KettuStrings.t("Sheet")
        ArtifactKind.CANVAS -> KettuStrings.t("Canvas")
        ArtifactKind.DIAGRAM -> KettuStrings.t("Diagram")
        else -> KettuStrings.t("Page")
    }
    Column(
        modifier = Modifier
            .width(164.dp)
            .height(128.dp)
            .alpha(if (offline) 0.55f else 1f)
            .kettuCouiPressMotion()
            .clip(shape)
            .background(colors.card, shape)
            .border(0.5.dp, colors.lineSubtle, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.selected),
            contentAlignment = Alignment.Center,
        ) {
            KettuIconView(kindIcon, size = 18.dp, tint = colors.control)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = entry.artifact.title.ifBlank { KettuStrings.t("Untitled") },
            style = KettuType.rowTitle.copy(fontSize = 14.5.sp),
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = kindLabel,
            style = KettuType.facts.copy(fontSize = 12.sp),
            color = colors.ink3,
            maxLines = 1,
        )
    }
}

@Composable
private fun LibraryTaskRow(
    entry: ScopedTaskEntry,
    hostName: String?,
    showHost: Boolean,
    onClick: () -> Unit,
) {
    val colors = Palette.colors
    val task = entry.task
    val statusLine = when {
        task.needsYou -> KettuStrings.t("Waiting for you")
        task.status == TaskStatus.RUNNING -> KettuStrings.t("Running")
        task.error -> KettuStrings.t("Error")
        task.status == TaskStatus.CANCELLED -> KettuStrings.t("Stopped")
        else -> KettuStrings.t("Done")
    }
    val statusColor = when {
        task.needsYou -> colors.att
        task.error -> colors.dangerStrong
        else -> colors.ink3
    }
    val note = listOfNotNull(
        statusLine,
        task.workflowName.takeIf { it.isNotBlank() },
        hostName.takeIf { showHost && !it.isNullOrBlank() },
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WorkflowSegmentedRing(
            steps = task.toSegmentStates(),
            size = 24.dp,
            strokeWidth = 2.5.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title.ifBlank { task.workflowName },
                style = KettuType.rowTitle.copy(fontSize = 15.sp),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = note,
                style = KettuType.facts.copy(fontSize = 12.5.sp),
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        KettuIconView(KettuIcon.ChevronRight, size = 13.dp, tint = colors.faint)
    }
}

@Composable
private fun LibraryRoutineRow(
    entry: ScopedRoutineEntry,
    offline: Boolean,
    onClick: () -> Unit,
) {
    val colors = Palette.colors
    val routine = entry.routine
    val subtitlePair: Pair<String, Color> = when {
        entry.isFailed -> {
            val failures = maxOf(1, routine.unseen.failed)
            val label = if (failures > 1) {
                KettuStrings.tf("%d failures in a row", failures)
            } else {
                KettuStrings.t("Last run failed")
            }
            label to colors.dangerStrong
        }
        routine.activity is Routine.Activity.Running || routine.activity is Routine.Activity.Starting -> KettuStrings.t("Running") to colors.control
        entry.isOff -> KettuStrings.t("Off") to colors.ink3
        else -> KettuStrings.t("Scheduled") to colors.ink3
    }
    val trailText = formatCompactRoutineNext(routine)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (offline) 0.55f else 1f)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (entry.isFailed) colors.dangerTint else colors.selected),
            contentAlignment = Alignment.Center,
        ) {
            KettuIconView(
                KettuIcon.Routines,
                size = 16.dp,
                tint = if (entry.isFailed) colors.dangerStrong else colors.ink2,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = routine.name,
                style = KettuType.rowTitle.copy(fontSize = 15.sp),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitlePair.first,
                style = KettuType.facts.copy(fontSize = 12.5.sp),
                color = subtitlePair.second,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailText != null) {
            Text(
                text = trailText,
                style = KettuType.facts.copy(fontSize = 12.5.sp),
                color = colors.ink3,
                maxLines = 1,
            )
        }
        KettuIconView(KettuIcon.ChevronRight, size = 13.dp, tint = colors.faint)
    }
}

private fun formatCompactRoutineNext(routine: Routine): String? {
    if (routine.state == Routine.State.Done) return KettuStrings.t("Done")
    if (!routine.enabled || routine.state == Routine.State.Off) return KettuStrings.t("Off")
    val nextMs = routine.nextRunAt?.toLong() ?: return null
    val zone = ZoneId.systemDefault()
    val target = Instant.ofEpochMilli(nextMs).atZone(zone)
    val today = Instant.now().atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(today, target.toLocalDate())
    return when {
        days <= 0L -> target.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
        days == 1L -> KettuStrings.t("Tomorrow")
        days in 2L..6L -> target.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        else -> target.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    }
}

@Composable
private fun LibraryLoadingRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = Palette.colors.ink3,
        )
    }
}

@Composable
private fun LibraryCardEmptyRow(
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = Palette.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = text,
            style = KettuType.facts.copy(fontSize = 13.5.sp),
            color = colors.ink3,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            KettuButton(
                text = actionLabel,
                style = KettuButtonStyle.Subtle,
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun LibraryEmptyCard(
    icon: KettuIcon,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    LibraryGroupedCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KettuIconView(icon, size = 32.dp, tint = colors.ink3)
            Spacer(Modifier.height(12.dp))
            Text(text = title, style = KettuType.rowTitle.copy(fontSize = 17.sp), color = colors.ink)
            Spacer(Modifier.height(6.dp))
            Text(text = body, style = KettuType.facts, color = colors.ink3)
            Spacer(Modifier.height(16.dp))
            KettuButton(text = actionLabel, style = KettuButtonStyle.Primary, onClick = onAction)
        }
    }
}

/** Full Workflow tasks list screen pushed from Library -> Workflow tasks -> See all. */
@Composable
fun WorkflowTasksListScreen(
    app: AppModel,
    onBack: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    LocalLanguageVersion.current
    val colors = Palette.colors
    val appState by app.state.collectAsState()
    val hosts = appState.hosts
    val hostStates = hosts.associate { it.id to it.state.collectAsState().value }

    val allTasks = remember(hosts, hostStates) {
        hosts.flatMap { host ->
            hostStates[host.id]?.tasks.orEmpty()
                .filter { it.archivedAt == null }
                .map { ScopedTaskEntry(host, it) }
        }.sortedWith(
            compareBy<ScopedTaskEntry> { it.standRank }
                .thenByDescending { it.task.updatedAt },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.desk)
            .topSafeInsetPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KettuTopBarIconButton(
                icon = KettuIcon.ChevronLeft,
                contentDescription = KettuStrings.t("Back"),
                onClick = onBack,
            )
            Text(
                text = KettuStrings.t("Workflow tasks"),
                style = KettuType.navTitle,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (allTasks.isEmpty()) {
                item {
                    LibraryGroupedCard {
                        LibraryCardEmptyRow(
                            text = KettuStrings.t("Work carried through steps, from a plan to a pull request."),
                            actionLabel = KettuStrings.t("Start one"),
                            onAction = { onNavigate(AppRoute.NewSession()) },
                        )
                    }
                }
            } else {
                item {
                    LibraryGroupedCard {
                        allTasks.forEachIndexed { idx, entry ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colors.lineSubtle,
                                    modifier = Modifier.padding(start = 52.dp),
                                )
                            }
                            LibraryTaskRow(
                                entry = entry,
                                hostName = hostStates[entry.host.id]?.name,
                                showHost = hosts.size > 1,
                                onClick = { onNavigate(AppRoute.Task(TaskRef(entry.host.id, entry.task.id))) },
                            )
                        }
                    }
                }
            }
        }
    }
}
