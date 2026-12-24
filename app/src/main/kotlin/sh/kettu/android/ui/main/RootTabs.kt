package sh.kettu.android.ui.main

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiFloatingShadow
import com.itos.coui.effect.CouiFloatingSurface
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.couiFabFeedback
import com.itos.coui.effect.couiFloatingPair
import com.itos.coui.effect.couiNavigationFeedback
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.motion.CouiPressMotion
import com.itos.coui.motion.CouiTouchMotion
import com.itos.coui.motion.couiPressMotion
import com.itos.coui.motion.couiTouchMotion
import com.itos.coui.motion.rememberCouiPressMotion
import com.itos.coui.motion.rememberCouiTouchMotion
import com.itos.coui.navigation.CouiNavigationBarDefaults
import com.itos.coui.shape.CouiCapsuleShape
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppSection
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.NeedItem
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.toTabImageVector
import sh.kettu.android.ui.common.BarSpec
import sh.kettu.android.ui.common.KettuGlassStyle
import sh.kettu.android.ui.common.LocalCouiContentBackdrop
import sh.kettu.android.ui.common.Motion
import sh.kettu.android.ui.common.bottomSafeInsetPadding
import sh.kettu.android.ui.common.collectSliceAsState
import sh.kettu.android.ui.common.kettuGlass
import sh.kettu.android.ui.common.kettuShadow
import sh.kettu.android.ui.common.rememberClosedBottomSafeClearanceDp
import sh.kettu.android.ui.common.rememberKettuHaptics
import sh.kettu.android.ui.requests.FloatingRequestBar
import sh.kettu.android.ui.requests.rememberGlobalWaitingEntries

internal val AppSection.icon: KettuIcon
    get() = when (this) {
        AppSection.Home -> KettuIcon.Home
        AppSection.Library -> KettuIcon.Library
        AppSection.Routines -> KettuIcon.Routines
        AppSection.Computers -> KettuIcon.Laptop
    }

internal val AppSection.label: String
    get() = KettuStrings.t(
        when (this) {
            AppSection.Home -> "Home"
            AppSection.Library -> "Library"
            AppSection.Routines -> "Routines"
            AppSection.Computers -> "Computers"
        },
    )

