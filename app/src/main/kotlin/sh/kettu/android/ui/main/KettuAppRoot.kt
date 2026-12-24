package sh.kettu.android.ui.main
import sh.kettu.android.ui.common.ProvideThreadRefs
import sh.kettu.android.ui.common.rememberTopSafeInsetDp
import sh.kettu.android.ui.common.topSafeInsetPadding

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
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
import com.itos.coui.topappbar.CouiTopAppBarSearchState
import com.itos.coui.topappbar.TopAppBarButtonGroup
import com.itos.coui.topappbar.TopAppBarSearch
import com.itos.coui.topappbar.TopAppBarSearchAction
import com.itos.coui.topappbar.TopAppBarSearchButton
import com.itos.coui.topappbar.TopAppBarSurface
import com.itos.coui.topappbar.rememberCouiTopAppBarSearchState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppPhase
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.AppSection
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.NewSessionTarget
import sh.kettu.android.app.SessionPanelKind
import sh.kettu.android.app.SessionRef
import sh.kettu.android.app.YouSubPage
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuProtectedSurface
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.ThemeBackgroundLayer
import sh.kettu.android.theme.toImageVector
import sh.kettu.android.theme.toTabImageVector
import sh.kettu.kit.model.KettuThemeBackgroundRegion
import sh.kettu.android.ui.board.BoardPanelScreen
import sh.kettu.android.ui.board.ModelRequestsPanelScreen
import sh.kettu.android.ui.board.SubSessionsPanelScreen
import sh.kettu.android.ui.bots.BotPanelScreen
import sh.kettu.android.ui.changes.ChangesPanelScreen
import sh.kettu.android.ui.common.AccountAvatar
import sh.kettu.android.ui.common.KettuCouiDialog
import sh.kettu.android.ui.common.ApkInstallDialogHost
import sh.kettu.android.ui.common.AppUpdateDialogHost
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuCard
import sh.kettu.android.ui.common.KettuGlassIconButton
import sh.kettu.android.ui.common.KettuGlassStyle
import sh.kettu.android.ui.common.KettuToastBar
import sh.kettu.android.ui.common.LocalCouiContentBackdrop
import sh.kettu.android.ui.common.LocalInsideCouiTopAppBarSurface
import sh.kettu.android.ui.common.LocalDustCoordinator
import sh.kettu.android.ui.common.LocalKettuHazeState
import sh.kettu.android.ui.common.LocalTopBarOverlayPadding
import sh.kettu.android.ui.common.LocalTopBarScrollReporter
import sh.kettu.android.ui.common.LocalUsageTopBarRefreshState
import sh.kettu.android.ui.common.ModalBottomSheet
import sh.kettu.android.ui.common.PHONE_TOP_BAR_HEIGHT_DP
import sh.kettu.android.ui.common.RowDustHostOverlay
import sh.kettu.android.ui.common.TopBarRefreshActionState
import sh.kettu.android.ui.common.bottomSafeInsetPadding
import sh.kettu.android.ui.common.collectSliceAsState
import sh.kettu.android.ui.common.kettuGlass
import sh.kettu.android.ui.common.kettuHazeSource
import sh.kettu.android.ui.common.kettuPressScale
import sh.kettu.android.ui.common.kettuShadow
import sh.kettu.android.ui.common.unclippedAlphaLayer
import sh.kettu.android.ui.common.rememberDustCoordinator
import sh.kettu.android.ui.common.rememberKettuHazeState
import sh.kettu.android.ui.common.rememberKettuTopBarButtonStyle
import sh.kettu.android.ui.files.FilesPanelScreen
import sh.kettu.android.ui.home.HomeScreen
import sh.kettu.android.ui.hosts.PairingRequestSheetHost
import sh.kettu.android.ui.live.BrowserLiveScreen
import sh.kettu.android.ui.live.ComputerLiveScreen
import sh.kettu.android.ui.live.SurfaceInitialFocus
import sh.kettu.android.ui.live.SurfacesPanelScreen
import sh.kettu.android.ui.newsession.NewSessionScreen
import sh.kettu.android.ui.overview.OverviewDetailScreen
import sh.kettu.android.ui.overview.OverviewScreen
import sh.kettu.android.ui.overview.computeOverviewBlockingBadgeState
import sh.kettu.android.ui.overview.countOverviewBlockingEntries
import sh.kettu.android.ui.overview.resolveScopedHosts
import sh.kettu.android.ui.overview.scopeWaitingEntries
import sh.kettu.android.ui.plugins.PluginPanelScreen
import sh.kettu.android.ui.requests.FloatingRequestBar
import sh.kettu.android.ui.requests.RequestSheetHost
import sh.kettu.android.ui.requests.RequestStoreObserver
import sh.kettu.android.ui.requests.rememberGlobalWaitingEntries
import sh.kettu.android.ui.search.SearchOverlayContent
import sh.kettu.android.ui.search.SearchScreen
import sh.kettu.android.ui.session.LocalSessionActionBridge
import sh.kettu.android.ui.session.SessionActionBridge
import sh.kettu.android.ui.session.SessionScreen
import sh.kettu.android.ui.settings.YouScreen
import sh.kettu.android.ui.settings.YouSubPageScreen
import sh.kettu.android.ui.swarm.SwarmPanelScreen
import sh.kettu.android.ui.welcome.WelcomeScreen
import sh.kettu.android.ui.workbench.SessionWorkbenchArtifactsPane
import sh.kettu.android.ui.workbench.SessionWorkbenchContent
import sh.kettu.android.ui.workbench.SessionWorkbenchSheet
import sh.kettu.android.ui.workbench.WorkbenchPanel
import sh.kettu.android.ui.workbench.WorkbenchSessionAction
import sh.kettu.android.ui.workbench.toSessionPanelKind
import sh.kettu.kit.account.AccountProfile
import sh.kettu.kit.core.KettuJson

private fun emptyBackStacks(): SnapshotStateMap<AppSection, List<AppRoute>> =
    mutableStateMapOf<AppSection, List<AppRoute>>().apply { AppSection.entries.forEach { put(it, emptyList()) } }

/** Each tab's pages, kept for a recreated activity, as after a font size change, and a process death. */
private val BackStacksSaver = Saver<SnapshotStateMap<AppSection, List<AppRoute>>, String>(
    save = { KettuJson.encodeToString<Map<AppSection, List<AppRoute>>>(it.toMap()) },
    restore = { saved ->
        // Pages another build saved and this one can't read start over at each tab's first page.
        val stacks = runCatching { KettuJson.decodeFromString<Map<AppSection, List<AppRoute>>>(saved) }.getOrNull()
        emptyBackStacks().apply { stacks?.let(::putAll) }
    },
)

/**
 * Kettu Android 全局根入口与外壳（1:1 复刻 iOS MainView.swift + TabTopBar.swift + ComputerMenu.swift）。
 * - 统一管理 4-Tab 独立返回栈、`BackHandler` 返回手势与 `app.pendingRoute` 深链路由
 * - 窄屏（Phone < 720dp）：顶部用户头像/电脑胶囊/总览/搜索顶栏 + 底部悬浮毛玻璃 4-Tab 胶囊栏与独立圆形新建按钮
 * - 宽屏（Tablet >= 720dp）：左侧持久化导航列（4-Tab + 电脑列表 + 新建）+ 右侧内容/分屏详情
 * - 全局覆盖层：实色 ComputerMenuCard 菜单、崩溃报告提示横幅、主机操作错误弹窗、悬浮 KettuToastBar、生物识别锁屏遮罩
 */
