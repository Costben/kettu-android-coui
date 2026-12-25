package sh.kettu.android.ui.home

import android.os.Build
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.shape.CouiShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.AppUiState
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.HomeSize
import sh.kettu.android.ui.common.KeptPart
import sh.kettu.android.ui.common.LocalCouiContentBackdrop
import sh.kettu.android.ui.common.LocalKettuHazeState
import sh.kettu.android.ui.common.LocalTopBarOverlayPadding
import sh.kettu.android.ui.common.LocalTopBarScrollReporter
import sh.kettu.android.ui.common.ProvideKettuCouiBackdrop
import sh.kettu.android.ui.common.collectSliceAsState
import sh.kettu.android.ui.common.keepsClosingTap
import sh.kettu.android.ui.common.kettuHazeSource
import sh.kettu.android.ui.common.rememberKept
import sh.kettu.android.ui.common.rememberKettuHazeState
import sh.kettu.android.ui.common.rememberLazyListScrolledState
import sh.kettu.android.ui.hosts.PendingPairingBanner
import sh.kettu.android.ui.main.pickerConnection
import sh.kettu.android.ui.main.rememberBottomBarRoom
import sh.kettu.kit.model.HomeProjectLayout
import sh.kettu.kit.model.HomeProjectSort
import sh.kettu.kit.model.resolveHomeTreeExpanded

/** What Home reads of the app; anything else that changes does not draw it again. */
private data class HomeSettings(
    val hosts: List<HostModel>,
    val hostFilter: String?,
    val online: Boolean,
    val only: HomeOnly,
    val layout: HomeProjectLayout,
    val sort: HomeProjectSort,
    val showEmpty: Boolean,
    val flatOrder: List<String>,
    val botOrder: List<String>,
    val folds: Map<String, Boolean>,
    val pinnedBots: Set<String>,
    val selecting: Boolean,
    val cleaning: Boolean,
) {
    fun open(key: String, byDefault: Boolean) = folds[key] ?: byDefault

    companion object {
        fun of(state: AppUiState) = HomeSettings(
            hosts = state.hosts,
            hostFilter = state.hostFilter,
            online = state.online,
            only = state.homeOnly,
            layout = state.homeProjectLayout,
            sort = state.homeProjectSort,
            showEmpty = state.homeShowEmptyProjects,
            flatOrder = state.homeFlatProjectOrder,
            botOrder = state.homeBotOrder,
            folds = state.homeFolds,
            pinnedBots = state.pinnedBots,
            selecting = state.selectingSessions,
            cleaning = state.cleaningBots,
        )
    }
}

/**
 * The computers as Home draws them. While a list scrolls or a row is moved it keeps still, and
 * otherwise it follows what they send a few times a second at most.
 */
@Stable
internal class HomeBoard(private val hosts: List<HostModel>) {
    var states by mutableStateOf(read())
        private set

    private fun read() = hosts.associate { it.id to it.state.value }

    fun refresh() {
        states = read()
    }

    suspend fun follow(moving: () -> Boolean) {
        merge(*hosts.map { it.state }.toTypedArray()).conflate().collect {
            snapshotFlow(moving).first { !it }
            refresh()
            delay(400)
        }
    }
}

/** One item of the list. A [head] stays at the top while what it heads passes under it. */
private class Entry(
    val key: String,
    val type: String,
    val head: Boolean = false,
    val stickyContent: (@Composable (progress: () -> Float) -> Unit)? = null,
    val content: @Composable () -> Unit,
)

/** Which part of a project card a row draws: the whole card, or one slice of a longer one. */
private enum class CardSlice { Only, Top, Middle, Bottom }

/** A row of the list, built before its slice in a project card is known. */
private class RowSpec(val key: String, val type: String, val content: @Composable () -> Unit)

/** COUI G2 continuous-curvature shape that rounds only the top or bottom corners of a sliced card. */
private class CouiSliceShape(
    private val radius: Dp,
    private val roundTop: Boolean,
    private val roundBottom: Boolean,
    private val cornerWeight: Float = 2.2f,
) : Shape {
    private val fullShape = CouiShape(radius, cornerWeight)

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (!roundTop && !roundBottom) return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        if (roundTop && roundBottom) return fullShape.createOutline(size, layoutDirection, density)
        val extraPx = with(density) { radius.toPx() }.coerceAtLeast(1f)
        val expanded = Size(size.width, size.height + extraPx)
        val fullPath = Path().apply {
            addOutline(fullShape.createOutline(expanded, layoutDirection, density))
            if (!roundTop) {
                translate(androidx.compose.ui.geometry.Offset(0f, -extraPx))
            }
        }
        val clipRect = Path().apply { addRect(Rect(0f, 0f, size.width, size.height)) }
        val result = Path().apply { op(fullPath, clipRect, PathOperation.Intersect) }
        return Outline.Generic(result)
    }
}

