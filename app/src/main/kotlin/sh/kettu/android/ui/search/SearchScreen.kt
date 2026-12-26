package sh.kettu.android.ui.search
import sh.kettu.android.ui.common.findCaseInsensitiveMatchSpans
import sh.kettu.android.ui.common.topSafeInsetPadding
import java.util.Locale

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import sh.kettu.android.ui.common.kettuCouiHorizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.topappbar.TopAppBarSurface
import sh.kettu.android.ui.common.LocalInsideCouiTopAppBarSurface
import sh.kettu.android.ui.common.PHONE_TOP_BAR_HEIGHT_DP
import sh.kettu.android.ui.common.ProvideKettuCouiBackdrop
import sh.kettu.android.ui.common.rememberKettuCouiBackdrop
import sh.kettu.android.ui.common.rememberTopSafeInsetDp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.SessionRef
import sh.kettu.android.app.TaskRef
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.artifacts.artifactKindPalette
import sh.kettu.android.ui.artifacts.artifactKindShortName
import sh.kettu.android.ui.bots.BotAvatarView
import sh.kettu.android.ui.common.Bubble
import sh.kettu.android.ui.common.DotMatrix
import sh.kettu.android.ui.common.FilterChip
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.ListRow
import sh.kettu.android.ui.common.PopItem
import sh.kettu.android.ui.common.PopMenu
import sh.kettu.android.ui.common.SearchField
import sh.kettu.android.ui.common.SectionAction
import sh.kettu.android.ui.common.SectionTitle
import sh.kettu.android.ui.common.WorkflowSegmentedRing
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.popAnchor
import sh.kettu.android.ui.common.rememberKeptState
import sh.kettu.android.ui.common.rememberKettuHaptics
import sh.kettu.android.ui.common.rememberPopAnchor
import sh.kettu.android.ui.common.topSafeInsetPadding
import sh.kettu.android.ui.home.botRoute
import sh.kettu.android.ui.home.formatRelativeClock
import sh.kettu.android.ui.home.listText
import sh.kettu.android.ui.artifacts.artifactKindShortName
import sh.kettu.android.ui.home.projectDisplayName
import sh.kettu.android.ui.home.toSegmentStates
import sh.kettu.android.ui.routines.formatShortDateTime
import sh.kettu.kit.account.AccountStatus
import sh.kettu.kit.client.artifacts
import sh.kettu.kit.client.routines
import sh.kettu.kit.client.searchConversations
import sh.kettu.kit.core.HostRpcException
import sh.kettu.kit.model.ArtifactSummary
import sh.kettu.kit.model.Routine

/** How many of a group All shows before its chip has the rest. */
private const val SHOWN_IN_ALL = 5

/** The first title sits closer to what is above it than the others do. */
private val FirstTitle = 13.5.dp
private val NextTitle = 22.dp

/**
 * Shared live search session driving both [SearchScreen] and the in-place expanding search overlay
 * in [TabTopBar]: history, recent opened items, remote conversation search, local cache fallback,
 * scope filtering, and result navigation.
 */
@Stable
internal class KettuSearchSession(
    val query: String,
    val scope: SearchScope,
    val trimmed: String,
    val words: List<String>,
    val searches: List<String>,
    val opened: List<OpenedItem>,
    val hosts: List<HostPair>,
    val artifacts: Map<String, List<ArtifactSummary>>,
    val routines: Map<String, List<Routine>>,
    val results: SearchResults,
    val asking: Boolean,
    val onPickQuery: (String) -> Unit,
    val onPickScope: (SearchScope) -> Unit,
    val onRememberQuery: () -> Unit,
    val onRemoveSearch: (String) -> Unit,
    val onClearSearches: () -> Unit,
    val onOpenResult: (AppRoute, OpenedItem?) -> Unit,
)