@Composable
fun KettuAppRoot(
    app: AppModel,
    activity: AppCompatActivity,
) {
    val langVersion = LocalLanguageVersion.current
    val _langGuard = langVersion
    val ui by app.state.collectAsState()
    val accountStatus by app.account.status.collectAsState()
    val crashNotice by app.crashReports.notice.collectAsState()
    val pendingRoute by app.pendingRoute.collectAsState()
    val pendingExternalNav by app.pendingExternalNav.collectAsState()
    val dustCoordinator = rememberDustCoordinator()
    val sessionActionBridge = remember { SessionActionBridge() }
    val colors = Palette.colors

    // 为 4 个主 Tab 各自维护独立的返回栈
    val backStacks = rememberSaveable(saver = BackStacksSaver) { emptyBackStacks() }

    val currentStack = backStacks[ui.section].orEmpty()
    val activeRoute = currentStack.lastOrNull()
    val tabRootInFront = ui.phase == AppPhase.Main && activeRoute == null

    // Keep AppModel synchronized with current back stacks for ExternalNavigationPlanner warm-launch preservation.
    LaunchedEffect(
        ui.section,
        backStacks[AppSection.Sessions],
        backStacks[AppSection.Artifacts],
        backStacks[AppSection.Routines],
        backStacks[AppSection.Usage],
    ) {
        app.updateActiveNavigationSnapshot(backStacks.toMap())
    }

    val routeReadsRequests = ui.phase == AppPhase.Main && (
        tabRootInFront ||
            activeRoute is AppRoute.Project ||
            activeRoute is AppRoute.NoProject ||
            activeRoute is AppRoute.Overview
        )
    RequestStoreObserver(
        app = app,
        isMainPhase = ui.phase == AppPhase.Main,
        readingRequests = routeReadsRequests,
    )

    // 使用 remember 稳定顶层导航回调，避免每次 AppUiState 刷新都生成新 lambda 引发子树重组
    val pushRoute: (AppRoute) -> Unit = remember(app, backStacks) {
        { route: AppRoute ->
            app.setComputerMenuOpen(false)
            val sec = app.state.value.section
            val stack = backStacks[sec].orEmpty()
            if (stack.lastOrNull() != route) {
                backStacks[sec] = stack + route
            }
        }
    }

    val popRouteIfNonEmpty: () -> Boolean = remember(app, backStacks) {
        {
            val sec = app.state.value.section
            val stack = backStacks[sec].orEmpty()
            if (stack.isEmpty()) {
                false
            } else {
                backStacks[sec] = stack.dropLast(1)
                true
            }
        }
    }

    val popRoute: () -> Unit = remember(popRouteIfNonEmpty) {
        {
            popRouteIfNonEmpty()
        }
    }

    val selectSection: (AppSection) -> Unit = remember(app, backStacks) {
        { targetSection: AppSection ->
            app.setComputerMenuOpen(false)
            if (app.state.value.section == targetSection) {
                // 再次点击当前 Tab 返回该 Tab 根目录
                backStacks[targetSection] = emptyList()
            } else {
                app.setSection(targetSection)
            }
        }
    }

    val clearStack: () -> Unit = remember(app, backStacks) {
        {
            val sec = app.state.value.section
            backStacks[sec] = emptyList()
        }
    }

    val replaceStack: (AppSection, List<AppRoute>) -> Unit = remember(app, backStacks) {
        { targetSection: AppSection, stack: List<AppRoute> ->
            app.setComputerMenuOpen(false)
            if (app.state.value.section != targetSection) {
                app.setSection(targetSection)
            }
            backStacks[targetSection] = stack
        }
    }

    var tabletRequestBarVisible by remember { mutableStateOf(false) }

    // Handle contextual external navigation stacks planned by ExternalNavigationPlanner.
    LaunchedEffect(pendingExternalNav?.id) {
        val cmd = pendingExternalNav ?: return@LaunchedEffect
        if (ui.phase == AppPhase.Welcome) {
            app.finishWelcome()
        }
        app.setSection(cmd.section)
        backStacks[cmd.section] = cmd.stack
        app.consumePendingExternalNav()
    }

    // 响应外部深链或通知快捷跳转
    LaunchedEffect(pendingRoute) {
        val target = pendingRoute ?: return@LaunchedEffect
        if (ui.phase == AppPhase.Welcome && target !is AppRoute.Pairing) {
            app.finishWelcome()
        }
        if (target is AppRoute.Session) {
            app.consumePendingRoute()
            app.openExternalSession(target.ref.hostId, target.ref.sessionId)
            return@LaunchedEffect
        }
        if (target is AppRoute.Task) {
            app.consumePendingRoute()
            app.openExternalTask(target.ref.hostId, target.ref.taskId)
            return@LaunchedEffect
        }
        pushRoute(target)
        app.consumePendingRoute()
    }

    // 顶部悬浮 Toast 自动消失（带操作按钮停留 4.5 秒，普通提示停留 2.6 秒）
    LaunchedEffect(ui.toast?.id) {
        val t = ui.toast ?: return@LaunchedEffect
        val durationMs = if (t.actionLabel != null && t.onAction != null) 4500L else 2600L
        delay(durationMs)
        if (app.state.value.toast?.id == t.id) {
            app.dismissToast()
        }
    }

    // Android 14+ 预测性返回手势状态容器：120Hz 拖拽直接写入状态供 graphicsLayer 零重组读取；
    // 松手提交后保留进度直到 PhoneMainShell 重组接管为 Pop 转场并在 SideEffect 中按手势 ID 清理，
    // 防止提前清零在提交当帧触发单帧回弹闪屏。
    val predictiveBackState = remember { PredictiveBackGestureState() }
    val backCancelScope = rememberCoroutineScope()
    var backCancelJob by remember { mutableStateOf<Job?>(null) }

    PredictiveBackHandler(
        enabled = ui.phase == AppPhase.Main && currentStack.isNotEmpty(),
    ) { progressFlow ->
        backCancelJob?.cancel()
        backCancelJob = null
        val gestureId = predictiveBackState.onGestureStart()
        try {
            progressFlow.collect { event ->
                predictiveBackState.onGestureProgress(
                    progress = event.progress,
                    swipeEdge = event.swipeEdge,
                )
            }
            predictiveBackState.onGestureCommit()
            if (!popRouteIfNonEmpty()) {
                predictiveBackState.finishGestureCleanup(gestureId)
            }
        } catch (e: CancellationException) {
            val startProgress = predictiveBackState.progressState.floatValue
            if (startProgress > 0.02f) {
                backCancelJob = backCancelScope.launch {
                    try {
                        animate(
                            initialValue = startProgress,
                            targetValue = 0f,
                            animationSpec = PushPopTransitionSpring,
                        ) { value, _ ->
                            if (predictiveBackState.activeGestureId == gestureId) {
                                predictiveBackState.progressState.floatValue = value.coerceIn(0f, 1f)
                            }
                        }
                    } finally {
                        predictiveBackState.finishGestureCleanup(gestureId)
                    }
                }
            } else {
                predictiveBackState.finishGestureCleanup(gestureId)
            }
            throw e
        }
    }

    LaunchedEffect(ui.section, currentStack) {
        if (backCancelJob?.isActive == true) {
            backCancelJob?.cancel()
            backCancelJob = null
        }
    }

    // Standard back handling on non-home root tabs.
    BackHandler(enabled = ui.phase == AppPhase.Main && currentStack.isEmpty() && ui.section != AppSection.Sessions) {
        app.setSection(AppSection.Sessions)
    }

    CompositionLocalProvider(
        LocalDustCoordinator provides dustCoordinator,
        LocalSessionActionBridge provides sessionActionBridge,
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.app),
    ) {
        if (ui.phase == AppPhase.Welcome) {
            KettuProtectedSurface {
                WelcomeScreen(app = app, activity = activity)
            }
        } else {
            ThemeBackgroundLayer(region = KettuThemeBackgroundRegion.WINDOW)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isTablet = resolveTabletLayoutMode(maxWidth) != TabletLayoutMode.Compact

                if (isTablet) {
                    SideEffect { predictiveBackState.resetImmediate() }
                    TabletMainShell(
                        app = app,
                        activity = activity,
                        availableWidth = maxWidth,
                        section = ui.section,
                        hostFilter = ui.hostFilter,
                        hosts = ui.hosts,
                        profile = accountStatus.accountOrNull?.profile,
                        currentStack = currentStack,
                        sessionActionBridge = sessionActionBridge,
                        onSelectSection = selectSection,
                        onNavigate = pushRoute,
                        onReplaceStack = replaceStack,
                        onBack = popRoute,
                        onClearStack = clearStack,
                        onRequestBarVisibleChanged = { tabletRequestBarVisible = it },
                    )
                } else {
                    SideEffect { tabletRequestBarVisible = false }
                    PhoneMainShell(
                        app = app,
                        activity = activity,
                        section = ui.section,
                        hostFilter = ui.hostFilter,
                        hosts = ui.hosts,
                        showTabBarLabels = ui.showTabBarLabels,
                        profile = accountStatus.accountOrNull?.profile,
                        currentStack = currentStack,
                        predictiveBackState = predictiveBackState,
                        onSelectSection = selectSection,
                        onNavigate = pushRoute,
                        onBack = popRoute,
                    )
                }
            }
        }

        // Global swipeable RequestSheet pager answering pending requests from every paired computer.
        if (ui.phase == AppPhase.Main) {
            RequestSheetHost(
                app = app,
                canStayOpen = tabRootInFront || activeRoute is AppRoute.Overview || tabletRequestBarVisible,
                onNavigate = pushRoute,
            )
        }

        // 全局悬浮 Toast：固定在顶部状态栏下方居中弹出，避免遮挡引导页/配对页底部按钮与软键盘
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .topSafeInsetPadding()
                .padding(top = 10.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedVisibility(
                visible = ui.toast != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
            ) {
                ui.toast?.let { toast ->
                    KettuToastBar(
                        toast = toast,
                        onDismiss = { app.dismissToast() },
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                }
            }
        }

        // 崩溃报告提示横幅（隔离 barHeightDp 订阅，常态无崩溃提示时零监听、零根部重组）
        CrashReportBannerOverlay(
            app = app,
            visible = ui.phase == AppPhase.Main && activeRoute == null && crashNotice,
            tabRootInFront = tabRootInFront,
            onSend = remember(pushRoute) { { pushRoute(AppRoute.PhoneReport(includeCrash = true)) } },
            onDismiss = remember(app) { { app.crashReports.closeNotice() } },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // 全局应用内在线更新对话框（支持下载进度、SHA-256 校验与系统安装权限引导）
        AppUpdateDialogHost(updater = app.updater)

        // Global downloaded APK install action / permission guidance / error dialog host.
        ApkInstallDialogHost(apkInstaller = app.apkInstaller)

        // Global same-account discovery pairing approval sheet above all tabs and overlays.
        PairingRequestSheetHost(app = app, activity = activity)

        // Global host action error alert isolated so host streaming updates never recompose KettuAppRoot.
        HostActionErrorDialogHost(hosts = ui.hosts)

        // Full-screen touch-passthrough dust particle dissolve overlay.
        RowDustHostOverlay(coordinator = dustCoordinator)
    }
    }
}

