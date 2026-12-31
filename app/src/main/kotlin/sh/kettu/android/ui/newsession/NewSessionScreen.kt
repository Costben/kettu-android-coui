package sh.kettu.android.ui.newsession

import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.topappbar.TopAppBarSurface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.AppRoute
import sh.kettu.android.app.HostManagePage
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.MarketTabKind
import sh.kettu.android.app.NewSessionTarget
import sh.kettu.android.app.SessionRef
import sh.kettu.android.app.TaskRef
import sh.kettu.android.app.words
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.DashedFolderMark
import sh.kettu.android.ui.common.DotMatrix
import sh.kettu.android.ui.common.DrawerHeight
import sh.kettu.android.ui.common.HostLinkVisual
import sh.kettu.android.ui.common.KeptPart
import sh.kettu.android.ui.common.KettuBlurredTopBarContainer
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCard
import sh.kettu.android.ui.common.KettuDrawer
import sh.kettu.android.ui.common.KettuTopBarIconButton
import sh.kettu.android.ui.common.LocalCouiContentBackdrop
import sh.kettu.android.ui.common.LocalInsideCouiTopAppBarSurface
import sh.kettu.android.ui.common.LocalKeptPages
import sh.kettu.android.ui.common.LocalKeptPlace
import sh.kettu.android.ui.common.LocalKettuHazeState
import sh.kettu.android.ui.common.PopButton
import sh.kettu.android.ui.common.PopItem
import sh.kettu.android.ui.common.ProjectIconMark
import sh.kettu.android.ui.common.ProvideKettuCouiBackdrop
import sh.kettu.android.ui.common.keepsFocus
import sh.kettu.android.ui.common.kettuCouiVerticalScroll
import sh.kettu.android.ui.common.kettuHazeSource
import sh.kettu.android.ui.common.kettuPressScale
import sh.kettu.android.ui.common.rememberKept
import sh.kettu.android.ui.common.rememberKeptScope
import sh.kettu.android.ui.common.rememberKeptState
import sh.kettu.android.ui.common.rememberKettuHazeState
import sh.kettu.android.ui.common.rememberTopSafeInsetDp
import sh.kettu.android.ui.common.topSafeInsetPadding
import sh.kettu.android.ui.composer.AttachmentPickMode
import sh.kettu.android.ui.composer.ComposerAttachmentCardsStrip
import sh.kettu.android.ui.composer.ComposerBottomBackdrop
import sh.kettu.android.ui.composer.ComposerModeAndModel
import sh.kettu.android.ui.composer.ComposerModeIconButton
import sh.kettu.android.ui.composer.ComposerSendFace
import sh.kettu.android.ui.composer.InlineSlashCommandPopup
import sh.kettu.android.ui.composer.KettuGlassComposerTray
import sh.kettu.android.ui.composer.MAX_ATTACHMENTS_PER_MESSAGE
import sh.kettu.android.ui.composer.MAX_PROMPT_BYTES
import sh.kettu.android.ui.composer.ModelComposerPill
import sh.kettu.android.ui.composer.ModelPickerSheet
import sh.kettu.android.ui.composer.PermissionModeSheet
import sh.kettu.android.ui.composer.PluginMentionGroup
import sh.kettu.android.ui.composer.SendFace
import sh.kettu.android.ui.composer.SlashCommandsSheet
import sh.kettu.android.ui.composer.SlashTrigger
import sh.kettu.android.ui.composer.TwoPartTrayPlaceLayout
import sh.kettu.android.ui.composer.applySlashCommandSelection
import sh.kettu.android.ui.composer.estimatePromptBytes
import sh.kettu.android.ui.composer.filterSlashCommands
import sh.kettu.android.ui.composer.findActiveSlashTrigger
import sh.kettu.android.ui.composer.pickMode
import sh.kettu.android.ui.composer.programmaticDraftValue
import sh.kettu.android.ui.composer.readUriAttachment
import sh.kettu.android.ui.composer.rememberCameraAttachmentPicker
import sh.kettu.android.ui.composer.rememberMultiAttachmentPickers
import sh.kettu.android.ui.home.listText
import sh.kettu.android.ui.projects.ImportSessionsSheet
import sh.kettu.android.ui.projects.ProjectFolderBrowserSheet
import sh.kettu.android.ui.projects.ProjectRpcActions
import sh.kettu.kit.client.addAttachment
import sh.kettu.kit.client.addProject
import sh.kettu.kit.client.dismissStar
import sh.kettu.kit.client.files
import sh.kettu.kit.client.gitBranches
import sh.kettu.kit.client.gitStatus
import sh.kettu.kit.client.kettuRoles
import sh.kettu.kit.client.removeAttachment
import sh.kettu.kit.client.searchMentions
import sh.kettu.kit.client.star
import sh.kettu.kit.client.starOpened
import sh.kettu.kit.client.starState
import sh.kettu.kit.client.startTask
import sh.kettu.kit.client.workflows
import sh.kettu.kit.client.worktreeSettings
import sh.kettu.kit.core.KettuJson
import sh.kettu.kit.model.AgentDefaultProviderChoice
import sh.kettu.kit.model.AgentStatus
import sh.kettu.kit.model.Attachment
import sh.kettu.kit.model.BranchList
import sh.kettu.kit.model.BranchName
import sh.kettu.kit.model.ConfigOption
import sh.kettu.kit.model.ConfigValue
import sh.kettu.kit.model.ContentRef
import sh.kettu.kit.model.GitHubStarState
import sh.kettu.kit.model.GitStatus
import sh.kettu.kit.model.KettuRole
import sh.kettu.kit.model.NewSessionPlace
import sh.kettu.kit.model.NewWorktree
import sh.kettu.kit.model.Pace
import sh.kettu.kit.model.PathFilter
import sh.kettu.kit.model.PluginMentionRef
import sh.kettu.kit.model.PluginMentionResult
import sh.kettu.kit.model.Project
import sh.kettu.kit.model.ProjectWorktreeSettings
import sh.kettu.kit.model.ReturnKeyAction
import sh.kettu.kit.model.ReturnKeyModifiers
import sh.kettu.kit.model.ReturnKeyPolicy
import sh.kettu.kit.model.RoleSuggests
import sh.kettu.kit.model.SessionOrigin
import sh.kettu.kit.model.SessionProviderArg
import sh.kettu.kit.model.SessionProviderView
import sh.kettu.kit.model.SlashCommand
import sh.kettu.kit.model.StepPick
import sh.kettu.kit.model.TaskStart
import sh.kettu.kit.model.UserContent
import sh.kettu.kit.model.WorkflowApproval
import sh.kettu.kit.model.WorkflowEntry
import sh.kettu.kit.model.WorkflowStep
import sh.kettu.kit.model.harnessOf
import sh.kettu.kit.model.menuAgents
import sh.kettu.kit.model.startValues
import sh.kettu.kit.remote.RelayRegionService

/** Top-level creation mode: single agent Session vs multi-step Workflow task. */
@Serializable
private enum class ComposeKind { Session, Workflow }

/** Modal sheets and drawers opened from New Session. */
@Serializable
private enum class NewSessionSheetKind {
    None,
    Computer,
    Project,
    FolderBrowser,
    Worktree,
    Agent,
    Attach,
    Commands,
    Mode,
    Model,
}

/**
 * Stable state holder for New Session form selections, async metadata, mentions, and drawers.
 */
