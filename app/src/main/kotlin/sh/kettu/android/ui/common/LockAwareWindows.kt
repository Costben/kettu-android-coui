package sh.kettu.android.ui.common

import android.graphics.PixelFormat
import android.os.Build
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.getSystemService
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.CouiDialogPlacement
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.dialog.InputDialog as CouiInputDialog
import com.itos.coui.dialog.LoadingDialog as CouiLoadingDialog
import com.itos.coui.effect.CouiFloatingMaterial
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.couiGlassPanel
import com.itos.coui.menu.CouiMenuDefaults
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet as CouiBottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.sheet.CouiSheetDefaults
import com.itos.coui.topappbar.CouiTopAppBarButtonDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.system.AppLockCover
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import kotlin.math.abs

// Sheets, dialogs and menus are windows of their own, above the cover drawn over the content, so
// the app uses these instead of Material's and Compose's: each is out of sight and out of reach
// while something covers Kettu, and is back with what was typed and the cursor once it is gone.
// They also apply COUI-Kit's surfaces, shapes, materials, and spring motion by default.

/** What covers Kettu's screens right now. */
val LocalAppCover = compositionLocalOf { AppLockCover.CLEAR }

/** Whether the keyboard, with the words it suggests, was up when the cover came. */
internal class CoveredKeyboard {
    var wasUp = false

    /** What puts it away from each window that is open. */
    val windows = mutableSetOf<() -> Unit>()

    fun putAway() = windows.toList().forEach { it() }
}

internal val LocalCoveredKeyboard = compositionLocalOf { CoveredKeyboard() }

private val DialogCardShape: Shape = CouiDialogDefaults.shape
private val MenuPopoverShape: Shape = CouiMenuDefaults.shape
private const val SHEET_DISMISS_SETTLE_MS = 260L

/**
 * Whether a window [wanted] now is there: one asked for under a cover waits until the cover is
 * gone, and one that was open before the cover stays, hidden by [HideWithCover].
 */
@Composable
internal fun rememberWindowOpen(wanted: Boolean = true): Boolean {
    val covered = LocalAppCover.current.hidesWindows
    var opened by remember(wanted) { mutableStateOf(!covered) }
    if (!covered && !opened) opened = true
    return wanted && opened
}

/**
 * Hides the window this is composed in while something covers Kettu. An invisible window is not in
 * the picture the app switcher takes, gets no touches, keys or keyboard, and keeps its focus; its
 * root view must not be `GONE`, which would clear that focus.
 */
@Composable
internal fun HideWithCover() {
    val hidden = LocalAppCover.current.hidesWindows
    val view = LocalView.current
    SideEffect { view.rootView.visibility = if (hidden) View.INVISIBLE else View.VISIBLE }
    HideKeyboardWithCover()
}

/** Puts the keyboard of the window this is composed in away under a cover, and back up after it. */
@Composable
internal fun HideKeyboardWithCover() {
    val hidden = LocalAppCover.current.hidesWindows
    val view = LocalView.current
    val focused = LocalWindowInfo.current.isWindowFocused
    val covered = LocalCoveredKeyboard.current
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(covered, view) {
        val putAway = {
            val up = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            val away = view.context.getSystemService<InputMethodManager>()?.hideSoftInputFromWindow(view.windowToken, 0) == true
            if (up && away) covered.wasUp = true
        }
        covered.windows += putAway
        onDispose { covered.windows -= putAway }
    }
    SideEffect {
        if (hidden) {
            covered.putAway()
        } else if (focused && covered.wasUp) {
            covered.wasUp = false
            keyboard?.show()
        }
    }
}

/**
 * Has the system note that the keyboard belongs to Kettu's main window now, so it puts both away
 * together when Kettu is left.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettleKeyboardOwner() {
    val view = LocalView.current
    if (!LocalWindowInfo.current.isWindowFocused || !WindowInsets.isImeVisible) return
    LaunchedEffect(view) {
        for (wait in KEYBOARD_SETTLES_MS) {
            delay(wait)
            view.addAndRemoveWindow()
        }
    }
}

private val KEYBOARD_SETTLES_MS = longArrayOf(300, 700, 2000)

private fun View.addAndRemoveWindow() {
    val windows = context.getSystemService<WindowManager>() ?: return
    val empty = View(context)
    val params = WindowManager.LayoutParams(
        1,
        1,
        WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        PixelFormat.TRANSPARENT,
    ).apply { token = windowToken ?: return }
    runCatching {
        windows.addView(empty, params)
        windows.removeViewImmediate(empty)
    }
}

/** Slim `36×4dp` rounded grabber pill used at the top of Kettu bottom sheets. */
@Composable
fun KettuSheetDragHandle(modifier: Modifier = Modifier) {
    val colors = Palette.colors
    val closeLabel = KettuStrings.t("Close")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = closeLabel }
            .padding(top = 10.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(colors.lineStrong),
        )
    }
}

