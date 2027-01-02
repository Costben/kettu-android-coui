package sh.kettu.android.ui.main

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.drawCouiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.effect.CouiFloatingMaterial
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiFloatingShadow
import com.itos.coui.effect.CouiFloatingSurface
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.couiFloatingSurface
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.motion.CouiPressMotion
import com.itos.coui.motion.CouiTouchMotion
import com.itos.coui.motion.couiPressMotion
import com.itos.coui.motion.couiTouchMotion
import com.itos.coui.motion.rememberCouiPressMotion
import com.itos.coui.motion.rememberCouiTouchMotion
import com.itos.coui.navigation.CouiNavigationBarDefaults
import com.itos.coui.navigation.CouiNavigationItem
import com.itos.coui.navigation.NavigationBar
import com.itos.coui.shape.CouiShape
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppSection
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.NeedItem
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.toTabImageVector
import sh.kettu.android.ui.common.BarSpec
import sh.kettu.android.ui.common.KettuGlassStyle
import sh.kettu.android.ui.common.LocalCouiContentBackdrop
import sh.kettu.android.ui.common.LocalKettuHazeState
import sh.kettu.android.ui.common.Motion
import sh.kettu.android.ui.common.bottomSafeInsetPadding
import sh.kettu.android.ui.common.collectSliceAsState
import sh.kettu.android.ui.common.kettuGlass
import sh.kettu.android.ui.common.kettuShadow
import sh.kettu.android.ui.common.rememberClosedBottomSafeClearanceDp
import sh.kettu.android.ui.common.rememberKettuHaptics
import sh.kettu.android.ui.overview.OverviewBottomAccessory
import sh.kettu.android.ui.requests.FloatingRequestBar
import sh.kettu.android.ui.requests.rememberGlobalWaitingEntries
import sh.kettu.kit.model.InboxTabDot

internal val AppSection.icon: KettuIcon
    get() = when (this) {
        AppSection.Home -> KettuIcon.Home
        AppSection.Overview -> KettuIcon.Overview
        AppSection.Library -> KettuIcon.Library
        AppSection.Computers -> KettuIcon.Laptop
    }

internal val AppSection.label: String
    get() = KettuStrings.t(
        when (this) {
            AppSection.Home -> "Home"
            AppSection.Overview -> "Overview"
            AppSection.Library -> "Library"
            AppSection.Computers -> "Computers"
        },
    )

/**
 * Indicator dot for the Overview/Inbox tab (matching iOS `RootTabs`):
 * - [InboxTabDot.WAITING] (orange) when an unmuted hand-off waits in Inbox,
 * - [InboxTabDot.UNREAD] (blue) when an unmuted visible message is unread,
 * - [InboxTabDot.NONE] otherwise. Library and Computers never show a dot.
 */
@Composable
internal fun rememberOverviewTabDot(app: AppModel): InboxTabDot {
    val inboxState by app.agentInbox.state.collectAsState()
    return remember(inboxState) { app.agentInbox.tabDot(inboxState) }
}

/** Tabs carrying an active dot (only [AppSection.Overview], matching iOS). */
@Composable
internal fun rememberWaitingTabs(app: AppModel): Set<AppSection> {
    val dot = rememberOverviewTabDot(app)
    return remember(dot) {
        if (dot != InboxTabDot.NONE) setOf(AppSection.Overview) else emptySet()
    }
}

/** Whether the tabs stand at the bottom of this page. Beside a list they stand in it. */
internal val LocalTabBarShown = staticCompositionLocalOf { false }

/** Whether this window is narrow enough for the tabs to stand at its bottom, for what lies over all pages. */
@Composable
internal fun rememberTabsAtBottom(): Boolean {
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    return resolveTabletLayoutMode(width) == TabletLayoutMode.Compact
}

/** How much of the bottom of a tab's page the bars over it take. */
@Composable
internal fun rememberBottomBarRoom(app: AppModel, tabsShown: Boolean = LocalTabBarShown.current): Dp {
    val section by app.state.collectSliceAsState { it.section }
    val request by app.requests.state.collectSliceAsState { it.barHeightDp }
    val overviewAccessory by app.overviewStore.state.collectSliceAsState { it.accessoryHeightDp }
    val safe = rememberClosedBottomSafeClearanceDp(minBottomWhenNoNavBar = 10.dp)
    val tabs = if (tabsShown) BarSpec.TabBarHeight + 2.dp else 0.dp
    val accessory = if (section == AppSection.Overview) overviewAccessory.dp else request.dp
    return safe + tabs + accessory
}

