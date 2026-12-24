package sh.kettu.android.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonColors
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.home.listText

/** One [Primary] per screen; [Secondary] is white with a hairline; [Danger] stops or deletes. */
enum class ActionKind { Primary, Secondary, Danger, Quiet, Ghost }

enum class ActionSize(
    internal val height: Dp,
    internal val radius: Dp,
    internal val side: Dp,
    internal val gap: Dp,
    internal val text: Float,
    internal val weight: FontWeight,
) {
    Small(30.dp, 9.dp, 11.dp, 5.dp, 13.5f, FontWeight.Medium),
    Regular(36.dp, 11.dp, 14.dp, 6.dp, 15f, FontWeight.Medium),
    Large(48.dp, 15.dp, 18.dp, 6.dp, 16f, FontWeight.SemiBold),
}

/**
 * The app's button backed by COUI-Kit's [CouiButton]. [fill] stretches it to the width offered.
 */
@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ActionKind = ActionKind.Secondary,
    size: ActionSize = ActionSize.Regular,
    icon: KettuIcon? = null,
    fill: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = Palette.colors
    val shape = CouiButtonDefaults.shape
    val couiStyle = when (kind) {
        ActionKind.Primary -> CouiButtonStyle.Primary
        ActionKind.Secondary, ActionKind.Danger, ActionKind.Quiet -> CouiButtonStyle.Secondary
        ActionKind.Ghost -> CouiButtonStyle.Transparent
    }
    val surface = when (kind) {
        ActionKind.Primary -> colors.primaryBg
        ActionKind.Secondary -> colors.card
        ActionKind.Danger -> colors.dangerTint
        ActionKind.Quiet -> colors.subtle
        ActionKind.Ghost -> Color.Transparent
    }
    val ink = when (kind) {
        ActionKind.Primary -> colors.primaryInk
        ActionKind.Secondary, ActionKind.Quiet -> colors.ink
        ActionKind.Danger -> colors.danger
        ActionKind.Ghost -> colors.ink2
    }
    val disabledSurface = surface.copy(alpha = surface.alpha * 0.45f)
    val disabledInk = ink.copy(alpha = 0.45f)
    val resolvedInk = if (enabled) ink else disabledInk
    val couiColors = CouiButtonColors(
        surface = surface,
        content = ink,
        disabledSurface = disabledSurface,
        disabledContent = disabledInk,
    )
    val borderModifier = when (kind) {
        ActionKind.Danger -> Modifier.border(
            BorderStroke(0.5.dp, colors.dangerBorder.copy(alpha = if (enabled) colors.dangerBorder.alpha else colors.dangerBorder.alpha * 0.45f)),
            shape,
        )
        ActionKind.Secondary -> Modifier.border(
            BorderStroke(0.5.dp, colors.line.copy(alpha = if (enabled) colors.line.alpha else colors.line.alpha * 0.45f)),
            shape,
        )
        else -> Modifier
    }

    CouiButton(
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = size.height)
            .then(borderModifier),
        onClick = onClick,
        enabled = enabled,
        dark = colors.isDark,
        style = couiStyle,
        colors = couiColors,
        contentPadding = PaddingValues(horizontal = if (fill) 6.dp else size.side, vertical = 0.dp),
    ) {
        if (icon != null) {
            KettuIconView(icon, size = (size.text + 1).dp, tint = resolvedInk)
            Spacer(Modifier.width(size.gap))
        }
        Text(text, style = listText(size.text, size.weight), color = resolvedInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
