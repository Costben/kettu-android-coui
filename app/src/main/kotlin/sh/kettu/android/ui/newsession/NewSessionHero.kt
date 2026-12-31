package sh.kettu.android.ui.newsession

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import sh.kettu.android.ui.common.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuBrandIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.tabular
import sh.kettu.android.ui.common.BackgroundTasksMark
import sh.kettu.android.ui.common.DotMatrix
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCard
import sh.kettu.android.ui.common.LazyListKeyUtils
import sh.kettu.android.ui.common.rememberKeptState
import sh.kettu.android.ui.home.WaitDot
import sh.kettu.android.ui.home.displayTitle
import sh.kettu.android.ui.home.isLive
import sh.kettu.android.ui.home.listText
import sh.kettu.android.ui.main.pickerConnection
import sh.kettu.kit.model.PullRequestRef
import sh.kettu.kit.model.SessionAttention
import sh.kettu.kit.model.SessionOrigin
import sh.kettu.kit.model.SessionStatus
import sh.kettu.kit.model.SessionSummary
import sh.kettu.kit.model.waitsForTasks
import sh.kettu.kit.remote.Relay
import sh.kettu.kit.remote.RelayRegionService
import kotlin.random.Random

/**
 * Write-first hero opening: 30dp shaded fox beside the moment-aware serif greeting
 * (matches iOS `NewSessionHero.swift`).
 */
