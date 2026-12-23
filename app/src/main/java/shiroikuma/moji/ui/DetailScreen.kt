package shiroikuma.moji.ui

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.moji.Moji
import shiroikuma.moji.R
import shiroikuma.moji.Store
import shiroikuma.moji.data.Han
import shiroikuma.moji.data.Sequence
import shiroikuma.moji.data.Told
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.font.FontRef
import shiroikuma.moji.font.Fonts
import shiroikuma.moji.sk.SkFont
import shiroikuma.moji.sk.SkFonts
import shiroikuma.moji.sk.SkPill
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkSize
import shiroikuma.moji.sk.SkUi
import shiroikuma.moji.sk.m3.FilterChip

/** A font the large glyph can be drawn in. A null [typeface] is the chosen font of the characters, with its fallbacks. */
private class Face(val id: String, val label: String, val typeface: Typeface?, val ref: FontRef? = null)

/** The page of one character. */
@Composable
fun DetailScreen(ucd: Ucd, nav: Nav, screen: Screen.Detail) {
    val context = LocalContext.current
    val language = language()
    val cp = screen.codePoint
    val ordinal = ucd.ordinal(cp)
    val text = Moji.text(cp)
    val told = remember(cp) { ucd.told(cp) }
    var face by remember { mutableStateOf("") }
    Glyphs.prepare(context, ucd)
    LaunchedEffect(cp) { if (ordinal >= 0) Store.looked(cp) }

    val imported = Fonts.imported(context)
    val faces = remember(imported, SkUi.fontRevision, language) {
        listOf(Face("", context.getString(R.string.fonts_chosen), null)) +
            listOf(SkFonts.SANS, SkFonts.SERIF, SkFonts.MONOSPACE, SkFonts.CURSIVE).map { Face(it, SkFonts.label(context, it), SkFonts.typeface(context, it)) } +
            Fonts.bundled().map { Face(it.id, it.label, it.typeface, it) } + imported.map { Face(it.id, it.label, it.typeface, it) }
    }
    val current = faces.firstOrNull { it.id == face } ?: faces[0]

    fun step(by: Int) {
        val to = (if (ordinal >= 0) ordinal else ucd.ordinalAtOrAfter(cp).coerceAtMost(ucd.size - 1)) + by
        if (to in 0 until ucd.size) screen.codePoint = ucd.codePoint(to)
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(Moji.hex(cp), { nav.back() }, note = if (ordinal >= 0) ucd.label(cp) else stringResource(R.string.detail_unassigned)) {
            val kept = Store.isFavourite(cp)
            IconAction(if (kept) Icons.Rounded.Star else Icons.Rounded.StarBorder, stringResource(if (kept) R.string.favourite_remove else R.string.favourite_add), SkRole.ICON_CONTACT, explain = stringResource(R.string.tip_favourite)) { Store.toggleFavourite(cp) }
            IconAction(Icons.Rounded.PlaylistAdd, stringResource(R.string.strip_add), SkRole.ICON_SHARE, explain = stringResource(R.string.tip_strip_add)) { Store.addToStrip(text) }
            IconAction(Icons.Rounded.ContentCopy, stringResource(R.string.copy), SkRole.ICON_SHARE, explain = stringResource(R.string.tip_copy)) { copy(context, text, Moji.hex(cp)) }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            BigGlyph(ucd, cp, ordinal, current, onStep = ::step)
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(Icons.Rounded.ChevronLeft, stringResource(R.string.detail_previous), enabled = ordinal != 0, explain = stringResource(R.string.tip_step)) { step(-1) }
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TipChip(Store.metricLines, { Store.storeMetricLines(!Store.metricLines) }, stringResource(R.string.detail_metrics), stringResource(R.string.tip_metrics)) { Text(stringResource(R.string.detail_metrics)) }
                    faces.forEach { f ->
                        Spacer(Modifier.width(6.dp))
                        TipChip(f.id == current.id, { face = f.id }, f.label, stringResource(R.string.tip_font), Modifier.alpha(if (f.ref != null && !f.ref.coverage.has(cp)) 0.5f else 1f)) { Text(f.label) }
                    }
                }
                IconAction(Icons.Rounded.ChevronRight, stringResource(R.string.detail_next), enabled = ordinal != ucd.size - 1, explain = stringResource(R.string.tip_step)) { step(1) }
            }
            if (ordinal >= 0) {
                val how = when (Glyphs.kind(cp, ordinal, ucd)) {
                    Glyphs.FALLBACK -> stringResource(R.string.detail_drawn_fallback, Fonts.fallback(cp)?.label.orEmpty())
                    Glyphs.MISSING -> stringResource(R.string.detail_drawn_none)
                    Glyphs.LABEL -> stringResource(R.string.detail_no_shape)
                    else -> null
                }
                if (how != null) Text(how, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                Names(ucd, nav, cp, told, language)
                Properties(ucd, nav, cp, ordinal, told, language)
                Notations(cp, told)
                FontsSection(ucd, cp, faces, current) { face = it }
                Related(ucd, nav, cp, ordinal, told)
                LookAlikes(ucd, nav, cp, ordinal, told)
                if (ucd.hasFlag(ordinal, Ucd.FLAG_IDEOGRAPHIC)) HanSection(ucd, nav, cp)
                val notes = told.filter { it.kind == Ucd.D_NOTE }
                if (notes.isNotEmpty()) Section("notes", R.string.sec_notes, Icons.AutoMirrored.Rounded.Notes, SkRole.ICON_VIEW) {
                    notes.forEach { Text("•  " + it.text, color = SkUi.color(SkRole.TEXT_BODY), fontSize = labelSize(), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Strip()
    }
}

/**
 * The character, large. Two fingers enlarge it and move it; a tap brings it back. One finger drawn
 * sideways goes to the character before or after it.
 */
@Composable
private fun BigGlyph(ucd: Ucd, cp: Int, ordinal: Int, face: Face, onStep: (Int) -> Unit) {
    val ink = glyphInk()
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f
    val lines = SkUi.color(SkRole.METRIC_LINE)
    val density = LocalDensity.current
    var scale by remember(cp) { mutableFloatStateOf(1f) }
    var shift by remember(cp) { mutableStateOf(Offset.Zero) }
    val swipe = with(density) { 56.dp.toPx() }
    val lacks = face.ref != null && !face.ref.coverage.has(cp)
    Box(
        Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(0.dp)).pointerInput(cp) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var dx = 0f
                var dy = 0f
                var moved = false
                var two = false
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val fingers = event.changes.count { it.pressed }
                    val pan = event.calculatePan()
                    if (fingers >= 2) {
                        two = true
                        scale = (scale * event.calculateZoom()).coerceIn(1f, 8f)
                        shift += pan
                        event.changes.forEach { it.consume() }
                    } else if (scale > 1.02f) {
                        shift += pan
                        if (pan != Offset.Zero) { moved = true; event.changes.forEach { it.consume() } }
                    } else { dx += pan.x; dy += pan.y }
                } while (event.changes.any { it.pressed })
                if (scale <= 1.02f) { scale = 1f; shift = Offset.Zero }
                if (!two && !moved) {
                    if (abs(dx) > swipe && abs(dx) > abs(dy) * 1.5f) onStep(if (dx < 0) 1 else -1)
                    else if (abs(dx) < 12f && abs(dy) < 12f && scale > 1f) { scale = 1f; shift = Offset.Zero }
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = shift.x; translationY = shift.y; alpha = if (lacks) 0.38f else 1f }) {
            val canvas = drawContext.canvas.nativeCanvas
            val side = size.height
            val left = (size.width - side) / 2
            if (Store.metricLines) {
                val words = Glyphs.text(cp, ucd, ordinal)
                val at = Glyphs.lines(side, fill, face.typeface)
                val wide = Glyphs.advance(words, side, fill, face.typeface)
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                drawLine(lines, Offset(0f, at[0]), Offset(size.width, at[0]), 2f)
                drawLine(lines, Offset(0f, at[1]), Offset(size.width, at[1]), 1.5f, pathEffect = dash)
                drawLine(lines, Offset(0f, at[2]), Offset(size.width, at[2]), 1.5f, pathEffect = dash)
                drawLine(lines, Offset(size.width / 2 - wide / 2, 0f), Offset(size.width / 2 - wide / 2, side), 1.5f, pathEffect = dash)
                drawLine(lines, Offset(size.width / 2 + wide / 2, 0f), Offset(size.width / 2 + wide / 2, side), 1.5f, pathEffect = dash)
            }
            Glyphs.draw(canvas, cp, ordinal, ucd, left, 0f, side, side, ink, fill, face.typeface)
        }
        if (lacks) Text(stringResource(R.string.fonts_lacks), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = noteSize(), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
    }
}

/** A part of the page under a heading that folds; what is folded is remembered. */
@Composable
private fun Section(key: String, title: Int, icon: ImageVector, tint: SkRole, content: @Composable () -> Unit) {
    val open = Store.isOpen(key)
    Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(SkUi.color(SkRole.LIST_DIVIDER)))
    Row(Modifier.fillMaxWidth().clickable { Store.setOpen(key, !open) }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = SkUi.color(tint), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(title), color = SkUi.color(SkRole.TEXT_HEADING), fontSize = SkUi.size(SkSize.HEADING_SIZE).sp, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight, null, tint = SkUi.color(SkRole.TEXT_HEADING), modifier = Modifier.size(22.dp))
    }
    if (open) androidx.compose.runtime.CompositionLocalProvider(LocalFactIcon provides icon) { content() }
}

