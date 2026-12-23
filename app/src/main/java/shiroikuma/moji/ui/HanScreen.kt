package shiroikuma.moji.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import shiroikuma.moji.Moji
import shiroikuma.moji.R
import shiroikuma.moji.data.Han
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.sk.SkPill
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkUi
import shiroikuma.moji.sk.FilterChip
import shiroikuma.moji.sk.SkTab
import shiroikuma.moji.sk.SkTabBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.text.font.FontWeight

/** Finding an ideograph that cannot be typed: by its radical and the strokes beside it, or by how it is read. */
@Composable
fun HanScreen(ucd: Ucd, nav: Nav, screen: Screen.HanLookup) {
    val context = LocalContext.current
    Glyphs.prepare(context, ucd)
    val han by produceState<Han?>(null) { value = withContext(Dispatchers.Default) { Moji.han() } }
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.han_title), { nav.back() })
        SkTabBar(
            listOf(SkTab(stringResource(R.string.han_by_radical), Icons.Rounded.GridView, SkUi.color(SkRole.ICON_VIEW)), SkTab(stringResource(R.string.han_by_reading), Icons.Rounded.Translate, SkUi.color(SkRole.ICON_CONTACT))),
            if (screen.byReading) 1 else 0, { screen.byReading = it == 1 }, Modifier.padding(bottom = 4.dp),
        )
        val data = han
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                data == null -> Notice(stringResource(R.string.loading))
                screen.byReading -> ByReading(ucd, nav, data, screen)
                screen.radical == 0 -> LazyVerticalGrid(GridCells.Adaptive(64.dp), Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
                    items(data.radicals) { r -> GlyphTile(ucd, r.ideograph, caption = r.number.toString()) { screen.radical = r.number; screen.residual = -1 } }
                }
                else -> ByRadical(ucd, nav, data, screen)
            }
        }
        Strip()
    }
}

@Composable
private fun ByRadical(ucd: Ucd, nav: Nav, data: Han, screen: Screen.HanLookup) {
    val radical = data.radicals.firstOrNull { it.number == screen.radical }
    val residuals = remember(screen.radical) { data.residuals(screen.radical) }
    // How many ideographs each number of further strokes has: the counts on the chips.
    val counts = remember(screen.radical) { residuals.associateWith { r -> data.byRadical(screen.radical, r).count { ucd.ordinal(it) >= 0 } } }
    val total = counts.values.sum()
    val sections = remember(screen.radical, screen.residual) {
        val context = Unit
        if (screen.residual >= 0) listOf(GridSection(null, null, data.byRadical(screen.radical, screen.residual).map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray()))
        else residuals.map { r -> r to data.byRadical(screen.radical, r).map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray() }.filter { it.second.isNotEmpty() }
            .map { (r, list) -> GridSection("+ $r", list.size.toString(), list) }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.han_radical_chosen, screen.radical, radical?.let { Moji.text(it.ideograph) }.orEmpty()), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = labelSize(), modifier = Modifier.weight(1f))
            Text(grouped(if (screen.residual < 0) total else counts[screen.residual] ?: 0), color = SkUi.color(SkRole.FILTER_COUNT), fontSize = labelSize(), fontWeight = FontWeight.Bold)
            Text(" / " + grouped(total), color = SkUi.color(SkRole.FILTER_COUNT).copy(alpha = 0.6f), fontSize = noteSize(), modifier = Modifier.padding(end = 10.dp))
            SkPill(stringResource(R.string.han_other_radical), icon = Icons.Rounded.GridView, textSize = noteSize()) { screen.radical = 0 }
        }
        val accent = SkUi.color(SkRole.FILTER_ON)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(stringResource(R.string.han_all), accent, screen.residual < 0, { screen.residual = -1 }, count = total)
            residuals.forEach { r -> FilterChip(stringResource(R.string.han_plus, r), accent, screen.residual == r, { screen.residual = if (screen.residual == r) -1 else r }, count = counts[r]) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { CharacterGrid(ucd, nav, sections, remember(screen.radical, screen.residual) { androidx.compose.foundation.lazy.LazyListState() }) }
    }
}

@Composable
private fun ByReading(ucd: Ucd, nav: Nav, data: Han, screen: Screen.HanLookup) {
    val found by produceState<IntArray?>(IntArray(0), screen.reading) {
        if (screen.reading.isBlank()) { value = IntArray(0); return@produceState }
        delay(160)
        value = null
        value = withContext(Dispatchers.Default) { data.byReading(screen.reading) { isActive }.map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray() }
    }
    Column(Modifier.fillMaxSize()) {
        val now = found
        SearchField(screen.reading, { screen.reading = it }, stringResource(R.string.han_reading_hint), Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            found = if (screen.reading.isBlank()) null else now?.let { grouped(it.size) } ?: "…", total = grouped(data.size))
        val sections = remember(now) { now?.let { listOf(GridSection(null, null, it)) } }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                screen.reading.isBlank() -> Notice(stringResource(R.string.han_reading_note))
                sections == null -> Notice(stringResource(R.string.search_busy))
                now!!.isEmpty() -> Notice(stringResource(R.string.search_none))
                else -> CharacterGrid(ucd, nav, sections, remember(now) { androidx.compose.foundation.lazy.LazyListState() })
            }
        }
    }
}
