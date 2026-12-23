package sh.kettu.android.ui.bots

import sh.kettu.android.app.HostModel
import sh.kettu.android.app.NeedBot
import sh.kettu.android.app.SessionAnswers
import sh.kettu.kit.core.HostRpcException
import sh.kettu.kit.model.BotGrantLevel
import sh.kettu.kit.model.BotPermissionMode
import sh.kettu.kit.model.BotRequest
import sh.kettu.kit.model.BotRequestSourceKind
import sh.kettu.kit.model.BotRequestStatus
import sh.kettu.kit.model.BotView
import sh.kettu.kit.model.BotWorkRequestEntry
import sh.kettu.kit.model.ConfigOption
import sh.kettu.kit.model.ConfigValue
import sh.kettu.kit.model.PermissionScope
import sh.kettu.kit.model.ThreadRequest
import sh.kettu.kit.model.ToolEntry
import java.util.Locale

/** Bot 对话页底部工作审批停靠区展示的待审批工作项。 */
internal data class BotWorkApprovalItem(
    val key: String,
    val title: String,
    val projectName: String,
    val hostName: String,
    val targetHost: HostModel?,
    val workSessionId: String?,
    val requestId: String? = null,
    val escalatedEntryId: String? = null,
    val escalatedSessionId: String? = null,
    val sourceKind: BotRequestSourceKind? = null,
    val sourceLabel: String? = null,
    val summary: String? = null,
)

/** 从 Bot 主对话或指定升级会话中拉取到的 `bot_work_request` 及其所属会话 ID。 */
internal data class EscalatedBotWorkRequest(
    val sessionId: String,
    val request: ThreadRequest.BotWorkRequest,
)

/**
 * 判断该请求是否走主机 `permissions.respond` 通道——对于 `bot_work` 工作会话：
 * - 新版主机（`#4795` 及之后）支持在 `bot_work` 会话内直接通过 `permissions.respond` 就地审批并双向结算；
 * - 旧版主机仍会拦截并返回 `restricted`，需要自动回落到 Bot 主对话或展示回落引导条。
 */
internal val ThreadRequest.isBotWorkHostRestricted: Boolean
    get() = this is ThreadRequest.Permission ||
        this is ThreadRequest.Questions ||
        this is ThreadRequest.PlanApproval ||
        this is ThreadRequest.Elicitation

/** 判断一条 Bot 工作请求是否正处于等待用户审批状态（含审批超时释放槽位但卡片仍开启的情形）。 */
internal fun isBotRequestAwaitingApproval(request: BotRequest): Boolean {
    if (request.archivedAt != null) return false
    if (request.status == BotRequestStatus.WaitingUser) return true
    return request.status == BotRequestStatus.ApprovalTimeout && !request.escalatedEntryId.isNullOrBlank()
}

/**
 * 按工作会话 ID（及可选显式 `requestId`）查找最新的关联 `BotRequest`：
 * 优先匹配未归档、未被取代且处于待审批/活跃状态的记录，避免返工或重跑后误命中历史终态记录。
 */
internal fun findBotWorkRequest(
    requests: List<BotRequest>,
    workSessionId: String,
    explicitRequestId: String? = null,
): BotRequest? {
    if (!explicitRequestId.isNullOrBlank()) {
        requests.firstOrNull { it.id == explicitRequestId }?.let { return it }
    }
    var best: BotRequest? = null
    var bestRank = -1
    for (req in requests) {
        if (req.sessionId != workSessionId) continue
        val rank = when {
            req.archivedAt == null && req.supersededBy == null && isBotRequestAwaitingApproval(req) -> 4
            req.archivedAt == null && req.supersededBy == null && !req.status.isTerminal -> 3
            req.archivedAt == null && req.supersededBy == null -> 2
            req.archivedAt == null -> 1
            else -> 0
        }
        if (rank > bestRank || (rank == bestRank && best != null && req.updatedAt >= best.updatedAt)) {
            best = req
            bestRank = rank
        }
    }
    return best
}

/**
 * `bot_work` 工作会话内待审批请求的提交路由决策（兼容 `#4795` 新主机直审与旧主机 `restricted` 回落）：
 * - [Direct]：直接提交至 `targetHostId`/`targetSessionId`，若旧主机返回 `restricted` 且存在 [fallbackSessionId] 则自动转发至 Bot 主对话；
 * - [FallbackBanner]：旧主机已明确拒绝直审且无可用自动回落目标，改为展示一键前往 Bot 主对话的引导横幅。
 */
