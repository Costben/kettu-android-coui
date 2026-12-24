package sh.kettu.android.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.tabular
import sh.kettu.kit.model.PlanLimitDisplayMode
import sh.kettu.kit.model.PlanLimitLevel
import sh.kettu.kit.model.PoolReading
import sh.kettu.kit.model.WidgetWindowSelection

@Composable
internal fun QuotaPoolRows(
    pools: List<PoolReading>,
    modifier: Modifier = Modifier,
    mode: PlanLimitDisplayMode = PlanLimitDisplayMode.USED,
    compact: Boolean = false,
    showLeftSuffix: Boolean = true,
) {
    val colors = Palette.colors
    val ringSize = if (compact) 13.dp else 15.dp
    val spacing = if (compact) 4.dp else 5.dp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        pools.forEach { (name, window) ->
            val rawLabel = name?.takeIf { it.isNotBlank() } ?: window.limit.label.ifBlank { window.limit.window }
            val displayLabel = if (compact) WidgetWindowSelection.compactScope(rawLabel) else rawLabel
            val valueColor = when {
                window.reached || window.level == PlanLimitLevel.BAD -> colors.planBadText
                window.level == PlanLimitLevel.WARN -> colors.planWarnText
                else -> colors.ink
            }
            val valueText = if (mode.showsRemaining && showLeftSuffix) {
                KettuStrings.tf("%lld%% left", window.shownPercent(mode).toLong())
            } else {
                window.formattedPercent(mode)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                ConcentricLimitRings(
                    ratios = listOf(window.shownShare(PlanLimitDisplayMode.USED).toFloat()),
                    size = ringSize,
                    strokeWidth = 2.dp,
                    showRemaining = mode.showsRemaining,
                )
                Text(
                    text = displayLabel,
                    modifier = Modifier.weight(1f),
                    style = KettuType.tag,
                    color = colors.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = valueText,
                    style = KettuType.tag.copy(
                        fontWeight = if (window.reached) FontWeight.SemiBold else FontWeight.Medium,
                    ).tabular,
                    color = valueColor,
                    maxLines = 1,
                )
            }
        }
    }
}