/** The icon the rows of the section being drawn carry, where a row names none of its own. */
private val LocalFactIcon = androidx.compose.runtime.compositionLocalOf<ImageVector> { Icons.Rounded.Label }

/**
 * A label and what it has. The icon says what the row is about, its colour what a tap does:
 * orange where it copies the value, the accent where it leads somewhere (with a ›).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Fact(label: String, value: String, mono: Boolean = false, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    if (value.isEmpty()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val side = with(density) { maxOf((SkUi.size(SkSize.NOTE_SIZE) * 1.25f).sp.toDp(), 18.dp) }
    // A long press copies the value of every row, also of one whose tap leads somewhere.
    Row(Modifier.fillMaxWidth().combinedClickable(onLongClick = { copy(context, value) }) { if (onClick != null) onClick() else copy(context, value) }.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Icon(icon ?: LocalFactIcon.current, null, tint = SkUi.color(if (onClick != null) SkRole.ICON_VIEW else SkRole.ICON_SHARE), modifier = Modifier.padding(end = 8.dp, top = 1.dp).size(side))
        Text(label, color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = noteSize(), modifier = Modifier.width(112.dp).padding(end = 8.dp, top = 2.dp))
        Text(value, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = labelSize(), fontFamily = if (mono) FontFamily.Monospace else null, modifier = Modifier.weight(1f))
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = SkUi.color(SkRole.LIST_PRIMARY), modifier = Modifier.size(20.dp))
    }
}

/** A label and several things it has, each a small pill that leads somewhere; a long press on one copies it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Links(label: String, links: List<Pair<String, () -> Unit>>, icon: ImageVector? = null) {
    if (links.isEmpty()) return
    val context = LocalContext.current
    val side = with(LocalDensity.current) { maxOf((SkUi.size(SkSize.NOTE_SIZE) * 1.25f).sp.toDp(), 18.dp) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Icon(icon ?: LocalFactIcon.current, null, tint = SkUi.color(SkRole.ICON_VIEW), modifier = Modifier.padding(end = 8.dp, top = 1.dp).size(side))
        Text(label, color = SkUi.color(SkRole.LIST_SECONDARY), fontSize = noteSize(), modifier = Modifier.width(112.dp).padding(end = 8.dp, top = 2.dp))
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            links.forEach { (words, open) -> SkPill(words, opens = true, textSize = noteSize(), onLongClick = { copy(context, words) }, onClick = open) }
        }
    }
}

@Composable
private fun Sub(text: String) {
    Text(text, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tiles(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { content() }
}

/** A row of characters under a line of words; more than [limit] of them are reached through a pill. */
@Composable
private fun Group(ucd: Ucd, nav: Nav, title: String, cps: List<Int>, limit: Int = 48) {
    if (cps.isEmpty()) return
    Sub(title)
    Tiles { cps.take(limit).forEach { other -> GlyphTile(ucd, other) { nav.character(other) } } }
    if (cps.size > limit) SkPill(stringResource(R.string.rel_more, cps.size), opens = true, modifier = Modifier.padding(start = 16.dp, top = 4.dp)) {
        nav.open(Screen.Results(title, Screen.Results.Kind.GIVEN, ordinals = cps.map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray()))
    }
}

