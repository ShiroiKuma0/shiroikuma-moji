package shiroikuma.moji.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import shiroikuma.moji.sk.SkDialog
import shiroikuma.moji.sk.SkPill
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shiroikuma.moji.Moji
import shiroikuma.moji.R
import shiroikuma.moji.data.Block
import shiroikuma.moji.data.Script
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkSize
import shiroikuma.moji.sk.SkToast
import shiroikuma.moji.sk.SkUi
import shiroikuma.moji.sk.skIconFrame

internal fun labelSize() = SkUi.size(SkSize.LABEL_SIZE).sp
internal fun noteSize() = SkUi.size(SkSize.NOTE_SIZE).sp

/** The language the app is shown in: "ja", "cs", or anything else for English. */
@Composable
internal fun language(): String = LocalConfiguration.current.locales[0].language

internal fun Block.shown(language: String): String = when { language == "ja" && nameJa.isNotEmpty() -> nameJa; language == "cs" && nameCs.isNotEmpty() -> nameCs; else -> name }
internal fun Block.other(language: String): String = listOf(name, nameJa, nameCs).filter { it.isNotEmpty() && it != shown(language) }.joinToString(" · ")
internal fun Block.range(): String = first.toString(16).uppercase().padStart(4, '0') + "–" + last.toString(16).uppercase().padStart(4, '0')
internal fun Script.shown(language: String): String = when (language) { "ja" -> nameJa.ifEmpty { name }; "cs" -> nameCs.ifEmpty { name }; else -> name }

internal fun copy(context: Context, text: String, shown: String = text) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("", text))
    SkToast.show(context.getString(R.string.copied, shown))
}

internal fun share(context: Context, text: String) {
    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
}

/** The bar a screen opens with: the way back, the title, and the screen's own actions at the right. */
@Composable
internal fun TopBar(title: String, onBack: (() -> Unit)?, note: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(SkUi.color(SkRole.BAR_TOP_GROUND)).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconAction(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.sk_back), explain = stringResource(R.string.tip_back), onClick = onBack)
            Spacer(Modifier.width(6.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = SkUi.color(SkRole.BAR_TOP_TITLE), fontSize = SkUi.size(SkSize.HEADING_SIZE).sp, fontWeight = FontWeight(SkUi.size(SkSize.HEADING_WEIGHT)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!note.isNullOrEmpty()) Text(note, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

/**
 * A round outlined button that carries only an icon. A long press says what it is: a dialog with
 * its name and, where there is more to say, [explain] — unless [onLongClick] gives it another use.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun IconAction(icon: ImageVector, description: String, tint: SkRole = SkRole.ICON_BUTTON, enabled: Boolean = true, explain: String? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    var told by remember { mutableStateOf(false) }
    Icon(icon, description, tint = SkUi.color(tint),
        modifier = Modifier.alpha(if (enabled) 1f else 0.38f).skIconFrame().clip(CircleShape)
            .combinedClickable(onLongClick = { if (onLongClick != null) onLongClick() else told = true }, onClick = { if (enabled) onClick() }).padding(9.dp).size(22.dp))
    if (told) SkDialog({ told = false }, title = description, icon = icon, iconTint = SkUi.color(tint), buttons = { SkPill(stringResource(R.string.close), main = true) { told = false } }) {
        if (explain != null) Text(explain, fontSize = labelSize())
    }
}

/** A chip that is on or off; a long press says what it is for. */
@Composable
internal fun TipChip(selected: Boolean, onClick: () -> Unit, title: String, explain: String, modifier: Modifier = Modifier, leadingIcon: @Composable (() -> Unit)? = null, label: @Composable () -> Unit) {
    var told by remember { mutableStateOf(false) }
    shiroikuma.moji.sk.m3.FilterChip(selected, onClick, label, modifier, leadingIcon = leadingIcon, onLongClick = { told = true })
    if (told) SkDialog({ told = false }, title = title, buttons = { SkPill(stringResource(R.string.close), main = true) { told = false } }) { Text(explain, fontSize = labelSize()) }
}

/** A field to search in: the magnifier, the words, and a ✕ that empties it once it holds any. */
@Composable
internal fun SearchField(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, warns: Boolean = false, onFocus: (Boolean) -> Unit = {},
    /** How many were found, and of how many — the count the filter look puts into the field; null leaves it out. */
    found: String? = null, total: String? = null, clears: Boolean = value.isNotEmpty(), onClear: () -> Unit = { onChange("") }, onDone: () -> Unit = {},
) {
    val shape = RoundedCornerShape(50)
    val focus = LocalFocusManager.current
    Row(
        modifier.border(SkUi.dp(SkSize.PILL_REGULAR).coerceAtLeast(0.5.dp), SkUi.color(if (warns) SkRole.WARNING else SkRole.FIELD_FRAME), shape).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = SkUi.color(SkRole.FIELD_FRAME), modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 10.dp)) {
            if (value.isEmpty()) Text(hint, color = SkUi.color(SkRole.TEXT_NOTE), fontSize = labelSize(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().onFocusChanged { onFocus(it.isFocused) }, singleLine = true,
                textStyle = TextStyle(color = SkUi.color(SkRole.FIELD_TEXT), fontSize = labelSize()),
                cursorBrush = SolidColor(SkUi.color(SkRole.FIELD_CURSOR)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onDone() }),
            )
        }
        if (found != null) Text(found, color = SkUi.color(SkRole.FILTER_COUNT), fontSize = labelSize(), fontWeight = FontWeight.Bold, maxLines = 1)
        if (total != null) Text((if (found != null) " / " else "") + total, color = SkUi.color(SkRole.FILTER_COUNT).copy(alpha = 0.6f), fontSize = noteSize(), maxLines = 1)
        if (clears) Icon(Icons.Rounded.Close, stringResource(R.string.search_clear), tint = SkUi.color(SkRole.ICON_BUTTON),
            modifier = Modifier.clip(CircleShape).clickable(onClick = onClear).padding(8.dp).size(20.dp))
        else Spacer(Modifier.width(8.dp))
    }
}

/** A line of text in the middle of an otherwise empty screen. */
@Composable
fun Notice(text: String, warns: Boolean = false) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = SkUi.color(if (warns) SkRole.TEXT_UNSET else SkRole.TEXT_NOTE), fontSize = labelSize(), textAlign = TextAlign.Center)
    }
}