@Stable
private class NewSessionFormState(
    val initialHostId: String?,
    initialProjectPath: String?,
    initialNoProject: Boolean,
    initialAgentId: String?,
    initialAgentUserSelected: Boolean,
    initialPendingExplicitAgentId: String?,
    initialDraft: String,
    initialPluginMentions: List<PluginMentionRef>,
    /** The computer of the draft the page opened with, kept while it is offline too. */
    val draftHostId: String?,
) {
    var nowMs by mutableLongStateOf(System.currentTimeMillis())
    var selectedHostId by mutableStateOf(initialHostId)
    var noProject by mutableStateOf(initialNoProject)
    var projectNeedsChoice by mutableStateOf(false)
    var projectSwitchNote by mutableStateOf<String?>(null)
    var selectedProjectPath by mutableStateOf(initialProjectPath)

    var agentNeedsChoice by mutableStateOf(false)
    var agentSwitchNote by mutableStateOf<String?>(null)
    var selectedAgentId by mutableStateOf(initialAgentId)
    var agentUserSelected by mutableStateOf(initialAgentUserSelected)
    var pendingExplicitAgentId by mutableStateOf(initialPendingExplicitAgentId)
    var draftProvider by mutableStateOf<SessionProviderArg?>(null)

    var hostRoles by mutableStateOf<List<KettuRole>>(emptyList())
    var activeRole by mutableStateOf<KettuRole?>(null)
    var pendingRoleModel by mutableStateOf<String?>(null)
    var pendingRoleEffort by mutableStateOf<String?>(null)

    var worktree by mutableStateOf(WorktreeChoice())
    var worktreeSettings by mutableStateOf(ProjectWorktreeSettings())
    var branchList by mutableStateOf<BranchList?>(null)
    var gitStatus by mutableStateOf<GitStatus?>(null)
    var loadingBranches by mutableStateOf(false)

    var composeKind by mutableStateOf(ComposeKind.Session)
    var workflowList by mutableStateOf<List<WorkflowEntry>>(emptyList())
    var loadingWorkflows by mutableStateOf(false)
    var workflowsError by mutableStateOf<String?>(null)
    var selectedWorkflowId by mutableStateOf<String?>(null)
    var selectedPace by mutableStateOf(Pace.BALANCED)
    val stepPins = mutableStateMapOf<String, StepPick>()
    var activeStepPick by mutableStateOf<Pair<WorkflowStep, Int>?>(null)

    var draftFieldValue by mutableStateOf(programmaticDraftValue(initialDraft))
    var pendingPluginMentions by mutableStateOf(initialPluginMentions)
    var projectFiles by mutableStateOf<List<String>>(emptyList())
    var loadingProjectFiles by mutableStateOf(false)
    var projectFilesLoadedKey by mutableStateOf<String?>(null)
    var pluginMentionGroups by mutableStateOf<List<PluginMentionGroup>>(emptyList())
    var loadingPluginMentions by mutableStateOf(false)

    var starState by mutableStateOf<GitHubStarState?>(null)
    var starring by mutableStateOf(false)

    var submitting by mutableStateOf(false)

    /** Set once the session or task was made: the page starts over when it is next shown. */
    var sent = false

    /** Leads on from the page, by the layout that draws it now; null while none does. */
    var navigate: ((AppRoute) -> Unit)? = null

    /** Lets go of all the page holds. */
    var startOver: () -> Unit = {}
    var errorText by mutableStateOf<String?>(null)

    var activeSheet by mutableStateOf(NewSessionSheetKind.None)
    var importingProject by mutableStateOf<Project?>(null)
    var bottomTrayHeightPx by mutableIntStateOf(0)

    val effectiveProjectPath: String?
        get() = if (noProject || projectNeedsChoice) null else selectedProjectPath

    val effectiveAgentId: String?
        get() = if (agentNeedsChoice) null else selectedAgentId

    /** What was typed and picked, for when the system ends the process. */
    fun saved() = SavedNewSession(
        text = draftFieldValue.text,
        cursor = draftFieldValue.selection.end,
        hostId = selectedHostId,
        projectPath = selectedProjectPath,
        noProject = noProject,
        projectNeedsChoice = projectNeedsChoice,
        agentId = selectedAgentId,
        agentUserSelected = agentUserSelected,
        agentNeedsChoice = agentNeedsChoice,
        worktree = worktree,
        kind = composeKind,
        workflowId = selectedWorkflowId,
        pace = selectedPace,
        pins = stepPins.toMap(),
        sheet = activeSheet,
    )

    fun resetGitState() {
        worktree = WorktreeChoice()
        forgetGitFacts()
    }

    /** Lets go of what the computer said about the project; what the user chose stays. */
    fun forgetGitFacts() {
        worktreeSettings = ProjectWorktreeSettings()
        branchList = null
        gitStatus = null
    }

    fun selectProject(path: String?) {
        selectedProjectPath = path
        noProject = path == null
        projectNeedsChoice = false
        projectSwitchNote = null
        if (path == null) {
            worktree = WorktreeChoice()
            if (composeKind == ComposeKind.Workflow) {
                chooseWorkflow(null)
            }
        }
    }

    fun chooseWorkflow(id: String?) {
        stepPins.clear()
        activeStepPick = null
        if (id == null) {
            composeKind = ComposeKind.Session
            selectedWorkflowId = null
        } else {
            selectedWorkflowId = id
            composeKind = ComposeKind.Workflow
        }
    }

    fun selectAgent(status: AgentStatus) {
        if (status.id != selectedAgentId || agentNeedsChoice) {
            selectedAgentId = status.id
            draftProvider = null
            activeRole = null
            pendingRoleModel = null
            pendingRoleEffort = null
        }
        agentUserSelected = true
        pendingExplicitAgentId = null
        agentNeedsChoice = false
        agentSwitchNote = null
    }

    fun markAgentUserSelected() {
        if (!agentNeedsChoice && selectedAgentId != null) {
            agentUserSelected = true
            pendingExplicitAgentId = null
        }
    }

    fun applyReconciledAgent(reconciled: NewSessionAgentReconciliation) {
        if (reconciled.agentChanged) {
            selectedAgentId = reconciled.agentId
            draftProvider = null
            activeRole = null
            pendingRoleModel = null
            pendingRoleEffort = null
        }
        agentUserSelected = reconciled.agentUserSelected
        if (reconciled.agentUserSelected) {
            pendingExplicitAgentId = null
        }
    }

    fun selectRole(role: KettuRole, usableAgents: List<AgentStatus>) {
        val suggested = role.suggests.agent?.let { aid ->
            usableAgents.firstOrNull { it.id == aid }
                ?: usableAgents.firstOrNull { harnessOf(it.id).equals(aid, ignoreCase = true) }
        }
        if (suggested != null) {
            if (suggested.id != selectedAgentId || agentNeedsChoice) {
                draftProvider = null
            }
            selectedAgentId = suggested.id
            agentUserSelected = true
            pendingExplicitAgentId = null
            agentNeedsChoice = false
            agentSwitchNote = null
        }
        activeRole = role
        pendingRoleModel = role.suggests.model
        pendingRoleEffort = role.suggests.effort
    }

    fun selectHostAndProject(
        nextHost: HostModel,
        path: String?,
        prevHostId: String?,
        prevHostState: HostUiState?,
        nextHostState: HostUiState,
    ) {
        if (nextHost.id == (prevHostId ?: selectedHostId)) {
            selectProject(path)
            return
        }
        switchHost(nextHost, prevHostId, prevHostState, nextHostState)
        selectProject(path)
        chooseWorkflow(null)
        if (agentNeedsChoice) {
            val nextUsable = nextHostState.agents.menuAgents()
            val fallback = resolveNewSessionAgentId(
                usableAgents = nextUsable,
                configuredDefaultAgentId = nextHostState.defaultAgentId,
                disabledAgentIds = nextHostState.disabledAgentIds,
            )
            if (fallback != null) {
                selectedAgentId = fallback
                agentNeedsChoice = false
                agentSwitchNote = null
                agentUserSelected = false
            }
        }
    }

    fun switchHost(
        nextHost: HostModel,
        prevHostId: String?,
        prevHostState: HostUiState?,
        nextHostState: HostUiState,
    ) {
        if (nextHost.id == (prevHostId ?: selectedHostId)) return
        val prevProjPath = if (projectNeedsChoice || noProject) null else selectedProjectPath
        val prevProjName = prevProjPath?.let { p ->
            prevHostState?.projects?.firstOrNull { it.path == p }?.name ?: ProjectRpcActions.folderName(p)
        }
        val prevAid = if (agentNeedsChoice) null else selectedAgentId
        val prevAgentName = prevAid?.let { aid ->
            prevHostState?.agents?.firstOrNull { it.id == aid }?.name ?: aid
        }

        pendingPluginMentions = emptyList()
        draftProvider = null
        pendingExplicitAgentId = null
        activeRole = null
        pendingRoleModel = null
        pendingRoleEffort = null
        stepPins.clear()
        activeStepPick = null
        resetGitState()
        errorText = null

        val resolved = resolveCrossComputerSwitch(
            prevNoProject = noProject,
            prevProjectPath = prevProjPath,
            prevProjectName = prevProjName,
            prevAgentId = prevAid,
            prevAgentName = prevAgentName,
            targetHostName = nextHostState.name,
            targetProjects = nextHostState.projects,
            targetUsableAgents = nextHostState.agents.menuAgents(),
            prevAgentExplicit = agentUserSelected,
            targetDefaultAgentId = nextHostState.defaultAgentId,
            targetDisabledAgentIds = nextHostState.disabledAgentIds,
        )
        selectedHostId = nextHost.id
        selectedProjectPath = resolved.projectPath
        noProject = resolved.noProject
        projectNeedsChoice = resolved.projectNeedsChoice
        projectSwitchNote = resolved.projectSwitchNote
        selectedAgentId = resolved.agentId
        agentNeedsChoice = resolved.agentNeedsChoice
        agentSwitchNote = resolved.agentSwitchNote
        agentUserSelected = resolved.agentUserSelected
    }

    /** Opens what was made, or leaves the page to start over if another one is in front by now. */
    fun finish(made: AppRoute) {
        submitting = false
        sent = true
        val go = navigate
        if (go != null) go(made) else startOver()
    }
}

@Serializable
private data class SavedNewSession(
    val text: String,
    val cursor: Int,
    val hostId: String?,
    val projectPath: String?,
    val noProject: Boolean,
    val projectNeedsChoice: Boolean,
    val agentId: String?,
    val agentUserSelected: Boolean,
    val agentNeedsChoice: Boolean,
    val worktree: WorktreeChoice,
    val kind: ComposeKind,
    val workflowId: String?,
    val pace: Pace,
    val pins: Map<String, StepPick>,
    val sheet: NewSessionSheetKind,
) {
    fun form() = NewSessionFormState(
        initialHostId = hostId,
        initialProjectPath = projectPath,
        initialNoProject = noProject,
        initialAgentId = agentId,
        initialAgentUserSelected = agentUserSelected,
        initialPendingExplicitAgentId = null,
        initialDraft = text,
        initialPluginMentions = emptyList(),
        draftHostId = hostId,
    ).also {
        it.draftFieldValue = programmaticDraftValue(text, cursor = cursor)
        it.projectNeedsChoice = projectNeedsChoice
        it.agentNeedsChoice = agentNeedsChoice
        it.worktree = worktree
        it.composeKind = kind
        it.selectedWorkflowId = workflowId
        it.selectedPace = pace
        it.stepPins.putAll(pins)
        it.activeSheet = sheet
    }
}