/**
 * Shared nested-scroll barrier placed inside [ModalBottomSheet] so downward scroll overscroll
 * and residual downward fling velocity from any scrollable list (`LazyColumn`, `LazyVerticalGrid`,
 * `verticalScroll`) never propagate up to Material 3's sheet drag-to-dismiss connection.
 *
 * - Upward scroll (`available.y < 0`) is left untouched so partially expanded sheets can expand.
 * - Horizontal scroll/fling (`x`) is left untouched so pagers and horizontal strips work normally.
 * - Direct vertical drags started on the top drag handle or a non-scrollable header/title row
 *   still drag and dismiss the sheet via Material 3's sheet draggable.
 */
internal object SheetScrollDismissBarrier : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (available.y > 0f) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = if (available.y > 0f) Velocity(0f, available.y) else Velocity.Zero
}

internal enum class SheetBodyDragDecision {
    UNDECIDED,
    CONSUME_VERTICAL,
    RELEASE_HORIZONTAL,
}

internal fun decideSheetBodyDrag(
    totalDx: Float,
    totalDy: Float,
    touchSlop: Float,
): SheetBodyDragDecision {
    val absX = abs(totalDx)
    val absY = abs(totalDy)
    return when {
        absY >= touchSlop && absY >= absX -> SheetBodyDragDecision.CONSUME_VERTICAL
        absX >= touchSlop && absX > absY -> SheetBodyDragDecision.RELEASE_HORIZONTAL
        else -> SheetBodyDragDecision.UNDECIDED
    }
}

/**
 * Protects a bottom sheet's list/body container so vertical drags or flings started inside it
 * never drag or dismiss the enclosing [ModalBottomSheet] — even when the list is short, empty,
 * or loading and exposes non-scrollable space below the items.
 *
 * Descendant scrollables (`LazyColumn`, `verticalScroll`, `horizontalScroll`) run first in
 * [PointerEventPass.Main] and continue scrolling normally; taps, clicks, long-presses, and
 * horizontal drags are never consumed. Only dragging from the sheet's top drag handle or header
 * dismisses the sheet.
 */
fun Modifier.sheetProtectedBody(): Modifier = this
    .nestedScroll(SheetScrollDismissBarrier)
    .pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var lockedVertical = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (change.isConsumed) {
                    // A descendant (scrollable list, slider, text selection) already claimed it.
                    break
                }
                if (!lockedVertical) {
                    val total = change.position - down.position
                    when (decideSheetBodyDrag(total.x, total.y, touchSlop)) {
                        SheetBodyDragDecision.CONSUME_VERTICAL -> lockedVertical = true
                        SheetBodyDragDecision.RELEASE_HORIZONTAL -> break
                        SheetBodyDragDecision.UNDECIDED -> Unit
                    }
                }
                if (lockedVertical) {
                    change.consume()
                }
            }
        }
    }

/**
 * Computes the top breathing clearance (in dp) applied to every [ModalBottomSheet] so tall sheets
 * stop comfortably below the status bar and display cutout rather than colliding with system icons.
 */
internal fun computeSheetTopClearanceDp(statusAndCutoutTopDp: Float): Float =
    statusAndCutoutTopDp.coerceAtLeast(24f) + 24f