private val ProjectCardOnlyShape: Shape = CouiShape(18.dp, 2.2f)
private val ProjectCardTopShape: Shape = CouiSliceShape(18.dp, roundTop = true, roundBottom = false)
private val ProjectCardBottomShape: Shape = CouiSliceShape(18.dp, roundTop = false, roundBottom = true)

/** The rounded card behind one project: its heading, its sessions, and what else it holds. */
@Composable
private fun Modifier.projectCardSlice(slice: CardSlice): Modifier {
    val colors = Palette.colors
    val isTop = slice == CardSlice.Only || slice == CardSlice.Top
    val isBottom = slice == CardSlice.Only || slice == CardSlice.Bottom
    val shape = when (slice) {
        CardSlice.Only -> ProjectCardOnlyShape
        CardSlice.Top -> ProjectCardTopShape
        CardSlice.Middle -> RectangleShape
        CardSlice.Bottom -> ProjectCardBottomShape
    }
    return this
        .fillMaxWidth()
        .padding(top = if (isTop) 3.dp else 0.dp, bottom = if (isBottom) 3.dp else 0.dp, start = 14.dp, end = 14.dp)
        .clip(shape)
        .background(colors.card, shape)
}

/**
 * Home: the Bots and the projects of every computer in one list, grouped by computer when there are
 * several. A Bot opens its main chat, a project unfolds its sessions, and the bar over the list
 * picks the computer and leads to usage and search.
 */