@Composable
internal fun rememberKettuSearchSession(
    app: AppModel,
    active: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    scope: SearchScope,
    onScopeChange: (SearchScope) -> Unit,
    onNavigate: (AppRoute) -> Unit,
): KettuSearchSession {
    val language = LocalLanguageVersion.current
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val ui by app.state.collectAsState()
    val hosts = ui.hosts.map { it to it.state.collectAsState().value }
    val online = hosts.filter { it.second.linkVisual == HostLinkVisual.Online }
    val onlineIds = online.map { it.first.id }

    val trimmed = query.trim()
    val words = remember(trimmed) { searchWords(trimmed) }
    var searches by remember { mutableStateOf(SearchHistory.searches(context)) }
    var opened by remember { mutableStateOf(SearchHistory.opened(context)) }
    val artifacts = remember { mutableStateMapOf<String, List<ArtifactSummary>>() }
    val routines = remember { mutableStateMapOf<String, List<Routine>>() }
    var said by remember { mutableStateOf(emptyMap<String, String>()) }
    var asking by remember { mutableStateOf(false) }
    // The computers that answered that they have no conversation search.
    val noSearch = remember { mutableSetOf<String>() }

    LaunchedEffect(active) {
        if (active) {
            searches = SearchHistory.searches(context)
            opened = SearchHistory.opened(context)
        }
    }
    LaunchedEffect(active, onlineIds) {
        if (!active) return@LaunchedEffect
        for ((host, _) in online) {
            if (host.id !in artifacts) attempt { artifacts[host.id] = host.client.artifacts(deleted = false) }
            if (host.id !in routines) attempt { routines[host.id] = host.client.routines().routines }
        }
    }
    LaunchedEffect(active, trimmed, onlineIds) {
        if (!active) {
            asking = false
            return@LaunchedEffect
        }
        if (trimmed.isEmpty()) onScopeChange(SearchScope.All)
        if (trimmed.length < 2) {
            said = emptyMap()
            asking = false
            return@LaunchedEffect
        }
        asking = true
        delay(250)
        val answered = coroutineScope {
            online.filter { it.first.id !in noSearch }.map { (host, _) ->
                async {
                    try {
                        host.client.searchConversations(trimmed).hits.map { "${host.id}/${it.sessionId}" to it.snippet }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if ((e as? HostRpcException)?.code == "unknown_method") noSearch += host.id
                        emptyList()
                    }
                }
            }.awaitAll()
        }.flatten()
        val saved = savedMatches(words, hosts.filter { it.first.id in noSearch }, app.deviceCache)
        said = buildMap {
            putAll(saved)
            for ((key, line) in answered.asReversed()) put(key, line)
        }
        asking = false
    }

    val signedIn = app.account.status.collectAsState().value is AccountStatus.SignedIn
    val results = remember(active, words, hosts, artifacts.toMap(), routines.toMap(), said, signedIn, language) {
        if (active) findEverything(words, hosts, artifacts, routines, said, signedIn) else SearchResults()
    }
    val rememberCurrent = {
        if (trimmed.isNotEmpty()) searches = SearchHistory.add(context, trimmed)
    }
    val openResult: (AppRoute, OpenedItem?) -> Unit = { route, kept ->
        if (trimmed.isNotEmpty()) {
            rememberCurrent()
            if (kept != null) opened = SearchHistory.addOpened(context, kept)
        }
        focus.clearFocus()
        onNavigate(route)
    }
    return KettuSearchSession(
        query = query,
        scope = scope,
        trimmed = trimmed,
        words = words,
        searches = searches,
        opened = opened,
        hosts = hosts,
        artifacts = artifacts.toMap(),
        routines = routines.toMap(),
        results = results,
        asking = asking,
        onPickQuery = { text ->
            onQueryChange(text)
            searches = SearchHistory.add(context, text)
        },
        onPickScope = onScopeChange,
        onRememberQuery = rememberCurrent,
        onRemoveSearch = { text -> searches = SearchHistory.remove(context, text) },
        onClearSearches = { searches = SearchHistory.clear(context) },
        onOpenResult = openResult,
    )
}

