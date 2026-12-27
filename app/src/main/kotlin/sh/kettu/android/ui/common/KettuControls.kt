package sh.kettu.android.ui.common

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import com.itos.coui.effect.couiGlassPanel
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.itos.coui.effect.couiButtonFeedback
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonColors
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.checkbox.Checkbox as CouiCheckbox
import com.itos.coui.checkbox.CouiCheckboxDefaults
import com.itos.coui.chip.ChipTab as CouiChipTab
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.progressbar.ProgressBar as CouiProgressBar
import com.itos.coui.radiobutton.CouiRadioButtonDefaults
import com.itos.coui.radiobutton.RadioButton as CouiRadioButton
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.search.CouiSearchBarDefaults
import com.itos.coui.search.SearchBar as CouiSearchBar
import com.itos.coui.search.rememberCouiSearchBarState
import com.itos.coui.segmentbutton.CouiSegmentedControlDefaults
import com.itos.coui.segmentbutton.SegmentedControl as CouiSegmentedControl
import com.itos.coui.shape.CouiShape
import com.itos.coui.slider.CouiSliderDefaults
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.switch.CouiSwitchDefaults
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.textfield.CouiTextFieldDefaults
import com.itos.coui.textfield.TextField as CouiTextField
import com.itos.coui.textfield.UnderlinedTextField as CouiUnderlinedTextField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.tabular
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * COUI-Kit backed switch mapped to Kettu's theme colors.
 *
 * Accessibility:
 * - When placed inside a dedicated toggle row, attach [Modifier.kettuSwitchRow] to the enclosing
 *   row and pass `decorative = true` so TalkBack focuses the entire row as a single switch node
 *   without speaking the title twice.
 * - When used standalone (e.g. inside a card that navigates elsewhere on tap), supply a concise
 *   [label] so TalkBack announces name, on/off state, disabled state, and double-tap toggle action.
 */
@Composable
fun KettuSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
    decorative: Boolean = false,
) {
    val colors = Palette.colors
    val accessibilityModifier = if (decorative) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
            if (!label.isNullOrBlank()) {
                contentDescription = label
            }
            if (!enabled) {
                disabled()
            } else {
                onClick {
                    onCheckedChange(!checked)
                    true
                }
            }
        }
    }
    CouiSwitch(
        modifier = modifier.then(accessibilityModifier),
        checked = checked,
        onCheckedChange = onCheckedChange,
        dark = colors.isDark,
        colors = CouiSwitchDefaults.colors(colors.switchOn, colors.isDark),
        enabled = enabled,
    )
}

/**
 * Turns a row holding a label and a decorative [KettuSwitch] (`decorative = true`) into one merged
 * TalkBack switch target announcing the row's label, on/off state, disabled state, and toggle
 * action without repeating the label.
 */
fun Modifier.kettuSwitchRow(
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
): Modifier = toggleable(
    value = checked,
    enabled = enabled,
    role = Role.Switch,
    onValueChange = onCheckedChange,
)

/** 点阵与呼吸脉冲加载动画的帧率上限（30 fps），避免 120Hz 高刷屏高频重绘耗电。 */
internal const val DOT_ANIMATION_FPS: Int = 30

/** 30 fps 对应的单帧步进间隔（约 33 ms）。 */
internal const val DOT_FRAME_INTERVAL_MS: Long = 33L

/**
 * 将已流逝毫秒数按 [frameIntervalMs]（默认 33 ms）量化，并映射到 `[0f, range)` 周期相位，
 * 确保即使外部时间高频变化，相位也严格锁定在 30 fps 步进。
 */
internal fun quantizedCyclePhase(
    elapsedMs: Long,
    periodMs: Long,
    range: Float = 1f,
    frameIntervalMs: Long = DOT_FRAME_INTERVAL_MS,
): Float {
    if (periodMs <= 0L) return 0f
    val safeElapsed = elapsedMs.coerceAtLeast(0L)
    val snappedMs = if (frameIntervalMs > 1L) {
        (safeElapsed / frameIntervalMs) * frameIntervalMs
    } else {
        safeElapsed
    }
    val mod = snappedMs % periodMs
    return (mod.toDouble() / periodMs.toDouble()).toFloat() * range
}

/**
 * Maps elapsed milliseconds quantized at 30 fps into a triangle wave (`0f -> 1f -> 0f`) reversing
 * every [halfPeriodMs], ideal for draw-phase breathing and skeleton pulse animations.
 */
internal fun quantizedPingPongPhase(
    elapsedMs: Long,
    halfPeriodMs: Long,
    frameIntervalMs: Long = DOT_FRAME_INTERVAL_MS,
): Float {
    if (halfPeriodMs <= 0L) return 0f
    val cycle = quantizedCyclePhase(
        elapsedMs = elapsedMs,
        periodMs = halfPeriodMs * 2L,
        range = 2f,
        frameIntervalMs = frameIntervalMs,
    )
    return if (cycle <= 1f) cycle else (2f - cycle).coerceIn(0f, 1f)
}

/** 查询系统动画时长缩放是否启用；用户关闭动画（`ANIMATOR_DURATION_SCALE <= 0`）时停止动效。 */
internal fun isSystemAnimationEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) > 0f
}.getOrDefault(true)

/**
 * 全局共享的 30 fps 低功耗动画时钟：
 * - 同屏多个点阵/呼吸动画共用单个定时协程，按 33 ms 步进更新；
 * - 无订阅者或页面退到后台时自动停止协程，零后台唤醒；
 * - 在 DrawScope 内读取 [elapsedMs]，跳过 Composable 重组，仅触发 Canvas 重绘。
 */
private object SharedLowFpsClock {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _elapsedMs = mutableLongStateOf(0L)
    private var activeSubscribers = 0
    private var tickerJob: Job? = null

    val elapsedMs: State<Long> get() = _elapsedMs

    fun acquire() {
        activeSubscribers += 1
        if (activeSubscribers == 1 && tickerJob == null) {
            val originMs = SystemClock.uptimeMillis()
            tickerJob = scope.launch {
                while (isActive) {
                    _elapsedMs.longValue = SystemClock.uptimeMillis() - originMs
                    delay(DOT_FRAME_INTERVAL_MS)
                }
            }
        }
    }

    fun release() {
        activeSubscribers = (activeSubscribers - 1).coerceAtLeast(0)
        if (activeSubscribers == 0) {
            tickerJob?.cancel()
            tickerJob = null
        }
    }
}

private val STATIC_ZERO_TIME_STATE: State<Long> = object : State<Long> {
    override val value: Long = 0L
}

/**
 * 订阅 30 fps 共享动画时钟；当 [active] 为 false、系统动画缩放已关闭或页面不在前台时返回静态 0 并不启动轮询。
 */