/**
 * Kettu-styled bottom sheet backed by COUI-Kit's [CouiBottomSheet] (ColorOS 17 squircle surface,
 * continuous corners, frosted card material on API 33+, drag-to-dismiss, predictive back, and
 * spring entrance/exit). Hidden under [LocalAppCover] without losing state or focus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetMaxWidth: Dp = CouiSheetDefaults.maxWidth,
    shape: Shape = CouiDialogDefaults.shape,
    containerColor: Color = Palette.colors.card,
    contentColor: Color = Palette.colors.ink,
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = Palette.colors.scrim,
    dragHandle: @Composable (() -> Unit)? = { KettuSheetDragHandle() },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    dismissible: Boolean = true,
    sheetHeight: Dp? = null,
    leadingButton: CouiSheetButton? = null,
    titleContent: (@Composable () -> Unit)? = null,
    trailingButton: CouiSheetButton? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!rememberWindowOpen()) return
    val colors = Palette.colors
    val dark = colors.isDark
    val windowBackdrop = LocalKettuWindowBackdrop.current
    val useMaterial = Build.VERSION.SDK_INT >= 33 && windowBackdrop != null
    val sheetColors = remember(dark, containerColor, contentColor, scrimColor, useMaterial) {
        val base = CouiSheetDefaults.colors(dark)
        val effectiveSurface = if (useMaterial && containerColor.alpha > 0.96f) {
            containerColor.copy(alpha = if (dark) 0.80f else 0.88f)
        } else {
            containerColor
        }
        base.copy(
            surface = effectiveSurface,
            title = contentColor,
            message = contentColor.copy(alpha = 0.72f),
            dimAmount = scrimColor.alpha.coerceIn(0f, 1f),
        )
    }
    val sheetMaterial = remember(dark, useMaterial) {
        if (useMaterial) CouiSheetDefaults.material(dark) else null
    }
    val allowBackDismiss = dismissible && properties.shouldDismissOnBackPress
    val isWideTabletSheet = sheetMaxWidth != Dp.Unspecified && sheetMaxWidth > CouiSheetDefaults.maxWidth

    if (isWideTabletSheet) {
        val statusAndCutoutTop = WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .asPaddingValues()
            .calculateTopPadding()
        val topClearance = computeSheetTopClearanceDp(statusAndCutoutTop.value).dp
        val enterProgress = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = COUI_DIALOG_ENTER_DURATION_MS,
                    easing = CouiDialogEnterEasing,
                ),
            )
        }
        val cardBorder = if (dark) {
            Color.White.copy(alpha = 0.14f)
        } else {
            Color.Black.copy(alpha = 0.06f)
        }
        val frostedBg = containerColor
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { if (dismissible) onDismissRequest() },
            properties = DialogProperties(
                dismissOnBackPress = allowBackDismiss,
                dismissOnClickOutside = dismissible,
                securePolicy = properties.securePolicy,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            HideWithCover()
            val view = LocalView.current
            val density = LocalDensity.current
            val dimAmount = scrimColor.alpha.coerceIn(0f, 1f)
            LaunchedEffect(view, dimAmount) {
                val window = (view.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    runCatching {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        if (Build.VERSION.SDK_INT >= 31) {
                            window.setBackgroundBlurRadius(0)
                        }
                        window.setDimAmount(dimAmount)
                    }
                }
            }
            val progress = enterProgress.value
            val slideOffsetPx = with(density) { 48.dp.toPx() } * (1f - progress)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .takesStrayKeys(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(
                            if (dismissible) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onDismissRequest,
                                )
                            } else {
                                Modifier
                            },
                        ),
                )
                Box(
                    modifier = Modifier
                        .padding(top = topClearance)
                        .padding(horizontal = 16.dp)
                        .widthIn(max = sheetMaxWidth)
                        .fillMaxWidth()
                        .then(modifier)
                        .unclippedAlphaLayer(
                            alpha = progress,
                            translationY = slideOffsetPx,
                            outsetDp = 28.dp,
                        )
                        .kettuShadow(
                            elevation = 20.dp,
                            shape = shape,
                            ambientAlphaLight = 0.08f,
                            spotAlphaLight = 0.16f,
                            ambientAlphaDark = 0.36f,
                            spotAlphaDark = 0.56f,
                        )
                        .clip(shape)
                        .background(frostedBg, shape),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (sheetHeight != null) Modifier.height(sheetHeight) else Modifier),
                    ) {
                        dragHandle?.invoke()
                        CompositionLocalProvider(
                            LocalContentColor provides contentColor,
                            LocalInsideCouiTopAppBarSurface provides false,
                            LocalCouiContentBackdrop provides null,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nestedScroll(SheetScrollDismissBarrier),
                                content = content,
                            )
                        }
                    }
                }
            }
        }
        return
    }
    val visibleState = remember { mutableStateOf(true) }
    var dismissing by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    val latestDismissible by rememberUpdatedState(dismissible)

    LaunchedEffect(dismissing) {
        if (dismissing) {
            delay(SHEET_DISMISS_SETTLE_MS)
            if (latestDismissible) {
                latestOnDismiss()
                delay(SHEET_DISMISS_SETTLE_MS)
                dismissing = false
                visibleState.value = true
            } else {
                dismissing = false
                visibleState.value = true
            }
        }
    }

    val clampedModifier = if (sheetMaxWidth != Dp.Unspecified && sheetMaxWidth < CouiSheetDefaults.maxWidth) {
        modifier.widthIn(max = sheetMaxWidth)
    } else {
        modifier
    }

    CouiBottomSheet(
        modifier = clampedModifier.takesStrayKeys(),
        visible = visibleState,
        onDismissRequest = {
            if (latestDismissible && !dismissing) {
                dismissing = true
                visibleState.value = false
            } else if (!latestDismissible) {
                visibleState.value = true
            }
        },
        dismissDescription = KettuStrings.t("Dismiss"),
        dark = dark,
        sheetHeight = sheetHeight,
        draggable = dismissible,
        dismissOnClickOutside = dismissible,
        colors = sheetColors,
        backdrop = if (useMaterial) windowBackdrop else null,
        material = sheetMaterial,
        showDragHandle = dragHandle != null,
        nestedScrollEnabled = true,
        fullPageOverscroll = false,
        scrollableContent = false,
        leadingButton = leadingButton,
        titleContent = titleContent,
        trailingButton = trailingButton,
    ) {
        HideWithCover()
        BackHandler(enabled = !allowBackDismiss) {
            // Swallow back press while the sheet is marked non-dismissible.
        }
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalInsideCouiTopAppBarSurface provides false,
            LocalCouiContentBackdrop provides null,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nestedScroll(SheetScrollDismissBarrier),
                content = content,
            )
        }
    }
}

private const val COUI_DIALOG_ENTER_DURATION_MS = 250
private val CouiDialogEnterEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

/**
 * Native COUI-Kit bottom-anchored action dialog backed directly by [com.itos.coui.dialog.Dialog].
 * Hidden under [LocalAppCover] without losing state or focus.
 */
