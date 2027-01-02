package sh.kettu.android.ui.overview

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.BarSpec
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.rememberKettuHaptics
import sh.kettu.android.ui.requests.rememberGlobalWaitingEntries
import sh.kettu.kit.model.OverviewSide
import sh.kettu.kit.model.countUnreadOpenAgentInboxMessages

/**
 * Thumb-reachable COUI liquid-glass floating accessory mounted above the COUI bottom NavigationBar
 * on the Overview/Inbox root tab:
 * - Normal mode: sliding `Overview | Inbox` segmented switch with waiting badge / unread blue dot.
 * - Edit mode (Overview): floating `Stop N` / `Archive M` batch toolbar.
 */
@Composable
internal fun OverviewBottomAccessory(
    app: AppModel,
    inline: Boolean = false,
    onRequestBatchStop: ((Int) -> Unit)? = null,
    onExecuteBatchArchive: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    LocalLanguageVersion.current
    val overviewState by app.overviewStore.state.collectAsState()
    val inboxState by app.agentInbox.state.collectAsState()
    val (waitingEntries, _) = rememberGlobalWaitingEntries(app)
    val density = LocalDensity.current

    val threads = remember(inboxState) { app.agentInbox.senderThreads(inboxState) }
    val inboxWaitingCount = remember(threads) {
        threads.count { it.hasWaitingHandOff }
    }
    val unreadCount = remember(threads) {
        threads.count { it.hasUnread }
    }

    DisposableEffect(Unit) {
        onDispose { app.overviewStore.setAccessoryHeightDp(0f) }
    }

    val capsuleHeight = if (inline) BarSpec.SmallBar else 50.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .onSizeChanged { size ->
                if (!inline) {
                    app.overviewStore.setAccessoryHeightDp(with(density) { size.height.toDp().value } + 8f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = overviewState.side == OverviewSide.OVERVIEW && overviewState.editing,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "overviewBottomAccessoryMode",
        ) { editing ->
            if (editing) {
                OverviewBatchAccessoryCapsule(
                    app = app,
                    selectedIds = overviewState.selectedIds,
                    busy = overviewState.batchBusy,
                    inline = inline,
                    height = capsuleHeight,
                    onRequestBatchStop = onRequestBatchStop,
                    onExecuteBatchArchive = onExecuteBatchArchive,
                )
            } else {
                OverviewSideSwitchCapsule(
                    side = overviewState.side,
                    waitingCount = inboxWaitingCount,
                    showUnreadDot = inboxWaitingCount == 0 && unreadCount > 0,
                    inline = inline,
                    height = capsuleHeight,
                    onSelect = { app.overviewStore.setSide(it) },
                )
            }
        }
    }
}

@Composable
private fun OverviewSideSwitchCapsule(
    side: OverviewSide,
    waitingCount: Int,
    showUnreadDot: Boolean,
    inline: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onSelect: (OverviewSide) -> Unit,
) {
    val colors = Palette.colors
    val haptics = rememberKettuHaptics()
    val cornerRadius = height / 2
    val innerPad = 4.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .kettuCouiGlassCapsule(
                shadowElevation = 10.dp,
                cornerRadius = cornerRadius,
            )
            .padding(innerPad),
    ) {
        val segmentWidth = maxWidth / 2f
        val thumbOffset by animateDpAsState(
            targetValue = if (side == OverviewSide.OVERVIEW) 0.dp else segmentWidth,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "overviewSwitchThumbOffset",
        )

        // Sliding COUI active thumb pill.
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(colors.selected),
        )

        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OverviewSegmentItem(
                title = KettuStrings.t("Overview"),
                selected = side == OverviewSide.OVERVIEW,
                badgeCount = 0,
                showUnreadDot = false,
                inline = inline,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = {
                    if (side != OverviewSide.OVERVIEW) {
                        haptics.segmentTick()
                        onSelect(OverviewSide.OVERVIEW)
                    }
                },
            )
            OverviewSegmentItem(
                title = KettuStrings.t("Inbox"),
                selected = side == OverviewSide.INBOX,
                badgeCount = waitingCount,
                showUnreadDot = showUnreadDot,
                inline = inline,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = {
                    if (side != OverviewSide.INBOX) {
                        haptics.segmentTick()
                        onSelect(OverviewSide.INBOX)
                    }
                },
            )
        }
    }
}

