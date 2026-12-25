package sh.kettu.android.ui.main

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.shape.CouiShape
import com.itos.coui.topappbar.TopAppBarButtonGroup
import com.itos.coui.topappbar.TopAppBarSearch
import com.itos.coui.topappbar.TopAppBarSearchButton
import com.itos.coui.topappbar.TopAppBarSurface
import com.itos.coui.topappbar.rememberCouiTopAppBarSearchState
import kotlinx.coroutines.delay
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.AppSection
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.AccountAvatar
import sh.kettu.android.ui.common.BarSpec
import sh.kettu.android.ui.common.DotMatrix
import sh.kettu.android.ui.common.GlassGroup
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KettuTopBarIconButton
import sh.kettu.android.ui.common.LocalCouiContentBackdrop
import sh.kettu.android.ui.common.LocalInsideCouiTopAppBarSurface
import sh.kettu.android.ui.common.Motion
import sh.kettu.android.ui.common.PlainTextField
import sh.kettu.android.ui.common.clearsField
import sh.kettu.android.ui.common.collectKeyedHostStates
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.kettuPressScale
import sh.kettu.android.ui.common.rememberKettuTopBarButtonStyle
import sh.kettu.android.ui.common.rememberKeptLive
import sh.kettu.android.ui.common.topSafeInsetPadding
import sh.kettu.android.ui.home.listText
import kotlin.math.roundToInt

/**
 * Bridge connecting the active Routines tab page to its top-bar Refresh circular icon button.
 */
@Stable
internal class RoutinesTabBridge {
    var refreshing by mutableStateOf(false)
    var refresh: (() -> Unit)? by mutableStateOf(null)
}

internal val LocalRoutinesTabBridge = staticCompositionLocalOf<RoutinesTabBridge?> { null }

/**
 * Smooth crossfade for section-specific root top-bar controls so switching between Home, Library,
 * Routines, and Computers never flashes or pops icons in/out. Drops the offscreen graphicsLayer
 * completely at rest so COUI glass shadows and backdrop sampling remain unclipped.
 */
@Composable
internal fun TabTopBarSectionCrossfade(
    section: AppSection,
    modifier: Modifier = Modifier,
    content: @Composable (activeSection: AppSection, interactive: Boolean) -> Unit,
) {
    val transition = updateTransition(targetState = section, label = "tabTopBarSection")
    val visibleSections = remember { mutableStateListOf(section) }
    if (section !in visibleSections) {
        visibleSections.add(section)
    }
    LaunchedEffect(transition.currentState, transition.targetState) {
        if (transition.currentState == transition.targetState) {
            visibleSections.removeAll { it != transition.targetState }
        }
    }
    Box(modifier = modifier, contentAlignment = Alignment.CenterEnd) {
        visibleSections.forEach { itemSection ->
            key(itemSection) {
                val progress by transition.animateFloat(
                    transitionSpec = {
                        if (targetState == itemSection) {
                            tween(durationMillis = 200, delayMillis = 30, easing = FastOutSlowInEasing)
                        } else {
                            tween(durationMillis = 150, easing = FastOutSlowInEasing)
                        }
                    },
                    label = "tabTopBarSectionAlpha_${itemSection.name}",
                ) { state ->
                    if (state == itemSection) 1f else 0f
                }
                val isTarget = itemSection == transition.targetState
                val scale = 0.94f + 0.06f * progress
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (progress < 0.999f) {
                                Modifier.graphicsLayer {
                                    alpha = progress.coerceIn(0f, 1f)
                                    scaleX = scale
                                    scaleY = scale
                                    clip = false
                                    outsets = LayerOutsets(28.dp)
                                }
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    content(itemSection, isTarget)
                }
            }
        }
    }
}

private fun defaultTopBarIconSize(icon: KettuIcon): Dp = when (icon) {
    // KettuIcon.Plus spans 14/24 of its 24x24 viewport (vs 19-22/24 for Refresh/Usage/Search).
    KettuIcon.Plus -> 26.dp
    else -> 19.dp
}

/**
 * Circular glass icon actions placed in the root top bar (immediately to the left of Search) for
 * the Computers and Routines tabs.
 */