@Composable
private fun Names(ucd: Ucd, nav: Nav, cp: Int, told: List<Told>, language: String) {
    fun all(kind: Int) = told.filter { it.kind == kind }.map { it.text }
    Section("names", R.string.sec_names, Icons.Rounded.Label, SkRole.ICON_CONTACT) {
        Fact("Unicode", ucd.name(cp).ifEmpty { ucd.label(cp) })
        val ja = all(Ucd.D_JA).joinToString("、")
        val cs = all(Ucd.D_NAME_CS).joinToString(", ")
        val en = all(Ucd.D_NAME_EN).joinToString(", ")
        Fact(stringResource(R.string.name_japanese), ja, icon = Icons.Rounded.Translate)
        Fact(stringResource(R.string.name_czech), cs, icon = Icons.Rounded.Translate)
        Fact("CLDR", en)
        Fact(stringResource(R.string.name_formal), all(Ucd.D_FORMAL).joinToString("\n") { it.substringBefore('\t') + "  (" + it.substringAfter('\t') + ")" })
        Fact(stringResource(R.string.name_alias), (all(Ucd.D_ALIAS) + all(Ucd.D_SYNONYM)).joinToString("\n"))
        Fact(stringResource(R.string.name_index), all(Ucd.D_INDEX).joinToString("\n"))
        Fact(stringResource(R.string.name_group), all(Ucd.D_SUBHEAD).joinToString("\n")) { nav.open(Screen.BlockGroups(cp, atGroup = true)) }
        val own = when (language) { "ja" -> Ucd.D_KW_JA; "cs" -> Ucd.D_KW_CS; else -> Ucd.D_KW_EN }
        val words = (all(own) + listOf(Ucd.D_KW_EN, Ucd.D_KW_JA, Ucd.D_KW_CS).filter { it != own }.flatMap { all(it) }).flatMap { it.split(" | ") }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        Links(stringResource(R.string.name_keywords), words.map { word -> word to { nav.open(Screen.Results(word, query = word)) } }, icon = Icons.Rounded.Search)
    }
}

