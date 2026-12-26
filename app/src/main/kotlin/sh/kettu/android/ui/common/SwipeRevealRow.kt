package sh.kettu.android.ui.common

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.itos.coui.effect.CouiMetaballBody
import com.itos.coui.effect.CouiMetaballRenderer
import com.itos.coui.motion.rememberCouiMetaballFollowingTranslation
import com.itos.coui.shape.CouiShape
import com.itos.coui.swipereveal.CouiSwipeRevealDefaults
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.Palette

/** 列表行侧滑后露出的单个操作按钮定义。 */
@Immutable
data class SwipeRowAction(
    val icon: KettuIcon,
    val label: String,
    val backgroundColor: Color,
    val onClick: () -> Unit,
)

/** How much of the row's width a full swipe takes. */
private const val FULL_SWIPE = 0.6f

/**
 * Builds TalkBack custom accessibility actions mirroring a [SwipeRevealRow]'s leading and trailing
 * swipe actions in their exact order, routing each invocation through [onInvoke].
 */
internal fun buildSwipeAccessibilityActions(
    leadingActions: List<SwipeRowAction>,
    trailingActions: List<SwipeRowAction>,
    onInvoke: (SwipeRowAction) -> Unit,
): List<CustomAccessibilityAction> = buildList(leadingActions.size + trailingActions.size) {
    for (action in leadingActions) {
        if (action.label.isNotBlank()) {
            add(
                CustomAccessibilityAction(action.label) {
                    onInvoke(action)
                    true
                },
            )
        }
    }
    for (action in trailingActions) {
        if (action.label.isNotBlank()) {
            add(
                CustomAccessibilityAction(action.label) {
                    onInvoke(action)
                    true
                },
            )
        }
    }
}

/**
 * Custom accessibility actions provided by an enclosing [SwipeRevealRow] so the row's clickable
 * semantics node can expose them directly on the focused TalkBack element (and merge them with
 * any additional custom actions such as drag-reorder steps).
 */
internal val LocalSwipeRevealActions = compositionLocalOf<List<CustomAccessibilityAction>> {
    emptyList()
}

/**
 * Merges swipe actions ahead of any extra custom accessibility actions (such as drag-reorder
 * steps) so neither overwrites the other on the same semantics node.
 */
internal fun mergeSwipeAccessibilityActions(
    swipeActions: List<CustomAccessibilityAction>,
    extraActions: List<CustomAccessibilityAction> = emptyList(),
): List<CustomAccessibilityAction> = when {
    swipeActions.isEmpty() -> extraActions
    extraActions.isEmpty() -> swipeActions
    else -> swipeActions + extraActions
}

/**
 * Attaches the enclosing [SwipeRevealRow]'s custom accessibility actions to the same semantics
 * node as the row's click/tap modifier, preserving [extraActions] after the swipe actions.
 * Leaves the modifier untouched when neither list has any actions.
 */
@Composable
internal fun Modifier.swipeRevealSemantics(
    extraActions: List<CustomAccessibilityAction> = emptyList(),
): Modifier {
    val merged = mergeSwipeAccessibilityActions(LocalSwipeRevealActions.current, extraActions)
    return if (merged.isNotEmpty()) {
        this.semantics { customActions = merged }
    } else {
        this
    }
}

private val EmptySwipeClose: () -> Unit = {}

private val SwipeRowEdgePadding = 12.dp
private val SwipeCardCornerRadius = 14.dp
private val SwipeCardActiveShape = CouiShape(SwipeCardCornerRadius, 2.2f)

/**
 * 两段式侧滑操作行（接入 ColorOS 17 / COUI-Kit 原生融合球 Metaball 动画）：
 * - 左滑露出右侧融合球按钮组（例如「归档」+「删除」），松手按 COUI 弹簧吸附停留；
 * - 右滑露出左侧融合球按钮组（例如「置顶/取消置顶」+「标为已读/未读」）；
 * - 拖拽时行边缘与操作圆球通过 [CouiMetaballRenderer] 实时融出液态桥接，超过跟随距离后由
 *   [rememberCouiMetaballFollowingTranslation] 脱离并弹性回弹落位，图标带渐进模糊浮现；
 * - API 31–32 自动退化为同款弹簧跟随 + 圆球缩放淡入，通过共享 openedKey 确保全局最多展开一行。
 */