@Composable
internal fun remember30FpsTimeMsState(active: Boolean): State<Long> {
    val context = LocalContext.current
    val systemAnimEnabled = remember(context) { isSystemAnimationEnabled(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner, active, systemAnimEnabled) {
        if (!active || !systemAnimEnabled) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> lifecycleStarted = true
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> lifecycleStarted = false
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            lifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    val shouldTick = active && systemAnimEnabled && lifecycleStarted
    DisposableEffect(shouldTick) {
        if (!shouldTick) {
            onDispose { }
        } else {
            SharedLowFpsClock.acquire()
            onDispose { SharedLowFpsClock.release() }
        }
    }

    return if (shouldTick) SharedLowFpsClock.elapsedMs else STATIC_ZERO_TIME_STATE
}

/** Kettu 标志性 3×3 狐狸橙九点阵（Agent 回合进行中的动态状态，锁定 30 fps 低功耗重绘）。 */
@Composable
fun DotMatrix(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    color: Color = Palette.colors.fox,
    animated: Boolean = true,
) {
    val context = LocalContext.current
    val animActive = animated && remember(context) { isSystemAnimationEnabled(context) }
    val timeMsState = remember30FpsTimeMsState(active = animActive)

    Canvas(modifier = modifier.size(size)) {
        val phase = if (animActive) {
            quantizedCyclePhase(elapsedMs = timeMsState.value, periodMs = 1100L, range = 1f)
        } else {
            0.5f
        }
        val cell = this.size.minDimension / 3f
        val r = cell * 0.28f
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val idx = row * 3 + col
                val wave = if (animActive) {
                    0.28f + 0.72f * ((sin((phase * 2.0 * PI) - idx * 0.55) + 1.0) / 2.0).toFloat()
                } else {
                    0.75f
                }
                drawCircle(
                    color = color.copy(alpha = wave),
                    radius = r,
                    center = Offset(col * cell + cell / 2f, row * cell + cell / 2f),
                )
            }
        }
    }
}

/** Running 会话行角标：白色小胶囊内三个狐狸橙点轮流亮起（锁定 30 fps 纯 Canvas 重绘），离线时静止为灰色。 */
@Composable
fun TypingDotsCapsule(
    modifier: Modifier = Modifier,
    connected: Boolean = true,
    compact: Boolean = false,
) {
    val colors = Palette.colors
    val context = LocalContext.current
    val animActive = connected && remember(context) { isSystemAnimationEnabled(context) }
    val timeMsState = remember30FpsTimeMsState(active = animActive)

    val dotSize = if (compact) 2.5.dp else 3.dp
    val dotGap = if (compact) 1.5.dp else 2.dp
    val hPad = if (compact) 3.dp else 4.dp
    val vPad = if (compact) 2.dp else 2.5.dp
    val canvasWidth = dotSize * 3 + dotGap * 2

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.card)
            .border(0.5.dp, colors.line, RoundedCornerShape(999.dp))
            .padding(horizontal = hPad, vertical = vPad),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(width = canvasWidth, height = dotSize)) {
            val phase = if (animActive) {
                quantizedCyclePhase(elapsedMs = timeMsState.value, periodMs = 900L, range = 3f)
            } else {
                0f
            }
            val dPx = dotSize.toPx()
            val gapPx = dotGap.toPx()
            val radius = dPx / 2f
            val centerY = this.size.height / 2f
            for (i in 0 until 3) {
                val alpha = when {
                    !connected -> 0.55f
                    !animActive -> 0.75f
                    else -> {
                        val dist = abs(phase - i).let { minOf(it, 3f - it) }
                        (1f - (dist / 1.1f).coerceIn(0f, 1f)) * 0.75f + 0.25f
                    }
                }
                val centerX = radius + i * (dPx + gapPx)
                drawCircle(
                    color = if (connected) colors.fox.copy(alpha = alpha) else colors.faint,
                    radius = radius,
                    center = Offset(centerX, centerY),
                )
            }
        }
    }
}

/** 等待回答的狐狸橙光圈圆点。 */
@Composable
fun AttentionDot(modifier: Modifier = Modifier, size: Dp = 8.dp) {
    val colors = Palette.colors
    Box(
        modifier = modifier
            .size(size + 6.dp)
            .clip(CircleShape)
            .background(colors.attRing),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.attDot),
        )
    }
}

/** 狐狸橙数字角标。 */
@Composable
fun AttentionCountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val colors = Palette.colors
    Box(
        modifier = modifier
            .heightIn(min = 18.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.attDot)
            .padding(horizontal = 5.5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = KettuType.tag.copy(fontWeight = FontWeight.SemiBold).tabular,
            color = Color.White,
        )
    }
}

/** 五种电脑连接状态枚举，与 iOS/桌面端 1:1 对齐。 */
enum class HostLinkVisual { Online, Connecting, Reconnecting, Failed, Offline }

