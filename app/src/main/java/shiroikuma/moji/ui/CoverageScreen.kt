package shiroikuma.moji.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.JoinInner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.moji.R
import shiroikuma.moji.data.Block
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.diag.Diag
import shiroikuma.moji.font.Coverage
import shiroikuma.moji.font.FontRef
import shiroikuma.moji.font.Fonts
import shiroikuma.moji.sk.SkDialog
import shiroikuma.moji.sk.SkFonts
import shiroikuma.moji.sk.SkMenu
import shiroikuma.moji.sk.SkMenuHeader
import shiroikuma.moji.sk.SkMenuItem
import shiroikuma.moji.sk.SkPill
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkToast
import shiroikuma.moji.sk.ToggleRow
import shiroikuma.moji.sk.SkUi

/** What a font has of every block: the counts of the first font, and of the second when two are compared. */
private class Counted(val font: FontRef, val other: FontRef?, val a: IntArray, val b: IntArray?, val total: Int, val blocks: Int)

/** Which characters a font has, block by block; and two fonts side by side. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoverageScreen(ucd: Ucd, nav: Nav, screen: Screen.Coverage) {
    val context = LocalContext.current
    val language = language()
    var picking by remember { mutableStateOf(0) }
    val fonts by produceState<List<FontRef>?>(null, SkUi.fontRevision) { value = withContext(Dispatchers.Default) { Fonts.all(context) } }
    val counted by produceState<Counted?>(null, screen.font, screen.other, fonts) {
        value = null
        val all = fonts ?: return@produceState
        val font = all.firstOrNull { it.id == screen.font } ?: all.firstOrNull() ?: return@produceState
        val other = all.firstOrNull { it.id == screen.other }
        value = withContext(Dispatchers.Default) {
            val begun = System.nanoTime()
            fun count(c: Coverage) = IntArray(ucd.blocks.size) { i -> val b = ucd.blocks[i]; var n = 0; for (o in b.firstOrdinal until b.firstOrdinal + b.count) if (c.has(ucd.codePoint(o))) n++; n }
            val a = count(font.coverage)
            Counted(font, other, a, other?.let { count(it.coverage) }, a.sum(), a.count { it > 0 }).also {
                Diag.trace(context, "coverage of ${font.id}: ${it.total} characters in ${it.blocks} blocks, ${(System.nanoTime() - begun) / 1_000_000} ms")
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val id = SkFonts.import(context, uri)
            if (id != null) { SkUi.fontsChanged(); screen.font = id; SkToast.show(context.getString(R.string.fonts_imported, SkFonts.label(context, id))) }
            else SkToast.show(context.getString(R.string.fonts_import_failed))
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.cover_title), { nav.back() })
        val now = counted
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp)) {
            SkPill(stringResource(R.string.cover_font, now?.font?.label ?: "…"), main = true, opens = true, icon = Icons.Rounded.FontDownload, modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) { picking = 1 }
            SkPill(if (now?.other != null) stringResource(R.string.cover_other, now.other.label) else stringResource(R.string.cover_other_none), opens = true, icon = Icons.Rounded.Compare,
                iconTint = SkUi.color(SkRole.ICON_CONTACT), modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) { picking = 2 }
            if (screen.other != null) SkPill(stringResource(R.string.cover_other_clear), icon = Icons.Rounded.Close, iconTint = SkUi.color(SkRole.ICON_BLOCK), modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)) { screen.other = null }
            SkPill(stringResource(R.string.fonts_import), opens = true, icon = Icons.Rounded.FileOpen, iconTint = SkUi.color(SkRole.ICON_SHARE), modifier = Modifier.padding(bottom = 4.dp)) { importer.launch(arrayOf("*/*")) }
        }
        if (now == null) { Notice(stringResource(R.string.cover_reading)); return@Column }
        fun share(n: Int, of: Int) = if (of == 0) "0 %" else if (n == of) "100 %" else "%.1f %%".format(100.0 * n / of)
        Text(
            if (now.total == 0) stringResource(R.string.cover_empty) else stringResource(R.string.cover_total, now.font.label, now.total, ucd.size, share(now.total, ucd.size), now.blocks),
            color = SkUi.color(if (now.total == 0) SkRole.TEXT_UNSET else SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
        )
        ToggleRow(stringResource(R.string.cover_all_blocks), screen.allBlocks, level = 0) { screen.allBlocks = it }
        val rows = ucd.blocks.indices.filter { screen.allBlocks || now.a[it] > 0 || (now.b?.get(it) ?: 0) > 0 }
        val first = SkUi.color(SkRole.COMPARE_FIRST)
        val second = SkUi.color(SkRole.COMPARE_SECOND)
        val track = SkUi.color(SkRole.SLIDER_TRACK)
        var menu by remember { mutableStateOf(-1) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = screen.list) {
            items(rows, key = { it }) { i ->
                val block = ucd.blocks[i]
                Box {
                    Column(Modifier.fillMaxWidth().clickable { menu = i }.padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Category, null, tint = SkUi.color(SkRole.ICON_VIEW), modifier = Modifier.padding(end = 8.dp).size(20.dp))
                            Text(block.shown(language), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = labelSize(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(block.range(), color = SkUi.color(SkRole.GLYPH_CODE), fontSize = noteSize(), fontFamily = FontFamily.Monospace, modifier = Modifier.padding(start = 8.dp))
                        }
                        Bar(now.a[i], block.count, first, track)
                        Text(stringResource(R.string.cover_row, now.a[i], block.count, share(now.a[i], block.count)), color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = noteSize())
                        if (now.b != null) {
                            Bar(now.b[i], block.count, second, track)
                            Text(stringResource(R.string.cover_row, now.b[i], block.count, share(now.b[i], block.count)), color = second, fontSize = noteSize())
                        }
                    }
                    if (menu == i) BlockMenu(ucd, nav, block, now, language) { menu = -1 }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.GLYPH_CELL)))
            }
        }
    }

    if (picking != 0) {
        val all = fonts.orEmpty()
        SkDialog({ picking = 0 }, title = stringResource(R.string.cover_pick), icon = Icons.Rounded.FontDownload, wide = true, buttons = { SkPill(stringResource(R.string.sk_cancel)) { picking = 0 } }) {
            listOf(FontRef.Kind.IMPORTED to R.string.cover_group_imported, FontRef.Kind.BUNDLED to R.string.cover_group_bundled, FontRef.Kind.SYSTEM to R.string.cover_group_system).forEach { (kind, title) ->
                val group = all.filter { it.kind == kind }
                if (group.isEmpty()) return@forEach
                SkMenuHeader(stringResource(title))
                group.forEach { f ->
                    val current = if (picking == 1) f.id == counted?.font?.id else f.id == screen.other
                    SkPill(f.label, main = current, fillWidth = true, icon = Icons.Rounded.FontDownload,
                        iconTint = SkUi.color(when (kind) { FontRef.Kind.IMPORTED -> SkRole.ICON_SHARE; FontRef.Kind.BUNDLED -> SkRole.ICON_VIEW; else -> SkRole.ICON_CONTACT }), modifier = Modifier.padding(vertical = 2.dp)) {
                        if (picking == 1) screen.font = f.id else screen.other = f.id
                        picking = 0
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(n: Int, of: Int, ink: androidx.compose.ui.graphics.Color, track: androidx.compose.ui.graphics.Color) {
    val shape = RoundedCornerShape(3.dp)
    Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).height(6.dp).clip(shape).background(track)) {
        if (n > 0) Box(Modifier.fillMaxWidth(if (of == 0) 0f else (n.toFloat() / of).coerceIn(0.01f, 1f)).height(6.dp).background(ink))
    }
}

/** What of a block to show: the characters a font has, those it lacks, and — of two fonts — what only one has, or both. */
@Composable
private fun BlockMenu(ucd: Ucd, nav: Nav, block: Block, now: Counted, language: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val a = now.font.coverage
    val b = now.other?.coverage
    fun list(keep: (Int) -> Boolean): IntArray = (block.firstOrdinal until block.firstOrdinal + block.count).filter { keep(ucd.codePoint(it)) }.toIntArray()
    @Composable
    fun item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: SkRole, found: IntArray) {
        SkMenuItem(label, { onDismiss(); nav.open(Screen.Results(block.shown(language) + " — " + label, Screen.Results.Kind.GIVEN, ordinals = found)) }, icon = icon, tint = tint, opens = true, enabled = found.isNotEmpty())
    }
    SkMenu(true, onDismiss) {
        SkMenuHeader(block.shown(language) + "  " + block.range())
        val has = remember(block, now) { list { a.has(it) } }
        val lacks = remember(block, now) { list { !a.has(it) } }
        item(context.getString(R.string.cover_show_has, now.font.label, has.size), Icons.Rounded.Check, SkRole.ICON_CALL, has)
        item(context.getString(R.string.cover_show_lacks, now.font.label, lacks.size), Icons.Rounded.Remove, SkRole.ICON_BLOCK, lacks)
        if (b != null && now.other != null) {
            val onlyA = remember(block, now) { list { a.has(it) && !b.has(it) } }
            val onlyB = remember(block, now) { list { !a.has(it) && b.has(it) } }
            val both = remember(block, now) { list { a.has(it) && b.has(it) } }
            item(context.getString(R.string.cover_show_only, now.font.label, onlyA.size), Icons.Rounded.FontDownload, SkRole.ICON_VIEW, onlyA)
            item(context.getString(R.string.cover_show_only, now.other.label, onlyB.size), Icons.Rounded.FontDownload, SkRole.ICON_CONTACT, onlyB)
            item(context.getString(R.string.cover_show_both, both.size), Icons.Rounded.JoinInner, SkRole.ICON_MESSAGE, both)
        }
    }
}
