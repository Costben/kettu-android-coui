package sh.kettu.android.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import sh.kettu.android.app.ListedModel
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.Palette
import sh.kettu.kit.model.ModelOrigin
import sh.kettu.kit.model.modelWords
import kotlin.math.ceil

/** A model in a menu of them: its name, and where it comes from under that. */
@Composable
internal fun ModelMenuText(model: ListedModel, modifier: Modifier = Modifier) {
    val colors = Palette.colors
    Column(modifier = modifier) {
        Text(text = model.name, style = KettuType.facts, color = colors.ink)
        if (model.line.isNotBlank()) {
            Text(
                text = model.line,
                style = KettuType.tag,
                color = colors.ink3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Measures the single-line natural width of [text] in pixels without querying child layout intrinsics. */
internal fun TextMeasurer.measureSingleLineWidth(text: String, style: TextStyle): Int {
    if (text.isEmpty()) return 0
    return measure(text = text, style = style, maxLines = 1, softWrap = false).size.width
}

/** Measures the single-line natural width of [text] in pixels without querying child layout intrinsics. */
internal fun TextMeasurer.measureSingleLineWidth(text: AnnotatedString, style: TextStyle): Int {
    if (text.isEmpty()) return 0
    return measure(text = text, style = style, maxLines = 1, softWrap = false).size.width
}

/** Measures the natural single-line width of a badge-free [ModelWithOrigin] without layout intrinsic queries. */
internal fun measureModelWithOriginNaturalWidth(
    textMeasurer: TextMeasurer,
    origin: ModelOrigin?,
    name: String,
    nameStyle: TextStyle,
    quietStyle: TextStyle,
    effort: String?,
    gapPx: Int,
): Int {
    val source = origin?.source.orEmpty()
    val upstream = origin?.upstream.orEmpty()
    val effortText = effort.orEmpty()
    val tailText = if (source.isNotEmpty() && upstream.isNotEmpty()) " \u00B7 $upstream" else ""
    val nameWidth = textMeasurer.measureSingleLineWidth(name, nameStyle)
    val whole = nameWidth + if (effortText.isEmpty()) 0 else textMeasurer.measureSingleLineWidth(effortText, quietStyle) + gapPx
    val nearest = upstream.ifEmpty { source }
    val originWidth = if (source.isEmpty()) {
        textMeasurer.measureSingleLineWidth(nearest, quietStyle)
    } else {
        textMeasurer.measureSingleLineWidth(source, quietStyle) + textMeasurer.measureSingleLineWidth(tailText, quietStyle)
    }
    return whole + if (nearest.isEmpty()) 0 else originWidth + gapPx
}

/**
 * A model in one line: its origin muted before its name, then its [badge] and effort. When room is short the
 * source is cut first and then left out, next the effort shortens (when [shortEffort] is shorter) and then
 * drops, then the upstream is cut and left out, and the name is cut last. Without an upstream the source
 * stands in for it. A screen reader always reads the full origin, model name, and effort.
 */
@Composable
internal fun ModelWithOrigin(
    origin: ModelOrigin?,
    name: String,
    nameStyle: TextStyle,
    quietStyle: TextStyle,
    quietColor: Color,
    modifier: Modifier = Modifier,
    nameColor: Color = Palette.colors.ink,
    effort: String? = null,
    shortEffort: String? = null,
    badge: @Composable () -> Unit = {},
) {
    val source = origin?.source.orEmpty()
    val upstream = origin?.upstream.orEmpty()
    val effortTextValue = effort.orEmpty()
    val compactEffort = shortEffort?.takeIf { it.isNotBlank() && it != effort }.orEmpty()
    val tailTextValue = if (source.isNotEmpty() && upstream.isNotEmpty()) " \u00B7 $upstream" else ""
    val quiet: @Composable (String) -> Unit = { if (it.isNotEmpty()) CutText(it, quietStyle, quietColor) }
    val spoken = listOfNotNull(modelWords(origin?.text, name), effort).joinToString(" ")
    val baseTextStyle = LocalTextStyle.current
    val resolvedNameStyle = remember(baseTextStyle, nameStyle) { baseTextStyle.merge(nameStyle) }
    val resolvedQuietStyle = remember(baseTextStyle, quietStyle) { baseTextStyle.merge(quietStyle) }
    val textMeasurer = rememberTextMeasurer()
    // Pre-measure text slots with TextMeasurer instead of querying child maxIntrinsicWidth() inside
    // MeasureScope.measure(): in Compose 1.13 onIntrinsicsQueried() calls invalidateIntrinsicsParent()
    // and can trap ancestor Layouts in an infinite remeasure loop when width shrinks.
    val measurePolicy = remember(
        textMeasurer,
        name,
        effortTextValue,
        compactEffort,
        source,
        tailTextValue,
        upstream,
        resolvedNameStyle,
        resolvedQuietStyle,
    ) {
        val nameWidth = textMeasurer.measureSingleLineWidth(name, resolvedNameStyle)
        val effortWidth = textMeasurer.measureSingleLineWidth(effortTextValue, resolvedQuietStyle)
        val shortEffortWidth = textMeasurer.measureSingleLineWidth(compactEffort, resolvedQuietStyle)
        val sourceWidth = textMeasurer.measureSingleLineWidth(source, resolvedQuietStyle)
        val tailWidth = textMeasurer.measureSingleLineWidth(tailTextValue, resolvedQuietStyle)
        val upstreamWidth = textMeasurer.measureSingleLineWidth(upstream, resolvedQuietStyle)
        object : MultiContentMeasurePolicy {
            private fun List<IntrinsicMeasurable>.maxW(height: Int = Constraints.Infinity): Int =
                firstOrNull()?.maxIntrinsicWidth(height) ?: 0

            private fun List<IntrinsicMeasurable>.minW(height: Int = Constraints.Infinity): Int =
                firstOrNull()?.minIntrinsicWidth(height) ?: 0

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<List<IntrinsicMeasurable>>,
                height: Int,
            ): Int {
                val gap = 5.dp.roundToPx()
                val badgeRow = measurables[1]
                val effortText = measurables[2]
                val sourceText = measurables[4]
                val upstreamText = measurables[6]
                val badgeWidth = badgeRow.maxW(height)
                val alone = nameWidth + if (badgeRow.isEmpty()) 0 else badgeWidth + gap
                val whole = alone + if (effortText.isEmpty()) 0 else effortWidth + gap
                val nearest = upstreamText.ifEmpty { sourceText }
                val nearestWidth = if (upstreamText.isEmpty()) sourceWidth else upstreamWidth
                val originWidth = if (sourceText.isEmpty()) nearestWidth else sourceWidth + tailWidth
                return whole + if (nearest.isEmpty()) 0 else originWidth + gap
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<List<IntrinsicMeasurable>>,
                height: Int,
            ): Int {
                val gap = 5.dp.roundToPx()
                val badgeRow = measurables[1]
                val badgeWidth = badgeRow.minW(height)
                return nameWidth + if (badgeRow.isEmpty()) 0 else badgeWidth + gap
            }

            override fun IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<List<IntrinsicMeasurable>>,
                width: Int,
            ): Int = measurables.maxOfOrNull { slot -> slot.firstOrNull()?.minIntrinsicHeight(width) ?: 0 } ?: 0

            override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<List<IntrinsicMeasurable>>,
                width: Int,
            ): Int = measurables.maxOfOrNull { slot -> slot.firstOrNull()?.maxIntrinsicHeight(width) ?: 0 } ?: 0

            override fun MeasureScope.measure(
                measurables: List<List<Measurable>>,
                constraints: Constraints,
            ): MeasureResult {
                val gap = 5.dp.roundToPx()
                // Three or four letters.
                val least = (quietStyle.fontSize * 2.4f).roundToPx()
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                fun List<Measurable>.cutTo(width: Int) = firstOrNull()?.measure(loose.copy(maxWidth = width.coerceAtLeast(0)))
                val nameText = measurables[0]
                val badgeRow = measurables[1]
                val effortText = measurables[2]
                val shortEffortText = measurables[3]
                val sourceText = measurables[4]
                val tailText = measurables[5]
                val upstreamText = measurables[6]

                val badgeAt = badgeRow.firstOrNull()?.measure(loose)
                val alone = nameWidth + (badgeAt?.let { it.width + gap } ?: 0)
                val fullEffortCost = if (effortText.isEmpty()) 0 else effortWidth + gap
                val shortEffortCost = if (shortEffortText.isEmpty()) fullEffortCost else shortEffortWidth + gap
                val hasShortEffort = shortEffortText.isNotEmpty() && shortEffortCost < fullEffortCost
                val whole = alone + fullEffortCost
                val wholeShort = alone + shortEffortCost
                val nearest = upstreamText.ifEmpty { sourceText }
                val nearestWidth = if (upstreamText.isEmpty()) sourceWidth else upstreamWidth
                val cutSource = minOf(least, sourceWidth)
                val originWidth = if (sourceText.isEmpty()) nearestWidth else sourceWidth + tailWidth
                // No more than all of it takes, for a parent that asks without a limit.
                val room = minOf(loose.maxWidth, whole + if (nearest.isEmpty()) 0 else originWidth + gap)
                val besideWhole = room - whole - gap
                val besideWholeShort = room - wholeShort - gap
                val besideAlone = room - alone - gap

                // 0 = omit effort, 1 = short effort, 2 = full effort.
                val lead: List<Placeable>
                val effortTier: Int
                when {
                    nearest.isEmpty() -> {
                        lead = emptyList()
                        effortTier = when {
                            whole <= room -> 2
                            hasShortEffort && wholeShort <= room -> 1
                            else -> 0
                        }
                    }
                    sourceText.isNotEmpty() && cutSource + tailWidth <= besideWhole -> {
                        lead = listOfNotNull(sourceText.cutTo(besideWhole - tailWidth), tailText.cutTo(tailWidth))
                        effortTier = 2
                    }
                    upstreamText.isNotEmpty() && upstreamWidth <= besideWhole -> {
                        lead = listOfNotNull(upstreamText.cutTo(besideWhole))
                        effortTier = 2
                    }
                    hasShortEffort && sourceText.isNotEmpty() && cutSource + tailWidth <= besideWholeShort -> {
                        lead = listOfNotNull(sourceText.cutTo(besideWholeShort - tailWidth), tailText.cutTo(tailWidth))
                        effortTier = 1
                    }
                    hasShortEffort && upstreamText.isNotEmpty() && upstreamWidth <= besideWholeShort -> {
                        lead = listOfNotNull(upstreamText.cutTo(besideWholeShort))
                        effortTier = 1
                    }
                    hasShortEffort && minOf(least, nearestWidth) <= besideWholeShort -> {
                        lead = listOfNotNull(nearest.cutTo(besideWholeShort))
                        effortTier = 1
                    }
                    minOf(least, nearestWidth) <= besideAlone -> {
                        lead = listOfNotNull(nearest.cutTo(besideAlone))
                        effortTier = 0
                    }
                    whole <= room -> {
                        lead = emptyList()
                        effortTier = 2
                    }
                    hasShortEffort && wholeShort <= room -> {
                        lead = emptyList()
                        effortTier = 1
                    }
                    else -> {
                        lead = emptyList()
                        effortTier = 0
                    }
                }
                val effortAt = when (effortTier) {
                    2 -> effortText.cutTo(room)
                    1 -> shortEffortText.cutTo(room)
                    else -> null
                }
                val leadWidth = lead.sumOf { it.width }
                val start = if (lead.isEmpty()) 0 else leadWidth + gap
                val after = listOfNotNull(badgeAt, effortAt)
                val model = nameText.cutTo(room - start - after.sumOf { it.width + gap })
                val placed = lead + listOfNotNull(model) + after
                val height = constraints.constrainHeight(placed.maxOf { it.height })
                return layout(constraints.constrainWidth(start + (model?.width ?: 0) + after.sumOf { it.width + gap }), height) {
                    var x = 0
                    fun place(one: Placeable) {
                        one.placeRelative(x, (height - one.height) / 2)
                        x += one.width
                    }
                    lead.forEach(::place)
                    x = start
                    model?.let(::place)
                    for (one in after) {
                        x += gap
                        place(one)
                    }
                }
            }
        }
    }
    Layout(
        contents = listOf(
            { CutText(name, nameStyle, nameColor) },
            badge,
            { quiet(effortTextValue) },
            { quiet(compactEffort) },
            { quiet(source) },
            { quiet(tailTextValue) },
            { quiet(upstream) },
        ),
        modifier = modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
        measurePolicy = measurePolicy,
    )
}

/** One line of text that ends with its letters where it is cut, instead of filling the room it was given. */
@Composable
private fun CutText(text: String, style: TextStyle, color: Color) {
    val measured = remember { arrayOfNulls<TextLayoutResult>(1) }
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { measured[0] = it },
        modifier = Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val end = measured[0]?.takeIf { it.hasVisualOverflow && placeable.width == constraints.maxWidth }
                ?.let { ceil(it.getLineRight(0)).toInt() } ?: placeable.width
            layout(end.coerceIn(0, placeable.width), placeable.height) { placeable.placeRelative(0, 0) }
        },
    )
}
