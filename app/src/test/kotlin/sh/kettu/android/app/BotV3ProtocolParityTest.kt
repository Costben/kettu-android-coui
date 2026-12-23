package sh.kettu.android.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import sh.kettu.android.ui.bots.BotSettingsTab
import sh.kettu.android.ui.bots.BotWorkApprovalItem
import sh.kettu.android.ui.bots.BotWorkApprovalRoute
import sh.kettu.android.ui.bots.BotWorkDockMode
import sh.kettu.android.ui.bots.EscalatedBotWorkRequest
import sh.kettu.android.ui.bots.resolveBotWorkApprovalRoute
import sh.kettu.android.ui.bots.resolveBotWorkDockMode
import sh.kettu.android.ui.bots.resolveBotWorkExecutionLevel
import sh.kettu.android.ui.bots.resolveEscalatedBotWorkRequest
import sh.kettu.android.ui.bots.shouldFallbackFromBotWorkDirectError
import sh.kettu.kit.client.FixtureChannel
import sh.kettu.kit.client.HostClient
import sh.kettu.kit.core.HostRpcException
import sh.kettu.kit.model.BotGrantLevel
import sh.kettu.kit.model.BotRequest
import sh.kettu.kit.model.BotRequestStatus
import sh.kettu.kit.model.BotTargetAccessEntry
import sh.kettu.kit.model.BotView
import sh.kettu.kit.model.BotWorkRequestEntry
import sh.kettu.kit.model.ConfigOption
import sh.kettu.kit.model.ConfigValue
import sh.kettu.kit.model.KETTU_ALLOW_BOT_MCP_OPTION_ID
import sh.kettu.kit.model.PendingPermission
import sh.kettu.kit.model.PermissionKind
import sh.kettu.kit.model.PermissionScope
import sh.kettu.kit.model.ThreadRequest
import sh.kettu.kit.model.ToolEntry

