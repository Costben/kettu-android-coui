package sh.kettu.kit.model

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

// ============================================================================
// Overview v2 pure logic: OverviewSide, OverviewKind, OverviewBucket,
// OverviewFlowSummaryLayout, OverviewAwayTracker, OverviewWaitingDeduplicator,
// OverviewDocumentExcerpt, OverviewBatchSummary, DeferredWorkflowAnswerCoordinator.
// Aligned with KettuAI/ios PR #1187.
// ============================================================================

/** Active sub-view inside the Overview/Inbox tab, persisted across launches. */
enum class OverviewSide(val rawValue: String) {
    OVERVIEW("overview"),
    INBOX("inbox");

    companion object {
        fun fromRaw(raw: String?): OverviewSide =
            entries.firstOrNull { it.rawValue == raw } ?: OVERVIEW
    }
}

/** Kind filter pills shown across Overview (`All`, `Workflows`, `Sessions`, `Bots`, `Routines`). */
enum class OverviewKind(val rawValue: String) {
    ALL("all"),
    WORKFLOW("workflow"),
    SESSION("session"),
    BOT("bot"),
    ROUTINE("routine");

    companion object {
        fun fromRaw(raw: String?): OverviewKind =
            entries.firstOrNull { it.rawValue == raw } ?: ALL
    }
}

/** Priority bucket within a project group in Overview. */
enum class OverviewBucket(val rank: Int) : Comparable<OverviewBucket> {
    WAITING(0),
    STOPPED(1),
    RUNNING(2),
    DONE_UNREAD(3),
    IDLE(4),
}

data class FlowPoint(val x: Float, val y: Float)

/**
 * Horizontal workflow flowchart geometry computed directly from a [TaskSummary] without requiring
 * per-row `tasks.get` RPCs. When [TaskSummary.edges] is empty (older hosts), nodes are laid out
 * sequentially with `hasTopology = false` and zero edges.
 */