@Composable
private fun CrashReportBannerOverlay(
    app: AppModel,
    visible: Boolean,
    tabRootInFront: Boolean,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barHeightDp by app.requests.state.collectSliceAsState(visible, tabRootInFront) {
        if (visible && tabRootInFront) it.barHeightDp else 0f
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 86.dp + barHeightDp.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            CrashReportBanner(
                onSend = onSend,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun HostActionErrorDialogHost(hosts: List<HostModel>) {
    val colors = Palette.colors
    // 仅订阅每台主机的 (name, actionError) 切片，避免流式会话刷新触发此弹窗宿主重组
    val hostErrors = hosts.map { host ->
        val slice by host.state.collectSliceAsState { it.name to it.actionError }
        host to slice
    }
    val firstActionError = remember(hostErrors) {
        hostErrors.firstOrNull { !it.second.second.isNullOrBlank() }
    }
    if (firstActionError != null) {
        val (errHost, slice) = firstActionError
        val (errHostName, errMessage) = slice
        KettuCouiDialog(
            onDismissRequest = { errHost.clearActionError() },
            title = errHostName,
            confirmLabel = KettuStrings.t("OK"),
            onConfirm = { errHost.clearActionError() },
            dismissLabel = null,
            onDismissAction = null,
        ) {
            SelectionContainer {
                Text(
                    text = errMessage.orEmpty(),
                    style = KettuType.body,
                    color = colors.ink2,
                )
            }
        }
    }
}

// ============================================================================
// Phone main shell: real 2-layer push/pop parallax + Android 14+ predictive back
// + overlaid scroll-glass top bar + spring-animated sliding tab dock
// ============================================================================

/** 单次手机端 2 层导航转场实例，独占独立 [anim] 与 [visualSource] 防止结束置空时发生单帧回弹闪屏。 */
private class ActivePhoneTransition(
    val id: Int,
    val kind: PhoneTransitionKind,
    val underlay: PhoneNavEntry,
    val overlay: PhoneNavEntry,
    val initialProgress: Float,
) {
    val anim = Animatable(initialProgress)
    val visualSource = PhoneLayerVisualSource.Transition(progressProvider = { anim.value })
}

/** 跨组合保存已稳定导航栈与待提交清理信息，避免在组合体中写入多余 MutableState 触发二次重组。 */
private class PhoneNavSettledState(
    var section: AppSection,
    var stack: List<AppRoute>,
) {
    var transitionCounter: Int = 0
    var pendingCleanupGestureId: Int? = null
    var pendingResetImmediate: Boolean = false
}

private val PushPopTransitionSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 560f,
)

@Composable
private fun PhoneMainShell(
    app: AppModel,
    activity: AppCompatActivity,
    section: AppSection,
    hostFilter: String?,
    hosts: List<HostModel>,
    showTabBarLabels: Boolean,
    profile: AccountProfile?,
    currentStack: List<AppRoute>,
    predictiveBackState: PredictiveBackGestureState,
    onSelectSection: (AppSection) -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onBack: () -> Unit,
) {
    val colors = Palette.colors
    val saveableStateHolder = rememberSaveableStateHolder()

    val settledState = remember { PhoneNavSettledState(section = section, stack = currentStack) }
    var activeTransition by remember { mutableStateOf<ActivePhoneTransition?>(null) }

    // 在 currentStack 变化的同一组合帧同步启动 Push/Pop 转场，避免等待 LaunchedEffect 产生 1 帧闪烁。
    if (section != settledState.section) {
        settledState.section = section
        settledState.stack = currentStack
        settledState.pendingCleanupGestureId = null
        settledState.pendingResetImmediate = true
        activeTransition = null
    } else if (currentStack != settledState.stack) {
        val prevTop = phoneTopNavEntry(section, settledState.stack)
        val nextTop = phoneTopNavEntry(section, currentStack)
        val committedBack = predictiveBackState.pendingCommit
        if (committedBack != null) {
            settledState.pendingCleanupGestureId = committedBack.gestureId
        }
        val transition = if (currentStack.size < settledState.stack.size) {
            val initialProgress = if (committedBack != null) {
                predictiveCommitStartProgress(committedBack.progress, committedBack.swipeEdge)
            } else {
                1f
            }
            ActivePhoneTransition(
                id = ++settledState.transitionCounter,
                kind = PhoneTransitionKind.Pop,
                underlay = nextTop,
                overlay = prevTop,
                initialProgress = initialProgress,
            )
        } else {
            ActivePhoneTransition(
                id = ++settledState.transitionCounter,
                kind = PhoneTransitionKind.Push,
                underlay = prevTop,
                overlay = nextTop,
                initialProgress = 0f,
            )
        }
        // 一次弹出多层路由时，清理中间被跳过页面的已保存状态。
        if (currentStack.size + 1 < settledState.stack.size) {
            for (idx in currentStack.size until settledState.stack.lastIndex) {
                saveableStateHolder.removeState(
                    PhoneNavEntry.Route(section, idx, settledState.stack[idx]).stateKey,
                )
            }
        }
        settledState.stack = currentStack
        activeTransition = transition
    }

    // 组合提交生效后再清理预测性返回手势进度：此时新转场层已绑定 tr.visualSource，不再读取手势进度。
    SideEffect {
        if (settledState.pendingResetImmediate) {
            settledState.pendingResetImmediate = false
            settledState.pendingCleanupGestureId = null
            predictiveBackState.resetImmediate()
        } else {
            val cleanupId = settledState.pendingCleanupGestureId
            if (cleanupId != null) {
                settledState.pendingCleanupGestureId = null
                predictiveBackState.finishGestureCleanup(cleanupId)
            }
        }
    }

    LaunchedEffect(activeTransition?.id) {
        val tr = activeTransition ?: return@LaunchedEffect
        try {
            when (tr.kind) {
                PhoneTransitionKind.Push -> tr.anim.animateTo(
                    targetValue = 1f,
                    animationSpec = PushPopTransitionSpring,
                )
                PhoneTransitionKind.Pop -> tr.anim.animateTo(
                    targetValue = 0f,
                    animationSpec = PushPopTransitionSpring,
                )
            }
            if (tr.kind == PhoneTransitionKind.Pop) {
                saveableStateHolder.removeState(tr.overlay.stateKey)
            }
            // tr.anim.value 已定格在目标端点（Pop 为 0f、Push 为 1f）；即便 Draw 先于下一帧重组执行，
            // 旧图层直接读取 tr.visualSource 也不会再回弹到 progress = 1f 引发闪屏。
            if (activeTransition?.id == tr.id) {
                activeTransition = null
            }
        } catch (e: CancellationException) {
            // 若 Pop 动画被后续导航打断，仍清理已离栈页面的保存状态避免状态滞留。
            if (tr.kind == PhoneTransitionKind.Pop && tr.overlay.stateKey != TAB_ROOT_STATE_KEY) {
                val stillInStack = settledState.stack.indices.any { idx ->
                    PhoneNavEntry.Route(settledState.section, idx, settledState.stack[idx]).stateKey == tr.overlay.stateKey
                }
                if (!stillInStack) {
                    saveableStateHolder.removeState(tr.overlay.stateKey)
                }
            }
            throw e
        }
    }

    val isPredictiveDragging by remember(currentStack, predictiveBackState) {
        derivedStateOf {
            currentStack.isNotEmpty() && shouldShowPredictiveBackLayer(
                progress = predictiveBackState.progressState.floatValue,
                swipeEdge = predictiveBackState.swipeEdgeState.intValue,
            )
        }
    }

    val layers = remember(activeTransition, isPredictiveDragging, section, currentStack, predictiveBackState) {
        val tr = activeTransition
        buildPhoneRenderLayers(
            transitionUnderlay = tr?.underlay,
            transitionOverlay = tr?.overlay,
            transitionVisualSource = tr?.visualSource,
            isPredictiveDragging = isPredictiveDragging,
            section = section,
            currentStack = currentStack,
            predictiveVisualSource = predictiveBackState.visualSource,
        )
    }

    val isDark = colors.isDark
    val density = LocalDensity.current
    val hostView = LocalView.current
    // Match the physical display corner radii on Android 12+ so sliding pages never show sharp 90° edges.
    var overlayCornerRadii by remember(hostView, density) {
        mutableStateOf(resolveDisplayCornerRadii(hostView, density))
    }
    DisposableEffect(hostView, density) {
        val update = {
            val next = resolveDisplayCornerRadii(hostView, density)
            if (next != overlayCornerRadii) overlayCornerRadii = next
        }
        val listener = object : android.view.View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: android.view.View) = update()
            override fun onViewDetachedFromWindow(v: android.view.View) = Unit
        }
        hostView.addOnAttachStateChangeListener(listener)
        hostView.post(update)
        onDispose { hostView.removeOnAttachStateChangeListener(listener) }
    }
    val overlaySlideCornerShape = remember(overlayCornerRadii) {
        RoundedCornerShape(
            topStart = overlayCornerRadii[0],
            bottomStart = overlayCornerRadii[1],
            topEnd = overlayCornerRadii[2],
            bottomEnd = overlayCornerRadii[3],
        )
    }
    // 用普通 Box + onSizeChanged 取代全屏 BoxWithConstraints（SubcomposeLayout），
    // 容器宽度仅在 graphicsLayer 阶段读取，实现零重组测量。
    val containerWidthPxState = remember { mutableFloatStateOf(1f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.app)
            .onSizeChanged { size ->
                val w = size.width.toFloat().coerceAtLeast(1f)
                if (containerWidthPxState.floatValue != w) {
                    containerWidthPxState.floatValue = w
                }
            },
    ) {
        val overlayIsSearch = layers.any {
            it.role == PhoneLayerRole.Overlay && (it.entry as? PhoneNavEntry.Route)?.route == AppRoute.Search
        }
        layers.forEach { layer ->
            val layerIsSearch = (layer.entry as? PhoneNavEntry.Route)?.route == AppRoute.Search

            key(layer.entry.stateKey) {
                // 所有角色保持统一的 graphicsLayer + background 修饰链，避免转场起止瞬间
                // 频繁增删 RenderNode 引发硬件图层与 Haze 背景模糊重绘闪烁。
                // 使用图层自身的 shadowElevation + shape 裁剪渲染阴影，彻底消除直边竖线。
                val layerModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        when (layer.role) {
                            PhoneLayerRole.Active -> {
                                translationX = 0f
                                scaleX = 1f
                                scaleY = 1f
                                alpha = 1f
                                shadowElevation = 0f
                                shape = RectangleShape
                                clip = false
                            }
                            PhoneLayerRole.Underlay -> {
                                if (overlayIsSearch) {
                                    translationX = 0f
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 1f
                                } else {
                                    val v = resolvePhoneLayerVisuals(layer.visualSource, isDark)
                                    translationX = v.underlayOffsetFraction * size.width
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 1f
                                }
                                shadowElevation = 0f
                                shape = RectangleShape
                                clip = false
                            }
                            PhoneLayerRole.Overlay -> {
                                val v = resolvePhoneLayerVisuals(layer.visualSource, isDark)
                                if (layerIsSearch) {
                                    translationX = 0f
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = (1f - v.overlayOffsetFraction).coerceIn(0f, 1f)
                                    shadowElevation = 0f
                                    shape = RectangleShape
                                    clip = false
                                } else {
                                    val offsetPx = v.overlayOffsetFraction * size.width + v.overlayOffsetDp.dp.toPx()
                                    val isInMotion = kotlin.math.abs(offsetPx) > 0.5f || v.overlayScale < 0.999f
                                    val maxShadowAlpha = if (isDark) NAV_EDGE_SHADOW_MAX_ALPHA_DARK else NAV_EDGE_SHADOW_MAX_ALPHA_LIGHT
                                    val shadowStrength = (v.edgeShadowAlpha / maxShadowAlpha).coerceIn(0f, 1f)
                                    translationX = offsetPx
                                    scaleX = v.overlayScale
                                    scaleY = v.overlayScale
                                    alpha = v.overlayAlpha
                                    shape = if (isInMotion) overlaySlideCornerShape else RectangleShape
                                    clip = isInMotion
                                    shadowElevation = if (isInMotion) (if (isDark) 24.dp else 14.dp).toPx() * shadowStrength else 0f
                                    ambientShadowColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f)
                                    spotShadowColor = Color.Black.copy(alpha = if (isDark) 0.65f else 0.22f)
                                }
                            }
                        }
                    }
                    .background(colors.app)

                Box(modifier = layerModifier) {
                    saveableStateHolder.SaveableStateProvider(layer.entry.stateKey) {
                        when (val entry = layer.entry) {
                            is PhoneNavEntry.TabRoot -> PhoneTabRootContent(
                                app = app,
                                section = entry.section,
                                hostFilter = hostFilter,
                                hosts = hosts,
                                showTabBarLabels = showTabBarLabels,
                                profile = profile,
                                saveableStateHolder = saveableStateHolder,
                                onSelectSection = onSelectSection,
                                onNavigate = onNavigate,
                            )
                            is PhoneNavEntry.Route -> RouteDispatcher(
                                app = app,
                                route = entry.route,
                                activity = activity,
                                onBack = onBack,
                                onNavigate = onNavigate,
                            )
                        }
                    }

                    // 转场或侧滑拖拽期间压暗底层页面并屏蔽误触，同样只读取该层专属 visualSource。
                    if (layer.role == PhoneLayerRole.Underlay) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val scrimAlpha = resolvePhoneLayerVisuals(layer.visualSource, isDark).underlayScrimAlpha
                                    if (scrimAlpha > 0.001f) {
                                        drawRect(color = Color.Black.copy(alpha = scrimAlpha))
                                    }
                                }
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent().changes.forEach { it.consume() }
                                        }
                                    }
                                },
                        )
                    }
                }
            }
        }
    }
}

private fun resolveDisplayCornerRadii(
    hostView: android.view.View,
    density: androidx.compose.ui.unit.Density,
): List<Dp> {
    val insets = hostView.rootWindowInsets
    val topLeftPx = insets?.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
    val bottomLeftPx = insets?.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
    val topRightPx = insets?.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
    val bottomRightPx = insets?.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
    return if (topLeftPx > 0 || bottomLeftPx > 0) {
        with(density) {
            listOf(
                topLeftPx.toDp(),
                bottomLeftPx.toDp(),
                (if (topRightPx > 0) topRightPx else topLeftPx).toDp(),
                (if (bottomRightPx > 0) bottomRightPx else bottomLeftPx).toDp(),
            )
        }
    } else {
        listOf(42.dp, 42.dp, 42.dp, 42.dp)
    }
}

private val PhoneTransitionEdgeShadowBrush = Brush.horizontalGradient(
    0f to Color.Transparent,
    0.45f to Color.Black.copy(alpha = 0.14f),
    0.78f to Color.Black.copy(alpha = 0.48f),
    1f to Color.Black,
)

private fun AppSection.tabOrder(): Int = when (this) {
    AppSection.Sessions -> 0
    AppSection.Artifacts -> 1
    AppSection.Routines -> 2
    AppSection.Usage -> 3
}

/**
 * 隔离顶栏磨砂遮罩的 160ms 透明度渐变动画：列表滚过 4dp 阈值时仅重组此纯遮罩层，
 * 不再波及 PhoneTabRootContent、AnimatedContent、列表页或底栏。
 */
@Composable
private fun PhoneTopBarGlassVeil(
    scrolled: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val topBarVeilAlpha by animateFloatAsState(
        targetValue = if (scrolled()) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "phoneTopBarVeil",
    )
    if (topBarVeilAlpha > 0.001f) {
        Box(
            modifier = modifier.kettuGlass(
                shape = RectangleShape,
                style = KettuGlassStyle.Bar,
                alpha = topBarVeilAlpha,
            ),
        )
    }
}

