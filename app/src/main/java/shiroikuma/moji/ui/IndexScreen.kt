package shiroikuma.moji.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import shiroikuma.moji.R
import shiroikuma.moji.data.Fold
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkSize
import shiroikuma.moji.sk.SkUi
import shiroikuma.moji.sk.m3.FilterChip

/** A line of an index: a character that stands for the entry, its name, what else is said of it, and where a tap leads. */
private class Entry(val sample: Int, val title: String, val second: String, val code: String, val count: Int, val words: String, val open: () -> Unit)

/** The ways into the characters other than the search: by block, script, category and the version that added them. */
@Composable
fun IndexScreen(ucd: Ucd, nav: Nav, screen: Screen.Index) {
    val context = LocalContext.current
    val language = language()
    Glyphs.prepare(context, ucd)
    val lists = remember(ucd, language) {
        fun counted(of: ByteArray, size: Int): Pair<IntArray, IntArray> {
            val count = IntArray(size)
            val first = IntArray(size) { -1 }
            for (o in of.indices) { val k = of[o].toInt() and 0xFF; if (k < size) { if (count[k]++ == 0) first[k] = o } }
            return count to first
        }
        fun words(vararg parts: String) = Fold.fold(parts.joinToString(" "))
        val blocks = ucd.blocks.mapIndexed { i, b ->
            // The first character of a block is often a blank or a control; the one a few places in stands for it better.
            val sample = b.firstOrdinal + minOf(b.count - 1, if (b.count > 40) 33 else 1).coerceAtLeast(0)
            Entry(sample, b.shown(language), b.other(language), b.range(), b.count, words(b.name, b.nameJa, b.nameCs, b.range())) { nav.grid(GridJump(section = i)) }
        }
        val (scriptCount, scriptFirst) = counted(ucd.sc, ucd.scripts.size)
        val scripts = ucd.scripts.mapIndexedNotNull { i, s ->
            if (scriptCount[i] == 0) null
            else Entry(scriptFirst[i], s.shown(language), listOf(s.name, s.nameJa, s.nameCs).filter { it.isNotEmpty() && it != s.shown(language) }.distinct().joinToString(" · "), s.code, scriptCount[i], words(s.name, s.nameJa, s.nameCs, s.code)) {
                nav.open(Screen.Results(s.shown(language), query = "script:" + s.code))
            }
        }.sortedBy { Fold.fold(it.title) }
        val (categoryCount, categoryFirst) = counted(ucd.gc, ucd.categories.size)
        val categories = ucd.categories.mapIndexedNotNull { i, c ->
            if (categoryCount[i] == 0) null
            else context.getString(categoryName(c)).let { name -> Entry(categoryFirst[i], name, "", c, categoryCount[i], words(name, c)) { nav.open(Screen.Results(name, query = "cat:$c")) } }
        }
        val (ageCount, ageFirst) = counted(ucd.age, ucd.ages.size)
        val versions = ucd.ages.mapIndexedNotNull { i, a ->
            if (ageCount[i] == 0) null
            else Entry(ageFirst[i], context.getString(R.string.version_of, a), "", "", ageCount[i], words(a)) { nav.open(Screen.Results(context.getString(R.string.version_of, a), query = "age:$a")) }
        }.reversed()
        listOf(blocks, scripts, categories, versions)
    }
    // One icon and one colour for each kind of entry: read by colour before by word.
    val tabIcons = listOf(Icons.Rounded.Category to SkRole.ICON_VIEW, Icons.Rounded.Translate to SkRole.ICON_CONTACT, Icons.Rounded.Label to SkRole.ICON_SHARE, Icons.Rounded.History to SkRole.ICON_CALL)
    val tabs = listOf(R.string.index_blocks, R.string.index_scripts, R.string.index_categories, R.string.index_versions)
    val needle = Fold.fold(screen.filter).trim()
    val shown = lists[screen.tab].let { all -> if (needle.isEmpty()) all else all.filter { e -> needle.split(' ').all { it in e.words } } }
    val ink = glyphInk()
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.index_title), { nav.back() }, note = stringResource(R.string.version_of, ucd.unicodeVersion) + "  ·  " + stringResource(R.string.count_characters, ucd.size))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp)) {
            tabs.forEachIndexed { i, title ->
                FilterChip(screen.tab == i, { screen.tab = i }, { Text(stringResource(title) + "  " + lists[i].size) },
                    leadingIcon = { Icon(tabIcons[i].first, null, tint = SkUi.color(tabIcons[i].second), modifier = Modifier.size(18.dp)) })
                Spacer(Modifier.width(6.dp))
            }
        }
        SearchField(screen.filter, { screen.filter = it }, stringResource(R.string.index_filter), Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp))
        if (shown.isEmpty()) Notice(stringResource(R.string.search_none))
        else LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = screen.lists[screen.tab]) {
            items(shown) { e ->
                Column(Modifier.fillMaxWidth().clickable(onClick = e.open)) {
                    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(tabIcons[screen.tab].first, null, tint = SkUi.color(tabIcons[screen.tab].second), modifier = Modifier.padding(start = 4.dp, end = 4.dp).size(22.dp))
                        Canvas(Modifier.size(44.dp)) { if (e.sample >= 0) drawIntoCanvas { Glyphs.draw(it.nativeCanvas, ucd.codePoint(e.sample), e.sample, ucd, 0f, 0f, size.width, size.height, ink, fill) } }
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(e.title, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = labelSize(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (e.second.isNotEmpty()) Text(e.second, color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = noteSize(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                            if (e.code.isNotEmpty()) Text(e.code, color = SkUi.color(SkRole.GLYPH_CODE), fontSize = noteSize(), fontFamily = FontFamily.Monospace, maxLines = 1)
                            Text(e.count.toString(), color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = noteSize(), maxLines = 1)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = SkUi.color(SkRole.LIST_PRIMARY), modifier = Modifier.size(20.dp))
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.GLYPH_CELL)))
                }
            }
        }
    }
}