data class OverviewFlowSummaryLayout(
    val hasTopology: Boolean,
    val width: Float,
    val height: Float,
    val nodes: List<Node>,
    val edges: List<Edge>,
) {
    enum class Mode {
        /** Compact horizontal mini-chart inside Overview's All rows (24dp pills, taken send-back arcs only). */
        COMPACT,
        /** Expanded horizontal chart under the Workflows filter (44dp cards with agent + duration + all send-back arcs). */
        EXPANDED,
    }

    data class Node(
        val id: String,
        val step: TaskStepSummary,
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float,
        val column: Int,
        val lane: Int,
        val compactDot: Boolean,
    )

    data class Edge(
        val id: String,
        val from: String,
        val to: String,
        val back: Boolean,
        val went: Boolean,
        val join: Boolean,
        val points: List<FlowPoint>,
        val label: String?,
        val labelCenter: FlowPoint?,
    )

    companion object {
        const val MAX_STEPS = 30
        const val MAX_OUTCOMES = 8
        const val MAX_PARALLEL = 12
        const val DEFAULT_SEND_BACK_LIMIT = 3

        fun of(
            task: TaskSummary,
            mode: Mode,
            maxCompactWidth: Float? = null,
            roundLabel: (Int) -> String = { "R$it" },
            waitingLabel: String = "Needs review",
            secondaryLabel: ((TaskStepSummary) -> String)? = null,
        ): OverviewFlowSummaryLayout {
            val steps = task.steps.take(MAX_STEPS)
            if (steps.isEmpty()) {
                return OverviewFlowSummaryLayout(
                    hasTopology = task.edges.isNotEmpty(),
                    width = 0f,
                    height = 0f,
                    nodes = emptyList(),
                    edges = emptyList(),
                )
            }

            val nodeH = if (mode == Mode.COMPACT) 24f else 44f
            val colGap = if (mode == Mode.COMPACT) 16f else 24f
            val laneGap = if (mode == Mode.COMPACT) 6f else 8f
            val pad = 2f

            fun widthFor(step: TaskStepSummary, compactDot: Boolean): Float =
                nodeWidth(step, mode, compactDot, roundLabel, waitingLabel, secondaryLabel)

            // Older hosts omit `edges`: list steps sequentially with zero connectors.
            if (task.edges.isEmpty()) {
                var x = pad
                val gap = if (mode == Mode.COMPACT) 6f else 8f
                val nodes = steps.mapIndexed { idx, step ->
                    val w = widthFor(step, compactDot = false)
                    val n = Node(
                        id = step.id,
                        step = step,
                        x = x,
                        y = pad,
                        width = w,
                        height = nodeH,
                        column = idx,
                        lane = 0,
                        compactDot = false,
                    )
                    x += w + gap
                    n
                }
                val totalW = max(0f, x - gap + pad)
                return OverviewFlowSummaryLayout(
                    hasTopology = false,
                    width = totalW,
                    height = nodeH + pad * 2f,
                    nodes = nodes,
                    edges = emptyList(),
                )
            }

            val stepIndex = steps.withIndex().associate { it.value.id to it.index }
            val stepById = steps.associateBy { it.id }
            val sendBackLimit = task.sendBackLimit ?: DEFAULT_SEND_BACK_LIMIT

            val perSourceCount = HashMap<String, Int>()
            val boundedEdges = mutableListOf<TaskSummaryEdge>()
            for (edge in task.edges) {
                if (edge.from !in stepIndex) continue
                val seen = perSourceCount[edge.from] ?: 0
                if (seen >= MAX_OUTCOMES) continue
                perSourceCount[edge.from] = seen + 1
                boundedEdges.add(edge.copy(to = edge.to.filter { it in stepIndex }.take(MAX_PARALLEL)))
            }

            fun isBackEdge(edge: TaskSummaryEdge): Boolean {
                if (edge.isBack) return true
                val fromIdx = stepIndex[edge.from] ?: return false
                return edge.to.any { (stepIndex[it] ?: Int.MAX_VALUE) <= fromIdx }
            }

            // 1. Topological column assignment.
            val colOf = HashMap<String, Int>()
            steps.forEachIndexed { idx, step ->
                var maxParentCol = -1
                for (edge in boundedEdges) {
                    if (isBackEdge(edge) || step.id !in edge.to) continue
                    val parentIdx = stepIndex[edge.from]
                    val pc = colOf[edge.from]
                    if (parentIdx != null && parentIdx < idx && pc != null) {
                        maxParentCol = max(maxParentCol, pc)
                    }
                }
                colOf[step.id] = if (maxParentCol >= 0) {
                    maxParentCol + 1
                } else {
                    if (idx == 0) 0 else (colOf[steps[idx - 1].id] ?: 0) + 1
                }
            }

            val maxCol = colOf.values.maxOrNull() ?: 0
            val byCol = Array(maxCol + 1) { mutableListOf<TaskStepSummary>() }
            for (step in steps) {
                val c = min(maxCol, max(0, colOf[step.id] ?: 0))
                if (byCol[c].size < MAX_PARALLEL) {
                    byCol[c].add(step)
                }
            }

            val compactDots = HashSet<String>()
            val forwardParents = HashMap<String, MutableList<String>>()
            for (edge in boundedEdges) {
                if (isBackEdge(edge)) continue
                for (target in edge.to) {
                    forwardParents.getOrPut(target) { mutableListOf() }.add(edge.from)
                }
            }

            data class BackArc(val edge: TaskSummaryEdge, val to: String, val topSide: Boolean)
            data class SkipArc(val edgeIdx: Int, val edge: TaskSummaryEdge, val to: String)

            fun buildLayout(): OverviewFlowSummaryLayout {
                val colWidths = byCol.map { colSteps ->
                    colSteps.maxOfOrNull { widthFor(it, it.id in compactDots) } ?: nodeH
                }
                val maxLanes = max(1, byCol.maxOfOrNull { it.size } ?: 1)
                val lanesTotalH = maxLanes * nodeH + max(0, maxLanes - 1) * laneGap
                val centerOffset = (lanesTotalH - nodeH) / 2f

                val colX = FloatArray(colWidths.size)
                var cursorX = pad
                colWidths.forEachIndexed { idx, w ->
                    colX[idx] = cursorX
                    cursorX += w + colGap
                }
                val contentRight = max(pad, cursorX - colGap)

                val relY = HashMap<String, Float>()
                byCol.forEachIndexed { c, colSteps ->
                    val colTotalH = colSteps.size * nodeH + max(0, colSteps.size - 1) * laneGap
                    val yStart = (lanesTotalH - colTotalH) / 2f
                    if (colSteps.size == 1) {
                        val step = colSteps[0]
                        val parents = forwardParents[step.id].orEmpty().filter { (colOf[it] ?: c) < c }
                        val py = if (parents.size == 1) relY[parents[0]] else null
                        relY[step.id] = if (py != null && abs(py - centerOffset) > 1f) py else yStart
                    } else {
                        colSteps.forEachIndexed { lane, step ->
                            relY[step.id] = yStart + lane * (nodeH + laneGap)
                        }
                    }
                }

                val topBacks = mutableListOf<BackArc>()
                val bottomBacks = mutableListOf<BackArc>()
                val topSkips = mutableListOf<SkipArc>()

                boundedEdges.forEachIndexed { eIdx, edge ->
                    if (isBackEdge(edge)) {
                        val taken = edge.takenCount
                        if (mode == Mode.COMPACT && taken == 0) return@forEachIndexed
                        for (target in edge.to) {
                            val fromCol = colOf[edge.from] ?: continue
                            val toCol = colOf[target] ?: continue
                            if (fromCol < toCol) continue
                            val fy = relY[edge.from] ?: centerOffset
                            val ty = relY[target] ?: centerOffset
                            val isTop = maxLanes > 1 && fy < 1f && ty < 1f
                            val arc = BackArc(edge, target, isTop)
                            if (isTop) topBacks.add(arc) else bottomBacks.add(arc)
                        }
                    } else {
                        val fromCol = colOf[edge.from] ?: return@forEachIndexed
                        val fy = relY[edge.from] ?: centerOffset
                        val lineY = fy + nodeH / 2f
                        for (target in edge.to) {
                            val toCol = colOf[target] ?: continue
                            if (toCol <= fromCol + 1) continue
                            val blocked = ((fromCol + 1) until toCol).any { midCol ->
                                byCol[midCol].any { midStep ->
                                    val my = relY[midStep.id] ?: centerOffset
                                    lineY >= my - 4f && lineY <= my + nodeH + 4f
                                }
                            }
                            if (blocked) topSkips.add(SkipArc(eIdx, edge, target))
                        }
                    }
                }

                val backLaneStep = if (mode == Mode.COMPACT) 11f else 18f
                val topTrackCount = topBacks.size + topSkips.size
                val topRoom = if (topTrackCount == 0) 0f else (if (mode == Mode.COMPACT) 12f else 20f) + (topTrackCount - 1) * backLaneStep
                val bottomRoom = if (bottomBacks.isEmpty()) 0f else (if (mode == Mode.COMPACT) 12f else 20f) + (bottomBacks.size - 1) * backLaneStep
                val baseTop = pad + topRoom

                val nodes = mutableListOf<Node>()
                val nodeMap = HashMap<String, Node>()
                byCol.forEachIndexed { c, colSteps ->
                    val colW = colWidths[c]
                    colSteps.forEachIndexed { lane, step ->
                        val isDot = step.id in compactDots
                        val w = if (isDot) nodeH else if (colSteps.size > 1) colW else widthFor(step, false)
                        val x = colX[c] + (colW - w) / 2f
                        val y = baseTop + (relY[step.id] ?: centerOffset)
                        val node = Node(step.id, step, x, y, w, nodeH, c, lane, isDot)
                        nodes.add(node)
                        nodeMap[step.id] = node
                    }
                }

                val edgesOut = mutableListOf<Edge>()
                val incomingCount = HashMap<String, Int>()
                val skipKeySet = topSkips.mapTo(HashSet()) { "${it.edgeIdx}:${it.edge.from}->${it.to}" }

                boundedEdges.forEachIndexed { eIdx, edge ->
                    if (isBackEdge(edge)) return@forEachIndexed
                    val fromNode = nodeMap[edge.from] ?: return@forEachIndexed
                    for (targetId in edge.to) {
                        val toNode = nodeMap[targetId] ?: continue
                        incomingCount[targetId] = (incomingCount[targetId] ?: 0) + 1
                        val skipKey = "$eIdx:${edge.from}->$targetId"
                        if (skipKey in skipKeySet) continue
                        val start = FlowPoint(fromNode.x + fromNode.width, fromNode.y + fromNode.height / 2f)
                        val end = FlowPoint(toNode.x, toNode.y + toNode.height / 2f)
                        val midX = if (fromNode.column + 1 == toNode.column) {
                            (start.x + end.x) / 2f
                        } else {
                            max(start.x + colGap / 2f, end.x - colGap / 2f)
                        }
                        val points = if (abs(start.y - end.y) < 0.5f) {
                            listOf(start, end)
                        } else {
                            listOf(start, FlowPoint(midX, start.y), FlowPoint(midX, end.y), end)
                        }
                        val fromStep = stepById[edge.from]
                        val toStep = stepById[targetId]
                        val went = edge.takenCount > 0 ||
                            (fromStep?.state == StepState.DONE && toStep?.state != StepState.NOT_REACHED && toStep?.state != null)
                        edgesOut.add(
                            Edge(
                                id = "f:$eIdx:${edge.from}->$targetId",
                                from = edge.from,
                                to = targetId,
                                back = false,
                                went = went,
                                join = false,
                                points = points,
                                label = null,
                                labelCenter = null,
                            ),
                        )
                    }
                }

                topSkips.forEachIndexed { idx, skip ->
                    val fromNode = nodeMap[skip.edge.from] ?: return@forEachIndexed
                    val toNode = nodeMap[skip.to] ?: return@forEachIndexed
                    val laneOffset = (if (mode == Mode.COMPACT) 8f else 13f) + (topBacks.size + idx) * backLaneStep
                    val railY = baseTop - laneOffset
                    val start = FlowPoint(fromNode.x + fromNode.width, fromNode.y + fromNode.height * 0.32f)
                    val turnOutX = fromNode.x + fromNode.width + colGap * 0.35f
                    val turnInX = toNode.x - colGap * 0.35f
                    val end = FlowPoint(toNode.x, toNode.y + toNode.height * 0.32f)
                    val labelText = if (mode == Mode.EXPANDED) skip.edge.shownLabel else null
                    edgesOut.add(
                        Edge(
                            id = "s:${skip.edgeIdx}:${skip.edge.from}->${skip.to}",
                            from = skip.edge.from,
                            to = skip.to,
                            back = false,
                            went = skip.edge.takenCount > 0,
                            join = false,
                            points = listOf(
                                start,
                                FlowPoint(turnOutX, start.y),
                                FlowPoint(turnOutX, railY),
                                FlowPoint(turnInX, railY),
                                FlowPoint(turnInX, end.y),
                                end,
                            ),
                            label = labelText,
                            labelCenter = labelText?.let { FlowPoint((turnOutX + turnInX) / 2f, railY) },
                        ),
                    )
                }

                for (i in edgesOut.indices) {
                    val e = edgesOut[i]
                    if (!e.back && (incomingCount[e.to] ?: 0) > 1) {
                        edgesOut[i] = e.copy(join = true)
                    }
                }

                fun appendBacks(list: List<BackArc>, topSide: Boolean) {
                    list.forEachIndexed { idx, arc ->
                        val fromNode = nodeMap[arc.edge.from] ?: return@forEachIndexed
                        val toNode = nodeMap[arc.to] ?: return@forEachIndexed
                        val laneOffset = (if (mode == Mode.COMPACT) 8f else 13f) + idx * backLaneStep
                        val railY = if (topSide) baseTop - laneOffset else baseTop + lanesTotalH + laneOffset
                        val startY = if (topSide) fromNode.y else fromNode.y + fromNode.height
                        val endY = if (topSide) toNode.y else toNode.y + toNode.height
                        val sx = fromNode.x + fromNode.width * 0.5f
                        val ex = toNode.x + toNode.width * 0.5f
                        val taken = arc.edge.takenCount
                        val limit = arc.edge.limit ?: sendBackLimit
                        val labelText = if (mode == Mode.EXPANDED) {
                            if (taken > 0) "${arc.edge.shownLabel} $taken/$limit" else arc.edge.shownLabel
                        } else null
                        edgesOut.add(
                            Edge(
                                id = "b:${if (topSide) "t" else "d"}:$idx:${arc.edge.from}->${arc.to}",
                                from = arc.edge.from,
                                to = arc.to,
                                back = true,
                                went = taken > 0,
                                join = false,
                                points = listOf(
                                    FlowPoint(sx, startY),
                                    FlowPoint(sx, railY),
                                    FlowPoint(ex, railY),
                                    FlowPoint(ex, endY),
                                ),
                                label = labelText,
                                labelCenter = labelText?.let { FlowPoint((sx + ex) / 2f, railY) },
                            ),
                        )
                    }
                }
                appendBacks(topBacks, topSide = true)
                appendBacks(bottomBacks, topSide = false)

                return OverviewFlowSummaryLayout(
                    hasTopology = true,
                    width = contentRight + pad,
                    height = baseTop + lanesTotalH + bottomRoom + pad,
                    nodes = nodes,
                    edges = edgesOut,
                )
            }

            var layout = buildLayout()
            if (mode == Mode.COMPACT && maxCompactWidth != null && layout.width > maxCompactWidth) {
                for (targetState in listOf(StepState.DONE, StepState.NOT_REACHED)) {
                    val candidates = if (targetState == StepState.DONE) steps else steps.asReversed()
                    for (step in candidates) {
                        if (step.state != targetState) continue
                        if (layout.width <= maxCompactWidth) break
                        compactDots.add(step.id)
                        layout = buildLayout()
                    }
                }
            }
            return layout
        }

        private fun nodeWidth(
            step: TaskStepSummary,
            mode: Mode,
            compactDot: Boolean,
            roundLabel: (Int) -> String,
            waitingLabel: String,
            secondaryLabel: ((TaskStepSummary) -> String)?,
        ): Float {
            if (compactDot) return 24f
            val iconW = when (step.state) {
                StepState.DONE -> 15f
                StepState.RUNNING -> 16f
                StepState.ERROR -> 15f
                else -> 0f
            }
            if (mode == Mode.EXPANDED) {
                val nameW = estimatedTextWidth(step.shownName, 12.5f)
                val roundW = if (step.rounds > 1) 5f + estimatedTextWidth(roundLabel(step.rounds), 10.5f) else 0f
                val line1W = iconW + nameW + roundW
                val hasSecondLine = step.state != StepState.NOT_REACHED || step.mode == "review"
                val secondText = secondaryLabel?.invoke(step) ?: if (step.state == StepState.NEEDS_YOU) waitingLabel else ""
                val markW = if (step.agentId != null && step.state != StepState.NOT_REACHED) 15f else 0f
                val line2W = if (hasSecondLine) markW + estimatedTextWidth(secondText, 11f) else 0f
                return max(112f, ceil(18f + max(line1W, line2W) + 8f))
            }
            val textW = estimatedTextWidth(step.shownName, 12f)
            val extraW = when {
                step.state == StepState.NEEDS_YOU -> 5f + estimatedTextWidth(waitingLabel, 10.5f)
                step.rounds > 1 -> 5f + estimatedTextWidth(roundLabel(step.rounds), 10.5f)
                else -> 0f
            }
            return max(48f, ceil(16f + iconW + textW + extraW + 8f))
        }

        fun estimatedTextWidth(text: String, fontSize: Float): Float {
            var sum = 0f
            for (ch in text) {
                val code = ch.code
                sum += when {
                    code in 0x2E80..0xFFEF -> fontSize * 1.05f
                    ch.isUpperCase() -> fontSize * 0.72f
                    ch in " .,ilItfrj/" -> fontSize * 0.42f
                    else -> fontSize * 0.64f
                }
            }
            return sum
        }
    }
}