@Composable
private fun PhoneTabRootContent(
    app: AppModel,
    section: AppSection,
    hostFilter: String?,
    hosts: List<HostModel>,
    showTabBarLabels: Boolean,
    profile: AccountProfile?,
    saveableStateHolder: SaveableStateHolder,
    onSelectSection: (AppSection) -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    val colors = Palette.colors
    val hazeState = rememberKettuHazeState()
    val couiBackdrop = rememberCouiBackdrop()
    val usageTopBarRefresh = remember { TopBarRefreshActionState() }
    val topBarScrolledBySection = remember { mutableStateMapOf<AppSection, Boolean>() }
    val keyboard = LocalSoftwareKeyboardController.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchFocusPending by remember { mutableStateOf(false) }
    var searchSubmittedCount by remember { mutableIntStateOf(0) }
    val couiSearchState = if (Build.VERSION.SDK_INT >= 34) {
        rememberCouiTopAppBarSearchState(searchExpanded)
    } else {
        null
    }
    val closeSearch = remember(keyboard) {
        {
            searchExpanded = false
            searchFocusPending = false
            searchQuery = ""
            keyboard?.hide()
            Unit
        }
    }
    BackHandler(enabled = searchExpanded, onBack = closeSearch)
    // 为每个 Tab 记忆化独立的滚动上报回调，避免每次重组新建 lambda 导致子页面 LaunchedEffect 反复取消重启
    val scrollReportersBySection = remember(topBarScrolledBySection) {
        AppSection.entries.associateWith { targetSection ->
            { scrolled: Boolean ->
                if (topBarScrolledBySection[targetSection] != scrolled) {
                    topBarScrolledBySection[targetSection] = scrolled
                }
            }
        }
    }
    val currentScrollReporter = scrollReportersBySection.getValue(section)
    val onOpenYou = remember(onNavigate) { { onNavigate(AppRoute.You) } }
    val onOpenOverview = remember(onNavigate) { { onNavigate(AppRoute.Overview) } }
    val onOpenSearch = remember(onNavigate, couiSearchState) {
        {
            if (couiSearchState != null) {
                searchExpanded = true
                searchFocusPending = true
            } else {
                onNavigate(AppRoute.Search)
            }
        }
    }
    val onNewSession = remember(onNavigate, hostFilter) {
        { onNavigate(AppRoute.NewSession(NewSessionTarget(hostId = hostFilter))) }
    }
    val searchOverlayVisible = couiSearchState != null && searchExpanded

    val statusBarTop = rememberTopSafeInsetDp()
    val topBarOverlayPadding = statusBarTop + PHONE_TOP_BAR_HEIGHT_DP.dp

    CompositionLocalProvider(
        LocalKettuHazeState provides hazeState,
        LocalTopBarOverlayPadding provides topBarOverlayPadding,
        LocalTopBarScrollReporter provides currentScrollReporter,
        LocalUsageTopBarRefreshState provides usageTopBarRefresh,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.app),
        ) {
            // Scrollable primary tab body: sibling to top bar and bottom dock so both COUI-Kit and Haze sample live blur.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .couiBackdrop(couiBackdrop)
                    .background(colors.app)
                    .kettuHazeSource(hazeState),
            ) {
                AnimatedContent(
                    targetState = section,
                    transitionSpec = {
                        val forward = targetState.tabOrder() >= initialState.tabOrder()
                        val direction = if (forward) 1 else -1
                        val enter = fadeIn(
                            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                        ) + slideInHorizontally(
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                            initialOffsetX = { (it * 0.045f * direction).roundToInt() },
                        )
                        val exit = fadeOut(
                            animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                        ) + slideOutHorizontally(
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                            targetOffsetX = { (-it * 0.03f * direction).roundToInt() },
                        )
                        enter togetherWith exit using SizeTransform(clip = false)
                    },
                    label = "primaryTabTransition",
                ) { activeSection ->
                    CompositionLocalProvider(
                        LocalTopBarScrollReporter provides scrollReportersBySection.getValue(activeSection),
                    ) {
                        saveableStateHolder.SaveableStateProvider("tab_content:${activeSection.name}") {
                            PrimarySectionContent(
                                section = activeSection,
                                app = app,
                                onNavigate = onNavigate,
                            )
                        }
                    }
                }

                // In-place search results layer recorded into couiBackdrop so the expanded COUI search bar blurs results live.
                AnimatedVisibility(
                    visible = searchOverlayVisible,
                    enter = fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)),
                ) {
                    SearchOverlayContent(
                        app = app,
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onNavigate = { route ->
                            keyboard?.hide()
                            onNavigate(route)
                        },
                        searchSubmittedCount = searchSubmittedCount,
                        topContentPadding = topBarOverlayPadding + 8.dp,
                        bottomContentPadding = 32.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Provide the content backdrop only to sibling floating chrome outside the recorded body node.
            CompositionLocalProvider(
                LocalCouiContentBackdrop provides couiBackdrop,
                LocalInsideCouiTopAppBarSurface provides true,
            ) {
                // Overlaid floating top bar backed by COUI-Kit progressive blur TopAppBarSurface.
                val topBarVeilAlpha by animateFloatAsState(
                    targetValue = if (topBarScrolledBySection[section] == true || searchExpanded) 1f else 0.78f,
                    animationSpec = tween(durationMillis = 160),
                    label = "phoneTopBarCouiVeil",
                )
                TopAppBarSurface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    backdrop = couiBackdrop,
                    gradientColor = colors.app,
                    backgroundAlpha = topBarVeilAlpha,
                    dark = colors.isDark,
                ) {
                    PhoneUnifiedTopBar(
                        app = app,
                        section = section,
                        hosts = hosts,
                        profile = profile,
                        onOpenYou = onOpenYou,
                        onOpenOverview = onOpenOverview,
                        onOpenSearch = onOpenSearch,
                        onNavigate = onNavigate,
                        searchState = couiSearchState,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        searchFocusPending = searchFocusPending,
                        onSearchFocused = { searchFocusPending = false },
                        onSearchSubmit = {
                            if (searchQuery.trim().isNotEmpty()) {
                                searchSubmittedCount += 1
                            }
                            keyboard?.hide()
                        },
                        onCloseSearch = closeSearch,
                    )
                }

                // Bottom overlay stack: floating RequestBar above the full-width 4+1 COUI-Kit dock.
                AnimatedVisibility(
                    visible = !searchExpanded,
                    enter = fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bottomSafeInsetPadding(minBottomWhenNoNavBar = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FloatingRequestBar(
                            app = app,
                            visible = true,
                        )
                        PhoneFloatingBottomBar(
                            section = section,
                            showLabels = showTabBarLabels,
                            onSelectSection = onSelectSection,
                            onNewSession = onNewSession,
                            couiBackdrop = couiBackdrop,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneUnifiedTopBar(
    app: AppModel,
    section: AppSection,
    hosts: List<HostModel>,
    profile: AccountProfile?,
    onOpenYou: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenSearch: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    searchState: CouiTopAppBarSearchState? = null,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    searchFocusPending: Boolean = false,
    onSearchFocused: () -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    onCloseSearch: () -> Unit = {},
) {
    if (Build.VERSION.SDK_INT >= 34 && searchState != null) {
        val colors = Palette.colors
        val searchStyle = rememberKettuTopBarButtonStyle(
            dark = colors.isDark,
            contentColor = colors.ink,
            search = true,
        )
        val trailingReserve = if (section == AppSection.Artifacts) 56.dp else 104.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .topSafeInsetPadding()
                .height(PHONE_TOP_BAR_HEIGHT_DP.dp)
                .padding(horizontal = 11.dp),
        ) {
            TopAppBarSearch(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PHONE_TOP_BAR_HEIGHT_DP.dp),
                state = searchState,
                style = searchStyle,
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                onSearch = onSearchSubmit,
                placeholder = KettuStrings.t("Search sessions, messages, projects, settings…"),
                focusPending = searchFocusPending,
                onFocused = onSearchFocused,
                endPadding = 0.dp,
                action = { Text(KettuStrings.t("Cancel")) },
                onActionClick = onCloseSearch,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = trailingReserve),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    UserAvatarButton(profile = profile, onClick = onOpenYou)
                    ComputerScopeCapsule(
                        app = app,
                        onNavigate = onNavigate,
                    )
                }
            }

            TopAppBarButtonGroup(
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                TopAppBarSearchAction(state = searchState) {
                    UnclippedSectionActionSwap(section = section) { activeSection ->
                        when (activeSection) {
                            AppSection.Sessions -> OverviewGlassActionButton(
                                app = app,
                                hosts = hosts,
                                onClick = onOpenOverview,
                            )
                            AppSection.Routines -> KettuGlassIconButton(
                                icon = KettuIcon.Plus,
                                contentDescription = KettuStrings.t("New routine"),
                                onClick = { onNavigate(AppRoute.NewRoutine(app.state.value.hostFilter)) },
                                iconSize = 18.dp,
                            )
                            AppSection.Usage -> {
                                val usageRefresh = LocalUsageTopBarRefreshState.current
                                KettuGlassIconButton(
                                    icon = KettuIcon.Refresh,
                                    contentDescription = KettuStrings.t("Refresh"),
                                    onClick = { usageRefresh?.onRefresh?.invoke() },
                                    enabled = usageRefresh?.enabled == true,
                                    loading = usageRefresh?.busy == true,
                                    iconSize = 18.dp,
                                )
                            }
                            AppSection.Artifacts -> Spacer(Modifier.size(0.dp))
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                TopAppBarSearchButton(
                    state = searchState,
                    style = searchStyle,
                    onClick = onOpenSearch,
                    contentDescription = KettuStrings.t("Search"),
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .topSafeInsetPadding()
            .height(PHONE_TOP_BAR_HEIGHT_DP.dp)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Leading user avatar button (opens AppRoute.You)
        UserAvatarButton(profile = profile, onClick = onOpenYou)

        // Computer scope glass capsule (tap -> sheet, long press -> quick menu)
        ComputerScopeCapsule(
            app = app,
            onNavigate = onNavigate,
        )

        Spacer(Modifier.weight(1f))

        // Trailing circular glass action controls (Overview / New routine / Refresh + Search)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // Legacy buttons use 38.dp visual circles inside 48.dp touch slots (5.dp inset/side),
            // so -2.dp yields the canonical 8.dp visual edge-to-edge gap.
            horizontalArrangement = Arrangement.spacedBy((-2).dp),
        ) {
            UnclippedSectionActionSwap(section = section) { activeSection ->
                when (activeSection) {
                    AppSection.Sessions -> OverviewGlassActionButton(
                        app = app,
                        hosts = hosts,
                        onClick = onOpenOverview,
                    )
                    AppSection.Routines -> KettuGlassIconButton(
                        icon = KettuIcon.Plus,
                        contentDescription = KettuStrings.t("New routine"),
                        onClick = { onNavigate(AppRoute.NewRoutine(app.state.value.hostFilter)) },
                        iconSize = 18.dp,
                    )
                    AppSection.Usage -> {
                        val usageRefresh = LocalUsageTopBarRefreshState.current
                        KettuGlassIconButton(
                            icon = KettuIcon.Refresh,
                            contentDescription = KettuStrings.t("Refresh"),
                            onClick = { usageRefresh?.onRefresh?.invoke() },
                            enabled = usageRefresh?.enabled == true,
                            loading = usageRefresh?.busy == true,
                            iconSize = 18.dp,
                        )
                    }
                    AppSection.Artifacts -> Spacer(Modifier.size(0.dp))
                }
            }
            KettuGlassIconButton(
                icon = KettuIcon.Search,
                contentDescription = KettuStrings.t("Search"),
                onClick = onOpenSearch,
                iconSize = 18.dp,
            )
        }
    }
}

/**
 * Cross-fades and scales the trailing top-bar action button inside an expanded offscreen layer
 * (`120px`, matching COUI-Kit's `TopAppBarButtonGroup`), so outer drop shadows and contour glows
 * are never square-clipped while entering or exiting.
 */
@Composable
private fun UnclippedSectionActionSwap(
    section: AppSection,
    modifier: Modifier = Modifier,
    content: @Composable (AppSection) -> Unit,
) {
    val density = LocalDensity.current
    val outsetDp = remember(density.density) { (120f / density.density).dp }
    val transition = updateTransition(targetState = section, label = "topBarSectionAction")
    val activeSections = remember { androidx.compose.runtime.mutableStateListOf<AppSection>() }
    if (section !in activeSections) {
        activeSections.add(section)
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        activeSections.forEach { active ->
            androidx.compose.runtime.key(active) {
                val alpha by transition.animateFloat(
                    transitionSpec = {
                        if (targetState == active) {
                            tween(160, easing = FastOutSlowInEasing)
                        } else {
                            tween(110, easing = FastOutSlowInEasing)
                        }
                    },
                    label = "topBarSectionActionAlpha",
                ) { current -> if (current == active) 1f else 0f }
                val scale by transition.animateFloat(
                    transitionSpec = {
                        if (targetState == active) {
                            tween(180, easing = FastOutSlowInEasing)
                        } else {
                            tween(110, easing = FastOutSlowInEasing)
                        }
                    },
                    label = "topBarSectionActionScale",
                ) { current -> if (current == active) 1f else 0.86f }
                Box(
                    modifier = Modifier.unclippedAlphaLayer(
                        alpha = alpha,
                        scale = scale,
                        outsetDp = outsetDp,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    content(active)
                }
            }
        }
    }
    LaunchedEffect(transition.currentState, transition.targetState) {
        if (transition.currentState == transition.targetState) {
            activeSections.removeAll { it != transition.targetState }
        }
    }
}

@Composable
private fun OverviewGlassActionButton(
    app: AppModel,
    hosts: List<HostModel>,
    onClick: () -> Unit,
    visualSize: Dp = 40.dp,
    touchSize: Dp = 48.dp,
    iconSize: Dp = 18.dp,
) {
    val hostFilter by app.state.collectSliceAsState { it.hostFilter }
    val (_, effectiveHostFilter) = remember(hosts, hostFilter) {
        resolveScopedHosts(hosts, hostFilter) { it.id }
    }
    val (globalWaitingEntries, _) = rememberGlobalWaitingEntries(app)
    val scopedWaitingEntries = remember(globalWaitingEntries, effectiveHostFilter) {
        scopeWaitingEntries(globalWaitingEntries, effectiveHostFilter)
    }
    // Strictly blocking-only orange attention badge: non-blocking deliveries, agentInbox
    // messages, ready items, and unattended failures never inflate or trigger the badge.
    val blockingCount = remember(scopedWaitingEntries) {
        countOverviewBlockingEntries(scopedWaitingEntries)
    }
    val badge = remember(blockingCount) {
        computeOverviewBlockingBadgeState(blockingCount)
    }
    KettuGlassIconButton(
        icon = KettuIcon.Overview,
        contentDescription = KettuStrings.t("Overview"),
        onClick = onClick,
        visualSize = visualSize,
        touchSize = touchSize,
        iconSize = iconSize,
        badgeCount = if (badge.visible) badge.count else 0,
    )
}

@Composable
private fun UserAvatarButton(
    profile: AccountProfile?,
    onClick: () -> Unit,
    visualSize: Dp = 40.dp,
    touchSize: Dp = 48.dp,
) {
    val accountLabel = KettuStrings.t("Account")
    val interactionSource = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    Box(
        modifier = Modifier
            .size(touchSize)
            .semantics {
                contentDescription = accountLabel
                role = Role.Button
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .kettuPressScale(pressedScale = 0.92f, interactionSource = interactionSource)
                .kettuShadow(elevation = 4.dp, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AccountAvatar(
                name = profile?.displayName,
                avatarUrl = profile?.avatarUrl,
                size = visualSize,
                modifier = Modifier.indication(interactionSource = interactionSource, indication = indication),
            )
        }
    }
}

/**
 * Full-width 4+1 COUI-Kit floating bottom bar:
 * - Left: full-remaining-width 4-tab frosted COUI capsule (`CouiCapsuleShape`, `index = 1`)
 * - Right: equal-height 56dp circular accent `+` FAB (`index = 2`)
 * Uses `couiFloatingPair` on API 34+ for authentic COUI glass material, contour glow, and metaball
 * optical pairing, plus COUI press/touch motion, spotlight glow, drag-to-preselect with release
 * commit, `CLOCK_TICK` cross-item haptics, and COUI selected/unselected opacity hierarchy.
 */
@Composable
private fun PhoneFloatingBottomBar(
    section: AppSection,
    showLabels: Boolean,
    onSelectSection: (AppSection) -> Unit,
    onNewSession: () -> Unit,
    modifier: Modifier = Modifier,
    couiBackdrop: CouiBackdrop? = LocalCouiContentBackdrop.current,
) {
    val colors = Palette.colors
    val dark = colors.isDark
    val langVersion = LocalLanguageVersion.current
    val density = LocalDensity.current
    val view = LocalView.current
    val contour = LocalCouiContourGlowEnabled.current

    val tabs = remember(langVersion) {
        listOf(
            Triple(AppSection.Sessions, KettuStrings.t("Sessions"), KettuIcon.Sessions),
            Triple(AppSection.Artifacts, KettuStrings.t("Artifacts"), KettuIcon.Artifacts),
            Triple(AppSection.Routines, KettuStrings.t("Routines"), KettuIcon.Routines),
            Triple(AppSection.Usage, KettuStrings.t("Usage"), KettuIcon.Usage),
        )
    }
    val selectedIndex = tabs.indexOfFirst { it.first == section }.coerceAtLeast(0)
    val currentSelection by rememberUpdatedState(selectedIndex)
    val currentOnSelectSection by rememberUpdatedState(onSelectSection)

    val rawMaterial = CouiNavigationBarDefaults.material(dark)
    val navBlurPx = with(density) { 14.dp.toPx() }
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

    val backdrop = couiBackdrop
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

    // COUI monochrome alpha hierarchy tuned for stroke icons without a permanent selection pill.
    val selectedColor = (if (dark) Color.White else Color.Black).copy(alpha = 230f / 255f)
    val unselectedColor = (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 138f / 255f else 128f / 255f)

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

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .onGloballyPositioned {
                    rowCoordinates = it
                    syncBounds()
                }
                .then(rowSurfaceModifier),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: full-remaining-width 4-tab COUI glass capsule
            CouiFloatingDockNode(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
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
                val itemBounds = remember(tabs.size) { mutableStateMapOf<Int, Rect>() }
                val itemCoordinates = remember(tabs.size) { arrayOfNulls<LayoutCoordinates>(tabs.size) }
                var pending by remember(tabs.size) { mutableStateOf<Int?>(null) }
                val previewSelection = pending ?: selectedIndex
                var menuCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

                fun syncItemBounds() {
                    val menu = menuCoordinates?.takeIf { it.isAttached } ?: return
                    for (i in itemCoordinates.indices) {
                        itemCoordinates[i]?.takeIf { it.isAttached }?.let { node ->
                            itemBounds[i] = menu.localBoundingBoxOf(node, false)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .selectableGroup()
                        .onGloballyPositioned {
                            menuCoordinates = it
                            syncItemBounds()
                        }
                        .pointerInput(tabs.size, view) {
                            var active: PointerId? = null
                            var downItem: Int? = null
                            var hasLeftDownItem = false
                            fun hit(position: Offset): Int? =
                                itemBounds.entries.firstOrNull { it.value.contains(position) }?.key

                            fun finish(position: Offset?) {
                                val target = position?.let {
                                    couiNavigationReleaseTarget(currentSelection, pending, downItem, hit(it))
                                }
                                active = null
                                pending = null
                                downItem = null
                                hasLeftDownItem = false
                                if (target != null) {
                                    currentOnSelectSection(tabs[target].first)
                                }
                            }
                            try {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        if (event.isCouiTouchCancelledLocal()) {
                                            finish(null)
                                            continue
                                        }
                                        val tracked = event.changes.firstOrNull { it.id == active }
                                        val pointer = tracked?.takeIf { it.pressed }
                                            ?: event.changes.firstOrNull { it.pressed }
                                            ?: tracked ?: continue
                                        if (active == null) {
                                            downItem = hit(pointer.position)
                                        } else if (pointer.pressed && pointer.position != pointer.previousPosition) {
                                            hit(pointer.position)?.let { index ->
                                                // Also trigger haptic when sliding back to the starting item after leaving it.
                                                if (index != downItem) hasLeftDownItem = true
                                                if (index != (pending ?: currentSelection)) {
                                                    pending = index
                                                    if (hasLeftDownItem) {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                    }
                                                }
                                            }
                                        }
                                        active = pointer.id
                                        if (!pointer.pressed) finish(pointer.position)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } finally {
                                pending = null
                            }
                        }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, (tabSection, label, icon) ->
                        val isSelected = previewSelection == index
                        val interactionSource = remember(tabSection) { MutableInteractionSource() }
                        val itemContentColor by animateColorAsState(
                            targetValue = if (isSelected) selectedColor else unselectedColor,
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                            label = "couiDockTabTint",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .onGloballyPositioned { node ->
                                    itemCoordinates[index] = node
                                    syncItemBounds()
                                }
                                .semantics(mergeDescendants = true) {
                                    role = Role.Tab
                                    selected = isSelected
                                    onClick {
                                        if (index != currentSelection) currentOnSelectSection(tabSection)
                                        true
                                    }
                                }
                                .onKeyEvent {
                                    if (it.type == KeyEventType.KeyUp &&
                                        (it.key == Key.Enter || it.key == Key.Spacebar)
                                    ) {
                                        if (index != currentSelection) currentOnSelectSection(tabSection)
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .focusable(interactionSource = interactionSource),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .couiNavigationFeedback(dark, interactionSource),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                CouiIcon(
                                    modifier = Modifier.size(if (showLabels) 22.dp else 25.dp),
                                    imageVector = remember(icon, isSelected) { icon.toTabImageVector(isSelected) },
                                    contentDescription = if (showLabels) null else label,
                                    tint = itemContentColor,
                                )
                                if (showLabels) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = label,
                                        color = itemContentColor,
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

            // Right: equal-height 56dp circular accent "+" compose button paired via couiFloatingPair
            val newSessionLabel = KettuStrings.t("New session")
            val fabInteractionSource = remember { MutableInteractionSource() }
            CouiFloatingDockNode(
                modifier = Modifier.size(56.dp),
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
                CouiIcon(
                    modifier = Modifier
                        .fillMaxSize()
                        .couiFabFeedback(dark, fabInteractionSource)
                        .clickable(
                            interactionSource = fabInteractionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onNewSession,
                        )
                        .padding(16.dp),
                    imageVector = remember { KettuIcon.Plus.toImageVector() },
                    contentDescription = newSessionLabel,
                    tint = rightStyle.contentColor,
                )
            }
        }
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

/** Faithful replica of COUI-Kit's internal `couiNavigationReleaseTarget(...)`. */
private fun couiNavigationReleaseTarget(
    selected: Int,
    pending: Int?,
    down: Int?,
    up: Int?,
): Int? {
    if (pending == null) return up?.takeIf { it != selected }
    return if (up != null && up != down) up else pending
}

// ============================================================================
// Tablet adaptive 3-column shell (W1 TabletAdaptiveShell + W3 SessionWorkbenchPane)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabletMainShell(
    app: AppModel,
    activity: AppCompatActivity,
    availableWidth: Dp,
    section: AppSection,
    hostFilter: String?,
    hosts: List<HostModel>,
    profile: AccountProfile?,
    currentStack: List<AppRoute>,
    sessionActionBridge: SessionActionBridge,
    onSelectSection: (AppSection) -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onReplaceStack: (AppSection, List<AppRoute>) -> Unit,
    onBack: () -> Unit,
    onClearStack: () -> Unit,
    onRequestBarVisibleChanged: (Boolean) -> Unit,
) {
    val colors = Palette.colors
    val mode = resolveTabletLayoutMode(availableWidth)
    val workbenchState = rememberTabletWorkbenchState()
    val saveableStateHolder = rememberSaveableStateHolder()

    val topRoute = currentStack.lastOrNull()
    val newSessionRoute = topRoute as? AppRoute.NewSession
    val detailRoute = if (newSessionRoute != null) {
        currentStack.dropLast(1).lastOrNull()
    } else {
        topRoute
    }

    val showingYouSidebar = detailRoute is AppRoute.You ||
        detailRoute is AppRoute.YouPage ||
        detailRoute is AppRoute.Language ||
        detailRoute is AppRoute.ThemeLibrary

    val isFullScreenArtifact = detailRoute is AppRoute.Artifact || detailRoute is AppRoute.RemoteDesktop
    val hasDetailRoute = detailRoute != null

    val activeSessionRef = when (detailRoute) {
        is AppRoute.Session -> detailRoute.ref
        is AppRoute.RoutineRun -> SessionRef(detailRoute.runRef.hostId, detailRoute.runRef.sessionId)
        else -> null
    }

    val column3Context: TabletColumn3Context = when (detailRoute) {
        is AppRoute.Session -> {
            val host = app.hostById(detailRoute.ref.hostId)
            val summary = host?.sessionSummary(detailRoute.ref.sessionId)
            TabletColumn3Context.Session(
                ref = detailRoute.ref,
                title = summary?.title,
                waitingRequestCount = summary?.permissionCount ?: 0,
            )
        }
        is AppRoute.RoutineRun -> {
            val ref = SessionRef(detailRoute.runRef.hostId, detailRoute.runRef.sessionId)
            val host = app.hostById(ref.hostId)
            val summary = host?.sessionSummary(ref.sessionId)
            TabletColumn3Context.Session(
                ref = ref,
                title = detailRoute.runRef.routineName.ifBlank { summary?.title.orEmpty() },
                waitingRequestCount = summary?.permissionCount ?: 0,
            )
        }
        is AppRoute.BotPage -> {
            val botHost = app.hostById(detailRoute.hostId)
            val botState = botHost?.let { h -> key(h.id, h.state) { h.state.collectAsState().value } }
            val botName = botState?.bot(detailRoute.botId)?.name
            TabletColumn3Context.Bot(
                hostId = detailRoute.hostId,
                botId = detailRoute.botId,
                name = botName,
                hostName = botState?.name,
            )
        }
        is AppRoute.BotChat -> {
            val botHost = app.hostById(detailRoute.hostId)
            val botState = botHost?.let { h -> key(h.id, h.state) { h.state.collectAsState().value } }
            val botName = botState?.bot(detailRoute.botId)?.name
            TabletColumn3Context.Bot(
                hostId = detailRoute.hostId,
                botId = detailRoute.botId,
                name = botName,
                hostName = botState?.name,
            )
        }
        is AppRoute.Overview -> TabletColumn3Context.None
        else -> TabletColumn3Context.None
    }

    val showDockedColumn3 = shouldDockTabletColumn3(mode, isFullScreenArtifact) &&
        workbenchState.isOpen &&
        column3Context !is TabletColumn3Context.None
    val showsDockedSidebar = shouldDockTabletSidebar(
        mode = mode,
        sidebarOpenWide = workbenchState.sidebarOpenWide,
        column3DockedOpen = showDockedColumn3,
        isFullScreenArtifact = isFullScreenArtifact,
    )
    val showsPrimaryInDetail = shouldShowPrimaryInDetail(
        hasDetailRoute = hasDetailRoute,
        showsDockedSidebar = showsDockedSidebar,
        selectedSection = section,
    )
    val sidebarShowsYou = showingYouSidebar && showsDockedSidebar
    val showMediumDrawer = mode == TabletLayoutMode.Medium && workbenchState.sidebarOpenMedium
    val effectiveDetailStack = if (newSessionRoute != null) currentStack.dropLast(1) else currentStack
    val detailHasBack = if (sidebarShowsYou) {
        detailRoute is AppRoute.Language || detailRoute is AppRoute.ThemeLibrary
    } else {
        effectiveDetailStack.size > 1
    }

    SideEffect {
        val requestBarShown = !isFullScreenArtifact && (
            (showsDockedSidebar && !sidebarShowsYou) ||
                showsPrimaryInDetail ||
                (showMediumDrawer && hasDetailRoute)
            )
        onRequestBarVisibleChanged(requestBarShown)
    }

    val closeYouFlow: () -> Unit = remember(section, currentStack, onReplaceStack, onClearStack) {
        {
            val youIndex = currentStack.indexOfLast { it is AppRoute.You }
            if (youIndex >= 0) {
                onReplaceStack(section, currentStack.take(youIndex))
            } else {
                onClearStack()
            }
        }
    }

    val selectSectionFromSidebar: (AppSection) -> Unit = remember(
        section,
        onSelectSection,
        onReplaceStack,
        workbenchState,
        mode,
    ) {
        { targetSection ->
            if (targetSection == section) {
                onReplaceStack(targetSection, emptyList())
            } else {
                onSelectSection(targetSection)
            }
            workbenchState.closeSidebarIfMedium(mode)
        }
    }

    val navigateFromSidebar: (AppRoute) -> Unit = remember(
        section,
        currentStack,
        sidebarShowsYou,
        onReplaceStack,
        workbenchState,
        mode,
    ) {
        { route ->
            val targetSection = if (sidebarShowsYou || route is AppRoute.You || route is AppRoute.NewSession) {
                section
            } else {
                AppSection.Sessions
            }
            val baseStack = if (targetSection == section) currentStack else emptyList()
            val nextStack = resolveTabletSidebarNavigationStack(
                currentStack = baseStack,
                route = route,
                sidebarShowsYou = sidebarShowsYou,
            )
            onReplaceStack(targetSection, nextStack)
            workbenchState.closeSidebarIfMedium(mode)
        }
    }

    val openNewSession: () -> Unit = remember(onNavigate, hostFilter) {
        { onNavigate(AppRoute.NewSession(NewSessionTarget(hostId = hostFilter))) }
    }

    val openNewSessionFromSidebar: () -> Unit = remember(openNewSession, workbenchState, mode) {
        {
            workbenchState.closeSidebarIfMedium(mode)
            openNewSession()
        }
    }

    // Intercept system back for tablet overlays (lowest to highest priority).
    BackHandler(enabled = mode == TabletLayoutMode.Medium && workbenchState.isOpen && column3Context !is TabletColumn3Context.None) {
        workbenchState.close()
    }
    BackHandler(enabled = showMediumDrawer) {
        workbenchState.sidebarOpenMedium = false
    }
    BackHandler(enabled = workbenchState.shortcutsSheetOpen) {
        workbenchState.closeShortcuts()
    }

    val shortcutHandlers = remember(
        openNewSession,
        onNavigate,
        onBack,
        workbenchState,
        mode,
        activeSessionRef,
        sessionActionBridge,
    ) {
        TabletKeyboardShortcutHandlers(
            newSession = openNewSession,
            search = { onNavigate(AppRoute.Search) },
            openYou = {
                if (canDockTwoColumns(mode)) {
                    workbenchState.setSidebarOpen(mode, true)
                }
                onNavigate(AppRoute.You)
            },
            goBack = onBack,
            closeOrLeave = {
                when {
                    workbenchState.shortcutsSheetOpen -> workbenchState.closeShortcuts()
                    mode == TabletLayoutMode.Medium && workbenchState.sidebarOpenMedium -> workbenchState.sidebarOpenMedium = false
                    workbenchState.isOpen -> workbenchState.close()
                    else -> onBack()
                }
            },
            stopActiveSession = {
                if (workbenchState.shortcutsSheetOpen) {
                    workbenchState.closeShortcuts()
                } else {
                    sessionActionBridge.stopTurn?.invoke()
                }
            },
            findInSession = { sessionActionBridge.openFind?.invoke() },
            jumpToMessage = { sessionActionBridge.openOutline?.invoke() },
            toggleSideChat = { sessionActionBridge.openSideChat?.invoke() },
            toggleTerminal = {
                if (activeSessionRef != null) {
                    if (workbenchState.isOpen && workbenchState.selectedPanel == SessionPanelKind.Terminal) {
                        workbenchState.close()
                    } else {
                        workbenchState.open(SessionPanelKind.Terminal)
                    }
                }
            },
            newTerminal = {
                if (activeSessionRef != null) {
                    workbenchState.open(SessionPanelKind.Terminal)
                }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        TabletAdaptiveShell(
            availableWidth = availableWidth,
            selectedSection = section,
            hasDetailRoute = hasDetailRoute,
            detailHasBack = detailHasBack,
            onSelectSection = selectSectionFromSidebar,
            onNewSession = openNewSession,
            isFullScreenArtifact = isFullScreenArtifact,
            showingYouSidebar = showingYouSidebar,
            column3Context = column3Context,
            workbenchState = workbenchState,
            workbenchAttention = (column3Context as? TabletColumn3Context.Session)?.waitingRequestCount?.let { it > 0 } == true,
            shortcutHandlers = shortcutHandlers,
            onSideChat = { sessionActionBridge.openSideChat?.invoke() },
            onOutline = { sessionActionBridge.openOutline?.invoke() },
            onFindInSession = { sessionActionBridge.openFind?.invoke() },
            onSessionInfo = { sessionActionBridge.openSessionInfo?.invoke() },
            sidebarRequestBar = {
                FloatingRequestBar(app = app, visible = true)
            },
            sidebarContent = {
                if (sidebarShowsYou) {
                    YouScreen(
                        app = app,
                        activity = activity,
                        onBack = closeYouFlow,
                        onNavigate = navigateFromSidebar,
                    )
                } else {
                    TabletSidebarPane(
                        app = app,
                        selectedSection = section,
                        hosts = hosts,
                        profile = profile,
                        saveableStateHolder = saveableStateHolder,
                        onSelectSection = selectSectionFromSidebar,
                        onNewSession = openNewSessionFromSidebar,
                        onNavigate = navigateFromSidebar,
                    )
                }
            },
            primaryDetailContent = {
                TabletPrimarySectionPane(
                    app = app,
                    section = section,
                    hosts = hosts,
                    profile = profile,
                    saveableStateHolder = saveableStateHolder,
                    stateKeyPrefix = "tablet_primary",
                    showsDockedSidebar = showsDockedSidebar,
                    showRequestBar = !showsDockedSidebar,
                    onNewSession = openNewSession,
                    onNavigate = onNavigate,
                )
            },
            detailContent = {
                when (detailRoute) {
                    null -> Unit
                    is AppRoute.You -> if (showsDockedSidebar) {
                        YouSubPageScreen(
                            app = app,
                            activity = activity,
                            page = YouSubPage.Account,
                            onBack = closeYouFlow,
                            onNavigate = onNavigate,
                        )
                    } else {
                        YouScreen(
                            app = app,
                            activity = activity,
                            onBack = onBack,
                            onNavigate = onNavigate,
                        )
                    }
                    else -> RouteDispatcher(
                        app = app,
                        route = detailRoute,
                        activity = activity,
                        onBack = onBack,
                        onNavigate = onNavigate,
                    )
                }
            },
            workbenchGridContent = { ref, onOpenPanel ->
                val host = app.hostById(ref.hostId)
                if (host != null) {
                    val summary = host.sessionSummary(ref.sessionId)
                    val title = summary?.title?.takeIf { it.isNotBlank() } ?: KettuStrings.t("Session")
                    SessionWorkbenchContent(
                        app = app,
                        host = host,
                        sessionRef = ref,
                        title = title,
                        showHeader = false,
                        onSelectPanel = { panel ->
                            when (panel) {
                                is WorkbenchPanel.PluginPanel -> workbenchState.openPluginPanel(panel.panelId)
                                else -> panel.toSessionPanelKind()?.let(onOpenPanel)
                            }
                        },
                        onSelectAction = { action -> dispatchWorkbenchSessionAction(action, sessionActionBridge) },
                        onOpenMarketplace = { onNavigate(AppRoute.Marketplace(host.id)) },
                        onClose = { workbenchState.close() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            },
            workbenchPanelContent = { ref, panelKind ->
                val host = app.hostById(ref.hostId)
                if (host != null) {
                    val hostUi by host.state.collectAsState()
                    val summary = host.sessionSummary(ref.sessionId)
                    val sessionModel = remember(host.id, ref.sessionId) { host.sessionModel(ref.sessionId) }
                    val sessionUi by sessionModel.state.collectAsState()
                    val projectPath = summary?.folder
                        ?: sessionUi.sessionView?.projectPath
                        ?: hostUi.projects.firstOrNull()?.path
                        ?: ""
                    val backToGrid = { workbenchState.backToGrid() }
                    when (panelKind) {
                        SessionPanelKind.Files -> FilesPanelScreen(
                            app = app,
                            host = host,
                            projectPath = projectPath,
                            onBack = backToGrid,
                            onNavigate = onNavigate,
                            sessionRef = ref,
                            embedded = true,
                        )
                        SessionPanelKind.Changes -> ChangesPanelScreen(
                            app = app,
                            host = host,
                            projectPath = projectPath,
                            onBack = backToGrid,
                            onNavigate = onNavigate,
                            sessionRef = ref,
                            embedded = true,
                        )
                        SessionPanelKind.Terminal -> SurfacesPanelScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            initialFocus = SurfaceInitialFocus.Terminal,
                            embedded = true,
                        )
                        SessionPanelKind.Browser -> BrowserLiveScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            embedded = true,
                        )
                        SessionPanelKind.Devices -> SurfacesPanelScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            initialFocus = SurfaceInitialFocus.Device,
                            embedded = true,
                        )
                        SessionPanelKind.Computer -> ComputerLiveScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            embedded = true,
                        )
                        SessionPanelKind.Board -> BoardPanelScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            onNavigate = onNavigate,
                            embedded = true,
                        )
                        SessionPanelKind.SubSessions -> SubSessionsPanelScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            onNavigate = onNavigate,
                            embedded = true,
                        )
                        SessionPanelKind.Requests -> ModelRequestsPanelScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            embedded = true,
                        )
                        SessionPanelKind.Artifacts -> SessionWorkbenchArtifactsPane(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            projectPath = projectPath,
                            onBack = backToGrid,
                            onNavigate = onNavigate,
                            embedded = true,
                        )
                        SessionPanelKind.Swarm -> SwarmPanelScreen(
                            app = app,
                            host = host,
                            sessionRef = ref,
                            onBack = backToGrid,
                            onNavigate = onNavigate,
                            embedded = true,
                        )
                    }
                }
            },
            workbenchPluginPanelContent = { ref, panelId ->
                val host = app.hostById(ref.hostId)
                if (host != null) {
                    val hostUi by host.state.collectAsState()
                    val summary = host.sessionSummary(ref.sessionId)
                    val sessionModel = remember(host.id, ref.sessionId) { host.sessionModel(ref.sessionId) }
                    val sessionUi by sessionModel.state.collectAsState()
                    val projectPath = summary?.folder
                        ?: sessionUi.sessionView?.projectPath
                        ?: hostUi.projects.firstOrNull()?.path
                        ?: ""
                    val backToGrid = { workbenchState.backToGrid() }
                    PluginPanelScreen(
                        app = app,
                        host = host,
                        panelId = panelId,
                        onBack = backToGrid,
                        sessionRef = ref,
                        projectPath = projectPath,
                        onOpenPluginSettings = { pid -> onNavigate(AppRoute.PluginHome(host.id, pid)) },
                        onRemovedFromWorkbench = backToGrid,
                        embedded = true,
                    )
                }
            },
            botColumnContent = { hostId, botId, tab ->
                val host = app.hostById(hostId)
                if (host != null) {
                    BotPanelScreen(
                        app = app,
                        host = host,
                        botId = botId,
                        section = tab,
                        onNavigate = onNavigate,
                        onBack = { workbenchState.close() },
                        embedded = true,
                    )
                }
            },
            overviewDetailContent = { sel ->
                OverviewDetailScreen(
                    app = app,
                    hostId = sel.hostId,
                    parentId = sel.parentId,
                    onBack = { workbenchState.close() },
                    onNavigate = onNavigate,
                    embedded = true,
                )
            },
        )

        // Centered 640dp New Session modal sheet on tablets (matching g14-tablet / TABLET_NEW_SESSION_SHEET_MAX_WIDTH).
        if (newSessionRoute != null) {
            ModalBottomSheet(
                onDismissRequest = onBack,
                sheetMaxWidth = TABLET_NEW_SESSION_SHEET_MAX_WIDTH,
                containerColor = colors.app,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(680.dp),
                ) {
                    NewSessionScreen(
                        app = app,
                        target = newSessionRoute.target,
                        onBack = onBack,
                        onNavigate = { next ->
                            onBack()
                            onNavigate(next)
                        },
                    )
                }
            }
        }
    }
}

/**
 * Unified single-column tablet sidebar (docked on >= 820dp tablets and slide-over drawer on
 * 600..<820dp foldables): compact top bar (`Avatar`, `ComputerScope`, `Overview`, `Search`, `+`)
 * above the 4 horizontal primary section rows and the greeting-free Bots/Projects tree.
 */
@Composable
private fun TabletSidebarPane(
    app: AppModel,
    selectedSection: AppSection,
    hosts: List<HostModel>,
    profile: AccountProfile?,
    saveableStateHolder: SaveableStateHolder,
    onSelectSection: (AppSection) -> Unit,
    onNewSession: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    val colors = Palette.colors
    val hazeState = rememberKettuHazeState()
    var scrolled by remember { mutableStateOf(false) }
    val scrollReporter = remember { { next: Boolean -> if (scrolled != next) scrolled = next } }
    val statusBarTop = rememberTopSafeInsetDp()
    val topOverlayPadding = statusBarTop + PHONE_TOP_BAR_HEIGHT_DP.dp

    CompositionLocalProvider(
        LocalKettuHazeState provides hazeState,
        LocalTopBarOverlayPadding provides topOverlayPadding,
        LocalTopBarScrollReporter provides scrollReporter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.app),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .kettuHazeSource(hazeState),
            ) {
                ThemeBackgroundLayer(
                    region = KettuThemeBackgroundRegion.SIDEBAR,
                    fallbackRegion = KettuThemeBackgroundRegion.WINDOW,
                )
                saveableStateHolder.SaveableStateProvider("tablet_sidebar:sessions") {
                    HomeScreen(
                        app = app,
                        onNavigate = onNavigate,
                        hideGreeting = true,
                        transparentBackground = true,
                        topHeaderContent = {
                            TabletSidebarSectionRows(
                                selectedSection = selectedSection,
                                onSelectSection = onSelectSection,
                            )
                        },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {
                PhoneTopBarGlassVeil(
                    scrolled = { scrolled },
                    modifier = Modifier.matchParentSize(),
                )
                TabletSidebarTopBar(
                    app = app,
                    hosts = hosts,
                    profile = profile,
                    onOpenYou = { onNavigate(AppRoute.You) },
                    onOpenOverview = { onNavigate(AppRoute.Overview) },
                    onOpenSearch = { onNavigate(AppRoute.Search) },
                    onNewSession = onNewSession,
                    onNavigate = onNavigate,
                )
            }
        }
    }
}

@Composable
private fun TabletSidebarTopBar(
    app: AppModel,
    hosts: List<HostModel>,
    profile: AccountProfile?,
    onOpenYou: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenSearch: () -> Unit,
    onNewSession: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .topSafeInsetPadding()
            .height(PHONE_TOP_BAR_HEIGHT_DP.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        UserAvatarButton(
            profile = profile,
            onClick = onOpenYou,
            visualSize = 36.dp,
            touchSize = 40.dp,
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            ComputerScopeCapsule(
                app = app,
                onNavigate = onNavigate,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // 40.dp circles inside 40.dp slots (0.dp inset/side): 8.dp yields 8.dp visual gap.
            horizontalArrangement = Arrangement.spacedBy(sh.kettu.android.ui.common.KETTU_TOP_BAR_ACTION_GAP),
        ) {
            OverviewGlassActionButton(
                app = app,
                hosts = hosts,
                onClick = onOpenOverview,
                visualSize = 40.dp,
                touchSize = 40.dp,
                iconSize = 18.dp,
            )
            KettuGlassIconButton(
                icon = KettuIcon.Search,
                contentDescription = KettuStrings.t("Search"),
                onClick = onOpenSearch,
                visualSize = 40.dp,
                touchSize = 40.dp,
                iconSize = 18.dp,
            )
            KettuGlassIconButton(
                icon = KettuIcon.Plus,
                contentDescription = KettuStrings.t("New session"),
                onClick = onNewSession,
                visualSize = 40.dp,
                touchSize = 40.dp,
                iconSize = 18.dp,
            )
        }
    }
}

/**
 * Primary tab surface hosted in Column 2 when no detail route is open:
 * - Beside the docked sidebar (`Artifacts` / `Routines` / `Usage` on >= 820dp): minimalist top bar
 *   with leading Sidebar toggle and section-only trailing action (no duplicate Avatar/Computer/Search).
 * - Without docked sidebar (`Medium` 600..<820dp foldables or collapsed sidebar): full-width top bar
 *   with leading Sidebar toggle, Avatar, ComputerScope, section action, Search, `+`, and RequestBar.
 * Each mount owns an isolated [HazeState] so animated sidebar/detail transitions never share blur state.
 */
@Composable
private fun TabletPrimarySectionPane(
    app: AppModel,
    section: AppSection,
    hosts: List<HostModel>,
    profile: AccountProfile?,
    saveableStateHolder: SaveableStateHolder,
    stateKeyPrefix: String,
    showsDockedSidebar: Boolean,
    showRequestBar: Boolean,
    onNewSession: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    val colors = Palette.colors
    val hazeState = rememberKettuHazeState()
    val usageRefresh = remember { TopBarRefreshActionState() }
    val topBarScrolledBySection = remember { mutableStateMapOf<AppSection, Boolean>() }
    val scrollReportersBySection = remember(topBarScrolledBySection) {
        AppSection.entries.associateWith { targetSection ->
            { scrolled: Boolean ->
                if (topBarScrolledBySection[targetSection] != scrolled) {
                    topBarScrolledBySection[targetSection] = scrolled
                }
            }
        }
    }
    val statusBarTop = rememberTopSafeInsetDp()
    val topOverlayPadding = statusBarTop + PHONE_TOP_BAR_HEIGHT_DP.dp

    CompositionLocalProvider(
        LocalKettuHazeState provides hazeState,
        LocalTopBarOverlayPadding provides topOverlayPadding,
        LocalTopBarScrollReporter provides scrollReportersBySection.getValue(section),
        LocalUsageTopBarRefreshState provides usageRefresh,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.app),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .kettuHazeSource(hazeState),
            ) {
                saveableStateHolder.SaveableStateProvider("$stateKeyPrefix:${section.name}") {
                    PrimarySectionContent(
                        section = section,
                        app = app,
                        onNavigate = onNavigate,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {
                PhoneTopBarGlassVeil(
                    scrolled = { topBarScrolledBySection[section] == true },
                    modifier = Modifier.matchParentSize(),
                )
                TabletPrimaryTopBar(
                    app = app,
                    section = section,
                    hosts = hosts,
                    profile = profile,
                    showsDockedSidebar = showsDockedSidebar,
                    onOpenYou = { onNavigate(AppRoute.You) },
                    onOpenOverview = { onNavigate(AppRoute.Overview) },
                    onOpenSearch = { onNavigate(AppRoute.Search) },
                    onNewSession = onNewSession,
                    onNavigate = onNavigate,
                )
            }
            if (showRequestBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .bottomSafeInsetPadding(minBottomWhenNoNavBar = 10.dp)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FloatingRequestBar(
                        app = app,
                        visible = true,
                        modifier = Modifier.widthIn(max = 560.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabletPrimaryTopBar(
    app: AppModel,
    section: AppSection,
    hosts: List<HostModel>,
    profile: AccountProfile?,
    showsDockedSidebar: Boolean,
    onOpenYou: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenSearch: () -> Unit,
    onNewSession: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    val sidebarToggle = LocalTabletSidebarToggle.current
    val sidebarOpen = LocalTabletSidebarOpen.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .topSafeInsetPadding()
            .height(PHONE_TOP_BAR_HEIGHT_DP.dp)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (sidebarToggle != null) {
            TabletSidebarToggleButton(
                isOpen = sidebarOpen,
                onClick = sidebarToggle,
            )
        }

        if (!showsDockedSidebar) {
            UserAvatarButton(
                profile = profile,
                onClick = onOpenYou,
                visualSize = 40.dp,
                touchSize = 42.dp,
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                ComputerScopeCapsule(
                    app = app,
                    onNavigate = onNavigate,
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            // 40.dp circles inside 48.dp touch slots (4.dp inset/side): 0.dp yields 8.dp visual gap.
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            when (section) {
                AppSection.Sessions -> if (!showsDockedSidebar) {
                    OverviewGlassActionButton(
                        app = app,
                        hosts = hosts,
                        onClick = onOpenOverview,
                    )
                }
                AppSection.Routines -> KettuGlassIconButton(
                    icon = KettuIcon.Plus,
                    contentDescription = KettuStrings.t("New routine"),
                    onClick = { onNavigate(AppRoute.NewRoutine(app.state.value.hostFilter)) },
                    iconSize = 18.dp,
                )
                AppSection.Usage -> {
                    val usageRefresh = LocalUsageTopBarRefreshState.current
                    KettuGlassIconButton(
                        icon = KettuIcon.Refresh,
                        contentDescription = KettuStrings.t("Refresh"),
                        onClick = { usageRefresh?.onRefresh?.invoke() },
                        enabled = usageRefresh?.enabled == true,
                        loading = usageRefresh?.busy == true,
                        iconSize = 18.dp,
                    )
                }
                AppSection.Artifacts -> Unit
            }
            if (!showsDockedSidebar) {
                KettuGlassIconButton(
                    icon = KettuIcon.Search,
                    contentDescription = KettuStrings.t("Search"),
                    onClick = onOpenSearch,
                    iconSize = 18.dp,
                )
                KettuGlassIconButton(
                    icon = KettuIcon.Plus,
                    contentDescription = KettuStrings.t("New session"),
                    onClick = onNewSession,
                    iconSize = 18.dp,
                )
            }
        }
    }
}

private fun dispatchWorkbenchSessionAction(
    action: WorkbenchSessionAction,
    bridge: SessionActionBridge?,
) {
    when (action) {
        WorkbenchSessionAction.SideChat -> bridge?.openSideChat?.invoke()
        WorkbenchSessionAction.Outline -> bridge?.openOutline?.invoke()
        WorkbenchSessionAction.FindInSession -> bridge?.openFind?.invoke()
        WorkbenchSessionAction.SessionInfo -> bridge?.openSessionInfo?.invoke()
    }
}

private fun navigateFromWorkbenchPanel(
    panel: WorkbenchPanel,
    hostId: String,
    sessionRef: SessionRef,
    projectPath: String,
    onNavigate: (AppRoute) -> Unit,
) {
    when (panel) {
        WorkbenchPanel.Swarm -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Swarm))
        WorkbenchPanel.Files -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Files))
        WorkbenchPanel.Changes -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Changes))
        WorkbenchPanel.Terminal -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Terminal))
        WorkbenchPanel.Browser -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Browser))
        WorkbenchPanel.Devices -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Devices))
        WorkbenchPanel.Computer -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Computer))
        WorkbenchPanel.Board -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Board))
        WorkbenchPanel.SubSessions -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.SubSessions))
        WorkbenchPanel.Requests -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Requests))
        WorkbenchPanel.Artifacts -> onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Artifacts))
        is WorkbenchPanel.PluginPanel -> onNavigate(
            AppRoute.PluginPanel(
                hostId = hostId,
                pluginId = panel.panelId.pluginId,
                viewId = panel.panelId.viewId,
                sessionId = sessionRef.sessionId,
                projectPath = projectPath,
            ),
        )
    }
}

