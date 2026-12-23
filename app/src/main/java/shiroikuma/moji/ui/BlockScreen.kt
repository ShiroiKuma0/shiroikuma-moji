package shiroikuma.moji.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.moji.R
import shiroikuma.moji.data.Block
import shiroikuma.moji.data.Ucd

/** The characters of [block] as the names list groups them: one section for every run under one subheading. */
internal fun blockGroups(ucd: Ucd, block: Block): List<GridSection> {
    fun hex(ordinal: Int) = ucd.codePoint(ordinal).toString(16).uppercase().padStart(4, '0')
    val out = ArrayList<GridSection>()
    val end = block.firstOrdinal + block.count
    var from = block.firstOrdinal
    var name = ucd.subhead(ucd.codePoint(from))
    for (o in from + 1..end) {
        val next = if (o < end) ucd.subhead(ucd.codePoint(o)) else null
        if (next == name) continue
        out += GridSection(name.ifEmpty { null }, if (o - from > 1) hex(from) + "–" + hex(o - 1) else hex(from), from, o - from)
        from = o
        name = next.orEmpty()
    }
    return out
}

/** The block of a character, cut into its groups, with the character marked: what stands around it. */
@Composable
fun BlockScreen(ucd: Ucd, nav: Nav, screen: Screen.BlockGroups) {
    val language = language()
    val ordinal = ucd.ordinal(screen.codePoint)
    val block = ucd.blockOf(screen.codePoint)
    val sections by produceState<List<GridSection>?>(null, block) {
        value = withContext(Dispatchers.Default) { block?.let { blockGroups(ucd, it) }.orEmpty() }
    }
    DisposableEffect(Unit) { onDispose { screen.fresh = false } }
    val now = sections
    val jump = remember(now) {
        if (now == null || !screen.fresh || ordinal < 0) null
        else {
            val own = now.indexOfFirst { ordinal >= it.first && ordinal < it.first + it.count }
            if (screen.atGroup && own >= 0 && now[own].title != null) GridJump(section = own) else GridJump(ordinal = ordinal)
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(block?.shown(language).orEmpty(), { nav.back() }, note = block?.let { it.range() + "  ·  " + stringResource(R.string.count_characters, it.count) }) { CollectAction() }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (now == null) Notice(stringResource(R.string.loading))
            else CharacterGrid(ucd, nav, now, screen.grid, jump = jump, selected = ordinal)
        }
        Strip()
    }
}