/**
 * Whether the bar at the bottom is collapsed: driven by real single-finger vertical drags on the
 * tab content (so empty tabs can collapse/expand and fling inertia or overscroll bounce never
 * accidentally re-expands it). Switching tabs or tapping the collapsed icon resets it open.
 */
@Stable
internal class BarScroll {
    var small by mutableStateOf(false)
        private set

    fun open() {
        small = false
    }

    fun collapse() {
        small = true
    }
}

@Composable
internal fun rememberBarScroll(section: AppSection): BarScroll {
    val scroll = remember { BarScroll() }
    LaunchedEffect(section) { scroll.open() }
    return scroll
}

/**
 * Observes single-finger vertical drags in [PointerEventPass.Initial] without consuming events,
 * so scrolling, swipe-reveal rows, pull-to-refresh, and taps stay completely unaffected while
 * inertia, overscroll bounce-back, multi-touch gestures, and horizontal swipes are ignored.
 */
@Composable
internal fun Modifier.observeBarScrollDrag(barScroll: BarScroll): Modifier {
    val thresholdPx = with(LocalDensity.current) { 24.dp.toPx() }
    return pointerInput(barScroll, thresholdPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val activeId = down.id
            var lastPos = down.position
            var accumX = 0f
            var accumY = 0f
            var horizontalLocked = false

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break
                if (pressed.size > 1) {
                    // Exclude multi-touch gestures until every finger lifts.
                    while (true) {
                        val rest = awaitPointerEvent(PointerEventPass.Initial)
                        if (rest.changes.none { it.pressed }) break
                    }
                    break
                }
                val change = event.changes.firstOrNull { it.id == activeId } ?: break
                if (!change.pressed) break

                val dx = change.position.x - lastPos.x
                val dy = change.position.y - lastPos.y
                lastPos = change.position

                if (horizontalLocked) continue

                // Only reset on a real vertical reversal (never on 1px vertical jitter during a horizontal swipe).
                if (dy != 0f && accumY * dy < 0f && abs(accumY) > abs(accumX)) {
                    accumX = dx
                    accumY = dy
                } else {
                    accumX += dx
                    accumY += dy
                }

                val absX = abs(accumX)
                val absY = abs(accumY)
                if (absX >= thresholdPx && absX > absY * 1.2f) {
                    horizontalLocked = true
                    continue
                }
                if (absY >= thresholdPx && absY > absX * 1.35f) {
                    if (accumY < 0f) {
                        barScroll.collapse()
                    } else {
                        barScroll.open()
                    }
                    accumX = 0f
                    accumY = 0f
                }
            }
        }
    }
}

/** Separation between the expanded navigation capsule and the independent New Session button. */
private val DockFabGap = 18.dp

/** Progressive blur that fades in from the content above the dock to full strength behind it. */
private val BottomBarProgressiveBlur = HazeProgressive.verticalGradient(
    startIntensity = 0f,
    endIntensity = 1f,
    preferPerformance = true,
)

/**
 * The tabs as COUI-Kit 17.0.2's [NavigationBar] on API 34+ (falling back to [kettuGlass] on older
 * versions), paired visually with an independently rendered New session button (18dp apart so the
 * two surfaces never blob-merge) and [FloatingRequestBar] above them (shown only when requests or
 * posted items exist). When scrolled down, the tabs collapse into a round current-tab icon on the
 * left and the New session button on the right, with an empty pass-through gap between them unless
 * [FloatingRequestBar] has activity to show.
 */