/** Pure local state machine for Overview's "While you were away" summary card. */
data class OverviewAwayTracker(
    val backgroundedAt: Double? = null,
    val awayDurationMs: Double? = null,
    val awaySinceMs: Double? = null,
    val dismissedBatchKey: String? = null,
) {
    fun didLeaveForeground(nowMs: Double): OverviewAwayTracker =
        if (backgroundedAt == null) copy(backgroundedAt = nowMs) else this

    fun didBecomeActive(nowMs: Double, thresholdMs: Double = DEFAULT_THRESHOLD_MS): OverviewAwayTracker {
        val left = backgroundedAt ?: return this
        val elapsed = nowMs - left
        return if (elapsed >= thresholdMs) {
            copy(backgroundedAt = null, awaySinceMs = left, awayDurationMs = elapsed)
        } else {
            copy(backgroundedAt = null)
        }
    }

    fun activeBatchKey(waitingIds: List<String>, summaryIds: List<String>): String? {
        if (awayDurationMs == null) return null
        if (waitingIds.isEmpty() && summaryIds.isEmpty()) return null
        val key = (waitingIds.sorted() + "|" + summaryIds.sorted()).joinToString(",")
        return if (key == dismissedBatchKey) null else key
    }

    fun dismiss(batchKey: String): OverviewAwayTracker = copy(
        dismissedBatchKey = batchKey,
        awayDurationMs = null,
        awaySinceMs = null,
    )

    companion object {
        const val DEFAULT_THRESHOLD_MS: Double = 15.0 * 60.0 * 1000.0
    }
}