// ============================================================================
// 主内容区与全量路由分发
// ============================================================================

@Composable
private fun PrimarySectionContent(
    section: AppSection,
    app: AppModel,
    onNavigate: (AppRoute) -> Unit,
) {
    when (section) {
        AppSection.Sessions -> HomeScreen(app = app, onNavigate = onNavigate)
        AppSection.Artifacts,
        AppSection.Routines,
        AppSection.Usage -> SecondaryTabPlaceholder(
            section = section,
            app = app,
            onNavigate = onNavigate,
        )
    }
}

@Composable
private fun SessionRouteWithWorkbenchHost(
    app: AppModel,
    host: HostModel,
    sessionRef: SessionRef,
    routineRun: sh.kettu.android.app.RoutineRunRef? = null,
    onBack: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    val tabletWorkbench = LocalTabletWorkbenchState.current
    val actionBridge = LocalSessionActionBridge.current
    var phoneWorkbenchOpen by remember(sessionRef) { mutableStateOf(false) }

    val openSwarm: () -> Unit = remember(tabletWorkbench, sessionRef, onNavigate) {
        {
            if (tabletWorkbench != null) {
                tabletWorkbench.open(SessionPanelKind.Swarm)
            } else {
                onNavigate(AppRoute.SessionPanel(sessionRef, SessionPanelKind.Swarm))
            }
        }
    }

    ProvideThreadRefs(app = app, host = host, onNavigate = onNavigate) {
        SessionScreen(
            app = app,
            host = host,
            sessionRef = sessionRef,
            routineRun = routineRun,
            onBack = onBack,
            onNavigate = onNavigate,
            onOpenWorkbench = {
                if (tabletWorkbench != null) {
                    tabletWorkbench.toggle()
                } else {
                    phoneWorkbenchOpen = true
                }
            },
            onOpenSwarm = openSwarm,
        )
    }

    if (phoneWorkbenchOpen && tabletWorkbench == null) {
        val hostUi by host.state.collectAsState()
        val summary = host.sessionSummary(sessionRef.sessionId)
        val sessionModel = remember(host.id, sessionRef.sessionId) { host.sessionModel(sessionRef.sessionId) }
        val sessionUi by sessionModel.state.collectAsState()
        val projectPath = summary?.folder
            ?: sessionUi.sessionView?.projectPath
            ?: hostUi.projects.firstOrNull()?.path
            ?: ""
        val sheetTitle = summary?.title?.takeIf { it.isNotBlank() }
            ?: routineRun?.routineName?.takeIf { it.isNotBlank() }
            ?: KettuStrings.t("Workbench")
        SessionWorkbenchSheet(
            app = app,
            host = host,
            sessionRef = sessionRef,
            title = sheetTitle,
            onSelectPanel = { panel ->
                navigateFromWorkbenchPanel(
                    panel = panel,
                    hostId = host.id,
                    sessionRef = sessionRef,
                    projectPath = projectPath,
                    onNavigate = onNavigate,
                )
            },
            onSelectAction = { action -> dispatchWorkbenchSessionAction(action, actionBridge) },
            onOpenMarketplace = { onNavigate(AppRoute.Marketplace(host.id)) },
            onDismiss = { phoneWorkbenchOpen = false },
        )
    }
}

