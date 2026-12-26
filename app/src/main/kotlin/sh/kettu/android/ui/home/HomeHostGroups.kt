package sh.kettu.android.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.isBotPinned
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuHaptics
import sh.kettu.android.ui.common.LocalSwipeRevealActions
import sh.kettu.android.ui.common.kettuShadow
import sh.kettu.android.ui.common.mergeSwipeAccessibilityActions
import sh.kettu.android.ui.common.quantizedCyclePhase
import sh.kettu.android.ui.common.remember30FpsTimeMsState
import sh.kettu.android.ui.common.rememberKettuHaptics
import sh.kettu.kit.model.BotStatus
import sh.kettu.kit.model.HomePinBotInput
import sh.kettu.kit.model.HomePinNodeInput
import sh.kettu.kit.model.HomePinProjectInput
import sh.kettu.kit.model.HomePinnedSection
import sh.kettu.kit.model.HomeProjectLayout
import sh.kettu.kit.model.HomeProjectSort
import sh.kettu.kit.model.HomeProjectSorter
import sh.kettu.kit.model.HomeSequenceOrder
import sh.kettu.kit.model.HostComputerPinnedSection
import sh.kettu.kit.model.computeHomePinPlacement
import sh.kettu.kit.remote.HostReach
import sh.kettu.kit.remote.Relay

// ============================================================================
// 首页按电脑分组模型、快照计算、H1 分组头、M1 配置菜单与双模式拖拽排序组件
// （1:1 对齐 iOS HomeHostGroups.swift）
// ============================================================================

/** 首页按电脑分组时，单台电脑下整理完毕的展示数据。 */
@Immutable
internal data class HomeHostProjectGroup(
    val host: HostModel,
    val hostState: HostUiState,
    /** 该电脑下「电脑内置顶」的 Bot、项目与会话/需求（多机按电脑分组时位于该电脑最前）。 */
    val computerPinned: HostComputerPinnedSection<HomeBotItem, HomeProject, HomeNode> = HostComputerPinnedSection(),
    /** 当前展示的未置顶项目行（已按排序偏好与空项目开关整理）。 */
    val items: List<HomeProject>,
    /** 因关闭「显示空项目」而被隐藏的空项目数。 */
    val hiddenEmptyCount: Int,
    /** 该电脑下可见非 `No project` 的项目数量（不含已进入顶部置顶区的项目，供组头展示计数）。 */
    val visibleProjectCount: Int,
    /** 该电脑下所有项目累计待审批数量（供折叠态摘要使用）。 */
    val waitingCount: Int,
    /** 该电脑下所有项目累计运行中数量（供折叠态摘要使用）。 */
    val runningCount: Int,
    /** 该电脑下最新活跃时间戳（供按最近活跃排序主机组使用）。 */
    val latestActivity: Double,
) {
    val id: String get() = host.id
}

