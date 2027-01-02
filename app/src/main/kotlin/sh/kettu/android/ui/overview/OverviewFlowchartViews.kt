package sh.kettu.android.ui.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.Palette
import sh.kettu.kit.model.OverviewFlowSummaryLayout
import sh.kettu.kit.model.StepState
import sh.kettu.kit.model.TaskStepSummary
import sh.kettu.kit.model.TaskSummary

/**
 * Interactive horizontal workflow flowchart rendered directly from [TaskSummary] (aligned with
 * iOS `OverviewFlowViews.swift` / PR #1187):
 * - Compact mode (24dp pills) inside `All` rows
 * - Expanded mode (44dp cards with agent mark, round badge, skip/send-back arcs & labels) under `Workflows`
 */
@Composable
internal fun OverviewHorizontalFlowchart(
    task: TaskSummary,
    expanded: Boolean,
    onStepClick: (TaskStepSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val mode = if (expanded) OverviewFlowSummaryLayout.Mode.EXPANDED else OverviewFlowSummaryLayout.Mode.COMPACT
    val waitingLabel = KettuStrings.t("Review")
    val layout = remember(task, mode, waitingLabel) {
        OverviewFlowSummaryLayout.of(
            task = task,
            mode = mode,
            waitingLabel = waitingLabel,
        )
    }
    if (layout.nodes.isEmpty()) return

    val scrollState = rememberScrollState()
    val edgeIdleColor = colors.line
    val edgeWentColor = colors.control.copy(alpha = 0.72f)
    val edgeBackColor = colors.att.copy(alpha = 0.78f)

    Box(
        modifier = modifier
            .horizontalScroll(scrollState)
            .padding(vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(layout.width.dp)
                .height(layout.height.dp),
        ) {
            // 1. Forward, branch, skip-bridge, and send-back dashed edges.
            if (layout.edges.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .width(layout.width.dp)
                        .height(layout.height.dp),
                ) {
                    val strokePx = 1.4.dp.toPx()
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
                    for (edge in layout.edges) {
                        if (edge.points.size < 2) continue
                        val path = Path().apply {
                            val first = edge.points.first()
                            moveTo(first.x.dp.toPx(), first.y.dp.toPx())
                            for (i in 1 until edge.points.size) {
                                val pt = edge.points[i]
                                lineTo(pt.x.dp.toPx(), pt.y.dp.toPx())
                            }
                        }
                        val strokeColor = when {
                            edge.back -> if (edge.went) edgeBackColor else edgeIdleColor
                            edge.went -> edgeWentColor
                            else -> edgeIdleColor
                        }
                        drawPath(
                            path = path,
                            color = strokeColor,
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = if (edge.back) dashEffect else null,
                            ),
                        )
                        // Small terminal dot at edge end.
                        val last = edge.points.last()
                        drawCircle(
                            color = strokeColor,
                            radius = 2.dp.toPx(),
                            center = Offset(last.x.dp.toPx(), last.y.dp.toPx()),
                        )
                    }
                }
            }

            // 2. Edge labels (shown in expanded Workflows mode for skip & send-back arcs).
            for (edge in layout.edges) {
                val label = edge.label ?: continue
                val center = edge.labelCenter ?: continue
                Box(
                    modifier = Modifier
                        .offset(
                            x = (center.x - 36f).coerceAtLeast(0f).dp,
                            y = (center.y - 8f).coerceAtLeast(0f).dp,
                        )
                        .clip(CircleShape)
                        .background(colors.card)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = label,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (edge.back && edge.went) colors.att else colors.ink3,
                        maxLines = 1,
                    )
                }
            }

            // 3. Step nodes.
            for (node in layout.nodes) {
                FlowStepNodeChip(
                    node = node,
                    expanded = expanded,
                    onClick = { onStepClick(node.step) },
                    modifier = Modifier
                        .offset(x = node.x.dp, y = node.y.dp)
                        .width(node.width.dp)
                        .height(node.height.dp),
                )
            }
        }
    }
}

@Composable
private fun FlowStepNodeChip(
    node: OverviewFlowSummaryLayout.Node,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Palette.colors
    val step = node.step
    val isSkipped = step.skipped
    val bg: Color
    val borderColor: Color
    val textColor: Color
    when {
        isSkipped -> {
            bg = colors.selected.copy(alpha = 0.45f)
            borderColor = colors.lineSubtle
            textColor = colors.ink3
        }
        step.state == StepState.NEEDS_YOU -> {
            bg = colors.att.copy(alpha = 0.14f)
            borderColor = colors.att
            textColor = colors.att
        }
        step.state == StepState.RUNNING -> {
            bg = colors.control.copy(alpha = 0.14f)
            borderColor = colors.control
            textColor = colors.ink
        }
        step.state == StepState.ERROR -> {
            bg = colors.dangerTint
            borderColor = colors.dangerStrong
            textColor = colors.dangerStrong
        }
        step.state == StepState.DONE -> {
            bg = colors.selected
            borderColor = colors.lineSubtle
            textColor = colors.ink
        }
        else -> {
            bg = colors.app
            borderColor = colors.lineSubtle
            textColor = colors.ink3
        }
    }

    val shape = RoundedCornerShape(if (expanded) 11.dp else 12.dp)
    Box(
        modifier = modifier
            .alpha(if (isSkipped) 0.55f else 1f)
            .clip(shape)
            .background(bg, shape)
            .border(if (step.state == StepState.RUNNING || step.state == StepState.NEEDS_YOU) 1.dp else 0.5.dp, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (expanded) 9.dp else 7.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (expanded) {
            Column(verticalArrangement = Arrangement.Center) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StepStateSmallGlyph(step.state)
                    Text(
                        text = step.shownName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor,
                        textDecoration = if (isSkipped) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (step.rounds > 1) {
                        Text(
                            text = "R${step.rounds}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink3,
                            maxLines = 1,
                        )
                    }
                }
                val secondText = when {
                    isSkipped -> KettuStrings.t("Skipped")
                    step.state == StepState.NEEDS_YOU -> KettuStrings.t("Needs review")
                    step.state == StepState.RUNNING -> KettuStrings.t("Running")
                    step.state == StepState.ERROR -> KettuStrings.t("Stuck")
                    step.state == StepState.DONE -> KettuStrings.t("Done")
                    else -> null
                }
                if (secondText != null) {
                    Spacer(Modifier.height(1.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!step.agentId.isNullOrBlank() && step.state != StepState.NOT_REACHED) {
                            AgentMark(agentId = step.agentId!!, size = 11.dp)
                        }
                        Text(
                            text = secondText,
                            fontSize = 10.5.sp,
                            color = if (step.state == StepState.NEEDS_YOU) colors.att else colors.ink3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StepStateSmallGlyph(step.state)
                if (!node.compactDot) {
                    Text(
                        text = step.shownName,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor,
                        textDecoration = if (isSkipped) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepStateSmallGlyph(state: StepState) {
    val colors = Palette.colors
    when (state) {
        StepState.DONE -> KettuIconView(KettuIcon.Check, size = 11.dp, tint = colors.control)
        StepState.RUNNING -> CircularProgressIndicator(
            modifier = Modifier.size(11.dp),
            strokeWidth = 1.6.dp,
            color = colors.control,
        )
        StepState.ERROR -> KettuIconView(KettuIcon.AlertCircle, size = 11.dp, tint = colors.dangerStrong)
        StepState.NEEDS_YOU -> Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(colors.attDot),
        )
        else -> Unit
    }
}
