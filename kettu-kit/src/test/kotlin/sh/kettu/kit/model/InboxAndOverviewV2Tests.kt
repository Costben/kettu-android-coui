package sh.kettu.kit.model

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import sh.kettu.kit.core.HostRpcException

class InboxAndOverviewV2Tests {

    private fun sampleItem(
        id: String,
        sessionId: String = "s1",
        kind: AgentInboxKind = AgentInboxKind.REPORT,
        status: AgentInboxStatus = AgentInboxStatus.OPEN,
        unread: Boolean = true,
        createdAt: Double = 1000.0,
        sender: AgentInboxSender? = null,
        botId: String? = null,
        routineId: String? = null,
        taskId: String? = null,
        autoArchiveSummary: Boolean? = null,
        finished: AgentInboxFinished? = null,
        facts: List<AgentInboxFact>? = null,
        link: AgentInboxLink? = null,
        done: AgentInboxDone? = null,
    ) = AgentInboxItem(
        id = id,
        sessionId = sessionId,
        taskId = taskId,
        routineId = routineId,
        botId = botId,
        sender = sender,
        kind = kind,
        renderKind = AgentInboxRenderKind.REPORT,
        title = "Title $id",
        taskTitle = "Task $id",
        createdAt = createdAt,
        updatedAt = createdAt,
        unread = unread,
        status = status,
        facts = facts,
        link = link,
        done = done,
        finished = finished,
        autoArchiveSummary = autoArchiveSummary,
    )

    @Test
    fun `sender grouping merges messages per host and sender and respects mute and tab dot precedence`() {
        val senderA = AgentInboxSender(AgentInboxSenderKind.SESSION, "s1")
        val senderB = AgentInboxSender(AgentInboxSenderKind.BOT, "bot-1")
        var state = AgentInboxStoreState()
        state = applyAgentInboxList(
            state = state,
            hostId = "h1",
            items = listOf(
                sampleItem("m1", sessionId = "s1", createdAt = 1000.0, unread = false, sender = senderA),
                sampleItem("m2", sessionId = "s1", kind = AgentInboxKind.HAND_OFF, createdAt = 2000.0, unread = true, sender = senderA),
                sampleItem("m3", sessionId = "s2", botId = "bot-1", createdAt = 1500.0, unread = true),
            ),
            muted = emptyList(),
        )

        val threads = selectInboxSenderThreads(state)
        assertEquals(2, threads.size)
        assertEquals("m2", threads[0].latest.id)
        assertEquals(listOf("m1"), threads[0].earlier.map { it.id })
        assertTrue(threads[0].supportsSenderActions)
        assertEquals(InboxTabDot.WAITING, resolveInboxTabDot(state))

        // Muting the waiting sender drops tab dot to unread (from senderB).
        val mutedState = applyAgentInboxSetMuted(state, "h1", senderA, muted = true)
        assertEquals(InboxTabDot.UNREAD, resolveInboxTabDot(mutedState))

        // Muting both drops tab dot to NONE.
        val allMuted = applyAgentInboxSetMuted(mutedState, "h1", senderB, muted = true)
        assertEquals(InboxTabDot.NONE, resolveInboxTabDot(allMuted))
    }

    @Test
    fun `older host without muted omits sender action support and auto archive summary stays visible`() {
        val regular = sampleItem("m1", sessionId = "s-arch", autoArchiveSummary = false)
        val autoSum = sampleItem("m2", sessionId = "s-arch", autoArchiveSummary = true)
        val state = applyAgentInboxList(
            state = AgentInboxStoreState(),
            hostId = "h-old",
            items = listOf(regular, autoSum),
            muted = null,
        )
        assertFalse(state.supportsSenderActions("h-old"))
        val threads = selectInboxSenderThreads(
            state = state,
            isSessionArchived = { _, sid -> sid == "s-arch" },
        )
        assertEquals(1, threads.size)
        assertEquals("m2", threads[0].latest.id)
    }