internal sealed class BotWorkApprovalRoute {
    data class Direct(
        val targetHostId: String,
        val targetSessionId: String,
        val fallbackHostId: String? = null,
        val fallbackSessionId: String? = null,
    ) : BotWorkApprovalRoute()

    data object FallbackBanner : BotWorkApprovalRoute()
}

/** 判断直连 `bot_work` 审批报错是否属于旧主机拒绝直审（`restricted`）。 */
internal fun shouldFallbackFromBotWorkDirectError(error: Throwable): Boolean =
    error is HostRpcException && error.code == "restricted"

/**
 * 解析 `bot_work` 会话内一条待审批请求（`Permission` / `Questions` / `PlanApproval` / `Elicitation`）的交互与提交路由：
 * 1. 若此前已探测到当前主机拒绝直审且无可用回落会话，则展示 [BotWorkApprovalRoute.FallbackBanner]；
 * 2. 若属跨主机升级且 Bot 主机在线并已知 `escalatedSessionId`，直接发往 Bot 主机以确保两端同步与并发槽位一致；
 * 3. 否则默认就地直连 `workSessionId`，并附带可选旧主机回落目标（`botMainSessionId`）。
 */
internal fun resolveBotWorkApprovalRoute(
    isBotWorkSession: Boolean,
    request: ThreadRequest,
    workHostId: String,
    workSessionId: String,
    workRequest: BotRequest?,
    botHomeHostId: String?,
    botHomeHostOnline: Boolean,
    botMainSessionId: String?,
    directRestrictedByHost: Boolean = false,
): BotWorkApprovalRoute {
    if (!isBotWorkSession || !request.isBotWorkHostRestricted) {
        return BotWorkApprovalRoute.Direct(
            targetHostId = workHostId,
            targetSessionId = workSessionId,
        )
    }
    val escalatedSessionId = workRequest?.escalatedSessionId?.takeIf { it.isNotBlank() }
    val resolvedMainSid = escalatedSessionId ?: botMainSessionId?.takeIf { it.isNotBlank() }
    val resolvedHomeHostId = botHomeHostId?.takeIf { it.isNotBlank() } ?: workHostId
    val isCrossHostEscalation = escalatedSessionId != null &&
        resolvedHomeHostId != workHostId &&
        botHomeHostOnline

    if (isCrossHostEscalation) {
        return BotWorkApprovalRoute.Direct(
            targetHostId = resolvedHomeHostId,
            targetSessionId = escalatedSessionId,
        )
    }
    if (directRestrictedByHost) {
        return BotWorkApprovalRoute.FallbackBanner
    }
    val hasUsableFallback = resolvedMainSid != null &&
        (resolvedHomeHostId == workHostId || botHomeHostOnline)
    return BotWorkApprovalRoute.Direct(
        targetHostId = workHostId,
        targetSessionId = workSessionId,
        fallbackHostId = if (hasUsableFallback) resolvedHomeHostId else null,
        fallbackSessionId = if (hasUsableFallback) resolvedMainSid else null,
    )
}

/**
 * 解析 `bot_work` 工作会话实际运行权限级别（与“仅可查看 / Watch-only”交互限制解耦，匹配桌面端 `#4023` / `#4843`）：
 * 优先取 `request.level`，其次 `request.scope.level`，最后从无歧义的会话模式选项推算。
 */
internal fun resolveBotWorkExecutionLevel(
    agentId: String,
    request: BotRequest?,
    config: List<ConfigOption>? = null,
): BotGrantLevel? {
    request?.level?.let { return it }
    request?.scope?.level?.let { scopeLevel ->
        return when (scopeLevel) {
            PermissionScope.Level.READ -> BotGrantLevel.READ
            PermissionScope.Level.EDIT -> BotGrantLevel.WRITE
            PermissionScope.Level.COMMANDS -> BotGrantLevel.COMMANDS
        }
    }
    val modeOpt = config?.firstOrNull { it.category == ConfigOption.Category.MODE }
    val modeVal = (modeOpt?.value as? ConfigValue.Text)?.value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val lower = modeVal.lowercase(Locale.ROOT)
    if (lower == "plan" || lower == "read-only" || lower == "read") return BotGrantLevel.READ
    if (BotPermissionMode.isFullAccess(modeVal)) return BotGrantLevel.FULL
    return when (BotPermissionMode.harness(agentId)) {
        "claude-code" -> when (modeVal) {
            "auto" -> BotGrantLevel.COMMANDS
            "acceptEdits" -> BotGrantLevel.WRITE
            else -> null
        }
        "codex" -> when (modeVal) {
            "agent" -> BotGrantLevel.COMMANDS
            "workspace-write" -> BotGrantLevel.WRITE
            else -> null
        }
        "deepseek" -> when (modeVal) {
            "workspace-write" -> BotGrantLevel.WRITE
            else -> null
        }
        "antigravity" -> when (modeVal) {
            "auto" -> BotGrantLevel.COMMANDS
            "accept-edits" -> BotGrantLevel.WRITE
            else -> null
        }
        else -> null
    }
}

