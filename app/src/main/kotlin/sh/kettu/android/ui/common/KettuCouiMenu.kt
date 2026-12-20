package sh.kettu.android.ui.common

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.itos.coui.menu.CouiMenuAnchor
import com.itos.coui.menu.CouiMenuDefaults
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.toImageVector

/** Descriptor for an item inside [KettuCouiMoreMenu]. */
data class KettuCouiMenuItem(
    val id: String,
    val label: String,
    val icon: KettuIcon? = null,
    val iconTint: Color? = null,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val checked: Boolean? = null,
    val dividerBefore: Boolean = false,
    val children: List<KettuCouiMenuItem> = emptyList(),
    val onClick: () -> Unit = {},
)

private fun KettuCouiMenuItem.toCoui(
    lookup: MutableMap<String, () -> Unit>,
    defaultTint: Color,
): CouiMenuItem<String> {
    lookup[id] = onClick
    return CouiMenuItem(
        value = id,
        text = label,
        icon = icon?.toImageVector(),
        selected = selected,
        enabled = enabled,
        checked = checked,
        dividerBefore = dividerBefore,
        iconTint = iconTint ?: if (icon != null) defaultTint else null,
        children = children.map { it.toCoui(lookup, defaultTint) },
    )
}

/**
 * COUI-Kit backed "more menu" popup (`com.itos.coui.menu.Menu`) with Kawase backdrop blur
 * (via root `ProvideCouiMenuBackdrop`), spring open/close physics, spotlight glow, dividers,
 * submenus, scroll bar support, and lock-gate auto-dismissal.
 */
@Composable
fun KettuCouiMoreMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<KettuCouiMenuItem>,
    modifier: Modifier = Modifier,
    anchor: CouiMenuAnchor? = null,
    headerText: String? = null,
    headerTextAlign: TextAlign = TextAlign.Start,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    maxHeight: Dp = 360.dp,
    showSelectionCheckmark: Boolean = false,
    properties: PopupProperties = PopupProperties(focusable = true),
) {
    val locked = LocalAppLocked.current
    if (locked && expanded) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onDismissRequest() }
        return
    }
    if (items.isEmpty()) return
    val colors = Palette.colors
    val baseStyle = CouiMenuDefaults.style(dark = colors.isDark)
    val style = remember(baseStyle, colors.isDark) {
        val translucentSurface = if (colors.isDark) Color(0x9E26262A) else Color(0xBAFFFFFF)
        baseStyle.copy(colors = baseStyle.colors.copy(surface = translucentSurface))
    }
    val defaultIconTint = colors.ink2
    val (couiItems, actionMap) = remember(items, defaultIconTint) {
        val map = LinkedHashMap<String, () -> Unit>(items.size)
        val built = items.map { it.toCoui(map, defaultIconTint) }
        built to map
    }

    CouiMenu(
        modifier = modifier.heightIn(max = maxHeight),
        expanded = expanded && !locked,
        onDismissRequest = onDismissRequest,
        items = couiItems,
        onItemClick = { clicked ->
            val action = actionMap[clicked.value]
            onDismissRequest()
            action?.invoke()
        },
        showSelectionCheckmark = showSelectionCheckmark,
        style = style,
        offset = offset,
        properties = properties,
        anchor = anchor,
        headerText = headerText,
        headerTextAlign = headerTextAlign,
    )
}