@Composable
fun SwipeRevealRow(
    itemKey: String,
    openedKey: String?,
    onOpenedKeyChange: (String?) -> Unit,
    leadingActions: List<SwipeRowAction> = emptyList(),
    trailingActions: List<SwipeRowAction> = emptyList(),
    @Suppress("UNUSED_PARAMETER") actionWidth: Dp = 60.dp,
    contentBackground: Color = Palette.colors.app,
    idleBackground: Color = contentBackground,
    /** Pulled over most of its width and let go, the row does what its outermost button does. */
    fullSwipe: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable (isRevealed: Boolean, close: () -> Unit) -> Unit,
) {
    // 无任何侧滑动作时走零状态、零协程、零手势直通路径，降低首页大列表组合与滚动开销
    if (leadingActions.isEmpty() && trailingActions.isEmpty()) {
        CompositionLocalProvider(LocalSwipeRevealActions provides emptyList()) {
            Box(modifier = modifier.fillMaxWidth()) {
                content(false, EmptySwipeClose)
            }
        }
        return
    }

    val density = LocalDensity.current
    val haptics = rememberKettuHaptics()
    val scope = rememberCoroutineScope()
    val ballSizeDp = CouiSwipeRevealDefaults.fusedActionSize
    val gapDp = CouiSwipeRevealDefaults.menuMinimumGap
    val leadingWidthPx = remember(density, leadingActions.size) {
        if (leadingActions.isEmpty()) 0f
        else with(density) { (SwipeRowEdgePadding + ballSizeDp * leadingActions.size + gapDp * leadingActions.size).toPx() }
    }
    val trailingWidthPx = remember(density, trailingActions.size) {
        if (trailingActions.isEmpty()) 0f
        else with(density) { (SwipeRowEdgePadding + ballSizeDp * trailingActions.size + gapDp * trailingActions.size).toPx() }
    }
    val maxOverscrollPx = with(density) { 24.dp.toPx() }
    var rowWidth by remember { mutableIntStateOf(0) }
    val latestLeading by rememberUpdatedState(leadingActions)
    val latestTrailing by rememberUpdatedState(trailingActions)

    val offsetX = remember(itemKey) { Animatable(0f) }
    var thresholdCrossedSide by remember(itemKey) { mutableIntStateOf(0) }
    val latestOpenedKey by rememberUpdatedState(openedKey)
    val latestOnOpenedKeyChange by rememberUpdatedState(onOpenedKeyChange)
    val isOtherOrNoneOpened = openedKey != itemKey

    // 仅当本行不是当前展开行且存在非零位移时才平滑弹回关闭，避免切换展开行时无关行反复重启协程
    LaunchedEffect(isOtherOrNoneOpened, itemKey) {
        if (isOtherOrNoneOpened && offsetX.value != 0f) {
            offsetX.animateTo(0f, animationSpec = CouiSwipeRevealDefaults.itemSettleSpec)
        }
    }

    val closeSelf: () -> Unit = remember(itemKey, scope, offsetX) {
        {
            if (latestOpenedKey == itemKey) {
                latestOnOpenedKeyChange(null)
            }
            if (offsetX.value != 0f || offsetX.isRunning) {
                scope.launch {
                    offsetX.animateTo(0f, animationSpec = CouiSwipeRevealDefaults.itemSettleSpec)
                }
            }
        }
    }

    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (!isOtherOrNoneOpened) {
        DisposableEffect(itemKey) {
            val row = OpenSwipe.Row(
                bounds = { place[0]?.takeIf { it.isAttached }?.boundsInRoot() },
                close = { if (latestOpenedKey == itemKey) latestOnOpenedKeyChange(null) },
            )
            OpenSwipe.opened(row)
            onDispose { OpenSwipe.gone(row) }
        }
    }

    // Counted here, as the offset itself is written a moment later and would lose quick moves.
    val dragged = remember(itemKey) { mutableFloatStateOf(0f) }

    val invokeAction: (SwipeRowAction) -> Unit = remember(closeSelf) {
        { action ->
            closeSelf()
            action.onClick()
        }
    }

    val accessibilityActions = remember(leadingActions, trailingActions, invokeAction) {
        buildSwipeAccessibilityActions(
            leadingActions = leadingActions,
            trailingActions = trailingActions,
            onInvoke = invokeAction,
        )
    }
    val dragState = rememberDraggableState { delta ->
        val last = dragged.floatValue
        val raw = last + delta
        val minBound = if (trailingWidthPx > 0f) -(trailingWidthPx + maxOverscrollPx) else 0f
        val maxBound = if (leadingWidthPx > 0f) (leadingWidthPx + maxOverscrollPx) else 0f
        // 超出按钮总宽时施加阻尼，保持原生弹性手感
        val damped = if (fullSwipe) {
            raw.coerceIn(
                if (trailingWidthPx > 0f) -rowWidth.toFloat() else 0f,
                if (leadingWidthPx > 0f) rowWidth.toFloat() else 0f,
            )
        } else {
            when {
                raw < -trailingWidthPx && trailingWidthPx > 0f -> {
                    val extra = raw + trailingWidthPx
                    -trailingWidthPx + extra * 0.25f
                }
                raw > leadingWidthPx && leadingWidthPx > 0f -> {
                    val extra = raw - leadingWidthPx
                    leadingWidthPx + extra * 0.25f
                }
                else -> raw
            }.coerceIn(minBound, maxBound)
        }
        // Fire semantic threshold haptic once when crossing into the reveal zone.
        if (trailingWidthPx > 0f && damped <= -trailingWidthPx * 0.4f) {
            if (thresholdCrossedSide != -1) {
                thresholdCrossedSide = -1
                haptics.threshold()
            }
        } else if (leadingWidthPx > 0f && damped >= leadingWidthPx * 0.4f) {
            if (thresholdCrossedSide != 1) {
                thresholdCrossedSide = 1
                haptics.threshold()
            }
        } else if (
            (thresholdCrossedSide == -1 && damped > -trailingWidthPx * 0.25f) ||
            (thresholdCrossedSide == 1 && damped < leadingWidthPx * 0.25f)
        ) {
            thresholdCrossedSide = 0
        }
        if (fullSwipe && rowWidth > 0) {
            val far = abs(damped) >= rowWidth * FULL_SWIPE
            val was = abs(last) >= rowWidth * FULL_SWIPE
            if (far != was) haptics.threshold()
        }
        dragged.floatValue = damped
        scope.launch {
            offsetX.snapTo(damped)
        }
    }

    // 用 derivedStateOf 隔离布尔阈值切换，确保 120Hz 水平拖拽仅走布局阶段 offset 而不每帧重组 content
    val showLeading by remember(offsetX) { derivedStateOf { offsetX.value > 0.5f } }
    val showTrailing by remember(offsetX) { derivedStateOf { offsetX.value < -0.5f } }
    val isOffsetActive by remember(offsetX) { derivedStateOf { abs(offsetX.value) > 0.5f } }
    val isRevealed by remember(openedKey, itemKey, offsetX) {
        derivedStateOf { openedKey == itemKey || abs(offsetX.value) > 1f }
    }
    val fullSwipeArmed by remember(offsetX, fullSwipe) {
        derivedStateOf { fullSwipe && rowWidth > 0 && abs(offsetX.value) >= rowWidth * FULL_SWIPE }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidth = it.width }
            .onPlaced { place[0] = it }
            .clipToBounds(),
    ) {
        // 左侧露出的融合球按钮组（右滑显示）
        if (leadingActions.isNotEmpty() && showLeading) {
            SwipeMetaballActionsLayer(
                actions = leadingActions,
                isTrailing = false,
                offsetXProvider = { offsetX.value },
                rowWidthPx = rowWidth.toFloat(),
                fullSwipeArmed = fullSwipeArmed,
                onActionClick = invokeAction,
                modifier = Modifier.matchParentSize(),
            )
        }

        // 右侧露出的融合球按钮组（左滑显示）
        if (trailingActions.isNotEmpty() && showTrailing) {
            SwipeMetaballActionsLayer(
                actions = trailingActions,
                isTrailing = true,
                offsetXProvider = { offsetX.value },
                rowWidthPx = rowWidth.toFloat(),
                fullSwipeArmed = fullSwipeArmed,
                onActionClick = invokeAction,
                modifier = Modifier.matchParentSize(),
            )
        }

        // 前景内容层：静止时使用 idleBackground（可透出树线），滑动时使用不透明 contentBackground 并贴合融合球圆角
        val activeBg = if (isOffsetActive) contentBackground else idleBackground
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .then(if (isOffsetActive) Modifier.clip(SwipeCardActiveShape) else Modifier)
                .background(activeBg)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = dragState,
                    onDragStarted = {
                        dragged.floatValue = offsetX.value
                        thresholdCrossedSide = when {
                            trailingWidthPx > 0f && offsetX.value <= -trailingWidthPx * 0.4f -> -1
                            leadingWidthPx > 0f && offsetX.value >= leadingWidthPx * 0.4f -> 1
                            else -> 0
                        }
                        // 开始拖拽当前行时，立即收起列表中之前展开的其他行
                        if (latestOpenedKey != null && latestOpenedKey != itemKey) {
                            latestOnOpenedKeyChange(null)
                        }
                    },
                    onDragStopped = { velocity ->
                        val current = dragged.floatValue
                        val whole = fullSwipe && rowWidth > 0 && abs(current) >= rowWidth * FULL_SWIPE
                        val target = when {
                            whole -> 0f
                            // 左滑露出右侧按钮（归档 / 删除）
                            current < 0f && trailingWidthPx > 0f -> {
                                val openTrailing = velocity < -550f ||
                                    (velocity <= 350f && -current >= trailingWidthPx * 0.4f)
                                if (openTrailing) -trailingWidthPx else 0f
                            }
                            // 右滑露出左侧按钮（置顶 / 未读）
                            current > 0f && leadingWidthPx > 0f -> {
                                val openLeading = velocity > 550f ||
                                    (velocity >= -350f && current >= leadingWidthPx * 0.4f)
                                if (openLeading) leadingWidthPx else 0f
                            }
                            else -> 0f
                        }
                        if (target != 0f) {
                            latestOnOpenedKeyChange(itemKey)
                        } else if (latestOpenedKey == itemKey) {
                            latestOnOpenedKeyChange(null)
                        }
                        scope.launch {
                            offsetX.animateTo(target, animationSpec = CouiSwipeRevealDefaults.itemSettleSpec)
                        }
                        if (whole) (if (current > 0f) latestLeading.first() else latestTrailing.last()).onClick()
                    },
                ),
        ) {
            CompositionLocalProvider(LocalSwipeRevealActions provides accessibilityActions) {
                content(isRevealed, closeSelf)
            }
        }
    }
}