@Composable
private fun OverviewSegmentItem(
    title: String,
    selected: Boolean,
    badgeCount: Int,
    showUnreadDot: Boolean,
    inline: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = Palette.colors
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.ink else colors.ink2,
        label = "overviewSegTextColor",
    )
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = if (inline) 14.sp else 15.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .widthIn(min = 20.dp)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(colors.attDot)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        } else if (showUnreadDot) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.control),
            )
        }
    }
}

@Composable
private fun OverviewBatchAccessoryCapsule(
    app: AppModel,
    selectedIds: Set<String>,
    busy: Boolean,
    inline: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onRequestBatchStop: ((Int) -> Unit)?,
    onExecuteBatchArchive: (() -> Unit)?,
) {
    val colors = Palette.colors
    val scope = rememberCoroutineScope()
    val projected = rememberOverviewProjectedItems(app)
    val allItems = remember(projected) { projected.active + projected.idle }
    val picked = remember(allItems, selectedIds) { allItems.filter { it.id in selectedIds } }
    val stopTargets = remember(picked) { picked.filter { it.canStop } }
    val archiveTargets = remember(picked) { picked.filter { it.canArchive } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .kettuCouiGlassCapsule(shadowElevation = 10.dp, cornerRadius = height / 2)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val stopEnabled = stopTargets.isNotEmpty() && !busy
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .alpha(if (stopEnabled) 1f else 0.38f)
                .clip(CircleShape)
                .background(colors.dangerTint)
                .kettuCouiPressMotion()
                .clickable(enabled = stopEnabled) {
                    if (onRequestBatchStop != null) {
                        onRequestBatchStop(stopTargets.size)
                    } else {
                        scope.launch {
                            val res = app.overviewStore.executeBatchStop(stopTargets.mapNotNull { it.toBatchTarget() })
                            val msg = if (res.isAllSucceeded) {
                                KettuStrings.tf("Stopped %d", res.succeeded)
                            } else {
                                KettuStrings.tf("Stopped %d, %d failed", res.succeeded, res.failures.size)
                            }
                            app.showToast(msg)
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KettuIconView(KettuIcon.StopCircle, size = 16.dp, tint = colors.dangerStrong)
            Text(
                text = if (stopTargets.isNotEmpty()) KettuStrings.tf("Stop %d", stopTargets.size) else KettuStrings.t("Stop"),
                fontSize = if (inline) 13.5.sp else 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.dangerStrong,
                maxLines = 1,
            )
        }

        val archiveEnabled = archiveTargets.isNotEmpty() && !busy
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .alpha(if (archiveEnabled) 1f else 0.38f)
                .clip(CircleShape)
                .background(colors.selected)
                .kettuCouiPressMotion()
                .clickable(enabled = archiveEnabled) {
                    if (onExecuteBatchArchive != null) {
                        onExecuteBatchArchive()
                    } else {
                        scope.launch {
                            val res = app.overviewStore.executeBatchArchive(archiveTargets.mapNotNull { it.toBatchTarget() })
                            val msg = if (res.isAllSucceeded) {
                                KettuStrings.tf("Archived %d", res.succeeded)
                            } else {
                                KettuStrings.tf("Archived %d, %d failed", res.succeeded, res.failures.size)
                            }
                            app.showToast(msg)
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KettuIconView(KettuIcon.Archive, size = 16.dp, tint = colors.ink)
            Text(
                text = if (archiveTargets.isNotEmpty()) KettuStrings.tf("Archive %d", archiveTargets.size) else KettuStrings.t("Archive"),
                fontSize = if (inline) 13.5.sp else 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                maxLines = 1,
            )
        }
    }
}