/**
 * Write-first New Session screen aligned with `KettuAI/ios#440` and `KettuAI/ios#491`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSessionScreen(
    app: AppModel,
    target: NewSessionTarget,
    onBack: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
) {
    @Suppress("UNUSED_VARIABLE")
    val langVersion = LocalLanguageVersion.current
    val context = LocalContext.current
    val appContext = context.applicationContext
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // Sending and staging go on while the page moves to another layout.
    val pageScope = rememberKeptScope()
    val ui by app.state.collectAsState()
    val regionSnapshot by app.regionSnapshot.collectAsState()
    val accountStatus by app.account.status.collectAsState()
    val colors = Palette.colors

    val hostStates = ui.hosts.associate { it.id to it.state.collectAsState().value }
    val onlineHosts = remember(ui.hosts, hostStates) {
        ui.hosts.filter { hostStates[it.id]?.effectiveLinkVisual() == HostLinkVisual.Online }
    }

    val drafts = app.newSessionDrafts
    val savedDraftId = rememberSaveable(target) { mutableStateOf<String?>(null) }
    val opened = remember(target) {
        drafts.open(savedDraftId.value, target).also { savedDraftId.value = it.draft.id }
    }

    val form = rememberKept(
        name = "form",
        save = { KettuJson.encodeToJsonElement(it.saved()) },
        restore = { KettuJson.decodeFromJsonElement<SavedNewSession>(it).form() },
    ) {
        val draftPlace = opened.draft.place.takeIf { opened.restored }
        val lastUserSession = if (
            draftPlace == null &&
            target.hostId == null &&
            target.projectPath == null &&
            !target.noProject
        ) {
            onlineHosts.flatMap { host ->
                val st = hostStates[host.id] ?: return@flatMap emptyList()
                st.visibleSessions
                    .filter { it.origin == SessionOrigin.USER && !st.isSessionArchived(it.id) }
                    .map { Triple(host, st, it) }
            }.maxByOrNull { it.third.createdAt }
        } else {
            null
        }
        val preferred = draftPlace?.hostId ?: target.hostId ?: lastUserSession?.first?.id ?: ui.hostFilter
        val resolvedHost = ui.hosts.firstOrNull { it.id == draftPlace?.hostId }
            ?: onlineHosts.firstOrNull { it.id == preferred }
            ?: onlineHosts.firstOrNull()
            ?: ui.hosts.firstOrNull { it.id == preferred }
            ?: ui.hosts.firstOrNull()
        val initHostState = resolvedHost?.let { hostStates[it.id] }
        val initProjects = initHostState?.projects?.filterNot { it.missing || it.archivedAt != null }.orEmpty()
        val lastSessionMatchesHost = lastUserSession != null && lastUserSession.first.id == resolvedHost?.id
        val initProjPath = when {
            draftPlace?.noProject == true -> null
            draftPlace?.projectPath != null -> draftPlace.projectPath
            target.noProject -> null
            target.projectPath != null -> target.projectPath
            lastSessionMatchesHost -> {
                val s = lastUserSession!!.third
                if (s.scratch) null else s.projectPath.takeIf { p -> initProjects.any { it.path == p } }
                    ?: initProjects.maxByOrNull { it.lastOpenedAt }?.path
            }
            initProjects.isNotEmpty() -> initProjects.maxByOrNull { it.lastOpenedAt }?.path
            else -> null
        }
        val initNoProj = when {
            draftPlace != null -> draftPlace.noProject
            target.noProject -> true
            target.projectPath != null -> false
            lastSessionMatchesHost && lastUserSession!!.third.scratch -> true
            else -> initProjPath == null && initHostState?.loaded == true && initProjects.isEmpty()
        }
        val initAgents = initHostState?.agents?.menuAgents().orEmpty()
        val explicitTargetAgent = target.agentId?.trim()?.takeIf { it.isNotEmpty() }
        val lastSessionAgent = if (explicitTargetAgent == null && lastSessionMatchesHost) {
            lastUserSession!!.third.agentId.takeIf { aid -> initAgents.any { it.id == aid } }
        } else {
            null
        }
        val initAgent = resolveNewSessionAgentId(
            usableAgents = initAgents,
            configuredDefaultAgentId = initHostState?.defaultAgentId,
            explicitAgentId = explicitTargetAgent ?: lastSessionAgent,
            disabledAgentIds = initHostState?.disabledAgentIds.orEmpty(),
        )
        val explicitMatched = explicitTargetAgent != null && initAgent == explicitTargetAgent
        val keepPendingExplicit = !explicitMatched && explicitTargetAgent != null && initHostState?.loaded != true
        NewSessionFormState(
            initialHostId = draftPlace?.hostId ?: resolvedHost?.id,
            initialProjectPath = initProjPath,
            initialNoProject = initNoProj,
            initialAgentId = initAgent,
            initialAgentUserSelected = explicitMatched,
            initialPendingExplicitAgentId = if (keepPendingExplicit) explicitTargetAgent else null,
            initialDraft = opened.draft.text,
            initialPluginMentions = opened.draft.pluginMentions,
            draftHostId = draftPlace?.hostId,
        )
    }

    val keptPages = LocalKeptPages.current
    val place = LocalKeptPlace.current
    SideEffect {
        form.navigate = onNavigate
        form.startOver = { keptPages?.forget(place) }
    }
    DisposableEffect(form) {
        onDispose {
            form.navigate = null
            if (form.sent) form.startOver()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            form.nowMs = System.currentTimeMillis()
        }
    }

    val selectedHost = remember(form.selectedHostId, onlineHosts, ui.hosts) {
        ui.hosts.firstOrNull { it.id == form.selectedHostId && it.id == form.draftHostId }
            ?: onlineHosts.firstOrNull { it.id == form.selectedHostId }
            ?: onlineHosts.firstOrNull()
            ?: ui.hosts.firstOrNull { it.id == form.selectedHostId }
            ?: ui.hosts.firstOrNull()
    }
    val selectedHostState = selectedHost?.let { hostStates[it.id] }
    val isOnline = selectedHostState?.effectiveLinkVisual(form.nowMs) == HostLinkVisual.Online
    val effectiveProjectPath = form.effectiveProjectPath
    val usableAgents = remember(selectedHostState?.agents) {
        selectedHostState?.agents?.menuAgents().orEmpty()
    }
    val effectiveAgentId = form.effectiveAgentId
    val selectedAgent = remember(usableAgents, effectiveAgentId) {
        usableAgents.firstOrNull { it.id == effectiveAgentId }
    }

    // Reconcile initial/removed project & agent selections
    LaunchedEffect(selectedHost?.id, selectedHostState?.loaded, selectedHostState?.projects) {
        val st = selectedHostState ?: return@LaunchedEffect
        if (!st.loaded || form.projectNeedsChoice || form.noProject) return@LaunchedEffect
        val available = st.projects.filterNot { it.missing || it.archivedAt != null }
        val current = form.selectedProjectPath
        if (current == null) {
            val first = available.maxByOrNull { it.lastOpenedAt }?.path
            if (first != null) form.selectedProjectPath = first else form.noProject = true
        } else if (available.none { it.path == current }) {
            form.selectedProjectPath = available.maxByOrNull { it.lastOpenedAt }?.path
            if (form.selectedProjectPath == null) form.noProject = true
        }
    }
    LaunchedEffect(selectedHost?.id, isOnline, selectedHostState?.hostSettingsLoaded) {
        val h = selectedHost ?: return@LaunchedEffect
        if (isOnline && selectedHostState?.hostSettingsLoaded != true) {
            h.refreshHostSettings()
        }
    }
    LaunchedEffect(
        selectedHost?.id,
        selectedHostState?.loaded,
        usableAgents,
        selectedHostState?.defaultAgentId,
        selectedHostState?.disabledAgentIds,
        form.agentNeedsChoice,
    ) {
        if (form.submitting) return@LaunchedEffect
        val explicitTarget = form.pendingExplicitAgentId.takeIf { selectedHost?.id == form.initialHostId }
        val reconciled = reconcileNewSessionAgent(
            currentAgentId = form.selectedAgentId,
            agentNeedsChoice = form.agentNeedsChoice,
            agentUserSelected = form.agentUserSelected,
            usableAgents = usableAgents,
            configuredDefaultAgentId = selectedHostState?.defaultAgentId,
            disabledAgentIds = selectedHostState?.disabledAgentIds.orEmpty(),
            explicitTargetAgentId = explicitTarget,
        )
        if (reconciled.agentChanged || reconciled.agentUserSelected != form.agentUserSelected) {
            form.applyReconciledAgent(reconciled)
        }
        if (selectedHostState?.loaded == true && form.pendingExplicitAgentId != null) {
            form.pendingExplicitAgentId = null
        }
    }

    // Roles
    LaunchedEffect(selectedHost?.id, isOnline) {
        val h = selectedHost ?: return@LaunchedEffect
        if (!isOnline) {
            form.hostRoles = emptyList()
            return@LaunchedEffect
        }
        form.hostRoles = runCatching { h.client.kettuRoles() }.getOrDefault(emptyList())
    }

    // Prepared-session lifecycle
    val preparedController = rememberKept("prepared", forget = { it.dispose() }) { NewSessionPreparedSessionController(pageScope) }
    val preparedState by preparedController.state.collectAsState()
    val startKey = newSessionStartKey(selectedHost?.id, effectiveAgentId, effectiveProjectPath)
    LaunchedEffect(
        preparedController,
        selectedHost,
        effectiveAgentId,
        effectiveProjectPath,
        isOnline,
        selectedHostState?.connectionEpoch,
    ) {
        preparedController.syncTarget(
            host = selectedHost,
            agentId = effectiveAgentId,
            projectPath = effectiveProjectPath,
            isOnline = isOnline,
            connectionEpoch = selectedHostState?.connectionEpoch ?: 0L,
        )
    }

    val startProvider = remember(
        form.draftProvider,
        effectiveAgentId,
        selectedHostState?.providers,
        selectedHostState?.agentProviders,
    ) {
        val state = selectedHostState
        if (state != null && effectiveAgentId != null) {
            newSessionProvider(form.draftProvider, state, effectiveAgentId)
        } else {
            null
        }
    }
    val activeOptions = remember(
        selectedHostState?.prepared,
        selectedHostState?.agentOptions,
        selectedHostState?.providers,
        startProvider,
        effectiveAgentId,
        preparedState.preparedForKey,
        preparedState.optionPicks,
        startKey,
    ) {
        resolveNewSessionOptions(
            prepared = selectedHostState?.prepared,
            preparedForKey = preparedState.preparedForKey,
            expectedKey = startKey,
            agentId = effectiveAgentId,
            agentOptions = selectedHostState?.agentOptions.orEmpty(),
            picks = preparedState.optionPicks,
            provider = startProvider,
            providers = selectedHostState?.providers.orEmpty(),
        )
    }

    // Apply Role suggested model & effort
    LaunchedEffect(activeOptions, form.pendingRoleModel, form.pendingRoleEffort) {
        val h = selectedHost ?: return@LaunchedEffect
        val aid = effectiveAgentId ?: return@LaunchedEffect
        form.pendingRoleModel?.let { wanted ->
            val modelOpt = activeOptions.firstOrNull { it.category == ConfigOption.Category.MODEL && !it.isBoolean }
            val matched = RoleSuggests.choice(wanted, modelOpt)
            if (modelOpt != null && matched != null) {
                preparedController.pickOption(h, aid, modelOpt.id, ConfigValue.Text(matched))
                form.pendingRoleModel = null
            }
        }
        form.pendingRoleEffort?.let { wanted ->
            val effortOpt = activeOptions.firstOrNull { it.category == ConfigOption.Category.THOUGHT_LEVEL && !it.isBoolean }
            val matched = RoleSuggests.choice(wanted, effortOpt)
            if (effortOpt != null && matched != null) {
                preparedController.pickOption(h, aid, effortOpt.id, ConfigValue.Text(matched))
                form.pendingRoleEffort = null
            }
        }
    }

    // Attachments controller & pickers
    val editorFocusRequester = remember { FocusRequester() }
    // The page opens ready to type on a phone with room for the keyboard, and nowhere else.
    val configuration = LocalConfiguration.current
    val opensTyping = configuration.smallestScreenWidthDp < 600 && configuration.screenHeightDp >= 500
    var focusedOnce by rememberKeptState("focused") { false }
    LaunchedEffect(onlineHosts.isNotEmpty()) {
        if (focusedOnce || onlineHosts.isEmpty()) return@LaunchedEffect
        focusedOnce = true
        withFrameNanos { }
        if (opensTyping) runCatching { editorFocusRequester.requestFocus() }
    }
    val attachmentsController = remember(opened) { drafts.attachments(opened.draft.id).also { it.dismissErrors() } }
    val attachmentsState by attachmentsController.state.collectAsState()
    LaunchedEffect(opened) {
        if (!opened.restored) attachmentsController.importSharedFiles(target.sharedFiles)
    }

    // Keep the draft with the place it is written for
    val draftText = form.draftFieldValue.text
    val draftPlace = selectedHost?.takeIf { form.selectedHostId == null || it.id == form.selectedHostId }?.let {
        NewSessionPlace(hostId = it.id, projectPath = effectiveProjectPath, noProject = form.noProject)
    }
    val adding = attachmentsState.isBusy || attachmentsState.isNotEmpty
    LaunchedEffect(opened, draftText, form.pendingPluginMentions, draftPlace, adding) {
        drafts.keep(opened.draft.id, target, draftText, form.pendingPluginMentions, draftPlace, adding)
    }
    DisposableEffect(drafts) { onDispose { drafts.store.flush() } }

    val attachmentPickers = rememberMultiAttachmentPickers(
        onImagesPicked = { uris ->
            stagePickedUris(uris, AttachmentPickMode.IMAGE, appContext, attachmentsController, form) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        },
        onFilesPicked = { uris ->
            stagePickedUris(uris, AttachmentPickMode.FILE, appContext, attachmentsController, form) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        },
        onLauncherUnavailable = { msg -> attachmentsController.reportError(msg) },
    )
    val cameraPicker = rememberCameraAttachmentPicker(
        onPhotoCaptured = { uri, cleanup ->
            val cur = attachmentsController.state.value
            if (cur.items.size + cur.processing >= MAX_ATTACHMENTS_PER_MESSAGE) {
                cleanup()
                attachmentsController.reportError(
                    KettuStrings.tf("Up to %lld attachments per message.", MAX_ATTACHMENTS_PER_MESSAGE),
                )
                return@rememberCameraAttachmentPicker
            }
            attachmentsController.addPickedBatch(
                loads = listOf(
                    suspend {
                        withContext(Dispatchers.IO) {
                            try {
                                readUriAttachment(appContext, uri, AttachmentPickMode.IMAGE)
                            } finally {
                                cleanup()
                            }
                        }
                    },
                ),
                onAdded = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
            )
        },
        onError = { msg -> attachmentsController.reportError(msg) },
    )

    // Slash commands `/`
    val availableSlashCommands = remember(
        selectedHostState?.prepared,
        selectedHostState?.kettuCommands,
        preparedState.preparedForKey,
        startKey,
        effectiveAgentId,
        form.composeKind,
    ) {
        resolveNewSessionSlashCommands(
            prepared = selectedHostState?.prepared,
            preparedForKey = preparedState.preparedForKey,
            expectedKey = startKey,
            agentId = effectiveAgentId,
            kettuCommands = selectedHostState?.kettuCommands.orEmpty(),
            isWorkflowMode = form.composeKind == ComposeKind.Workflow,
        )
    }
    LaunchedEffect(selectedHost?.id, isOnline, form.composeKind) {
        val h = selectedHost ?: return@LaunchedEffect
        if (isOnline && form.composeKind == ComposeKind.Session) h.refreshKettuCommands()
    }
    val activeSlashTrigger = remember(form.draftFieldValue, availableSlashCommands, form.composeKind) {
        if (form.composeKind != ComposeKind.Session) null
        else findActiveSlashTrigger(form.draftFieldValue, availableSlashCommands)
    }
    val inlineSlashCommands = remember(activeSlashTrigger, availableSlashCommands) {
        val trigger = activeSlashTrigger ?: return@remember emptyList()
        filterSlashCommands(availableSlashCommands, trigger.query, limit = 8)
    }

    // `@` mentions (files + plugin mention sources)
    val pluginMentionSources = selectedHostState?.pluginMentionSources.orEmpty()
    val canMention = form.composeKind == ComposeKind.Session && isOnline &&
        (effectiveProjectPath != null || pluginMentionSources.isNotEmpty())
    val activeAtTrigger = remember(form.draftFieldValue, inlineSlashCommands, canMention) {
        if (!canMention || inlineSlashCommands.isNotEmpty()) null
        else findActiveAtTrigger(form.draftFieldValue)
    }
    val filesScopeKey = "${selectedHost?.id.orEmpty()}|${effectiveProjectPath.orEmpty()}"
    LaunchedEffect(activeAtTrigger != null, filesScopeKey, isOnline) {
        val h = selectedHost ?: return@LaunchedEffect
        val path = effectiveProjectPath ?: return@LaunchedEffect
        if (activeAtTrigger == null || !isOnline || form.projectFilesLoadedKey == filesScopeKey) return@LaunchedEffect
        form.loadingProjectFiles = true
        runCatching { h.client.files(path) }
            .onSuccess { list ->
                form.projectFiles = list.paths
                form.projectFilesLoadedKey = filesScopeKey
            }
        form.loadingProjectFiles = false
    }
    val inlineMentionFiles = remember(activeAtTrigger?.query, form.projectFiles, effectiveProjectPath) {
        val trigger = activeAtTrigger ?: return@remember emptyList()
        if (effectiveProjectPath == null || form.projectFiles.isEmpty()) return@remember emptyList()
        val q = trigger.query.trim()
        if (q.isEmpty()) form.projectFiles.take(8) else PathFilter.filter(q, form.projectFiles, 8).matches.map { it.path }
    }
    LaunchedEffect(activeAtTrigger?.query, selectedHost?.id, pluginMentionSources, isOnline) {
        val h = selectedHost
        val trigger = activeAtTrigger
        if (h == null || trigger == null || !isOnline || pluginMentionSources.isEmpty()) {
            form.pluginMentionGroups = emptyList()
            form.loadingPluginMentions = false
            return@LaunchedEffect
        }
        delay(120L)
        form.loadingPluginMentions = true
        val results = coroutineScope {
            pluginMentionSources.map { (pluginRef, decl) ->
                async {
                    runCatching {
                        h.client.searchMentions(
                            pluginId = pluginRef.pluginId,
                            source = decl.id,
                            query = trigger.query,
                        )
                    }.fold(
                        onSuccess = { res ->
                            when (res) {
                                is PluginMentionResult.Found -> PluginMentionGroup(pluginRef, decl, res.items)
                                is PluginMentionResult.Failed -> PluginMentionGroup(
                                    pluginRef,
                                    decl,
                                    emptyList(),
                                    res.error.detail ?: res.error.code,
                                )
                            }
                        },
                        onFailure = { err -> PluginMentionGroup(pluginRef, decl, emptyList(), h.words(err)) },
                    )
                }
            }.awaitAll()
        }
        form.pluginMentionGroups = results
        form.loadingPluginMentions = false
    }

    LaunchedEffect(form.draftFieldValue.text) {
        val text = form.draftFieldValue.text
        if (form.pendingPluginMentions.isNotEmpty()) {
            form.pendingPluginMentions = form.pendingPluginMentions.filter { text.contains("@${it.word}") }
        }
    }

    // Git metadata & workflows & star state
    LaunchedEffect(selectedHost?.id, effectiveProjectPath, isOnline) {
        val h = selectedHost ?: return@LaunchedEffect
        val path = effectiveProjectPath
        if (path == null || !isOnline) {
            if (path == null) form.resetGitState() else form.forgetGitFacts()
            return@LaunchedEffect
        }
        form.loadingBranches = true
        runCatching { h.client.worktreeSettings(path) }.onSuccess { form.worktreeSettings = it }
        runCatching { h.client.gitStatus(path) }.onSuccess { status ->
            form.gitStatus = status
            if (form.worktree.base == null) {
                val base = status.head.branch ?: status.defaultBranch
                if (base != null) form.worktree = form.worktree.copy(base = base)
            }
        }
        runCatching { h.client.gitBranches(path) }.onSuccess { list ->
            form.branchList = list
            if (form.worktree.base == null) {
                val cur = list.branches.firstOrNull { it.current }?.name ?: list.branches.firstOrNull()?.name
                if (cur != null) form.worktree = form.worktree.copy(base = cur)
            }
        }
        form.loadingBranches = false
    }

    LaunchedEffect(selectedHost?.id, isOnline) {
        val h = selectedHost ?: return@LaunchedEffect
        if (!isOnline) {
            form.workflowList = emptyList()
            form.workflowsError = null
            return@LaunchedEffect
        }
        form.loadingWorkflows = true
        form.workflowsError = null
        runCatching { h.client.workflows() }
            .onSuccess { entries ->
                form.workflowList = entries
                if (form.composeKind == ComposeKind.Workflow && entries.none { it.id == form.selectedWorkflowId && it.usable }) {
                    form.chooseWorkflow(null)
                }
            }
            .onFailure { err ->
                form.workflowsError = h.words(err) ?: KettuStrings.t("Unavailable")
            }
        form.loadingWorkflows = false
    }

    LaunchedEffect(selectedHost?.id, isOnline, ui.starDismissed) {
        val h = selectedHost ?: return@LaunchedEffect
        if (ui.starDismissed || !isOnline) return@LaunchedEffect
        runCatching { h.client.starState() }.onSuccess { form.starState = it }
    }

    LaunchedEffect(form.composeKind, selectedHost?.id, effectiveAgentId) {
        form.errorText = null
    }
    LaunchedEffect(preparedState.error) {
        preparedState.error?.let { form.errorText = it }
    }
    LaunchedEffect(form.composeKind) {
        if (form.composeKind == ComposeKind.Workflow && form.activeSheet in setOf(
                NewSessionSheetKind.Commands,
                NewSessionSheetKind.Mode,
                NewSessionSheetKind.Model,
            )
        ) {
            form.activeSheet = NewSessionSheetKind.None
        }
    }

    val pillsState = remember(activeOptions, effectiveAgentId, selectedAgent?.name, form.composeKind) {
        resolveNewSessionComposerPills(
            options = activeOptions,
            agentId = effectiveAgentId,
            agentName = selectedAgent?.name,
            includeMode = form.composeKind == ComposeKind.Session,
        )
    }
    val selectedWorkflow = remember(form.workflowList, form.selectedWorkflowId) {
        form.workflowList.firstOrNull { it.id == form.selectedWorkflowId && it.usable }
    }
    val customFullBranch = remember(form.worktree.customSlug, form.worktreeSettings.branchTemplate) {
        BranchName.named(form.worktree.customSlug.trim().ifEmpty { null }, form.worktreeSettings.branchTemplate)
    }
    val branchError = remember(form.worktree.enabled, customFullBranch) {
        if (form.worktree.enabled && customFullBranch != null) BranchName.problem(customFullBranch) else null
    }
    val noAgent = selectedHost != null && isOnline && usableAgents.isEmpty() && form.composeKind == ComposeKind.Session
    val isEmpty = !form.submitting && form.draftFieldValue.text.isEmpty() && attachmentsState.isEmpty
    val canSend = (form.draftFieldValue.text.isNotBlank() || attachmentsState.isNotEmpty) &&
        !attachmentsState.isBusy &&
        !form.submitting &&
        isOnline &&
        !form.projectNeedsChoice &&
        effectiveAgentId != null &&
        branchError == null &&
        (
            form.composeKind == ComposeKind.Session ||
                (selectedWorkflow != null && effectiveProjectPath != null && attachmentsState.isEmpty)
            )

    val firstModelLabel = remember(selectedHostState, effectiveAgentId, pillsState, form.draftProvider) {
        if (selectedHostState != null && effectiveAgentId != null) {
            val prov = newSessionProvider(form.draftProvider, selectedHostState, effectiveAgentId)
            resolveNewSessionModelDisplay(
                hostState = selectedHostState,
                agentId = effectiveAgentId,
                options = pillsState.modelSheetOptions,
                provider = prov,
                pillsState = pillsState,
            ).compactLabel
        } else {
            null
        }
    }

    val onSubmit: () -> Unit = {
        submitNewSession(
            scope = pageScope,
            host = selectedHost,
            isOnline = isOnline,
            form = form,
            selectedWorkflow = selectedWorkflow,
            customFullBranch = customFullBranch,
            branchError = branchError,
            preparedController = preparedController,
            attachmentsController = attachmentsController,
            onSent = {
                form.draftFieldValue = programmaticDraftValue("")
                form.pendingPluginMentions = emptyList()
                drafts.sent(opened.draft.id)
            },
        )
    }

    val useCouiBlur = Build.VERSION.SDK_INT >= 34
    val hazeState = if (useCouiBlur) null else rememberKettuHazeState()
    val backdropGround by rememberUpdatedState(colors.app)
    val couiBackdrop = if (useCouiBlur) {
        rememberCouiBackdrop(drawSource = {
            drawRect(backdropGround)
            drawContent()
        })
    } else {
        null
    }
    val density = LocalDensity.current
    val topBarOverlayPadding = rememberTopSafeInsetDp() + 54.dp
    val listBottomPadding = with(density) { form.bottomTrayHeightPx.toDp() } + 16.dp
    val titleText = when {
        form.composeKind == ComposeKind.Workflow -> KettuStrings.t("New task")
        !isEmpty -> KettuStrings.t("New session")
        else -> ""
    }
    val titleAlpha by animateFloatAsState(
        targetValue = if (titleText.isNotEmpty()) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "newSessionTopTitle",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.app),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (couiBackdrop != null) Modifier.couiBackdrop(couiBackdrop) else Modifier)
                .then(if (hazeState != null) Modifier.kettuHazeSource(hazeState) else Modifier),
        ) {
            CompositionLocalProvider(
                LocalKettuHazeState provides null,
                LocalCouiContentBackdrop provides null,
            ) {
                NewSessionOpeningBody(
                    app = app,
                    form = form,
                    isEmpty = isEmpty,
                    hosts = ui.hosts,
                    onlineHosts = onlineHosts,
                    hostStates = hostStates,
                    selectedHost = selectedHost,
                    selectedHostState = selectedHostState,
                    usableAgents = usableAgents,
                    noAgent = noAgent,
                    selectedWorkflow = selectedWorkflow,
                    firstModelLabel = firstModelLabel,
                    attachmentsEmpty = attachmentsState.isEmpty,
                    profileName = accountStatus.accountOrNull?.profile?.name,
                    regionSnapshot = regionSnapshot,
                    listTopPadding = topBarOverlayPadding + 4.dp,
                    listBottomPadding = listBottomPadding,
                    onNavigate = onNavigate,
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                )
            }
        }

        ProvideKettuCouiBackdrop(couiBackdrop) {
            CompositionLocalProvider(LocalKettuHazeState provides hazeState) {
                val topBarRow: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .topSafeInsetPadding()
                            .height(54.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        KettuTopBarIconButton(
                            icon = KettuIcon.Back,
                            contentDescription = KettuStrings.t("Back"),
                            onClick = onBack,
                            iconSize = 19.dp,
                        )
                        Text(
                            text = titleText,
                            style = KettuType.navTitle,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(titleAlpha),
                        )
                    }
                }
                Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                    if (couiBackdrop != null) {
                        TopAppBarSurface(
                            modifier = Modifier.fillMaxWidth(),
                            backdrop = couiBackdrop,
                            gradientColor = colors.app,
                            dark = colors.isDark,
                            useCouiBlur = true,
                        ) {
                            CompositionLocalProvider(LocalInsideCouiTopAppBarSurface provides true) {
                                topBarRow()
                            }
                        }
                    } else {
                        KettuBlurredTopBarContainer(
                            modifier = Modifier.fillMaxWidth(),
                            surfaceColor = colors.app,
                            backgroundAlpha = 0.86f,
                        ) {
                            topBarRow()
                        }
                    }
                }

                val shouldShowStar = form.composeKind == ComposeKind.Session &&
                    !ui.starDismissed &&
                    isEmpty &&
                    selectedHost != null &&
                    !noAgent &&
                    form.starState != null &&
                    form.starState?.starred == false

                NewSessionComposerBar(
                    form = form,
                    hosts = ui.hosts,
                    selectedHost = selectedHost,
                    selectedHostState = selectedHostState,
                    onlineHosts = onlineHosts,
                    isOnline = isOnline,
                    isEmpty = isEmpty,
                    shortPhone = configuration.screenHeightDp in 1 until 720,
                    returnToSend = ui.returnToSend,
                    noAgent = noAgent,
                    canSend = canSend,
                    canMention = canMention,
                    hasCamera = cameraPicker.isAvailable,
                    selectedWorkflow = selectedWorkflow,
                    customFullBranch = customFullBranch,
                    branchError = branchError,
                    pillsState = pillsState,
                    attachmentsState = attachmentsState,
                    availableSlashCommands = availableSlashCommands,
                    activeSlashTrigger = activeSlashTrigger,
                    inlineSlashCommands = inlineSlashCommands,
                    activeAtTrigger = activeAtTrigger,
                    inlineMentionFiles = inlineMentionFiles,
                    editorFocusRequester = editorFocusRequester,
                    starPrompt = if (shouldShowStar && selectedHost != null) {
                        {
                            GitHubStarPromptCard(
                                starring = form.starring,
                                canStarViaGh = form.starState?.gh == true,
                                onStar = {
                                    form.starring = true
                                    scope.launch {
                                        if (form.starState?.gh == true) {
                                            runCatching { selectedHost.client.star() }
                                                .onSuccess {
                                                    form.starState = GitHubStarState(gh = true, starred = true)
                                                    app.dismissStar()
                                                    app.showToast(KettuStrings.t("Thank you for starring Kettu!"))
                                                }
                                                .onFailure {
                                                    runCatching {
                                                        selectedHost.client.starOpened()
                                                        CustomTabsIntent.Builder().build()
                                                            .launchUrl(context, Uri.parse("https://github.com/KettuAI/Kettu"))
                                                    }
                                                }
                                        } else {
                                            runCatching { selectedHost.client.starOpened() }
                                            runCatching {
                                                CustomTabsIntent.Builder().build()
                                                    .launchUrl(context, Uri.parse("https://github.com/KettuAI/Kettu"))
                                            }
                                            app.dismissStar()
                                        }
                                        form.starring = false
                                    }
                                },
                                onDismiss = {
                                    app.dismissStar()
                                    scope.launch { runCatching { selectedHost.client.dismissStar() } }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    } else null,
                    onPickImages = { attachmentPickers.pickImages() },
                    onTakePhoto = { cameraPicker.capturePhoto() },
                    onPickFiles = { attachmentPickers.pickFiles() },
                    onInsertMention = {
                        val cur = form.draftFieldValue
                        val caret = cur.selection.end.coerceIn(0, cur.text.length)
                        val before = cur.text.substring(0, caret)
                        val after = cur.text.substring(caret)
                        val sep = if (before.isEmpty() || before.last().isWhitespace()) "" else " "
                        form.draftFieldValue = programmaticDraftValue("$before$sep@$after", cursor = before.length + sep.length + 1)
                        runCatching { editorFocusRequester.requestFocus() }
                    },
                    onOpenCommands = {
                        selectedHost?.takeIf { isOnline }?.let { h ->
                            scope.launch { h.refreshKettuCommands() }
                        }
                        form.activeSheet = NewSessionSheetKind.Commands
                    },
                    onOpenWorkflowDetail = { hostId, wfId ->
                        onNavigate(AppRoute.WorkflowDetail(hostId, wfId))
                    },
                    onBrowseMarketplaceWorkflows = { hostId ->
                        onNavigate(AppRoute.Marketplace(hostId, MarketTabKind.Discover, initialFilter = "workflows"))
                    },
                    onAddComputer = { onNavigate(AppRoute.AddComputer) },
                    onRemoveAttachment = { id ->
                        form.errorText = null
                        attachmentsController.remove(id)
                    },
                    onDismissAttachmentErrors = { attachmentsController.dismissErrors() },
                    onSubmit = onSubmit,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .imePadding()
                        .onSizeChanged { form.bottomTrayHeightPx = it.height },
                )
            }
        }
    }

    NewSessionModalDrawers(
        app = app,
        scope = scope,
        form = form,
        hosts = ui.hosts,
        hostStates = hostStates,
        selectedHost = selectedHost,
        selectedHostState = selectedHostState,
        isOnline = isOnline,
        usableAgents = usableAgents,
        availableSlashCommands = availableSlashCommands,
        pillsState = pillsState,
        preparedState = preparedState,
        preparedController = preparedController,
        selectedWorkflow = selectedWorkflow,
        regionSnapshot = regionSnapshot,
        editorFocusRequester = editorFocusRequester,
        onNavigate = onNavigate,
    )
}

@Composable
private fun NewSessionOpeningBody(
    app: AppModel,
    form: NewSessionFormState,
    isEmpty: Boolean,
    hosts: List<HostModel>,
    onlineHosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    selectedHost: HostModel?,
    selectedHostState: HostUiState?,
    usableAgents: List<AgentStatus>,
    noAgent: Boolean,
    selectedWorkflow: WorkflowEntry?,
    firstModelLabel: String?,
    attachmentsEmpty: Boolean,
    profileName: String?,
    regionSnapshot: RelayRegionService.Snapshot,
    listTopPadding: Dp,
    listBottomPadding: Dp,
    onNavigate: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(scrollState) {
        scrollState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                keyboard?.hide()
            }
        }
    }
    val openingAlpha by animateFloatAsState(
        targetValue = if (isEmpty) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "newSessionOpeningAlpha",
    )

    Column(
        modifier = modifier
            .kettuCouiVerticalScroll(scrollState)
            .padding(top = listTopPadding, bottom = listBottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val wf = selectedWorkflow?.workflow
        if (form.composeKind == ComposeKind.Workflow && selectedWorkflow != null && wf != null && selectedHostState != null) {
            val notes = buildList {
                if (!attachmentsEmpty) {
                    add(KettuStrings.t("A task takes text only: remove the attachments to send it."))
                }
                if (form.effectiveProjectPath == null) {
                    add(KettuStrings.t("Choose a project above to run a workflow."))
                }
            }
            NewSessionTaskSteps(
                entry = selectedWorkflow,
                workflow = wf,
                hostState = selectedHostState,
                usableAgents = usableAgents,
                firstAgentId = form.effectiveAgentId,
                firstModelLabel = firstModelLabel,
                taskPins = form.stepPins,
                notes = notes,
                onPickStep = { step, index -> form.activeStepPick = step to index },
            )
        } else {
            Box(modifier = Modifier.alpha(openingAlpha)) {
                NewSessionHero(
                    hosts = hosts,
                    hostStates = hostStates,
                    profileName = profileName,
                    nowMs = form.nowMs,
                )
            }
            when {
                onlineHosts.isEmpty() || selectedHost == null || selectedHostState == null -> {
                    NewSessionNoHostCard(
                        pairedHosts = hosts,
                        hostStates = hostStates,
                        regionSnapshot = regionSnapshot,
                        relayMain = app.regions.main,
                        nowMs = form.nowMs,
                        onAddComputer = { onNavigate(AppRoute.AddComputer) },
                    )
                }
                noAgent -> {
                    NewSessionAgentGuideCard(
                        host = selectedHost,
                        hostState = selectedHostState,
                        onOpenAgentDetail = { aid -> onNavigate(AppRoute.AgentDetail(selectedHost.id, aid)) },
                        onOpenManageAgents = {
                            onNavigate(AppRoute.HostManage(selectedHost.id, HostManagePage.Harnesses))
                        },
                    )
                }
                else -> {
                    Box(modifier = Modifier.alpha(openingAlpha)) {
                        NewSessionPickUpList(
                            hosts = hosts,
                            hostStates = hostStates,
                            onOpenSession = { hid, sid -> onNavigate(AppRoute.Session(SessionRef(hid, sid))) },
                            enabled = isEmpty,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewSessionComposerBar(
    form: NewSessionFormState,
    hosts: List<HostModel>,
    selectedHost: HostModel?,
    selectedHostState: HostUiState?,
    onlineHosts: List<HostModel>,
    isOnline: Boolean,
    isEmpty: Boolean,
    shortPhone: Boolean,
    returnToSend: Boolean,
    noAgent: Boolean,
    canSend: Boolean,
    canMention: Boolean,
    hasCamera: Boolean,
    selectedWorkflow: WorkflowEntry?,
    customFullBranch: String?,
    branchError: String?,
    pillsState: NewSessionComposerPillsState,
    attachmentsState: NewSessionAttachmentsState,
    availableSlashCommands: List<SlashCommand>,
    activeSlashTrigger: SlashTrigger?,
    inlineSlashCommands: List<SlashCommand>,
    activeAtTrigger: AtMentionTrigger?,
    inlineMentionFiles: List<String>,
    editorFocusRequester: FocusRequester,
    starPrompt: (@Composable () -> Unit)?,
    onPickImages: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickFiles: () -> Unit,
    onInsertMention: () -> Unit,
    onOpenCommands: () -> Unit,
    onOpenWorkflowDetail: (hostId: String, workflowId: String) -> Unit,
    onBrowseMarketplaceWorkflows: (hostId: String) -> Unit,
    onAddComputer: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onDismissAttachmentErrors: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val haptic = LocalHapticFeedback.current
    val draft = form.draftFieldValue.text
    val effectiveAgentId = form.effectiveAgentId
    val isWorkflow = form.composeKind == ComposeKind.Workflow
    val isGitRepo = form.gitStatus?.repo != null && form.gitStatus?.head?.oid != null
    val gitBase = form.gitStatus?.head?.branch ?: form.gitStatus?.defaultBranch

    fun workflowMenuItems(): List<PopItem> {
        val host = selectedHost ?: return emptyList()
        val chosen = selectedWorkflow?.id
        val items = mutableListOf<PopItem>()
        form.workflowList.forEach { entry ->
            val blockWord = workflowBlockWord(entry)
            val isWarm = entry.approval == WorkflowApproval.PENDING || entry.approval == WorkflowApproval.CHANGED
            items += PopItem(
                name = entry.workflow?.text()?.first?.ifBlank { entry.name } ?: entry.name,
                icon = KettuIcon.Flow,
                value = blockWord,
                warm = isWarm,
                on = entry.id == chosen,
                action = {
                    if (entry.usable && blockWord == null) {
                        form.chooseWorkflow(entry.id)
                    } else {
                        onOpenWorkflowDetail(host.id, entry.id)
                    }
                },
            )
        }
        if (form.loadingWorkflows && form.workflowList.isEmpty()) {
            items += PopItem(name = KettuStrings.t("Reading the workflows…"), enabled = false)
        } else if (!form.workflowsError.isNullOrBlank() && form.workflowList.isEmpty()) {
            items += PopItem(name = form.workflowsError!!, enabled = false)
        }
        if (items.isNotEmpty()) items += PopItem.line
        items += PopItem(
            name = KettuStrings.t("Find more in the Marketplace"),
            icon = KettuIcon.Marketplace,
            action = { onBrowseMarketplaceWorkflows(host.id) },
        )
        return items
    }

    ComposerBottomBackdrop(
        modifier = modifier,
        fadeHeight = 16.dp,
        surfaceColor = colors.app,
        applyBottomInsets = true,
    ) {
        form.errorText?.takeIf { it.isNotBlank() }?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.dangerTint)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KettuIconView(icon = KettuIcon.AlertCircle, size = 15.dp, tint = colors.dangerStrong)
                SelectionContainer(modifier = Modifier.weight(1f)) {
                    Text(text = err, style = KettuType.facts, color = colors.dangerStrong)
                }
            }
        }

        AnimatedVisibility(
            visible = inlineSlashCommands.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            InlineSlashCommandPopup(
                commands = inlineSlashCommands,
                onPick = { cmd ->
                    form.draftFieldValue = applySlashCommandSelection(
                        current = form.draftFieldValue,
                        chosen = cmd,
                        availableCommands = availableSlashCommands,
                        trigger = activeSlashTrigger,
                    )
                    form.errorText = null
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
            )
        }

        val showMentionPopup = activeAtTrigger != null &&
            inlineSlashCommands.isEmpty() &&
            (
                inlineMentionFiles.isNotEmpty() ||
                    form.pluginMentionGroups.any { it.items.isNotEmpty() || !it.failure.isNullOrBlank() } ||
                    form.loadingProjectFiles ||
                    form.loadingPluginMentions
                )
        AnimatedVisibility(
            visible = showMentionPopup,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            NewSessionMentionPopup(
                files = inlineMentionFiles,
                pluginGroups = form.pluginMentionGroups,
                loading = form.loadingProjectFiles || form.loadingPluginMentions,
                onPickFile = { path ->
                    form.draftFieldValue = applyAtMentionSelection(
                        current = form.draftFieldValue,
                        token = path,
                        trigger = activeAtTrigger,
                    )
                    form.errorText = null
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onPickPlugin = { group, item ->
                    val ref = group.toRef(item)
                    form.draftFieldValue = applyAtMentionSelection(
                        current = form.draftFieldValue,
                        token = ref.word,
                        trigger = activeAtTrigger,
                    )
                    form.pendingPluginMentions = (form.pendingPluginMentions + ref).distinctBy {
                        "${it.pluginId}:${it.source}:${it.item}"
                    }
                    form.errorText = null
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
            )
        }

        if (isEmpty && starPrompt != null) {
            starPrompt()
        }

        KettuGlassComposerTray(
            modifier = Modifier
                .padding(top = 4.dp)
                .alpha(if (onlineHosts.isEmpty()) 0.45f else 1f),
            folded = false,
            footer = {
                NewSessionTrayFooterRow(
                    hosts = hosts,
                    selectedHost = selectedHost,
                    selectedHostState = selectedHostState,
                    projectPath = form.effectiveProjectPath,
                    noProject = form.noProject,
                    projectNeedsChoice = form.projectNeedsChoice,
                    isOnline = isOnline,
                    isWorkflow = isWorkflow,
                    isGitRepo = isGitRepo,
                    gitBase = gitBase,
                    inWorktree = form.worktree.enabled,
                    hasBranchError = branchError != null,
                    onOpenProject = { form.activeSheet = NewSessionSheetKind.Project },
                    onOpenWorktree = { form.activeSheet = NewSessionSheetKind.Worktree },
                    onAddComputer = onAddComputer,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 5.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ComposerAttachmentCardsStrip(
                    attachments = attachmentsState.previewAttachments,
                    uploadingCount = attachmentsState.processing,
                    errors = attachmentsState.errors,
                    onRemoveAttachment = onRemoveAttachment,
                    onDismissErrors = onDismissAttachmentErrors,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                val activeRole = form.activeRole
                if (form.pendingPluginMentions.isNotEmpty() || (activeRole != null && !isWorkflow)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (activeRole != null && !isWorkflow) {
                            item(key = "role:${activeRole.ref}") {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.subtle)
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    KettuIconView(icon = KettuIcon.User, size = 11.dp, tint = colors.ink2)
                                    Text(
                                        text = activeRole.title,
                                        style = KettuType.tag.copy(fontWeight = FontWeight.Medium),
                                        color = colors.ink2,
                                        maxLines = 1,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                form.activeRole = null
                                                form.pendingRoleModel = null
                                                form.pendingRoleEffort = null
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        KettuIconView(icon = KettuIcon.Close, size = 10.dp, tint = colors.ink3)
                                    }
                                }
                            }
                        }
                        items(
                            items = form.pendingPluginMentions,
                            key = { "${it.pluginId}:${it.source}:${it.item}" },
                        ) { ref ->
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.controlTint)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                KettuIconView(icon = KettuIcon.At, size = 11.dp, tint = colors.control)
                                Text(
                                    text = ref.name.ifBlank { ref.word },
                                    style = KettuType.tag.copy(fontWeight = FontWeight.Medium),
                                    color = colors.control,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            form.pendingPluginMentions = form.pendingPluginMentions.filterNot {
                                                it.pluginId == ref.pluginId &&
                                                    it.source == ref.source &&
                                                    it.item == ref.item
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    KettuIconView(icon = KettuIcon.Close, size = 10.dp, tint = colors.control)
                                }
                            }
                        }
                    }
                }

                val minLines = if (shortPhone) 1 else 2
                val maxLines = if (shortPhone) 4 else 6
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .heightIn(min = if (shortPhone) 38.dp else 54.dp, max = 148.dp),
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = if (isWorkflow) {
                                KettuStrings.t("What should it build?")
                            } else {
                                KettuStrings.t("Describe a task…")
                            },
                            style = KettuType.body,
                            color = colors.faint,
                        )
                    }
                    BasicTextField(
                        value = form.draftFieldValue,
                        onValueChange = {
                            form.draftFieldValue = it
                            form.errorText = null
                        },
                        enabled = onlineHosts.isNotEmpty(),
                        textStyle = KettuType.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.control),
                        minLines = minLines,
                        maxLines = maxLines,
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (returnToSend) ImeAction.Send else ImeAction.Default,
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (returnToSend && canSend) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSubmit()
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(editorFocusRequester)
                            .keepsFocus("draft")
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                if (keyEvent.key != Key.Enter && keyEvent.key != Key.NumPadEnter) {
                                    return@onPreviewKeyEvent false
                                }
                                val action = ReturnKeyPolicy.resolveHardwareReturn(
                                    returnToSend = returnToSend,
                                    hasSubmitHandler = canSend,
                                    isComposing = form.draftFieldValue.composition != null,
                                    modifiers = ReturnKeyModifiers(
                                        shift = keyEvent.isShiftPressed,
                                        alt = keyEvent.isAltPressed,
                                        meta = keyEvent.isMetaPressed,
                                        ctrl = keyEvent.isCtrlPressed,
                                    ),
                                )
                                if (action == ReturnKeyAction.SUBMIT) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSubmit()
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val plusEnabled = !form.submitting && isOnline
                    PopButton(
                        items = {
                            buildList {
                                if (!isWorkflow) {
                                    add(
                                        PopItem.tiles(
                                            buildList {
                                                add(
                                                    PopItem(
                                                        name = KettuStrings.t("Photos"),
                                                        icon = KettuIcon.Image,
                                                        enabled = plusEnabled,
                                                        action = onPickImages,
                                                    ),
                                                )
                                                if (hasCamera) {
                                                    add(
                                                        PopItem(
                                                            name = KettuStrings.t("Camera"),
                                                            icon = KettuIcon.Camera,
                                                            enabled = plusEnabled,
                                                            action = onTakePhoto,
                                                        ),
                                                    )
                                                }
                                                add(
                                                    PopItem(
                                                        name = KettuStrings.t("Files"),
                                                        icon = KettuIcon.File,
                                                        enabled = plusEnabled,
                                                        action = onPickFiles,
                                                    ),
                                                )
                                            },
                                        ),
                                    )
                                    add(PopItem.line)
                                    add(
                                        PopItem(
                                            name = KettuStrings.t("Mention"),
                                            icon = KettuIcon.At,
                                            enabled = canMention,
                                            action = onInsertMention,
                                        ),
                                    )
                                    add(
                                        PopItem(
                                            name = KettuStrings.t("Slash commands"),
                                            icon = KettuIcon.Slash,
                                            enabled = availableSlashCommands.isNotEmpty(),
                                            action = onOpenCommands,
                                        ),
                                    )
                                }
                                if (selectedHost != null && isOnline && form.effectiveProjectPath != null) {
                                    add(
                                        PopItem(
                                            name = KettuStrings.t("Run a workflow"),
                                            icon = KettuIcon.Flow,
                                            more = workflowMenuItems(),
                                        ),
                                    )
                                }
                            }
                        },
                        label = KettuStrings.t("Add"),
                        enabled = plusEnabled,
                        kept = "new-session-plus",
                        modifier = Modifier
                            .size(width = 34.dp, height = 40.dp)
                            .alpha(if (plusEnabled) 1f else 0.45f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            KettuIconView(
                                icon = KettuIcon.Plus,
                                size = 20.dp,
                                tint = colors.threadMuted,
                            )
                        }
                    }

                    ComposerModeAndModel(
                        modifier = Modifier.weight(1f),
                        mode = { showLabel ->
                            if (!isWorkflow) {
                                pillsState.mode?.let { modePill ->
                                    ComposerModeIconButton(
                                        modeValue = modePill.value,
                                        modeName = modePill.rawLabel,
                                        open = form.activeSheet == NewSessionSheetKind.Mode,
                                        enabled = !form.submitting && isOnline,
                                        showShortLabel = showLabel,
                                        onClick = { form.activeSheet = NewSessionSheetKind.Mode },
                                    )
                                }
                            }
                        },
                        model = { compact ->
                            when {
                                isWorkflow && selectedWorkflow != null && selectedHost != null -> {
                                    val wfName = selectedWorkflow.workflow?.text()?.first?.ifBlank { selectedWorkflow.name }
                                        ?: selectedWorkflow.name
                                    PopButton(
                                        items = {
                                            listOf(
                                                PopItem(
                                                    name = KettuStrings.t("No workflow"),
                                                    icon = KettuIcon.Chat,
                                                    action = { form.chooseWorkflow(null) },
                                                ),
                                                PopItem(
                                                    name = KettuStrings.t("Other workflows"),
                                                    icon = KettuIcon.Flow,
                                                    more = workflowMenuItems(),
                                                ),
                                                PopItem.line,
                                                PopItem(
                                                    name = KettuStrings.t("Pace"),
                                                    icon = KettuIcon.Speed,
                                                    value = paceLabel(form.selectedPace),
                                                    more = listOf(Pace.QUICK, Pace.BALANCED, Pace.THOROUGH).map { opt ->
                                                        PopItem(
                                                            name = paceLabel(opt),
                                                            on = form.selectedPace == opt,
                                                            action = { form.selectedPace = opt },
                                                        )
                                                    },
                                                ),
                                                PopItem(
                                                    name = KettuStrings.t("Open workflow"),
                                                    icon = KettuIcon.Settings,
                                                    action = { onOpenWorkflowDetail(selectedHost.id, selectedWorkflow.id) },
                                                ),
                                            )
                                        },
                                        label = wfName,
                                        kept = "new-session-workflow",
                                        modifier = Modifier.heightIn(min = 34.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            KettuIconView(icon = KettuIcon.Flow, size = 15.dp, tint = colors.ink)
                                            Text(
                                                text = wfName,
                                                style = KettuType.facts.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 170.dp),
                                            )
                                            KettuIconView(icon = KettuIcon.ChevronDown, size = 12.dp, tint = colors.threadFaint)
                                        }
                                    }
                                }
                                form.agentNeedsChoice -> {
                                    Text(
                                        text = KettuStrings.t("Choose agent"),
                                        style = KettuType.buttonSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                        color = colors.control,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { form.activeSheet = NewSessionSheetKind.Agent }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                    )
                                }
                                noAgent -> {
                                    Text(
                                        text = KettuStrings.t("No agent"),
                                        style = KettuType.buttonSmall,
                                        color = colors.faint,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                }
                                effectiveAgentId != null -> {
                                    val activeNewProv = selectedHostState?.let {
                                        newSessionProvider(form.draftProvider, it, effectiveAgentId)
                                    }
                                    val display = resolveNewSessionModelDisplay(
                                        hostState = selectedHostState,
                                        agentId = effectiveAgentId,
                                        options = pillsState.modelSheetOptions,
                                        provider = activeNewProv,
                                        pillsState = pillsState,
                                    )
                                    ModelComposerPill(
                                        agentId = display.agentId,
                                        modelName = display.modelName,
                                        origin = display.origin,
                                        activeSpeed = display.activeSpeed,
                                        effortLabel = display.effortLabel,
                                        ultracodeOn = display.ultracodeOn,
                                        compactSpeed = compact,
                                        online = isOnline,
                                        open = form.activeSheet == NewSessionSheetKind.Model,
                                        onClick = { form.activeSheet = NewSessionSheetKind.Model },
                                    )
                                }
                            }
                        },
                    )

                    val sendLabel = if (isWorkflow) {
                        KettuStrings.t("Start task")
                    } else {
                        KettuStrings.t("Start session")
                    }
                    val sendInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 40.dp)
                            .semantics {
                                contentDescription = sendLabel
                                role = Role.Button
                            }
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = sendInteraction,
                                indication = null,
                                enabled = canSend,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSubmit()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (form.submitting) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.inkFill),
                                contentAlignment = Alignment.Center,
                            ) {
                                DotMatrix(size = 14.dp, color = colors.onFill, animated = true)
                            }
                        } else {
                            ComposerSendFace(
                                face = if (canSend) SendFace.Send else SendFace.Idle,
                                modifier = Modifier.kettuPressScale(
                                    pressedScale = 0.90f,
                                    enabled = canSend,
                                    interactionSource = sendInteraction,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewSessionTrayFooterRow(
    hosts: List<HostModel>,
    selectedHost: HostModel?,
    selectedHostState: HostUiState?,
    projectPath: String?,
    noProject: Boolean,
    projectNeedsChoice: Boolean,
    isOnline: Boolean,
    isWorkflow: Boolean,
    isGitRepo: Boolean,
    gitBase: String?,
    inWorktree: Boolean,
    hasBranchError: Boolean,
    onOpenProject: () -> Unit,
    onOpenWorktree: () -> Unit,
    onAddComputer: () -> Unit,
) {
    val colors = Palette.colors
    val trayStyle = KettuType.facts.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    val selectedProject = remember(projectPath, noProject, projectNeedsChoice, selectedHostState?.projects) {
        if (projectPath == null || noProject || projectNeedsChoice) null
        else selectedHostState?.projects?.firstOrNull { it.path == projectPath }
    }
    val dimmed = selectedHost != null && !isOnline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .alpha(if (dimmed) 0.5f else 1f)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (selectedHost == null || hosts.isEmpty()) {
                val addInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(interactionSource = addInteraction, indication = null, onClick = onAddComputer),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    KettuIconView(icon = KettuIcon.Plus, size = 14.dp, tint = colors.control)
                    Text(
                        text = KettuStrings.t("Add a computer"),
                        style = trayStyle,
                        color = colors.control,
                        maxLines = 1,
                    )
                }
            } else {
                val projInteraction = remember { MutableInteractionSource() }
                val projPressed by projInteraction.collectIsPressedAsState()
                val projLabel = when {
                    projectNeedsChoice -> KettuStrings.t("Choose a project")
                    noProject || projectPath == null -> KettuStrings.t("No project")
                    else -> selectedProject?.name ?: ProjectRpcActions.folderName(projectPath)
                }
                Row(
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (projPressed) colors.hover else Color.Transparent)
                        .clickable(
                            interactionSource = projInteraction,
                            indication = null,
                            enabled = hosts.isNotEmpty(),
                            onClick = onOpenProject,
                        )
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TwoPartTrayPlaceLayout(
                        gap = 10.dp,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (projectNeedsChoice || noProject || projectPath == null) {
                                DashedFolderMark(size = 15.dp, color = colors.ink2)
                            } else {
                                ProjectIconMark(
                                    icon = selectedProject?.icon,
                                    size = 15.dp,
                                    defaultTint = colors.ink2,
                                    iconDefaultTint = colors.ink2,
                                    isRepository = selectedProject?.isRepository == true || isGitRepo,
                                )
                            }
                            Text(
                                text = projLabel,
                                style = trayStyle,
                                color = if (projectNeedsChoice) colors.control else colors.ink2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (hosts.size > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HostSystemIcon(system = selectedHostState?.platform, size = 14.dp, tint = colors.ink2)
                                Text(
                                    text = selectedHostState?.name ?: selectedHost.knownHost.name,
                                    style = trayStyle,
                                    color = colors.ink2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    KettuIconView(icon = KettuIcon.ChevronDown, size = 11.dp, tint = colors.faint)
                }
            }
        }

        if (isWorkflow) {
            if (gitBase != null) {
                Row(
                    modifier = Modifier.heightIn(min = 34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    KettuIconView(icon = KettuIcon.Branch, size = 14.dp, tint = colors.ink2)
                    Text(
                        text = KettuStrings.t("Worktree"),
                        style = trayStyle,
                        color = colors.ink2,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        } else if (selectedHost != null && isGitRepo) {
            val wtInteraction = remember { MutableInteractionSource() }
            val wtPressed by wtInteraction.collectIsPressedAsState()
            Row(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (wtPressed) colors.hover else Color.Transparent)
                    .clickable(
                        interactionSource = wtInteraction,
                        indication = null,
                        onClick = onOpenWorktree,
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (inWorktree && hasBranchError) {
                    KettuIconView(icon = KettuIcon.Alert, size = 14.dp, tint = colors.danger)
                } else {
                    KettuIconView(icon = KettuIcon.Branch, size = 14.dp, tint = colors.ink2)
                }
                Text(
                    text = KettuStrings.t(if (inWorktree) "Worktree" else "Local"),
                    style = trayStyle,
                    color = colors.ink2,
                    maxLines = 1,
                    softWrap = false,
                )
                KettuIconView(icon = KettuIcon.ChevronDown, size = 11.dp, tint = colors.faint)
            }
        }
    }
}

private fun paceLabel(pace: Pace): String = when (pace) {
    Pace.QUICK -> KettuStrings.t("Quick")
    Pace.BALANCED -> KettuStrings.t("Balanced")
    Pace.THOROUGH -> KettuStrings.t("Thorough")
}

private fun workflowBlockWord(entry: WorkflowEntry): String? = when {
    entry.approval == WorkflowApproval.PENDING -> KettuStrings.t("Needs approval")
    entry.approval == WorkflowApproval.CHANGED -> KettuStrings.t("Changed")
    entry.workflow == null || entry.problems.isNotEmpty() -> KettuStrings.t("Has problems")
    !entry.usable -> KettuStrings.t("Unavailable")
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewSessionModalDrawers(
    app: AppModel,
    scope: CoroutineScope,
    form: NewSessionFormState,
    hosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    selectedHost: HostModel?,
    selectedHostState: HostUiState?,
    isOnline: Boolean,
    usableAgents: List<AgentStatus>,
    availableSlashCommands: List<SlashCommand>,
    pillsState: NewSessionComposerPillsState,
    preparedState: NewSessionPreparedState,
    preparedController: NewSessionPreparedSessionController,
    selectedWorkflow: WorkflowEntry?,
    regionSnapshot: RelayRegionService.Snapshot,
    editorFocusRequester: FocusRequester,
    onNavigate: (AppRoute) -> Unit,
) {
    val colors = Palette.colors
    val haptic = LocalHapticFeedback.current
    val dismissSheet = { form.activeSheet = NewSessionSheetKind.None }

    val wtPath = form.effectiveProjectPath
    KettuDrawer(
        visible = form.activeSheet == NewSessionSheetKind.Worktree && selectedHost != null && wtPath != null,
        onClose = dismissSheet,
        height = if (form.worktree.enabled) DrawerHeight.Half(516.dp) else DrawerHeight.Fit,
        title = KettuStrings.t("Where it works"),
        fill = colors.desk,
    ) {
        if (selectedHost != null && wtPath != null) {
            NewSessionWorktreeSheetContent(
                choice = form.worktree,
                settings = form.worktreeSettings,
                branchList = form.branchList,
                gitStatus = form.gitStatus,
                loading = form.loadingBranches,
                onChange = { form.worktree = it },
                onOpenWorktreeSettings = {
                    dismissSheet()
                    onNavigate(AppRoute.ProjectWorktreeSettings(selectedHost.id, wtPath))
                },
                onDone = dismissSheet,
            )
        }
    }

    val activeStep = form.activeStepPick?.first
    val activeStepName = activeStep?.let { st ->
        selectedWorkflow?.workflow?.stepName(st.id) ?: st.name
    }.orEmpty()
    NewSessionStepPickerDrawer(
        step = activeStep,
        stepName = activeStepName,
        usableAgents = usableAgents,
        currentPick = activeStep?.let { form.stepPins[it.id] },
        onSelectAuto = { activeStep?.let { form.stepPins.remove(it.id) } },
        onSelectAgent = { agent -> activeStep?.let { form.stepPins[it.id] = StepPick(agentId = agent.id) } },
        onDismiss = { form.activeStepPick = null },
    )

    KeptPart("sheet", open = form.activeSheet != NewSessionSheetKind.None) {
        when (form.activeSheet) {
            NewSessionSheetKind.None,
            NewSessionSheetKind.Computer,
            NewSessionSheetKind.Worktree,
            NewSessionSheetKind.Attach,
            -> Unit

            NewSessionSheetKind.Project -> {
                NewSessionProjectDrawer(
                    hosts = hosts,
                    hostStates = hostStates,
                    selectedHostId = selectedHost?.id,
                    selectedPath = form.effectiveProjectPath,
                    noProject = form.noProject,
                    projectNeedsChoice = form.projectNeedsChoice,
                    allowNoProject = true,
                    regionSnapshot = regionSnapshot,
                    relayMain = app.regions.main,
                    nowMs = form.nowMs,
                    onPick = { host, path ->
                        val nextState = hostStates[host.id] ?: host.state.value
                        form.selectHostAndProject(host, path, selectedHost?.id, selectedHostState, nextState)
                    },
                    onOpenFolder = { host ->
                        val nextState = hostStates[host.id] ?: host.state.value
                        if (host.id != selectedHost?.id) {
                            form.switchHost(host, selectedHost?.id, selectedHostState, nextState)
                        }
                        form.activeSheet = NewSessionSheetKind.FolderBrowser
                    },
                    onImportSessions = { host ->
                        val st = hostStates[host.id] ?: host.state.value
                        val targetProj = form.effectiveProjectPath?.let { p ->
                            st.projects.firstOrNull { it.path == p }
                        } ?: st.projects.firstOrNull { !it.missing && it.archivedAt == null }
                        form.importingProject = targetProj
                    },
                    onOpenHost = { hostId -> onNavigate(AppRoute.Host(hostId)) },
                    onDismiss = dismissSheet,
                )
            }

            NewSessionSheetKind.FolderBrowser -> {
                if (selectedHost != null && selectedHostState != null) {
                    val h = selectedHost
                    ProjectFolderBrowserSheet(
                        host = h,
                        actionLabel = KettuStrings.t("Open"),
                        verbLabel = KettuStrings.t("Opens"),
                        note = KettuStrings.tf(
                            "The project stays on %@ and is not copied to this device; the agent reads and writes it there.",
                            selectedHostState.name,
                        ),
                        onDismiss = dismissSheet,
                        onChoose = { pickedPath ->
                            val added = h.client.addProject(pickedPath)
                            form.selectProject(added.path)
                            scope.launch { h.refreshAll() }
                        },
                    )
                }
            }

            NewSessionSheetKind.Agent -> {
                if (selectedHost != null && selectedHostState != null) {
                    NewSessionAgentSheet(
                        host = selectedHost,
                        hostState = selectedHostState,
                        selectedAgentId = form.effectiveAgentId,
                        agentNeedsChoice = form.agentNeedsChoice,
                        roles = form.hostRoles,
                        activeRoleRef = form.activeRole?.ref,
                        onSelectAgent = { form.selectAgent(it) },
                        onSelectRole = { form.selectRole(it, usableAgents) },
                        onSignIn = { status -> onNavigate(AppRoute.AgentDetail(selectedHost.id, status.id)) },
                        onOpenAgentDetail = { status -> onNavigate(AppRoute.AgentDetail(selectedHost.id, status.id)) },
                        onManageAgents = { onNavigate(AppRoute.HostManage(selectedHost.id, HostManagePage.Harnesses)) },
                        onDismiss = dismissSheet,
                    )
                }
            }

            NewSessionSheetKind.Commands -> {
                SlashCommandsSheet(
                    commands = availableSlashCommands,
                    onPick = { cmd ->
                        form.draftFieldValue = applySlashCommandSelection(
                            current = form.draftFieldValue,
                            chosen = cmd,
                            availableCommands = availableSlashCommands,
                        )
                        form.errorText = null
                        dismissSheet()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        runCatching { editorFocusRequester.requestFocus() }
                    },
                    onDismiss = dismissSheet,
                )
            }

            NewSessionSheetKind.Mode -> {
                val modeOption = pillsState.mode?.option
                if (modeOption != null) {
                    PermissionModeSheet(
                        option = modeOption,
                        running = false,
                        onSelect = { chosen ->
                            val choice = modeOption.choices.orEmpty().firstOrNull { it.value == chosen }
                            val apply = {
                                preparedController.pickOption(
                                    host = selectedHost,
                                    agentId = form.effectiveAgentId,
                                    optionId = modeOption.id,
                                    value = ConfigValue.Text(chosen),
                                )
                            }
                            if (choice == null) {
                                apply()
                            } else {
                                scope.pickMode(
                                    lock = app.lock,
                                    choice = choice,
                                    current = (modeOption.value as? ConfigValue.Text)?.value,
                                    pick = apply,
                                )
                            }
                        },
                        onDismiss = dismissSheet,
                    )
                }
            }

            NewSessionSheetKind.Model -> {
                val aid = form.effectiveAgentId
                if (selectedHost != null && aid != null) {
                    val activeNewProv = selectedHostState?.let { newSessionProvider(form.draftProvider, it, aid) }
                    ModelPickerSheet(
                        agentId = aid,
                        host = selectedHost,
                        options = pillsState.modelSheetOptions,
                        running = false,
                        isOnline = isOnline,
                        loading = preparedState.isRefreshingOptions,
                        activeProvider = activeNewProv,
                        baseProvider = activeNewProv,
                        hasTurns = false,
                        roles = form.hostRoles,
                        activeRoleRef = form.activeRole?.ref,
                        onSelectRole = { role ->
                            if (role == null) {
                                form.activeRole = null
                                form.pendingRoleModel = null
                                form.pendingRoleEffort = null
                            } else {
                                form.selectRole(role, usableAgents)
                            }
                        },
                        onManageAgents = {
                            onNavigate(AppRoute.HostManage(selectedHost.id, HostManagePage.Harnesses))
                        },
                        showAgentHeader = true,
                        switchAgentFooterNote = "",
                        onPickProvider = { selection ->
                            val officialDisabled = selectedHost.isOfficialDisabled(aid)
                            if (selection.provider != null || !officialDisabled) {
                                form.markAgentUserSelected()
                                val nextArg = if (selection.provider != null) {
                                    SessionProviderArg.Provider(
                                        SessionProviderView(
                                            providerId = selection.provider.id,
                                            model = selection.modelId,
                                            protocol = selection.protocol,
                                        ),
                                    )
                                } else {
                                    SessionProviderArg.Official
                                }
                                form.draftProvider = nextArg
                                preparedController.setProvider(selectedHost, nextArg)
                                val agentCfg = selectedHost.agentProviderConfig(aid)
                                if (selection.provider != null) {
                                    if (agentCfg.bindings.any { it.providerId == selection.provider.id }) {
                                        selectedHost.rememberAgentModelSelection(
                                            aid,
                                            AgentDefaultProviderChoice.provider(selection.provider.id, selection.modelId),
                                        )
                                    }
                                } else {
                                    val modelOpt = pillsState.modelSheetOptions
                                        .firstOrNull { it.category == ConfigOption.Category.MODEL && !it.isBoolean }
                                    if (modelOpt != null) {
                                        preparedController.pickOption(
                                            selectedHost,
                                            aid,
                                            modelOpt.id,
                                            ConfigValue.Text(selection.modelId),
                                        )
                                    }
                                    if (!officialDisabled && (agentCfg.defaultSelection?.isProvider == true || agentCfg.bindings.isNotEmpty())) {
                                        selectedHost.rememberAgentModelSelection(
                                            aid,
                                            AgentDefaultProviderChoice.official(selection.modelId),
                                        )
                                    }
                                }
                            }
                        },
                        onSetOption = { optId, value ->
                            form.markAgentUserSelected()
                            val opt = pillsState.modelSheetOptions.firstOrNull { it.id == optId }
                            val choice = opt?.choices?.firstOrNull { it.value == (value as? ConfigValue.Text)?.value }
                            if (opt?.category == ConfigOption.Category.MODE && choice != null) {
                                scope.pickMode(app.lock, choice, (opt.value as? ConfigValue.Text)?.value) {
                                    preparedController.pickOption(selectedHost, aid, optId, value)
                                }
                            } else {
                                preparedController.pickOption(selectedHost, aid, optId, value)
                            }
                        },
                        onSwitchAgent = { nextAgentId ->
                            usableAgents.firstOrNull { it.id == nextAgentId }?.let { form.selectAgent(it) }
                        },
                        onDismiss = dismissSheet,
                    )
                }
            }
        }
    }

    form.importingProject?.let { proj ->
        val h = selectedHost
        if (h != null) {
            ImportSessionsSheet(
                host = h,
                project = proj,
                onDismiss = { form.importingProject = null },
                onImported = { count ->
                    app.showToast(KettuStrings.tf("Imported %d sessions", count))
                },
            )
        }
    }
}

private fun stagePickedUris(
    uris: List<Uri>,
    mode: AttachmentPickMode,
    appContext: android.content.Context,
    attachmentsController: NewSessionAttachmentsController,
    form: NewSessionFormState,
    onAdded: () -> Unit,
) {
    if (uris.isEmpty()) return
    form.errorText = null
    val loads: List<suspend () -> Triple<ByteArray, String, String>> = uris.map { uri ->
        suspend { withContext(Dispatchers.IO) { readUriAttachment(appContext, uri, mode) } }
    }
    attachmentsController.addPickedBatch(loads = loads, onAdded = onAdded)
}

private fun submitNewSession(
    scope: CoroutineScope,
    host: HostModel?,
    isOnline: Boolean,
    form: NewSessionFormState,
    selectedWorkflow: WorkflowEntry?,
    customFullBranch: String?,
    branchError: String?,
    preparedController: NewSessionPreparedSessionController,
    attachmentsController: NewSessionAttachmentsController,
    onSent: suspend () -> Unit,
) {
    val h = host ?: return
    val promptText = form.draftFieldValue.text.trim()
    val stagedSnapshot = attachmentsController.state.value
    if ((promptText.isEmpty() && stagedSnapshot.isEmpty) || stagedSnapshot.isBusy || form.submitting) return
    if (form.composeKind == ComposeKind.Workflow && stagedSnapshot.isNotEmpty) return
    if (!isOnline) {
        form.errorText = KettuStrings.t("This computer is offline.")
        return
    }
    if (form.projectNeedsChoice) {
        form.errorText = KettuStrings.t("Choose a project")
        return
    }
    val agentId = form.effectiveAgentId
    if (agentId == null) {
        form.errorText = KettuStrings.t("Choose an agent first.")
        return
    }
    if (branchError != null) {
        form.errorText = KettuStrings.tf("Invalid branch name: %@", branchError)
        return
    }
    if (form.composeKind == ComposeKind.Session &&
        estimatePromptBytes(promptText, stagedSnapshot.previewAttachments) > MAX_PROMPT_BYTES
    ) {
        form.errorText = KettuStrings.t("The message is over 20 MB with its attachments. Remove some to send.")
        return
    }

    val effectiveProjectPath = form.effectiveProjectPath
    val composeKind = form.composeKind
    val worktreeSnapshot = form.worktree
    val paceSnapshot = form.selectedPace
    val pinsSnapshot = form.stepPins.toMap().takeIf { it.isNotEmpty() }
    val pluginRefsSnapshot = form.pendingPluginMentions
    val roleRef = form.activeRole?.ref

    form.submitting = true
    form.errorText = null
    scope.launch {
        preparedController.awaitSettled()
        val latestPrep = preparedController.state.value
        val latestHostState = h.state.value
        val latestKey = newSessionStartKey(h.id, agentId, effectiveProjectPath)
        val startProvider = newSessionProvider(form.draftProvider, latestHostState, agentId)
        val latestOptions = resolveNewSessionOptions(
            prepared = latestHostState.prepared,
            preparedForKey = latestPrep.preparedForKey,
            expectedKey = latestKey,
            agentId = agentId,
            agentOptions = latestHostState.agentOptions,
            picks = latestPrep.optionPicks,
            provider = startProvider,
            providers = latestHostState.providers,
        )
        val startOpts = latestOptions.startValues(latestPrep.optionPicks)
        val preparedId = latestPrep.matchedPreparedId(latestKey)

        if (composeKind == ComposeKind.Workflow) {
            if (selectedWorkflow == null || effectiveProjectPath == null) {
                form.errorText = KettuStrings.t("Workflow tasks require a project and a workflow.")
                form.submitting = false
                return@launch
            }
            val wt = if (worktreeSnapshot.enabled && worktreeSnapshot.base != null) {
                TaskStart.Worktree(base = worktreeSnapshot.base, branch = customFullBranch)
            } else null
            val req = TaskStart(
                projectPath = effectiveProjectPath,
                workflowId = selectedWorkflow.id,
                text = promptText,
                pace = paceSnapshot,
                agentId = agentId,
                options = startOpts,
                pins = pinsSnapshot,
                worktree = wt,
            )
            // Once asked for, its answer is waited for though the page is closed, so what was sent is not kept.
            runCatching { withContext(NonCancellable) { h.client.startTask(req).also { onSent() } } }
                .onSuccess { created ->
                    h.refreshAll()
                    form.finish(AppRoute.Task(TaskRef(h.id, created.id)))
                }
                .onFailure { err ->
                    form.errorText = host.words(err) ?: KettuStrings.t("Could not start task")
                    form.submitting = false
                }
        } else {
            val wt = if (worktreeSnapshot.enabled && effectiveProjectPath != null && worktreeSnapshot.base != null) {
                NewWorktree(base = worktreeSnapshot.base, branch = customFullBranch)
            } else null
            val pendingItems = stagedSnapshot.items
            val uploaded = mutableListOf<Attachment>()
            runCatching {
                uploaded += attachmentsController.uploadAll(
                    items = pendingItems,
                    upload = { bytes, mimeType, name, thumb ->
                        h.client.addAttachment(bytes = bytes, mimeType = mimeType, name = name, thumb = thumb)
                    },
                    rollback = { attId -> h.client.removeAttachment(attId) },
                )
                val content = buildList {
                    if (promptText.isNotEmpty()) add(UserContent.Text(promptText))
                    uploaded.forEach { add(UserContent.Ref(ContentRef.AttachmentRef(it))) }
                    pluginRefsSnapshot.forEach { add(UserContent.Ref(ContentRef.Plugin(it))) }
                }
                val effectiveDraftProvider = form.draftProvider?.takeUnless {
                    it is SessionProviderArg.Official && h.isOfficialDisabled(agentId)
                }
                val providerArg = effectiveDraftProvider
                    ?: h.defaultProviderView(agentId)?.let { SessionProviderArg.Provider(it) }
                withContext(NonCancellable) {
                    h.client.createSession(
                        agentId = agentId,
                        projectPath = effectiveProjectPath,
                        options = startOpts,
                        prompt = content,
                        preparedId = preparedId,
                        worktree = wt,
                        role = roleRef,
                        provider = providerArg,
                    ).also { onSent() }
                }
            }.onSuccess { created ->
                if (preparedId != null && created.id == preparedId) {
                    preparedController.markAdopted(h, created.id)
                }
                h.refreshAll()
                form.finish(AppRoute.Session(SessionRef(h.id, created.id)))
            }.onFailure { err ->
                uploaded.forEach { att -> launch { runCatching { h.client.removeAttachment(att.id) } } }
                form.errorText = host.words(err) ?: KettuStrings.t("Could not create session")
                form.submitting = false
            }
        }
    }
}

@Composable
private fun GitHubStarPromptCard(
    starring: Boolean,
    canStarViaGh: Boolean,
    onStar: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    KettuCard(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.warningTint),
                contentAlignment = Alignment.Center,
            ) {
                KettuIconView(icon = KettuIcon.StarFill, size = 18.dp, tint = colors.limitWarn)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = KettuStrings.t("Enjoying Kettu?"), style = KettuType.rowTitle, color = colors.ink)
                Text(
                    text = KettuStrings.t("A star on GitHub helps others discover the project."),
                    style = KettuType.facts,
                    color = colors.ink3,
                )
            }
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
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KettuButton(
                text = if (starring) KettuStrings.t("Starring…") else if (canStarViaGh) KettuStrings.t("Star on GitHub") else KettuStrings.t("Open GitHub"),
                icon = KettuIcon.Github,
                compact = true,
                enabled = !starring,
                onClick = onStar,
            )
            KettuButton(
                text = KettuStrings.t("Not now"),
                style = KettuButtonStyle.Ghost,
                compact = true,
                onClick = onDismiss,
            )
        }
    }
}