/** 五种电脑连接状态灯（在线绿点 / 连接中蓝脉冲 / 重连中琥珀脉冲 / 失败红点 / 离线灰空心圈，脉冲锁定 30 fps）。 */
@Composable
fun ConnectionStatusDot(
    state: HostLinkVisual,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
) {
    val colors = Palette.colors
    val context = LocalContext.current
    val pulsing = (state == HostLinkVisual.Connecting || state == HostLinkVisual.Reconnecting) &&
        remember(context) { isSystemAnimationEnabled(context) }
    val timeMsState = remember30FpsTimeMsState(active = pulsing)

    Canvas(modifier = modifier.size(size + 6.dp)) {
        val pulse = if (pulsing) {
            val raw = quantizedCyclePhase(elapsedMs = timeMsState.value, periodMs = 1300L, range = 1f)
            FastOutSlowInEasing.transform(raw)
        } else {
            0f
        }
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = size.toPx() / 2f
        when (state) {
            HostLinkVisual.Online -> {
                drawCircle(color = colors.online, radius = r, center = center)
            }
            HostLinkVisual.Connecting -> {
                val c = colors.control
                if (pulsing) {
                    drawCircle(color = c.copy(alpha = (1f - pulse) * 0.45f), radius = r + pulse * r * 1.4f, center = center)
                }
                drawCircle(color = c, radius = r, center = center)
            }
            HostLinkVisual.Reconnecting -> {
                val c = colors.limitWarn
                if (pulsing) {
                    drawCircle(color = c.copy(alpha = (1f - pulse) * 0.45f), radius = r + pulse * r * 1.4f, center = center)
                }
                drawCircle(color = c, radius = r, center = center)
            }
            HostLinkVisual.Failed -> {
                drawCircle(color = colors.dangerStrong, radius = r, center = center)
            }
            HostLinkVisual.Offline -> {
                drawCircle(
                    color = colors.faint,
                    radius = r - 0.8.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }
    }
}

/** Plan 进度环（蓝环 + 3/5）。 */
@Composable
fun PlanProgressRing(
    completed: Int,
    total: Int,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    showLabel: Boolean = true,
) {
    if (total <= 0) return
    val colors = Palette.colors
    val ratio = (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = 2.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = colors.ringTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = if (completed >= total) colors.ok else colors.control,
                startAngle = -90f,
                sweepAngle = 360f * ratio,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        if (showLabel) {
            Text(
                text = "$completed/$total",
                style = KettuType.facts.tabular,
                color = colors.ink3,
            )
        }
    }
}

/** Workflow 分段进度环状态。 */
enum class SegmentStepState { Done, Running, Waiting, Failed, Pending }

/** Workflow 需求分段环（每步一段：绿完成/橙在跑/琥珀等你/红出错/灰未到）。 */
@Composable
fun WorkflowSegmentedRing(
    steps: List<SegmentStepState>,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    strokeWidth: Dp = 3.dp,
) {
    val colors = Palette.colors
    val safeSteps = if (steps.isEmpty()) listOf(SegmentStepState.Pending) else steps
    Canvas(modifier = modifier.size(size)) {
        val sw = strokeWidth.toPx()
        val inset = sw / 2f
        val arcSize = Size(this.size.width - sw, this.size.height - sw)
        val count = safeSteps.size
        val gap = if (count == 1) 0f else minOf(12f, 360f / count * 0.22f)
        val sweep = (360f - gap * count) / count
        safeSteps.forEachIndexed { i, state ->
            val segColor = when (state) {
                SegmentStepState.Done -> colors.ok
                SegmentStepState.Running -> colors.fox
                SegmentStepState.Waiting -> colors.limitWarn
                SegmentStepState.Failed -> colors.dangerStrong
                SegmentStepState.Pending -> colors.ringTrack
            }
            drawArc(
                color = segColor,
                startAngle = -90f + i * (sweep + gap) + gap / 2f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Single or concentric plan-limit rings (outer to inner per window).
 *
 * [ratios] always carry used shares (`0f..1f`) so severity colors stay anchored to usage
 * (`<70%` blue, `70..89%` amber, `>=90%` red). When [showRemaining] is true, the arc sweep
 * reflects the remaining share (`1f - ratio`).
 */
@Composable
fun ConcentricLimitRings(
    ratios: List<Float>,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    strokeWidth: Dp = 4.5.dp,
    ringGap: Dp = 2.5.dp,
    showRemaining: Boolean = false,
) {
    val colors = Palette.colors
    val safeRatios = if (ratios.isEmpty()) listOf(0f) else ratios.take(4)
    Canvas(modifier = modifier.size(size)) {
        val sw = strokeWidth.toPx()
        val gap = ringGap.toPx()
        safeRatios.forEachIndexed { idx, raw ->
            val used = raw.coerceIn(0f, 1f)
            val display = if (showRemaining) (1f - used).coerceIn(0f, 1f) else used
            val inset = sw / 2f + idx * (sw + gap)
            val diameter = this.size.minDimension - inset * 2f
            if (diameter <= 4f) return@forEachIndexed
            val arcColor = when {
                used >= 0.90f -> colors.limitBad
                used >= 0.70f -> colors.limitWarn
                else -> colors.limitOk
            }
            drawArc(
                color = colors.ringTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(diameter, diameter),
                style = Stroke(width = sw),
            )
            if (display > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * display,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(diameter, diameter),
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** The color a context has when [share] of it is used. */
@Composable
internal fun contextColor(share: Float): Color {
    val colors = Palette.colors
    return when {
        share >= 0.95f -> colors.usageRed
        share >= 0.80f -> colors.usageOrange
        share >= 0.50f -> colors.usageBlue
        else -> colors.usageGreen
    }
}

/** 上下文占用四档色饼图（<50% 绿，<80% 蓝，<95% 橙，≥95% 红）。 */
@Composable
fun ContextPie(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val fill = contextColor(clamped)
    Canvas(modifier = modifier.size(size)) {
        drawCircle(color = fill.copy(alpha = 0.20f))
        if (clamped > 0f) {
            drawArc(
                color = fill,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = true,
            )
        }
    }
}

/** Kettu button variants: solid COUI accent blue, ink fill, danger tint, subtle surface, and ghost. */
enum class KettuButtonStyle { Primary, InkFill, Danger, Subtle, Ghost }

@Composable
fun KettuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: KettuButtonStyle = KettuButtonStyle.Primary,
    icon: KettuIcon? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
    loading: Boolean = false,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Center,
) {
    val colors = Palette.colors
    val couiStyle = when (style) {
        KettuButtonStyle.Primary, KettuButtonStyle.InkFill -> CouiButtonStyle.Primary
        KettuButtonStyle.Danger, KettuButtonStyle.Subtle -> CouiButtonStyle.Secondary
        KettuButtonStyle.Ghost -> CouiButtonStyle.Transparent
    }
    val bg = when (style) {
        KettuButtonStyle.Primary -> colors.control
        KettuButtonStyle.InkFill -> colors.inkFill
        KettuButtonStyle.Danger -> colors.dangerTint
        KettuButtonStyle.Subtle -> if (colors.isDark) {
            Color.White.copy(alpha = 0.05f).compositeOver(colors.subtle)
        } else {
            colors.subtle
        }
        KettuButtonStyle.Ghost -> Color.Transparent
    }
    val fg = when (style) {
        KettuButtonStyle.Primary -> Color.White
        KettuButtonStyle.InkFill -> colors.onFill
        KettuButtonStyle.Danger -> colors.dangerStrong
        KettuButtonStyle.Subtle -> colors.ink
        KettuButtonStyle.Ghost -> colors.ink2
    }
    val disabledBg = if (style == KettuButtonStyle.Primary) {
        colors.control.copy(alpha = 0.30f)
    } else {
        bg.copy(alpha = bg.alpha * 0.45f)
    }
    val disabledFg = if (style == KettuButtonStyle.Primary) {
        Color.White.copy(alpha = 0.50f)
    } else {
        fg.copy(alpha = 0.45f)
    }
    val pausedAlpha = answerPauseAlpha()
    val interactive = enabled && !loading && !answersPaused()
    val effectiveBg = if (enabled) bg.copy(alpha = bg.alpha * pausedAlpha) else disabledBg
    val effectiveFg = if (enabled) fg.copy(alpha = fg.alpha * pausedAlpha) else disabledFg
    val couiColors = CouiButtonColors(
        surface = effectiveBg,
        content = effectiveFg,
        disabledSurface = if (enabled) effectiveBg else disabledBg,
        disabledContent = if (enabled) effectiveFg else disabledFg,
    )
    val labelLines = if (LocalWholeButtonLabels.current) Int.MAX_VALUE else maxLines
    val allowMultiLine = labelLines > 1
    val padding = if (compact) {
        PaddingValues(horizontal = 12.dp, vertical = 5.dp)
    } else {
        PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    }
    val resolvedFg = effectiveFg

    CouiButton(
        modifier = modifier.heightIn(min = if (compact) 34.dp else 44.dp),
        onClick = onClick,
        enabled = interactive,
        dark = colors.isDark,
        style = couiStyle,
        colors = couiColors,
        contentPadding = padding,
    ) {
        if (loading) {
            DotMatrix(
                size = if (compact) 13.dp else 15.dp,
                color = resolvedFg,
                animated = true,
            )
            Spacer(Modifier.width(6.dp))
        } else if (icon != null) {
            KettuIconView(
                icon = icon,
                size = if (compact) 15.dp else 18.dp,
                tint = resolvedFg,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = if (compact) KettuType.buttonSmall else KettuType.button,
            color = resolvedFg,
            textAlign = textAlign,
            softWrap = allowMultiLine,
            maxLines = labelLines,
            overflow = if (allowMultiLine) TextOverflow.Clip else TextOverflow.Ellipsis,
        )
    }
}

/**
 * COUI-Kit backed drop-in replacement for Material 3 `TextButton`, styled with transparent
 * [CouiButton] chrome and inheriting [LocalContentColor] from its parent dialog or bar.
 */
@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val colors = Palette.colors
    val contentColor = LocalContentColor.current
    val resolvedColor = if (enabled) contentColor else contentColor.copy(alpha = 0.42f)
    val couiColors = CouiButtonColors(
        surface = Color.Transparent,
        content = contentColor,
        disabledSurface = Color.Transparent,
        disabledContent = contentColor.copy(alpha = 0.42f),
    )
    CouiButton(
        modifier = modifier.heightIn(min = 38.dp),
        onClick = onClick,
        enabled = enabled,
        dark = colors.isDark,
        style = CouiButtonStyle.Transparent,
        colors = couiColors,
        contentPadding = contentPadding,
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedColor) {
            ProvideTextStyle(KettuType.buttonSmall.copy(fontWeight = FontWeight.Medium)) {
                content()
            }
        }
    }
}

/**
 * COUI-Kit backed checkbox. COUI's `Checkbox` is visual-only, so interactive callers pass
 * [onCheckedChange] to attach accessible toggleable semantics; pass `null` when inside a row
 * that already handles clicks.
 */
@Composable
fun KettuCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedColor: Color = Palette.colors.control,
) {
    val colors = Palette.colors
    val couiColors = remember(checkedColor, colors.isDark) {
        CouiCheckboxDefaults.colors(checked = checkedColor, dark = colors.isDark)
    }
    val interactiveModifier = if (onCheckedChange != null) {
        modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Checkbox,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onValueChange = onCheckedChange,
        )
    } else {
        modifier
    }
    CouiCheckbox(
        modifier = interactiveModifier,
        checked = checked,
        enabled = enabled,
        colors = couiColors,
    )
}

/**
 * COUI-Kit backed radio button. COUI's `RadioButton` is visual-only, so interactive callers pass
 * [onClick] to attach accessible selectable semantics; pass `null` when inside a row that
 * already handles clicks.
 */
@Composable
fun KettuRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedColor: Color = Palette.colors.control,
) {
    val colors = Palette.colors
    val couiColors = remember(selectedColor, colors.isDark) {
        CouiRadioButtonDefaults.colors(selected = selectedColor, dark = colors.isDark)
    }
    val interactiveModifier = if (onClick != null) {
        modifier.selectable(
            selected = selected,
            enabled = enabled,
            role = Role.RadioButton,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        )
    } else {
        modifier
    }
    CouiRadioButton(
        modifier = interactiveModifier,
        selected = selected,
        enabled = enabled,
        colors = couiColors,
    )
}

/** COUI-Kit backed continuous/range slider mapped to Kettu's theme colors. */
@Composable
fun KettuSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    showTickMarks: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = Palette.colors
    val sliderColors = remember(colors.control, colors.isDark, enabled) {
        CouiSliderDefaults.colors(
            primary = colors.control,
            dark = colors.isDark,
            enabled = enabled,
        )
    }
    CouiSlider(
        modifier = modifier.fillMaxWidth(),
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        colors = sliderColors,
        dark = colors.isDark,
        valueRange = valueRange,
        steps = steps,
        showTickMarks = showTickMarks,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished ?: {},
    )
}

/**
 * COUI-Kit backed non-interactive linear progress bar. Pass width modifiers without `.height(...)`
 * or `.clip(...)` so the COUI track draws cleanly at [thickness].
 */
@Composable
fun KettuProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    thickness: Dp = 4.dp,
    color: Color = Palette.colors.control,
    trackColor: Color = Palette.colors.subtle,
) {
    val colors = Palette.colors
    val clamped = progress.coerceIn(0f, 1f)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        CouiProgressBar(
            modifier = modifier,
            progress = clamped,
            playing = false,
            bufferedProgress = null,
            onSeek = null,
            enabled = true,
            showConicLight = false,
            expandBackgroundOnPress = false,
            dark = colors.isDark,
            thickness = thickness,
            color = color,
            trackColor = trackColor,
        )
    } else {
        Box(
            modifier = modifier
                .height(thickness)
                .clip(CircleShape)
                .background(trackColor),
        ) {
            if (clamped > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }
    }
}

/**
 * COUI-Kit backed segmented control. When a [backdrop] is available (such as inside a floating
 * `TopAppBarSurface`), uses COUI-Kit's native translucent liquid-glass surface, Kawase blur,
 * spotlight glow, and edge highlight contour.
 */
@Composable
fun <T> KettuSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = true,
    backdrop: CouiBackdrop? = LocalCouiContentBackdrop.current,
    containerColor: Color = Color.Unspecified,
    indicatorColor: Color = Color.Unspecified,
) {
    if (options.isEmpty()) return
    val colors = Palette.colors
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val labels = remember(options) { options.map { it.second } }
    val resolvedBackdrop = if (Build.VERSION.SDK_INT >= 33) backdrop else null
    val resolvedContainer = when {
        containerColor != Color.Unspecified -> containerColor
        resolvedBackdrop != null -> CouiSegmentedControlDefaults.containerColor(colors.isDark)
        else -> colors.subtle
    }
    val resolvedIndicator = when {
        indicatorColor != Color.Unspecified -> indicatorColor
        resolvedBackdrop != null -> CouiSegmentedControlDefaults.indicatorColor(colors.isDark)
        else -> colors.raised
    }

    CouiSegmentedControl(
        modifier = modifier.fillMaxWidth(),
        labels = labels,
        selectedIndex = selectedIndex,
        onSelected = { idx ->
            options.getOrNull(idx)?.first?.let { next ->
                if (next != selected) onSelect(next)
            }
        },
        backdrop = resolvedBackdrop,
        dark = colors.isDark,
        small = small,
        containerColor = resolvedContainer,
        indicatorColor = resolvedIndicator,
    )
}

/**
 * COUI-Kit styled segmented control synchronized continuously to a `HorizontalPager`'s
 * fractional scroll position (`currentPage + currentPageOffsetFraction`).
 *
 * Uses [CouiSegmentedControlDefaults] dimensions, colors, capsule shape, and frosted glass
 * material on API 34+ while tracking horizontal drags frame-by-frame instead of waiting for
 * `settledPage`.
 */
@Composable
fun <T> KettuPagerSegmentedControl(
    options: List<Pair<T, String>>,
    position: () -> Float,
    onSelect: (Int, T) -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    backdrop: CouiBackdrop? = LocalCouiContentBackdrop.current,
    containerColor: Color = Color.Unspecified,
    indicatorColor: Color = Color.Unspecified,
) {
    if (options.isEmpty()) return
    val colors = Palette.colors
    val dark = colors.isDark
    val density = LocalDensity.current
    val resolvedBackdrop = if (Build.VERSION.SDK_INT >= 33) backdrop else null
    val trackHeight = if (small) CouiSegmentedControlDefaults.smallHeight else CouiSegmentedControlDefaults.height
    val innerPad = if (small) 2.dp else 4.dp
    val resolvedContainer = when {
        containerColor != Color.Unspecified -> containerColor
        resolvedBackdrop != null -> CouiSegmentedControlDefaults.containerColor(dark)
        else -> colors.subtle
    }
    val resolvedIndicator = when {
        indicatorColor != Color.Unspecified -> indicatorColor
        resolvedBackdrop != null -> CouiSegmentedControlDefaults.indicatorColor(dark)
        else -> colors.raised
    }
    val renderer = if (Build.VERSION.SDK_INT >= 34 && resolvedBackdrop != null) {
        remember(resolvedBackdrop) { runCatching { CouiFloatingRenderer.standalone() }.getOrNull() }
    } else {
        null
    }
    val trackSurfaceModifier = if (Build.VERSION.SDK_INT >= 34 && resolvedBackdrop != null && renderer != null) {
        val mat = remember(dark) { CouiSegmentedControlDefaults.material(dark) }
        Modifier.couiGlassPanel(
            backdrop = resolvedBackdrop,
            renderer = renderer,
            dark = dark,
            shape = CouiShape(trackHeight / 2f, 2f),
            material = mat,
            foregroundComposition = true,
        )
    } else {
        Modifier
            .clip(CircleShape)
            .background(resolvedContainer)
    }
    val textStyle = CouiSegmentedControlDefaults.textStyle()
    val count = options.size

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .then(trackSurfaceModifier)
            .padding(innerPad),
    ) {
        val totalInnerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val segmentWidthPx = totalInnerWidthPx / count.toFloat()
        val segmentWidthDp = with(density) { segmentWidthPx.toDp() }
        val activePosition = position().coerceIn(0f, (count - 1).toFloat())

        // Sliding white glass pill synced 1:1 with the pager offset
        Box(
            modifier = Modifier
                .offset { IntOffset((segmentWidthPx * activePosition).roundToInt(), 0) }
                .width(segmentWidthDp)
                .fillMaxHeight()
                .kettuShadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientAlphaLight = 0.05f,
                    spotAlphaLight = 0.10f,
                    ambientAlphaDark = 0.20f,
                    spotAlphaDark = 0.34f,
                )
                .clip(CircleShape)
                .background(resolvedIndicator),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { idx, (value, label) ->
                val activeWeight = (1f - kotlin.math.abs(activePosition - idx)).coerceIn(0f, 1f)
                val labelColor = androidx.compose.ui.graphics.lerp(
                    colors.ink2,
                    colors.ink,
                    activeWeight,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(idx, value) },
                        )
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = textStyle.copy(
                            fontWeight = if (activeWeight >= 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Returns extra bottom padding so short [LazyColumn]s (fewer rows than the viewport height)
 * exceed the viewport by 2px and always support elastic overscroll bounce with
 * `rememberCouiOverscrollEffect()`.
 *
 * Strictly fixed-point stable: reads only item sizes, spacing, `beforeContentPadding`, and the
 * caller's [baseBottomPadding], never the returned extra padding itself.
 */
@Composable
fun rememberMinScrollBottomPadding(
    listState: LazyListState,
    baseBottomPadding: Dp,
): Dp {
    val density = LocalDensity.current
    val baseBottomPx = with(density) { baseBottomPadding.roundToPx() }
    val extraPx by remember(listState, baseBottomPx) {
        derivedStateOf {
            val info = listState.layoutInfo
            val items = info.visibleItemsInfo
            if (info.viewportSize.height <= 0 || items.isEmpty() || items.size < info.totalItemsCount) {
                return@derivedStateOf 0
            }
            val itemsHeight = items.sumOf { it.size }
            val spacingHeight = ((items.size - 1).coerceAtLeast(0)) * info.mainAxisItemSpacing
            val naturalHeight = info.beforeContentPadding + itemsHeight + spacingHeight + baseBottomPx
            (info.viewportSize.height - naturalHeight + 2).coerceAtLeast(0)
        }
    }
    return with(density) { extraPx.toDp() }
}

/** COUI Group-style card surface (smooth squircle corners, clean flat surface on grouped canvas). */
@Composable
fun KettuCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = Palette.colors.card,
    borderColor: Color = Color.Unspecified,
    cornerRadius: Dp = 20.dp,
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Palette.colors
    val radii = Palette.radii
    val effectiveRadius = if (radii.hasCustomRadius && cornerRadius == 20.dp) radii.card.dp else cornerRadius
    val shape = CouiShape(effectiveRadius, 2.2f)
    val resolvedBorder = if (borderColor == colors.line) Color.Unspecified else borderColor
    Column(
        modifier = modifier
            .kettuRaised(
                raise = KettuRaise.Card,
                shape = shape,
                fill = backgroundColor,
                borderColor = resolvedBorder,
            )
            .padding(padding),
        content = content,
    )
}

private val AccountAvatarGradientTop = Color(0xFF3B4552)
private val AccountAvatarGradientBottom = Color(0xFF1A212A)

/**
 * Unified circular account avatar: renders a crisp photo when [avatarUrl] is present, backed by
 * Kettu's signature vertical slate gradient with uppercase initial or person glyph and a subtle
 * `0.5.dp` white rim.
 */
@Composable
fun AccountAvatar(
    name: String?,
    avatarUrl: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val initial = name?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
    val rimColor = Color.White.copy(alpha = 0.18f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(AccountAvatarGradientTop, AccountAvatarGradientBottom),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (initial != null) {
            Text(
                text = initial,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        } else {
            KettuIconView(
                icon = KettuIcon.User,
                size = size * 0.46f,
                tint = Color.White,
            )
        }
        AccountAvatarPhoto(
            avatarUrl = avatarUrl,
            contentDescription = name,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(0.5.dp, rimColor, CircleShape),
        )
    }
}

/** Maps a normalized `[0f, 1f]` track fraction to the nearest discrete index in `0 until steps`. */
internal fun stepIndexForFraction(fraction: Float, steps: Int): Int {
    val lastIndex = (steps - 1).coerceAtLeast(1)
    return (fraction.coerceIn(0f, 1f) * lastIndex).roundToInt().coerceIn(0, lastIndex)
}

/** COUI-Kit backed discrete stepped slider. */
@Composable
fun KettuStepSlider(
    value: Int,
    steps: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = Palette.colors
    val safeSteps = steps.coerceAtLeast(2)
    val lastIndex = safeSteps - 1
    val clampedValue = value.coerceIn(0, lastIndex)

    CouiSlider(
        modifier = modifier.fillMaxWidth(),
        value = clampedValue.toFloat(),
        onValueChange = { raw ->
            val next = raw.roundToInt().coerceIn(0, lastIndex)
            if (next != clampedValue) onValueChange(next)
        },
        dark = colors.isDark,
        valueRange = 0f..lastIndex.toFloat(),
        steps = (safeSteps - 2).coerceAtLeast(0),
        showTickMarks = true,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished ?: {},
    )
}

/** COUI Group-aligned section header. */
@Composable
fun KettuSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Palette.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (count != null) "$title  $count" else title,
            style = (if (count != null) KettuType.section.tabular else KettuType.section).copy(fontSize = 13.sp),
            color = colors.ink3,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** 小标签胶囊。 */
@Composable
fun KettuTag(
    text: String,
    color: Color = Palette.colors.info,
    background: Color = Palette.colors.infoTint,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .then(if (borderColor != null) Modifier.border(0.5.dp, borderColor, shape) else Modifier)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = KettuType.tag,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal const val TOAST_DEFAULT_DURATION_MS: Long = 2_600L
internal const val TOAST_ACTION_DURATION_MS: Long = 4_500L
internal const val TOAST_SCREEN_READER_ACTION_MIN_DURATION_MS: Long = 30_000L
internal const val TOAST_SCREEN_READER_TEXT_MIN_DURATION_MS: Long = 6_000L

/**
 * Computes how long a toast stays on screen before auto-dismissing.
 *
 * - Honors `AccessibilityManager.getRecommendedTimeoutMillis` on Android 10+ when longer than the
 *   default duration.
 * - Guarantees at least 30 seconds for actionable toasts (and 6 seconds for plain messages) while
 *   a screen reader is active, including on Android 8–9 where `getRecommendedTimeoutMillis` is
 *   unavailable.
 * - Preserves the 4.5s / 2.6s durations when no screen reader or extended system timeout is set.
 */
internal fun resolveToastDurationMs(
    hasAction: Boolean,
    screenReaderEnabled: Boolean,
    recommendedTimeoutMs: Int? = null,
): Long {
    val baseMs = if (hasAction) TOAST_ACTION_DURATION_MS else TOAST_DEFAULT_DURATION_MS
    val systemMs = recommendedTimeoutMs?.toLong()?.takeIf { it > 0L } ?: baseMs
    val floorMs = when {
        hasAction && screenReaderEnabled -> TOAST_SCREEN_READER_ACTION_MIN_DURATION_MS
        screenReaderEnabled -> TOAST_SCREEN_READER_TEXT_MIN_DURATION_MS
        else -> baseMs
    }
    return maxOf(baseMs, systemMs, floorMs)
}

/** Resolves the auto-dismiss timeout for [toast] using the system [AccessibilityManager]. */
internal fun resolveToastTimeoutMillis(
    context: Context,
    toast: KettuToast,
): Long {
    val hasAction = toast.onAction != null && (toast.actionLabel != null || toast.actsOnTap)
    val baseMs = if (hasAction) TOAST_ACTION_DURATION_MS else TOAST_DEFAULT_DURATION_MS
    val am = runCatching { context.getSystemService(AccessibilityManager::class.java) }.getOrNull()
    val screenReaderEnabled = if (am != null && am.isEnabled) {
        am.isTouchExplorationEnabled || runCatching {
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_SPOKEN).isNotEmpty()
        }.getOrDefault(false)
    } else {
        false
    }
    val recommendedMs = if (am != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val flags = if (hasAction) {
            AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS
        } else {
            AccessibilityManager.FLAG_CONTENT_TEXT
        }
        runCatching { am.getRecommendedTimeoutMillis(baseMs.toInt(), flags) }.getOrNull()
    } else {
        null
    }
    return resolveToastDurationMs(
        hasAction = hasAction,
        screenReaderEnabled = screenReaderEnabled,
        recommendedTimeoutMs = recommendedMs,
    )
}

/** What happened, with Undo or the action it names. */
data class KettuToast(
    val id: Long = System.nanoTime(),
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    /** Whether a tap anywhere on the message does [onAction], instead of putting the message away. */
    val actsOnTap: Boolean = false,
)

/** A dark pill over the bars at the bottom; a pull down puts it away. */
@Composable
fun KettuToastBar(
    toast: KettuToast,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    var pulled by remember(toast.id) { mutableFloatStateOf(0f) }
    var actionTriggered by remember(toast.id) { mutableStateOf(false) }
    val hasAction = toast.actionLabel != null && toast.onAction != null
    val act: () -> Unit = {
        if (!actionTriggered) {
            actionTriggered = true
            onDismiss()
            toast.onAction?.invoke()
        }
    }
    val messageInteractionSource = remember(toast.id) { MutableInteractionSource() }
    val actionInteractionSource = remember(toast.id) { MutableInteractionSource() }
    val shape = CircleShape
    Surface(
        modifier = modifier
            .padding(horizontal = 8.dp)
            .softShadow(shape, Color(0xFF0A1018).copy(alpha = 0.5f), radius = 15.dp, y = 12.dp)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta -> pulled += delta },
                onDragStopped = { velocity ->
                    if (pulled > 24f || velocity > 400f) onDismiss()
                    pulled = 0f
                },
            ),
        shape = shape,
        color = colors.toast,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = if (hasAction) 6.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
        val messageClickLabel = if (toast.actsOnTap && toast.actionLabel != null) {
            toast.actionLabel
        } else {
            KettuStrings.t("Dismiss")
        }
        val messageAction: () -> Unit = if (toast.actsOnTap) act else onDismiss
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .clickable(
                    interactionSource = messageInteractionSource,
                    indication = null,
                    onClickLabel = messageClickLabel,
                    onClick = messageAction,
                )
                .clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = toast.message
                    onClick(label = messageClickLabel) {
                        messageAction()
                        true
                    }
                }
                .heightIn(min = 44.dp)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            SelectionContainer {
                MiddleEllipsisText(
                    toast.message,
                    style = KettuType.body.copy(fontSize = 14.5.sp),
                    color = colors.toastInk,
                    // Two at the usual text size; the largest needs the others.
                    maxLines = 4,
                )
            }
        }
        if (hasAction) {
            val actionLabel = toast.actionLabel!!
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        interactionSource = actionInteractionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = act,
                    )
                    .clearAndSetSemantics {
                        contentDescription = actionLabel
                        role = Role.Button
                        onClick(label = actionLabel) {
                            act()
                            true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .indication(actionInteractionSource, LocalIndication.current)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = KettuType.body.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            }
        }
        }
    }
}

