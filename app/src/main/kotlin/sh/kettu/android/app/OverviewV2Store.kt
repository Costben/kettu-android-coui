package sh.kettu.android.app

import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sh.kettu.android.ui.common.KettuToast
import sh.kettu.kit.client.answerStep
import sh.kettu.kit.client.cancelTask
import sh.kettu.kit.client.extendSendBackLimit
import sh.kettu.kit.client.reviewRound
import sh.kettu.kit.client.skipStep
import sh.kettu.kit.model.DeferredWorkflowAnswerCoordinator
import sh.kettu.kit.model.OverviewAwayTracker
import sh.kettu.kit.model.OverviewBatchSummary
import sh.kettu.kit.model.OverviewKind
import sh.kettu.kit.model.OverviewSide
import sh.kettu.kit.model.TaskSummary

/** Reactive UI state for the Overview/Inbox 2nd root tab (aligned with iOS `OverviewStore`). */
data class OverviewV2UiState(
    val side: OverviewSide = OverviewSide.OVERVIEW,
    val kind: OverviewKind = OverviewKind.ALL,
    val editing: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val foldedGroups: Set<String> = emptySet(),
    val awayTracker: OverviewAwayTracker = OverviewAwayTracker(),
    val batchBusy: Boolean = false,
    val batchError: String? = null,
    val accessoryHeightDp: Float = 0f,
    val pendingAnswers: Map<String, DeferredWorkflowAnswerCoordinator.PendingEntry> = emptyMap(),
    val deferredFailures: List<DeferredWorkflowAnswerCoordinator.SendFailure> = emptyList(),
)

/**
 * Multi-host store coordinating the Overview/Inbox root tab:
 * - Persists `Overview | Inbox` side selection across relaunches
 * - Manages filter pills (`All`, `Workflows`, `Sessions`, `Bots`, `Routines`), project folds,
 *   Edit Mode multi-select batch Stop / Archive, and "While you were away" tracking
 * - Coordinates 5-second deferred undoable workflow reviews via [DeferredWorkflowAnswerCoordinator]
 */