/** Shared search results/history list rendered by both [SearchScreen] and [InlineSearchOverlay]. */
@Composable
internal fun SearchResultsBody(
    session: KettuSearchSession,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
) {
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) focus.clearFocus() }
    LazyColumn(
        modifier,
        list,
        overscrollEffect = rememberCouiOverscrollEffect(),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding + 30.dp),
    ) {
        if (session.trimmed.isNotEmpty()) {
            item("scope_chips") {
                ScopeChips(session.results, session.scope, session.onPickScope)
            }
        }
        if (session.trimmed.isEmpty()) {
                val recent = recentItems(session.opened, session.hosts, session.artifacts, session.routines)
                if (recent.isNotEmpty()) {
                    item("recent") { SectionTitle(KettuStrings.t("Recent"), top = FirstTitle) }
                    items(recent, { "recent/${it.key}" }) { hit ->
                        if (hit.work != null) {
                            WorkRow(hit.work, emptyList(), session.hosts.size > 1, session.onOpenResult)
                        } else {
                            LibraryRow(hit.library!!, emptyList(), session.onOpenResult)
                        }
                    }
                }
                if (session.searches.isNotEmpty()) {
                    item("searches") {
                        SectionTitle(KettuStrings.t("Recent searches"), top = if (recent.isEmpty()) FirstTitle else NextTitle) {
                            SectionAction(KettuStrings.t("Clear"), session.onClearSearches)
                        }
                    }
                    items(session.searches, { "search/$it" }) { text ->
                        PastSearch(
                            text,
                            Modifier.animateItem(),
                            onRemove = { session.onRemoveSearch(text) },
                        ) { session.onPickQuery(text) }
                    }
                }
            } else {
                found(
                    results = session.results,
                    scope = session.scope,
                    words = session.words,
                    text = session.trimmed,
                    asking = session.asking,
                    hosts = session.hosts,
                    onScope = session.onPickScope,
                    open = session.onOpenResult,
                )
            }
        }
}

/**
 * Self-contained overlay host for in-place search: only mounts [rememberKettuSearchSession] (and
 * therefore only collects host states / reads history / queries online hosts) while [visible] or
 * finishing its fade-out animation, keeping closed root tabs at zero extra recomposition cost.
 */
@Composable
internal fun InlineSearchHost(
    app: AppModel,
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    scope: SearchScope,
    onScopeChange: (SearchScope) -> Unit,
    topPadding: Dp,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
    couiBackdrop: CouiBackdrop? = null,
) {
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = sh.kettu.android.ui.common.Motion.snappy(0.24f),
        label = "inlineSearchOverlayAlpha",
    )
    if (!visible && alpha <= 0.01f) return
    val session = rememberKettuSearchSession(
        app = app,
        active = visible,
        query = query,
        onQueryChange = onQueryChange,
        scope = scope,
        onScopeChange = onScopeChange,
        onNavigate = onNavigate,
    )
    val bottom = WindowInsets.ime.union(WindowInsets.navigationBars).asPaddingValues().calculateBottomPadding()
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .then(if (couiBackdrop != null) Modifier.couiBackdrop(couiBackdrop) else Modifier)
            .background(Palette.colors.app)
            .pointerInput(visible) {
                if (visible) {
                    awaitPointerEventScope {
                        while (true) {
                            // Block taps from falling through empty areas below short results to the underlying tab.
                            awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                                .changes.forEach { it.consume() }
                        }
                    }
                }
            },
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            sh.kettu.android.ui.common.LocalKettuHazeState provides null,
            sh.kettu.android.ui.common.LocalCouiContentBackdrop provides null,
        ) {
            SearchResultsBody(
                session = session,
                bottomPadding = bottom,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPadding),
            )
        }
    }
}

/**
 * Search, opened with the keyboard up: the field and Cancel, what was opened and searched lately
 * until something is typed, then sessions, Bots, projects, library items and settings together,
 * each group under its title and the words marked. What was said is searched on each computer from
 * 2 characters; a computer that is offline is named at the end as not searched.
 */
@Composable
fun SearchScreen(app: AppModel, onBack: () -> Unit, onNavigate: (AppRoute) -> Unit) {
    val focus = LocalFocusManager.current
    var query by rememberKeptState("query") { "" }
    var scope by rememberKeptState("scope") { SearchScope.All }
    val session = rememberKettuSearchSession(
        app = app,
        active = true,
        query = query,
        onQueryChange = { query = it },
        scope = scope,
        onScopeChange = { scope = it },
        onNavigate = onNavigate,
    )
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(300)
        runCatching { field.requestFocus() }
    }
    val bottom = WindowInsets.ime.union(WindowInsets.navigationBars).asPaddingValues().calculateBottomPadding()
    val colors = Palette.colors
    val couiBackdrop = rememberKettuCouiBackdrop(colors.app)
    val topOverlayPadding = rememberTopSafeInsetDp() + PHONE_TOP_BAR_HEIGHT_DP.dp + 4.dp
    Box(Modifier.fillMaxSize().background(colors.app)) {
        SearchResultsBody(
            session = session,
            bottomPadding = bottom,
            topPadding = topOverlayPadding,
            modifier = Modifier
                .fillMaxSize()
                .couiBackdrop(couiBackdrop)
                .background(colors.app),
        )
        ProvideKettuCouiBackdrop(couiBackdrop) {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalInsideCouiTopAppBarSurface provides true,
            ) {
                TopAppBarSurface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    backdrop = couiBackdrop,
                    gradientColor = colors.app,
                    dark = colors.isDark,
                    useCouiBlur = true,
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .topSafeInsetPadding()
                            .defaultMinSize(minHeight = PHONE_TOP_BAR_HEIGHT_DP.dp)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SearchField(
                            query,
                            { query = it },
                            KettuStrings.t("Search"),
                            Modifier.weight(1f),
                            Modifier.focusRequester(field),
                        ) {
                            session.onRememberQuery()
                            focus.clearFocus()
                        }
                        CancelButton {
                            focus.clearFocus()
                            onBack()
                        }
                    }
                }
            }
        }
    }
}

