package shiroikuma.moji.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import shiroikuma.moji.Moji
import shiroikuma.moji.Store
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkSize
import shiroikuma.moji.sk.SkUi

/**
 * A run of characters the grid shows under one heading: either [count] characters in code point
 * order from the ordinal [first], or the ordinals of [list] in its own order. A section without a
 * [title] has no heading.
 */
class GridSection(val title: String?, val note: String?, val first: Int, val count: Int, val list: IntArray? = null, private val byCodePoint: ((Int) -> Int)? = null) {
    constructor(title: String?, note: String?, list: IntArray) : this(title, note, 0, list.size, list)

    /** A section of every code point from [firstCodePoint] on, assigned or not; [ordinalOf] tells which is which. */
    constructor(title: String?, note: String?, firstCodePoint: Int, count: Int, ordinalOf: (Int) -> Int) : this(title, note, firstCodePoint, count, null, ordinalOf)

    val codePoints: Boolean get() = byCodePoint != null

    /** The ordinal of the cell [i] — or, for a code point nothing is assigned to, [unassigned] of it, which is negative. */
    fun ordinal(i: Int): Int = list?.get(i) ?: byCodePoint?.let { of -> of(first + i).let { o -> if (o >= 0) o else unassigned(first + i) } } ?: (first + i)

    companion object {
        fun unassigned(codePoint: Int): Int = -codePoint - 1
        /** The code point of a cell's value, whichever kind it is. */
        fun codePoint(ucd: Ucd, cell: Int): Int = if (cell >= 0) ucd.codePoint(cell) else -cell - 1
    }
}

/** Where every row of the grid lies, for a number of columns: a heading is a row, and so is every line of cells. */
class GridRows(val sections: List<GridSection>, val columns: Int) {
    private val before = IntArray(sections.size + 1)

    init {
        for (i in sections.indices) {
            val s = sections[i]
            before[i + 1] = before[i] + (if (s.title != null) 1 else 0) + (s.count + columns - 1) / columns
        }
    }

    val count: Int get() = before[sections.size]

    fun sectionOf(row: Int): Int {
        var low = 0
        var high = sections.size - 1
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (before[mid] <= row) low = mid else high = mid - 1
        }
        return low
    }

    /** The first item of [row] within its section; -1 for the heading. */
    fun firstItem(row: Int, section: Int = sectionOf(row)): Int {
        val line = row - before[section] - if (sections[section].title != null) 1 else 0
        return if (line < 0) -1 else line * columns
    }

    fun rowOf(section: Int, item: Int): Int = before[section] + (if (sections[section].title != null) 1 else 0) + maxOf(item, 0) / columns

    fun headingRow(section: Int): Int = before[section]

    /** The section and the place in it of the character [ordinal]; null when the grid does not show it. */
    fun find(ordinal: Int, codePoint: Int): Pair<Int, Int>? {
        for (i in sections.indices) {
            val s = sections[i]
            if (s.codePoints) { if (codePoint >= s.first && codePoint < s.first + s.count) return i to codePoint - s.first }
            else if (s.list == null) { if (ordinal >= s.first && ordinal < s.first + s.count) return i to ordinal - s.first }
            else { val at = s.list.indexOf(ordinal); if (at >= 0) return i to at }
        }
        return null
    }
}

/** What the grid is told from outside: to bring a character or a section into view. */
class GridJump(val ordinal: Int = -1, val section: Int = -1)

private const val NO_CELL = Int.MIN_VALUE

private class Anchor(val section: Int, val item: Int, val offset: Int)
private class Held { var top: Anchor? = null; var pinch: Anchor? = null; var columns = 0; var pinchShare = 0f; var pinchY = 0f }

/**
 * The grid of characters. Two fingers change the size of the cells; the number of columns follows
 * from it and the width, so the characters flow anew, and the character under the fingers stays
 * where it is. A handle at the right edge runs through all of it, saying which section it is at.
 */