@Composable
fun KettuCouiDialog(
    onDismissRequest: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    confirmEnabled: Boolean = true,
    confirmDestructive: Boolean = false,
    dismissLabel: String? = KettuStrings.t("Cancel"),
    onDismissAction: (() -> Unit)? = onDismissRequest,
    neutralLabel: String? = null,
    onNeutralAction: (() -> Unit)? = null,
    placement: CouiDialogPlacement = CouiDialogPlacement.Bottom,
    properties: DialogProperties = DialogProperties(),
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    if (!rememberWindowOpen()) return
    val colors = Palette.colors
    val dark = colors.isDark
    val windowBackdrop = LocalKettuWindowBackdrop.current
    val useMaterial = Build.VERSION.SDK_INT >= 33 && windowBackdrop != null
    val dialogColors = remember(dark, colors.scrim) {
        CouiDialogDefaults.colors(dark).copy(
            dimAmount = colors.scrim.alpha.coerceIn(0f, 1f),
        )
    }
    val dialogMaterial = remember(dark, useMaterial) {
        if (useMaterial) CouiDialogDefaults.material(dark) else null
    }
    val confirmColors = if (confirmDestructive) {
        CouiDialogDefaults.primaryActionColors(colors.dangerStrong)
    } else {
        CouiDialogDefaults.primaryActionColors(colors.control)
    }
    val confirmAction = CouiDialogAction(
        text = confirmLabel,
        onClick = onConfirm,
        enabled = confirmEnabled,
        style = CouiButtonStyle.Primary,
        colors = confirmColors,
    )
    val dismissAction = if (dismissLabel != null && onDismissAction != null) {
        CouiDialogAction(
            text = dismissLabel,
            onClick = onDismissAction,
            style = CouiButtonStyle.Secondary,
        )
    } else {
        null
    }
    val neutralAction = if (neutralLabel != null && onNeutralAction != null) {
        CouiDialogAction(
            text = neutralLabel,
            onClick = onNeutralAction,
            style = CouiButtonStyle.Transparent,
        )
    } else {
        null
    }

    CouiDialog(
        modifier = modifier.takesStrayKeys(),
        onDismissRequest = onDismissRequest,
        confirmAction = confirmAction,
        dark = dark,
        title = title,
        message = message,
        dismissAction = dismissAction,
        neutralAction = neutralAction,
        placement = placement,
        colors = dialogColors,
        material = dialogMaterial,
        backdrop = if (useMaterial) windowBackdrop else null,
        properties = properties,
        themeTint = Color.Unspecified,
        content = {
            HideWithCover()
            if (content != null) {
                val hasHeader = title != null || message != null
                val horizontalPadding = if (hasHeader) {
                    CouiDialogDefaults.contentPadding
                } else {
                    CouiDialogDefaults.buttonEdgePadding
                }
                CompositionLocalProvider(
                    LocalContentColor provides colors.ink2,
                    LocalInsideCouiTopAppBarSurface provides false,
                    LocalCouiContentBackdrop provides null,
                ) {
                    ProvideTextStyle(
                        KettuType.body.copy(
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp,
                            color = colors.ink2,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                    top = if (hasHeader) 0.dp else 20.dp,
                                    bottom = 12.dp,
                                ),
                            content = content,
                        )
                    }
                }
            }
        },
    )
}