@Composable
internal fun RootTabs(
    app: AppModel,
    section: AppSection,
    scroll: BarScroll,
    ground: Color,
    onSelect: (AppSection) -> Unit,
    onNewSession: () -> Unit,
    onOpenOverview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val dark = colors.isDark
    val density = LocalDensity.current
    val contour = LocalCouiContourGlowEnabled.current
    val langVersion = LocalLanguageVersion.current
    val showTabBarLabels by app.state.collectSliceAsState { it.showTabBarLabels }
    val requestBarHeightDp by app.requests.state.collectSliceAsState { it.barHeightDp }
    val overviewAccessoryHeightDp by app.overviewStore.state.collectSliceAsState { it.accessoryHeightDp }
    val activeAccessoryHeightDp = if (section == AppSection.Overview) overviewAccessoryHeightDp else requestBarHeightDp
    val overviewDot = rememberOverviewTabDot(app)
    val waiting = remember(overviewDot) { if (overviewDot != InboxTabDot.NONE) setOf(AppSection.Overview) else emptySet() }
    val dotTint = if (overviewDot == InboxTabDot.UNREAD) colors.control else colors.attDot
    val small by animateFloatAsState(if (scroll.small) 1f else 0f, Motion.snappy(0.3f), label = "small bar")
    val inline by remember { derivedStateOf { small > 0.5f } }
    val showExpandedNav by remember { derivedStateOf { small < 0.5f } }
    val showSmallTab by remember { derivedStateOf { small > 0.25f } }
    val bottomSafe = rememberClosedBottomSafeClearanceDp(minBottomWhenNoNavBar = 10.dp)
    val expandedScrimHeight = bottomSafe + 2.dp + BarSpec.TabBarHeight + activeAccessoryHeightDp.dp + BarSpec.BottomFade
    val collapsedScrimHeight = bottomSafe + 2.dp + (BarSpec.TabBarHeight + BarSpec.SmallBar) / 2 + 24.dp
    val scrimHeight = expandedScrimHeight + (collapsedScrimHeight - expandedScrimHeight) * small
    val bottomSolidHeight = bottomSafe + 6.dp
    val scrimHazeState = LocalKettuHazeState.current
    val scrimHazeStyle = remember(ground) {
        HazeStyle(
            backgroundColor = ground,
            tints = emptyList(),
            blurRadius = 18.dp,
            noiseFactor = 0f,
            fallbackTint = dev.chrisbanes.haze.HazeTint(Color.Transparent),
        )
    }

    val navBlurPx = with(density) { 18.dp.toPx() }
    val contentBackdrop = LocalCouiContentBackdrop.current
    val useCouiGlass = Build.VERSION.SDK_INT >= 34 && contentBackdrop != null
    // Record a dedicated dockBackdrop containing live content + the bottom progressive blur scrim,
    // so NavigationBar's BlendMode.Src shadow/caustic halo never cuts out or clips the scrim blur.
    val dockBackdrop = if (useCouiGlass) rememberCouiBackdrop() else null
    val backdrop = if (useCouiGlass) dockBackdrop else null

    val rawMaterial = CouiNavigationBarDefaults.material(dark = dark)
    val baseMaterial = remember(rawMaterial, dark, navBlurPx) {
        if (dark) {
            rawMaterial.copy(
                firstColor = Color(0x993A3A40),
                firstBlendMode = android.graphics.BlendMode.SRC_OVER,
                secondColor = Color(0x24FFFFFF),
                secondBlendMode = android.graphics.BlendMode.OVERLAY,
                blurRadius = navBlurPx,
                edgeAlpha = 0.30f,
                innerGlowAlpha = 0.05f,
            )
        } else {
            rawMaterial.copy(blurRadius = navBlurPx)
        }
    }
    // Use neutral soft white light tint so neither the dock nor the action FAB projects a blue glow spot.
    val neutralLightColor = Color.White.copy(alpha = if (dark) 0.16f else 0.36f)
    val rightStyle = CouiNavigationBarDefaults.coloredActionStyle(dark = dark)
    val softButtonShadow = remember(density, dark, contour) {
        softFloatingButtonShadow(dark = dark, density = density.density, contour = contour)
    }

    // Hoist independent renderers above collapse branches so scrolling never recreates AGSL shaders
    // and the "+" button never shares a floating-pair surface (no blob merging).
    val navRenderer = if (Build.VERSION.SDK_INT >= 34 && backdrop != null) {
        remember(backdrop) { runCatching { CouiFloatingRenderer() }.getOrNull() }
    } else {
        null
    }
    val smallTabRenderer = if (Build.VERSION.SDK_INT >= 34 && backdrop != null) {
        remember(backdrop) { runCatching { CouiFloatingRenderer.standalone() }.getOrNull() }
    } else {
        null
    }
    val fabRenderer = if (Build.VERSION.SDK_INT >= 34 && backdrop != null) {
        remember(backdrop) { runCatching { CouiFloatingRenderer.standalone() }.getOrNull() }
    } else {
        null
    }
    val useCouiFab = useCouiGlass && fabRenderer != null

    val navItems = remember(langVersion) {
        AppSection.entries.map { tab ->
            CouiNavigationItem(
                title = tab.label,
                icon = tab.icon.toTabImageVector(selected = false),
                selectedIcon = tab.icon.toTabImageVector(selected = true),
            )
        }
    }
    val selectedIndex = AppSection.entries.indexOf(section).coerceAtLeast(0)

    val smallTabMotion = rememberCouiTouchMotion(true)
    val smallTabPress = rememberCouiPressMotion()
    val fabMotion = rememberCouiTouchMotion(true)
    val fabPress = rememberCouiPressMotion()

    val selectedTint = if (useCouiGlass) {
        (if (dark) Color.White else Color.Black).copy(alpha = 230f / 255f)
    } else {
        colors.ink
    }
    val unselectedTint = if (useCouiGlass) {
        (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 138f / 255f else 128f / 255f)
    } else {
        colors.ink2
    }

    Box(modifier.fillMaxWidth(), Alignment.BottomCenter) {
        // Bottom progressive scrim: on API 34+ composite live contentBackdrop + smooth progressive blur
        // + ground veil inside dockBackdrop (extended 36dp above the scrim so NavigationBar's outer
        // shadow/caustic patch always stays inside dockBackdrop and never cuts out the blur).
        val effectiveScrimHeight = scrimHeight + 12.dp
        val backdropCaptureHeight = effectiveScrimHeight + 36.dp
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (Build.VERSION.SDK_INT >= 34 && dockBackdrop != null) backdropCaptureHeight else effectiveScrimHeight)
                .then(if (Build.VERSION.SDK_INT >= 34 && dockBackdrop != null) Modifier.couiBackdrop(dockBackdrop) else Modifier),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (Build.VERSION.SDK_INT >= 34 && contentBackdrop != null) {
                Spacer(
                    Modifier
                        .matchParentSize()
                        .drawCouiBackdrop(
                            backdrop = contentBackdrop,
                            shape = { RectangleShape },
                            effects = {},
                        ),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(effectiveScrimHeight),
            ) {
                if (Build.VERSION.SDK_INT >= 34 && contentBackdrop != null) {
                    Spacer(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.22f to Color.Black.copy(alpha = 0.14f),
                                        0.48f to Color.Black.copy(alpha = 0.54f),
                                        0.76f to Color.Black.copy(alpha = 0.90f),
                                        1f to Color.Black,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            .drawCouiBackdrop(
                                backdrop = contentBackdrop,
                                shape = { RectangleShape },
                                effects = { blur(navBlurPx) },
                            ),
                    )
                } else if (scrimHazeState != null) {
                    Spacer(
                        Modifier
                            .matchParentSize()
                            .hazeEffect(state = scrimHazeState, style = scrimHazeStyle) {
                                inputScale = HazeInputScale.Auto
                                progressive = BottomBarProgressiveBlur
                            },
                    )
                }
                Spacer(
                    Modifier
                        .matchParentSize()
                        .drawBehind {
                            val solidStart = (1f - with(density) { bottomSolidHeight.toPx() } / size.height)
                                .coerceIn(0.62f, 0.94f)
                            drawRect(
                                Brush.verticalGradient(
                                    0f to ground.copy(alpha = 0f),
                                    solidStart * 0.28f to ground.copy(alpha = 0.08f),
                                    solidStart * 0.50f to ground.copy(alpha = 0.26f),
                                    solidStart * 0.70f to ground.copy(alpha = 0.56f),
                                    solidStart * 0.86f to ground.copy(alpha = 0.84f),
                                    solidStart to ground.copy(alpha = 0.98f),
                                    1f to ground,
                                ),
                            )
                        },
                )
            }
        }
        CompositionLocalProvider(LocalCouiContentBackdrop provides (dockBackdrop ?: contentBackdrop)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .bottomSafeInsetPadding(minBottomWhenNoNavBar = 10.dp)
                    .padding(bottom = 2.dp),
            ) {
                DockRowLayout(
                small = { small },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(BarSpec.TabBarHeight),
                expandedNav = {
                    if (showExpandedNav) {
                        val navAlpha = (1f - small * 2.2f).coerceIn(0f, 1f)
                        val navScaleX = lerp(1f, 0.72f, (small * 2f).coerceIn(0f, 1f))
                        val navScaleY = lerp(1f, 0.78f, (small * 2f).coerceIn(0f, 1f))
                        val isCollapsing = small > 0.001f
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isCollapsing) {
                                        Modifier.graphicsLayer {
                                            alpha = navAlpha
                                            scaleX = navScaleX
                                            scaleY = navScaleY
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                            clip = false
                                            outsets = LayerOutsets(56.dp)
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            if (Build.VERSION.SDK_INT >= 34 && backdrop != null && navRenderer != null) {
                                // Official 17.0.2 NavigationBar reserves tappableElement insets + 16dp outer padding on
                                // top/sides + (16dp + 8dp when tappableElement.bottom == 0) bottom, AND its internal
                                // BoxWithConstraints always computes menuWidth = maxWidth - 136dp (68dp reserved per
                                // side even when leftAction/rightAction == null) around its 56dp capsule.
                                val tappableInsets = WindowInsets.tappableElement.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                                )
                                val extraBottom = if (WindowInsets.tappableElement.getBottom(density) > 0) 0.dp else 8.dp
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .consumeWindowInsets(tappableInsets),
                                ) {
                                    NavigationBar(
                                        modifier = Modifier.layout { measurable, constraints ->
                                            val outerPadX = 16.dp.roundToPx()
                                            val reservedActionSlotX = 68.dp.roundToPx()
                                            val padX = outerPadX + reservedActionSlotX
                                            val padTop = 16.dp.roundToPx()
                                            val padBottom = (16.dp + extraBottom).roundToPx()
                                            val placeable = measurable.measure(
                                                Constraints.fixed(
                                                    width = constraints.maxWidth + padX * 2,
                                                    height = constraints.maxHeight + padTop + padBottom,
                                                ),
                                            )
                                            layout(constraints.maxWidth, constraints.maxHeight) {
                                                placeable.place(-padX, -padTop)
                                            }
                                        },
                                        backdrop = backdrop,
                                        renderer = navRenderer,
                                        items = navItems,
                                        selectedIndex = selectedIndex,
                                        leftAction = null,
                                        rightAction = null,
                                        dark = dark,
                                        material = baseMaterial,
                                        lightColor = neutralLightColor,
                                        themeTint = Color.Transparent,
                                        selectedColor = selectedTint,
                                        unselectedColor = unselectedTint,
                                        hapticFeedbackEnabled = true,
                                        showSelectionIndicator = false,
                                        pagerState = null,
                                        showLabels = showTabBarLabels,
                                        onSelection = { idx ->
                                            AppSection.entries.getOrNull(idx)?.let(onSelect)
                                        },
                                    )
                                }
                                NavigationBadgeOverlay(
                                    waiting = waiting,
                                    showLabels = showTabBarLabels,
                                    dark = dark,
                                    dotColor = dotTint,
                                )
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .kettuGlass(
                                            shape = CircleShape,
                                            style = KettuGlassStyle.Surface,
                                            shadowElevation = 10.dp,
                                        ),
                                ) {
                                    TabsContent(
                                        app = app,
                                        section = section,
                                        showLabels = showTabBarLabels,
                                        selectedTint = selectedTint,
                                        unselectedTint = unselectedTint,
                                        onSelect = onSelect,
                                    )
                                }
                            }
                        }
                    }
                },
                smallTab = {
                    if (showSmallTab) {
                        val t = ((small - 0.25f) / 0.45f).coerceIn(0f, 1f)
                        IndependentCouiFloatingNode(
                            modifier = Modifier.fillMaxSize(),
                            motion = smallTabMotion,
                            press = smallTabPress,
                            backdrop = backdrop,
                            renderer = smallTabRenderer,
                            contourGlowEnabled = contour,
                            shape = CouiShape(BarSpec.SmallBar / 2, 2f),
                            material = baseMaterial,
                            shadow = softButtonShadow,
                            alpha = t,
                            baseScale = lerp(0.84f, 1f, t),
                            fallbackSurfaceModifier = Modifier.kettuGlass(
                                shape = CircleShape,
                                style = KettuGlassStyle.Surface,
                                shadowElevation = 10.dp,
                            ),
                        ) {
                            SmallTabContent(app, section, selectedTint, scroll::open)
                        }
                    }
                },
                new = {
                    IndependentCouiFloatingNode(
                        modifier = Modifier.fillMaxSize(),
                        motion = fabMotion,
                        press = fabPress,
                        backdrop = backdrop,
                        renderer = fabRenderer,
                        contourGlowEnabled = contour,
                        shape = rightStyle.shape,
                        material = rightStyle.material,
                        shadow = softButtonShadow,
                        fallbackSurfaceModifier = Modifier
                            .kettuShadow(elevation = 8.dp, shape = CircleShape)
                            .background(colors.control, CircleShape),
                    ) {
                        NewSessionContent(
                            tint = if (useCouiFab) rightStyle.contentColor else Color.White,
                            onClick = onNewSession,
                        )
                    }
                },
            )

                RequestBarPlacementLayout(
                    small = { small },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    if (section == AppSection.Overview) {
                        OverviewBottomAccessory(app = app, inline = inline)
                    } else {
                        FloatingRequestBar(app = app, visible = true, onOpenOverview = onOpenOverview, inline = inline)
                    }
                }
            }
        }
    }
}