class BotV3ProtocolParityTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var savedLocale: String

    private val mcpOptions = listOf(
        PendingPermission.Option(id = "allow-once", name = "Allow", kind = PermissionKind.ALLOW_ONCE),
        PendingPermission.Option(id = KETTU_ALLOW_BOT_MCP_OPTION_ID, name = "Always allow for this Bot", kind = PermissionKind.ALLOW_ALWAYS),
        PendingPermission.Option(id = "reject-once", name = "Deny", kind = PermissionKind.REJECT_ONCE),
    )
    private val permission = PendingPermission(requestId = "perm-work-1", options = mcpOptions)
    private val workPermissionRequest = ThreadRequest.Permission(
        tool = ToolEntry(id = "tool-mcp-1", title = "github.create_issue", permission = permission),
        permission = permission,
    )

    @BeforeEach
    fun setUp() {
        savedLocale = KettuStrings.currentLocale
        KettuStrings.currentLocale = "en"
    }

    @AfterEach
    fun tearDown() {
        KettuStrings.currentLocale = savedLocale
        scope.cancel()
    }

    private fun makeAnswerer(
        channel: FixtureChannel,
        answered: MutableList<String> = mutableListOf(),
    ) = RequestAnswerer(
        client = HostClient(channel),
        scope = scope,
        mayAllow = { true },
        computerName = { "Studio" },
        answered = { answered += it },
        changed = { _, _ -> },
    )

    @Test
    fun `BotSettingsTab round-trips Bot v3 tabs, maps legacy 5-tab names, and localizes System cleanly`() {
        assertEquals(BotSettingsTab.Brain, Json.decodeFromString<BotSettingsTab>(""""Role""""))
        assertEquals(BotSettingsTab.Access, Json.decodeFromString<BotSettingsTab>(""""Resources""""))
        assertEquals(BotSettingsTab.Triggers, Json.decodeFromString<BotSettingsTab>(""""Collab""""))
        assertEquals(BotSettingsTab.Triggers, Json.decodeFromString<BotSettingsTab>(""""Entries""""))
        assertEquals(BotSettingsTab.System, Json.decodeFromString<BotSettingsTab>(""""Advanced""""))

        for (tab in BotSettingsTab.entries) {
            val encoded = Json.encodeToString(tab)
            assertEquals(tab, Json.decodeFromString<BotSettingsTab>(encoded))
        }

        KettuStrings.currentLocale = "en"
        assertEquals(listOf("Brain", "Access", "Triggers", "System"), BotSettingsTab.entries.map { it.localizedTitle() })

        KettuStrings.currentLocale = "zh-CN"
        assertEquals(listOf("大脑", "授权", "入口", "系统"), BotSettingsTab.entries.map { it.localizedTitle() })
    }

    @Test
    fun `bot_work direct approval routing handles local direct, cross-host escalation, restricted fallback, and execution level`() {
        val workReq = BotRequest(
            id = "req-1",
            botId = "b1",
            sessionId = "s-work",
            status = BotRequestStatus.WaitingUser,
            level = BotGrantLevel.COMMANDS,
            escalatedSessionId = "s-main",
        )

        // Same-host bot_work approves directly on s-work with s-main fallback for older hosts.
        val localRoute = resolveBotWorkApprovalRoute(
            isBotWorkSession = true,
            request = workPermissionRequest,
            workHostId = "h-mac",
            workSessionId = "s-work",
            workRequest = workReq,
            botHomeHostId = "h-mac",
            botHomeHostOnline = true,
            botMainSessionId = "s-main",
        )
        assertEquals(
            BotWorkApprovalRoute.Direct(
                targetHostId = "h-mac",
                targetSessionId = "s-work",
                fallbackHostId = "h-mac",
                fallbackSessionId = "s-main",
            ),
            localRoute,
        )

        // Older host that rejected direct approval switches to FallbackBanner.
        val fallbackRoute = resolveBotWorkApprovalRoute(
            isBotWorkSession = true,
            request = workPermissionRequest,
            workHostId = "h-mac",
            workSessionId = "s-work",
            workRequest = workReq,
            botHomeHostId = "h-mac",
            botHomeHostOnline = true,
            botMainSessionId = "s-main",
            directRestrictedByHost = true,
        )
        assertEquals(BotWorkApprovalRoute.FallbackBanner, fallbackRoute)

        // Cross-host escalation with online Bot home host routes to escalatedSessionId on home host.
        val crossHostRoute = resolveBotWorkApprovalRoute(
            isBotWorkSession = true,
            request = workPermissionRequest,
            workHostId = "h-linux",
            workSessionId = "s-work",
            workRequest = workReq,
            botHomeHostId = "h-mac",
            botHomeHostOnline = true,
            botMainSessionId = "s-main",
        )
        assertEquals(
            BotWorkApprovalRoute.Direct(
                targetHostId = "h-mac",
                targetSessionId = "s-main",
            ),
            crossHostRoute,
        )

        assertTrue(shouldFallbackFromBotWorkDirectError(HostRpcException("restricted", "bot_work is read-only")))
        assertFalse(shouldFallbackFromBotWorkDirectError(HostRpcException("offline", "disconnected")))

        // Execution level resolves from request.level -> request.scope.level -> mode config.
        assertEquals(BotGrantLevel.COMMANDS, resolveBotWorkExecutionLevel("claude-code", workReq))
        assertEquals(
            BotGrantLevel.WRITE,
            resolveBotWorkExecutionLevel(
                agentId = "claude-code",
                request = workReq.copy(level = null, scope = PermissionScope(level = PermissionScope.Level.EDIT)),
            ),
        )
        assertEquals(
            BotGrantLevel.FULL,
            resolveBotWorkExecutionLevel(
                agentId = "antigravity",
                request = null,
                config = listOf(
                    ConfigOption(
                        id = "mode",
                        name = "Mode",
                        category = ConfigOption.Category.MODE,
                        type = "select",
                        value = ConfigValue.Text("full-access"),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `RequestAnswerer answerWithFallback approves directly on modern host and falls back on older host restricted error`() = runBlocking {
        // 1. Modern host (#4795): direct approval succeeds on s-work (including __kettu_allow_bot_mcp__ option).
        val modernPrimary = FixtureChannel().respondOk("permissions.respond")
        val unusedFallback = FixtureChannel().respondOk("permissions.respond")
        val answered = mutableListOf<String>()
        val modernAnswerer = makeAnswerer(modernPrimary, answered)

        var directCallbacks = 0
        assertTrue(
            modernAnswerer.answerWithFallback(
                trackingSessionId = "s-work",
                targetSessionId = "s-work",
                request = workPermissionRequest,
                decision = "option",
                payload = mapOf("optionId" to KETTU_ALLOW_BOT_MCP_OPTION_ID),
                fallbackClient = HostClient(unusedFallback),
                fallbackSessionId = "s-main",
                onAnswered = { directCallbacks += 1 },
            ),
        )
        assertEquals(1, directCallbacks)
        assertEquals(1, modernPrimary.recorded.size)
        assertEquals("s-work", modernPrimary.lastRequest!!.params["sessionId"]!!.jsonPrimitive.content)
        assertEquals(KETTU_ALLOW_BOT_MCP_OPTION_ID, modernPrimary.lastRequest!!.params["optionId"]!!.jsonPrimitive.content)
        assertTrue(unusedFallback.recorded.isEmpty())

        // 2. Older host: primary s-work fails with `restricted`, transparently retries on s-main.
        val legacyPrimary = FixtureChannel().fail("permissions.respond", "restricted", "bot_work is read-only")
        val legacyMain = FixtureChannel().respondOk("permissions.respond")
        val legacyAnswerer = makeAnswerer(legacyPrimary)
        var fallbackSucceeded = 0
        var restrictedBannerShown = 0

        assertTrue(
            legacyAnswerer.answerWithFallback(
                trackingSessionId = "s-work",
                targetSessionId = "s-work",
                request = workPermissionRequest,
                decision = "allow_once",
                fallbackClient = HostClient(legacyMain),
                fallbackSessionId = "s-main",
                onAnswered = { fallbackSucceeded += 1 },
                onRestrictedFailure = { restrictedBannerShown += 1 },
            ),
        )
        assertEquals(1, legacyPrimary.recorded.size)
        assertEquals(1, legacyMain.recorded.size)
        assertEquals("s-main", legacyMain.lastRequest!!.params["sessionId"]!!.jsonPrimitive.content)
        assertEquals(1, fallbackSucceeded)
        assertEquals(0, restrictedBannerShown)

        // 3. Older host without fallback target: surfaces restricted callback so UI shows fallback banner.
        val legacyNoFallback = FixtureChannel().fail("permissions.respond", "restricted", "bot_work is read-only")
        val noFallbackAnswerer = makeAnswerer(legacyNoFallback)
        assertTrue(
            noFallbackAnswerer.answerWithFallback(
                trackingSessionId = "s-work",
                targetSessionId = "s-work",
                request = workPermissionRequest,
                decision = "allow_once",
                fallbackClient = null,
                fallbackSessionId = null,
                onRestrictedFailure = { restrictedBannerShown += 1 },
            ),
        )
        assertEquals(1, restrictedBannerShown)
        assertFalse(noFallbackAnswerer.of("s-work").hides(workPermissionRequest))
    }

    @Test
    fun `RequestAnswerer forwards registerProject true on BotTargetAccess approval`() = runBlocking {
        val channel = FixtureChannel().respondOk("sessions.answerBotTargetAccess")
        val answerer = makeAnswerer(channel)
        val ask = ThreadRequest.BotTargetAccess(
            BotTargetAccessEntry(
                id = "e-folder-1",
                botId = "b1",
                botName = "Dev",
                hostId = null,
                hostName = "Studio",
                requestedProjectPath = "/Users/me/notes",
                requestedProjectName = "notes",
                requestedFolder = true,
                registerProjectOnly = true,
                level = BotGrantLevel.COMMANDS,
            ),
        )

        assertTrue(
            answerer.answer(
                sessionId = "s-bot",
                request = ask,
                decision = "allow_permanent",
                payload = mapOf(
                    "level" to BotGrantLevel.COMMANDS,
                    "registerProject" to true,
                ),
            ),
        )
        val sent = channel.lastRequest!!
        assertEquals("sessions.answerBotTargetAccess", sent.method)
        assertEquals("allow_permanent", sent.params["decision"]!!.jsonPrimitive.content)
        assertEquals(true, sent.params["registerProject"]!!.jsonPrimitive.booleanOrNull)
        assertTrue(answerer.of("s-bot").hides(ask))
    }

    @Test
    fun `BotWorkApprovalDock resolves escalated session first and falls back to direct work session request`() {
        val bot = BotView(
            id = "b1",
            name = "Daily Ops",
            mainSessionId = "s-main",
        )
        val item = BotWorkApprovalItem(
            key = "sess:h-mac/s-work",
            title = "Cloud routine",
            projectName = "Daily Ops",
            hostName = "MacbookAir.lan",
            targetHost = null,
            workSessionId = "s-work",
            requestId = "req-1",
            escalatedEntryId = "esc-entry-1",
            escalatedSessionId = "s-esc",
        )
        val escalatedOther = EscalatedBotWorkRequest(
            sessionId = "s-main",
            request = ThreadRequest.BotWorkRequest(
                BotWorkRequestEntry(
                    id = "other-entry",
                    workSessionId = "s-work",
                    toolTitle = "Other",
                    permission = permission,
                ),
            ),
        )
        val escalatedTarget = EscalatedBotWorkRequest(
            sessionId = "s-esc",
            request = ThreadRequest.BotWorkRequest(
                BotWorkRequestEntry(
                    id = "esc-entry-1",
                    workSessionId = "s-work",
                    toolTitle = "Bash",
                    permission = permission,
                ),
            ),
        )

        val matched = resolveEscalatedBotWorkRequest(
            item = item,
            escalatedRequests = listOf(escalatedOther, escalatedTarget),
            totalApprovalCount = 2,
        )
        assertEquals(escalatedTarget, matched)

        // When escalated card exists, approve directly on its escalated sessionId.
        assertEquals(
            BotWorkDockMode.DirectAnswer(
                request = escalatedTarget.request,
                trackingHostId = "h-mac",
                trackingSessionId = "s-esc",
                targetHostId = "h-mac",
                targetSessionId = "s-esc",
            ),
            resolveBotWorkDockMode(
                isOnline = true,
                isViewingBotMainChat = true,
                bot = bot,
                botHomeHostId = "h-mac",
                matchedEscalated = matched,
                item = item,
                isLoading = false,
                fetchError = null,
            ),
        )

        // When escalated card is missing (e.g. routine run waiting only in workSessionId),
        // fall back to direct approval on workSessionId with legacy fallback to escalatedSessionId.
        val workReq = BotRequest(
            id = "req-1",
            botId = "b1",
            sessionId = "s-work",
            status = BotRequestStatus.WaitingUser,
            escalatedSessionId = "s-esc",
        )
        assertEquals(
            BotWorkDockMode.DirectAnswer(
                request = workPermissionRequest,
                trackingHostId = "h-mac",
                trackingSessionId = "s-work",
                targetHostId = "h-mac",
                targetSessionId = "s-work",
                fallbackHostId = "h-mac",
                fallbackSessionId = "s-esc",
            ),
            resolveBotWorkDockMode(
                isOnline = true,
                isViewingBotMainChat = true,
                bot = bot,
                botHomeHostId = "h-mac",
                matchedEscalated = null,
                item = item,
                directWorkRequest = workPermissionRequest,
                workHostId = "h-mac",
                workHostOnline = true,
                matchingBotRequest = workReq,
                isLoading = false,
                fetchError = null,
            ),
        )

        // Cross-host direct request with online home host routes to home host escalatedSessionId.
        assertEquals(
            BotWorkDockMode.DirectAnswer(
                request = workPermissionRequest,
                trackingHostId = "h-linux",
                trackingSessionId = "s-work",
                targetHostId = "h-mac",
                targetSessionId = "s-esc",
            ),
            resolveBotWorkDockMode(
                isOnline = true,
                isViewingBotMainChat = true,
                bot = bot,
                botHomeHostId = "h-mac",
                matchedEscalated = null,
                item = item,
                directWorkRequest = workPermissionRequest,
                workHostId = "h-linux",
                workHostOnline = true,
                matchingBotRequest = workReq,
                isLoading = false,
                fetchError = null,
            ),
        )

        // Direct fallback blocked by older host (`restricted`) degrades to RetryInMainChat in main chat.
        assertEquals(
            BotWorkDockMode.RetryInMainChat(error = null),
            resolveBotWorkDockMode(
                isOnline = true,
                isViewingBotMainChat = true,
                bot = bot,
                botHomeHostId = "h-mac",
                matchedEscalated = null,
                item = item,
                directWorkRequest = workPermissionRequest,
                workHostId = "h-mac",
                workHostOnline = true,
                matchingBotRequest = workReq,
                directRestrictedByHost = true,
                isLoading = false,
                fetchError = null,
            ),
        )

        // Neither escalated nor direct request found yet -> Loading, then RetryInMainChat.
        assertEquals(
            BotWorkDockMode.Loading,
            resolveBotWorkDockMode(
                isOnline = true,
                isViewingBotMainChat = true,
                bot = bot,
                botHomeHostId = "h-mac",
                matchedEscalated = null,
                item = item,
                isLoading = true,
                fetchError = null,
            ),
        )
        assertEquals(
            BotWorkDockMode.RetryInMainChat(error = "timeout"),
            resolveBotWorkDockMode(
                isOnline = true,
                isViewingBotMainChat = true,
                bot = bot,
                botHomeHostId = "h-mac",
                matchedEscalated = null,
                item = item,
                isLoading = false,
                fetchError = "timeout",
            ),
        )
    }
}