@Composable
internal fun RowScope.TabSectionTopBarActions(
    app: AppModel,
    section: AppSection,
    enabled: Boolean,
    onNavigate: (AppRoute) -> Unit,
) {
    when (section) {
        AppSection.Computers -> {
            val ui by app.state.collectAsState()
            val fleetState by app.fleetUpdates.state.collectAsState()
            val hasOnlineHost = collectKeyedHostStates(ui.hosts).any { (_, state) ->
                state.linkVisual != HostLinkVisual.Offline && state.linkVisual != HostLinkVisual.Failed
            }
            if (hasOnlineHost) {
                TopBarCircleGlassButton(
                    icon = KettuIcon.Refresh,
                    label = KettuStrings.t("Check all updates"),
                    enabled = enabled,
                    loading = fleetState.checkingAll,
                ) { app.fleetUpdates.checkAll(ui.hosts) }
            }
            TopBarCircleGlassButton(
                icon = KettuIcon.Plus,
                label = KettuStrings.t("Add a computer"),
                enabled = enabled,
            ) { onNavigate(AppRoute.AddComputer) }
        }
        AppSection.Routines -> {
            val ui by app.state.collectAsState()
            val routinesBridge = LocalRoutinesTabBridge.current
            TopBarCircleGlassButton(
                icon = KettuIcon.Refresh,
                label = KettuStrings.t("Refresh"),
                enabled = enabled && routinesBridge?.refresh != null,
                loading = routinesBridge?.refreshing == true,
            ) { routinesBridge?.refresh?.invoke() }
            if (ui.hosts.isNotEmpty()) {
                TopBarCircleGlassButton(
                    icon = KettuIcon.Plus,
                    label = KettuStrings.t("New routine"),
                    enabled = enabled,
                ) { onNavigate(AppRoute.NewRoutine(hostId = ui.hostFilter)) }
            }
        }
        AppSection.Home, AppSection.Library -> Unit
    }
}

/**
 * A tab root's own top bar: the account at the left, which opens You, the computer switcher beside
 * it on Home, and at the right independent circular glass buttons for tab actions and search. When
 * [onSearchOpenChange] is provided, tapping Search morphs the button into an in-place glass input
 * field + Cancel capsule across the bar without pushing a secondary route.
 *
 * On API 34+ this is COUI-Kit's [TopAppBarSurface] (progressive backdrop blur) with the official
 * [TopAppBarSearch] spring pair and [TopAppBarSearchButton]; older releases keep a static fallback.
 */
@Composable
internal fun TabTopBar(
    app: AppModel,
    section: AppSection,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
    surfaceColor: Color = Palette.colors.app,
    searchOpen: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onSearchOpenChange: ((Boolean) -> Unit)? = null,
    onSearchSubmit: () -> Unit = {},
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    if (Build.VERSION.SDK_INT >= 34 && onSearchOpenChange != null) {
        CouiTabTopBar(
            app = app,
            section = section,
            onNavigate = onNavigate,
            modifier = modifier,
            surfaceColor = surfaceColor,
            searchOpen = searchOpen,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onSearchOpenChange = onSearchOpenChange,
            onSearchSubmit = onSearchSubmit,
            leading = leading,
            trailing = trailing,
        )
    } else {
        LegacyTabTopBar(
            app = app,
            section = section,
            onNavigate = onNavigate,
            modifier = modifier,
            searchOpen = searchOpen,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onSearchOpenChange = onSearchOpenChange,
            onSearchSubmit = onSearchSubmit,
            leading = leading,
            trailing = trailing,
        )
    }
}