/**
 * 精准定位承载 `bot_work_request` 升级卡片的 Bot 主对话 `chatId`：
 * 优先匹配绑定了 `bot.mainSessionId` 的未归档对话，其次默认对话，最后兜底 `"main"`。
 */
internal fun resolveBotMainChatId(bot: BotView?): String {
    if (bot == null) return "main"
    val mainSid = bot.mainSessionId?.takeIf { it.isNotBlank() }
    if (mainSid != null) {
        bot.allChats
            .firstOrNull { !it.archived && it.sessionId == mainSid }
            ?.id
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
    }
    return bot.defaultChat?.id?.takeIf { it.isNotBlank() } ?: "main"
}

/**
 * 过滤底部 `BotWorkApprovalDock` 需要单独浮层展示的审批项：
 * 1. 当用户正处于 Bot 主对话且未切到“改为回复”模式时，已在主对话底部 `RequestDock` 中完整呈现的
 *    `ThreadRequest.BotWorkRequest` 不再重复展示在 `BotWorkApprovalDock` 中；
 * 2. 若某项对应的主对话升级请求已在本设备提交并在乐观隐藏中（[botMainAnswers]），也一并隐藏避免闪烁。
 */
internal fun filterDockWorkApprovals(
    waitingWorkApprovals: List<BotWorkApprovalItem>,
    mainPendingRequests: List<ThreadRequest>,
    isViewingBotMainChat: Boolean,
    replyInsteadMode: Boolean,
    escalatedMainRequests: List<ThreadRequest.BotWorkRequest> = emptyList(),
    botMainAnswers: SessionAnswers = SessionAnswers(),
): List<BotWorkApprovalItem> {
    if (waitingWorkApprovals.isEmpty()) return emptyList()
    val surfaced = if (isViewingBotMainChat && !replyInsteadMode) {
        mainPendingRequests.filterIsInstance<ThreadRequest.BotWorkRequest>()
    } else {
        emptyList()
    }
    val surfacedEntryIds = surfaced.mapTo(HashSet()) { it.entry.id }
    val surfacedWorkSessionIds = surfaced
        .mapNotNull { it.entry.workSessionId.takeIf(String::isNotBlank) }
        .toHashSet()
    return waitingWorkApprovals.filterNot { item ->
        val coveredByMainDock =
            (item.escalatedEntryId != null && item.escalatedEntryId in surfacedEntryIds) ||
                (item.workSessionId != null && item.workSessionId in surfacedWorkSessionIds)
        if (coveredByMainDock) return@filterNot true
        val matched = resolveEscalatedWorkRequest(
            item = item,
            escalatedRequests = escalatedMainRequests,
            totalApprovalCount = waitingWorkApprovals.size,
        )
        matched != null && botMainAnswers.hides(matched)
    }
}

/**
 * 从 Bot 主对话拉取到的升级请求列表中，为当前 [item] 匹配对应的 `ThreadRequest.BotWorkRequest`。
 */
internal fun resolveEscalatedWorkRequest(
    item: BotWorkApprovalItem,
    escalatedRequests: List<ThreadRequest.BotWorkRequest>,
    totalApprovalCount: Int = 1,
): ThreadRequest.BotWorkRequest? {
    if (escalatedRequests.isEmpty()) return null
    item.escalatedEntryId?.takeIf { it.isNotBlank() }?.let { entryId ->
        escalatedRequests.firstOrNull { it.entry.id == entryId }?.let { return it }
    }
    item.workSessionId?.takeIf { it.isNotBlank() }?.let { workSid ->
        escalatedRequests.firstOrNull { it.entry.workSessionId == workSid }?.let { return it }
    }
    return if (totalApprovalCount == 1 && escalatedRequests.size == 1) {
        escalatedRequests.first()
    } else {
        null
    }
}