/** 首页项目区与置顶区的完整计算快照，统一支撑顶部置顶区、按电脑分组、平铺列表与编辑排序。 */
@Immutable
internal data class HomeProjectsSnapshot(
    /** 顶部跨电脑「置顶」分区（空时不显示）。 */
    val pinned: HomePinnedSection<HomeBotItem, HomeProject, HomeNode>,
    /** 未进入置顶区与电脑内置顶区的 Bot（供顶部 Bots 条渲染，计数自动剔除已置顶 Bot）。 */
    val unpinnedBots: List<HomeBotItem>,
    /** 按电脑分组后的列表（多机 + 按电脑分组时渲染）。 */
    val groups: List<HomeHostProjectGroup>,
    /** 平铺或单机视图展示的未置顶项目列表（已应用排序与空项目过滤）。 */
    val flatItems: List<HomeProject>,
    /** 平铺编辑排序时使用的全量跨机未置顶项目列表。 */
    val allFlatEditableItems: List<HomeProject>,
    /** 标题行展示的可见项目数（不含 No project，且剔除已进入置顶区的项目）。 */
    val visibleProjectCount: Int,
    /** 因关闭「显示空项目」而被隐藏的空项目总数。 */
    val hiddenEmptyCount: Int,
    /** 当前视图内所有已展示的项目（含置顶区、电脑内置顶与常规项目，用于展开树状态与活跃计时）。 */
    val allDisplayedItems: List<HomeProject>,
    /** 已提升到置顶区或电脑内置顶区的会话/任务键集合。 */
    val liftedNodeKeys: Set<String> = emptySet(),
) {
    companion object {
        /** 根据当前可见主机与用户展示偏好构建首页完整置顶与项目快照。 */
        fun build(
            hostPairs: List<Pair<HostModel, HostUiState>>,
            several: Boolean,
            layout: HomeProjectLayout,
            sort: HomeProjectSort,
            showEmpty: Boolean,
            flatOrder: List<String>,
            shownBotIds: Set<String> = emptySet(),
            botOrder: List<String> = emptyList(),
            localPinnedBots: Set<String> = emptySet(),
        ): HomeProjectsSnapshot {
            val grouped = several && layout == HomeProjectLayout.COMPUTER

            val rawBotInputs = ArrayList<HomePinBotInput<HomeBotItem>>()
            val rawProjectInputs = ArrayList<HomePinProjectInput<HomeProject>>()
            val rawNodeInputs = ArrayList<HomePinNodeInput<HomeNode>>()
            val pinnedProjectOrderByHost = HashMap<String, List<String>>(hostPairs.size * 2)

            for ((host, state) in hostPairs) {
                pinnedProjectOrderByHost[host.id] = state.noProject?.pinnedProjectOrder.orEmpty()
                for (bot in state.bots) {
                    rawBotInputs.add(
                        HomePinBotInput(
                            hostId = host.id,
                            botId = bot.id,
                            hostPin = state.botPins[bot.id],
                            localPhonePinned = isBotPinned(localPinnedBots, host.id, bot.id),
                            payload = HomeBotItem(host = host, hostState = state, bot = bot),
                        ),
                    )
                }
                for (row in HomeProject.rowsForHost(host, state, shownBotIds)) {
                    rawProjectInputs.add(
                        HomePinProjectInput(
                            hostId = host.id,
                            projectKey = row.project?.path ?: ":none",
                            isNoProject = row.project == null,
                            pinnedAt = row.pinnedAt,
                            pinScope = row.pinScope,
                            payload = row,
                        ),
                    )
                }
                for (node in buildHostHomeTree(host, state)) {
                    val session = node.session
                    val task = node.task
                    val pinnedAt = session?.pinnedAt ?: task?.pinnedAt
                    val pinScope = session?.pinScope ?: task?.pinScope
                    rawNodeInputs.add(
                        HomePinNodeInput(
                            hostId = host.id,
                            itemId = node.parentId,
                            isTask = node.isTask,
                            pinnedAt = pinnedAt,
                            pinScope = pinScope,
                            payload = node,
                        ),
                    )
                }
            }

            val placement = computeHomePinPlacement(
                byComputerMulti = grouped,
                bots = rawBotInputs,
                projects = rawProjectInputs,
                nodes = rawNodeInputs,
                pinnedProjectOrderByHost = pinnedProjectOrderByHost,
            )
            val lifted = placement.liftedNodeKeys

            val pinnedClean = HomePinnedSection(
                bots = placement.pinned.bots,
                projects = placement.pinned.projects.map { it.withoutNodes(lifted) },
                nodes = placement.pinned.nodes,
            )

            val orderedUnpinnedBots = HomeBotOrder.ordered(
                items = placement.remainingBots,
                savedOrder = botOrder,
                keyOf = { it.key },
                createdAtOf = { it.bot.createdAt },
            )

            // 1. 组装每台主机的分组模型（电脑内置顶在前，随后未置顶项目按排序偏好整理）
            val rawGroups = ArrayList<HomeHostProjectGroup>(hostPairs.size)
            val allRemainingUnpinnedProjects = ArrayList<HomeProject>()
            for ((host, state) in hostPairs) {
                val rawHostPinned = placement.computerPinnedByHost[host.id] ?: HostComputerPinnedSection()
                val hostPinned = HostComputerPinnedSection(
                    bots = rawHostPinned.bots,
                    projects = rawHostPinned.projects.map { it.withoutNodes(lifted) },
                    nodes = rawHostPinned.nodes,
                )
                val hostUnpinnedRaw = placement.remainingProjectsByHost[host.id].orEmpty()
                    .map { it.withoutNodes(lifted) }
                    // Drop unpinned No project if all of its sessions were lifted into Pinned/computer-pinned.
                    .filterNot { it.project == null && it.nodes.isEmpty() }

                allRemainingUnpinnedProjects.addAll(hostUnpinnedRaw)
                val sortedUnpinned = HomeProjectSorter.sortProjects(
                    items = hostUnpinnedRaw,
                    sort = sort,
                    keepNoProjectFirstInCustom = true,
                    descriptor = { it.sortable },
                )
                val filteredUnpinned = if (showEmpty) sortedUnpinned else sortedUnpinned.filterNot { it.isEmptyProject }
                val hiddenCount = sortedUnpinned.size - filteredUnpinned.size

                val waiting = hostPinned.bots.sumOf { botItem ->
                    val b = botItem.bot
                    if (b.totalWaitingCount > 0 || b.effectiveStatus == BotStatus.NEEDS_YOU) {
                        maxOf(1, b.totalWaitingCount)
                    } else 0
                } +
                    hostPinned.projects.sumOf { it.waitingCount } +
                    hostPinned.nodes.sumOf { if (it.needsYou) maxOf(1, it.requestsCount) else 0 } +
                    hostUnpinnedRaw.sumOf { it.waitingCount }

                val running = hostPinned.bots.count { it.bot.activeCount > 0 || it.bot.effectiveStatus == BotStatus.RUNNING } +
                    hostPinned.projects.sumOf { it.runningCount } +
                    hostPinned.nodes.count { it.group == HomeGroup.Running } +
                    hostUnpinnedRaw.sumOf { it.runningCount }

                val latest = maxOf(
                    hostPinned.projects.maxOfOrNull { it.updatedAt } ?: 0.0,
                    hostPinned.nodes.maxOfOrNull { it.updatedAt } ?: 0.0,
                    hostUnpinnedRaw.maxOfOrNull { it.updatedAt } ?: 0.0,
                )

                val hostVisibleProjects = hostPinned.projects.count { it.project != null } +
                    filteredUnpinned.count { it.project != null }

                rawGroups.add(
                    HomeHostProjectGroup(
                        host = host,
                        hostState = state,
                        computerPinned = hostPinned,
                        items = filteredUnpinned,
                        hiddenEmptyCount = hiddenCount,
                        visibleProjectCount = hostVisibleProjects,
                        waitingCount = waiting,
                        runningCount = running,
                        latestActivity = latest,
                    ),
                )
            }

            val orderedGroups = HomeProjectSorter.sortHosts(
                hosts = rawGroups,
                sort = sort,
                name = { it.hostState.name },
                latestActivity = { it.latestActivity },
            )

            // 2. 组装平铺 / 单机未置顶项目列表（已置顶项目在平铺/单机视角下全部进入顶部置顶区）
            val baseFlatAll = if (several) {
                HomeSequenceOrder.ordered(allRemainingUnpinnedProjects, savedOrder = flatOrder) { it.id }
            } else {
                allRemainingUnpinnedProjects
            }
            val sortedFlatAll = if (sort == HomeProjectSort.CUSTOM) {
                // Only here do the pinned projects come before the others.
                baseFlatAll.sortedBy { if (it.project == null) 0 else if (it.isPinned) 1 else 2 }
            } else {
                HomeProjectSorter.sortProjects(
                    items = baseFlatAll,
                    sort = sort,
                    keepNoProjectFirstInCustom = true,
                    descriptor = { it.sortable },
                )
            }
            val flatVisible = if (showEmpty) sortedFlatAll else sortedFlatAll.filterNot { it.isEmptyProject }
            val hiddenEmpty = sortedFlatAll.size - flatVisible.size

            val displayed = buildList {
                addAll(pinnedClean.projects)
                if (grouped) {
                    orderedGroups.forEach { g ->
                        addAll(g.computerPinned.projects)
                        addAll(g.items)
                    }
                } else {
                    addAll(flatVisible)
                }
            }
            val visibleCount = if (grouped) {
                orderedGroups.sumOf { it.visibleProjectCount }
            } else {
                flatVisible.count { it.project != null }
            }

            return HomeProjectsSnapshot(
                pinned = pinnedClean,
                unpinnedBots = orderedUnpinnedBots,
                groups = orderedGroups,
                flatItems = flatVisible,
                allFlatEditableItems = sortedFlatAll,
                visibleProjectCount = visibleCount,
                hiddenEmptyCount = hiddenEmpty,
                allDisplayedItems = displayed,
                liftedNodeKeys = lifted,
            )
        }
    }
}