/** External link confirmation dialog displaying the site's favicon, host, and full address. */
@Composable
fun LinkConfirmationDialog(
    url: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Palette.colors
    val parsed = remember(url) { runCatching { java.net.URI(url) }.getOrNull() }
    val rawHost = parsed?.host?.takeIf { it.isNotBlank() }
    val displaySite = remember(rawHost) {
        rawHost?.let { if (it.startsWith("www.", ignoreCase = true)) it.drop(4) else it }
    }
    val lookalikeUser = parsed?.userInfo?.takeIf { it.isNotBlank() }

    KettuCouiDialog(
        onDismissRequest = onDismiss,
        confirmLabel = KettuStrings.t("Open"),
        onConfirm = onConfirm,
        dismissLabel = KettuStrings.t("Cancel"),
        onDismissAction = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.codeBlock),
                    contentAlignment = Alignment.Center,
                ) {
                    SiteIconBadge(
                        url = url,
                        size = 22.dp,
                        cornerRadius = 5.dp,
                        fallbackIcon = KettuIcon.Globe,
                        fallbackTint = colors.ink2,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displaySite ?: KettuStrings.t("Open this link?"),
                        style = KettuType.navTitle,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (displaySite != null) {
                        Text(
                            text = KettuStrings.t("Open this link?"),
                            style = KettuType.facts,
                            color = colors.ink3,
                        )
                    }
                }
            }
            SelectionContainer {
                Text(
                    text = url,
                    style = KettuType.code,
                    color = colors.ink2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.codeBlock)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }
            if (lookalikeUser != null && displaySite != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KettuIconView(icon = KettuIcon.AlertCircle, size = 14.dp, tint = colors.warning)
                    Text(
                        text = KettuStrings.tf("This link goes to %@, not %@.", displaySite, lookalikeUser),
                        style = KettuType.facts,
                        color = colors.warning,
                    )
                }
            }
        }
    }
}