private val categoryNames = mapOf(
    "Lu" to R.string.gc_lu, "Ll" to R.string.gc_ll, "Lt" to R.string.gc_lt, "Lm" to R.string.gc_lm, "Lo" to R.string.gc_lo, "Mn" to R.string.gc_mn, "Mc" to R.string.gc_mc,
    "Me" to R.string.gc_me, "Nd" to R.string.gc_nd, "Nl" to R.string.gc_nl, "No" to R.string.gc_no, "Pc" to R.string.gc_pc, "Pd" to R.string.gc_pd, "Ps" to R.string.gc_ps,
    "Pe" to R.string.gc_pe, "Pi" to R.string.gc_pi, "Pf" to R.string.gc_pf, "Po" to R.string.gc_po, "Sm" to R.string.gc_sm, "Sc" to R.string.gc_sc, "Sk" to R.string.gc_sk,
    "So" to R.string.gc_so, "Zs" to R.string.gc_zs, "Zl" to R.string.gc_zl, "Zp" to R.string.gc_zp, "Cc" to R.string.gc_cc, "Cf" to R.string.gc_cf,
)

internal fun categoryName(code: String): Int = categoryNames[code] ?: R.string.gc_other

private val bidiNames = mapOf(
    "L" to R.string.bidi_l, "R" to R.string.bidi_r, "AL" to R.string.bidi_al, "EN" to R.string.bidi_en, "ES" to R.string.bidi_es, "ET" to R.string.bidi_et, "AN" to R.string.bidi_an,
    "CS" to R.string.bidi_cs, "NSM" to R.string.bidi_nsm, "BN" to R.string.bidi_bn, "B" to R.string.bidi_b, "S" to R.string.bidi_s, "WS" to R.string.bidi_ws, "ON" to R.string.bidi_on,
)
private val widthNames = mapOf("N" to R.string.eaw_n, "Na" to R.string.eaw_na, "H" to R.string.eaw_h, "W" to R.string.eaw_w, "F" to R.string.eaw_f, "A" to R.string.eaw_a)

