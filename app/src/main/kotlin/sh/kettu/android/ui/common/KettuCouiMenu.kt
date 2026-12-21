package sh.kettu.android.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.itos.coui.icon.Icon as CouiIcon
import com.itos.coui.menu.CouiMenuAnchor
import com.itos.coui.menu.CouiMenuDefaults
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.CouiMenuStyle
import com.itos.coui.menu.Menu as CouiMenu
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.Palette
import sh.kettu.android.theme.toImageVector

private val MenuItemHeight = 40.dp
private val MenuItemStateHorizontalInset = 8.dp
private val MenuItemStateVerticalInset = 1.5.dp
private val MenuItemContentHorizontalPadding = 12.dp
private val MenuItemContentVerticalPadding = 8.dp - MenuItemStateVerticalInset
private val MenuItemIconSize = 20.dp
private val MenuItemIconSpacing = 12.dp
private val MenuDividerThickness = 1.dp
private val MenuDividerHeight = (5.dp - MenuItemStateVerticalInset) * 2 + MenuDividerThickness
private val MenuDividerHorizontalInset = MenuItemStateHorizontalInset + MenuItemContentHorizontalPadding
private val MenuCheckmarkSize = 24.dp
private const val MenuDisabledContentAlpha = 0.38f

/** Descriptor for an item inside [KettuCouiMoreMenu]. */
data class KettuCouiMenuItem(
    val id: String,
    val label: String,
    val icon: KettuIcon? = null,
    val iconTint: Color? = null,
    /**
     * Optional custom leading slot (e.g. multi-color raster/emoji/vector project marks) sized to
     * COUI's native menu icon slot. Supported on flat menus (no submenus).
     */
    val leadingContent: (@Composable (size: Dp) -> Unit)? = null,
    val subtitle: String? = null,
    val labelColor: Color? = null,
    val labelStyle: TextStyle? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val isDestructive: Boolean = false,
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
    destructiveTint: Color,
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
        iconTint = iconTint ?: if (icon != null) {
            if (isDestructive) destructiveTint else defaultTint
        } else {
            null
        },
        children = children.map { it.toCoui(lookup, defaultTint, destructiveTint) },
    )
}