/** Non-interactive waiting dots overlaid on [NavigationBar]'s equal-width tab cells. */
@Composable
private fun NavigationBadgeOverlay(
    waiting: Set<AppSection>,
    showLabels: Boolean,
    dark: Boolean,
    dotColor: Color,
) {
    if (waiting.isEmpty()) return
    val ringColor = if (dark) Color(0xFF28282C) else Color(0xFFF4F4F6)
    val dotOffsetY = if (showLabels) (-13).dp else (-8).dp
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = BarSpec.TabBarInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppSection.entries.forEach { tab ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                if (tab in waiting) {
                    Box(
                        modifier = Modifier
                            .offset(x = 11.dp, y = dotOffsetY)
                            .size(BarSpec.TabDot + 2.dp)
                            .background(ringColor, CircleShape)
                            .padding(1.5.dp)
                            .background(dotColor, CircleShape),
                    )
                }
            }
        }
    }
}

/**
 * Positions the fixed-width expanded [NavigationBar] (fading leftward on collapse), the left round
 * collapsed tab icon, and the independently rendered New session button (18dp apart when expanded).
 */
@Composable
private fun DockRowLayout(
    small: () -> Float,
    modifier: Modifier,
    expandedNav: @Composable () -> Unit,
    smallTab: @Composable () -> Unit,
    new: @Composable () -> Unit,
) {
    Layout(
        contents = listOf({ Box { expandedNav() } }, { Box { smallTab() } }, { Box { new() } }),
        modifier = modifier,
    ) { (navMeasurables, smallMeasurables, rightMeasurables), limits ->
        val t = small()
        val full = BarSpec.TabBarHeight.roundToPx()
        val button = lerp(full, BarSpec.SmallBar.roundToPx(), t)
        val most = BarSpec.TabBarMaxWidth.roundToPx()
        val wide = (limits.maxWidth - 2 * BarSpec.TabBarSide.roundToPx()).coerceAtMost(most)
        val narrow = (limits.maxWidth - 2 * BarSpec.SmallBarSide.roundToPx()).coerceAtMost(most)
        val width = lerp(wide, narrow, t)
        val start = (limits.maxWidth - width) / 2
        // Keep the expanded NavigationBar at its full intrinsic width so tabs never crush while fading out.
        val expandedTabsWidth = (wide - full - DockFabGap.roundToPx()).coerceAtLeast(0)

        val nav = navMeasurables.map { it.measure(Constraints.fixed(expandedTabsWidth, full)) }
        val collapsed = smallMeasurables.map { it.measure(Constraints.fixed(button, button)) }
        val add = rightMeasurables.map { it.measure(Constraints.fixed(button, button)) }
        layout(limits.maxWidth, full) {
            val top = (full - button) / 2
            nav.forEach { it.place(start, 0) }
            collapsed.forEach { it.place(start, top) }
            add.forEach { it.place(start + width - button, top) }
        }
    }
}

