package shiroikuma.moji.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.moji.R
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.draw.Shapes
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkUi

/** Finding a character that cannot be named: draw it, and the characters of the nearest shape are listed. */
@Composable
fun DrawScreen(ucd: Ucd, nav: Nav) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Shapes.prepare(context, ucd) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val ready = Shapes.progress >= 100
    val found by produceState(IntArray(0), strokes.size, ready) {
        val copy = strokes.map { s -> s.map { it.x to it.y } }
        value = if (copy.isEmpty() || !ready) IntArray(0) else withContext(Dispatchers.Default) { Shapes.match(copy) }
    }
    val sections = remember(found) { listOf(GridSection(null, null, found)) }
    val ink = SkUi.color(SkRole.GLYPH)
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.draw_title), { nav.back() }) {
            IconAction(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.draw_undo), enabled = strokes.isNotEmpty()) { if (strokes.isNotEmpty()) strokes.removeAt(strokes.size - 1) }
            IconAction(Icons.Rounded.DeleteSweep, stringResource(R.string.draw_clear), SkRole.ICON_DELETE, enabled = strokes.isNotEmpty()) { strokes.clear() }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
            val shape = RoundedCornerShape(10.dp)
            Box(Modifier.size(200.dp).border(1.5.dp, SkUi.color(SkRole.FIELD_FRAME), shape), contentAlignment = Alignment.Center) {
                if (strokes.isEmpty() && current.isEmpty()) Text(stringResource(R.string.draw_hint), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize())
                Canvas(
                    Modifier.fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { strokes.add(listOf(it)) } }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { current = listOf(it) },
                                onDragEnd = { if (current.isNotEmpty()) strokes.add(current); current = emptyList() },
                                onDragCancel = { current = emptyList() },
                            ) { change, _ -> change.consume(); current = current + change.position }
                        },
                ) {
                    val width = 5.dp.toPx()
                    (strokes + listOf(current)).forEach { stroke ->
                        if (stroke.size == 1) drawCircle(ink, width / 2, stroke[0])
                        else if (stroke.size > 1) {
                            val path = Path().apply { moveTo(stroke[0].x, stroke[0].y); for (i in 1 until stroke.size) lineTo(stroke[i].x, stroke[i].y) }
                            drawPath(path, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
            }
            Text(
                if (ready) stringResource(R.string.draw_note) else stringResource(R.string.draw_preparing, Shapes.progress),
                color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.weight(1f).padding(start = 10.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (found.isNotEmpty()) CharacterGrid(ucd, nav, sections, remember(found) { LazyListState() })
        }
        Strip()
    }
}
