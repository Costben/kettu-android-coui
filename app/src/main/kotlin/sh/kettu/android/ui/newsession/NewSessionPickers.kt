package sh.kettu.android.ui.newsession

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import sh.kettu.android.ui.common.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.drawCouiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.chip.ChipTabRow
import com.itos.coui.chip.CouiChipTabItem
import com.itos.coui.layout.Item as CouiItem
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.shape.CouiShape
import com.itos.coui.topappbar.TopAppBarSurface
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.formatModelChoiceLabel
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.KettuSearchField
import sh.kettu.android.theme.tabular
import sh.kettu.android.ui.common.DashedFolderMark
import sh.kettu.android.ui.common.DotMatrix
import sh.kettu.android.ui.common.DrawerHeight
import sh.kettu.android.ui.common.GlassGroup
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCard
import sh.kettu.android.ui.common.KettuChipTab
import sh.kettu.android.ui.common.KettuDrawer
import sh.kettu.android.ui.common.KettuFormTextField
import sh.kettu.android.ui.common.KettuGlassStyle
import sh.kettu.android.ui.common.KettuSegmentedControl
import sh.kettu.android.ui.common.KettuSheetDragHandle
import sh.kettu.android.ui.common.KettuTag
import sh.kettu.android.ui.common.LocalDrawerBottom
import sh.kettu.android.ui.common.LocalInsideCouiTopAppBarSurface
import sh.kettu.android.ui.common.LocalKettuHazeState
import sh.kettu.android.ui.common.ModalBottomSheet
import sh.kettu.android.ui.common.ProvideKettuCouiBackdrop
import sh.kettu.android.ui.common.SearchField
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuGlass
import sh.kettu.android.ui.common.kettuHazeSource
import sh.kettu.android.ui.common.rememberKettuCouiBackdrop
import sh.kettu.android.ui.common.rememberKettuHaptics
import sh.kettu.android.ui.common.rememberKettuHazeState
import sh.kettu.android.ui.common.sheetProtectedBody
import sh.kettu.android.ui.common.ProjectIconMark
import sh.kettu.android.ui.common.bleedHorizontal
import sh.kettu.android.ui.common.keepsFocus
import sh.kettu.android.ui.common.rememberKept
import sh.kettu.android.ui.common.rememberKeptLive
import sh.kettu.android.ui.common.rememberKeptOpen
import sh.kettu.android.ui.common.rememberKeptScope
import sh.kettu.android.ui.common.rememberKeptState
import sh.kettu.android.ui.composer.AgentLimitRings
import sh.kettu.android.ui.composer.PluginMentionGroup
import sh.kettu.android.ui.composer.agentLimitRingGroups
import sh.kettu.android.ui.home.listText
import sh.kettu.android.ui.main.pickerConnection
import sh.kettu.android.ui.projects.ProjectRpcActions
import sh.kettu.kit.client.installAgent
import sh.kettu.kit.client.updateAgent
import sh.kettu.kit.model.AgentStatus
import sh.kettu.kit.model.BranchList
import sh.kettu.kit.model.BranchName
import sh.kettu.kit.model.CommandOrigin
import sh.kettu.kit.model.GitStatus
import sh.kettu.kit.model.KettuRole
import sh.kettu.kit.model.LoadLevel
import sh.kettu.kit.model.PlanLimitDisplayMode
import sh.kettu.kit.model.PluginMentionItem
import sh.kettu.kit.model.Project
import sh.kettu.kit.model.ProjectWorktreeSettings
import sh.kettu.kit.model.StepBy
import sh.kettu.kit.model.StepPick
import sh.kettu.kit.model.Workflow
import sh.kettu.kit.model.WorkflowEntry
import sh.kettu.kit.model.WorkflowStep
import sh.kettu.kit.model.menuAgents
import sh.kettu.kit.remote.Relay
import sh.kettu.kit.remote.RelayRegionService
import kotlin.math.roundToInt
import sh.kettu.android.ui.common.kettuCouiVerticalScroll

/** Worktree local draft configuration for New Session. */
@Serializable
internal data class WorktreeChoice(
    val enabled: Boolean = false,
    val base: String? = null,
    val customSlug: String = "",
)

// ============================================================================
// 1. Combined Computer + Project Sheet (COUI Scheme A; "No project" pinned bottom)
// ============================================================================

private val ProjectSheetTopProgressiveBlur = HazeProgressive.verticalGradient(
    easing = CubicBezierEasing(0.62f, 0f, 0.84f, 1f),
    startIntensity = 1f,
    endIntensity = 0f,
    preferPerformance = true,
)