@Composable
fun HomeScreen(
    app: AppModel,
    onNavigate: (AppRoute) -> Unit,
    transparentBackground: Boolean = false,
    /** What is open beside the list, whose row is marked. */
    beside: AppRoute? = null,
    topHeaderContent: (@Composable () -> Unit)? = null,
) {
    LocalLanguageVersion.current
    val colors = Palette.colors
    val settings by app.state.collectSliceAsState { HomeSettings.of(it) }
    val all = settings.hosts
    val filtered = all.firstOrNull { it.id == settings.hostFilter }
    // The page's own, so it is at the same row when another layout draws it.
    val listState = rememberKept(
        name = "list",
        save = { list: LazyListState -> buildJsonArray { add(list.firstVisibleItemIndex); add(list.firstVisibleItemScrollOffset) } },
        restore = { saved -> saved.jsonArray.map { it.jsonPrimitive.int }.let { (row, offset) -> LazyListState(row, offset) } },
    ) { LazyListState() }
    // The list keeps its first row where it is. At the top that would hide the tabs the sidebar puts over it.
    DisposableEffect(listState) {
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) listState.requestScrollToItem(0)
        onDispose { }
    }
    val reorder = rememberVerticalDragReorderState(listState)
    val board = remember(all) { HomeBoard(all) }
    LaunchedEffect(board) { board.follow { listState.isScrollInProgress || reorder.draggingItemKey != null } }
    val states = board.states
    val actions = rememberHomeActions(app, onNavigate)
    val hostsById = remember(all) { all.associateBy { it.id } }
    val pairs = remember(states, filtered) {
        (filtered?.let(::listOf) ?: all).mapNotNull { host -> states[host.id]?.let { host to it } }
    }
    val shownBotIds = remember(states) { shownProjectBotIds(states.values) }
    LaunchedEffect(settings.hostFilter, settings.layout, listState.isScrollInProgress) { actions.swiped = null }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(states) { nowMs = System.currentTimeMillis() }

    ReportDrawnWhen { all.isEmpty() || states.values.any { it.loaded || it.listError != null } }

    val scrolled by rememberLazyListScrolledState(listState)
    val reportScrolled by rememberUpdatedState(LocalTopBarScrollReporter.current)
    LaunchedEffect(scrolled) { reportScrolled?.invoke(scrolled) }

    val topPad = LocalTopBarOverlayPadding.current
    Box(Modifier.fillMaxSize().then(if (transparentBackground) Modifier else Modifier.background(colors.app))) {
        val pairingsReadout by app.knownHostStore.readout.collectAsState()
        if (all.isEmpty() && !pairingsReadout.complete) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPad + 16.dp, start = 16.dp, end = 16.dp, bottom = 24.dp),
                contentAlignment = androidx.compose.ui.Alignment.TopCenter,
            ) {
                sh.kettu.android.ui.hosts.DamagedPairingsCard(store = app.knownHostStore)
            }
        } else if (all.isEmpty()) {
            HomeNoComputer(
                onScan = { onNavigate(AppRoute.Pairing()) },
                onOther = { onNavigate(AppRoute.AddComputer) },
            )
        } else {
            val several = all.size > 1 && filtered == null
            val pinSnapshot = remember(pairs, several, settings, shownBotIds) {
                HomeProjectsSnapshot.build(
                    hostPairs = pairs,
                    several = several,
                    layout = settings.layout,
                    sort = settings.sort,
                    showEmpty = settings.showEmpty && settings.only == HomeOnly.All,
                    flatOrder = settings.flatOrder,
                    shownBotIds = shownBotIds,
                    botOrder = settings.botOrder,
                    localPinnedBots = settings.pinnedBots,
                )
            }
            val content = remember(pairs, settings, shownBotIds) {
                HomeContent.build(
                    hostPairs = pairs,
                    pairedCount = all.size,
                    layout = settings.layout,
                    sort = settings.sort,
                    showEmpty = settings.showEmpty,
                    flatOrder = settings.flatOrder,
                    botOrder = settings.botOrder,
                    only = settings.only,
                    shownBotIds = shownBotIds,
                )
            }
            val open = remember(content, pinSnapshot, settings.folds) {
                val allProjects = (
                    content.allProjects +
                        pinSnapshot.pinned.projects +
                        pinSnapshot.groups.flatMap { it.computerPinned.projects }
                    ).distinctBy { it.id }
                resolveHomeTreeExpanded(allProjects.map { it.treeMeta }, savedFolds = settings.folds)
            }
            val entries = HomeEntries(
                app = app,
                actions = actions,
                board = board,
                settings = settings,
                filtered = filtered,
                pairs = pairs,
                content = content,
                pinSnapshot = pinSnapshot,
                open = open,
                reorder = reorder,
                beside = beside,
                nowMs = nowMs,
            ).build(topHeaderContent)
            CompositionLocalProvider(LocalHomeStates provides states, LocalHomeHosts provides hostsById) {
                val useCouiBlur = Build.VERSION.SDK_INT >= 34
                val listHazeState = if (useCouiBlur) null else rememberKettuHazeState()
                val backdropGround by rememberUpdatedState(colors.app)
                // Always fill the recorded list backdrop with the opaque page ground before list rows
                // so light-mode ColorDodge/Luminosity glass pills in HeldHead never sample alpha-0 black.
                val listBackdrop = if (useCouiBlur) {
                    rememberCouiBackdrop(drawSource = {
                        drawRect(backdropGround)
                        drawContent()
                    })
                } else {
                    null
                }
                val latestEntries by rememberUpdatedState(entries)
                val heldKey by remember(listState) {
                    derivedStateOf { resolveHeldHeaderKey(listState, latestEntries) }
                }
                Box(Modifier.fillMaxSize()) {
                    // Sibling 1: pure LazyColumn sampling source (single blur engine per API level; never self-samples).
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (listBackdrop != null) Modifier.couiBackdrop(listBackdrop) else Modifier)
                            .then(if (transparentBackground) Modifier else Modifier.background(colors.app))
                            .then(if (listHazeState != null) Modifier.kettuHazeSource(listHazeState) else Modifier),
                    ) {
                        CompositionLocalProvider(
                            LocalKettuHazeState provides null,
                            LocalCouiContentBackdrop provides null,
                        ) {
                            LazyColumn(
                                state = listState,
                                overscrollEffect = rememberCouiOverscrollEffect(),
                                userScrollEnabled = reorder.draggingItemKey == null,
                                modifier = Modifier.fillMaxSize().keepsClosingTap(),
                                contentPadding = PaddingValues(top = topPad, bottom = rememberBottomBarRoom(app) + 24.dp),
                            ) {
                                items(entries, key = { it.key }, contentType = { it.type }) { entry ->
                                    val moved = reorder.draggingItemKey == entry.key
                                    val hiddenHead = entry.head && heldKey == entry.key
                                    Box(
                                        Modifier
                                            .then(if (moved) Modifier else Modifier.animateItem())
                                            .fillMaxWidth()
                                            .liftedWhileMoved(reorder, entry.key)
                                            .graphicsLayer { alpha = if (hiddenHead) 0f else 1f }
                                            .then(if (hiddenHead) Modifier.clearAndSetSemantics {} else Modifier),
                                    ) {
                                        if (entry.head) {
                                            CompositionLocalProvider(LocalHomeHeaderInteractive provides !hiddenHead) {
                                                entry.content()
                                            }
                                        } else {
                                            entry.content()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // Sibling 2: floating sticky header overlay outside the sampling scope.
                    ProvideKettuCouiBackdrop(listBackdrop) {
                        CompositionLocalProvider(LocalKettuHazeState provides listHazeState) {
                            HeldHead(
                                listState = listState,
                                entries = entries,
                                heldKey = heldKey,
                                modifier = Modifier.padding(top = topPad),
                            )
                        }
                    }
                }
            }
        }
    }

    HomeActionsHost(actions)
    KeptPart("clean-bots", open = settings.cleaning) {
        if (settings.cleaning) {
            val routines by app.requests.state.collectSliceAsState { it.routinesByHost }
            val idle = remember(pairs, routines) { idleBots(pairs, routines) }
            if (idle.isEmpty()) {
                LaunchedEffect(Unit) { app.setCleaningBots(false) }
            } else {
                IdleBotsCleanupSheet(items = idle, onDismiss = { app.setCleaningBots(false) })
            }
        }
    }
}

private fun resolveHeldHeaderKey(listState: LazyListState, rows: List<Entry>): String? {
    val visible = listState.layoutInfo.visibleItemsInfo
    val top = visible.lastOrNull { it.offset <= 0 } ?: return null
    val index = (minOf(top.index, rows.lastIndex) downTo 0).firstOrNull { rows[it].head } ?: return null
    return rows[index].key
}

/**
 * The heading of what is at the top of the list, always held beneath the first header bar as
 * independent floating glass capsules with no horizontal bar spanning between them, until the next
 * group pushes it away.
 */
@Composable
private fun HeldHead(
    listState: LazyListState,
    entries: List<Entry>,
    heldKey: String?,
    modifier: Modifier,
) {
    val key = heldKey ?: return
    val entry = entries.firstOrNull { it.key == key } ?: return
    val latest by rememberUpdatedState(entries)
    val density = LocalDensity.current
    val defaultHeightPx = with(density) { HomeSize.Row.roundToPx() }
    var height by remember { mutableIntStateOf(defaultHeightPx) }
    val nextOffsetPx: () -> Int? = remember(listState) {
        {
            listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                item.offset > 0 && latest.getOrNull(item.index)?.head == true
            }?.offset
        }
    }
    val pushLinear: () -> Float = remember(nextOffsetPx) {
        {
            val next = nextOffsetPx()
            if (next != null && height > 0 && next < height) {
                (next.toFloat() / height.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
        }
    }

    // Outer container stays anchored at topPad (Row 2 top edge) with clip = false so capsule shadows breathe freely.
    Box(
        modifier
            .fillMaxWidth()
            .onSizeChanged { if (it.height > 0) height = it.height },
    ) {
        // Clip strictly at Row 2's top edge only while the next header pushes the old one upward,
        // preventing departing capsules from overlapping Row 1 while never clipping resting shadows.
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val next = nextOffsetPx()
                    clip = next != null && height > 0 && next < height
                },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .offset {
                        val next = nextOffsetPx()
                        IntOffset(0, if (next != null && next < height) next - height else 0)
                    }
                    .graphicsLayer {
                        val ratio = pushLinear()
                        val pushAlpha = ratio * ratio
                        alpha = pushAlpha
                        clip = false
                        if (pushAlpha < 1f) {
                            outsets = LayerOutsets(24.dp)
                        }
                    },
            ) {
                val sticky = entry.stickyContent
                if (sticky != null) {
                    sticky { 1f }
                } else {
                    entry.content()
                }
            }
        }
    }
}