@Composable
internal fun glyphInk(): GlyphInk = GlyphInk(SkUi.color(SkRole.GLYPH).toArgb(), SkUi.color(SkRole.GLYPH_FALLBACK).toArgb(), SkUi.color(SkRole.GLYPH_CODE).toArgb())

/** A character in a small framed box with a line under it — its code point, unless [caption] says otherwise. A tap opens it. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun GlyphTile(
    ucd: Ucd, cp: Int, size: Dp = 56.dp, caption: String? = Moji.hex(cp).substring(2), typeface: android.graphics.Typeface? = null,
    dim: Boolean = false, chosen: Boolean = false, onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val ink = glyphInk()
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f
    val ordinal = ucd.ordinal(cp)
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.padding(2.dp).alpha(if (dim) 0.38f else 1f).clip(shape).background(if (chosen) SkUi.color(SkRole.SELECTED_GROUND) else SkUi.color(SkRole.CARD_GROUND))
            .border(if (chosen) 2.dp else 1.dp, SkUi.color(if (chosen) SkRole.CARD_FRAME else SkRole.GLYPH_CELL), shape)
            .combinedClickable(onLongClick = onLongClick, onClick = onClick).padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(size)) { drawIntoCanvas { Glyphs.draw(it.nativeCanvas, cp, ordinal, ucd, 0f, 0f, this.size.width, this.size.height, ink, fill, typeface) } }
        if (caption != null) Text(caption, color = SkUi.color(SkRole.GLYPH_CODE), fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.width(size))
    }
}

/** A sequence of characters drawn as one, in the same box as [GlyphTile]. */
@Composable
internal fun TextTile(words: String, caption: String?, size: Dp = 56.dp, onClick: () -> Unit) {
    val ink = SkUi.color(SkRole.GLYPH).toArgb()
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.padding(2.dp).clip(shape).background(SkUi.color(SkRole.CARD_GROUND)).border(1.dp, SkUi.color(SkRole.GLYPH_CELL), shape).clickable(onClick = onClick).padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(size)) { drawIntoCanvas { Glyphs.drawText(it.nativeCanvas, words, 0f, 0f, this.size.width, this.size.height, ink, fill) } }
        if (caption != null) Text(caption, color = SkUi.color(SkRole.GLYPH_CODE), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.width(size))
    }
}

/** What the "Characters" section of the UI page shows above its rows: a block heading and a line of cells, one of them drawn by the fallback font. */
@Composable
fun GlyphsPreview() {
    val ucd = Moji.ucd ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    Glyphs.prepare(context, ucd)
    val ink = glyphInk()
    val fill = SkUi.size(SkSize.GLYPH_FILL) / 100f
    val line = SkUi.color(SkRole.GLYPH_CELL)
    val lineWidth = SkUi.dp(SkSize.GLYPH_CELL_LINE)
    // A letter, a kanji, an arrow, a blank, and two that no system font is likely to have.
    val shown = listOf(0x41, 0x6587, 0x2190, 0xA0, 0x1F000 + 0xB00, 0x16D40).filter { ucd.ordinal(it) >= 0 }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().background(SkUi.color(SkRole.BLOCK_GROUND)).padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(ucd.blocks.first().name, color = SkUi.color(SkRole.BLOCK_HEADING), fontSize = labelSize(), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(ucd.blocks.first().range(), color = SkUi.color(SkRole.GLYPH_CODE), fontSize = noteSize(), fontFamily = FontFamily.Monospace)
        }
        Row {
            shown.forEach { cp ->
                Column(Modifier.border(lineWidth, line), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(52.dp)) { drawIntoCanvas { Glyphs.draw(it.nativeCanvas, cp, ucd.ordinal(cp), ucd, 0f, 0f, size.width, size.height, ink, fill) } }
                    Text(cp.toString(16).uppercase().padStart(4, '0'), color = SkUi.color(SkRole.GLYPH_CODE), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
