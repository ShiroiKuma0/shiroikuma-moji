package shiroikuma.moji.sk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/*
 * The house tab bar (the black-yellow theme, “Tabs”), in the look with round shoulders — carried over from 白い熊 自由作業盤's
 * `HouseTabBar`, which follows 白い熊 書類管理. One border line runs along the foot of the bar, wraps the tab in front and
 * runs out softly on its right; the tabs behind are lower, each with its own weaker outline. Nothing is filled, and no
 * corner is sharp: every turn of the line is a curve, and the strokes have round caps and joins.
 *
 * The tabs here are fixed by the app: a tap switches, nothing more.
 */

/** One tab: its words, the icon in the colour of what the tab is, and a count after the words. */
class SkTab(val title: String, val icon: ImageVector? = null, val tint: Color? = null, val count: Int? = null)

/** A round foot and a round shoulder at the left, a round shoulder at the right and a slope that runs out into the line. */
private fun Path.tabOutline(box: Rect, lineY: Float, top: Float, r: Float, foot: Float, startOnLine: Boolean) {
    val rr = minOf(r, abs(lineY - top) / 2f, box.width / 3f)
    val small = rr * 0.6f
    if (startOnLine) lineTo(box.left - small, lineY) else moveTo(box.left - small, lineY)
    quadraticTo(box.left, lineY, box.left, lineY - small)
    lineTo(box.left, top + rr)
    quadraticTo(box.left, top, box.left + rr, top)
    lineTo(box.right - rr * 0.5f, top)
    val span = foot + rr * 0.5f
    cubicTo(box.right - rr * 0.5f + span * 0.55f, top, box.right + foot - span * 0.55f, lineY, box.right + foot, lineY)
}

/** One line of tabs that scrolls sideways and keeps the tab in front in view. */
@Composable
fun SkTabBar(tabs: List<SkTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val label = SkUi.color(SkRole.TAB_LABEL)
    val dim = SkUi.color(SkRole.TAB_DIM)
    val frame = SkUi.color(SkRole.TAB_FRAME)
    val ground = SkUi.color(SkRole.GROUND)
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val boxes = remember { mutableStateMapOf<Int, Rect>() }
    BoxWithConstraints(modifier.fillMaxWidth().height(BAR)) {
        val viewport = with(density) { maxWidth.toPx() }
        val front = boxes[selected]
        LaunchedEffect(selected, front, viewport) {
            val box = front ?: return@LaunchedEffect
            val foot = with(density) { FOOT.toPx() }
            if (box.left < scroll.value || box.right + foot > scroll.value + viewport) scroll.animateScrollTo((box.left - viewport / 4).toInt().coerceAtLeast(0))
        }
        Row(
            Modifier.horizontalScroll(scroll).widthIn(min = maxWidth).height(BAR).drawBehind {
                val stroke = SkUi.dp(SkSize.TAB_FRAME).toPx()
                val thin = stroke * 0.67f
                val lineY = size.height - stroke / 2
                val r = CORNER.toPx()
                val foot = FOOT.toPx()
                tabs.indices.forEach { i ->
                    if (i != selected) boxes[i]?.let {
                        drawPath(Path().apply { tabOutline(it, lineY, it.top + stroke / 2, r, foot, false) }, frame.copy(alpha = frame.alpha * BEHIND), style = Stroke(thin, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                val line = Path().apply {
                    moveTo(0f, lineY)
                    boxes[selected]?.let { tabOutline(it, lineY, it.top + stroke / 2, r, foot, true) }
                    lineTo(size.width, lineY)
                }
                drawPath(line, frame, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            },
            verticalAlignment = Alignment.Bottom,
        ) {
            Spacer(Modifier.width(8.dp))
            tabs.forEachIndexed { i, tab ->
                val active = i == selected
                val size = SkUi.size(SkSize.TAB_LABEL)
                Row(
                    Modifier.padding(end = FOOT).height(if (active) BAR - 3.dp else BEHIND_HEIGHT)
                        .onGloballyPositioned {
                            val at = it.positionInParent()
                            val box = Rect(at.x, at.y, at.x + it.size.width, at.y + it.size.height)
                            if (boxes[i] != box) boxes[i] = box
                        }
                        .clickable { onSelect(i) }.padding(start = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val ink = if (active) label else dim
                    if (tab.icon != null) {
                        Icon(tab.icon, null, tint = (tab.tint ?: label).let { if (active) it else it.copy(alpha = 0.88f) }, modifier = Modifier.size((size + 2).dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(tab.title, color = ink, fontSize = size.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 200.dp))
                    if (tab.count != null) {
                        Spacer(Modifier.width(6.dp))
                        Text(tab.count.toString(), color = ink, fontSize = (size - 1).sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                    }
                }
            }
        }
        // More tabs beyond an edge: a mark at that edge.
        if (scroll.value > 0) More(true, label, ground, Modifier.align(Alignment.CenterStart))
        if (scroll.value < scroll.maxValue) More(false, label, ground, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun More(left: Boolean, ink: Color, ground: Color, modifier: Modifier) {
    Box(
        modifier.width(26.dp).height(BEHIND_HEIGHT).background(Brush.horizontalGradient(if (left) listOf(ground, ground, Color.Transparent) else listOf(Color.Transparent, ground, ground))),
        contentAlignment = if (left) Alignment.CenterStart else Alignment.CenterEnd,
    ) { Icon(if (left) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = ink, modifier = Modifier.size(22.dp)) }
}

// The measures of 白い熊 書類管理's tab bar, with its round corners.
private val BAR = 44.dp
private val BEHIND_HEIGHT = 33.dp
private val FOOT = 16.dp
private val CORNER = 11.dp
/** The frame of a tab behind: clearly weaker than the one in front, but easy to see. */
private const val BEHIND = 0.65f