/**
 * COUI-Kit backed "more menu" popup (`com.itos.coui.menu.Menu`) with Kawase backdrop blur
 * (via root `ProvideCouiMenuBackdrop`), spring open/close physics, spotlight glow, dividers,
 * submenus, scroll bar support, and lock-gate auto-dismissal.
 *
 * When any item supplies [KettuCouiMenuItem.leadingContent], [KettuCouiMenuItem.subtitle],
 * [KettuCouiMenuItem.trailingContent], [KettuCouiMenuItem.labelStyle], [KettuCouiMenuItem.labelColor],
 * or an iconless destructive item, renders inside [DropdownMenu] (built on public COUI glass
 * primitives) with [CouiMenuDefaults.style] row spacing, typography, dividers, and selection
 * checkmark because `CouiMenuItem` only accepts a tinted `ImageVector` and `CouiMenuPopup` is
 * `internal` in `coui:17.0.1`.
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
        LaunchedEffect(Unit) { onDismissRequest() }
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
    val destructiveTint = colors.dangerStrong
    val needsCustomRow = remember(items) {
        items.any { item ->
            item.leadingContent != null ||
                item.subtitle != null ||
                item.trailingContent != null ||
                item.labelStyle != null ||
                item.labelColor != null ||
                (item.isDestructive && item.icon == null)
        }
    }

    if (needsCustomRow) {
        KettuCouiCustomMenu(
            expanded = expanded && !locked,
            onDismissRequest = onDismissRequest,
            items = items,
            style = style,
            defaultIconTint = defaultIconTint,
            destructiveTint = destructiveTint,
            subtitleColor = colors.ink3,
            modifier = modifier,
            headerText = headerText,
            headerTextAlign = headerTextAlign,
            offset = offset,
            maxHeight = maxHeight,
            showSelectionCheckmark = showSelectionCheckmark,
            properties = properties,
        )
        return
    }

    val (couiItems, actionMap) = remember(items, defaultIconTint, destructiveTint) {
        val map = LinkedHashMap<String, () -> Unit>(items.size)
        val built = items.map { it.toCoui(map, defaultIconTint, destructiveTint) }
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

@Composable
private fun KettuCouiCustomMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<KettuCouiMenuItem>,
    style: CouiMenuStyle,
    defaultIconTint: Color,
    destructiveTint: Color,
    subtitleColor: Color,
    modifier: Modifier,
    headerText: String?,
    headerTextAlign: TextAlign,
    offset: DpOffset,
    maxHeight: Dp,
    showSelectionCheckmark: Boolean,
    properties: PopupProperties,
) {
    val dividerColor = style.colors.outlineVariant.copy(
        alpha = style.colors.outlineVariant.alpha * 0.6f,
    )
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.heightIn(max = maxHeight),
        offset = offset,
        properties = properties,
    ) {
        if (!headerText.isNullOrBlank()) {
            Text(
                text = headerText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                color = subtitleColor,
                textAlign = headerTextAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = style.itemTextStyle.copy(fontSize = 12.sp),
            )
        }
        items.forEachIndexed { index, item ->
            if (item.dividerBefore && index > 0) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MenuDividerHeight)
                        .drawBehind {
                            val insetPx = MenuDividerHorizontalInset.toPx()
                            val centerY = size.height / 2f
                            drawLine(
                                color = dividerColor,
                                start = Offset(insetPx, centerY),
                                end = Offset(size.width - insetPx, centerY),
                                strokeWidth = MenuDividerThickness.toPx(),
                            )
                        },
                )
            }
            val contentAlpha = if (item.enabled) 1f else MenuDisabledContentAlpha
            val highlightSelected = item.selected && !showSelectionCheckmark
            val labelColor = when {
                !item.enabled -> (item.labelColor ?: style.colors.onSurface).copy(alpha = contentAlpha)
                item.labelColor != null -> item.labelColor
                item.isDestructive -> destructiveTint
                highlightSelected -> style.colors.primary
                else -> style.colors.onSurface
            }
            val resolvedIconTint = item.iconTint ?: if (item.isDestructive) destructiveTint else defaultIconTint
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MenuItemHeight)
                    .padding(
                        horizontal = MenuItemStateHorizontalInset,
                        vertical = MenuItemStateVerticalInset,
                    )
                    .clip(style.itemShape)
                    .clickable(
                        enabled = item.enabled,
                        onClick = {
                            onDismissRequest()
                            item.onClick()
                        },
                    )
                    .padding(
                        horizontal = MenuItemContentHorizontalPadding,
                        vertical = MenuItemContentVerticalPadding,
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.leadingContent != null || item.icon != null) {
                        Box(
                            modifier = Modifier
                                .size(MenuItemIconSize)
                                .then(
                                    if (item.enabled) Modifier
                                    else Modifier.graphicsLayer { alpha = contentAlpha },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.leadingContent != null) {
                                item.leadingContent.invoke(MenuItemIconSize)
                            } else if (item.icon != null) {
                                KettuIconView(
                                    icon = item.icon,
                                    size = MenuItemIconSize,
                                    tint = resolvedIconTint,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(MenuItemIconSpacing))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = item.labelStyle ?: style.itemTextStyle,
                        )
                        if (!item.subtitle.isNullOrBlank()) {
                            Text(
                                text = item.subtitle,
                                color = if (item.enabled) subtitleColor else subtitleColor.copy(alpha = contentAlpha),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = style.itemTextStyle.copy(fontSize = 12.sp),
                            )
                        }
                    }
                    if (item.trailingContent != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        item.trailingContent.invoke()
                    }
                    if (showSelectionCheckmark && item.selected) {
                        Spacer(modifier = Modifier.width(MenuItemIconSpacing))
                        if (item.enabled) {
                            CouiIcon(
                                painter = painterResource(com.itos.coui.R.drawable.coui_menu_selection_checkmark),
                                contentDescription = null,
                                modifier = Modifier.size(MenuCheckmarkSize),
                                tint = style.colors.onSurface,
                            )
                        } else {
                            Spacer(modifier = Modifier.size(MenuCheckmarkSize))
                        }
                    }
                }
            }
        }
    }
}