/** Result summary for batch Stop / Archive actions in Overview Edit Mode. */
data class OverviewBatchSummary(
    val succeeded: Int,
    val failures: List<Failure>,
) {
    data class Failure(
        val id: String,
        val title: String,
        val reason: String,
    )

    val isAllSucceeded: Boolean get() = failures.isEmpty()
    val isPartialFailure: Boolean get() = succeeded > 0 && failures.isNotEmpty()
}

/** Canonical entity key used to deduplicate waiting counts across Overview, Away card, badge, and Review queue. */
sealed interface OverviewWaitingKey {
    data class Session(val hostId: String, val sessionId: String) : OverviewWaitingKey
    data class Task(val hostId: String, val taskId: String) : OverviewWaitingKey
    data class Routine(val hostId: String, val routineId: String) : OverviewWaitingKey
    data class Bot(val hostId: String, val botId: String) : OverviewWaitingKey

    companion object {
        fun fromInboxSender(
            hostId: String,
            sender: AgentInboxSender,
            taskId: String?,
            routineId: String?,
            sessionId: String?,
        ): OverviewWaitingKey = when (sender.kind) {
            AgentInboxSenderKind.TASK -> Task(hostId, sender.id)
            AgentInboxSenderKind.ROUTINE -> Routine(hostId, sender.id)
            AgentInboxSenderKind.SESSION -> when {
                !taskId.isNullOrEmpty() -> Task(hostId, taskId)
                !routineId.isNullOrEmpty() -> Routine(hostId, routineId)
                else -> Session(hostId, sender.id)
            }
            AgentInboxSenderKind.BOT -> when {
                !taskId.isNullOrEmpty() -> Task(hostId, taskId)
                !routineId.isNullOrEmpty() -> Routine(hostId, routineId)
                !sessionId.isNullOrEmpty() && sender.id.isEmpty() -> Session(hostId, sessionId)
                else -> Bot(hostId, sender.id)
            }
        }
    }
}