@Composable
private fun Properties(ucd: Ucd, nav: Nav, cp: Int, ordinal: Int, told: List<Told>, language: String) {
    Section("properties", R.string.sec_properties, Icons.Rounded.Tune, SkRole.ICON_CALL) {
        val block = ucd.blockOf(cp)
        if (block != null) Fact(stringResource(R.string.prop_block), block.shown(language) + "\n" + block.range(), icon = Icons.Rounded.Category) { nav.open(Screen.BlockGroups(cp, atGroup = false)) }
        val script = ucd.script(ordinal)
        Fact(stringResource(R.string.prop_script), script.shown(language) + "  (" + script.code + ")", icon = Icons.Rounded.Translate) { nav.open(Screen.Results(script.shown(language), query = "script:" + script.code)) }
        val also = told.firstOrNull { it.kind == Ucd.D_SCX }?.text.orEmpty().split(' ').filter { it.isNotEmpty() && it != script.code }
        Links(stringResource(R.string.prop_script_also), also.map { code -> (ucd.scripts.firstOrNull { it.code == code }?.shown(language) ?: code).let { name -> name to { nav.open(Screen.Results(name, query = "script:$code")) } } }, icon = Icons.Rounded.Translate)
        val category = ucd.category(ordinal)
        val categoryTitle = stringResource(categoryName(category))
        Fact(stringResource(R.string.prop_category), "$categoryTitle  ($category)") { nav.open(Screen.Results(categoryTitle, query = "cat:$category")) }
        val age = ucd.ageOf(ordinal)
        Fact(stringResource(R.string.prop_version), stringResource(R.string.version_of, age), icon = Icons.Rounded.History) { nav.open(Screen.Results("Unicode $age", query = "age:$age")) }
        val bidi = ucd.bidiClasses[ucd.bidi[ordinal].toInt() and 0xFF]
        val bidiTitle = stringResource(bidiNames[bidi] ?: R.string.bidi_control)
        Fact(stringResource(R.string.prop_bidi), "$bidiTitle  ($bidi)") { nav.open(Screen.Results("$bidiTitle ($bidi)", query = "bidi:$bidi")) }
        val width = ucd.widths[ucd.eaw[ordinal].toInt() and 0xFF]
        val widthTitle = stringResource(R.string.prop_width) + ": " + stringResource(widthNames[width] ?: R.string.eaw_n)
        Fact(stringResource(R.string.prop_width), stringResource(widthNames[width] ?: R.string.eaw_n) + "  (" + width + ")") { nav.open(Screen.Results(widthTitle, query = "eaw:$width")) }
        val ccc = ucd.ccc[ordinal].toInt() and 0xFF
        val combiningTitle = stringResource(R.string.prop_combining) + ": " + ccc
        if (ccc != 0) Fact(stringResource(R.string.prop_combining), ccc.toString()) { nav.open(Screen.Results(combiningTitle, query = "ccc:$ccc")) }
        val numeric = told.firstOrNull { it.kind == Ucd.D_NUMERIC }?.text.orEmpty()
        val numericTitle = stringResource(R.string.prop_numeric) + ": " + numeric
        Fact(stringResource(R.string.prop_numeric), numeric) { nav.open(Screen.Results(numericTitle, query = "num:$numeric")) }
        val mirroredTitle = stringResource(R.string.prop_mirrored)
        if (ucd.hasFlag(ordinal, Ucd.FLAG_MIRRORED)) Fact(mirroredTitle, stringResource(R.string.yes)) { nav.open(Screen.Results(mirroredTitle, query = "is:mirrored")) }
        val emojiTitle = stringResource(R.string.prop_emoji)
        if (ucd.hasFlag(ordinal, Ucd.FLAG_EMOJI)) Fact(emojiTitle, stringResource(if (ucd.hasFlag(ordinal, Ucd.FLAG_EMOJI_PRESENTATION)) R.string.prop_emoji_picture else R.string.prop_emoji_text)) { nav.open(Screen.Results(emojiTitle, query = "is:emoji")) }
    }
}