/** Positions [FloatingRequestBar] above the dock when open, or between the small buttons when scrolled. */
@Composable
private fun RequestBarPlacementLayout(
    small: () -> Float,
    modifier: Modifier,
    requests: @Composable () -> Unit,
) {
    Layout(content = requests, modifier = modifier) { measurables, limits ->
        val t = small()
        val full = BarSpec.TabBarHeight.roundToPx()
        val button = lerp(full, BarSpec.SmallBar.roundToPx(), t)
        val most = BarSpec.TabBarMaxWidth.roundToPx()
        val wide = (limits.maxWidth - 2 * BarSpec.TabBarSide.roundToPx()).coerceAtMost(most)
        val narrow = (limits.maxWidth - 2 * BarSpec.SmallBarSide.roundToPx()).coerceAtMost(most)
        val beside = button + BarSpec.SmallBarGap.roundToPx()
        val requestWidth = lerp(wide, narrow - 2 * beside, t).coerceAtLeast(0)

        val request = measurables.map { it.measure(Constraints(minWidth = requestWidth, maxWidth = requestWidth)) }
        val requestHeight = request.maxOfOrNull { it.height } ?: 0
        val height = requestHeight + full
        layout(limits.maxWidth, height) {
            val capsule = requestHeight - 8.dp.roundToPx()
            val row = requestHeight + (full - capsule) / 2
            request.forEach { it.place((limits.maxWidth - requestWidth) / 2, lerp(0, row, t)) }
        }
    }
}

