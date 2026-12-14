package shiroikuma.moji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import shiroikuma.moji.Moji
import shiroikuma.moji.R
import shiroikuma.moji.Store
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.sk.SkDialog
import shiroikuma.moji.sk.SkFont
import shiroikuma.moji.sk.SkFonts
import shiroikuma.moji.sk.SkMenu
import shiroikuma.moji.sk.SkMenuDivider
import shiroikuma.moji.sk.SkMenuHeader
import shiroikuma.moji.sk.SkMenuItem
import shiroikuma.moji.sk.SkPill
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkTextField
import shiroikuma.moji.sk.SkToast
import shiroikuma.moji.sk.SkUi

private fun textOf(list: List<Int>): String = buildString { list.forEach { appendCodePoint(it) } }
private fun codePointsOf(ucd: Ucd, text: String): List<Int> = text.codePoints().toArray().filter { !Character.isWhitespace(it) && ucd.ordinal(it) >= 0 }.distinct()

/** The named lists of characters, with the favourites at their head. */
@Composable
fun CollectionsScreen(ucd: Ucd, nav: Nav) {
    val context = LocalContext.current
    var making by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<String?>(null) }
    val family = SkFonts.family(context, SkUi.font(SkFont.GLYPH))

    @Composable
    fun line(icon: ImageVector, tint: SkRole, name: String, list: List<Int>, more: Boolean, open: () -> Unit) {
        Box {
            Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = SkUi.color(tint), modifier = Modifier.padding(end = 10.dp).size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text(name + "  ·  " + list.size, color = SkUi.color(SkRole.LIST_PRIMARY), fontSize = labelSize(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (list.isNotEmpty()) Text(textOf(list.take(24)), color = SkUi.color(SkRole.GLYPH), fontSize = labelSize(), fontFamily = family, maxLines = 1, overflow = TextOverflow.Clip)
                }
                if (more) IconAction(Icons.Rounded.MoreVert, stringResource(R.string.menu)) { menu = name }
                else Icon(Icons.Rounded.ChevronRight, null, tint = SkUi.color(SkRole.LIST_PRIMARY), modifier = Modifier.padding(end = 10.dp).size(20.dp))
            }
            if (more && menu == name) Box(Modifier.align(Alignment.TopEnd)) {
                SkMenu(true, { menu = null }) {
                    SkMenuHeader(name)
                    SkMenuItem(stringResource(R.string.collections_rename), { menu = null; renaming = name }, icon = Icons.Rounded.Edit, opens = true)
                    SkMenuItem(stringResource(R.string.collections_copy), { menu = null; copy(context, textOf(list), name) }, icon = Icons.Rounded.ContentCopy, tint = SkRole.ICON_SHARE, enabled = list.isNotEmpty())
                    SkMenuItem(stringResource(R.string.share), { menu = null; share(context, name + "\n" + textOf(list)) }, icon = Icons.Rounded.Share, tint = SkRole.ICON_SHARE, opens = true, enabled = list.isNotEmpty())
                    SkMenuDivider()
                    SkMenuItem(stringResource(R.string.collections_delete), { menu = null; deleting = name }, icon = Icons.Rounded.Delete, destructive = true)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SkUi.color(SkRole.GLYPH_CELL)))
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.collections_title), { nav.back() }) { IconAction(Icons.Rounded.Add, stringResource(R.string.collections_new), SkRole.ICON_CALL) { making = true } }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            line(Icons.Rounded.Star, SkRole.ICON_SHARE, stringResource(R.string.menu_favourites), Store.favourites, false) { nav.open(Screen.Results(context.getString(R.string.menu_favourites), Screen.Results.Kind.FAVOURITES)) }
            Store.collections.forEach { (name, list) -> line(Icons.Rounded.CollectionsBookmark, SkRole.ICON_CONTACT, name, list, true) { nav.open(Screen.Results(name, Screen.Results.Kind.COLLECTION, query = name)) } }
            if (Store.collections.isEmpty()) Text(stringResource(R.string.collections_empty), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.padding(16.dp))
        }
    }

    if (making) NameDialog(stringResource(R.string.collections_new), "", true, stringResource(R.string.collections_create), { making = false }) { name, chars ->
        Store.putCollection(name, codePointsOf(ucd, chars))
    }
    renaming?.let { old -> NameDialog(stringResource(R.string.collections_rename), old, false, stringResource(R.string.collections_rename), { renaming = null }) { name, _ -> name == old || Store.renameCollection(old, name) } }
    deleting?.let { name ->
        SkDialog({ deleting = null }, title = stringResource(R.string.collections_delete), icon = Icons.Rounded.Delete, warns = true, buttons = {
            SkPill(stringResource(R.string.sk_cancel)) { deleting = null }
            Spacer(Modifier.size(8.dp))
            SkPill(stringResource(R.string.collections_delete), main = true, destructive = true) { Store.deleteCollection(name); deleting = null }
        }) { Text(stringResource(R.string.collections_delete_ask, name, Store.collections[name]?.size ?: 0), fontSize = labelSize()) }
    }
}