/** Puts Home's list together. */
private class HomeEntries(
    private val app: AppModel,
    private val actions: HomeActions,
    private val board: HomeBoard,
    private val settings: HomeSettings,
    private val filtered: HostModel?,
    private val pairs: List<Pair<HostModel, HostUiState>>,
    private val content: HomeContent,
    private val pinSnapshot: HomeProjectsSnapshot,
    private val open: Map<String, Boolean>,
    private val reorder: VerticalDragReorderState,
    private val beside: AppRoute?,
    private val nowMs: Long,
) {
    private val out = ArrayList<Entry>()
    private val several = settings.hosts.size > 1
    private val moving = reorder.draggingItemKey != null

    private fun filteredProjects(items: List<HomeProject>): List<HomeProject> {
        val shown = items.mapNotNull { item ->
            val nodes = item.nodes.filter { settings.only.holds(it) }
            if (nodes.isEmpty() && (item.project == null || settings.only != HomeOnly.All)) null else item.copy(nodes = nodes)
        }
        return shown.filter { it.project != null } + shown.filter { it.project == null }
    }

    private val pinnedBots = pinSnapshot.pinned.bots.filter(settings.only::holds)
    private val pinnedProjects = filteredProjects(pinSnapshot.pinned.projects)
    private val pinnedNodes = pinSnapshot.pinned.nodes.filter(settings.only::holds)
    private val hasPinned = pinnedBots.isNotEmpty() || pinnedProjects.isNotEmpty() || pinnedNodes.isNotEmpty()
    private val hasAnyComputerPinned = pinSnapshot.groups.any { group ->
        group.computerPinned.bots.any(settings.only::holds) ||
            filteredProjects(group.computerPinned.projects).isNotEmpty() ||
            group.computerPinned.nodes.any(settings.only::holds)
    }
    private val isListEmpty = content.isEmpty && !hasPinned && !hasAnyComputerPinned

    private fun row(key: String, type: String, card: CardSlice? = null, content: @Composable () -> Unit) {
        out += Entry(key, type, content = {
            if (card == null) {
                content()
            } else {
                Box(Modifier.projectCardSlice(card)) { content() }
            }
        })
    }

    private fun head(
        key: String,
        stickyContent: (@Composable (progress: () -> Float) -> Unit)? = null,
        content: @Composable () -> Unit,
    ) {
        out += Entry("head:$key", "head", head = true, stickyContent = stickyContent, content = content)
    }

    fun build(top: (@Composable () -> Unit)?): List<Entry> {
        if (top != null) row("top", "top") { top() }
        notices()
        when {
            pairs.none { it.second.loaded || it.second.listFailed } -> row("loading", "loading") { HomeLoading() }
            // What is there is not known, so nothing offers a first Bot or project.
            isListEmpty && pairs.any { it.second.listFailed } -> Unit
            isListEmpty && settings.only == HomeOnly.All -> fresh()
            else -> {
                if (isListEmpty) {
                    row("nothing", "note") {
                        HomeRowFrame {
                            LineText(KettuStrings.t("Nothing here right now"), listText(16f), Palette.colors.ink3)
                        }
                    }
                }
                pinned()
                if (content.parts) parts() else content.groups.forEach(::computer)
            }
        }
        return out.distinctBy { it.key }
    }

    // MARK: What stands above the list

    private fun notices() {
        row("pairing", "pairing") {
            val waiting by app.pairingRequests.state.collectSliceAsState { it.dismissedCards.isNotEmpty() }
            if (waiting) PendingPairingBanner(app, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        val away = filtered?.let { host -> pairs.firstOrNull { it.first === host }?.second }?.takeIf { it.isAway }
        if (!settings.online) {
            row("notice:network", "notice") {
                val at = pairs.mapNotNull { it.second.lastOnlineMs }.maxOrNull()
                HomeNotice(
                    KettuIcon.WifiOff,
                    KettuStrings.tf("Your %@ is offline", KettuStrings.t("phone")),
                    note = at?.let { KettuStrings.tf("As of %@", formatRelativeClock(it.toDouble(), nowMs)) },
                )
            }
        } else if (away != null) {
            row("notice:away", "notice") {
                val regions by app.regionSnapshot.collectAsState()
                HomeNotice(
                    KettuIcon.WifiOff,
                    away.pickerConnection(regions, app.regions.main, nowMs),
                    button = KettuStrings.t("Retry"),
                    onButton = { filtered.remote?.retry() },
                )
            }
        }
        pairs.filter { it.second.listFailed }.forEach { (host, state) ->
            row("notice:lists:${host.id}", "notice") {
                HomeNotice(
                    KettuIcon.Alert,
                    if (pairs.size > 1) KettuStrings.tf("Couldn't load the sessions on %@", state.name) else KettuStrings.t("Couldn't load the sessions"),
                    reason = state.listError,
                    button = KettuStrings.t("Retry"),
                    onButton = host::retryLists,
                )
            }
        }
        if (settings.only != HomeOnly.All) {
            row("notice:filter", "notice") {
                HomeNotice(
                    KettuIcon.Filter,
                    KettuStrings.tf("Filter: %@", settings.only.label),
                    button = KettuStrings.t("Clear"),
                    onButton = { app.setHomeOnly(HomeOnly.All) },
                )
            }
        }
    }

    // MARK: The list

    private fun pinned() {
        if (!hasPinned) return
        val showComputer = several && filtered == null
        head(
            key = "pinned",
            stickyContent = { progress -> StickyPinnedHeader(progress) },
        ) { HomePinnedHeader() }
        if (pinnedBots.isNotEmpty()) {
            bots(pinnedBots, "pinned", showComputerName = showComputer)
        }
        pinnedProjects.forEach { item ->
            project(item, across = showComputer, place = null)
        }
        pinnedNodes.forEach { node ->
            node(node, HomeNodePlace.Top, if (showComputer) node.hostState.name else null)
        }
    }

    private fun node(node: HomeNode, place: HomeNodePlace, computer: String? = null) =
        row("node:${node.stableListKey}", "node") {
            HomeNodeRow(actions, node, nowMs, place, computer = computer, selected = isOpen(node))
        }

    private fun nodeSpec(node: HomeNode, place: HomeNodePlace): RowSpec =
        RowSpec("node:${node.stableListKey}", "node") {
            HomeNodeRow(actions, node, nowMs, place, selected = isOpen(node), inCard = true)
        }

    private fun computer(group: HomeContent.Group) {
        val key = homeHostFoldKey(group.host.id)
        val unfolded = settings.open(key, true)
        val first = group === content.groups.first() && !hasPinned
        val connection = group.hostState.compactHeaderConnection(nowMs)
        val hostGroup = pinSnapshot.groups.firstOrNull { it.host.id == group.host.id }
        val compPinnedBots = hostGroup?.computerPinned?.bots.orEmpty().filter(settings.only::holds)
        val compPinnedProjects = filteredProjects(hostGroup?.computerPinned?.projects.orEmpty())
        val compPinnedNodes = hostGroup?.computerPinned?.nodes.orEmpty().filter(settings.only::holds)
        val unpinnedBots = pinSnapshot.unpinnedBots.filter { it.host === group.host && settings.only.holds(it) }
        val waiting = if (settings.only == HomeOnly.All && hostGroup != null) hostGroup.waitingCount else group.waiting
        val running = if (settings.only == HomeOnly.All && hostGroup != null) hostGroup.runningCount else group.running
        head(
            key = key,
            stickyContent = { progress ->
                StickyComputerHeader(
                    actions = actions,
                    host = group.host,
                    state = group.hostState,
                    connection = connection,
                    folded = !unfolded,
                    waiting = waiting,
                    running = running,
                    progress = progress,
                    onToggle = { app.setHomeFold(key, !unfolded) },
                )
            },
        ) {
            HomeComputerHeader(
                actions, group.host, group.hostState,
                connection = connection,
                folded = !unfolded, first = first, waiting = waiting, running = running,
            ) { app.setHomeFold(key, !unfolded) }
        }
        if (!unfolded) return
        if (compPinnedBots.isNotEmpty()) {
            bots(compPinnedBots, "${group.host.id}:pin", showComputerName = false)
        }
        compPinnedProjects.forEach { item ->
            project(item, across = false, place = null)
        }
        compPinnedNodes.forEach { node ->
            node(node, HomeNodePlace.Top, computer = null)
        }
        bots(unpinnedBots, group.host.id)
        projects(group.projects, across = false, scope = group.host.id)
        if (
            compPinnedBots.isEmpty() &&
            compPinnedProjects.isEmpty() &&
            compPinnedNodes.isEmpty() &&
            unpinnedBots.isEmpty() &&
            group.projects.isEmpty() &&
            group.hostState.isLive &&
            !group.hostState.listFailed
        ) {
            row("first-project:${group.host.id}", "first") { HomeFirstProjectRow(actions, group.host) }
        }
    }

    private fun parts() {
        val online = pairs.filter { it.second.isLive }
        val everything = settings.only == HomeOnly.All
        val shown = pinSnapshot.unpinnedBots.filter(settings.only::holds)
        if (shown.isNotEmpty() || (everything && online.isNotEmpty())) {
            val botsTitle = KettuStrings.t("Bots")
            val newBotLabel = KettuStrings.t("New Bot")
            val onAddBot: (HostModel) -> Unit = { host -> actions.open(AppRoute.NewBot(hostId = host.id)) }
            head(
                key = "bots",
                stickyContent = { progress -> StickyPartHeader(botsTitle, online, newBotLabel, progress, onAddBot) },
            ) {
                HomePartHeader(botsTitle, online, newBotLabel, onAddBot)
            }
            if (shown.isEmpty()) row("first-bot", "first") { HomeFirstBotRow(actions, online.first().first) }
            bots(shown, "all")
        }
        if (content.projects.isNotEmpty() || everything) {
            val projectsTitle = KettuStrings.t("Projects")
            val openProjectLabel = KettuStrings.t("Open project")
            val onOpenProject: (HostModel) -> Unit = { host -> actions.asks.openingProjectOn = host }
            head(
                key = "projects",
                stickyContent = { progress -> StickyPartHeader(projectsTitle, online, openProjectLabel, progress, onOpenProject) },
            ) {
                HomePartHeader(projectsTitle, online, openProjectLabel, onOpenProject)
            }
            projects(content.projects, across = pairs.size > 1, scope = "all")
            if (content.projects.isEmpty() && online.isNotEmpty()) {
                row("first-project", "first") { HomeFirstProjectRow(actions, online.first().first) }
            }
        }
    }

    private fun bots(
        items: List<HomeBotItem>,
        scope: String,
        showComputerName: Boolean = pairs.size > 1 && settings.layout == HomeProjectLayout.FLAT,
    ) {
        val group = "bots:$scope"
        val ordered = reorder.orderedForGroup(group, items) { "bot:${it.key}" }
        val keys = ordered.map { "bot:${it.key}" }
        ordered.forEach { item ->
            val chatsOpen = !moving && settings.open(item.chatsFoldKey, false) && item.openChats.size > 1
            row("bot:${item.key}", "bot") {
                HomeBotRow(
                    actions, item, nowMs,
                    place = if (showComputerName) item.hostState.name else null,
                    open = chatsOpen,
                    selected = isOpen(item),
                    drag = HomeDrag(reorder, "bot:${item.key}", group, keys, enabled = keys.size > 1) { from, to, before, _ ->
                        HomeBotOrder.move(
                            movingKey = before[from].removePrefix("bot:"),
                            targetKey = before[to].removePrefix("bot:"),
                            shownKeys = before.map { it.removePrefix("bot:") },
                            savedOrder = settings.botOrder,
                        )?.let(app::setHomeBotOrder)
                    },
                    onToggleChats = { app.setHomeFold(item.chatsFoldKey, !chatsOpen) },
                )
            }
            if (chatsOpen) {
                item.openChats.forEachIndexed { index, chat ->
                    row("chat:${item.key}/${chat.id}", "chat") {
                        HomeBotChatRow(actions, item, chat, main = index == 0, selected = isOpen(item, chat.id), nowMs = nowMs)
                    }
                }
            }
        }
    }

    private fun projects(items: List<HomeProject>, across: Boolean, scope: String) {
        val own = settings.sort == HomeProjectSort.CUSTOM
        val (named, loose) = items.partition { it.project != null }
        val shown = if (own) {
            val (pinned, others) = named.partition { it.isPinned }
            placed(pinned, "$scope:pin") + placed(others, "$scope:unpin") + loose.map { it to null }
        } else {
            items.map { it to null }
        }
        shown.forEach { (item, place) -> project(item, across, place) }
    }

    private class Place(val group: String, val keys: List<String>)

    private fun placed(items: List<HomeProject>, group: String): List<Pair<HomeProject, Place?>> {
        val ordered = reorder.orderedForGroup(group, items) { "project:${it.id}" }
        val place = Place(group, ordered.map { "project:${it.id}" })
        return ordered.map { it to place }
    }

    private fun project(item: HomeProject, across: Boolean, place: Place?) {
        val key = "project:${item.id}"
        val unfolded = open[item.foldKey] == true && !moving
        val movable = place != null && place.keys.size > 1 && settings.only == HomeOnly.All && item.project != null &&
            (across || (item.hostState.isLive && item.project.canMove))
        val specs = ArrayList<RowSpec>()
        specs += RowSpec(key, "project") {
            HomeProjectRow(
                actions, item, nowMs,
                open = unfolded,
                place = if (across) item.hostState.name else null,
                drag = HomeDrag(reorder, key, place?.group.orEmpty(), place?.keys.orEmpty(), movable) { from, to, before, after ->
                    fun ids(keys: List<String>) = keys.map { it.removePrefix("project:") }
                    actions.moveProject(across, item.isPinned, item.host, ids(before), ids(after), from, to)
                    board.refresh()
                },
                onToggle = { app.setHomeFold(item.foldKey, !unfolded) },
            )
        }
        if (unfolded) {
            val rows = item.visibleRows
            rows.forEach { work ->
                if (work.botId == null) {
                    work.nodes.forEach { specs += nodeSpec(it, HomeNodePlace.Project) }
                } else {
                    specs += botWorkSpecs(work)
                }
            }
            if (item.nodes.size > rows.sumOf { it.nodes.size }) {
                specs += RowSpec("more:${item.id}", "more") {
                    HomeMoreRow(actions, item.nodes.size, item.hostState.isAway) { actions.openProject(item) }
                }
            }
        }
        val last = specs.lastIndex
        specs.forEachIndexed { index, spec ->
            val slice = when {
                specs.size == 1 -> CardSlice.Only
                index == 0 -> CardSlice.Top
                index == last -> CardSlice.Bottom
                else -> CardSlice.Middle
            }
            row(spec.key, spec.type, card = slice) { spec.content() }
        }
    }

    /** A Bot's work sessions in a project, folded until the user opens them. */
    private fun botWorkSpecs(work: HomeRow): List<RowSpec> {
        val unfolded = settings.open(work.id, false)
        val specs = ArrayList<RowSpec>()
        specs += RowSpec("work:${work.id}", "work") {
            HomeBotWorkRow(actions, work, unfolded, selected = !unfolded && work.nodes.any(::isOpen), nowMs = nowMs, onToggle = {
                app.setHomeFold(work.id, !unfolded)
            }, inCard = true)
        }
        if (unfolded) work.nodes.forEach { specs += nodeSpec(it, HomeNodePlace.UnderBot) }
        return specs
    }

    /** Nothing on any computer shown yet. */
    private fun fresh() {
        val host = pairs.firstOrNull { it.second.isLive }?.first
        if (host == null) {
            pairs.forEachIndexed { index, (away, state) ->
                row("away:${away.id}", "head") {
                    HomeComputerHeader(
                        actions, away, state, state.compactHeaderConnection(nowMs),
                        folded = false, first = index == 0, waiting = 0, running = 0,
                    ) {}
                }
            }
            return
        }
        val botsTitle = KettuStrings.t("Bots")
        head(key = "bots", stickyContent = { progress -> StickyPartHeader(botsTitle, emptyList(), "", progress) {} }) {
            HomePartTitle(botsTitle)
        }
        row("first-bot", "first") { HomeFirstBotRow(actions, host) }
        val projectsTitle = KettuStrings.t("Projects")
        head(key = "projects", stickyContent = { progress -> StickyPartHeader(projectsTitle, emptyList(), "", progress) {} }) {
            HomePartTitle(projectsTitle)
        }
        row("first-project", "first") { HomeFirstProjectRow(actions, host) }
    }

    // MARK: What is open beside the list

    private fun isOpen(node: HomeNode): Boolean = when (beside) {
        is AppRoute.Session -> beside.ref.hostId == node.host.id && beside.ref.sessionId == node.session?.id
        is AppRoute.Task -> beside.ref.hostId == node.host.id && beside.ref.taskId == node.task?.id
        else -> false
    }

    private fun isOpen(item: HomeBotItem): Boolean =
        beside is AppRoute.BotChat && beside.hostId == item.host.id && beside.botId == item.bot.id &&
            (beside.chatId == item.openChats.firstOrNull()?.id || !settings.open(item.chatsFoldKey, false))

    private fun isOpen(item: HomeBotItem, chatId: String): Boolean =
        beside is AppRoute.BotChat && beside.hostId == item.host.id && beside.botId == item.bot.id && beside.chatId == chatId
}

/** The Bots, on any computer, whose work sessions show in their projects. */
internal fun shownProjectBotIds(states: Collection<HostUiState>): Set<String> =
    states.flatMapTo(HashSet()) { state -> state.bots.filter { it.showsWorkInProjects }.map { it.id } }