/** COUI-Kit backed underlined text field for dialogs and forms. */
@Composable
fun KettuDialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    name: String = "dialog-field",
) {
    val colors = Palette.colors
    val resolvedMinLines = minLines.coerceAtLeast(1)
    val resolvedMaxLines = if (singleLine) 1 else maxLines.coerceAtLeast(resolvedMinLines)
    CouiUnderlinedTextField(
        modifier = modifier.keepsFocus(name).fillMaxWidth(),
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        clearable = enabled,
        minLines = if (singleLine) 1 else resolvedMinLines,
        maxLines = resolvedMaxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        dark = colors.isDark,
        colors = CouiTextFieldDefaults.underlinedColors(colors.isDark),
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 12.dp),
        placeholder = placeholder.takeIf { it.isNotEmpty() },
    )
}

/** Expands a child past its parent's horizontal padding so edge-to-edge chrome and internal margins align cleanly. */
fun Modifier.bleedHorizontal(padding: Dp): Modifier = this.layout { measurable, constraints ->
    val padPx = padding.roundToPx()
    val widened = constraints.copy(
        minWidth = (constraints.minWidth + padPx * 2).coerceAtLeast(0),
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + padPx * 2 else constraints.maxWidth,
    )
    val placeable = measurable.measure(widened)
    layout(placeable.width - padPx * 2, placeable.height) {
        placeable.place(-padPx, 0)
    }
}