class OverviewV2Store(
    private val scope: CoroutineScope,
    private val prefs: SharedPreferences? = null,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow(
        OverviewV2UiState(
            side = OverviewSide.fromRaw(prefs?.getString(KEY_SIDE, null)),
        ),
    )
    val state: StateFlow<OverviewV2UiState> = _state.asStateFlow()

    val deferredCoordinator = DeferredWorkflowAnswerCoordinator(scope).apply {
        onChange = {
            _state.update { it.copy(pendingAnswers = pending) }
        }
        onForegroundFailure = { failure ->
            _state.update { cur ->
                cur.copy(deferredFailures = cur.deferredFailures.filterNot { it.id == failure.id } + failure)
            }
        }
    }

    fun setSide(side: OverviewSide) {
        if (_state.value.side == side) return
        prefs?.edit()?.putString(KEY_SIDE, side.rawValue)?.apply()
        _state.update { cur ->
            cur.copy(
                side = side,
                editing = if (side != OverviewSide.OVERVIEW) false else cur.editing,
                selectedIds = if (side != OverviewSide.OVERVIEW) emptySet() else cur.selectedIds,
            )
        }
    }

    fun setKind(kind: OverviewKind) {
        _state.update { it.copy(kind = kind) }
    }

    fun setEditing(editing: Boolean) {
        _state.update { cur ->
            cur.copy(
                editing = editing,
                selectedIds = if (editing) cur.selectedIds else emptySet(),
            )
        }
    }

    fun toggleSelected(id: String) {
        _state.update { cur ->
            val next = if (id in cur.selectedIds) cur.selectedIds - id else cur.selectedIds + id
            cur.copy(selectedIds = next)
        }
    }

    fun selectAll(ids: Collection<String>) {
        _state.update { cur ->
            val allSelected = ids.isNotEmpty() && ids.all { it in cur.selectedIds }
            cur.copy(selectedIds = if (allSelected) emptySet() else ids.toSet())
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedIds = emptySet()) }
    }

    fun toggleFold(groupId: String) {
        _state.update { cur ->
            val next = if (groupId in cur.foldedGroups) cur.foldedGroups - groupId else cur.foldedGroups + groupId
            cur.copy(foldedGroups = next)
        }
    }

    fun setAccessoryHeightDp(heightDp: Float) {
        val clamped = heightDp.coerceAtLeast(0f)
        if (_state.value.accessoryHeightDp != clamped) {
            _state.update { it.copy(accessoryHeightDp = clamped) }
        }
    }

    fun onEnterBackground() {
        deferredCoordinator.isForeground = false
        _state.update { cur -> cur.copy(awayTracker = cur.awayTracker.didLeaveForeground(nowMs().toDouble())) }
        if (deferredCoordinator.hasPendingWork) {
            scope.launch { deferredCoordinator.flushAll() }
        }
    }

    fun onReturnForeground() {
        deferredCoordinator.isForeground = true
        val drained = deferredCoordinator.consumeDeferredFailures()
        _state.update { cur ->
            cur.copy(
                awayTracker = cur.awayTracker.didBecomeActive(nowMs().toDouble()),
                deferredFailures = if (drained.isEmpty()) cur.deferredFailures else cur.deferredFailures + drained,
            )
        }
    }

    fun dismissAway(batchKey: String) {
        _state.update { cur -> cur.copy(awayTracker = cur.awayTracker.dismiss(batchKey)) }
    }

    fun dismissDeferredFailure(id: String) {
        _state.update { cur -> cur.copy(deferredFailures = cur.deferredFailures.filterNot { it.id == id }) }
    }

    fun scheduleWorkflowReview(
        host: HostModel,
        task: TaskSummary,
        roundId: String,
        approve: Boolean,
        note: String?,
        actionLabel: String,
        waitingMessage: String,
        onToast: (KettuToast) -> Unit,
    ) {
        val key = "${host.id}/${task.id}/$roundId"
        deferredCoordinator.schedule(
            key = key,
            hostId = host.id,
            taskId = task.id,
            roundId = roundId,
            title = task.title,
            actionLabel = actionLabel,
            waitingMessage = waitingMessage,
            send = {
                host.client.reviewRound(taskId = task.id, roundId = roundId, approve = approve, note = note)
            },
            onFailure = { reason ->
                onToast(KettuToast(message = reason))
            },
        )
        onToast(
            KettuToast(
                message = waitingMessage,
                actionLabel = KettuStrings.t("Undo"),
                onAction = { deferredCoordinator.undo(key) },
            ),
        )
    }

    fun scheduleWorkflowPersonAnswer(
        host: HostModel,
        task: TaskSummary,
        roundId: String,
        outcome: String,
        note: String?,
        actionLabel: String,
        waitingMessage: String,
        onToast: (KettuToast) -> Unit,
    ) {
        val key = "${host.id}/${task.id}/$roundId"
        deferredCoordinator.schedule(
            key = key,
            hostId = host.id,
            taskId = task.id,
            roundId = roundId,
            title = task.title,
            actionLabel = actionLabel,
            waitingMessage = waitingMessage,
            send = {
                host.client.answerStep(taskId = task.id, roundId = roundId, outcome = outcome, note = note)
            },
            onFailure = { reason ->
                onToast(KettuToast(message = reason))
            },
        )
        onToast(
            KettuToast(
                message = waitingMessage,
                actionLabel = KettuStrings.t("Undo"),
                onAction = { deferredCoordinator.undo(key) },
            ),
        )
    }

    suspend fun extendSendBackLimit(host: HostModel, taskId: String, stepId: String): Result<Unit> = runCatching {
        host.client.extendSendBackLimit(taskId = taskId, stepId = stepId)
        Unit
    }

    suspend fun skipWorkflowStep(host: HostModel, taskId: String, stepId: String, skip: Boolean): Result<Unit> = runCatching {
        host.client.skipStep(taskId = taskId, stepId = stepId, skip = skip)
        Unit
    }

    suspend fun executeBatchStop(
        targets: List<BatchTarget>,
    ): OverviewBatchSummary {
        _state.update { it.copy(batchBusy = true, batchError = null) }
        var succeeded = 0
        val failures = mutableListOf<OverviewBatchSummary.Failure>()
        try {
            for (target in targets) {
                try {
                    when (target) {
                        is BatchTarget.Session -> target.host.client.cancel(target.sessionId)
                        is BatchTarget.Workflow -> target.host.client.cancelTask(target.taskId)
                        is BatchTarget.RoutineRun -> target.host.client.cancel(target.sessionId)
                    }
                    succeeded++
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    failures.add(
                        OverviewBatchSummary.Failure(
                            id = target.id,
                            title = target.title,
                            reason = failureWords(t, target.host.state.value.name),
                        ),
                    )
                }
            }
        } finally {
            _state.update { it.copy(batchBusy = false, editing = false, selectedIds = emptySet()) }
        }
        return OverviewBatchSummary(succeeded = succeeded, failures = failures)
    }

    suspend fun executeBatchArchive(
        targets: List<BatchTarget>,
    ): OverviewBatchSummary {
        _state.update { it.copy(batchBusy = true, batchError = null) }
        var succeeded = 0
        val failures = mutableListOf<OverviewBatchSummary.Failure>()
        try {
            for (target in targets) {
                try {
                    when (target) {
                        is BatchTarget.Session -> target.host.client.archive(target.sessionId)
                        is BatchTarget.Workflow -> target.host.archiveTask(target.taskId)
                        is BatchTarget.RoutineRun -> Unit
                    }
                    succeeded++
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    failures.add(
                        OverviewBatchSummary.Failure(
                            id = target.id,
                            title = target.title,
                            reason = failureWords(t, target.host.state.value.name),
                        ),
                    )
                }
            }
        } finally {
            _state.update { it.copy(batchBusy = false, editing = false, selectedIds = emptySet()) }
        }
        return OverviewBatchSummary(succeeded = succeeded, failures = failures)
    }

    sealed interface BatchTarget {
        val id: String
        val title: String
        val host: HostModel

        data class Session(override val id: String, override val title: String, override val host: HostModel, val sessionId: String) : BatchTarget
        data class Workflow(override val id: String, override val title: String, override val host: HostModel, val taskId: String) : BatchTarget
        data class RoutineRun(override val id: String, override val title: String, override val host: HostModel, val sessionId: String) : BatchTarget
    }

    private companion object {
        const val KEY_SIDE = "kettu.overview.side"
    }
}