/** 主机在 `homeFolds` 中的折叠键，避免与会话/任务 ID 冲突。 */
internal fun homeHostFoldKey(hostId: String): String = "host:$hostId"

/** 首页分组头右侧使用的超简短连接状态文案，防止挤压长电脑名。 */
internal fun HostUiState.compactHeaderConnection(nowMs: Long = System.currentTimeMillis()): String {
    if (needsKettuUpdate) return KettuStrings.t("Update needed")
    if (linkVisual != HostLinkVisual.Online && isActivelyRestartingForUpdate(nowMs)) {
        return KettuStrings.t("Updating…")
    }
    return when (effectiveLinkVisual(nowMs)) {
        HostLinkVisual.Online -> when (reach) {
            is HostReach.Direct -> KettuStrings.t("LAN")
            is HostReach.Relay -> KettuStrings.t("Relay")
            else -> KettuStrings.t("Online")
        }
        HostLinkVisual.Connecting -> KettuStrings.t("Connecting…")
        HostLinkVisual.Reconnecting -> KettuStrings.t("Reconnecting")
        HostLinkVisual.Failed -> KettuStrings.t("Can’t connect")
        HostLinkVisual.Offline -> {
            val since = lastOnlineMs ?: disconnectedAtMs
            if (since != null && since > 0L) {
                KettuStrings.tf("Offline · %@", formatShortAgo(since.toDouble(), nowMs))
            } else {
                KettuStrings.t("Offline")
            }
        }
    }
}

internal enum class HomeHostSectionTail {
    COLLAPSED,
    EMPTY_OR_OFFLINE_HINT,
    DRILLDOWN_PROJECT,
}

@Immutable
internal data class HomeHostHeaderSpacingMetrics(
    val outerTopGap: Dp,
    val minRowHeight: Dp,
    val contentTopPadding: Dp,
    val contentBottomPadding: Dp,
)