private val ProjectSheetBottomProgressiveBlur = HazeProgressive.verticalGradient(
    startIntensity = 0f,
    endIntensity = 1f,
    preferPerformance = true,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewSessionProjectDrawer(
    hosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    selectedHostId: String?,
    selectedPath: String?,
    noProject: Boolean,
    projectNeedsChoice: Boolean,
    allowNoProject: Boolean,
    regionSnapshot: RelayRegionService.Snapshot,
    relayMain: String = Relay.MAIN,
    nowMs: Long,
    onPick: (HostModel, String?) -> Unit,
    onOpenFolder: (HostModel) -> Unit,
    onImportSessions: ((HostModel) -> Unit)?,
    onOpenHost: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Palette.colors
    val density = LocalDensity.current
    val haptics = rememberKettuHaptics()
    val scrollState = rememberScrollState()
    val several = hosts.size > 1

    var viewedHostId by rememberKeptState("project-drawer-host") { selectedHostId ?: hosts.firstOrNull()?.id }
    var searching by rememberKeptOpen("project-drawer-search")
    var query by rememberKeptState("project-drawer-query") { "" }
    var topChromeHeightPx by rememberKeptLive("project-drawer-top-px") { 0 }
    var bottomChromeHeightPx by rememberKeptLive("project-drawer-bottom-px") { 0 }

    val viewedHost = remember(hosts, viewedHostId, selectedHostId) {
        hosts.firstOrNull { it.id == viewedHostId }
            ?: hosts.firstOrNull { it.id == selectedHostId }
            ?: hosts.firstOrNull()
    }
    val viewedState = viewedHost?.let { hostStates[it.id] }
    val viewedOnline = viewedState?.effectiveLinkVisual(nowMs) == HostLinkVisual.Online
    val anyOnline = remember(hosts, hostStates, nowMs) {
        hosts.any { hostStates[it.id]?.effectiveLinkVisual(nowMs) == HostLinkVisual.Online }
    }

    LaunchedEffect(viewedHost?.id, searching) {
        scrollState.scrollTo(0)
    }

    fun recentProjectsFor(host: HostModel): List<Project> {
        val st = hostStates[host.id] ?: return emptyList()
        if (st.effectiveLinkVisual(nowMs) != HostLinkVisual.Online) return emptyList()
        return st.projects
            .filterNot { it.missing || (it.archivedAt != null && !(host.id == selectedHostId && it.path == selectedPath)) }
            .sortedWith(
                compareByDescending<Project> { it.isPinnedGlobally }
                    .thenByDescending { it.isPinned }
                    .thenBy { it.pinnedAt ?: Double.MAX_VALUE }
                    .thenByDescending { it.lastOpenedAt },
            )
    }

    val viewedName = viewedState?.name ?: viewedHost?.knownHost?.name.orEmpty()
    val needsUpdate = viewedState?.needsKettuUpdate == true
    val viewedLoad = if (viewedOnline) viewedState.load else null
    val viewedStatus = when {
        viewedLoad != null -> "CPU ${viewedLoad.cpu.percent.roundToInt().coerceIn(0, 100)}% · Mem ${viewedLoad.memory.percent.roundToInt().coerceIn(0, 100)}%"
        needsUpdate -> KettuStrings.t("Update Kettu on this computer to connect")
        viewedState != null -> viewedState.pickerConnection(regionSnapshot, relayMain, nowMs)
        else -> KettuStrings.t("Offline")
    }
    val headerSubtitle = when {
        searching -> KettuStrings.t("Matching projects")
        viewedHost != null && several -> "$viewedName · $viewedStatus"
        else -> viewedStatus
    }
    val viewedProjects = remember(viewedHost?.id, viewedState?.projects, viewedOnline, selectedHostId, selectedPath) {
        viewedHost?.let { recentProjectsFor(it) }.orEmpty()
    }

    val useCouiBlur = Build.VERSION.SDK_INT >= 34
    val sheetBackdrop = if (useCouiBlur) rememberKettuCouiBackdrop(colors.desk) else null
    val bottomBackdrop = if (useCouiBlur) rememberCouiBackdrop() else null
    val sheetHazeState = if (!useCouiBlur) rememberKettuHazeState() else null

    val topScrolled by remember(scrollState) { derivedStateOf { scrollState.value > 2 } }
    val topVeilAlpha by animateFloatAsState(
        targetValue = if (topScrolled) 0.86f else 0.56f,
        animationSpec = tween(durationMillis = 160),
        label = "projectSheetTopVeil",
    )
    val showBottomNoProject = !searching && viewedHost != null && viewedOnline && allowNoProject
    val fallbackTopDp = if (several && !searching) 144.dp else 94.dp
    val topOverlayDp = if (topChromeHeightPx > 0) with(density) { topChromeHeightPx.toDp() } else fallbackTopDp
    val fallbackBottomDp = if (showBottomNoProject) 108.dp else 36.dp
    val bottomOverlayDp = if (bottomChromeHeightPx > 0) with(density) { bottomChromeHeightPx.toDp() } else fallbackBottomDp
    val bottomBlurPx = with(density) { 18.dp.toPx() }
    val bottomHazeStyle = remember(colors.desk) {
        HazeStyle(
            backgroundColor = colors.desk,
            tints = emptyList(),
            blurRadius = 18.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(Color.Transparent),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.desk,
        dragHandle = null,
    ) {
        val topChromeContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KettuSheetDragHandle()

                // Header row: title + status subtitle on left, circular GlassGroup actions on right.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = KettuStrings.t("Project"),
                            style = KettuType.section.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = headerSubtitle,
                            style = KettuType.facts.copy(fontSize = 12.sp).tabular,
                            color = if (needsUpdate && !searching) colors.warning else colors.ink3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    GlassGroup {
                        if (anyOnline) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = KettuStrings.t("Search projects") }
                                    .clickable {
                                        searching = !searching
                                        if (!searching) query = ""
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                KettuIconView(
                                    icon = KettuIcon.Search,
                                    size = 17.dp,
                                    tint = if (searching) colors.control else colors.ink2,
                                )
                            }
                        }
                        if (viewedHost != null && viewedOnline) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = KettuStrings.t("Open a folder") }
                                    .clickable {
                                        onDismiss()
                                        onOpenFolder(viewedHost)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                KettuIconView(icon = KettuIcon.FolderAdd, size = 18.dp, tint = colors.ink2)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = KettuStrings.t("Close") }
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            KettuIconView(icon = KettuIcon.Close, size = 17.dp, tint = colors.ink2)
                        }
                    }
                }

                // Expandable COUI search bar.
                AnimatedVisibility(
                    visible = searching,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SearchField(
                            text = query,
                            onText = { query = it },
                            prompt = KettuStrings.t("Search projects"),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = KettuStrings.t("Cancel"),
                            style = KettuType.buttonSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.control,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    query = ""
                                    searching = false
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                        )
                    }
                }

                // Horizontal computer ChipTabRow (multi-host only, hidden during search).
                if (several && !searching) {
                    if (sheetBackdrop != null) {
                        val chipItems = remember(hosts, hostStates, nowMs, viewedHost?.id, colors) {
                            hosts.map { host ->
                                val st = hostStates[host.id]
                                val online = st?.effectiveLinkVisual(nowMs) == HostLinkVisual.Online
                                val load = if (online) st.load else null
                                val name = st?.name ?: host.knownHost.name
                                val suffix = when {
                                    online && load != null -> " ${load.cpu.percent.roundToInt().coerceIn(0, 100)}%"
                                    !online -> " · ${KettuStrings.t("Offline")}"
                                    else -> ""
                                }
                                val isViewed = host.id == viewedHost?.id
                                val dotColor = when {
                                    !online -> colors.faint
                                    load?.memory?.level == LoadLevel.CRITICAL -> colors.danger
                                    load?.memory?.level == LoadLevel.WARN -> colors.attDot
                                    else -> colors.ok
                                }
                                val iconTint = if (isViewed) colors.onFill else colors.ink2
                                CouiChipTabItem(
                                    key = host.id,
                                    label = "$name$suffix",
                                    icon = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor),
                                            )
                                            HostSystemIcon(
                                                system = st?.platform,
                                                size = 14.dp,
                                                tint = iconTint,
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        ChipTabRow(
                            modifier = Modifier.fillMaxWidth(),
                            items = chipItems,
                            selectedKey = viewedHost?.id,
                            onSelectedKeyChange = { key ->
                                val pickedId = key as? String ?: return@ChipTabRow
                                if (pickedId != viewedHostId) {
                                    haptics.segmentTick()
                                    viewedHostId = pickedId
                                }
                            },
                            backdrop = sheetBackdrop,
                            dark = colors.isDark,
                            itemSpacing = 6.dp,
                            contentColor = colors.ink2,
                            selectedColor = colors.inkFill,
                            selectedContentColor = colors.onFill,
                        )
                    } else {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(hosts, key = { it.id }) { host ->
                                val st = hostStates[host.id]
                                val online = st?.effectiveLinkVisual(nowMs) == HostLinkVisual.Online
                                val load = if (online) st.load else null
                                val name = st?.name ?: host.knownHost.name
                                val suffix = when {
                                    online && load != null -> " ${load.cpu.percent.roundToInt().coerceIn(0, 100)}%"
                                    !online -> " · ${KettuStrings.t("Offline")}"
                                    else -> ""
                                }
                                val isViewed = host.id == viewedHost?.id
                                val dotColor = when {
                                    !online -> colors.faint
                                    load?.memory?.level == LoadLevel.CRITICAL -> colors.danger
                                    load?.memory?.level == LoadLevel.WARN -> colors.attDot
                                    else -> colors.ok
                                }
                                KettuChipTab(
                                    label = "$name$suffix",
                                    selected = isViewed,
                                    onClick = {
                                        if (host.id != viewedHostId) {
                                            haptics.segmentTick()
                                            viewedHostId = host.id
                                        }
                                    },
                                    modifier = Modifier.alpha(if (online) 1f else 0.7f),
                                    leading = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor),
                                            )
                                            HostSystemIcon(
                                                system = st?.platform,
                                                size = 14.dp,
                                                tint = if (isViewed) colors.primaryInk else colors.ink2,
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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            // Layer 1: Full-bleed scrollable content serving as the live blur source.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (sheetBackdrop != null) Modifier.couiBackdrop(sheetBackdrop) else Modifier)
                    .then(if (sheetHazeState != null) Modifier.kettuHazeSource(sheetHazeState) else Modifier)
                    .sheetProtectedBody()
                    .kettuCouiVerticalScroll(scrollState)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = topOverlayDp + 2.dp,
                        bottom = bottomOverlayDp + 8.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (searching) {
                    val trimmed = query.trim()
                    val groups = remember(hosts, hostStates, trimmed, nowMs, selectedHostId, selectedPath) {
                        hosts.filter { hostStates[it.id]?.effectiveLinkVisual(nowMs) == HostLinkVisual.Online }
                            .mapNotNull { host ->
                                val matches = recentProjectsFor(host).filter { proj ->
                                    trimmed.isEmpty() ||
                                        proj.name.contains(trimmed, ignoreCase = true) ||
                                        proj.path.contains(trimmed, ignoreCase = true)
                                }
                                if (matches.isEmpty()) null else host to matches
                            }
                    }
                    if (groups.isEmpty()) {
                        KettuCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            padding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = KettuStrings.t("No projects match"),
                                    style = KettuType.facts,
                                    color = colors.ink3,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        groups.forEach { (host, matches) ->
                            val st = hostStates[host.id]
                            if (several) {
                                ProjectDrawerSectionHeading(
                                    title = st?.name ?: host.knownHost.name,
                                    count = matches.size,
                                )
                            }
                            KettuCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp,
                                padding = PaddingValues(0.dp),
                            ) {
                                matches.forEachIndexed { idx, project ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = colors.lineSubtle,
                                            modifier = Modifier.padding(start = 60.dp),
                                        )
                                    }
                                    val isSelected = host.id == selectedHostId && !noProject && !projectNeedsChoice && selectedPath == project.path
                                    ProjectDrawerCouiRow(
                                        title = project.name,
                                        subtitle = ProjectRpcActions.shortDisplayPath(project.path),
                                        monoSubtitle = true,
                                        selected = isSelected,
                                        tileColor = if (isSelected) colors.selected else colors.subtle,
                                        leading = {
                                            ProjectIconMark(
                                                icon = project.icon,
                                                size = 18.dp,
                                                defaultTint = if (isSelected) colors.control else colors.iconInk,
                                                iconDefaultTint = if (isSelected) colors.control else colors.iconInk,
                                                isRepository = project.isRepository,
                                            )
                                        },
                                        onClick = {
                                            haptics.segmentTick()
                                            onPick(host, project.path)
                                            onDismiss()
                                        },
                                    )
                                }
                            }
                        }
                    }
                } else if (viewedHost != null && !viewedOnline) {
                    KettuCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        padding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HostSystemIcon(system = viewedState?.platform, size = 34.dp, tint = colors.ink3)
                            Text(
                                text = viewedName,
                                style = KettuType.rowTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.ink,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = KettuStrings.t("Its projects show here once it is connected."),
                                style = KettuType.facts,
                                color = colors.ink3,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(2.dp))
                            KettuButton(
                                text = KettuStrings.tf("Open %@", viewedName),
                                style = KettuButtonStyle.Subtle,
                                onClick = {
                                    onDismiss()
                                    onOpenHost(viewedHost.id)
                                },
                            )
                        }
                    }
                } else if (viewedHost != null) {
                    if (viewedProjects.isEmpty()) {
                        KettuCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            padding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = KettuStrings.t("No projects yet"),
                                    style = KettuType.rowTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    color = colors.ink,
                                    textAlign = TextAlign.Center,
                                )
                                KettuButton(
                                    text = KettuStrings.t("Open a folder…"),
                                    onClick = {
                                        onDismiss()
                                        onOpenFolder(viewedHost)
                                    },
                                )
                            }
                        }
                    } else {
                        ProjectDrawerSectionHeading(
                            title = KettuStrings.t("Recent"),
                            count = viewedProjects.size,
                        )
                        KettuCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            padding = PaddingValues(0.dp),
                        ) {
                            viewedProjects.forEachIndexed { idx, project ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = colors.lineSubtle,
                                        modifier = Modifier.padding(start = 60.dp),
                                    )
                                }
                                val isSelected = viewedHost.id == selectedHostId && !noProject && !projectNeedsChoice && selectedPath == project.path
                                ProjectDrawerCouiRow(
                                    title = project.name,
                                    subtitle = ProjectRpcActions.shortDisplayPath(project.path),
                                    monoSubtitle = true,
                                    selected = isSelected,
                                    tileColor = if (isSelected) colors.selected else colors.subtle,
                                    leading = {
                                        ProjectIconMark(
                                            icon = project.icon,
                                            size = 18.dp,
                                            defaultTint = if (isSelected) colors.control else colors.iconInk,
                                            iconDefaultTint = if (isSelected) colors.control else colors.iconInk,
                                            isRepository = project.isRepository,
                                        )
                                    },
                                    onClick = {
                                        haptics.segmentTick()
                                        onPick(viewedHost, project.path)
                                        onDismiss()
                                    },
                                )
                            }
                        }

                        val canImport = viewedHost.id == selectedHostId && onImportSessions != null
                        KettuCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            padding = PaddingValues(0.dp),
                        ) {
                            ProjectDrawerCouiRow(
                                title = KettuStrings.tf("Open a folder on %@…", viewedName),
                                subtitle = null,
                                monoSubtitle = false,
                                selected = false,
                                tileColor = colors.subtle,
                                showChevron = true,
                                leading = {
                                    KettuIconView(icon = KettuIcon.FolderAdd, size = 18.dp, tint = colors.ink2)
                                },
                                onClick = {
                                    onDismiss()
                                    onOpenFolder(viewedHost)
                                },
                            )
                            if (canImport) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colors.lineSubtle,
                                    modifier = Modifier.padding(start = 60.dp),
                                )
                                ProjectDrawerCouiRow(
                                    title = KettuStrings.t("Import sessions…"),
                                    subtitle = null,
                                    monoSubtitle = false,
                                    selected = false,
                                    tileColor = colors.subtle,
                                    showChevron = true,
                                    leading = {
                                        KettuIconView(icon = KettuIcon.Download, size = 18.dp, tint = colors.ink2)
                                    },
                                    onClick = {
                                        onDismiss()
                                        onImportSessions(viewedHost)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Layer 2: Top progressive-blur overlay (COUI TopAppBarSurface on API 34+, Haze below).
            if (sheetBackdrop != null) {
                ProvideKettuCouiBackdrop(sheetBackdrop) {
                    TopAppBarSurface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .onSizeChanged { topChromeHeightPx = it.height },
                        backdrop = sheetBackdrop,
                        gradientColor = colors.desk,
                        backgroundAlpha = topVeilAlpha,
                        dark = colors.isDark,
                        useCouiBlur = true,
                    ) {
                        CompositionLocalProvider(LocalInsideCouiTopAppBarSurface provides true) {
                            topChromeContent()
                        }
                    }
                }
            } else {
                CompositionLocalProvider(LocalKettuHazeState provides sheetHazeState) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .onSizeChanged { topChromeHeightPx = it.height },
                    ) {
                        Spacer(
                            modifier = Modifier
                                .matchParentSize()
                                .kettuGlass(
                                    shape = RectangleShape,
                                    style = KettuGlassStyle.Bar,
                                    hazeState = sheetHazeState,
                                    alpha = topVeilAlpha,
                                    showBorder = false,
                                    shadowElevation = 0.dp,
                                    progressive = ProjectSheetTopProgressiveBlur,
                                )
                                .drawBehind {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to colors.desk.copy(alpha = 0.86f * topVeilAlpha),
                                            0.62f to colors.desk.copy(alpha = 0.72f * topVeilAlpha),
                                            0.86f to colors.desk.copy(alpha = 0.28f * topVeilAlpha),
                                            1f to Color.Transparent,
                                        ),
                                    )
                                },
                        )
                        topChromeContent()
                    }
                }
            }

            // Layer 3: Bottom progressive-blur overlay + floating Liquid Glass "No project" capsule.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { bottomChromeHeightPx = it.height },
            ) {
                // Sub-layer 3a: Progressive blur scrim recorded into bottomBackdrop so the glass capsule samples it.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (bottomBackdrop != null) Modifier.couiBackdrop(bottomBackdrop) else Modifier),
                ) {
                    if (sheetBackdrop != null) {
                        Spacer(
                            modifier = Modifier
                                .matchParentSize()
                                .drawCouiBackdrop(
                                    backdrop = sheetBackdrop,
                                    shape = { RectangleShape },
                                    effects = {},
                                ),
                        )
                        Spacer(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            0.20f to Color.Black.copy(alpha = 0.16f),
                                            0.46f to Color.Black.copy(alpha = 0.56f),
                                            0.76f to Color.Black.copy(alpha = 0.92f),
                                            1f to Color.Black,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                                .drawCouiBackdrop(
                                    backdrop = sheetBackdrop,
                                    shape = { RectangleShape },
                                    effects = { blur(bottomBlurPx) },
                                ),
                        )
                    } else if (sheetHazeState != null) {
                        Spacer(
                            modifier = Modifier
                                .matchParentSize()
                                .hazeEffect(state = sheetHazeState, style = bottomHazeStyle) {
                                    inputScale = HazeInputScale.Auto
                                    progressive = ProjectSheetBottomProgressiveBlur
                                },
                        )
                    }
                    Spacer(
                        modifier = Modifier
                            .matchParentSize()
                            .drawBehind {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.30f to colors.desk.copy(alpha = 0.10f),
                                        0.58f to colors.desk.copy(alpha = 0.32f),
                                        0.84f to colors.desk.copy(alpha = 0.62f),
                                        1f to colors.desk.copy(alpha = 0.78f),
                                    ),
                                )
                            },
                    )
                }

                // Sub-layer 3b: Floating Liquid Glass "No project" capsule (or slim spacer when hidden).
                if (showBottomNoProject && viewedHost != null) {
                    val isNoProjectSelected = viewedHost.id == selectedHostId && noProject && !projectNeedsChoice
                    ProvideKettuCouiBackdrop(bottomBackdrop ?: sheetBackdrop) {
                        CompositionLocalProvider(LocalKettuHazeState provides sheetHazeState) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .kettuCouiGlassCapsule(
                                            shadowElevation = 6.dp,
                                            cornerRadius = 22.dp,
                                            couiBackdrop = bottomBackdrop ?: sheetBackdrop,
                                            hazeState = sheetHazeState,
                                            continuousCorners = true,
                                        )
                                        .clip(CouiShape(22.dp))
                                        .semantics { selected = isNoProjectSelected }
                                        .clickable {
                                            haptics.segmentTick()
                                            onPick(viewedHost, null)
                                            onDismiss()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .heightIn(min = 38.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isNoProjectSelected) colors.selected else colors.subtle),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DashedFolderMark(
                                            size = 18.dp,
                                            color = if (isNoProjectSelected) colors.control else colors.ink2,
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp),
                                    ) {
                                        Text(
                                            text = KettuStrings.t("No project"),
                                            style = KettuType.rowTitle.copy(
                                                fontWeight = if (isNoProjectSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = KettuStrings.tf("Scratch folder on %@", viewedName),
                                            style = KettuType.facts.copy(fontSize = 12.sp),
                                            color = colors.ink3,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isNoProjectSelected) {
                                        KettuIconView(
                                            icon = KettuIcon.Check,
                                            size = 18.dp,
                                            tint = colors.control,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .height(32.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectDrawerSectionHeading(
    title: String,
    count: Int,
) {
    val colors = Palette.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = KettuType.section.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.ink3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        Text(
            text = count.toString(),
            style = KettuType.facts.copy(fontSize = 12.sp).tabular,
            color = colors.faint,
        )
    }
}

@Composable
private fun ProjectDrawerCouiRow(
    title: String,
    subtitle: String?,
    monoSubtitle: Boolean,
    selected: Boolean,
    tileColor: androidx.compose.ui.graphics.Color,
    showChevron: Boolean = false,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = Palette.colors
    val hasSubtitle = !subtitle.isNullOrBlank()
    CouiItem(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { this.selected = selected },
        icon = {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tileColor),
                contentAlignment = Alignment.Center,
            ) {
                leading()
            }
        },
        iconSize = 32.dp,
        summary = subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
            {
                Text(
                    text = sub,
                    style = if (monoSubtitle) {
                        KettuType.facts.copy(fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    } else {
                        KettuType.facts.copy(fontSize = 12.sp)
                    },
                    color = colors.ink3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailing = {
            when {
                selected -> KettuIconView(icon = KettuIcon.Check, size = 18.dp, tint = colors.control)
                showChevron -> KettuIconView(icon = KettuIcon.ChevronRight, size = 16.dp, tint = colors.faint)
            }
        },
        onClick = onClick,
        dark = colors.isDark,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = if (hasSubtitle) 10.dp else 12.dp),
    ) {
        Text(
            text = title,
            style = KettuType.rowTitle.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ============================================================================
// 3. Full Agent / Role Picker Sheet (Usable + Outdated + Turned off + Not installed + Roles)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewSessionAgentSheet(
    host: HostModel,
    hostState: HostUiState,
    selectedAgentId: String?,
    agentNeedsChoice: Boolean,
    roles: List<KettuRole>,
    activeRoleRef: String?,
    onSelectAgent: (AgentStatus) -> Unit,
    onSelectRole: (KettuRole) -> Unit,
    onSignIn: (AgentStatus) -> Unit,
    onOpenAgentDetail: (AgentStatus) -> Unit,
    onManageAgents: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Palette.colors
    val scope = rememberKeptScope()
    val busyAgents = rememberKept("busy:${host.id}") { mutableStateMapOf<String, Boolean>() }
    val planDisplayMode = host.app?.state?.collectAsState()?.value?.planLimitDisplayMode ?: PlanLimitDisplayMode.USED

    val usableAgents = remember(hostState.agents) { hostState.agents.menuAgents() }
    val configuredDefaultAgentId = remember(
        usableAgents,
        hostState.defaultAgentId,
        hostState.disabledAgentIds,
    ) {
        resolveConfiguredDefaultAgentId(
            usableAgents = usableAgents,
            configuredDefaultAgentId = hostState.defaultAgentId,
            disabledAgentIds = hostState.disabledAgentIds,
        )
    }
    val outdatedAgents = remember(hostState.agents) {
        hostState.agents.filter { NewSessionAgentFormat.isOutdatedForNewSession(it) }
    }
    val turnedOffAgents = remember(hostState.agents) {
        hostState.agents.filter { NewSessionAgentFormat.isTurnedOff(it) }
    }
    val notInstalledAgents = remember(hostState.agents) {
        hostState.agents.filter { NewSessionAgentFormat.isNotInstalled(it) }
    }
    val allListed = remember(usableAgents, outdatedAgents, turnedOffAgents, notInstalledAgents) {
        usableAgents + outdatedAgents + turnedOffAgents + notInstalledAgents
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.desk,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetHeaderRow(
                title = KettuStrings.t("Agent"),
                note = KettuStrings.tf("%lld agents on %@", allListed.size, hostState.name),
                onClose = onDismiss,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .sheetProtectedBody()
                    .kettuCouiVerticalScroll(rememberScrollState())
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            Text(
                text = KettuStrings.t("Agents"),
                style = KettuType.section.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.ink3,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            KettuCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                padding = PaddingValues(0.dp),
            ) {
                val nowMs = System.currentTimeMillis().toDouble()
                allListed.forEachIndexed { idx, status ->
                    if (idx > 0) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colors.lineSubtle,
                            modifier = Modifier.padding(start = 46.dp),
                        )
                    }
                    val isUsable = status in usableAgents
                    val isOutdated = status in outdatedAgents
                    val isTurnedOff = status in turnedOffAgents
                    val isNotInstalled = status in notInstalledAgents
                    val officialDisabled = hostState.isOfficialDisabled(status.id)
                    val boundProviderNames = hostState.boundProviders(status.id).map { it.provider.name }
                    val needsSignIn = isUsable && status.signIn == "required" && boundProviderNames.isEmpty() && !officialDisabled
                    val isSelected = isUsable && !agentNeedsChoice && status.id == selectedAgentId
                    val isBusy = busyAgents[status.id] == true || status.task?.state == "running"
                    val fallbackHarnessName = hostState.agents.firstOrNull { it.id == status.harnessId }?.name
                    val title = NewSessionAgentFormat.title(
                        status = status,
                        fallbackHarnessName = fallbackHarnessName,
                    )
                    val subtitle = NewSessionAgentFormat.sheetSubtitle(
                        status = status,
                        officialDisabled = officialDisabled,
                        boundProviderNames = boundProviderNames,
                        fallbackHarnessName = fallbackHarnessName,
                    )
                    val usageTag = if (isUsable && !needsSignIn && !officialDisabled) {
                        NewSessionAgentFormat.usageWarningTag(status)
                    } else null
                    val ringGroups = if (isUsable && !needsSignIn && !officialDisabled && !isBusy) {
                        agentLimitRingGroups(status.limits, nowMs)
                    } else {
                        emptyList()
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .alpha(if (isTurnedOff || isNotInstalled) 0.72f else 1f)
                            .clickable {
                                when {
                                    isOutdated || isTurnedOff || isNotInstalled -> {
                                        onDismiss()
                                        onOpenAgentDetail(status)
                                    }
                                    needsSignIn -> {
                                        onDismiss()
                                        onSignIn(status)
                                    }
                                    else -> {
                                        onSelectAgent(status)
                                        onDismiss()
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                            AgentMark(
                                agentId = status.id,
                                size = 20.dp,
                                color = status.color,
                                dotRingColor = colors.card,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = title,
                                style = KettuType.rowTitle.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (isOutdated || isTurnedOff || isNotInstalled) colors.ink2 else colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (subtitle.text.isNotEmpty()) {
                                Text(
                                    text = subtitle.text,
                                    style = KettuType.facts.copy(fontSize = 12.5.sp),
                                    color = if (subtitle.warning) colors.warning else colors.ink3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (usageTag != null) {
                                KettuTag(
                                    text = usageTag.first,
                                    color = if (usageTag.second) colors.dangerStrong else colors.warning,
                                    background = if (usageTag.second) colors.dangerTint else colors.warningTint,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }

                        val showSelectedCheck = isSelected && !isBusy && !needsSignIn && !isOutdated && !isTurnedOff && !isNotInstalled

                        if (isUsable && status.id == configuredDefaultAgentId && !needsSignIn) {
                            KettuTag(
                                text = KettuStrings.t("Default"),
                                color = colors.ink3,
                                background = colors.subtle,
                            )
                        }

                        if (showSelectedCheck) {
                            KettuIconView(icon = KettuIcon.Check, size = 17.dp, tint = colors.control)
                        }

                        if (ringGroups.isNotEmpty()) {
                            AgentLimitRings(
                                ringGroups = ringGroups,
                                showRemaining = planDisplayMode.showsRemaining,
                            )
                        }

                        when {
                            isBusy -> DotMatrix(size = 13.dp, color = colors.fox, animated = true)
                            needsSignIn -> {
                                KettuButton(
                                    text = KettuStrings.t("Sign in"),
                                    style = KettuButtonStyle.Subtle,
                                    compact = true,
                                    onClick = {
                                        onDismiss()
                                        onSignIn(status)
                                    },
                                )
                            }
                            isOutdated -> {
                                KettuButton(
                                    text = KettuStrings.t("Update"),
                                    style = KettuButtonStyle.Subtle,
                                    compact = true,
                                    onClick = {
                                        if (status.state == "node-outdated") {
                                            onDismiss()
                                            onOpenAgentDetail(status)
                                        } else {
                                            busyAgents[status.id] = true
                                            scope.launch {
                                                runCatching { host.client.updateAgent(status.id) }
                                                    .onSuccess { host.refreshAll() }
                                                    .onFailure {
                                                        onDismiss()
                                                        onOpenAgentDetail(status)
                                                    }
                                                busyAgents.remove(status.id)
                                            }
                                        }
                                    },
                                )
                            }
                            isTurnedOff -> {
                                KettuTag(
                                    text = KettuStrings.t("Turned off"),
                                    color = colors.ink3,
                                    background = colors.subtle,
                                )
                            }
                            isNotInstalled -> {
                                KettuButton(
                                    text = KettuStrings.t("Install"),
                                    style = KettuButtonStyle.Subtle,
                                    compact = true,
                                    onClick = {
                                        if (NewSessionAgentFormat.installKind(status) != NewSessionAgentFormat.InstallKind.PACKAGE) {
                                            onDismiss()
                                            onOpenAgentDetail(status)
                                        } else {
                                            busyAgents[status.id] = true
                                            scope.launch {
                                                runCatching { host.client.installAgent(status.id) }
                                                    .onSuccess { host.refreshAll() }
                                                    .onFailure {
                                                        onDismiss()
                                                        onOpenAgentDetail(status)
                                                    }
                                                busyAgents.remove(status.id)
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (roles.isNotEmpty()) {
                Text(
                    text = KettuStrings.t("Roles"),
                    style = KettuType.section.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.ink3,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
                KettuCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    padding = PaddingValues(0.dp),
                ) {
                    roles.forEachIndexed { idx, role ->
                        if (idx > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.lineSubtle,
                                modifier = Modifier.padding(start = 46.dp),
                            )
                        }
                        val isSelected = role.ref == activeRoleRef
                        val suggestion = listOfNotNull(
                            role.suggests.agent?.let { aid ->
                                hostState.agents.firstOrNull { it.id == aid }?.name ?: aid
                            },
                            role.suggests.agent?.let { hostState.formatModelChoiceLabel(it, role.suggests.model) }
                                ?: role.suggests.model,
                            role.suggests.effort,
                        ).joinToString(" · ").takeIf { it.isNotEmpty() }
                        val originLabel = when (val orig = role.origin) {
                            is CommandOrigin.Plugin -> orig.title
                            CommandOrigin.User -> KettuStrings.t("Yours")
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    onSelectRole(role)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                                KettuIconView(icon = KettuIcon.User, size = 18.dp, tint = colors.iconInk)
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = role.title,
                                    style = KettuType.rowTitle.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (suggestion != null) {
                                    Text(
                                        text = suggestion,
                                        style = KettuType.facts.copy(fontSize = 12.5.sp),
                                        color = colors.ink3,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = originLabel,
                                style = KettuType.tag,
                                color = colors.faint,
                                maxLines = 1,
                            )
                            if (isSelected) {
                                KettuIconView(icon = KettuIcon.Check, size = 17.dp, tint = colors.control)
                            }
                        }
                    }
                }
            }

            // Manage agents… entry
            KettuCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clickable {
                        onDismiss()
                        onManageAgents()
                    },
                cornerRadius = 16.dp,
                padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                        KettuIconView(icon = KettuIcon.Sliders, size = 18.dp, tint = colors.iconInk)
                    }
                    Text(
                        text = KettuStrings.t("Manage agents…"),
                        style = KettuType.rowTitle,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    KettuIconView(icon = KettuIcon.ChevronRight, size = 15.dp, tint = colors.faint)
                }
            }
            }
        }
    }
}

// ============================================================================
// 4. Inline `@` Mention Popup for New Session (Files + Plugin mention sources)
// ============================================================================

@Composable
internal fun NewSessionMentionPopup(
    files: List<String>,
    pluginGroups: List<PluginMentionGroup>,
    loading: Boolean,
    onPickFile: (String) -> Unit,
    onPickPlugin: (PluginMentionGroup, PluginMentionItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val visiblePlugins = pluginGroups.filter { it.items.isNotEmpty() || !it.failure.isNullOrBlank() }
    val hasContent = files.isNotEmpty() || visiblePlugins.isNotEmpty() || loading
    if (!hasContent) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(CouiShape(16.dp, 2.2f))
            .background(colors.raised)
            .heightIn(max = 220.dp)
            .kettuCouiVerticalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
    ) {
        if (loading && files.isEmpty() && visiblePlugins.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DotMatrix(size = 11.dp, color = colors.fox, animated = true)
                Text(
                    text = KettuStrings.t("Searching…"),
                    style = KettuType.facts,
                    color = colors.ink3,
                )
            }
        }

        if (files.isNotEmpty()) {
            Text(
                text = KettuStrings.t("Files"),
                style = KettuType.tag.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink3,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            files.forEach { path ->
                val name = path.substringAfterLast('/')
                val dir = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPickFile(path) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    KettuIconView(icon = KettuIcon.Doc, size = 15.dp, tint = colors.ink2)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = KettuType.rowTitle.copy(fontSize = 14.sp),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (dir != null) {
                            Text(
                                text = dir,
                                style = KettuType.tag.copy(fontFamily = FontFamily.Monospace),
                                color = colors.ink3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        visiblePlugins.forEach { group ->
            if (files.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.lineSubtle,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            Text(
                text = group.plugin.title.ifBlank { group.source.id },
                style = KettuType.tag.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink3,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            if (!group.failure.isNullOrBlank()) {
                Text(
                    text = group.failure,
                    style = KettuType.tag,
                    color = colors.dangerStrong,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            } else {
                group.items.take(6).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPickPlugin(group, item) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        KettuIconView(icon = KettuIcon.At, size = 14.dp, tint = colors.control)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = KettuType.rowTitle.copy(fontSize = 14.sp),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            item.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                                Text(
                                    text = sub,
                                    style = KettuType.tag,
                                    color = colors.ink3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5. Worktree Sheet (with 3x3 DotMatrix loader & Worktree settings… entry)
// ============================================================================

@Composable
internal fun NewSessionWorktreeSheetContent(
    choice: WorktreeChoice,
    settings: ProjectWorktreeSettings,
    branchList: BranchList?,
    gitStatus: GitStatus?,
    loading: Boolean,
    onChange: (WorktreeChoice) -> Unit,
    onOpenWorktreeSettings: () -> Unit,
    onDone: () -> Unit,
) {
    val colors = Palette.colors
    var branchFilter by rememberKeptState("branches") { "" }
    val (prefix, suffix) = remember(settings.branchTemplate) { BranchName.frame(settings.branchTemplate) }
    val previewFull = remember(choice.customSlug, settings.branchTemplate) {
        BranchName.named(choice.customSlug.trim().ifEmpty { null }, settings.branchTemplate)
    }
    val validationError = remember(previewFull) {
        previewFull?.let { BranchName.problem(it) }
    }
    val uncommitted = remember(gitStatus) {
        val c = gitStatus?.changes ?: return@remember 0
        c.staged + c.unstaged + c.untracked
    }

    val q = branchFilter.trim().lowercase()
    val localBranches = remember(branchList, q) {
        branchList?.branches.orEmpty()
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
            .sortedByDescending { it.current }
    }
    val remoteBranches = remember(branchList, q) {
        branchList?.remoteBranches.orEmpty()
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }

    val overscroll = rememberCouiOverscrollEffect()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = 20.dp + LocalDrawerBottom.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = KettuStrings.t("Where it works"),
                style = KettuType.navTitle.copy(fontSize = 18.sp),
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            KettuButton(
                text = KettuStrings.t("Done"),
                compact = true,
                enabled = !choice.enabled || validationError == null,
                onClick = onDone,
            )
        }

        KettuSegmentedControl(
            options = listOf(
                false to KettuStrings.t("Local"),
                true to KettuStrings.t("New worktree"),
            ),
            selected = choice.enabled,
            onSelect = { enabled -> onChange(choice.copy(enabled = enabled)) },
            modifier = Modifier.fillMaxWidth(),
        )

        if (!choice.enabled) {
            KettuCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                padding = PaddingValues(14.dp),
            ) {
                Text(
                    text = KettuStrings.t("Work directly in the project's current folder and branch."),
                    style = KettuType.facts,
                    color = colors.ink2,
                )
            }
        } else {
            if (uncommitted > 0) {
                KettuCard(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = colors.warningTint,
                    cornerRadius = 16.dp,
                    padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        KettuIconView(icon = KettuIcon.Alert, size = 15.dp, tint = colors.warning)
                        SelectionContainer(modifier = Modifier.weight(1f)) {
                            Text(
                                text = KettuStrings.tf(
                                    "%lld uncommitted changes in the local folder won't be copied to the worktree.",
                                    uncommitted,
                                ),
                                style = KettuType.facts,
                                color = colors.warning,
                            )
                        }
                    }
                }
            }

            // Branch name with template prefix/suffix and purple Auto badge
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = KettuStrings.t("Branch"),
                        style = KettuType.section.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.ink3,
                    )
                    if (choice.customSlug.isBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.violetTint)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            KettuIconView(icon = KettuIcon.Sparkles, size = 11.dp, tint = colors.violet)
                            Text(text = KettuStrings.t("Auto"), style = KettuType.tag, color = colors.violet)
                        }
                    }
                }
                KettuFormTextField(
                    value = choice.customSlug,
                    onValueChange = { onChange(choice.copy(customSlug = it)) },
                    placeholder = KettuStrings.t("Auto-named from first message"),
                    mono = true,
                    singleLine = true,
                    isError = validationError != null,
                    showBorder = false,
                    supportingText = validationError?.let { KettuStrings.tf("Invalid branch name: %@", it) },
                    containerColor = colors.card,
                    prefix = if (prefix.isNotEmpty() && choice.customSlug.isNotBlank()) {
                        { Text(text = prefix, style = KettuType.code, color = colors.ink3) }
                    } else null,
                    trailing = if (suffix.isNotEmpty() && choice.customSlug.isNotBlank()) {
                        { Text(text = suffix, style = KettuType.code, color = colors.ink3) }
                    } else null,
                    modifier = Modifier.fillMaxWidth().keepsFocus("branch"),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = KettuStrings.t("Based on"),
                    style = KettuType.section.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.ink3,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                PickerSearchField(
                    query = branchFilter,
                    onQueryChange = { branchFilter = it },
                    placeholder = KettuStrings.t("Filter branches…"),
                )
            }

            if (loading) {
                KettuCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    padding = PaddingValues(0.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        DotMatrix(size = 16.dp, color = colors.fox, animated = true)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 260.dp),
                    overscrollEffect = overscroll,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (localBranches.isNotEmpty()) {
                        item(key = "sec_local") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = KettuStrings.t("Local branches"),
                                    style = KettuType.section.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = colors.ink3,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                                KettuCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 16.dp,
                                    padding = PaddingValues(0.dp),
                                ) {
                                    localBranches.forEachIndexed { idx, b ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = colors.lineSubtle,
                                                modifier = Modifier.padding(start = 42.dp),
                                            )
                                        }
                                        val picked = choice.base == b.name
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable { onChange(choice.copy(base = b.name)) }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier.width(18.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                KettuIconView(icon = KettuIcon.Branch, size = 15.dp, tint = colors.ink2)
                                            }
                                            Text(
                                                text = b.name,
                                                style = KettuType.code.copy(
                                                    fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (b.current) {
                                                KettuTag(
                                                    text = KettuStrings.t("Current (branch)"),
                                                    color = colors.control,
                                                    background = colors.controlTint,
                                                )
                                            }
                                            if (picked) {
                                                KettuIconView(icon = KettuIcon.Check, size = 16.dp, tint = colors.control)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (remoteBranches.isNotEmpty()) {
                        item(key = "sec_remote") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = KettuStrings.t("Remote branches"),
                                    style = KettuType.section.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = colors.ink3,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                                KettuCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 16.dp,
                                    padding = PaddingValues(0.dp),
                                ) {
                                    remoteBranches.forEachIndexed { idx, b ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = colors.lineSubtle,
                                                modifier = Modifier.padding(start = 42.dp),
                                            )
                                        }
                                        val picked = choice.base == b.name
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable { onChange(choice.copy(base = b.name)) }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier.width(18.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                KettuIconView(icon = KettuIcon.Cloud, size = 15.dp, tint = colors.ink3)
                                            }
                                            Text(
                                                text = b.name,
                                                style = KettuType.code.copy(
                                                    fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (picked) {
                                                KettuIconView(icon = KettuIcon.Check, size = 16.dp, tint = colors.control)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Worktree settings… entry (matches COUI grouped action card style)
        KettuCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenWorktreeSettings),
            cornerRadius = 16.dp,
            padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                    KettuIconView(icon = KettuIcon.Sliders, size = 18.dp, tint = colors.iconInk)
                }
                Text(
                    text = KettuStrings.t("Worktree settings…"),
                    style = KettuType.rowTitle,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                KettuIconView(icon = KettuIcon.ChevronRight, size = 15.dp, tint = colors.faint)
            }
        }
    }
}

// ============================================================================
// Shared Sheet Chrome
// ============================================================================

@Composable
private fun SheetHeaderRow(
    title: String,
    note: String,
    onClose: () -> Unit,
) {
    val colors = Palette.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = KettuType.navTitle.copy(fontSize = 18.sp),
                color = colors.ink,
                maxLines = 1,
            )
            Text(
                text = note,
                style = KettuType.facts,
                color = colors.ink3,
                maxLines = 1,
            )
        }
        sh.kettu.android.ui.common.KettuTopBarIconButton(
            icon = KettuIcon.Close,
            contentDescription = KettuStrings.t("Close"),
            onClick = onClose,
            touchSize = 48.dp,
            iconSize = 19.dp,
            tint = colors.ink,
        )
    }
}

@Composable
private fun PickerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
) {
    KettuSearchField(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = placeholder,
        modifier = Modifier.bleedHorizontal(16.dp),
        surfaceColor = Palette.colors.desk,
    )
}

// ============================================================================
// 6. Workflow Task Steps List & Step Assignee Drawer (matches iOS `TaskSteps`)
// ============================================================================

@Composable
internal fun NewSessionTaskSteps(
    entry: WorkflowEntry,
    workflow: Workflow,
    hostState: HostUiState,
    usableAgents: List<AgentStatus>,
    firstAgentId: String?,
    firstModelLabel: String?,
    taskPins: Map<String, StepPick>,
    notes: List<String>,
    onPickStep: (WorkflowStep, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val wfName = workflow.text().first.ifBlank { entry.name }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = "$wfName · ${KettuStrings.tf("%lld steps", workflow.steps.size)}",
                style = listText(15f, FontWeight.Medium),
                color = colors.ink3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
        workflow.steps.forEachIndexed { index, step ->
            val stepName = workflow.stepName(step.id)
            val resolvedPick: StepPick? = when (step.by) {
                StepBy.YOU, StepBy.UNKNOWN -> null
                StepBy.AGENT -> taskPins[step.id]
                    ?: entry.pins[step.id]
                    ?: if (index == 0 && firstAgentId != null) StepPick(agentId = firstAgentId) else null
            }
            val isImplicitFirst = step.by == StepBy.AGENT &&
                index == 0 &&
                taskPins[step.id] == null &&
                entry.pins[step.id] == null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = (index + 1).toString(),
                    style = listText(13f).tabular,
                    color = colors.ink3,
                    modifier = Modifier.width(18.dp),
                )
                Text(
                    text = stepName,
                    style = listText(16f),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                when {
                    step.by == StepBy.YOU -> {
                        Text(
                            text = KettuStrings.t("Waits for you"),
                            style = listText(12f),
                            color = colors.att,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    step.youReview -> {
                        Text(
                            text = KettuStrings.t("You approve"),
                            style = listText(12f),
                            color = colors.att,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (step.by == StepBy.YOU) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        KettuIconView(icon = KettuIcon.User, size = 13.dp, tint = colors.ink2)
                        Text(
                            text = KettuStrings.t("You"),
                            style = listText(13f),
                            color = colors.ink2,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    val assigneeLabel = when {
                        resolvedPick != null && isImplicitFirst && !firstModelLabel.isNullOrBlank() -> firstModelLabel
                        resolvedPick != null -> usableAgents.firstOrNull { it.id == resolvedPick.agentId }?.name
                            ?: hostState.agents.firstOrNull { it.id == resolvedPick.agentId }?.name
                            ?: resolvedPick.agentId
                        step.reviewOf.isNotEmpty() -> KettuStrings.t("Another agent")
                        else -> KettuStrings.t("Auto")
                    }
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPickStep(step, index) }
                            .padding(horizontal = 4.dp)
                            .semantics { contentDescription = KettuStrings.tf("Who does %@", stepName) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (resolvedPick != null) {
                            AgentMark(agentId = resolvedPick.agentId, size = 13.dp)
                        } else {
                            KettuIconView(icon = KettuIcon.Sparkles, size = 13.dp, tint = colors.ink2)
                        }
                        Text(
                            text = assigneeLabel,
                            style = listText(13f),
                            color = colors.ink2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 140.dp),
                        )
                        KettuIconView(icon = KettuIcon.UpDown, size = 11.dp, tint = colors.faint)
                    }
                }
            }
        }
        notes.forEach { note ->
            Text(
                text = note,
                style = listText(13f),
                color = colors.att,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun NewSessionStepPickerDrawer(
    step: WorkflowStep?,
    stepName: String,
    usableAgents: List<AgentStatus>,
    currentPick: StepPick?,
    onSelectAuto: () -> Unit,
    onSelectAgent: (AgentStatus) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Palette.colors
    KettuDrawer(
        visible = step != null,
        onClose = onDismiss,
        height = DrawerHeight.Fit,
        title = KettuStrings.tf("Who does %@", stepName),
        fill = colors.desk,
    ) {
        if (step == null) return@KettuDrawer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 18.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = KettuStrings.tf("Who does %@", stepName),
                style = KettuType.navTitle.copy(fontSize = 18.sp),
                color = colors.ink,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            KettuCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                padding = PaddingValues(0.dp),
            ) {
                val isAuto = currentPick == null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            onSelectAuto()
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.width(22.dp), contentAlignment = Alignment.Center) {
                        KettuIconView(icon = KettuIcon.Sparkles, size = 16.dp, tint = colors.violet)
                    }
                    Text(
                        text = if (step.reviewOf.isNotEmpty()) KettuStrings.t("Another agent") else KettuStrings.t("Auto"),
                        style = listText(16f, if (isAuto) FontWeight.SemiBold else FontWeight.Normal),
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (isAuto) {
                        KettuIconView(icon = KettuIcon.Check, size = 16.dp, tint = colors.control)
                    }
                }
                usableAgents.forEach { agent ->
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.lineSubtle,
                        modifier = Modifier.padding(start = 46.dp),
                    )
                    val picked = currentPick?.agentId == agent.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                onSelectAgent(agent)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(modifier = Modifier.width(22.dp), contentAlignment = Alignment.Center) {
                            AgentMark(agentId = agent.id, size = 18.dp, color = agent.color)
                        }
                        Text(
                            text = agent.name,
                            style = listText(16f, if (picked) FontWeight.SemiBold else FontWeight.Normal),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (picked) {
                            KettuIconView(icon = KettuIcon.Check, size = 16.dp, tint = colors.control)
                        }
                    }
                }
            }
        }
    }
}
