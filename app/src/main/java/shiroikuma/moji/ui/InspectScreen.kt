package shiroikuma.moji.ui

import android.content.ClipboardManager
import android.content.Context
import android.icu.text.BreakIterator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import shiroikuma.moji.Moji
import shiroikuma.moji.R
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkSize
import shiroikuma.moji.sk.SkTextField
import shiroikuma.moji.sk.SkUi

private const val SHOWN = 1500

/** What is wrong, or worth knowing, about one character of a text. */
private class Mark(val invisible: Boolean, val bidi: Boolean, val combining: Boolean, val looksLike: String?)
private class Part(val cp: Int, val mark: Mark)
private class Cluster(val text: String, val parts: List<Part>)
private class Form(val name: String, val text: String, val same: Boolean, val count: Int)
private class Taken(
    val clusters: List<Cluster>, val graphemes: Int, val codePoints: Int, val units: Int, val bytes: Int,
    val scripts: List<String>, val mixed: Boolean, val invisible: Int, val bidi: Int, val lookalike: Int, val forms: List<Form>,
)

private val bidiControls = setOf("LRE", "LRO", "RLE", "RLO", "PDF", "LRI", "RLI", "FSI", "PDI")
/** Scripts that are written together as a matter of course: their mixing is no warning. */
private val together = setOf("Hani", "Hira", "Kana", "Hang", "Bopo")

private fun mark(ucd: Ucd, cp: Int): Mark {
    val o = ucd.ordinal(cp)
    if (o < 0) return Mark(false, false, false, null)
    val category = ucd.category(o)
    val bidi = ucd.bidiClasses[ucd.bidi[o].toInt() and 0xFF] in bidiControls || cp == 0x200E || cp == 0x200F || cp == 0x061C
    val invisible = cp != 0x20 && cp != 0x0A && (category == "Cc" || category == "Cf" || category == "Zs" || category == "Zl" || category == "Zp" || ucd.hasFlag(o, Ucd.FLAG_IGNORABLE))
    val like = if (cp < 0x80) null else ucd.told(cp).firstOrNull { it.kind == Ucd.D_LOOKALIKE }?.let { t ->
        Ucd.codePoints(t.text).firstOrNull { it < 0x80 && Character.isLetterOrDigit(it) }?.let { Moji.text(it) }
    }
    return Mark(invisible, bidi, category[0] == 'M', like)
}

private fun take(ucd: Ucd, text: String, language: String): Taken {
    val clusters = ArrayList<Cluster>()
    val scripts = LinkedHashSet<String>()
    val letters = HashSet<String>()
    var graphemes = 0
    var invisible = 0
    var bidi = 0
    var lookalike = 0
    val breaks = BreakIterator.getCharacterInstance()
    breaks.setText(text)
    var from = breaks.first()
    var to = breaks.next()
    while (to != BreakIterator.DONE) {
        graphemes++
        val piece = text.substring(from, to)
        val parts = ArrayList<Part>()
        var i = 0
        while (i < piece.length) {
            val cp = piece.codePointAt(i)
            i += Character.charCount(cp)
            val m = mark(ucd, cp)
            if (m.invisible) invisible++
            if (m.bidi) bidi++
            if (m.looksLike != null) lookalike++
            val o = ucd.ordinal(cp)
            if (o >= 0) {
                val s = ucd.script(o)
                if (s.code != "Zyyy" && s.code != "Zinh" && s.code != "Zzzz") {
                    scripts += s.shown(language)
                    if (ucd.category(o)[0] == 'L' && s.code !in together) letters += s.code
                }
            }
            if (clusters.size < SHOWN) parts += Part(cp, m)
        }
        if (clusters.size < SHOWN) clusters += Cluster(piece, parts)
        from = to
        to = breaks.next()
    }
    val forms = listOf("NFC" to Normalizer.Form.NFC, "NFD" to Normalizer.Form.NFD, "NFKC" to Normalizer.Form.NFKC, "NFKD" to Normalizer.Form.NFKD).map { (name, form) ->
        val made = Normalizer.normalize(text, form)
        Form(name, made, made == text, made.codePointCount(0, made.length))
    }
    return Taken(clusters, graphemes, text.codePointCount(0, text.length), text.length, text.toByteArray(Charsets.UTF_8).size, scripts.toList(), letters.size > 1, invisible, bidi, lookalike, forms)
}