@RequiresApi(34)
@Composable
private fun CouiTabTopBar(
    app: AppModel,
    section: AppSection,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier,
    surfaceColor: Color,
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchOpenChange: (Boolean) -> Unit,
    onSearchSubmit: () -> Unit,
    leading: @Composable RowScope.() -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    val colors = Palette.colors
    val dark = colors.isDark
    val backdrop = LocalCouiContentBackdrop.current ?: rememberCouiBackdrop()
    val searchState = rememberCouiTopAppBarSearchState(expanded = searchOpen)
    var focusPending by rememberKeptLive("topBar:searchFocus") { false }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchStyle = rememberKettuTopBarButtonStyle(dark = dark, contentColor = colors.ink, search = true)

    LaunchedEffect(searchOpen) {
        if (!searchOpen) focusPending = false
    }

    val closeSearch = {
        focusPending = false
        focusManager.clearFocus()
        keyboard?.hide()
        onSearchOpenChange(false)
    }

    // Every control inside the title slot is disabled while search is open; the official search pair
    // above owns all touches, so no pointer guard is needed that could race with its cancel action.
    val title: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            YouButton(app, enabled = !searchOpen) { onNavigate(AppRoute.You) }
            TabTopBarSectionCrossfade(
                section = section,
                modifier = Modifier.weight(1f),
            ) { activeSection, interactive ->
                val controlsEnabled = !searchOpen && interactive
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeSection == AppSection.Home) {
                        BoxWithConstraints(Modifier.weight(1f), Alignment.CenterStart) {
                            ComputerScope(
                                app = app,
                                onNavigate = onNavigate,
                                room = computerRoom(maxWidth / LocalDensity.current.fontScale),
                                enabled = controlsEnabled,
                            )
                        }
                        TopBarCircleGlassButton(
                            icon = KettuIcon.Usage,
                            label = KettuStrings.t("Usage"),
                            enabled = controlsEnabled,
                        ) { onNavigate(AppRoute.Usage()) }
                    } else {
                        Spacer(Modifier.weight(1f))
                        TabSectionTopBarActions(
                            app = app,
                            section = activeSection,
                            enabled = controlsEnabled,
                            onNavigate = onNavigate,
                        )
                    }
                }
            }
        }
    }

    TopAppBarSurface(
        modifier = modifier.fillMaxWidth(),
        backdrop = backdrop,
        gradientColor = surfaceColor,
        dark = dark,
        useCouiBlur = true,
    ) {
        CompositionLocalProvider(LocalInsideCouiTopAppBarSurface provides true) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .topSafeInsetPadding()
                    .height(BarSpec.TopBarHeight)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopAppBarSearch(
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    state = searchState,
                    style = searchStyle,
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onSearch = {
                        onSearchSubmit()
                        focusManager.clearFocus()
                        keyboard?.hide()
                    },
                    placeholder = KettuStrings.t("Search"),
                    focusPending = focusPending,
                    onFocused = { focusPending = false },
                    endPadding = 0.dp,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            Box(
                                Modifier
                                    .size(width = 36.dp, height = 40.dp)
                                    .clickable(
                                        remember { MutableInteractionSource() },
                                        null,
                                        role = Role.Button,
                                    ) { onSearchQueryChange("") },
                                Alignment.Center,
                            ) {
                                KettuIconView(KettuIcon.XCircle, size = 16.dp, tint = colors.ink3)
                            }
                        }
                    },
                    action = {
                        Text(
                            KettuStrings.t("Cancel"),
                            style = listText(14.5f, FontWeight.Medium),
                            color = colors.ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    onActionClick = closeSearch,
                    title = title,
                )
                TopAppBarButtonGroup {
                    TopAppBarSearchButton(
                        state = searchState,
                        style = searchStyle,
                        onClick = {
                            focusPending = true
                            onSearchOpenChange(true)
                        },
                        contentDescription = KettuStrings.t("Search"),
                        enabled = !searchOpen,
                    )
                }
                trailing()
            }
        }
    }
}

