package sh.kettu.android.ui.common

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.CouiDialogMaterial
import com.itos.coui.dialog.CouiDialogPlacement
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.dialog.InputDialog as CouiInputDialog
import com.itos.coui.dialog.LoadingDialog as CouiLoadingDialog
import com.itos.coui.effect.CouiFloatingMaterial
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiMaterialBlendMode
import com.itos.coui.effect.couiGlassPanel
import com.itos.coui.menu.CouiMenuDefaults
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.sheet.BottomSheet as CouiBottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.sheet.CouiSheetDefaults
import com.itos.coui.topappbar.CouiTopAppBarButtonDefaults
import kotlinx.coroutines.delay
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette

// Sheets, dialogs and menus are windows of their own, above the lock cover drawn in the content,
// so the app uses these instead of Material's: each closes once Kettu locks, as a tap outside would,
// and applies COUI-Kit's surfaces, shapes, materials, and spring motion by default.

/** Whether Kettu is locked. */
val LocalAppLocked = compositionLocalOf { false }

private val DialogCardShape: Shape = CouiDialogDefaults.shape
private val MenuPopoverShape: Shape = CouiMenuDefaults.shape
private const val SHEET_DISMISS_SETTLE_MS = 260L

@Composable
private fun DismissWhenLocked(onDismissRequest: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    LaunchedEffect(Unit) { dismiss() }
}

/** Slim `36×4dp` rounded grabber pill used at the top of Kettu bottom sheets. */
@Composable
fun KettuSheetDragHandle(modifier: Modifier = Modifier) {
    val colors = Palette.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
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
 * Computes the top breathing clearance (in dp) applied to every [ModalBottomSheet] so tall sheets
 * stop comfortably below the status bar and display cutout rather than colliding with system icons.
 */
internal fun computeSheetTopClearanceDp(statusAndCutoutTopDp: Float): Float =
    statusAndCutoutTopDp.coerceAtLeast(24f) + 24f

private fun kettuOverlayMaterial(dark: Boolean): CouiDialogMaterial = if (dark) {
    CouiDialogMaterial(
        mix = Color(0xAD222226),
        blend = Color(0x8A141418),
        blurRadius = 110,
        blendMode = CouiMaterialBlendMode.Overlay,
    )
} else {
    CouiDialogMaterial(
        mix = Color(0xC2FFFFFF),
        blend = Color(0x45F2F2F5),
        blurRadius = 110,
        blendMode = CouiMaterialBlendMode.ColorDodge,
    )
}

/**
 * Kettu-styled bottom sheet backed by COUI-Kit's [CouiBottomSheet] (ColorOS 17 squircle surface,
 * Kawase backdrop blur material on API 33+, spring drag-to-dismiss, and lock-gate dismissal).
 *
 * Wide tablet sheets exceeding [CouiSheetDefaults.maxWidth] (`540.dp`) use a full-width Compose
 * dialog anchored at the bottom with COUI shape, frosted surface, hairline contour, and hardware
 * window blur on API 31+ because [CouiBottomSheet] clamps width internally before `modifier` and
 * `CouiDialogWindow` is `internal` in `coui:17.0.1`.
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
    if (LocalAppLocked.current) {
        DismissWhenLocked(onDismissRequest)
        return
    }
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
            val view = LocalView.current
            val density = LocalDensity.current
            val dimAmount = scrimColor.alpha.coerceIn(0f, 1f)
            LaunchedEffect(view, dimAmount) {
                val window = (view.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    runCatching {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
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
                modifier = Modifier.fillMaxSize(),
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
                        .background(frostedBg, shape)
                        .border(0.5.dp, cardBorder, shape),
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
                            content()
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
                // If the parent kept the sheet composed (e.g. an async guard rejected
                // dismissal), restore visibility so the sheet is never trapped hidden.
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
        modifier = clampedModifier,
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
        BackHandler(enabled = !allowBackDismiss) {
            // Swallow back press while the sheet is marked non-dismissible.
        }
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalInsideCouiTopAppBarSurface provides false,
            LocalCouiContentBackdrop provides null,
        ) {
            content()
        }
    }
}

private const val COUI_DIALOG_ENTER_DURATION_MS = 250
private val CouiDialogEnterEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

/**
 * Native COUI-Kit bottom-anchored action dialog backed directly by [com.itos.coui.dialog.Dialog].
 *
 * Keeps the underlying page sharp (no full-screen `FLAG_BLUR_BEHIND`), applies COUI-Kit's native
 * frosted card material on API 33+ when a window backdrop is available, and uses
 * [CouiDialogPlacement.Bottom] by default.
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
    if (LocalAppLocked.current) {
        DismissWhenLocked(onDismissRequest)
        return
    }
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
        modifier = modifier,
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
    if (LocalAppLocked.current) {
        DismissWhenLocked(onDismissRequest)
        return
    }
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
        modifier = modifier,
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
    if (LocalAppLocked.current) {
        DismissWhenLocked(onDismissRequest)
        return
    }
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
        modifier = modifier,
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
    if (LocalAppLocked.current) {
        DismissWhenLocked(onDismissRequest)
        return
    }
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
        modifier = modifier,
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

/** Compose's [androidx.compose.ui.window.Dialog], closed while Kettu is locked. */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    if (LocalAppLocked.current) {
        DismissWhenLocked(onDismissRequest)
        return
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = properties, content = content)
}

/**
 * Kettu-styled dropdown menu rendered using public COUI-Kit surface primitives
 * ([couiGlassPanel], [CouiMenuDefaults.shape], [rememberCouiWindowBackdrop], Gaussian backdrop
 * blur, spring open animation, capped scrollable height, and edge-safe anchor positioning).
 * Primary action/overflow menus use [KettuCouiMoreMenu] (`com.itos.coui.menu.Menu`) directly;
 * this wrapper ensures every custom-content dropdown also renders as a frosted COUI-Kit menu.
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
    val locked = LocalAppLocked.current
    if (locked && expanded) DismissWhenLocked(onDismissRequest)
    val effectiveExpanded = expanded && !locked
    if (!effectiveExpanded) return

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

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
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
                    .verticalScroll(scrollState)
                    .padding(vertical = 6.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.ink) {
                    content()
                }
            }
        }
    }
}