/** The tabs with something in them that waits for the user: tasks in Library, runs in Routines. */
@Composable
internal fun rememberWaitingTabs(app: AppModel): Set<AppSection> {
    val (entries, _) = rememberGlobalWaitingEntries(app)
    return remember(entries) {
        entries.mapNotNullTo(HashSet()) {
            when (it.needItem.kind) {
                is NeedItem.Kind.Task -> AppSection.Library
                is NeedItem.Kind.Run -> AppSection.Routines
                else -> null
            }
        }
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
    val request by app.requests.state.collectSliceAsState { it.barHeightDp }
    val safe = rememberClosedBottomSafeClearanceDp(minBottomWhenNoNavBar = 10.dp)
    val tabs = if (tabsShown) BarSpec.TabBarHeight + 2.dp else 0.dp
    return safe + tabs + request.dp
}

/**
 * Whether the bar at the bottom is small: scrolling down a page makes it so, scrolling up, the top
 * of the page and another tab bring it back.
 */
@Stable
internal class BarScroll(private val slack: Float) : NestedScrollConnection {
    var small by mutableStateOf(false)
        private set
    private var run = 0f

    fun open() {
        small = false
        run = 0f
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val moved = consumed.y
        if (moved != 0f) {
            run = if (run * moved < 0) moved else run + moved
            if (run < -slack) small = true
            if (run > slack) small = false
        }
        // Pulled past its top.
        if (available.y > 0f) open()
        return Offset.Zero
    }
}

@Composable
internal fun rememberBarScroll(section: AppSection): BarScroll {
    val slack = with(LocalDensity.current) { 16.dp.toPx() }
    val scroll = remember(slack) { BarScroll(slack) }
    LaunchedEffect(section) { scroll.open() }
    return scroll
}

/**
 * The tabs as a COUI-Kit floating glass pair on API 34+ (falling back to [kettuGlass] on older
 * versions), with New session as a paired circular action button and what waits for the user over
 * them. While [scroll] is small only the open tab's icon is left, which brings the tabs back, and
 * what waits stands beside it.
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
    val showTabBarLabels by app.state.collectSliceAsState { it.showTabBarLabels }
    val small by animateFloatAsState(if (scroll.small) 1f else 0f, Motion.snappy(0.3f), label = "small bar")
    val inline by remember { derivedStateOf { small > 0.5f } }
    val fadeRoom = rememberBottomBarRoom(app) + BarSpec.BottomFade
    val fadeEdge = with(density) { BarSpec.BottomFade.toPx() }

    val navBlurPx = with(density) { 14.dp.toPx() }
    val rawMaterial = CouiNavigationBarDefaults.material(dark = dark)
    val baseMaterial = remember(rawMaterial, dark, navBlurPx) {
        if (dark) {
            rawMaterial.copy(
                firstColor = Color(0xCC222226),
                firstBlendMode = android.graphics.BlendMode.SRC_OVER,
                secondColor = Color(0x16FFFFFF),
                secondBlendMode = android.graphics.BlendMode.OVERLAY,
                blurRadius = navBlurPx,
                edgeAlpha = 0.36f,
                innerGlowAlpha = 0.04f,
            )
        } else {
            rawMaterial.copy(blurRadius = navBlurPx)
        }
    }
    val rightStyle = CouiNavigationBarDefaults.coloredActionStyle(dark = dark)
    val extension = with(density) { 4.dp.roundToPx() }
    val materials = remember(baseMaterial, rightStyle.material, extension) {
        listOf(
            baseMaterial.copy(index = 1, extension = extension),
            rightStyle.material.copy(index = 2, extension = extension),
        )
    }
    val capsuleShadow = remember(density, baseMaterial.lightColor, dark, contour) {
        couiNavigationCapsuleShadow(dark, density.density, contour, baseMaterial.lightColor)
    }
    val shadows = remember(capsuleShadow, rightStyle.shadow) {
        listOf(capsuleShadow, rightStyle.shadow)
    }
    val shapes = remember(rightStyle.shape) {
        listOf(CouiCapsuleShape, rightStyle.shape)
    }
    val menuLayer = rememberGraphicsLayer()
    val fabLayer = rememberGraphicsLayer()
    val contentLayers = remember(menuLayer, fabLayer) { listOf(menuLayer, fabLayer) }

    val backdrop = LocalCouiContentBackdrop.current
    val pairRenderer = if (Build.VERSION.SDK_INT >= 34 && backdrop != null) {
        remember(backdrop) { runCatching { CouiFloatingRenderer.pair() }.getOrNull() }
    } else {
        null
    }
    val useCouiPair = Build.VERSION.SDK_INT >= 34 && backdrop != null && pairRenderer != null

    val menuMotion = rememberCouiTouchMotion(true)
    val fabMotion = rememberCouiTouchMotion(true)
    val menuPress = rememberCouiPressMotion()
    val fabPress = rememberCouiPressMotion()

    var rowCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var menuNodeCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var fabNodeCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var menuBounds by remember { mutableStateOf(Rect.Zero) }
    var fabBounds by remember { mutableStateOf(Rect.Zero) }

    fun syncBounds() {
        val row = rowCoordinates?.takeIf { it.isAttached } ?: return
        menuNodeCoordinates?.takeIf { it.isAttached }?.let { menuBounds = row.localBoundingBoxOf(it, false) }
        fabNodeCoordinates?.takeIf { it.isAttached }?.let { fabBounds = row.localBoundingBoxOf(it, false) }
    }

    fun menuSurface(): CouiFloatingSurface = CouiFloatingSurface(
        bounds = menuBounds.translate(Offset(menuMotion.translationX.value, menuMotion.translationY.value)),
        scaleX = menuMotion.scaleX.value + menuPress.scale.value - 1f,
        scaleY = menuMotion.scaleY.value + menuPress.scale.value - 1f,
        cornerWeight = 1f,
    )

    val fabCornerRadiusPx = with(density) { rightStyle.shape.radius.toPx() }
    fun fabSurface(): CouiFloatingSurface = CouiFloatingSurface(
        bounds = fabBounds.translate(Offset(fabMotion.translationX.value, fabMotion.translationY.value)),
        scaleX = fabMotion.scaleX.value + fabPress.scale.value - 1f,
        scaleY = fabMotion.scaleY.value + fabPress.scale.value - 1f,
        cornerWeight = rightStyle.shape.cornerWeight,
        cornerRadius = fabCornerRadiusPx,
    )

    val rowSurfaceModifier = if (Build.VERSION.SDK_INT >= 34 && backdrop != null && pairRenderer != null) {
        Modifier.couiFloatingPair(
            backdrop = backdrop,
            renderer = pairRenderer,
            materials = materials,
            shadows = shadows,
            shapes = shapes,
            contentLayers = contentLayers,
            contourGlowEnabled = contour,
            foregroundComposition = true,
        ) {
            listOf(menuSurface(), fabSurface())
        }
    } else {
        Modifier
    }

    val selectedTint = if (useCouiPair) {
        (if (dark) Color.White else Color.Black).copy(alpha = 230f / 255f)
    } else {
        colors.ink
    }
    val unselectedTint = if (useCouiPair) {
        (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 138f / 255f else 128f / 255f)
    } else {
        colors.ink2
    }

    Box(modifier.fillMaxWidth(), Alignment.BottomCenter) {
        Spacer(
            Modifier.fillMaxWidth().height(fadeRoom).drawBehind {
                val step = (fadeEdge / size.height).coerceAtMost(0.5f)
                drawRect(
                    Brush.verticalGradient(
                        0f to ground.copy(alpha = 0f),
                        step * 0.5f to ground.copy(alpha = 0.2f),
                        step to ground.copy(alpha = 0.6f),
                        step * 2 to ground.copy(alpha = 0.92f),
                        1f to ground.copy(alpha = 0.96f),
                    ),
                )
            },
        )
        Box(
            Modifier
                .fillMaxWidth()
                .bottomSafeInsetPadding(minBottomWhenNoNavBar = 10.dp)
                .padding(bottom = 2.dp),
        ) {
            // Dedicated sibling layout holding only the two paired COUI glass nodes so
            // FloatingRequestBar is never clipped or obscured by foregroundComposition.
            DockRowLayout(
                small = { small },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(BarSpec.TabBarHeight)
                    .onGloballyPositioned {
                        rowCoordinates = it
                        syncBounds()
                    }
                    .then(rowSurfaceModifier),
                tabs = {
                    CouiFloatingDockNode(
                        modifier = Modifier.fillMaxSize(),
                        motion = menuMotion,
                        press = menuPress,
                        dark = dark,
                        shape = if (useCouiPair) CouiCapsuleShape else CircleShape,
                        lightColor = baseMaterial.lightColor,
                        spotlight = SpotlightPreset.OpaqueSmall2,
                        contentLayer = if (useCouiPair) menuLayer else null,
                        fallbackSurfaceModifier = Modifier.kettuGlass(
                            shape = CircleShape,
                            style = KettuGlassStyle.Surface,
                            shadowElevation = 10.dp,
                        ),
                        onPositioned = { node ->
                            menuNodeCoordinates = node
                            syncBounds()
                        },
                    ) {
                        if (inline) {
                            SmallTabContent(app, section, selectedTint, scroll::open)
                        } else {
                            TabsContent(
                                app = app,
                                section = section,
                                showLabels = showTabBarLabels,
                                dark = dark,
                                selectedTint = selectedTint,
                                unselectedTint = unselectedTint,
                                onSelect = onSelect,
                            )
                        }
                    }
                },
                new = {
                    CouiFloatingDockNode(
                        modifier = Modifier.fillMaxSize(),
                        motion = fabMotion,
                        press = fabPress,
                        dark = dark,
                        shape = if (useCouiPair) rightStyle.shape else CircleShape,
                        lightColor = rightStyle.material.lightColor,
                        spotlight = rightStyle.spotlight,
                        contentLayer = if (useCouiPair) fabLayer else null,
                        fallbackSurfaceModifier = Modifier
                            .kettuShadow(elevation = 8.dp, shape = CircleShape)
                            .background(colors.control, CircleShape),
                        onPositioned = { node ->
                            fabNodeCoordinates = node
                            syncBounds()
                        },
                    ) {
                        NewSessionContent(
                            dark = dark,
                            tint = if (useCouiPair) rightStyle.contentColor else Color.White,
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
                FloatingRequestBar(app = app, visible = true, onOpenOverview = onOpenOverview, inline = inline)
            }
        }
    }
}

/** Positions the paired tabs pill and circular new-session button during [small] collapse. */
@Composable
private fun DockRowLayout(
    small: () -> Float,
    modifier: Modifier,
    tabs: @Composable () -> Unit,
    new: @Composable () -> Unit,
) {
    Layout(contents = listOf({ Box { tabs() } }, { Box { new() } }), modifier = modifier) { (left, right), limits ->
        val t = small()
        val full = BarSpec.TabBarHeight.roundToPx()
        val button = lerp(full, BarSpec.SmallBar.roundToPx(), t)
        val most = BarSpec.TabBarMaxWidth.roundToPx()
        val wide = (limits.maxWidth - 2 * BarSpec.TabBarSide.roundToPx()).coerceAtMost(most)
        val narrow = (limits.maxWidth - 2 * BarSpec.SmallBarSide.roundToPx()).coerceAtMost(most)
        val width = lerp(wide, narrow, t)
        val start = (limits.maxWidth - width) / 2
        val tabsWidth = lerp(wide - full - BarSpec.TabBarGap.roundToPx(), button, t)

        val tab = left.map { it.measure(Constraints.fixed(tabsWidth, button)) }
        val add = right.map { it.measure(Constraints.fixed(button, button)) }
        layout(limits.maxWidth, full) {
            val top = (full - button) / 2
            tab.forEach { it.place(start, top) }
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
    dark: Boolean,
    selectedTint: Color,
    unselectedTint: Color,
    onSelect: (AppSection) -> Unit,
) {
    val waiting = rememberWaitingTabs(app)
    val haptics = rememberKettuHaptics()
    val chosen = AppSection.entries.indexOf(section)
    val place = remember { Animatable(chosen.toFloat()) }
    LaunchedEffect(chosen) { place.animateTo(chosen.toFloat(), Motion.snappy(0.26f)) }
    val wash = Palette.colors.selected
    Row(
        Modifier
            .fillMaxSize()
            .padding(BarSpec.TabBarInset)
            .drawBehind {
                val cell = size.width / AppSection.entries.size
                drawRoundRect(wash, Offset(cell * place.value, 0f), Size(cell, size.height), CornerRadius(size.height / 2))
            },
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
                    .couiNavigationFeedback(dark, source)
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
private fun NewSessionContent(dark: Boolean, tint: Color, onClick: () -> Unit) {
    val label = KettuStrings.t("New session")
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .couiFabFeedback(dark, press)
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
 * Floating dock node matching COUI-Kit's `NavigationBar.FloatingNode`:
 * applies rubber-band touch deformation, press scale, drag-slop consumption, AGSL spotlight glow,
 * and records transparent foreground content into [contentLayer] when backed by `couiFloatingPair`.
 */
@Composable
private fun CouiFloatingDockNode(
    modifier: Modifier,
    motion: CouiTouchMotion,
    press: CouiPressMotion,
    dark: Boolean,
    shape: Shape,
    lightColor: Color,
    spotlight: SpotlightPreset,
    contentLayer: GraphicsLayer?,
    fallbackSurfaceModifier: Modifier,
    onPositioned: (LayoutCoordinates) -> Unit,
    content: @Composable () -> Unit,
) {
    val (lightInput, drawLight) = rememberCouiSpotlight(
        interactive = true,
        preset = spotlight,
        dark = dark,
        color = lightColor,
    )
    Box(modifier = modifier.onGloballyPositioned(onPositioned)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = motion.translationX.value
                    translationY = motion.translationY.value
                    scaleX = motion.scaleX.value + press.scale.value - 1f
                    scaleY = motion.scaleY.value + press.scale.value - 1f
                }
                .couiTouchMotion(motion, true)
                .couiConsumeDragPastSlop()
                .couiPressMotion(press, true)
                .then(lightInput)
                .then(
                    if (contentLayer != null) {
                        Modifier.drawWithContent {
                            contentLayer.record { this@drawWithContent.drawContent() }
                        }
                    } else {
                        fallbackSurfaceModifier
                    },
                )
                .clip(shape)
                .drawBehind { drawLight?.invoke(this) },
        ) {
            content()
        }
    }
}

/** Faithful replica of COUI-Kit's internal `CouiNavigationBarDefaults.transparentShadow(..., capsule = true)`. */
private fun couiNavigationCapsuleShadow(
    dark: Boolean,
    density: Float,
    contour: Boolean,
    lightColor: Color,
): CouiFloatingShadow {
    fun pixelOffset(dp: Float) = (dp * density).toInt().toFloat()
    fun pixelSize(dp: Float): Float {
        val px = dp * density
        return (if (px >= 0f) px + 0.5f else px - 0.5f).toInt().toFloat()
    }
    val projectionColor = when {
        contour -> Color(0x2D000000)
        dark -> Color(0x78000000)
        else -> Color(0x28000000)
    }
    return CouiFloatingShadow(
        elevation = pixelSize(if (contour) 24f else 350f),
        color = projectionColor,
        lightY = pixelSize(if (contour) -320f else -160f),
        lightZ = if (contour) 0f else pixelSize(10000f),
        lightRadius = pixelSize(if (contour) 1600f else 2000f),
        causticColor = lightColor.copy(alpha = 0x42 / 255f),
        layout = Rect(0f, 0f, 0f, pixelOffset(4.9f)),
        sdf = pixelOffset(10.4f),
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