/**
 * 从已拉取的升级请求列表中为当前 [item] 匹配对应的 [EscalatedBotWorkRequest]，
 * 优先按 `escalatedEntryId` 匹配，其次按 `workSessionId`（优先命中 `item.escalatedSessionId`）。
 */
internal fun resolveEscalatedBotWorkRequest(
    item: BotWorkApprovalItem,
    escalatedRequests: List<EscalatedBotWorkRequest>,
    totalApprovalCount: Int = 1,
): EscalatedBotWorkRequest? {
    if (escalatedRequests.isEmpty()) return null
    item.escalatedEntryId?.takeIf { it.isNotBlank() }?.let { entryId ->
        escalatedRequests.firstOrNull { it.request.entry.id == entryId }?.let { return it }
    }
    item.workSessionId?.takeIf { it.isNotBlank() }?.let { workSid ->
        item.escalatedSessionId?.takeIf { it.isNotBlank() }?.let { escSid ->
            escalatedRequests.firstOrNull {
                it.sessionId == escSid && it.request.entry.workSessionId == workSid
            }?.let { return it }
        }
        escalatedRequests.firstOrNull { it.request.entry.workSessionId == workSid }?.let { return it }
    }
    return if (totalApprovalCount == 1 && escalatedRequests.size == 1) {
        escalatedRequests.first()
    } else {
        null
    }
}

/**
 * Bot 对话页底部 `BotWorkApprovalDock` 的确定性交互模式：
 * - [DirectAnswer]：已就绪，直接在停靠区渲染完整请求交互并通过升级会话或 `#4795` 直审通道（带旧主机回落）提交；
 * - [SwitchToMainChat]：用户位于非主对话且需要主对话完整交互（如表单或未同步），一键切至 Bot 主对话；
 * - [Loading]：正在拉取审批请求详情；
 * - [RetryInMainChat]：已在主对话但尚未同步到对应请求（如旧主机未升级且拒绝直审、或正在流转），提供重试刷新；
 * - [Offline]：目标电脑离线，禁止提交并展示离线提示。
 */
internal sealed class BotWorkDockMode {
    data class DirectAnswer(
        val request: ThreadRequest,
        val trackingHostId: String,
        val trackingSessionId: String,
        val targetHostId: String,
        val targetSessionId: String,
        val fallbackHostId: String? = null,
        val fallbackSessionId: String? = null,
    ) : BotWorkDockMode()

    data class SwitchToMainChat(val mainChatId: String) : BotWorkDockMode()

    data object Loading : BotWorkDockMode()

    data class RetryInMainChat(val error: String?) : BotWorkDockMode()

    data object Offline : BotWorkDockMode()
}