/** The open tab alone, in the small bar. */
@Composable
private fun SmallTabContent(app: AppModel, section: AppSection, tint: Color, onOpen: () -> Unit) {
    val waiting = rememberWaitingTabs(app)
    val press = remember { MutableInteractionSource() }
    val label = section.label
    val hint = KettuStrings.t("Show the tabs")
    Box(
        Modifier
            .fillMaxSize()
            .clickable(press, null, onClickLabel = hint, role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) { MarkedIcon(section.icon, section in waiting, selected = true, tint = tint) }
}

@Composable
private fun TabsContent(
    app: AppModel,
    section: AppSection,
    showLabels: Boolean,
    selectedTint: Color,
    unselectedTint: Color,
    onSelect: (AppSection) -> Unit,
) {
    val waiting = rememberWaitingTabs(app)
    val haptics = rememberKettuHaptics()
    Row(
        Modifier
            .fillMaxSize()
            .padding(BarSpec.TabBarInset),
    ) {
        AppSection.entries.forEach { tab ->
            val label = tab.label
            val marked = tab in waiting
            val isSelected = tab == section
            val words = KettuStrings.t("Something needs you")
            val source = remember(tab) { MutableInteractionSource() }
            val tint by animateColorAsState(
                targetValue = if (isSelected) selectedTint else unselectedTint,
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                label = "rootTabTint",
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(source, null, role = Role.Tab) {
                        if (!isSelected) haptics.segmentTick()
                        onSelect(tab)
                    }
                    .semantics {
                        contentDescription = label
                        selected = isSelected
                        if (marked) stateDescription = words
                    },
                Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    MarkedIcon(
                        icon = tab.icon,
                        marked = marked,
                        size = if (showLabels) 20.dp else BarSpec.TabIcon,
                        selected = isSelected,
                        tint = tint,
                    )
                    if (showLabels) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = tint,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** An icon with the orange dot at its corner, cut out of the lines under it. */
@Composable
internal fun MarkedIcon(
    icon: KettuIcon,
    marked: Boolean,
    size: Dp = BarSpec.TabIcon,
    selected: Boolean = false,
    tint: Color = Palette.colors.ink,
) {
    val dot = Palette.colors.attDot
    Box(
        Modifier
            .size(width = size + 8.dp, height = size)
            .graphicsLayer { if (marked) compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (marked) {
                    val radius = BarSpec.TabDot.toPx() / 2
                    val center = Offset(this.size.width - 5.dp.toPx(), radius)
                    drawCircle(Color.Black, radius + BarSpec.TabDotCut.toPx(), center, blendMode = BlendMode.Clear)
                    drawCircle(dot, radius, center)
                }
            },
        Alignment.Center,
    ) {
        CouiIcon(
            modifier = Modifier.size(size),
            imageVector = remember(icon, selected) { icon.toTabImageVector(selected) },
            contentDescription = null,
            tint = tint,
        )
    }
}

@Composable
private fun NewSessionContent(tint: Color, onClick: () -> Unit) {
    val label = KettuStrings.t("New session")
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(press, null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) {
        CouiIcon(
            modifier = Modifier.size(BarSpec.TabIcon),
            imageVector = remember { KettuIcon.NewSession.toTabImageVector(false) },
            contentDescription = null,
            tint = tint,
        )
    }
}

/**
 * Independently rendered COUI-Kit floating glass node (never shares a `couiFloatingPair` surface,
 * so adjacent controls never blob-merge): places `couiFloatingSurface` on the unscaled outer box
 * (so shadows feather freely without any square `graphicsLayer` clipping on press) and records the
 * transformed foreground into `contentLayer`, matching COUI-Kit's official `NavigationBar` pipeline.
 */
@Composable
private fun IndependentCouiFloatingNode(
    modifier: Modifier,
    motion: CouiTouchMotion,
    press: CouiPressMotion,
    backdrop: CouiBackdrop?,
    renderer: CouiFloatingRenderer?,
    contourGlowEnabled: Boolean,
    shape: CouiShape,
    material: CouiFloatingMaterial,
    shadow: CouiFloatingShadow,
    alpha: Float = 1f,
    baseScale: Float = 1f,
    fallbackSurfaceModifier: Modifier,
    content: @Composable () -> Unit,
) {
    val useCouiSurface = Build.VERSION.SDK_INT >= 34 && backdrop != null && renderer != null
    if (useCouiSurface) {
        val contentLayer = rememberGraphicsLayer()
        var nodeSize by remember { mutableStateOf(IntSize.Zero) }
        Box(
            modifier = modifier
                .onSizeChanged { nodeSize = it }
                .couiFloatingSurface(
                    backdrop = backdrop,
                    renderer = renderer,
                    material = material,
                    shadow = shadow,
                    shape = shape,
                    contentLayer = contentLayer,
                    contourGlowEnabled = contourGlowEnabled,
                    foregroundComposition = true,
                    surface = {
                        val tx = motion.translationX.value
                        val ty = motion.translationY.value
                        val sx = (motion.scaleX.value + press.scale.value - 1f) * baseScale
                        val sy = (motion.scaleY.value + press.scale.value - 1f) * baseScale
                        CouiFloatingSurface(
                            bounds = Rect(Offset(tx, ty), nodeSize.toSize()),
                            scaleX = sx,
                            scaleY = sy,
                            cornerWeight = shape.cornerWeight,
                            alpha = alpha,
                            visible = alpha > 0f && nodeSize.width > 0 && nodeSize.height > 0,
                        )
                    },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        this.alpha = alpha
                        translationX = motion.translationX.value
                        translationY = motion.translationY.value
                        scaleX = (motion.scaleX.value + press.scale.value - 1f) * baseScale
                        scaleY = (motion.scaleY.value + press.scale.value - 1f) * baseScale
                    }
                    .couiTouchMotion(motion, true)
                    .couiConsumeDragPastSlop()
                    .couiPressMotion(press, true)
                    .drawWithContent {
                        contentLayer.record { this@drawWithContent.drawContent() }
                    }
                    .clip(shape),
            ) {
                content()
            }
        }
    } else {
        Box(
            modifier = modifier
                .graphicsLayer {
                    this.alpha = alpha
                    translationX = motion.translationX.value
                    translationY = motion.translationY.value
                    scaleX = (motion.scaleX.value + press.scale.value - 1f) * baseScale
                    scaleY = (motion.scaleY.value + press.scale.value - 1f) * baseScale
                }
                .couiTouchMotion(motion, true)
                .couiConsumeDragPastSlop()
                .couiPressMotion(press, true)
                .then(fallbackSurfaceModifier)
                .clip(CircleShape),
        ) {
            content()
        }
    }
}

/** Soft neutral shadow with zero caustic tint so floating dock buttons never form dark rings or blue glow spots. */
private fun softFloatingButtonShadow(
    dark: Boolean,
    density: Float,
    contour: Boolean,
): CouiFloatingShadow {
    fun pixelOffset(dp: Float) = (dp * density).toInt().toFloat()
    fun pixelSize(dp: Float): Float {
        val px = dp * density
        return (if (px >= 0f) px + 0.5f else px - 0.5f).toInt().toFloat()
    }
    val projectionColor = when {
        contour && dark -> Color(0x28000000)
        contour -> Color(0x14000000)
        dark -> Color(0x36000000)
        else -> Color(0x16000000)
    }
    return CouiFloatingShadow(
        elevation = pixelSize(if (contour) 16f else 22f),
        color = projectionColor,
        lightY = pixelSize(-180f),
        lightZ = pixelSize(1200f),
        lightRadius = pixelSize(1400f),
        causticColor = Color.Transparent,
        layout = Rect(0f, 0f, 0f, pixelOffset(2.5f)),
        sdf = pixelOffset(6f),
        smoothCorner = true,
    )
}

/** Faithful replica of COUI-Kit's internal `couiTouchMotion(..., consumeDrag = true)` drag-slop ownership. */
@Composable
private fun Modifier.couiConsumeDragPastSlop(): Modifier {
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    return onGloballyPositioned { coords = it }.pointerInput(Unit) {
        awaitPointerEventScope {
            var active: PointerId? = null
            var dragOrigin = Offset.Zero
            var ownsDrag = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.isCouiTouchCancelledLocal()) {
                    active = null
                    ownsDrag = false
                    continue
                }
                val attached = coords?.takeIf { it.isAttached } ?: continue
                val newPointer = event.changes.firstOrNull { it.pressed && !it.previousPressed }
                val oldPointer = event.changes.firstOrNull { it.id == active }
                val pointer = newPointer ?: if (oldPointer?.pressed == false) {
                    event.changes.firstOrNull { it.pressed } ?: oldPointer
                } else {
                    oldPointer
                } ?: continue
                val windowPos = attached.localToWindow(pointer.position)
                if (active == null) {
                    dragOrigin = windowPos
                    ownsDrag = false
                } else if (pointer.id != active && oldPointer != null) {
                    dragOrigin += windowPos - attached.localToWindow(oldPointer.position)
                }
                if (pointer.pressed &&
                    (ownsDrag || (windowPos - dragOrigin).getDistance() > viewConfiguration.touchSlop)
                ) {
                    ownsDrag = true
                    event.changes.forEach { change ->
                        if (change.pressed && change.position != change.previousPosition) change.consume()
                    }
                }
                active = if (pointer.pressed) pointer.id else null
                if (!pointer.pressed) ownsDrag = false
            }
        }
    }
}

/** Faithful replica of COUI-Kit's internal `PointerEvent.isCouiTouchCancelled()`. */
private fun PointerEvent.isCouiTouchCancelledLocal(): Boolean =
    motionEvent == null && changes.any { it.previousPressed } && changes.all {
        !it.pressed && (!it.previousPressed ||
            (it.isConsumed && it.uptimeMillis == it.previousUptimeMillis &&
                it.position == it.previousPosition))
    }