    @Test
    fun `removeSender and restoreItems round trip cleanly`() {
        val sender = AgentInboxSender(AgentInboxSenderKind.SESSION, "s1")
        val state = applyAgentInboxList(
            AgentInboxStoreState(),
            "h1",
            listOf(sampleItem("m1", sender = sender), sampleItem("m2", sessionId = "s2")),
            muted = emptyList(),
        )
        val removed = applyAgentInboxRemoveSender(state, "h1", sender)
        assertEquals(1, removed.removedItems.size)
        assertEquals(1, selectInboxSenderThreads(removed.state).size)

        val restored = applyAgentInboxRestoreItems(removed.state, "h1", removed.removedItems)
        assertEquals(2, selectInboxSenderThreads(restored).size)
    }

    @Test
    fun `attachment resolver deduplicates GitHub PRs and prefers live session PR state`() {
        val prUrl = "https://github.com/KettuAI/android/pull/1094"
        val item = sampleItem(
            id = "sum1",
            autoArchiveSummary = true,
            finished = AgentInboxFinished(
                steps = 4,
                durationMs = 12_000.0,
                pullRequests = listOf(AgentInboxPullRequest(prUrl, "KettuAI/android", 1094, state = "open")),
            ),
            link = AgentInboxLink("PR #1094", prUrl),
            facts = listOf(
                AgentInboxFact("PR #1094", "KettuAI/android"),
                AgentInboxFact("Docs", "Release guide", url = "https://kettu.sh/docs"),
                AgentInboxFact("Files changed", "3 files", mono = true),
            ),
        )
        val summary = SessionSummary(
            id = "s1",
            agentId = "claude",
            projectPath = "/repo",
            status = SessionStatus.READY,
            prs = listOf(
                SessionPullRequest(
                    owner = "KettuAI",
                    repo = "android",
                    number = 1094,
                    url = prUrl,
                    state = "merged",
                ),
            ),
        )

        val rows = InboxAttachmentResolver.resolve(item, summary, hasSessionTarget = true)
        assertEquals(3, rows.size)
        val prRow = rows[0] as ResolvedInboxAttachmentItem.PullRequest
        assertEquals("merged", prRow.pr.state)
        assertTrue(prRow.pr.isMerged)
        val linkRow = rows[1] as ResolvedInboxAttachmentItem.Link
        assertEquals("https://kettu.sh/docs", linkRow.url)
        val factRow = rows[2] as ResolvedInboxAttachmentItem.Fact
        assertTrue(factRow.opensSession)
    }

    @Test
    fun `legacy unarchive fallback handles archived session but never archived project`() {
        assertTrue(LegacyUnarchiveFallback.shouldFallback(HostRpcException("invalid_params", "unknown field unarchive")))
        assertTrue(LegacyUnarchiveFallback.shouldFallback(HostRpcException("restricted", "Session is archived")))
        assertFalse(LegacyUnarchiveFallback.shouldFallback(HostRpcException("restricted", "Project is archived")))
        assertFalse(LegacyUnarchiveFallback.shouldFallback(HostRpcException("restricted", "项目已归档")))
    }

    @Test
    fun `wire decoding parses autoArchiveSummary, sender, muted, and flexible outcome array`() {
        val raw = """
            {
              "id": "i1",
              "sessionId": "s1",
              "status": "done",
              "kind": "report",
              "renderKind": "report",
              "title": "Done",
              "taskTitle": "Fix",
              "sender": {"kind": "session", "id": "s1"},
              "autoArchiveSummary": true,
              "notDone": "Skipped legacy tests",
              "sessionArchived": true,
              "finished": {"steps": 5, "durationMs": 45000, "pullRequests": [{"url":"https://github.com/a/b/pull/1","repo":"a/b","number":1,"state":"open"}]},
              "done": {"answer": "archive", "at": 1234, "label": "Archived", "outcome": ["Archived", "Auto"]}
            }
        """.trimIndent()
        val item = ModelJson.decodeFromString<AgentInboxItem>(raw)
        assertEquals(true, item.autoArchiveSummary)
        assertEquals("Skipped legacy tests", item.notDone)
        assertEquals(AgentInboxSenderKind.SESSION, item.resolvedSender.kind)
        assertTrue(item.isArchivedInInbox)
        assertEquals("Archived\nAuto", item.done?.outcome)
    }