/**
 * Shared spacing contract for grouped computer sections on Home.
 *
 * Keeping the inter-computer gap outside the header's `heightIn(min = 36.dp)` row prevents the
 * minimum height constraint from absorbing asymmetric top padding on subsequent headers, so
 * visual spacing between computers stays uniform across first/subsequent, collapsed, populated,
 * empty, and offline sections at every font scale.
 */
internal object HomeHostSectionSpacing {
    val SECTION_TOP_GAP: Dp = 10.dp
    val HEADER_MIN_HEIGHT: Dp = 36.dp
    val HEADER_VERTICAL_PADDING: Dp = 9.dp
    val NOTE_TOP_PADDING: Dp = 4.dp
    val NOTE_BOTTOM_PADDING: Dp = 9.dp
    val DRILLDOWN_ROW_VERTICAL_PADDING: Dp = 10.dp

    fun headerMetrics(isFirst: Boolean): HomeHostHeaderSpacingMetrics = HomeHostHeaderSpacingMetrics(
        outerTopGap = if (isFirst) 0.dp else SECTION_TOP_GAP,
        minRowHeight = HEADER_MIN_HEIGHT,
        contentTopPadding = HEADER_VERTICAL_PADDING,
        contentBottomPadding = HEADER_VERTICAL_PADDING,
    )

    fun measureVisualGapDp(
        precedingIsFirst: Boolean,
        precedingTail: HomeHostSectionTail,
        headerTextHeightDp: Float,
    ): Float {
        fun visualVerticalInsets(metrics: HomeHostHeaderSpacingMetrics): Pair<Float, Float> {
            val paddedContentHeight =
                headerTextHeightDp + metrics.contentTopPadding.value + metrics.contentBottomPadding.value
            val rowHeight = maxOf(metrics.minRowHeight.value, paddedContentHeight)
            val extraSlack = ((rowHeight - paddedContentHeight) / 2f).coerceAtLeast(0f)
            return (metrics.contentTopPadding.value + extraSlack) to
                (metrics.contentBottomPadding.value + extraSlack)
        }

        val precedingMetrics = headerMetrics(isFirst = precedingIsFirst)
        val nextMetrics = headerMetrics(isFirst = false)
        val (_, precedingHeaderBottom) = visualVerticalInsets(precedingMetrics)
        val (nextHeaderTop, _) = visualVerticalInsets(nextMetrics)

        val precedingTailBottom = when (precedingTail) {
            HomeHostSectionTail.COLLAPSED -> precedingHeaderBottom
            HomeHostSectionTail.EMPTY_OR_OFFLINE_HINT -> NOTE_BOTTOM_PADDING.value
            HomeHostSectionTail.DRILLDOWN_PROJECT -> DRILLDOWN_ROW_VERTICAL_PADDING.value
        }
        return precedingTailBottom + nextMetrics.outerTopGap.value + nextHeaderTop
    }
}

/** 折叠态主机分组头内联三点运行指示器（30 fps 纯 Canvas 重绘，对齐 iOS `RunDots`）。 */
@Composable
internal fun InlineRunDots(
    live: Boolean,
    dotSize: Dp = 2.8.dp,
) {
    val colors = Palette.colors
    val timeMsState = remember30FpsTimeMsState(active = live)
    val gap = 2.dp
    val totalWidth = dotSize * 3 + gap * 2

    Canvas(modifier = Modifier.size(width = totalWidth, height = dotSize)) {
        val phase = if (live) {
            quantizedCyclePhase(elapsedMs = timeMsState.value, periodMs = 900L, range = 3f)
        } else {
            0f
        }
        val dPx = dotSize.toPx()
        val gapPx = gap.toPx()
        val radius = dPx / 2f
        val cy = size.height / 2f
        for (i in 0 until 3) {
            val alpha = if (!live) {
                0.5f
            } else {
                val dist = abs(phase - i).let { minOf(it, 3f - it) }
                (1f - (dist / 1.1f).coerceIn(0f, 1f)) * 0.75f + 0.25f
            }
            drawCircle(
                color = if (live) colors.fox.copy(alpha = alpha) else colors.faint.copy(alpha = alpha),
                radius = radius,
                center = Offset(radius + i * (dPx + gapPx), cy),
            )
        }
    }
}

/** Minimal immutable layout slot for a visible item in a vertical reorderable list. */
internal data class VerticalDragItemSlot(
    val key: String,
    val index: Int,
    val offset: Int,
    val size: Int,
) {
    val bottom: Int get() = offset + size
    val center: Float get() = offset + size / 2f
}

/** Immutable snapshot of the list viewport and visible items used for drag-reorder math. */
internal data class VerticalDragLayoutSnapshot(
    val visibleItems: List<VerticalDragItemSlot>,
    val viewportStartOffset: Int,
    val viewportEndOffset: Int,
)