/** A text taken apart: every grapheme and the characters it is made of, with what cannot be seen made visible. */
@Composable
fun InspectScreen(ucd: Ucd, nav: Nav, screen: Screen.Inspect) {
    val context = LocalContext.current
    val language = language()
    Glyphs.prepare(context, ucd)
    val text = screen.text
    val taken by produceState<Taken?>(null, text, language) {
        if (text.isEmpty()) { value = null; return@produceState }
        delay(180)
        value = withContext(Dispatchers.Default) { take(ucd, text, language) }
    }
    val ink = SkUi.color(SkRole.GLYPH).toArgb()
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.inspect_title), { nav.back() }) {
            IconAction(Icons.Rounded.ContentPaste, stringResource(R.string.inspect_paste), SkRole.ICON_SHARE) {
                val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.let { screen.text = it.take(20000) }
            }
            IconAction(Icons.Rounded.ContentCopy, stringResource(R.string.copy), SkRole.ICON_SHARE, enabled = text.isNotEmpty(), explain = stringResource(R.string.tip_copy)) { copy(context, text, stringResource0(context, text)) }
            IconAction(Icons.Rounded.DeleteSweep, stringResource(R.string.search_clear), SkRole.ICON_DELETE, enabled = text.isNotEmpty()) { screen.text = "" }
        }
        SkTextField(text, { screen.text = it.take(20000) }, Modifier.padding(horizontal = 10.dp, vertical = 4.dp).heightIn(max = 140.dp), hint = stringResource(R.string.inspect_hint))
        val now = taken
        if (text.isEmpty()) { Notice(stringResource(R.string.inspect_empty)); return@Column }
        if (now == null) { Notice(stringResource(R.string.search_busy)); return@Column }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(stringResource(R.string.inspect_counts, now.graphemes, now.codePoints, now.units, now.bytes), color = SkUi.color(SkRole.TEXT_BODY), fontSize = noteSize())
                    if (now.scripts.isNotEmpty()) Text(stringResource(R.string.inspect_scripts, now.scripts.joinToString(", ")), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize())
                    if (now.mixed) Warn(stringResource(R.string.inspect_mixed, now.scripts.joinToString(", ")))
                    if (now.invisible > 0) Warn(stringResource(R.string.inspect_invisible, now.invisible))
                    if (now.bidi > 0) Warn(stringResource(R.string.inspect_bidi, now.bidi))
                    if (now.lookalike > 0) Warn(stringResource(R.string.inspect_lookalike, now.lookalike))
                    Text(stringResource(R.string.inspect_forms), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    now.forms.forEach { f ->
                        Row(Modifier.fillMaxWidth().clickable { if (f.same) copy(context, f.text, f.name) else screen.text = f.text }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Functions, null, tint = SkUi.color(if (f.same) SkRole.ICON_SHARE else SkRole.ICON_VIEW), modifier = Modifier.padding(end = 8.dp).size(18.dp))
                            Text(if (f.same) stringResource(R.string.inspect_form_same, f.name) else stringResource(R.string.inspect_form_differs, f.name, f.count),
                                color = SkUi.color(if (f.same) SkRole.LIST_SECONDARY else SkRole.LIST_PRIMARY), fontSize = noteSize())
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.LIST_DIVIDER)))
            }
            items(now.clusters) { c ->
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)) {
                    Canvas(Modifier.size(48.dp)) { drawIntoCanvas { Glyphs.drawText(it.nativeCanvas, c.text, 0f, 0f, size.width, size.height, ink, fill) } }
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        c.parts.forEach { p ->
                            val m = p.mark
                            val flags = listOfNotNull(
                                if (m.invisible) stringResource(R.string.inspect_flag_invisible) else null,
                                if (m.bidi) stringResource(R.string.inspect_flag_bidi) else null,
                                m.looksLike?.let { stringResource(R.string.inspect_flag_lookalike, it) },
                                if (m.combining) stringResource(R.string.inspect_flag_combining) else null,
                            )
                            val warns = m.invisible || m.bidi || m.looksLike != null
                            Column(Modifier.fillMaxWidth().clickable { nav.character(p.cp) }.padding(vertical = 2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(Moji.hex(p.cp), color = SkUi.color(SkRole.GLYPH_CODE), fontSize = noteSize(), fontFamily = FontFamily.Monospace, modifier = Modifier.width(76.dp))
                                    Text(if (ucd.ordinal(p.cp) >= 0) ucd.label(p.cp) else stringResource(R.string.detail_unassigned), color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = noteSize(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (flags.isNotEmpty()) Text(flags.joinToString(" · "), color = SkUi.color(if (warns) SkRole.TEXT_UNSET else SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.padding(start = 76.dp))
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.GLYPH_CELL)))
            }
            if (now.graphemes > now.clusters.size) item { Text(stringResource(R.string.inspect_more, now.clusters.size), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.padding(12.dp)) }
        }
    }
}

private fun stringResource0(context: Context, text: String): String = context.getString(R.string.count_characters, text.codePointCount(0, text.length))

@Composable
private fun Warn(text: String) {
    Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Warning, null, tint = SkUi.color(SkRole.WARNING), modifier = Modifier.padding(end = 6.dp).size(18.dp))
        Text(text, color = SkUi.color(SkRole.TEXT_UNSET), fontSize = noteSize())
    }
}