/**
 * Native COUI-Kit bottom-anchored dialog supporting arbitrary multi-row [CouiDialogAction] buttons
 * backed directly by [com.itos.coui.dialog.Dialog].
 */
@Composable
fun KettuCouiActionDialog(
    onDismissRequest: () -> Unit,
    actions: List<List<CouiDialogAction>>,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    placement: CouiDialogPlacement = CouiDialogPlacement.Bottom,
    properties: DialogProperties = DialogProperties(),
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    if (!rememberWindowOpen()) return
    val colors = Palette.colors
    val dark = colors.isDark
    val windowBackdrop = LocalKettuWindowBackdrop.current
    val useMaterial = Build.VERSION.SDK_INT >= 33 && windowBackdrop != null
    val dialogColors = remember(dark, colors.scrim) {
        CouiDialogDefaults.colors(dark).copy(
            dimAmount = colors.scrim.alpha.coerceIn(0f, 1f),
        )
    }
    val dialogMaterial = remember(dark, useMaterial) {
        if (useMaterial) CouiDialogDefaults.material(dark) else null
    }

    CouiDialog(
        modifier = modifier.takesStrayKeys(),
        onDismissRequest = onDismissRequest,
        actionRows = actions,
        dark = dark,
        title = title,
        message = message,
        placement = placement,
        colors = dialogColors,
        material = dialogMaterial,
        backdrop = if (useMaterial) windowBackdrop else null,
        properties = properties,
        themeTint = Color.Unspecified,
        content = {
            HideWithCover()
            if (content != null) {
                val hasHeader = title != null || message != null
                val horizontalPadding = if (hasHeader) {
                    CouiDialogDefaults.contentPadding
                } else {
                    CouiDialogDefaults.buttonEdgePadding
                }
                CompositionLocalProvider(
                    LocalContentColor provides colors.ink2,
                    LocalInsideCouiTopAppBarSurface provides false,
                    LocalCouiContentBackdrop provides null,
                ) {
                    ProvideTextStyle(
                        KettuType.body.copy(
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp,
                            color = colors.ink2,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                    top = if (hasHeader) 0.dp else 20.dp,
                                    bottom = 12.dp,
                                ),
                            content = content,
                        )
                    }
                }
            }
        },
    )
}

/**
 * Native COUI-Kit loading dialog backed directly by [com.itos.coui.dialog.LoadingDialog].
 */
@Composable
fun KettuCouiLoadingDialog(
    message: String,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit = {},
    dismissOnClickOutside: Boolean = false,
) {
    if (!rememberWindowOpen() || LocalAppCover.current.hidesWindows) return
    val colors = Palette.colors
    val dark = colors.isDark
    val windowBackdrop = LocalKettuWindowBackdrop.current
    val useMaterial = Build.VERSION.SDK_INT >= 33 && windowBackdrop != null
    val dialogColors = remember(dark, colors.scrim) {
        CouiDialogDefaults.colors(dark).copy(
            dimAmount = colors.scrim.alpha.coerceIn(0f, 1f),
        )
    }
    val dialogMaterial = remember(dark, useMaterial) {
        if (useMaterial) CouiDialogDefaults.material(dark) else null
    }

    CouiLoadingDialog(
        modifier = modifier.takesStrayKeys(),
        visible = true,
        message = message,
        onDismissRequest = onDismissRequest,
        dark = dark,
        colors = dialogColors,
        material = dialogMaterial,
        backdrop = if (useMaterial) windowBackdrop else null,
        dismissOnClickOutside = dismissOnClickOutside,
        themeTint = Color.Unspecified,
    )
}