private fun LazyListLayoutInfo.toVerticalDragLayoutSnapshot(): VerticalDragLayoutSnapshot =
    VerticalDragLayoutSnapshot(
        visibleItems = visibleItemsInfo.mapNotNull { info ->
            val key = info.key as? String ?: return@mapNotNull null
            VerticalDragItemSlot(
                key = key,
                index = info.index,
                offset = info.offset,
                size = info.size,
            )
        },
        viewportStartOffset = viewportStartOffset,
        viewportEndOffset = viewportEndOffset,
    )

/**
 * Group-isolated vertical drag-to-reorder state machine for [LazyColumn]:
 * - Supports live in-place reordering within isolated groups (per-host pinned/unpinned buckets or
 *   flat cross-host project lists) inside a single [LazyColumn].
 * - Maintains a local [workingOrder] during the gesture and commits once on release to avoid
 *   mid-drag RPC churn.
 * - Waits for Compose layout to reflect a swap before evaluating further swaps so downward and
 *   upward drags never reverse themselves against stale pre-recomposition [LazyListLayoutInfo].
 * - Supports edge auto-scroll with visual offset compensation near the top and bottom viewport edges.
 */
@Stable
internal class VerticalDragReorderState internal constructor(
    private val layoutSnapshot: () -> VerticalDragLayoutSnapshot,
    private val pinViewport: () -> Unit,
    private val onStartHaptic: () -> Unit,
    private val onSwapHaptic: () -> Unit,
) {
    constructor(
        listState: LazyListState,
        haptics: KettuHaptics,
    ) : this(
        layoutSnapshot = { listState.layoutInfo.toVerticalDragLayoutSnapshot() },
        pinViewport = {
            listState.requestScrollToItem(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
            )
        },
        onStartHaptic = { haptics.threshold() },
        onSwapHaptic = { haptics.segmentTick() },
    )

    /** Currently dragged group identifier (restricts swaps strictly within the group). */
    var activeGroupKey by mutableStateOf<String?>(null)
        private set

    /** Currently dragged LazyColumn item key. */
    var draggingItemKey by mutableStateOf<String?>(null)
        private set

    /** Live visual key order for the active group during an ongoing drag. */
    var workingOrder by mutableStateOf<List<String>?>(null)
        private set

    /** Where the dragged row is drawn from its place at [placedTop], which the next layout gives it. */
    var dragOffsetY by mutableFloatStateOf(0f)
        private set

    /** Viewport edge auto-scroll velocity (px/frame; negative scrolls up, positive scrolls down). */
    var overscrollVelocity by mutableFloatStateOf(0f)
        private set

    private var initialOrder: List<String> = emptyList()
    private var commitCallback: ((fromIndex: Int, toIndex: Int, initial: List<String>, final: List<String>) -> Unit)? = null
    private var awaitingLayoutSync: Boolean = false

    /** The top of the dragged row's place in the list. With [dragOffsetY] it makes where the finger holds the row. */
    private var placedTop by mutableFloatStateOf(0f)
    private var pendingLayoutOffsetShift: Float = 0f

    /** Reorders [items] according to [workingOrder] when [groupKey] is active; returns [items] otherwise. */
    fun <T> orderedForGroup(
        groupKey: String,
        items: List<T>,
        itemKeyOf: (T) -> String,
    ): List<T> {
        if (activeGroupKey != groupKey) return items
        val live = workingOrder ?: return items
        val map = items.associateBy(itemKeyOf)
        val reordered = ArrayList<T>(items.size)
        for (key in live) {
            map[key]?.let { reordered.add(it) }
        }
        // Fallback: append any items that arrived mid-drag so nothing disappears.
        if (reordered.size < items.size) {
            val present = live.toHashSet()
            for (item in items) {
                if (itemKeyOf(item) !in present) reordered.add(item)
            }
        }
        return reordered
    }

    /** Starts a vertical drag-to-reorder gesture for [itemKey] within [groupKey]. */
    fun startDrag(
        groupKey: String,
        itemKey: String,
        groupItemKeys: List<String>,
        onCommit: (fromIndex: Int, toIndex: Int, initial: List<String>, final: List<String>) -> Unit,
    ) {
        if (groupItemKeys.size <= 1 || itemKey !in groupItemKeys) return
        activeGroupKey = groupKey
        draggingItemKey = itemKey
        initialOrder = groupItemKeys
        workingOrder = groupItemKeys
        dragOffsetY = 0f
        placedTop = layoutSnapshot().visibleItems.firstOrNull { it.key == itemKey }?.offset?.toFloat() ?: 0f
        overscrollVelocity = 0f
        awaitingLayoutSync = false
        pendingLayoutOffsetShift = 0f
        commitCallback = onCommit
        onStartHaptic()
    }

    /** Applies a pointer vertical drag delta and checks for neighbor midpoint crossing. */
    fun onDragDelta(deltaY: Float, edgeThresholdPx: Float) {
        if (draggingItemKey == null) return
        dragOffsetY += deltaY
        checkSwapAndOverscroll(edgeThresholdPx)
    }

    /** Compensates visual offset after edge auto-scroll consumes [consumedY] px and re-checks swaps. */
    fun onAutoScrolled(consumedY: Float, edgeThresholdPx: Float) {
        if (draggingItemKey == null || consumedY == 0f) return
        dragOffsetY += consumedY
        placedTop -= consumedY
        checkSwapAndOverscroll(edgeThresholdPx)
    }

    /**
     * How far the dragged row is drawn from where the list has it now. Read while drawing, so the row
     * stays under the finger in the very frame the rows above it fold and the list moves up.
     */
    fun translation(): Float {
        val top = layoutSnapshot().visibleItems.firstOrNull { it.key == draggingItemKey }?.offset ?: return dragOffsetY
        return placedTop + dragOffsetY - top
    }

    /** Looks at the list again after each layout, which a swap or a folded row above changes. */
    fun onFrame(edgeThresholdPx: Float) {
        if (draggingItemKey == null) return
        checkSwapAndOverscroll(edgeThresholdPx)
    }

    /** Ends the active drag session and invokes the commit callback when the item moved. */
    fun endDrag(cancelled: Boolean = false) {
        val draggedKey = draggingItemKey
        val finalList = workingOrder
        val startList = initialOrder
        val commit = commitCallback

        activeGroupKey = null
        draggingItemKey = null
        workingOrder = null
        dragOffsetY = 0f
        overscrollVelocity = 0f
        awaitingLayoutSync = false
        pendingLayoutOffsetShift = 0f
        initialOrder = emptyList()
        commitCallback = null

        if (!cancelled && draggedKey != null && finalList != null && commit != null) {
            val fromIndex = startList.indexOf(draggedKey)
            val toIndex = finalList.indexOf(draggedKey)
            if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                commit(fromIndex, toIndex, startList, finalList)
            }
        }
    }

    private fun checkSwapAndOverscroll(edgeThresholdPx: Float) {
        val draggedKey = draggingItemKey ?: return
        val order = workingOrder ?: return
        val snapshot = layoutSnapshot()
        val visible = snapshot.visibleItems
        val currentInfo = visible.firstOrNull { it.key == draggedKey }
        if (currentInfo == null) {
            overscrollVelocity = 0f
            return
        }
        val currentIdx = order.indexOf(draggedKey)
        if (currentIdx < 0) return

        val layoutSynced = isLayoutSyncedWithOrder(visible, order)
        if (awaitingLayoutSync) {
            if (!layoutSynced) {
                // Layout still reflects pre-swap slot offsets; keep edge overscroll accurate with
                // the projected post-swap top and wait for Compose to finish laying out the swap.
                val projectedTop = currentInfo.offset + pendingLayoutOffsetShift + dragOffsetY
                updateOverscrollVelocity(
                    draggedTop = projectedTop,
                    draggedBottom = projectedTop + currentInfo.size,
                    viewportStart = snapshot.viewportStartOffset.toFloat(),
                    viewportEnd = snapshot.viewportEndOffset.toFloat(),
                    edgeThresholdPx = edgeThresholdPx,
                )
                return
            }
            awaitingLayoutSync = false
            pendingLayoutOffsetShift = 0f
        } else if (!layoutSynced) {
            return
        }
        dragOffsetY += placedTop - currentInfo.offset
        placedTop = currentInfo.offset.toFloat()

        val draggedTop = currentInfo.offset + dragOffsetY
        val draggedBottom = draggedTop + currentInfo.size
        val draggedCenter = draggedTop + currentInfo.size / 2f

        // Evaluate at most one swap direction against the current layout pass; checking the
        // opposite direction immediately against stale pre-recomposition offsets would undo a
        // downward swap on the spot.
        val swappedDown = if (currentIdx < order.lastIndex) {
            val nextKey = order[currentIdx + 1]
            val nextInfo = visible.firstOrNull { it.key == nextKey }
            if (nextInfo != null && nextInfo.index > currentInfo.index && draggedCenter > nextInfo.center) {
                val layoutShift = (nextInfo.bottom - currentInfo.bottom).toFloat()
                swapInWorkingOrder(
                    from = currentIdx,
                    to = currentIdx + 1,
                    layoutShift = layoutShift,
                )
                true
            } else {
                false
            }
        } else {
            false
        }

        if (!swappedDown && currentIdx > 0) {
            val prevKey = order[currentIdx - 1]
            val prevInfo = visible.firstOrNull { it.key == prevKey }
            if (prevInfo != null && prevInfo.index < currentInfo.index && draggedCenter < prevInfo.center) {
                val layoutShift = -(currentInfo.offset - prevInfo.offset).toFloat()
                swapInWorkingOrder(
                    from = currentIdx,
                    to = currentIdx - 1,
                    layoutShift = layoutShift,
                )
            }
        }

        updateOverscrollVelocity(
            draggedTop = draggedTop,
            draggedBottom = draggedBottom,
            viewportStart = snapshot.viewportStartOffset.toFloat(),
            viewportEnd = snapshot.viewportEndOffset.toFloat(),
            edgeThresholdPx = edgeThresholdPx,
        )
    }

    private fun isLayoutSyncedWithOrder(
        visible: List<VerticalDragItemSlot>,
        order: List<String>,
    ): Boolean {
        val rankByKey = HashMap<String, Int>(order.size * 2)
        order.forEachIndexed { idx, key -> rankByKey[key] = idx }
        val orderedVisible = if (isSortedByIndex(visible)) visible else visible.sortedBy { it.index }
        var previousRank = -1
        for (slot in orderedVisible) {
            val rank = rankByKey[slot.key] ?: continue
            if (rank <= previousRank) return false
            previousRank = rank
        }
        return true
    }

    private fun isSortedByIndex(slots: List<VerticalDragItemSlot>): Boolean {
        for (i in 1 until slots.size) {
            if (slots[i].index < slots[i - 1].index) return false
        }
        return true
    }

    private fun updateOverscrollVelocity(
        draggedTop: Float,
        draggedBottom: Float,
        viewportStart: Float,
        viewportEnd: Float,
        edgeThresholdPx: Float,
    ) {
        if (edgeThresholdPx <= 0f) {
            overscrollVelocity = 0f
            return
        }
        overscrollVelocity = when {
            draggedTop < viewportStart + edgeThresholdPx -> {
                val ratio = ((viewportStart + edgeThresholdPx - draggedTop) / edgeThresholdPx).coerceIn(0f, 1f)
                -ratio * 18f
            }
            draggedBottom > viewportEnd - edgeThresholdPx -> {
                val ratio = ((draggedBottom - (viewportEnd - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1f)
                ratio * 18f
            }
            else -> 0f
        }
    }

    private fun swapInWorkingOrder(from: Int, to: Int, layoutShift: Float) {
        val current = workingOrder ?: return
        if (from !in current.indices || to !in current.indices || from == to) return
        val next = current.toMutableList()
        val moved = next.removeAt(from)
        next.add(to, moved)
        workingOrder = next
        dragOffsetY -= layoutShift
        placedTop += layoutShift
        awaitingLayoutSync = true
        pendingLayoutOffsetShift = layoutShift
        // Pin first visible item anchor so swapping row 0 does not jump LazyColumn's scroll position.
        pinViewport()
        onSwapHaptic()
    }
}

/** Creates and drives [VerticalDragReorderState]'s per-frame layout sync and edge auto-scroll loop. */
@Composable
internal fun rememberVerticalDragReorderState(
    listState: LazyListState,
): VerticalDragReorderState {
    val haptics = rememberKettuHaptics()
    val density = LocalDensity.current
    val edgeThresholdPx = remember(density) { with(density) { 68.dp.toPx() } }
    val state = remember(listState, haptics) { VerticalDragReorderState(listState, haptics) }

    LaunchedEffect(state.draggingItemKey) {
        if (state.draggingItemKey == null) return@LaunchedEffect
        while (state.draggingItemKey != null) {
            withFrameNanos { }
            state.onFrame(edgeThresholdPx)
            val speed = state.overscrollVelocity
            if (speed != 0f) {
                val consumed = listState.scrollBy(speed)
                if (consumed != 0f) {
                    state.onAutoScrolled(consumed, edgeThresholdPx)
                }
            }
        }
    }
    return state
}

/** What a touch on a row has come to before it counts as held. */
internal enum class RowPress { Down, Tapped, GivenUp }

/**
 * A finger lifted where it came down taps the row, unless the list took the touch, as it does with
 * the one that puts the buttons of another row away; [moved] past [slop] it scrolls or swipes.
 */
internal fun rowPress(pressed: Boolean, taken: Boolean, moved: Float, slop: Float): RowPress = when {
    !pressed -> if (taken) RowPress.GivenUp else RowPress.Tapped
    moved > slop -> RowPress.GivenUp
    else -> RowPress.Down
}

/**
 * Visual lift & direct in-place hold-and-drag reorder container for Home project rows.
 *
 * - Tap opens/toggles the row.
 * - Moving before the long-press timeout yields to `LazyColumn` scrolling and `SwipeRevealRow`.
 * - Holding without moving past drag threshold opens [onLongPressMenu].
 * - Holding and dragging vertically when [dragEnabled] is true lifts the row and swaps slots live
 *   within [groupKey] via [reorderState], committing on release.
 */
internal fun Modifier.inPlaceHoldDragProject(
    itemKey: String,
    groupKey: String,
    groupItemKeys: List<String>,
    dragEnabled: Boolean,
    reorderState: VerticalDragReorderState,
    onTap: () -> Unit,
    onLongPressMenu: () -> Unit,
    onMenuCancel: () -> Unit,
    press: MutableInteractionSource,
    onCommit: (fromIndex: Int, toIndex: Int, initial: List<String>, final: List<String>) -> Unit,
    onAccessibilityStep: ((delta: Int) -> Unit)? = null,
    accessibilityStateDescription: String? = null,
): Modifier = composed {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val edgeThresholdPx = remember(density) { with(density) { 68.dp.toPx() } }
    val latestGroupKey by rememberUpdatedState(groupKey)
    val latestGroupKeys by rememberUpdatedState(groupItemKeys)
    val latestDragEnabled by rememberUpdatedState(dragEnabled)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPressMenu by rememberUpdatedState(onLongPressMenu)
    val latestOnMenuCancel by rememberUpdatedState(onMenuCancel)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val pressScope = rememberCoroutineScope()
    val latestOnAccessibilityStep by rememberUpdatedState(onAccessibilityStep)
    val isDragging = reorderState.draggingItemKey == itemKey
    val shape = RoundedCornerShape(12.dp)

    val swipeActions = LocalSwipeRevealActions.current
    val reorderActions = if (dragEnabled && onAccessibilityStep != null && groupItemKeys.size > 1) {
        val currentIdx = groupItemKeys.indexOf(itemKey)
        buildList {
            if (currentIdx > 0) {
                add(
                    CustomAccessibilityAction(KettuStrings.t("Move up")) {
                        latestOnAccessibilityStep?.invoke(-1)
                        true
                    },
                )
            }
            if (currentIdx in 0 until groupItemKeys.lastIndex) {
                add(
                    CustomAccessibilityAction(KettuStrings.t("Move down")) {
                        latestOnAccessibilityStep?.invoke(1)
                        true
                    },
                )
            }
        }
    } else {
        emptyList()
    }
    val mergedActions = mergeSwipeAccessibilityActions(swipeActions, reorderActions)
    val a11yModifier = Modifier.semantics(mergeDescendants = true) {
        if (accessibilityStateDescription != null) {
            stateDescription = accessibilityStateDescription
        }
        onClick {
            latestOnTap()
            true
        }
        onLongClick {
            latestOnLongPressMenu()
            true
        }
        if (mergedActions.isNotEmpty()) {
            customActions = mergedActions
        }
    }

    this
        .pointerInput(itemKey) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val touchSlop = viewConfiguration.touchSlop
                var releasedBeforeLongPress = false
                var movedBeforeLongPress = false
                val interaction = PressInteraction.Press(down.position)
                // Shown once the finger rests, so a scroll does not flash each row it starts on.
                val pressing = pressScope.launch {
                    delay(80)
                    press.emit(interaction)
                }
                fun release() {
                    val shown = pressing.isCompleted
                    pressing.cancel()
                    if (shown) pressScope.launch { press.emit(PressInteraction.Release(interaction)) }
                }

                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val moved = change.position - down.position
                        when (rowPress(change.pressed, change.isConsumed, maxOf(abs(moved.x), abs(moved.y)), touchSlop)) {
                            RowPress.Down -> continue
                            RowPress.Tapped -> releasedBeforeLongPress = true
                            RowPress.GivenUp -> movedBeforeLongPress = true
                        }
                        if (!change.pressed) change.consume()
                        break
                    }
                }

                release()
                if (releasedBeforeLongPress) {
                    latestOnTap()
                    return@awaitEachGesture
                }
                if (movedBeforeLongPress) {
                    return@awaitEachGesture
                }

                // Long-press threshold reached while held stationary.
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnLongPressMenu()
                if (!latestDragEnabled || latestGroupKeys.size <= 1) return@awaitEachGesture

                var dragStarted = false
                var accumDy = 0f
                val dragTriggerSlop = touchSlop * 0.7f
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (dragStarted) reorderState.endDrag(cancelled = false)
                            break
                        }
                        val dy = change.position.y - change.previousPosition.y
                        if (!dragStarted) {
                            accumDy += dy
                            if (abs(change.position.y - down.position.y) > dragTriggerSlop) {
                                dragStarted = true
                                latestOnMenuCancel()
                                change.consume()
                                reorderState.startDrag(
                                    groupKey = latestGroupKey,
                                    itemKey = itemKey,
                                    groupItemKeys = latestGroupKeys,
                                    onCommit = latestOnCommit,
                                )
                                reorderState.onDragDelta(accumDy, edgeThresholdPx)
                            }
                        } else {
                            change.consume()
                            reorderState.onDragDelta(dy, edgeThresholdPx)
                        }
                    }
                } finally {
                    if (dragStarted && reorderState.draggingItemKey == itemKey) {
                        reorderState.endDrag(cancelled = true)
                    }
                }
            }
        }
        .then(a11yModifier)
}

/** Lifts the row being moved over the others; put it on the list's own item. */
@Composable
internal fun Modifier.liftedWhileMoved(state: VerticalDragReorderState, itemKey: String): Modifier {
    if (state.draggingItemKey != itemKey) return this
    val shape = RoundedCornerShape(14.dp)
    return this
        .zIndex(10f)
        .graphicsLayer { translationY = state.translation() }
        .kettuShadow(
            elevation = 8.dp,
            shape = shape,
            ambientAlphaLight = 0.08f,
            spotAlphaLight = 0.16f,
            ambientAlphaDark = 0.30f,
            spotAlphaDark = 0.50f,
        )
        .clip(shape)
        .background(Palette.colors.card)
}