    @Test
    fun `overview flow summary layout builds parallel branches and send-back arcs`() {
        val task = TaskSummary(
            id = "t1",
            projectPath = "/repo",
            title = "Ship feature",
            workflowId = "wf1",
            workflowName = "Feature",
            sendBackLimit = 3,
            steps = listOf(
                TaskStepSummary(id = "plan", name = "Plan", state = StepState.DONE, rounds = 1),
                TaskStepSummary(id = "code", name = "Code", state = StepState.RUNNING, rounds = 2),
                TaskStepSummary(id = "review", name = "Review", state = StepState.NOT_REACHED, rounds = 0),
            ),
            edges = listOf(
                TaskSummaryEdge(from = "plan", outcome = "ok", to = listOf("code"), taken = 1),
                TaskSummaryEdge(from = "code", outcome = "done", to = listOf("review")),
                TaskSummaryEdge(from = "review", outcome = "changes", to = listOf("code"), back = true, taken = 1, limit = 3),
            ),
        )
        val expanded = OverviewFlowSummaryLayout.of(task, OverviewFlowSummaryLayout.Mode.EXPANDED)
        assertTrue(expanded.hasTopology)
        assertEquals(3, expanded.nodes.size)
        assertTrue(expanded.edges.any { it.back && it.label == "changes 1/3" })
        assertTrue(expanded.width > 0f && expanded.height > 0f)
    }

    @Test
    fun `away tracker and waiting deduplicator work deterministically`() {
        var tracker = OverviewAwayTracker()
        tracker = tracker.didLeaveForeground(10_000.0)
        tracker = tracker.didBecomeActive(10_000.0 + 20 * 60_000.0)
        val batchKey = tracker.activeBatchKey(listOf("s1"), listOf("m1"))
        assertNotNull(batchKey)
        tracker = tracker.dismiss(batchKey!!)
        assertNull(tracker.activeBatchKey(listOf("s1"), listOf("m1")))

        val k1 = OverviewWaitingKey.Task("h1", "t1")
        val k2 = OverviewWaitingKey.fromInboxSender(
            "h1",
            AgentInboxSender(AgentInboxSenderKind.SESSION, "s9"),
            taskId = "t1",
            routineId = null,
            sessionId = "s9",
        )
        val unique = OverviewWaitingDeduplicator.uniqueKeys(listOf(k1), listOf(k2))
        assertEquals(1, unique.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `deferred workflow answer coordinator cancels on undo and commits after hold`() = runTest {
        var sentCount = 0
        var undoneCount = 0
        val coord = DeferredWorkflowAnswerCoordinator(this, holdMs = 5_000L)
        coord.schedule(
            key = "h1/t1/r1",
            hostId = "h1",
            taskId = "t1",
            roundId = "r1",
            title = "Review",
            actionLabel = "Approved",
            waitingMessage = "Approving…",
            send = { sentCount++ },
            onUndo = { undoneCount++ },
        )
        runCurrent()
        assertTrue(coord.undo("h1/t1/r1"))
        assertEquals(1, undoneCount)
        advanceTimeBy(6_000L)
        runCurrent()
        assertEquals(0, sentCount)

        coord.schedule(
            key = "h1/t1/r2",
            hostId = "h1",
            taskId = "t1",
            roundId = "r2",
            title = "Review 2",
            actionLabel = "Approved",
            waitingMessage = "Approving…",
            send = { sentCount++ },
        )
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1, sentCount)
    }
}