/**
 * Native COUI-Kit bottom-anchored text input dialog backed directly by
 * [com.itos.coui.dialog.InputDialog].
 */
@Composable
fun KettuCouiInputDialog(
    initialValue: String,
    onDismissRequest: () -> Unit,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    placeholder: String? = null,
    dismissLabel: String = KettuStrings.t("Cancel"),
    allowEmpty: Boolean = true,
    maxLength: Int? = null,
    autoFocus: Boolean = true,
    placement: CouiDialogPlacement = CouiDialogPlacement.Bottom,
    properties: DialogProperties = DialogProperties(),
) {
    if (!rememberWindowOpen() || LocalAppCover.current.hidesWindows) return
    val colors = Palette.colors
    val dark = colors.isDark
    val windowBackdrop = LocalKettuWindowBackdrop.current
    val useMaterial = Build.VERSION.SDK_INT >= 33 && windowBackdrop != null
    val textState = rememberTextFieldState(initialText = initialValue)
    val currentText = textState.text.toString()
    val canConfirm = allowEmpty || currentText.trim().isNotEmpty()
    val dialogColors = remember(dark, colors.scrim) {
        CouiDialogDefaults.colors(dark).copy(
            dimAmount = colors.scrim.alpha.coerceIn(0f, 1f),
        )
    }
    val dialogMaterial = remember(dark, useMaterial) {
        if (useMaterial) CouiDialogDefaults.material(dark) else null
    }
    val inputTransformation = remember(maxLength) {
        maxLength?.let { InputTransformation.maxLength(it) }
    }

    CouiInputDialog(
        modifier = modifier.takesStrayKeys(),
        state = textState,
        onDismissRequest = onDismissRequest,
        confirmAction = CouiDialogAction(
            text = confirmLabel,
            onClick = { onConfirm(textState.text.toString()) },
            enabled = canConfirm,
            style = CouiButtonStyle.Primary,
            colors = CouiDialogDefaults.primaryActionColors(colors.control),
        ),
        dark = dark,
        accent = colors.control,
        clearContentDescription = KettuStrings.t("Clear"),
        title = title,
        message = message,
        placeholder = placeholder,
        dismissAction = CouiDialogAction(
            text = dismissLabel,
            onClick = onDismissRequest,
            style = CouiButtonStyle.Secondary,
        ),
        placement = placement,
        colors = dialogColors,
        material = dialogMaterial,
        backdrop = if (useMaterial) windowBackdrop else null,
        autoFocus = autoFocus,
        properties = properties,
        inputTransformation = inputTransformation,
        themeTint = Color.Unspecified,
    )
}

/** Compose's [androidx.compose.ui.window.Dialog], hidden while something covers Kettu. */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    if (!rememberWindowOpen()) return
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        HideWithCover()
        Box(modifier = Modifier.takesStrayKeys(), propagateMinConstraints = true) { content() }
    }
}

/** Compose's [androidx.compose.ui.window.Popup], hidden while something covers Kettu. */
@Composable
fun Popup(
    alignment: Alignment = Alignment.TopStart,
    offset: IntOffset = IntOffset.Zero,
    onDismissRequest: (() -> Unit)? = null,
    properties: PopupProperties = PopupProperties(),
    content: @Composable () -> Unit,
) {
    if (!rememberWindowOpen()) return
    androidx.compose.ui.window.Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        HideWithCover()
        content()
    }
}

/**
 * Kettu-styled dropdown menu rendered using public COUI-Kit surface primitives, hidden while
 * something covers Kettu without dismissing or losing state.
 */