@Composable
fun GlyphGrid(
    ucd: Ucd,
    sections: List<GridSection>,
    state: LazyListState,
    modifier: Modifier = Modifier,
    selected: Int = -1,
    jump: GridJump? = null,
    names: Boolean = false,
    onTop: (section: Int, ordinal: Int) -> Unit = { _, _ -> },
    onLongPress: (ordinal: Int, at: IntOffset) -> Unit = { _, _ -> },
    onTap: (ordinal: Int) -> Unit,
) {
    val context = LocalContext.current
    Glyphs.prepare(context, ucd)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val ink = GlyphInk(SkUi.color(SkRole.GLYPH).toArgb(), SkUi.color(SkRole.GLYPH_FALLBACK).toArgb(), SkUi.color(SkRole.GLYPH_CODE).toArgb())
    val line = SkUi.color(SkRole.GLYPH_CELL)
    val lineWidth = with(density) { SkUi.dp(SkSize.GLYPH_CELL_LINE).toPx() }
    val chosen = SkUi.color(SkRole.SELECTED_GROUND)
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f

    BoxWithConstraints(modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val columns = if (names) 1 else maxOf(1, (maxWidth.value / Store.cellDp).toInt())
        // A cell is as large as the fingers made it, to the pixel: the size follows them smoothly, the
        // columns change when one more fits or one fits no longer, and what is left over is the margin.
        val cell = if (names) widthPx else minOf(with(density) { Store.cellDp.dp.toPx() }, widthPx)
        val margin = (widthPx - columns * cell) / 2
        // The code point under a character is shown while it can be read.
        val codes = !names && Store.showCodes && cell >= with(density) { 40.dp.toPx() }
        val codeSize = (cell * 0.17f).coerceIn(with(density) { 8.sp.toPx() }, with(density) { 13.sp.toPx() })
        val rowHeight = if (names) with(density) { 52.dp.toPx() } else cell + if (codes) codeSize * 1.5f else 0f
        val rows = remember(sections, columns) { GridRows(sections, columns) }
        val held = remember(sections) { Held() }

        LaunchedEffect(rows, rowHeight) {
            val pinched = held.pinch
            val top = held.top
            // While the fingers are down, the character under them stays under them at every size.
            if (pinched != null && pinched.section < sections.size) state.scrollToItem(rows.rowOf(pinched.section, pinched.item), (held.pinchShare * rowHeight - held.pinchY).roundToInt())
            else if (top != null && held.columns != 0 && held.columns != rows.columns && top.section < sections.size) state.scrollToItem(rows.rowOf(top.section, top.item), top.offset)
            held.columns = rows.columns
            snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }.collect { (row, offset) ->
                if (row >= rows.count) return@collect
                val section = rows.sectionOf(row)
                val item = rows.firstItem(row, section)
                if (held.pinch == null) held.top = Anchor(section, item, offset)
                if (sections[section].count > 0) onTop(section, sections[section].ordinal(maxOf(item, 0)))
            }
        }
        LaunchedEffect(jump, rows) {
            val to = jump ?: return@LaunchedEffect
            if (to.section in sections.indices) state.scrollToItem(rows.headingRow(to.section))
            else if (to.ordinal >= 0) rows.find(to.ordinal, ucd.codePoint(to.ordinal))?.let { (section, item) ->
                val row = rows.rowOf(section, item)
                val seen = state.layoutInfo.visibleItemsInfo
                // Left alone when it is in view already: coming back from a character's page must not move the grid.
                if (seen.none { it.index == row && it.offset >= 0 && it.offset + it.size <= state.layoutInfo.viewportEndOffset }) state.scrollToItem(maxOf(row - 1, 0))
            }
        }

        val rowsNow by rememberUpdatedState(rows)
        val sectionsNow by rememberUpdatedState(sections)
        val namesNow by rememberUpdatedState(names)
        val heldNow by rememberUpdatedState(held)
        var bubble by remember { mutableStateOf<String?>(null) }
        var bubbleAt by remember { mutableFloatStateOf(0f) }

        LazyColumn(
            state = state,
            // Keyed on nothing that a pinch changes: the columns change under the fingers, and a gesture
            // that started anew with them would wait for a first finger that is down already.
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 && !namesNow) {
                            if (heldNow.pinch == null) {
                                // The character under the fingers is the one that stays in place.
                                val middle = event.calculateCentroid(useCurrent = true)
                                val under = state.layoutInfo.visibleItemsInfo.firstOrNull { middle.y >= it.offset && middle.y < it.offset + it.size }
                                if (under != null && under.index < rowsNow.count) {
                                    val section = rowsNow.sectionOf(under.index)
                                    val item = rowsNow.firstItem(under.index, section)
                                    val wide = minOf(Store.cellDp.dp.toPx(), size.width.toFloat())
                                    val column = ((middle.x - (size.width - rowsNow.columns * wide) / 2) / wide).toInt().coerceIn(0, rowsNow.columns - 1)
                                    heldNow.pinchShare = ((middle.y - under.offset) / maxOf(1, under.size)).coerceIn(0f, 1f)
                                    heldNow.pinchY = middle.y
                                    heldNow.pinch = Anchor(section, if (item < 0) 0 else minOf(item + column, sectionsNow[section].count - 1), -under.offset)
                                }
                            }
                            val zoom = event.calculateZoom()
                            if (zoom != 1f) Store.zoom(Store.cellDp * zoom)
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (heldNow.pinch != null) { heldNow.pinch = null; heldNow.top = null; Store.storeCell() }
                }
            },
        ) {
            items(rows.count, key = null, contentType = { row -> if (rows.firstItem(row) < 0) 0 else 1 }) { row ->
                val index = rows.sectionOf(row)
                val section = sections[index]
                val start = rows.firstItem(row, index)
                if (start < 0) SectionHeading(section)
                else if (names) NameRow(ucd, section.ordinal(start), ink, fill, section.ordinal(start) == selected, onTap, onLongPress)
                else {
                    val heightDp = with(density) { rowHeight.toDp() }
                    Canvas(
                        Modifier.fillMaxWidth().height(heightDp).pointerInput(section, start, columns, cell) {
                            fun at(o: Offset): Int = (start + ((o.x - margin) / cell).toInt().coerceIn(0, columns - 1)).let { if (it < section.count) section.ordinal(it) else NO_CELL }
                            // A cell past the end of its section answers with this; an unassigned code point is negative too, but never this.
                            detectTapGestures(
                                onLongPress = { o -> at(o).let { if (it != NO_CELL) onLongPress(it, IntOffset(o.x.roundToInt(), o.y.roundToInt())) } },
                                onTap = { o -> at(o).let { if (it != NO_CELL) onTap(it) } },
                            )
                        },
                    ) {
                        val canvas = drawContext.canvas.nativeCanvas
                        for (c in 0 until columns) {
                            val item = start + c
                            if (item >= section.count) break
                            val ordinal = section.ordinal(item)
                            val cp = GridSection.codePoint(ucd, ordinal)
                            val left = margin + c * cell
                            if (ordinal == selected) drawRect(chosen, Offset(left, 0f), androidx.compose.ui.geometry.Size(cell, rowHeight))
                            Glyphs.draw(canvas, cp, ordinal, ucd, left, 0f, cell, cell, ink, fill)
                            if (codes) Glyphs.drawText(canvas, cp.toString(16).uppercase().padStart(4, '0'), left, cell - codeSize * 0.2f, cell, codeSize * 1.5f, ink.code, 0.72f, android.graphics.Typeface.MONOSPACE)
                            if (lineWidth > 0f) {
                                drawLine(line, Offset(left + cell, 0f), Offset(left + cell, rowHeight), lineWidth)
                            }
                        }
                        if (lineWidth > 0f) {
                            drawLine(line, Offset(margin, 0f), Offset(margin, rowHeight), lineWidth)
                            drawLine(line, Offset(margin, rowHeight), Offset(margin + columns * cell, rowHeight), lineWidth)
                        }
                    }
                }
            }
        }

        // The handle that runs through everything, at the right edge.
        if (rows.count > 40) {
            val total = rows.count
            val heightPx = with(density) { maxHeight.toPx() }
            val thumb = with(density) { 44.dp.toPx() }
            val place = if (bubble != null) bubbleAt else (state.firstVisibleItemIndex.toFloat() / maxOf(1, total - 1)) * (heightPx - thumb)
            Box(
                Modifier.align(Alignment.TopEnd).fillMaxHeight().width(26.dp).pointerInput(rows) {
                    fun to(y: Float) {
                        val share = ((y - thumb / 2) / (size.height - thumb)).coerceIn(0f, 1f)
                        val row = (share * (total - 1)).toInt()
                        bubbleAt = share * (size.height - thumb)
                        bubble = sections[rows.sectionOf(row)].title ?: ""
                        scope.launch { state.scrollToItem(row) }
                    }
                    detectVerticalDragGestures(onDragStart = { to(it.y) }, onDragEnd = { bubble = null }, onDragCancel = { bubble = null }) { change, _ -> change.consume(); to(change.position.y) }
                },
            ) {
                Box(Modifier.align(Alignment.TopEnd).offset { IntOffset(0, place.roundToInt()) }.padding(end = 3.dp).size(6.dp, 44.dp).clip(RoundedCornerShape(3.dp)).background(SkUi.color(SkRole.SLIDER_ACTIVE)))
            }
            val words = bubble
            if (!words.isNullOrEmpty()) {
                val shape = RoundedCornerShape(14.dp)
                Text(
                    words, color = SkUi.color(SkRole.TOAST_TEXT), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(0, bubbleAt.roundToInt()) }.padding(end = 34.dp, start = 24.dp).clip(shape).background(SkUi.color(SkRole.TOAST_GROUND))
                        .border(maxOf(SkUi.dp(SkSize.TOAST_FRAME), 0.5.dp), SkUi.color(SkRole.TOAST_FRAME), shape).padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(section: GridSection) {
    Row(Modifier.fillMaxWidth().background(SkUi.color(SkRole.BLOCK_GROUND)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(section.title.orEmpty(), color = SkUi.color(SkRole.BLOCK_HEADING), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (!section.note.isNullOrEmpty()) Text(section.note, color = SkUi.color(SkRole.GLYPH_CODE), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, fontFamily = FontFamily.Monospace, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
    }
}

/** One character on a line of its own: the glyph, its name, its code point and its block. */
@Composable
private fun NameRow(ucd: Ucd, ordinal: Int, ink: GlyphInk, fill: Float, chosen: Boolean, onTap: (Int) -> Unit, onLongPress: (Int, IntOffset) -> Unit) {
    val cp = ucd.codePoint(ordinal)
    Column {
        Row(
            Modifier.fillMaxWidth().height(52.dp).background(if (chosen) SkUi.color(SkRole.SELECTED_GROUND) else Color.Transparent)
                .pointerInput(ordinal) { detectTapGestures(onLongPress = { o -> onLongPress(ordinal, IntOffset(o.x.roundToInt(), o.y.roundToInt())) }, onTap = { onTap(ordinal) }) }
                .padding(end = 30.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(52.dp)) { drawIntoCanvas { Glyphs.draw(it.nativeCanvas, cp, ordinal, ucd, 0f, 0f, size.width, size.height, ink, fill) } }
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(ucd.label(cp), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = SkUi.size(SkSize.LABEL_SIZE).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Moji.hex(cp) + "  ·  " + (ucd.blockOf(cp)?.name ?: ""), color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = SkUi.size(SkSize.NOTE_SIZE).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.GLYPH_CELL)))
    }
}