/** Pure deduplication helper guaranteeing exact count parity across Overview surfaces. */
object OverviewWaitingDeduplicator {
    fun uniqueKeys(
        blocking: List<OverviewWaitingKey>,
        handOffs: List<OverviewWaitingKey>,
    ): List<OverviewWaitingKey> {
        val seen = HashSet<OverviewWaitingKey>(blocking.size + handOffs.size)
        val out = ArrayList<OverviewWaitingKey>(blocking.size + handOffs.size)
        for (k in blocking) if (seen.add(k)) out.add(k)
        for (k in handOffs) if (seen.add(k)) out.add(k)
        return out
    }
}

/** Extracts a concise opening excerpt from a Markdown review document for inline preview cards. */
object OverviewDocumentExcerpt {
    fun extract(markdown: String, title: String? = null, maxCharacters: Int = 260): String? {
        var text = markdown.replace("\r\n", "\n")
        if (text.startsWith("---\n")) {
            val endIdx = text.indexOf("\n---\n", startIndex = 4)
            if (endIdx >= 0) text = text.substring(endIdx + 5)
        }
        val normalizedTitle = title?.trim()?.lowercase()
        val lines = text.split("\n")
        val paragraphs = mutableListOf<String>()
        val current = mutableListOf<String>()
        var inCodeFence = false
        var skippedFirstHeading = false

        fun flushParagraph() {
            val joined = current.joinToString(" ").trim()
            current.clear()
            if (joined.isNotEmpty()) paragraphs.add(joined)
        }

        for (raw in lines) {
            val trimmed = raw.trim()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                continue
            }
            if (inCodeFence) continue
            if (trimmed.isEmpty()) {
                flushParagraph()
                if (paragraphs.size >= 2) break
                continue
            }
            if (trimmed.startsWith("#")) {
                val headingBody = trimmed.trimStart('#').trim()
                if (!skippedFirstHeading && paragraphs.isEmpty() && current.isEmpty()) {
                    skippedFirstHeading = true
                    if (normalizedTitle == null || headingBody.lowercase() == normalizedTitle) continue
                }
                if (paragraphs.isNotEmpty() || current.isNotEmpty()) {
                    flushParagraph()
                    break
                }
                if (headingBody.isNotEmpty()) current.add(cleanInlineMarkdown(headingBody))
                continue
            }
            if (trimmed.all { it in "-_*|: " }) continue
            var line = trimmed
            if (line.startsWith("> ")) line = line.substring(2)
            if (line.startsWith("- ") || line.startsWith("* ")) {
                flushParagraph()
                paragraphs.add(cleanInlineMarkdown("• " + line.substring(2)))
                if (paragraphs.size >= 3) break
                continue
            }
            current.add(cleanInlineMarkdown(line))
        }
        flushParagraph()