@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = MenuPopoverShape,
    containerColor: Color = Palette.colors.raised,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 12.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!rememberWindowOpen(expanded)) return

    val colors = Palette.colors
    val dark = colors.isDark
    val density = LocalDensity.current
    val menuBackdrop = rememberCouiWindowBackdrop()
    val useGlass = Build.VERSION.SDK_INT >= 34 && menuBackdrop != null
    val renderer = if (useGlass) {
        remember(menuBackdrop) { runCatching { CouiFloatingRenderer.standalone() }.getOrNull() }
    } else {
        null
    }
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = CouiDialogEnterEasing),
        )
    }
    val offsetXPx = with(density) { offset.x.roundToPx() }
    val offsetYPx = with(density) { offset.y.roundToPx() }
    val edgeMarginPx = with(density) { 12.dp.roundToPx() }
    val positionProvider = remember(offsetXPx, offsetYPx, edgeMarginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                val x = (anchorBounds.left + offsetXPx).coerceIn(edgeMarginPx, maxX)
                val belowY = anchorBounds.bottom + offsetYPx
                val aboveY = anchorBounds.top - popupContentSize.height - offsetYPx
                val maxY = (windowSize.height - popupContentSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                val y = when {
                    belowY + popupContentSize.height <= windowSize.height - edgeMarginPx -> belowY.coerceAtLeast(edgeMarginPx)
                    aboveY >= edgeMarginPx -> aboveY
                    else -> belowY.coerceIn(edgeMarginPx, maxY)
                }
                return IntOffset(x, y)
            }
        }
    }

    val panelBorder = border ?: BorderStroke(
        0.5.dp,
        if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
    )
    val surfaceModifier = if (useGlass && renderer != null && menuBackdrop != null) {
        val blurPx = with(density) { 16.dp.toPx() }
        val glassMat = remember(dark, blurPx) {
            if (dark) {
                CouiFloatingMaterial(
                    firstColor = Color(0xCC242428),
                    firstBlendMode = android.graphics.BlendMode.SRC_OVER,
                    secondColor = Color(0x16FFFFFF),
                    edgeAlpha = 0.30f,
                    innerGlowAlpha = 0.04f,
                    secondBlendMode = android.graphics.BlendMode.OVERLAY,
                    blurRadius = blurPx,
                    strokeType = 2,
                    edgeWidthDp = 1.6f,
                    innerGlowScale = 1.0f,
                )
            } else {
                CouiFloatingMaterial(
                    firstColor = Color(0xEBFFFFFF),
                    firstBlendMode = android.graphics.BlendMode.SRC_OVER,
                    secondColor = Color.Transparent,
                    edgeAlpha = 0.22f,
                    innerGlowAlpha = 0.08f,
                    secondBlendMode = android.graphics.BlendMode.SRC_OVER,
                    blurRadius = blurPx,
                    strokeType = 2,
                    edgeWidthDp = 1.6f,
                    innerGlowScale = 1.0f,
                )
            }
        }
        val glassShadow = remember(dark, density.density) {
            CouiTopAppBarButtonDefaults.shadow(
                dark = dark,
                capsule = false,
                density = density.density,
                contour = true,
                search = false,
                alphaScale = if (dark) 0.55f else 0.75f,
            )
        }
        Modifier.couiGlassPanel(
            backdrop = menuBackdrop,
            renderer = renderer,
            dark = dark,
            shape = CouiMenuDefaults.shape,
            material = glassMat,
            shadow = glassShadow,
            foregroundComposition = true,
        )
    } else {
        Modifier
            .kettuShadow(
                elevation = shadowElevation,
                shape = shape,
                ambientAlphaLight = 0.08f,
                spotAlphaLight = 0.14f,
                ambientAlphaDark = 0.36f,
                spotAlphaDark = 0.56f,
            )
            .clip(shape)
            .background(containerColor.copy(alpha = if (dark) 0.94f else 0.96f), shape)
            .border(panelBorder, shape)
    }

    androidx.compose.ui.window.Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        HideWithCover()
        val progress = enterProgress.value
        val scale = 0.92f + 0.08f * progress
        Box(
            modifier = modifier
                .unclippedAlphaLayer(
                    alpha = progress,
                    scale = scale,
                    outsetDp = 28.dp,
                    transformOrigin = TransformOrigin(0.5f, 0f),
                )
                .widthIn(min = 200.dp, max = 280.dp)
                .heightIn(max = 360.dp)
                .then(surfaceModifier),
        ) {
            Column(
                modifier = Modifier
                    .kettuCouiVerticalScroll(scrollState)
                    .padding(vertical = 6.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.ink) {
                    content()
                }
            }
        }
    }
}