private inline fun attempt(block: () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // A list that could not be read is left out of what is searched.
    }
}

@Composable
private fun CancelButton(onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .kettuCouiPressMotion()
            .kettuCouiGlassCapsule(shadowElevation = 4.dp)
            .clickable(press, null, role = Role.Button, onClick = onClick)
            .height(42.dp)
            .padding(horizontal = 15.dp),
        Alignment.Center,
    ) {
        Text(KettuStrings.t("Cancel"), style = listText(16f, FontWeight.Medium), color = Palette.colors.ink, maxLines = 1)
    }
}

@Composable
private fun ScopeChips(results: SearchResults, scope: SearchScope, onPick: (SearchScope) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .kettuCouiHorizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp)
            .animateContentSize(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (item in SearchScope.entries) {
            val count = results.count(item)
            if (item != SearchScope.All && item != scope && count == 0) continue
            val title = KettuStrings.t(item.title)
            FilterChip(if (item == SearchScope.All) title else "$title $count", on = item == scope) { onPick(item) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PastSearch(text: String, modifier: Modifier, onRemove: () -> Unit, onClick: () -> Unit) {
    val colors = Palette.colors
    val anchor = rememberPopAnchor()
    val haptics = rememberKettuHaptics()
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    Row(
        modifier
            .fillMaxWidth()
            .popAnchor(anchor)
            .background(if (pressed) colors.hover else Color.Transparent)
            .combinedClickable(
                press,
                null,
                role = Role.Button,
                onLongClickLabel = KettuStrings.t("Show menu"),
                onLongClick = {
                    haptics.longPress()
                    anchor.show()
                },
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(30.dp), Alignment.Center) { KettuIconView(KettuIcon.Clock, size = 18.dp, tint = colors.ink3) }
        Text(text, Modifier.weight(1f), style = KettuType.body, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    PopMenu(anchor) {
        listOf(PopItem(name = KettuStrings.t("Remove"), icon = KettuIcon.Trash, danger = true, action = onRemove))
    }
}

private class RecentHit(val work: WorkHit? = null, val library: LibraryHit? = null) {
    val key get() = work?.key ?: library!!.key
}

/** What was opened from Search lately, still there; the latest sessions before anything was. */
private fun recentItems(
    opened: List<OpenedItem>,
    hosts: List<HostPair>,
    artifacts: Map<String, List<ArtifactSummary>>,
    routines: Map<String, List<Routine>>,
): List<RecentHit> {
    val kept = opened.mapNotNull { item ->
        val host = hosts.firstOrNull { it.first.id == item.hostId } ?: return@mapNotNull null
        when (item.kind) {
            OpenedKind.Session -> host.second.session(item.id)?.let { RecentHit(WorkHit(host, it)) }
            OpenedKind.Artifact -> artifacts[item.hostId]?.firstOrNull { it.id == item.id }
                ?.let { RecentHit(library = LibraryHit(host, artifact = it)) }
            OpenedKind.Routine -> routines[item.hostId]?.firstOrNull { it.id == item.id }
                ?.let { RecentHit(library = LibraryHit(host, routine = it)) }
        }
    }
    if (kept.isNotEmpty()) return kept.take(6)
    return hosts.flatMap { host -> host.second.activeUserSessions.map { WorkHit(host, it) } }
        .sortedByDescending { it.at }.distinctBy { it.key }.take(4).map { RecentHit(it) }
}

private fun LazyListScope.found(
    results: SearchResults,
    scope: SearchScope,
    words: List<String>,
    text: String,
    asking: Boolean,
    hosts: List<HostPair>,
    onScope: (SearchScope) -> Unit,
    open: (AppRoute, OpenedItem?) -> Unit,
) {
    if (results.count(scope) == 0) {
        item("none") {
            if (asking) {
                Box(Modifier.fillMaxWidth().padding(top = 60.dp), Alignment.Center) {
                    DotMatrix(size = 22.dp, color = Palette.colors.ink3)
                }
            } else {
                NothingFound(text)
            }
        }
    }
    var first = true
    fun <T> group(of: SearchScope, hits: List<T>, key: (T) -> String, row: @Composable (T) -> Unit) {
        if (hits.isEmpty() || scope != SearchScope.All && scope != of) return
        val top: Dp = if (first) FirstTitle else NextTitle
        first = false
        val shown = if (scope == SearchScope.All) hits.take(SHOWN_IN_ALL) else hits
        item("title/$of") {
            SectionTitle(KettuStrings.t(of.title), top = top) {
                if (shown.size < hits.size) SectionAction(KettuStrings.tf("All %lld", hits.size)) { onScope(of) }
            }
        }
        items(shown, key) { row(it) }
    }
    group(SearchScope.Bots, results.bots, { it.key }) { hit ->
        val (host, state) = hit.host
        ListRow(
            marked(hit.bot.name, words),
            time = formatRelativeClock(hit.at),
            onClick = {
                open(hit.chatId?.let { AppRoute.BotChat(host.id, hit.bot.id, chatId = it) } ?: botRoute(host.id, hit.bot), null)
            },
            lead = { BotAvatarView(hit.bot.avatar, hit.bot.name, 30.dp, botId = hit.bot.id, host = host) },
        ) { if (hit.said != null) SaidLine(hit.said, words) else PlaceLine(null, state.name, state.platform) }
    }
    group(SearchScope.Sessions, results.sessions, { it.key }) { WorkRow(it, words, hosts.size > 1, open) }
    group(SearchScope.Projects, results.projects, { it.key }) { hit ->
        ListRow(
            marked(hit.project.name, words),
            onClick = { open(AppRoute.Project(hit.host.first.id, hit.project.path), null) },
            lead = { IconBubble(KettuIcon.Folder) },
        ) { Under(hit.host.second.name) }
    }
    group(SearchScope.Library, results.library, { it.key }) { LibraryRow(it, words, open) }
    group(SearchScope.Settings, results.settings, { "set/${it.id}" }) { entry ->
        ListRow(marked(entry.title, words), onClick = { open(entry.route, null) }, lead = { IconBubble(entry.icon) }) {
            when {
                entry.host != null -> PlaceLine(null, entry.host.name, entry.host.platform)
                // What it is about says why it was found, when its name does not.
                matches(entry.title, words) -> Under(KettuStrings.t("This phone"))
                else -> Under(marked(entry.detail, words))
            }
        }
    }
    items(hosts.filter { it.second.linkVisual != HostLinkVisual.Online }, { "away/${it.first.id}" }) { (_, state) ->
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HostSystemIcon(system = state.platform, size = 12.dp, tint = Palette.colors.ink3)
            Text(
                KettuStrings.tf("%@ is offline and was not searched.", state.name),
                style = KettuType.facts,
                color = Palette.colors.ink3,
            )
        }
    }
}

@Composable
private fun NothingFound(text: String) {
    val colors = Palette.colors
    Column(
        Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        KettuIconView(KettuIcon.Search, size = 40.dp, tint = colors.ink3)
        Text(
            KettuStrings.tf("No results for “%@”", text),
            style = listText(20f, FontWeight.SemiBold),
            color = colors.ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WorkRow(hit: WorkHit, words: List<String>, showHost: Boolean, open: (AppRoute, OpenedItem?) -> Unit) {
    val (host, state) = hit.host
    val session = hit.session
    val task = hit.task
    ListRow(
        marked(hit.title, words),
        time = formatRelativeClock(hit.at),
        onClick = {
            if (session != null) {
                open(AppRoute.Session(SessionRef(host.id, session.id)), OpenedItem(OpenedKind.Session, host.id, session.id))
            } else if (task != null) {
                open(AppRoute.Task(TaskRef(host.id, task.id)), null)
            }
        },
        lead = {
            Bubble {
                if (task != null) {
                    WorkflowSegmentedRing(steps = task.toSegmentStates(), size = 17.dp)
                } else {
                    AgentMark(agentId = session?.agentId.orEmpty(), size = 17.dp)
                }
            }
        },
    ) {
        if (hit.said != null) {
            SaidLine(hit.said, words)
        } else {
            val place = if (session?.scratch == true) {
                KettuStrings.t("No project")
            } else {
                state.projectDisplayName(session?.projectPath ?: task?.projectPath.orEmpty())
            }
            PlaceLine(place, state.name.takeIf { showHost }, state.platform)
        }
    }
}

@Composable
private fun LibraryRow(hit: LibraryHit, words: List<String>, open: (AppRoute, OpenedItem?) -> Unit) {
    val (host, state) = hit.host
    val artifact = hit.artifact
    val routine = hit.routine
    if (artifact != null) {
        val kind = artifactKindShortName(artifact.kind)
        ListRow(
            marked(artifact.title.ifBlank { KettuStrings.t("Untitled artifact") }, words),
            time = formatRelativeClock(artifact.updatedAt),
            onClick = {
                open(AppRoute.Artifact(host.id, artifact.id), OpenedItem(OpenedKind.Artifact, host.id, artifact.id))
            },
            lead = { IconBubble(artifactKindPalette(artifact.kind).symbolIcon) },
        ) { Under(if (artifact.scratch) kind else "$kind · ${state.projectDisplayName(artifact.project)}") }
    } else if (routine != null) {
        ListRow(
            marked(routine.name, words),
            time = routine.nextRunAt?.let { formatShortDateTime(it, System.currentTimeMillis().toDouble(), KettuStrings.isChinese()) },
            onClick = {
                open(AppRoute.RoutineDetail(host.id, routine.id), OpenedItem(OpenedKind.Routine, host.id, routine.id))
            },
            lead = { IconBubble(KettuIcon.Routines) },
        ) { Under(KettuStrings.tf("Routine · %@", state.name)) }
    }
}

@Composable
private fun IconBubble(icon: KettuIcon) = Bubble { KettuIconView(icon, size = 16.dp, tint = Palette.colors.ink2) }

@Composable
private fun Under(text: String) = Under(AnnotatedString(text))

@Composable
private fun Under(text: AnnotatedString) {
    Text(
        text,
        style = KettuType.facts,
        color = Palette.colors.ink3,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The line of a thread that holds the words, in quotes, the words marked. */
@Composable
private fun SaidLine(line: String, words: List<String>) = Under(
    buildAnnotatedString {
        append('“')
        append(marked(line, words))
        append('”')
    },
)

/** Where a session or a Bot is: gray words, then its computer with its system's mark. */
@Composable
private fun PlaceLine(words: String?, host: String?, platform: String?) {
    val colors = Palette.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (words != null) {
            Text(
                words,
                Modifier.weight(1f, fill = false),
                style = KettuType.facts,
                color = colors.ink3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (host != null) {
            Row(
                Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HostSystemIcon(system = platform, size = 12.dp, tint = colors.ink3)
                Text(host, style = KettuType.facts, color = colors.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Maps case-insensitive search token matches back to original character offsets. */
internal fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: Color,
): AnnotatedString {
    val tokens = query.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    if (tokens.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val spans = findCaseInsensitiveMatchSpans(text, tokens, Locale.getDefault())
    if (spans.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        val style = SpanStyle(
            background = highlightColor,
            fontWeight = FontWeight.SemiBold,
        )
        for (span in spans) {
            addStyle(
                style = style,
                start = span.start,
                end = span.end,
            )
        }
    }
}

/** The text with each word found marked in yellow. */
@Composable
private fun marked(text: String, words: List<String>): AnnotatedString {
    if (words.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val mark = SpanStyle(background = Palette.colors.searchMark, color = Palette.colors.ink)
    return remember(text, words, mark) {
        val spans = findCaseInsensitiveMatchSpans(text, words, Locale.getDefault())
        if (spans.isEmpty()) {
            AnnotatedString(text)
        } else {
            buildAnnotatedString {
                append(text)
                for (span in spans) {
                    addStyle(mark, span.start, span.end)
                }
            }
        }
    }
}
