package sh.kettu.android.ui.newsession

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import sh.kettu.android.ui.common.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.HostUiState
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.words
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.DotMatrix
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuCard
import sh.kettu.android.ui.common.rememberKept
import sh.kettu.android.ui.common.rememberKeptLive
import sh.kettu.android.ui.common.rememberKeptOpen
import sh.kettu.android.ui.common.rememberKeptScope
import sh.kettu.kit.client.checkAgents
import sh.kettu.kit.client.detectedPrograms
import sh.kettu.kit.client.installAgent
import sh.kettu.kit.client.reloadEnvironment

/**
 * Shown when the chosen online computer has zero usable agents (1:1 parity with iOS `AgentGuide`).
 * Uses native 3x3 [DotMatrix] loaders — zero circular spinners.
 */
@Composable
internal fun NewSessionAgentGuideCard(
    host: HostModel,
    hostState: HostUiState,
    onOpenAgentDetail: (String) -> Unit,
    onOpenManageAgents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val scope = rememberKeptScope()
    val guideIds = remember { listOf("claude-code", "codex", "opencode", "pi") }
    val statuses = remember(hostState.agents) {
        guideIds.mapNotNull { id -> hostState.agents.firstOrNull { it.id == id } }
    }
    var detecting by rememberKeptOpen("detecting:${host.id}")
    var detectError by rememberKeptLive<String?>("not-detected:${host.id}") { null }
    val installing = rememberKept("installing:${host.id}") { mutableStateMapOf<String, Boolean>() }
    val failures = rememberKept("not-installed:${host.id}") { mutableStateMapOf<String, String>() }

    KettuCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        cornerRadius = 16.dp,
        padding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = KettuStrings.t("No agent yet"),
                style = KettuType.rowTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = colors.ink,
            )
            Text(
                text = KettuStrings.t("Install one to start. A program you installed in a terminal shows up after Re-detect."),
                style = KettuType.facts.copy(fontSize = 13.sp),
                color = colors.ink3,
            )
        }

        Spacer(modifier = Modifier.size(8.dp))

        statuses.forEachIndexed { idx, status ->
            if (idx > 0) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.lineSubtle,
                    modifier = Modifier.padding(start = 38.dp),
                )
            }
            val failure = failures[status.id]
                ?: status.task?.takeIf { it.state == "failed" }?.let { it.error ?: KettuStrings.t("Install failed") }
            val running = status.task?.state == "running" ||
                status.state == "installing" ||
                installing[status.id] == true
            val found = !running && failure == null && NewSessionAgentFormat.hasProgram(status)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                AgentMark(agentId = status.id, size = 22.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = status.harnessName ?: status.name,
                        style = KettuType.rowTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (found) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            KettuIconView(icon = KettuIcon.Check, size = 12.dp, tint = colors.success)
                            Text(
                                text = KettuStrings.t("Found on this computer"),
                                style = KettuType.tag.copy(fontSize = 12.5.sp),
                                color = colors.success,
                            )
                        }
                    } else {
                        val about = when (status.id) {
                            "claude-code" -> KettuStrings.t("From Anthropic. Sign in with a Claude plan or an API key.")
                            "codex" -> KettuStrings.t("From OpenAI. Sign in with ChatGPT or an API key.")
                            "opencode" -> KettuStrings.t("Open source. Bring any provider.")
                            else -> KettuStrings.t("A small, extensible terminal agent.")
                        }
                        Text(
                            text = failure ?: about,
                            style = KettuType.tag.copy(fontSize = 12.5.sp),
                            color = if (failure == null) colors.ink3 else colors.dangerStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (running) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DotMatrix(size = 11.dp, color = colors.fox, animated = true)
                        Text(
                            text = KettuStrings.t("Installing…"),
                            style = KettuType.facts,
                            color = colors.ink3,
                        )
                    }
                } else if (!found) {
                    KettuButton(
                        text = if (failure != null) KettuStrings.t("Retry") else KettuStrings.t("Install"),
                        style = KettuButtonStyle.Subtle,
                        compact = true,
                        onClick = {
                            if (NewSessionAgentFormat.installKind(status) != NewSessionAgentFormat.InstallKind.PACKAGE) {
                                onOpenAgentDetail(status.id)
                            } else {
                                failures.remove(status.id)
                                installing[status.id] = true
                                scope.launch {
                                    runCatching { host.client.installAgent(status.id) }
                                        .onSuccess { host.refreshAll() }
                                        .onFailure { err ->
                                            failures[status.id] = host.words(err) ?: KettuStrings.t("Install failed")
                                        }
                                    installing.remove(status.id)
                                }
                            }
                        },
                    )
                }
            }
        }

        if (!detectError.isNullOrBlank()) {
            Text(
                text = detectError!!,
                style = KettuType.tag,
                color = colors.dangerStrong,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !detecting) {
                        detecting = true
                        detectError = null
                        scope.launch {
                            runCatching {
                                host.client.reloadEnvironment()
                                host.client.detectedPrograms()
                                host.client.checkAgents()
                                host.refreshAll()
                            }.onFailure { err ->
                                detectError = host.words(err) ?: KettuStrings.t("Couldn't detect the agents")
                            }
                            detecting = false
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (detecting) {
                    DotMatrix(size = 11.dp, color = colors.control, animated = true)
                } else {
                    KettuIconView(icon = KettuIcon.Refresh, size = 14.dp, tint = colors.ink2)
                }
                Text(
                    text = KettuStrings.t("Re-detect"),
                    style = KettuType.buttonSmall,
                    color = colors.ink2,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenManageAgents)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                KettuIconView(icon = KettuIcon.Plus, size = 14.dp, tint = colors.control)
                Text(
                    text = KettuStrings.t("Add an agent…"),
                    style = KettuType.buttonSmall,
                    color = colors.control,
                )
            }
        }
    }
}