@Composable
private fun Notations(cp: Int, told: List<Told>) {
    Section("notations", R.string.sec_notations, Icons.Rounded.Code, SkRole.ICON_SHARE) {
        val text = Moji.text(cp)
        val hex = cp.toString(16).uppercase()
        val utf8 = text.toByteArray(Charsets.UTF_8)
        Fact(stringResource(R.string.note_code), Moji.hex(cp), true)
        Fact(stringResource(R.string.note_decimal), cp.toString(), true)
        Fact(stringResource(R.string.note_utf8), utf8.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }, true)
        Fact(stringResource(R.string.note_utf16), text.map { "%04X".format(it.code) }.joinToString(" "), true)
        val named = told.firstOrNull { it.kind == Ucd.D_ENTITY }?.text.orEmpty().split(' ').filter { it.isNotEmpty() }.joinToString("  ") { "&" + it.trimStart('&').trimEnd(';') + ";" }
        Fact(stringResource(R.string.note_html), listOf(named, "&#x$hex;", "&#$cp;").filter { it.isNotEmpty() }.joinToString("  "), true)
        Fact(stringResource(R.string.note_css), "\\$hex", true)
        Fact(stringResource(R.string.note_escape), text.map { "\\u%04X".format(it.code) }.joinToString("") + if (cp > 0xFFFF) "  \\u{$hex}" else "", true)
        Fact(stringResource(R.string.note_python), if (cp > 0xFFFF) "\\U%08X".format(cp) else "\\u%04X".format(cp), true)
        Fact(stringResource(R.string.note_url), utf8.joinToString("") { "%%%02X".format(it.toInt() and 0xFF) }, true)
        Fact(stringResource(R.string.note_latex), told.firstOrNull { it.kind == Ucd.D_LATEX }?.text.orEmpty().replace(" ", "  "), true)
    }
}