        val combined = paragraphs.joinToString("\n").trim()
        if (combined.isEmpty()) return null
        if (combined.length <= maxCharacters) return combined
        return combined.substring(0, maxCharacters).trim() + "…"
    }

    private fun cleanInlineMarkdown(raw: String): String {
        var s = raw
        while (true) {
            val open = s.indexOf('[')
            if (open < 0) break
            val mid = s.indexOf("](", open)
            if (mid < 0) break
            val close = s.indexOf(')', mid + 2)
            if (close < 0) break
            val label = s.substring(open + 1, mid)
            s = s.substring(0, open) + label + s.substring(close + 1)
        }
        for (token in listOf("**", "__", "~~", "`")) {
            s = s.replace(token, "")
        }
        return s.trim()
    }
}

/**
 * Coordinates deferred workflow review and person-step answers across a 5-second Undo window.
 * Guarantees at-most-once execution, flushes on background/disconnect, cancels cleanly on Undo,
 * and records background failures for foreground presentation.
 */
class DeferredWorkflowAnswerCoordinator(
    private val scope: CoroutineScope,
    private val holdMs: Long = HOLD_MS,
) {
    enum class Phase { WAITING, SENDING }

    data class PendingEntry(
        val key: String,
        val hostId: String,
        val taskId: String,
        val roundId: String,
        val title: String,
        val actionLabel: String,
        val waitingMessage: String,
        val phase: Phase,
    )

    data class SendFailure(
        val id: String,
        val hostId: String,
        val taskId: String,
        val roundId: String,
        val title: String,
        val actionLabel: String,
        val reason: String,
    )

    private class Record(
        var entry: PendingEntry,
        val send: suspend () -> Unit,
        val onSuccess: () -> Unit,
        val onFailure: (String) -> Unit,
        val onUndo: () -> Unit,
    ) {
        var committed = false
        var sleepJob: Job? = null
        var sendJob: Job? = null
    }

    private val records = LinkedHashMap<String, Record>()
    private val _pending = LinkedHashMap<String, PendingEntry>()
    private val _deferredFailures = mutableListOf<SendFailure>()

    val pending: Map<String, PendingEntry> get() = _pending.toMap()
    val hasPendingWork: Boolean get() = records.isNotEmpty()
    var isForeground: Boolean = true

    var onChange: (() -> Unit)? = null
    var onToastDismiss: ((String) -> Unit)? = null
    var onForegroundFailure: ((SendFailure) -> Unit)? = null

    fun schedule(
        key: String,
        hostId: String,
        taskId: String,
        roundId: String,
        title: String,
        actionLabel: String,
        waitingMessage: String,
        delayMs: Long = holdMs,
        send: suspend () -> Unit,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {},
        onUndo: () -> Unit = {},
    ) {
        val existing = records[key]
        if (existing != null) {
            if (existing.committed) return
            existing.sleepJob?.cancel()
            records.remove(key)
        }
        val entry = PendingEntry(
            key = key,
            hostId = hostId,
            taskId = taskId,
            roundId = roundId,
            title = title,
            actionLabel = actionLabel,
            waitingMessage = waitingMessage,
            phase = Phase.WAITING,
        )
        val record = Record(entry, send, onSuccess, onFailure, onUndo)
        records[key] = record
        _pending[key] = entry
        onChange?.invoke()

        record.sleepJob = scope.launch {
            delay(delayMs)
            if (records[key] === record) {
                startCommit(key, record)
            }
        }
    }

    fun undo(key: String): Boolean {
        val record = records[key] ?: return false
        if (record.committed) return false
        record.sleepJob?.cancel()
        records.remove(key)
        _pending.remove(key)
        onToastDismiss?.invoke(key)
        onChange?.invoke()
        record.onUndo()
        return true
    }

    suspend fun flushAll() {
        val jobs = records.keys.toList().mapNotNull { commitIfNeeded(it) }
        jobs.forEach { it.join() }
    }

    suspend fun flush(hostId: String) {
        val jobs = records.entries
            .filter { it.value.entry.hostId == hostId }
            .map { it.key }
            .mapNotNull { commitIfNeeded(it) }
        jobs.forEach { it.join() }
    }

    fun consumeDeferredFailures(): List<SendFailure> {
        val out = _deferredFailures.toList()
        _deferredFailures.clear()
        return out
    }

    private fun commitIfNeeded(key: String): Job? {
        val record = records[key] ?: return null
        return record.sendJob ?: startCommit(key, record)
    }

    private fun startCommit(key: String, record: Record): Job {
        record.sendJob?.let { return it }
        record.committed = true
        record.sleepJob?.cancel()
        record.sleepJob = null
        val sending = record.entry.copy(phase = Phase.SENDING)
        record.entry = sending
        _pending[key] = sending
        onToastDismiss?.invoke(key)
        onChange?.invoke()

        val job = scope.launch {
            try {
                record.send()
                if (records[key] !== record) return@launch
                records.remove(key)
                _pending.remove(key)
                onChange?.invoke()
                record.onSuccess()
            } catch (t: Throwable) {
                if (records[key] !== record) return@launch
                records.remove(key)
                _pending.remove(key)
                onChange?.invoke()
                val reason = t.message ?: t::class.simpleName.orEmpty()
                record.onUndo()
                record.onFailure(reason)
                val failure = SendFailure(
                    id = key,
                    hostId = record.entry.hostId,
                    taskId = record.entry.taskId,
                    roundId = record.entry.roundId,
                    title = record.entry.title,
                    actionLabel = record.entry.actionLabel,
                    reason = reason,
                )
                if (isForeground) {
                    onForegroundFailure?.invoke(failure)
                } else {
                    _deferredFailures.removeAll { it.id == failure.id }
                    _deferredFailures.add(failure)
                }
            }
        }
        record.sendJob = job
        return job
    }

    companion object {
        const val HOLD_MS: Long = 5_000L
    }
}