/** 根据在线状态、当前所在对话、升级请求及工作会话直拉请求同步状态，决策 `BotWorkApprovalDock` 的交互模式。 */
internal fun resolveBotWorkDockMode(
    isOnline: Boolean,
    isViewingBotMainChat: Boolean,
    bot: BotView,
    botHomeHostId: String = "",
    matchedEscalated: EscalatedBotWorkRequest? = null,
    matchedRequest: ThreadRequest.BotWorkRequest? = null,
    item: BotWorkApprovalItem? = null,
    directWorkRequest: ThreadRequest? = null,
    workHostId: String? = null,
    workHostOnline: Boolean = isOnline,
    matchingBotRequest: BotRequest? = null,
    directRestrictedByHost: Boolean = false,
    isLoading: Boolean,
    fetchError: String?,
): BotWorkDockMode {
    val botMainSessionId = bot.mainSessionId?.takeIf { it.isNotBlank() }
    val mainChatId = resolveBotMainChatId(bot)
    val effectiveEscalated = matchedEscalated ?: matchedRequest?.let { req ->
        botMainSessionId?.let { EscalatedBotWorkRequest(sessionId = it, request = req) }
    }
    if (effectiveEscalated != null) {
        if (!isOnline) return BotWorkDockMode.Offline
        val needsFullSheet = effectiveEscalated.request.entry.permission?.elicitation != null
        return if (needsFullSheet && !isViewingBotMainChat) {
            BotWorkDockMode.SwitchToMainChat(mainChatId = mainChatId)
        } else {
            BotWorkDockMode.DirectAnswer(
                request = effectiveEscalated.request,
                trackingHostId = botHomeHostId,
                trackingSessionId = effectiveEscalated.sessionId,
                targetHostId = botHomeHostId,
                targetSessionId = effectiveEscalated.sessionId,
            )
        }
    }
    val workSessionId = item?.workSessionId?.takeIf { it.isNotBlank() }
    if (directWorkRequest != null && workSessionId != null && !workHostId.isNullOrBlank()) {
        val route = resolveBotWorkApprovalRoute(
            isBotWorkSession = true,
            request = directWorkRequest,
            workHostId = workHostId,
            workSessionId = workSessionId,
            workRequest = matchingBotRequest,
            botHomeHostId = botHomeHostId.ifBlank { null },
            botHomeHostOnline = isOnline,
            botMainSessionId = item.escalatedSessionId?.takeIf { it.isNotBlank() } ?: botMainSessionId,
            directRestrictedByHost = directRestrictedByHost,
        )
        return when (route) {
            is BotWorkApprovalRoute.Direct -> {
                val targetOnline = if (route.targetHostId == botHomeHostId) isOnline else workHostOnline
                if (!targetOnline) {
                    BotWorkDockMode.Offline
                } else if (
                    directWorkRequest is ThreadRequest.Elicitation &&
                    !isViewingBotMainChat &&
                    route.targetSessionId == botMainSessionId
                ) {
                    BotWorkDockMode.SwitchToMainChat(mainChatId = mainChatId)
                } else {
                    BotWorkDockMode.DirectAnswer(
                        request = directWorkRequest,
                        trackingHostId = workHostId,
                        trackingSessionId = workSessionId,
                        targetHostId = route.targetHostId,
                        targetSessionId = route.targetSessionId,
                        fallbackHostId = route.fallbackHostId,
                        fallbackSessionId = route.fallbackSessionId,
                    )
                }
            }
            BotWorkApprovalRoute.FallbackBanner -> {
                if (!isViewingBotMainChat) {
                    BotWorkDockMode.SwitchToMainChat(mainChatId = mainChatId)
                } else {
                    BotWorkDockMode.RetryInMainChat(error = null)
                }
            }
        }
    }
    val anyCandidateOnline = isOnline || (workSessionId != null && workHostOnline)
    if (!anyCandidateOnline) return BotWorkDockMode.Offline
    if (isLoading) return BotWorkDockMode.Loading
    if (!isViewingBotMainChat) return BotWorkDockMode.SwitchToMainChat(mainChatId = mainChatId)
    return BotWorkDockMode.RetryInMainChat(error = fetchError)
}

/** 将 `BotWorkRequestEntry` 合成为对应的 [ToolEntry]，用于复用完整权限/问答/计划/表单卡片。 */
internal fun syntheticBotWorkToolEntry(entry: BotWorkRequestEntry): ToolEntry = ToolEntry(
    id = entry.id,
    title = entry.toolTitle.ifBlank { entry.workSessionTitle },
    toolKind = entry.toolKind,
    status = if (entry.waits) ToolEntry.Status.PENDING else ToolEntry.Status.COMPLETED,
    locations = entry.locations,
    rawInput = entry.rawInput,
    description = entry.reason,
    permission = entry.permission,
    permissionResult = entry.permissionResult,
)

/**
 * 将 `BotWorkRequestEntry` 拆解为其承载的具体等待请求形态（Permission / Questions / PlanApproval / Elicitation）。
 */
internal fun resolveBotWorkApprovalSubRequest(entry: BotWorkRequestEntry): ThreadRequest? {
    val perm = entry.permission ?: return null
    val tool = syntheticBotWorkToolEntry(entry)
    val elicitation = perm.elicitation
    val plan = perm.plan
    val questions = perm.questions
    return when {
        elicitation != null -> ThreadRequest.Elicitation(tool, perm, elicitation)
        plan != null -> ThreadRequest.PlanApproval(tool, perm, plan)
        !questions.isNullOrEmpty() -> ThreadRequest.Questions(tool, perm, questions)
        else -> ThreadRequest.Permission(tool, perm)
    }
}

/**
 * 解析全局请求弹窗中 `bot_work` 会话受限请求的合法提交目标 `(homeHostId, mainSessionId)`；
 * 若无法定位所属 Bot 的主对话会话 ID 则返回 `null`，调用方应引导进入 Bot 主对话而非直连工作会话。
 */
internal fun resolveBotWorkMainAnswerSession(
    isBotWorkSession: Boolean,
    request: ThreadRequest,
    needBot: NeedBot?,
): Pair<String, String>? {
    if (!isBotWorkSession || !request.isBotWorkHostRestricted) return null
    val bot = needBot ?: return null
    val mainSessionId = bot.bot?.mainSessionId?.takeIf { it.isNotBlank() } ?: return null
    return bot.hostId to mainSessionId
}