/** Asks for the name of a collection — and, for a new one, for the characters it starts with. [done] says whether the name was taken in. */
@Composable
private fun NameDialog(title: String, first: String, withCharacters: Boolean, action: String, onDismiss: () -> Unit, done: (String, String) -> Boolean) {
    var name by remember { mutableStateOf(first) }
    var chars by remember { mutableStateOf("") }
    SkDialog(onDismiss, title = title, icon = Icons.Rounded.CollectionsBookmark, buttons = {
        SkPill(stringResource(R.string.sk_cancel), onClick = onDismiss)
        Spacer(Modifier.size(8.dp))
        val context = LocalContext.current
        SkPill(action, main = true, enabled = name.isNotBlank()) { if (done(name, chars)) onDismiss() else SkToast.show(context.getString(R.string.collections_taken)) }
    }) {
        SkTextField(name, { name = it }, singleLine = true, hint = stringResource(R.string.collections_name))
        if (withCharacters) SkTextField(chars, { chars = it }, Modifier.padding(top = 8.dp), hint = stringResource(R.string.collections_chars))
    }
}

/** Where to put a character: one of the collections, or a new one made on the spot. */
@Composable
fun CollectionPickDialog(ucd: Ucd, nav: Nav) {
    val cp = nav.addToCollection ?: return
    val context = LocalContext.current
    var name by remember(cp) { mutableStateOf("") }
    fun close() { nav.addToCollection = null }
    SkDialog(::close, title = stringResource(R.string.collections_add), icon = Icons.Rounded.CollectionsBookmark, iconTint = SkUi.color(SkRole.ICON_CONTACT), buttons = { SkPill(stringResource(R.string.sk_cancel), onClick = ::close) }) {
        Text(Moji.hex(cp) + "  " + ucd.label(cp), fontSize = noteSize(), fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 6.dp))
        Store.collections.forEach { (n, list) ->
            SkPill(n + "  ·  " + list.size, fillWidth = true, icon = Icons.Rounded.CollectionsBookmark, iconTint = SkUi.color(SkRole.ICON_CONTACT), enabled = cp !in list, modifier = Modifier.padding(vertical = 2.dp)) {
                Store.addTo(n, cp); SkToast.show(context.getString(R.string.collections_added, n)); close()
            }
        }
        SkTextField(name, { name = it }, Modifier.padding(top = 8.dp), singleLine = true, hint = stringResource(R.string.collections_new))
        SkPill(stringResource(R.string.collections_create), main = true, icon = Icons.Rounded.Add, iconTint = SkUi.color(SkRole.ICON_CALL), enabled = name.isNotBlank(), modifier = Modifier.padding(top = 6.dp)) {
            if (Store.putCollection(name, listOf(cp))) { SkToast.show(context.getString(R.string.collections_added, name.trim())); close() } else SkToast.show(context.getString(R.string.collections_taken))
        }
    }
}