/** COUI-Kit backed rounded form text field for sheets, cards, and settings pages. */
@Composable
fun KettuFormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    supportingText: String? = null,
    mono: Boolean = false,
    secret: Boolean = false,
    isError: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    showBorder: Boolean = false,
    containerColor: Color = Palette.colors.subtle,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    textStyle: TextStyle? = null,
    prefix: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = Palette.colors
    val resolvedMinLines = minLines.coerceAtLeast(1)
    val resolvedMaxLines = if (singleLine) 1 else maxLines.coerceAtLeast(resolvedMinLines)
    val fieldShape = CouiShape(14.dp, 2.2f)
    val borderColor = if (isError) colors.dangerStrong else colors.line
    val baseStyle = textStyle ?: if (mono) KettuType.code else KettuType.body
    val resolvedColor = if (enabled) {
        if (baseStyle.color != Color.Unspecified) baseStyle.color else colors.ink
    } else {
        colors.faint
    }
    val resolvedTextStyle = baseStyle.copy(color = resolvedColor)
    val fieldSurfaceModifier = when {
        showBorder -> Modifier
            .fillMaxWidth()
            .clip(fieldShape)
            .background(containerColor)
            .border(if (isError) 1.dp else 0.5.dp, borderColor, fieldShape)
        containerColor != Color.Transparent -> Modifier
            .fillMaxWidth()
            .clip(fieldShape)
            .background(containerColor)
        else -> Modifier.fillMaxWidth()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = KettuType.tag.copy(fontWeight = FontWeight.Medium),
                color = if (isError) colors.dangerStrong else colors.ink2,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
        CouiTextField(
            modifier = fieldSurfaceModifier,
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            minLines = if (singleLine) 1 else resolvedMinLines,
            maxLines = resolvedMaxLines,
            keyboardOptions = if (secret) {
                secretFieldKeyboardOptions(secret = true, fallbackType = keyboardOptions.keyboardType)
            } else {
                keyboardOptions
            },
            keyboardActions = keyboardActions,
            visualTransformation = if (secret) {
                androidx.compose.ui.text.input.PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            dark = colors.isDark,
            colors = CouiTextFieldDefaults.colors(colors.isDark).copy(
                text = resolvedColor,
                placeholder = colors.faint,
                cursor = colors.control,
                disabled = colors.faint,
            ),
            contentPadding = contentPadding,
            textStyle = resolvedTextStyle,
            placeholder = placeholder.takeIf { it.isNotEmpty() },
            leading = leading,
            prefix = prefix,
            trailing = trailing,
        )
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = KettuType.tag,
                color = if (isError) colors.dangerStrong else colors.ink3,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

/**
 * Shared COUI-Kit [CouiSearchBar]-backed search field with an attached sibling backdrop surface so
 * the bar never self-samples scrolling lists or sheets.
 */
@Composable
fun KettuSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    surfaceColor: Color = Palette.colors.app,
    enabled: Boolean = true,
    initialExpanded: Boolean = false,
    onSearch: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    loading: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Palette.colors
    var expanded by rememberKeptState("search_expanded") { initialExpanded }
    val searchBarState = rememberCouiSearchBarState(expanded || query.isNotEmpty())
    val searchBackdrop = rememberCouiBackdrop()
    val scratchLayer = rememberGraphicsLayer()
    val searchColors = CouiSearchBarDefaults.colors(dark = colors.isDark)

    // Keep the search bar in a fixed composition slot so toggling loading or trailing never recreates focus/IME state.
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            // Record the backdrop color into an offscreen scratch layer without drawing it onto the
            // parent surface, preventing an opaque rectangular patch around the capsule over frosted sheets.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        if (size.width >= 1f && size.height >= 1f) {
                            scratchLayer.record { this@drawWithContent.drawContent() }
                        }
                    }
                    .couiBackdrop(searchBackdrop)
                    .background(surfaceColor),
            )
            CouiSearchBar(
                modifier = Modifier.fillMaxWidth(),
                state = searchBarState,
                query = query,
                onQueryChange = onQueryChange,
                onExpandedChange = { next ->
                    if (!next && onCancel != null) {
                        onCancel()
                    } else {
                        expanded = next
                        if (!next && query.isNotEmpty()) {
                            onQueryChange("")
                        }
                    }
                },
                placeholder = placeholder,
                cancelText = KettuStrings.t("Cancel"),
                clearDescription = KettuStrings.t("Clear"),
                dark = colors.isDark,
                backdrop = searchBackdrop,
                onSearch = onSearch ?: {},
                colors = searchColors,
                enabled = enabled,
            )
        }
        if (loading) {
            Spacer(Modifier.width(8.dp))
            DotMatrix(
                size = 15.dp,
                color = colors.control,
                modifier = if (trailing == null) Modifier.padding(end = 16.dp) else Modifier,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Shared COUI-Kit [CouiChipTab]-backed chip/tab pill used across Market, Artifacts, Routines,
 * and GenUI filter strips. On API 34+, records an attached sibling backdrop when no live content
 * backdrop is provided so [CouiChipTab] renders real ColorOS 17 motion and glass safely.
 */
@Composable
fun KettuChipTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = Palette.colors
    if (Build.VERSION.SDK_INT >= 34) {
        val chipBackdrop = rememberKettuCouiBackdrop(colors.app)
        val renderer = remember(chipBackdrop) {
            runCatching { CouiFloatingRenderer.standalone() }.getOrNull()
        }
        if (renderer != null) {
            val selectedBg = if (danger) colors.dangerTint else Color.Unspecified
            val selectedFg = if (danger) colors.dangerStrong else Color.Unspecified
            val idleFg = if (enabled) colors.ink else colors.faint
            Box(modifier = modifier) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .couiBackdrop(chipBackdrop)
                        .background(colors.app),
                )
                CouiChipTab(
                    selected = selected,
                    onClick = onClick,
                    label = label,
                    backdrop = chipBackdrop,
                    dark = colors.isDark,
                    enabled = enabled,
                    icon = leading,
                    contentColor = idleFg,
                    renderer = renderer,
                    selectedColor = selectedBg,
                    selectedContentColor = selectedFg,
                )
            }
            return
        }
    }

    val shape = CircleShape
    val bg = when {
        selected && danger -> colors.dangerTint
        selected -> colors.primaryBg
        else -> colors.subtle
    }
    val fg = when {
        selected && danger -> colors.dangerStrong
        selected -> colors.primaryInk
        else -> colors.ink2
    }
    Row(
        modifier = modifier
            .heightIn(min = 34.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        leading?.invoke()
        Text(
            text = label,
            style = KettuType.buttonSmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * COUI / Kettu pull-to-refresh container replacing Material 3's circular arc spinner with a
 * floating frosted pill holding Kettu's animated 3×3 [DotMatrix].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KettuPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    indicatorTopPadding: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = Palette.colors
    val pullState = rememberPullToRefreshState()
    val progress = pullState.distanceFraction.coerceIn(0f, 1.35f)
    val visible = isRefreshing || progress > 0.04f
    val pillScale by animateFloatAsState(
        targetValue = when {
            isRefreshing -> 1f
            progress > 0.04f -> (0.72f + 0.28f * progress.coerceAtMost(1f))
            else -> 0.5f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "kettu_ptr_scale",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = when {
            isRefreshing -> 1f
            progress > 0.04f -> (progress * 1.4f).coerceIn(0f, 1f)
            else -> 0f
        },
        animationSpec = tween(durationMillis = 120),
        label = "kettu_ptr_alpha",
    )

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        state = pullState,
        onRefresh = onRefresh,
        modifier = modifier,
        indicator = {
            if (visible) {
                val offsetY = if (isRefreshing) 12.dp else (progress.coerceAtMost(1.1f) * 28f - 16f).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = indicatorTopPadding + offsetY.coerceAtLeast(0.dp))
                        .unclippedAlphaLayer(
                            alpha = pillAlpha,
                            scale = pillScale,
                            outsetDp = 16.dp,
                        )
                        .size(36.dp)
                        .kettuCouiGlassCapsule(shadowElevation = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DotMatrix(
                        size = 14.dp,
                        color = if (isRefreshing || progress >= 1f) colors.control else colors.ink3,
                        animated = isRefreshing,
                    )
                }
            }
        },
        content = content,
    )
}

/**
 * Drop-in replacement for [Modifier.verticalScroll] that wires COUI-Kit's [couiVerticalScroll]
 * (elastic overscroll + paired ColorOS 17 fling physics), falling back to [verticalScroll] with
 * [rememberCouiOverscrollEffect] when [reverseScrolling] is enabled.
 */
@Composable
fun Modifier.kettuCouiVerticalScroll(
    state: ScrollState,
    enabled: Boolean = true,
    reverseScrolling: Boolean = false,
): Modifier = if (!reverseScrolling) {
    clipToBounds().couiVerticalScroll(
        state = state,
        enabled = enabled,
    )
} else {
    clipToBounds().verticalScroll(
        state = state,
        overscrollEffect = rememberCouiOverscrollEffect(),
        enabled = enabled,
        reverseScrolling = true,
    )
}

@Composable
fun Modifier.kettuCouiHorizontalScroll(
    state: ScrollState,
    enabled: Boolean = true,
    reverseScrolling: Boolean = false,
): Modifier = horizontalScroll(
    state = state,
    overscrollEffect = rememberCouiOverscrollEffect(),
    enabled = enabled,
    reverseScrolling = reverseScrolling,
)

/**
 * COUI-Kit backed hairline divider replacing Material 3's `HorizontalDivider` across Kettu screens.
 */
@Composable
fun HorizontalDivider(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") thickness: Dp = 0.5.dp,
    color: Color = Palette.colors.lineSubtle,
) {
    com.itos.coui.layout.Divider(
        modifier = modifier,
        startIndent = 0.dp,
        endIndent = 0.dp,
        color = color,
    )
}

/**
 * Applies COUI-Kit's native [CouiListPressMask] state feedback (`couiButtonFeedback(..., list = true)`)
 * to list rows backed by a [MutableInteractionSource].
 */
@Composable
fun Modifier.kettuCouiListPressFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier = this.couiButtonFeedback(
    dark = Palette.colors.isDark,
    interactionSource = interactionSource,
    enabled = enabled,
    pressFeedback = true,
    list = true,
)