@Composable
private fun LegacyTabTopBar(
    app: AppModel,
    section: AppSection,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier,
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchOpenChange: ((Boolean) -> Unit)?,
    onSearchSubmit: () -> Unit,
    leading: @Composable RowScope.() -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    val expand by animateFloatAsState(
        targetValue = if (onSearchOpenChange != null && searchOpen) 1f else 0f,
        animationSpec = Motion.snappy(0.26f),
        label = "tabTopBarSearchExpand",
    )
    val showExpandedSearch = onSearchOpenChange != null && (searchOpen || expand > 0.01f)
    val normalAlpha = (1f - expand * 2.4f).coerceIn(0f, 1f)
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    val density = LocalDensity.current

    // Only auto-focus when opening; clearing focus and hiding the keyboard happen explicitly on Cancel, Submit, and Back.
    LaunchedEffect(searchOpen, onSearchOpenChange != null) {
        if (onSearchOpenChange != null && searchOpen) {
            delay(110)
            runCatching { searchFocusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .topSafeInsetPadding()
            .height(BarSpec.TopBarHeight)
            .padding(horizontal = BarSpec.Edge),
        contentAlignment = Alignment.Center,
    ) {
        // Normal top-row controls (36dp visual height, >= 44dp hit targets, true circular/capsule ends).
        // Removed completely once faded out, and disabled for touch/semantics while search is opening.
        if (normalAlpha > 0.001f) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = normalAlpha
                        translationX = with(density) { (-14).dp.toPx() } * expand
                        clip = false
                        if (normalAlpha < 1f) outsets = LayerOutsets(20.dp)
                    }
                    .then(
                        if (searchOpen) {
                            Modifier
                                .clearAndSetSemantics {}
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                                .changes.forEach { it.consume() }
                                        }
                                    }
                                }
                        } else {
                            Modifier
                        },
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading()
                YouButton(app, enabled = !searchOpen) { onNavigate(AppRoute.You) }
                // Measured after the buttons at the end, so what they leave is known.
                Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    TabTopBarSectionCrossfade(
                        section = section,
                        modifier = Modifier.weight(1f),
                    ) { activeSection, interactive ->
                        val controlsEnabled = !searchOpen && interactive
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (activeSection == AppSection.Home) {
                                BoxWithConstraints(Modifier.weight(1f), Alignment.CenterStart) {
                                    ComputerScope(
                                        app = app,
                                        onNavigate = onNavigate,
                                        room = computerRoom(maxWidth / LocalDensity.current.fontScale),
                                        enabled = controlsEnabled,
                                    )
                                }
                                TopBarCircleGlassButton(
                                    icon = KettuIcon.Usage,
                                    label = KettuStrings.t("Usage"),
                                    enabled = controlsEnabled,
                                ) { onNavigate(AppRoute.Usage()) }
                            } else {
                                Spacer(Modifier.weight(1f))
                                TabSectionTopBarActions(
                                    app = app,
                                    section = activeSection,
                                    enabled = controlsEnabled,
                                    onNavigate = onNavigate,
                                )
                            }
                        }
                    }
                    TopBarCircleGlassButton(
                        icon = KettuIcon.Search,
                        label = KettuStrings.t("Search"),
                        enabled = !searchOpen,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (showExpandedSearch) (1f - expand * 3f).coerceIn(0f, 1f) else 1f
                        },
                    ) {
                        if (onSearchOpenChange != null) {
                            onSearchOpenChange(true)
                        } else {
                            onNavigate(AppRoute.Search)
                        }
                    }
                }
                trailing()
            }
        }

        // In-place right-to-left expanding glass search field + cancel capsule.
        if (showExpandedSearch) {
            ExpandingSearchRow(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                expand = expand,
                focusRequester = searchFocusRequester,
                onSubmit = {
                    onSearchSubmit()
                    focusManager.clearFocus()
                    keyboard?.hide()
                },
                onCancel = {
                    focusManager.clearFocus()
                    keyboard?.hide()
                    onSearchOpenChange(false)
                },
            )
        }
    }
}

/** Keeps visual layout footprint equal to [visual] while giving the inner control a full [touch] hit area. */
internal fun Modifier.visualFootprintWithTouchOutset(
    visual: Dp = BarSpec.TopBarPillHeight,
    touch: Dp = BarSpec.GroupCell,
): Modifier = layout { measurable, _ ->
    val visualPx = visual.roundToPx()
    val touchPx = touch.roundToPx().coerceAtLeast(visualPx)
    val placeable = measurable.measure(
        androidx.compose.ui.unit.Constraints.fixed(touchPx, touchPx),
    )
    val inset = (touchPx - visualPx) / 2
    layout(visualPx, visualPx) {
        placeable.place(-inset, -inset)
    }
}

/** What of itself the computer button has room for. */
internal enum class ComputerRoom { Name, Arrow, Mark }

/** [width] at the normal font size, as the button's icons and name grow with the font. */
internal fun computerRoom(width: Dp): ComputerRoom = when {
    width >= BarSpec.NamedComputer -> ComputerRoom.Name
    width >= BarSpec.ArrowComputer -> ComputerRoom.Arrow
    else -> ComputerRoom.Mark
}

@Composable
private fun YouButton(app: AppModel, enabled: Boolean = true, onClick: () -> Unit) {
    val status by app.account.status.collectAsState()
    val profile = status.accountOrNull?.profile
    val label = KettuStrings.t("You")
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .visualFootprintWithTouchOutset(visual = BarSpec.TopBarPillHeight, touch = BarSpec.GroupCell)
            .clickable(press, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .kettuPressScale(pressedScale = 0.94f, enabled = enabled, interactionSource = press)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) {
        AccountAvatar(
            name = profile?.displayName,
            avatarUrl = profile?.avatarUrl,
            size = BarSpec.TopBarPillHeight,
        )
    }
}