@Composable
private fun RouteDispatcher(
    app: AppModel,
    route: AppRoute,
    activity: AppCompatActivity,
    onBack: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    when (route) {
        is AppRoute.Session -> {
            val host = remember(route.ref.hostId) { app.hostById(route.ref.hostId) }
            if (host != null) {
                SessionRouteWithWorkbenchHost(
                    app = app,
                    host = host,
                    sessionRef = route.ref,
                    onBack = onBack,
                    onNavigate = onNavigate,
                )
            } else {
                MissingHostFallback(onBack = onBack)
            }
        }
        is AppRoute.RoutineRun -> {
            val host = remember(route.runRef.hostId) { app.hostById(route.runRef.hostId) }
            if (host != null) {
                SessionRouteWithWorkbenchHost(
                    app = app,
                    host = host,
                    sessionRef = SessionRef(route.runRef.hostId, route.runRef.sessionId),
                    routineRun = route.runRef,
                    onBack = onBack,
                    onNavigate = onNavigate,
                )
            } else {
                MissingHostFallback(onBack = onBack)
            }
        }
        is AppRoute.Search -> SearchScreen(
            app = app,
            onBack = onBack,
            onNavigate = onNavigate,
        )
        is AppRoute.Overview -> OverviewScreen(
            app = app,
            onBack = onBack,
            onNavigate = onNavigate,
        )
        is AppRoute.OverviewDetail -> OverviewDetailScreen(
            app = app,
            hostId = route.hostId,
            parentId = route.parentId,
            onBack = onBack,
            onNavigate = onNavigate,
        )
        is AppRoute.NewSession -> NewSessionScreen(
            app = app,
            target = route.target,
            onBack = onBack,
            onNavigate = onNavigate,
        )
        else -> SecondaryRouteHost(
            app = app,
            route = route,
            activity = activity,
            onBack = onBack,
            onNavigate = onNavigate,
        )
    }
}

