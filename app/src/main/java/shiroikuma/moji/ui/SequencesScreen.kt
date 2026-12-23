package shiroikuma.moji.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.moji.R
import shiroikuma.moji.data.Fold
import shiroikuma.moji.data.Sequence
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkSize
import shiroikuma.moji.sk.SkUi

/** The sequences that have a name of their own: several characters drawn as one. A tap takes one apart. */
@Composable
fun SequencesScreen(ucd: Ucd, nav: Nav, screen: Screen.Sequences) {
    val context = LocalContext.current
    Glyphs.prepare(context, ucd)
    val all by produceState<List<Pair<Sequence, String>>?>(null) { value = withContext(Dispatchers.Default) { ucd.sequences.map { it to Fold.fold(it.name) } } }
    val needle = Fold.fold(screen.filter).trim().split(' ').filter { it.isNotEmpty() }
    val shown = remember(all, screen.filter) { all?.let { list -> if (needle.isEmpty()) list else list.filter { (_, words) -> needle.all { it in words } } } }
    val ink = SkUi.color(SkRole.GLYPH).toArgb()
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.sequences_title), { nav.back() })
        SearchField(screen.filter, { screen.filter = it }, stringResource(R.string.sequences_filter), Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            found = if (needle.isEmpty()) null else shown?.let { grouped(it.size) } ?: "…", total = all?.let { grouped(it.size) })
        Text(stringResource(R.string.sequences_note), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
        when {
            shown == null -> Notice(stringResource(R.string.loading))
            shown.isEmpty() -> Notice(stringResource(R.string.search_none))
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = screen.list) {
                items(shown) { (s, _) ->
                    Row(Modifier.fillMaxWidth().clickable { nav.open(Screen.Inspect(s.text)) }.padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EmojiEmotions, null, tint = SkUi.color(SkRole.ICON_BLOCK), modifier = Modifier.padding(end = 4.dp).size(20.dp))
                        Canvas(Modifier.size(46.dp)) { drawIntoCanvas { Glyphs.drawText(it.nativeCanvas, s.text, 0f, 0f, size.width, size.height, ink, fill) } }
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(s.name.lowercase(), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = labelSize(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(s.codePoints.joinToString(" ") { it.toString(16).uppercase().padStart(4, '0') }, color = SkUi.color(SkRole.GLYPH_CODE), fontSize = noteSize(), fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = SkUi.color(SkRole.LIST_PRIMARY), modifier = Modifier.size(20.dp))
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.GLYPH_CELL)))
                }
            }
        }
    }
}