@Composable
internal fun NewSessionHero(
    hosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    profileName: String?,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    // One greeting each time the page is opened, whatever layout draws it.
    val seed by rememberKeptState("greeting") { Random.nextInt(1000) }
    val greeting = remember(hosts, hostStates, profileName, nowMs / 60_000L, seed) {
        val anyLoaded = hosts.any { hostStates[it.id]?.loaded == true }
        val lastStarted = hosts.flatMap { hostStates[it.id]?.visibleSessions.orEmpty() }
            .filter { it.origin == SessionOrigin.USER }
            .maxOfOrNull { it.createdAt }
        NewSessionGreetingLogic.greetingLine(
            nowMs = nowMs,
            lastStartedMs = lastStarted ?: if (anyLoaded) null else 0.0,
            profileName = profileName,
            seed = seed,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KettuBrandIcon(size = 30.dp, elevated = false)
        Text(
            text = greeting,
            style = KettuType.proseGreeting.copy(
                fontSize = 26.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.4).sp,
            ),
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
    }
}

/**
 * Pick up where you left off: vertical plain rows for the user's latest three sessions across ALL
 * paired computers (independent of the selected computer below), matching iOS `PickUpList`.
 */
@Composable
internal fun NewSessionPickUpList(
    hosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    onOpenSession: (hostId: String, sessionId: String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = Palette.colors
    val items = remember(hosts, hostStates) {
        LazyListKeyUtils.deduplicateByKey(
            hosts.flatMap { host ->
                val st = hostStates[host.id] ?: return@flatMap emptyList()
                st.visibleSessions
                    .filter { it.origin == SessionOrigin.USER && it.parentId == null && !st.isSessionArchived(it.id) }
                    .map { Triple(host, st, it) }
            }.sortedByDescending { it.third.updatedAt },
        ) { "${it.first.id}/${it.third.id}" }.take(3)
    }
    if (items.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = KettuStrings.t("Pick up where you left off"),
                style = listText(15f, FontWeight.Medium),
                color = colors.ink3,
                maxLines = 1,
                modifier = Modifier.semantics { heading() },
            )
        }
        items.forEach { (host, st, summary) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clickable(enabled = enabled) { onOpenSession(host.id, summary.id) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.width(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AgentMark(agentId = summary.agentId, size = 18.dp)
                }
                Text(
                    text = summary.displayTitle,
                    style = listText(16f),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PickUpSessionEnd(hostState = st, summary = summary)
            }
        }
    }
}

@Composable
private fun PickUpSessionEnd(
    hostState: HostUiState,
    summary: SessionSummary,
) {
    val colors = Palette.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            summary.status == SessionStatus.AWAITING_PERMISSION || summary.permissionCount > 0 -> {
                WaitDot(size = 8.dp)
            }
            summary.status == SessionStatus.RUNNING || summary.status == SessionStatus.STARTING -> {
                DotMatrix(size = 14.dp, color = colors.fox, animated = hostState.isLive)
            }
            summary.waitsForTasks -> {
                BackgroundTasksMark(session = summary, size = 14.dp)
            }
            summary.status == SessionStatus.FAILED || summary.attention == SessionAttention.ERROR -> {
                Text(
                    text = KettuStrings.t("Failed"),
                    style = listText(14f),
                    color = colors.danger,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            summary.status == SessionStatus.AUTH_REQUIRED -> {
                Text(
                    text = KettuStrings.t("Sign in"),
                    style = listText(14f),
                    color = colors.att,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            else -> {
                summary.pr?.let { pr ->
                    val prTint = pickUpPrColor(pr)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        KettuIconView(
                            icon = if (pr.state == "merged") KettuIcon.Merge else KettuIcon.Pr,
                            size = 14.dp,
                            tint = prTint,
                        )
                        Text(
                            text = pr.number.toString(),
                            style = listText(14f).tabular,
                            color = prTint,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (summary.attention == SessionAttention.UNREAD) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(colors.control, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun pickUpPrColor(pr: PullRequestRef) = when (pr.state) {
    "merged" -> Palette.colors.ghMerged
    "closed" -> Palette.colors.dangerStrong
    "draft" -> Palette.colors.ghDraft
    else -> Palette.colors.ghOpen
}

/**
 * Shown in New Session when no computer is paired or no paired computer is currently connected
 * (explicitly surfaces `"Update Kettu on this computer to connect"` instead of generic Offline).
 */
@Composable
internal fun NewSessionNoHostCard(
    pairedHosts: List<HostModel>,
    hostStates: Map<String, HostUiState>,
    regionSnapshot: RelayRegionService.Snapshot,
    relayMain: String = Relay.MAIN,
    nowMs: Long,
    onAddComputer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    if (pairedHosts.isEmpty()) {
        KettuCard(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            cornerRadius = 16.dp,
            padding = PaddingValues(18.dp),
        ) {
            Text(
                text = KettuStrings.t("Pair a computer first"),
                style = KettuType.rowTitle,
                color = colors.ink,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = KettuStrings.t("Sessions run on your computer. Add one to start working."),
                style = KettuType.facts,
                color = colors.ink3,
            )
            Spacer(Modifier.height(14.dp))
            KettuButton(
                text = KettuStrings.t("Add a computer"),
                icon = KettuIcon.Plus,
                onClick = onAddComputer,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = KettuStrings.t("No computer is connected"),
            style = KettuType.section.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = colors.ink3,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        KettuCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            padding = PaddingValues(0.dp),
        ) {
            pairedHosts.forEachIndexed { index, host ->
                val st = hostStates[host.id]
                val needsUpdate = st?.needsKettuUpdate == true
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.lineSubtle,
                        modifier = Modifier.padding(start = 46.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    HostSystemIcon(system = st?.platform, size = 18.dp, tint = colors.faint)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = st?.name ?: host.knownHost.name,
                            style = KettuType.rowTitle.copy(fontSize = 15.sp),
                            color = colors.ink2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val reason = when {
                            needsUpdate -> KettuStrings.t("Update Kettu on this computer to connect")
                            st != null -> st.pickerConnection(regionSnapshot, relayMain, nowMs)
                            else -> KettuStrings.t("Offline")
                        }
                        Text(
                            text = reason,
                            style = KettuType.facts,
                            color = if (needsUpdate) colors.warning else colors.ink3,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!needsUpdate) {
                        KettuButton(
                            text = KettuStrings.t("Retry"),
                            style = KettuButtonStyle.Subtle,
                            compact = true,
                            onClick = { host.remote?.retry() },
                        )
                    }
                }
            }
        }
    }
}