@Composable
private fun MissingHostFallback(onBack: () -> Unit) {
    val colors = Palette.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.desk)
            .navigationBarsPadding(),
    ) {
        SecondaryTopBar(title = KettuStrings.t("Session"), onBack = onBack)
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = KettuStrings.t("Computer is no longer paired"),
                style = KettuType.body,
                color = colors.ink3,
            )
        }
    }
}

// ============================================================================
// 崩溃报告横幅与生物识别锁屏遮罩
// ============================================================================

@Composable
private fun CrashReportBanner(
    onSend: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Palette.colors
    KettuCard(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        borderColor = colors.warning,
        padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KettuIconView(icon = KettuIcon.AlertCircle, size = 18.dp, tint = colors.warning)
            SelectionContainer(modifier = Modifier.weight(1f)) {
                Column {
                    Text(
                        text = KettuStrings.t("Kettu closed unexpectedly last time"),
                        style = KettuType.buttonSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                    Text(
                        text = KettuStrings.t("Send the diagnostic log to help fix it."),
                        style = KettuType.tag,
                        color = colors.ink3,
                    )
                }
            }
            KettuButton(
                text = KettuStrings.t("Report"),
                compact = true,
                onClick = onSend,
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                KettuIconView(icon = KettuIcon.Close, size = 14.dp, tint = colors.faint)
            }
        }
    }
}