/**
 * Renders the ColorOS 17 metaball liquid-fusion action balls behind the sliding foreground row.
 * Each action slot owns its own [CouiMetaballRenderer] (API 33+) to avoid HWUI shader uniform
 * clobbering across sibling balls, and tracks the sliding edge with
 * [rememberCouiMetaballFollowingTranslation] for authentic attach-stretch-detach rebound physics.
 */
@Composable
private fun SwipeMetaballActionsLayer(
    actions: List<SwipeRowAction>,
    isTrailing: Boolean,
    offsetXProvider: () -> Float,
    rowWidthPx: Float,
    fullSwipeArmed: Boolean,
    onActionClick: (SwipeRowAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val density = LocalDensity.current
    val ballSizeDp = CouiSwipeRevealDefaults.fusedActionSize
    val ballSizePx = with(density) { ballSizeDp.toPx() }
    val gapPx = with(density) { CouiSwipeRevealDefaults.menuMinimumGap.toPx() }
    val edgePaddingPx = with(density) { SwipeRowEdgePadding.toPx() }
    val followingDistancePx = with(density) { CouiSwipeRevealDefaults.menuFollowingDistance.toPx() }
    val blendRangePx = with(density) { CouiSwipeRevealDefaults.metaballBlendRange.toPx() }
    val cardCornerPx = with(density) { SwipeCardCornerRadius.toPx() }
    val slotStridePx = ballSizePx + gapPx
    val fullSwipeIndex = if (isTrailing) actions.lastIndex else 0

    // One independent RuntimeShader renderer per ball prevents HWUI uniform clobbering on multi-action rows.
    val renderers = remember(actions.size) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            List(actions.size) { runCatching { CouiMetaballRenderer() }.getOrNull() }
        } else {
            List(actions.size) { null }
        }
    }

    // Track per-ball COUI metaball following translation (negative while attached, spring-rebounds to 0).
    val followTranslations = actions.indices.map { index ->
        val rank = if (isTrailing) actions.lastIndex - index else index
        val slotStartPx = rank * slotStridePx
        rememberCouiMetaballFollowingTranslation(
            distancePx = {
                val dragPx = if (isTrailing) (-offsetXProvider()).coerceAtLeast(0f) else offsetXProvider().coerceAtLeast(0f)
                (dragPx - slotStartPx).coerceAtLeast(0f)
            },
            subjectSizePx = ballSizePx,
            followingDistancePx = followingDistancePx,
            reboundSpec = CouiSwipeRevealDefaults.menuReboundSpec,
        )
    }

    val fullSwipeTargetScale by animateFloatAsState(
        targetValue = if (fullSwipeArmed) 1.18f else 1f,
        animationSpec = CouiSwipeRevealDefaults.menuReboundSpec,
        label = "swipeFullTargetScale",
    )
    val fullSwipeCenterBlend by animateFloatAsState(
        targetValue = if (fullSwipeArmed) 1f else 0f,
        animationSpec = CouiSwipeRevealDefaults.menuReboundSpec,
        label = "swipeFullCenterBlend",
    )
    val fullSwipeOtherAlpha by animateFloatAsState(
        targetValue = if (fullSwipeArmed) 0f else 1f,
        animationSpec = CouiSwipeRevealDefaults.itemSettleSpec,
        label = "swipeFullOtherAlpha",
    )

    val ballFillAlpha = if (colors.isDark) 0.28f else 0.16f
    val hitSizeDp = 44.dp
    val hitHalfPx = with(density) { (hitSizeDp / 2).toPx() }

    Box(modifier = modifier) {
        // Layer 1: Liquid metaball body layer (card edge <-> action balls)
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val offsetX = offsetXProvider()
            val dragPx = if (isTrailing) (-offsetX).coerceAtLeast(0f) else offsetX.coerceAtLeast(0f)
            if (dragPx <= 0.5f) return@Canvas

            // CouiMetaballRenderer multiplies cornerRadius by 1.5f internally for G2 Bezier reach,
            // so nominal cornerRadius must stay <= halfSize / 1.5f to avoid diamond corner overflow.
            val safeCardCornerPx = minOf(cardCornerPx, (h / 2f) / 1.5f)
            val cardBody = CouiMetaballBody(
                center = Offset(w / 2f + offsetX, h / 2f),
                size = Size(w, h),
                cornerRadius = safeCardCornerPx,
            )

            actions.forEachIndexed { index, action ->
                val rank = if (isTrailing) actions.lastIndex - index else index
                val slotStartPx = rank * slotStridePx
                val slotRevealPx = (dragPx - slotStartPx).coerceAtLeast(0f)
                val isTarget = index == fullSwipeIndex
                val emphasisAlpha = if (isTarget) 1f else fullSwipeOtherAlpha
                val revealFraction = (slotRevealPx / slotStridePx).coerceIn(0f, 1f)
                val actionAlpha = (revealFraction * 1.45f).coerceIn(0f, 1f) * emphasisAlpha
                if (actionAlpha <= 0.01f) return@forEachIndexed

                val followTx = followTranslations[index].value
                val baseCenterX = if (isTrailing) {
                    w - edgePaddingPx - rank * slotStridePx - ballSizePx / 2f
                } else {
                    edgePaddingPx + rank * slotStridePx + ballSizePx / 2f
                }
                val normalCenterX = baseCenterX + if (isTrailing) followTx else -followTx
                val armedCenterX = if (isTrailing) w - dragPx * 0.5f else dragPx * 0.5f
                val centerX = if (isTarget) {
                    normalCenterX + (armedCenterX - normalCenterX) * fullSwipeCenterBlend
                } else {
                    normalCenterX
                }
                val scale = (0.76f + 0.24f * revealFraction) * if (isTarget) fullSwipeTargetScale else 1f
                val diameter = (ballSizePx * scale).coerceAtLeast(1f)
                val bodyColor = action.backgroundColor.copy(alpha = ballFillAlpha)
                val renderer = renderers[index]

                if (renderer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val fusionEnabled = !fullSwipeArmed && slotRevealPx < ballSizePx + followingDistancePx * 2.8f
                    renderer.draw(
                        scope = this,
                        first = cardBody,
                        second = CouiMetaballBody(
                            center = Offset(centerX, h / 2f),
                            size = Size(diameter, diameter),
                            cornerRadius = (diameter / 2f) / 1.5f,
                        ),
                        color = bodyColor,
                        blendRangePx = blendRangePx,
                        fusionEnabled = fusionEnabled,
                        secondAlpha = actionAlpha,
                    )
                } else {
                    drawCircle(
                        color = bodyColor.copy(alpha = bodyColor.alpha * actionAlpha),
                        radius = diameter / 2f,
                        center = Offset(centerX, h / 2f),
                    )
                }
            }
        }

        // Layer 2: Interactive icon glyphs synced to each metaball's center with COUI progressive blur reveal
        actions.forEachIndexed { index, action ->
            val rank = if (isTrailing) actions.lastIndex - index else index
            val slotStartPx = rank * slotStridePx
            val isTarget = index == fullSwipeIndex
            val followState = followTranslations[index]
            val interactionSource = remember(action.label) { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        val offsetX = offsetXProvider()
                        val dragPx = if (isTrailing) (-offsetX).coerceAtLeast(0f) else offsetX.coerceAtLeast(0f)
                        val baseCenterX = if (isTrailing) {
                            rowWidthPx - edgePaddingPx - rank * slotStridePx - ballSizePx / 2f
                        } else {
                            edgePaddingPx + rank * slotStridePx + ballSizePx / 2f
                        }
                        val normalCenterX = baseCenterX + if (isTrailing) followState.value else -followState.value
                        val armedCenterX = if (isTrailing) rowWidthPx - dragPx * 0.5f else dragPx * 0.5f
                        val centerX = if (isTarget) {
                            normalCenterX + (armedCenterX - normalCenterX) * fullSwipeCenterBlend
                        } else {
                            normalCenterX
                        }
                        IntOffset((centerX - hitHalfPx).roundToInt(), 0)
                    }
                    .size(hitSizeDp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = action.label,
                        onClick = { onActionClick(action) },
                    )
                    .semantics { contentDescription = action.label }
                    .graphicsLayer {
                        val offsetX = offsetXProvider()
                        val dragPx = if (isTrailing) (-offsetX).coerceAtLeast(0f) else offsetX.coerceAtLeast(0f)
                        val slotRevealPx = (dragPx - slotStartPx).coerceAtLeast(0f)
                        val revealFraction = (slotRevealPx / slotStridePx).coerceIn(0f, 1f)
                        val iconProgress = (
                            (revealFraction - CouiSwipeRevealDefaults.fusedRevealStart) /
                                (1f - CouiSwipeRevealDefaults.fusedRevealStart)
                            ).coerceIn(0f, 1f)
                        val emphasisAlpha = if (isTarget) 1f else fullSwipeOtherAlpha
                        val finalAlpha = iconProgress * emphasisAlpha
                        val finalScale = (0.72f + 0.28f * iconProgress) * if (isTarget) fullSwipeTargetScale else 1f
                        alpha = finalAlpha
                        scaleX = finalScale
                        scaleY = finalScale
                        val blurPx = (1f - iconProgress) * CouiSwipeRevealDefaults.fusedRevealMaxBlurPx
                        renderEffect = if (blurPx > 0.5f && finalAlpha > 0.01f) {
                            AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                                .asComposeRenderEffect()
                        } else {
                            null
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                KettuIconView(icon = action.icon, size = 19.dp, tint = action.backgroundColor)
            }
        }
    }
}