/** Standalone 40dp circular glass top-bar button backed by COUI-Kit [TopAppBarButton] on API 34+. */
@Composable
internal fun TopBarCircleGlassButton(
    icon: KettuIcon,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    iconSize: Dp = defaultTopBarIconSize(icon),
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val pillHeight = BarSpec.TopBarPillHeight
    if (Build.VERSION.SDK_INT >= 34) {
        KettuTopBarIconButton(
            icon = icon,
            contentDescription = label,
            onClick = onClick,
            modifier = modifier.visualFootprintWithTouchOutset(visual = pillHeight, touch = 48.dp),
            enabled = enabled,
            loading = loading,
            visualSize = pillHeight,
            touchSize = 48.dp,
            iconSize = iconSize,
            tint = tint,
        )
        return
    }
    val colors = Palette.colors
    val press = remember { MutableInteractionSource() }
    val resolvedTint = if (tint != Color.Unspecified) tint else colors.ink
    Box(
        modifier
            .visualFootprintWithTouchOutset(visual = pillHeight, touch = BarSpec.GroupCell)
            .clickable(press, null, enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) {
        Box(
            Modifier
                .size(pillHeight)
                .kettuCouiPressMotion(enabled = enabled && !loading)
                .kettuCouiGlassCapsule(
                    shadowElevation = 4.dp,
                    cornerRadius = pillHeight / 2,
                    continuousCorners = false,
                ),
            Alignment.Center,
        ) {
            if (loading) {
                DotMatrix(size = 14.dp, color = colors.fox, animated = true)
            } else {
                KettuIconView(icon, size = iconSize, tint = if (enabled) resolvedTint else resolvedTint.copy(alpha = 0.45f))
            }
        }
    }
}

/** In-place search field + Cancel capsule expanding horizontally from the right Search circle. */
@Composable
private fun ExpandingSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    expand: Float,
    focusRequester: FocusRequester,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = Palette.colors
    val pillHeight = BarSpec.TopBarPillHeight
    val pillShape = remember(pillHeight) { CouiShape(pillHeight / 2, 2f) }
    val fraction = expand.coerceIn(0f, 1f)
    val contentAlpha = ((fraction - 0.22f) / 0.50f).coerceIn(0f, 1f)
    val cancelAlpha = ((fraction - 0.28f) / 0.52f).coerceIn(0f, 1f)
    val cancelPress = remember { MutableInteractionSource() }
    val density = LocalDensity.current

    // Cancel starts at 0 layout footprint and grows to (cancelWidth + 8dp) in lockstep with expand,
    // so the input capsule starts strictly at the original Search circle on frame 0 and expands leftward.
    Layout(
        modifier = Modifier.fillMaxWidth(),
        contents = listOf(
            {
                Box(
                    modifier = Modifier
                        .kettuCouiGlassCapsule(
                            shadowElevation = 4.dp,
                            cornerRadius = pillHeight / 2,
                            continuousCorners = false,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(pillHeight)
                            .clip(pillShape)
                            .padding(start = 10.dp, end = if (query.isNotEmpty()) 4.dp else 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KettuIconView(KettuIcon.Search, size = 16.dp, tint = colors.ink2)
                        PlainTextField(
                            name = "inline_search",
                            value = query,
                            onValueChange = onQueryChange,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .graphicsLayer { alpha = contentAlpha }
                                .semantics { contentDescription = KettuStrings.t("Search") },
                            textStyle = KettuType.body.copy(fontSize = 15.sp, color = colors.ink),
                            singleLine = true,
                            cursorBrush = SolidColor(colors.control),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Search,
                            ),
                            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (query.isEmpty()) {
                                        Text(
                                            KettuStrings.t("Search"),
                                            style = KettuType.body.copy(fontSize = 15.sp),
                                            color = colors.ink3,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        if (query.isNotEmpty() && contentAlpha > 0.2f) {
                            Box(
                                Modifier
                                    .size(width = 28.dp, height = pillHeight)
                                    .graphicsLayer { alpha = contentAlpha }
                                    .clearsField(focusRequester) { onQueryChange("") },
                                Alignment.Center,
                            ) {
                                KettuIconView(KettuIcon.XCircle, size = 16.dp, tint = colors.ink3)
                            }
                        }
                    }
                }
            },
            {
                Box(
                    modifier = Modifier
                        .heightIn(min = BarSpec.GroupCell)
                        .graphicsLayer {
                            alpha = cancelAlpha
                            translationX = with(density) { 10.dp.toPx() } * (1f - cancelAlpha)
                            clip = false
                            if (cancelAlpha < 1f) outsets = LayerOutsets(16.dp)
                        }
                        .then(
                            if (cancelAlpha > 0.25f) {
                                Modifier.clickable(cancelPress, null, role = Role.Button, onClick = onCancel)
                            } else {
                                Modifier.clearAndSetSemantics {}
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .kettuCouiPressMotion(enabled = cancelAlpha > 0.25f)
                            .kettuCouiGlassCapsule(
                                shadowElevation = 4.dp,
                                cornerRadius = pillHeight / 2,
                                continuousCorners = false,
                            )
                            .height(pillHeight)
                            .padding(horizontal = 13.dp),
                        Alignment.Center,
                    ) {
                        Text(
                            KettuStrings.t("Cancel"),
                            style = listText(14.5f, FontWeight.Medium),
                            color = colors.ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            },
        ),
    ) { (fieldMeasurables, cancelMeasurables), constraints ->
        val totalWidth = constraints.maxWidth
        val gapPx = 8.dp.roundToPx()
        val minPillPx = pillHeight.roundToPx().coerceAtMost(totalWidth)
        val pillHeightPx = pillHeight.roundToPx()
        val rowHeightPx = BarSpec.GroupCell.roundToPx()

        val cancelPlaceable = cancelMeasurables.first().measure(
            androidx.compose.ui.unit.Constraints(
                minWidth = 0,
                maxWidth = totalWidth,
                minHeight = rowHeightPx,
                maxHeight = rowHeightPx,
            ),
        )
        val fullCancelSlotPx = cancelPlaceable.width + gapPx
        val currentCancelSlotPx = (fullCancelSlotPx * fraction).roundToInt().coerceIn(0, fullCancelSlotPx)
        val maxFieldWidth = (totalWidth - currentCancelSlotPx).coerceAtLeast(minPillPx)
        val fieldWidth = (minPillPx + ((maxFieldWidth - minPillPx) * fraction)).roundToInt().coerceIn(minPillPx, maxFieldWidth)

        val fieldPlaceable = fieldMeasurables.first().measure(
            androidx.compose.ui.unit.Constraints.fixed(fieldWidth, pillHeightPx),
        )
        layout(totalWidth, rowHeightPx) {
            val fieldY = (rowHeightPx - pillHeightPx) / 2
            val fieldX = (totalWidth - currentCancelSlotPx - fieldWidth).coerceAtLeast(0)
            val cancelX = totalWidth - currentCancelSlotPx + gapPx
            fieldPlaceable.place(fieldX, fieldY)
            cancelPlaceable.place(cancelX, 0)
        }
    }
}

/** An icon button in a [GlassGroup]. */
@Composable
internal fun GroupIcon(icon: KettuIcon, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(BarSpec.GroupCell)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) {
        KettuIconView(
            icon,
            size = if (icon == KettuIcon.Plus) 23.dp else BarSpec.GroupIcon,
            tint = Palette.colors.ink,
        )
    }
}

/** A tab's name at the top of its page, with what the tab does most at the end. */
@Composable
internal fun TabTitle(title: String, modifier: Modifier = Modifier, trail: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = listText(28f, FontWeight.Bold),
            color = Palette.colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trail()
    }
}

/** The capsule at a tab title's end, such as Add; give it what it does through [modifier]. */
@Composable
internal fun TitlePill(
    title: String,
    modifier: Modifier = Modifier,
    icon: KettuIcon? = null,
    menu: Boolean = false,
    tint: Color = Palette.colors.control,
) {
    Row(
        modifier.kettuCouiPressMotion().kettuCouiGlassCapsule(shadowElevation = 4.dp, cornerRadius = 18.dp).heightIn(min = 36.dp).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) KettuIconView(icon, size = 15.dp, tint = tint)
        Text(title, style = listText(15f, FontWeight.Medium), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (menu) KettuIconView(KettuIcon.ChevronDown, size = 12.dp, tint = Palette.colors.ink3)
    }
}