@Composable
private fun FontsSection(ucd: Ucd, cp: Int, faces: List<Face>, current: Face, onPick: (String) -> Unit) {
    val context = LocalContext.current
    Section("fonts", R.string.sec_fonts, Icons.Rounded.FontDownload, SkRole.ICON_MESSAGE) {
        Tiles {
            faces.forEach { f ->
                GlyphTile(ucd, cp, size = 64.dp, caption = f.label, typeface = f.typeface, dim = f.ref != null && !f.ref.coverage.has(cp), chosen = f.id == current.id) { onPick(f.id) }
            }
        }
        // Which of the system's font files have it: read off the files themselves, once, off the main thread.
        val system by produceState<List<FontRef>?>(null, cp) { value = withContext(Dispatchers.Default) { Fonts.systemFontsWith(context, cp) } }
        Sub(stringResource(R.string.fonts_system_with))
        val found = system
        when {
            android.os.Build.VERSION.SDK_INT < 29 -> Note(stringResource(R.string.fonts_system_unknown))
            found == null -> Note(stringResource(R.string.fonts_system_reading))
            found.isEmpty() -> Note(stringResource(R.string.fonts_system_none))
            else -> {
                Tiles { found.take(24).forEach { f -> GlyphTile(ucd, cp, size = 64.dp, caption = f.label, typeface = f.typeface) { copy(context, f.label) } } }
                if (found.size > 24) Note(found.drop(24).joinToString(", ") { it.label })
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp))
}

@Composable
private fun Related(ucd: Ucd, nav: Nav, cp: Int, ordinal: Int, told: List<Told>) {
    fun list(kind: Int): List<Int> = told.filter { it.kind == kind }.flatMap { Ucd.codePoints(it.text).toList() }.filter { it != cp }.distinct()
    Section("related", R.string.sec_related, Icons.Rounded.AccountTree, SkRole.ICON_BLOCK) {
        var any = false
        val xref = list(Ucd.D_XREF)
        if (xref.isNotEmpty()) { any = true; Group(ucd, nav, stringResource(R.string.rel_xref), xref) }
        told.firstOrNull { it.kind == Ucd.D_DECOMP }?.let { d ->
            val tag = d.text.substringBefore(' ').takeIf { it.startsWith("<") }
            val parts = Ucd.codePoints(if (tag != null) d.text.substringAfter(' ') else d.text).toList()
            if (parts.isNotEmpty()) { any = true; Group(ucd, nav, if (tag != null) stringResource(R.string.rel_decomposes_as, tag.trim('<', '>')) else stringResource(R.string.rel_decomposes), parts) }
        }
        told.firstOrNull { it.kind == Ucd.D_CASE }?.let { c ->
            val forms = c.text.split('\t').flatMap { Ucd.codePoints(it).toList() }.filter { it != cp }.distinct()
            if (forms.isNotEmpty()) { any = true; Group(ucd, nav, stringResource(R.string.rel_case), forms) }
        }
        val composes = list(Ucd.D_COMPOSES)
        if (composes.isNotEmpty()) { any = true; Group(ucd, nav, stringResource(R.string.rel_composes), composes, limit = 32) }
        val variants = told.filter { it.kind == Ucd.D_VARIANT }
        if (variants.isNotEmpty()) {
            any = true
            Sub(stringResource(R.string.rel_variants))
            val context = LocalContext.current
            Tiles {
                variants.forEach { v ->
                    val selector = v.text.substringBefore('\t').toIntOrNull(16) ?: return@forEach
                    val words = Moji.text(cp) + Moji.text(selector)
                    TextTile(words, Glyphs.label(selector, ucd), size = 64.dp) { copy(context, words, Moji.hex(cp) + " " + Moji.hex(selector)) }
                }
            }
            variants.forEach { v -> Note(Glyphs.label(v.text.substringBefore('\t').toIntOrNull(16) ?: 0, ucd) + "  " + v.text.substringAfter('\t')) }
        }
        val sequences by produceState<List<Sequence>>(emptyList(), cp) { value = withContext(Dispatchers.Default) { ucd.sequences.filter { cp in it.codePoints }.take(60) } }
        if (sequences.isNotEmpty()) {
            any = true
            Sub(stringResource(R.string.rel_sequences))
            val context = LocalContext.current
            Tiles { sequences.forEach { s -> TextTile(s.text, s.name.lowercase(), size = 64.dp) { nav.open(Screen.Inspect(s.text)) } } }
        }
        if (!any) Note(stringResource(R.string.rel_none))
        val around = (maxOf(0, ordinal - 8)..minOf(ucd.size - 1, ordinal + 8)).filter { it != ordinal }.map { ucd.codePoint(it) }
        Group(ucd, nav, stringResource(R.string.rel_neighbours), around)
    }
}

/** The characters easily taken for this one. A tap lays one over this character, in two colours. */
@Composable
private fun LookAlikes(ucd: Ucd, nav: Nav, cp: Int, ordinal: Int, told: List<Told>) {
    val others = remember(cp) {
        // Latin, Greek and Cyrillic first: those are the ones met in a name or an address.
        val first = setOf("Latn", "Grek", "Cyrl", "Zyyy")
        told.filter { it.kind == Ucd.D_LOOKALIKE }.flatMap { Ucd.codePoints(it.text).toList() }.filter { it != cp }.distinct()
            .sortedBy { o -> ucd.ordinal(o).let { if (it >= 0 && ucd.script(it).code in first) 0 else 1 } }
    }
    if (others.isEmpty()) return
    Section("lookalikes", R.string.sec_lookalikes, Icons.Rounded.Visibility, SkRole.ICON_DELETE) {
        var picked by remember(cp) { mutableIntStateOf(others[0]) }
        Note(stringResource(R.string.look_note) + " " + stringResource(R.string.look_tap))
        Tiles { others.take(80).forEach { o -> GlyphTile(ucd, o, chosen = o == picked, onLongClick = { nav.character(o) }) { picked = o } } }
        Sub(stringResource(R.string.look_compare))
        val one = SkUi.color(SkRole.COMPARE_FIRST)
        val two = SkUi.color(SkRole.COMPARE_SECOND)
        val ink = glyphInk()
        val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f
        val other = ucd.ordinal(picked)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(132.dp).border(1.dp, SkUi.color(SkRole.GLYPH_CELL), RoundedCornerShape(8.dp))) {
                val canvas = drawContext.canvas.nativeCanvas
                Glyphs.draw(canvas, cp, ordinal, ucd, 0f, 0f, size.width, size.height, ink, fill, color = one.copy(alpha = 0.85f).toArgb())
                Glyphs.draw(canvas, picked, other, ucd, 0f, 0f, size.width, size.height, ink, fill, color = two.copy(alpha = 0.7f).toArgb())
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(Moji.hex(cp) + "  " + ucd.label(cp), color = one, fontSize = noteSize(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(Moji.hex(picked) + "  " + ucd.label(picked), color = two, fontSize = noteSize(), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                SkPill(stringResource(R.string.open_page), opens = true) { nav.character(picked) }
            }
        }
    }
}

@Composable
private fun HanSection(ucd: Ucd, nav: Nav, cp: Int) {
    val han by produceState<Han?>(null) { value = withContext(Dispatchers.Default) { Moji.han() } }
    val data = han ?: return
    if (!data.has(cp)) return
    Section("han", R.string.sec_han, Icons.Rounded.Translate, SkRole.ICON_CONTACT) {
        val number = data.radicalOf(cp)
        val radical = data.radicals.firstOrNull { it.number == number }
        if (radical != null) Fact(stringResource(R.string.han_radical), stringResource(R.string.han_radical_value, number, Moji.text(radical.ideograph), data.residualOf(cp))) { nav.open(Screen.HanLookup(number)) }
        val strokes = data.strokesOf(cp)
        val strokesTitle = stringResource(R.string.han_strokes) + ": " + strokes
        if (strokes > 0) Fact(stringResource(R.string.han_strokes), strokes.toString()) { nav.open(Screen.Results(strokesTitle, query = "strokes:$strokes")) }
        val grade = data.gradeOf(cp)
        val gradeTitle = when (grade) { in 1..6 -> stringResource(R.string.han_grade_year, grade); 8 -> stringResource(R.string.han_grade_joyo); 9 -> stringResource(R.string.han_grade_jinmei); else -> "" }
        Fact(stringResource(R.string.han_grade), gradeTitle) { nav.open(Screen.Results(gradeTitle, query = "grade:$grade")) }
        Fact(stringResource(R.string.han_meaning), data.definition(cp))
        data.readings(cp)?.let { r ->
            Fact(stringResource(R.string.han_on), r.on.replace(" ", "、"))
            Fact(stringResource(R.string.han_kun), r.kun.replace(" ", "、"))
            if (r.on.isEmpty() && r.kun.isEmpty()) Fact(stringResource(R.string.han_japanese), r.kana.replace(" ", "、"))
            Fact(stringResource(R.string.han_mandarin), r.mandarin)
            Fact(stringResource(R.string.han_cantonese), r.cantonese)
            Fact(stringResource(R.string.han_korean), r.hangul)
            Fact(stringResource(R.string.han_vietnamese), r.vietnamese)
        }
        val titles = mapOf('S' to R.string.han_var_s, 'T' to R.string.han_var_t, 'M' to R.string.han_var_m, 'P' to R.string.han_var_p, 'Z' to R.string.han_var_z, 'N' to R.string.han_var_n, 'O' to R.string.han_var_o, 'X' to R.string.han_var_x)
        data.variants(cp).forEach { (kind, cps) -> Group(ucd, nav, stringResource(titles[kind] ?: R.string.han_var_m), cps.filter { it != cp && ucd.ordinal(it) >= 0 }) }
    }
}
