package shiroikuma.moji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BorderClear
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import shiroikuma.moji.Moji
import shiroikuma.moji.R
import shiroikuma.moji.Store
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.diag.Diag
import shiroikuma.moji.sk.FilterDragLayer
import shiroikuma.moji.sk.FilterFoldUnder
import shiroikuma.moji.sk.FilterRow
import shiroikuma.moji.sk.FilterShareBar
import shiroikuma.moji.sk.rememberFilterHead
import shiroikuma.moji.sk.SkDialog
import shiroikuma.moji.sk.SkFont
import shiroikuma.moji.sk.SkFonts
import shiroikuma.moji.sk.SkMenu
import shiroikuma.moji.sk.SkMenuDivider
import shiroikuma.moji.sk.SkMenuHeader
import shiroikuma.moji.sk.SkMenuItem
import shiroikuma.moji.sk.SkMenuToggle
import shiroikuma.moji.sk.SkPill
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkUi
import shiroikuma.moji.sk.m3.FilterChip

/** The first screen: the search, and under it every character in its blocks — or what the search found. */
@Composable
fun MainScreen(ucd: Ucd, nav: Nav, screen: Screen.Main) {
    val context = LocalContext.current
    val language = language()
    var hits by remember { mutableStateOf<Narrowed?>(null) }
    var whole by remember { mutableStateOf<Narrowed?>(null) }
    val head = rememberFilterHead("main", MAIN_PINS)
    var busy by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    var topBlock by remember { mutableIntStateOf(ucd.blockIndexOfOrdinal(maxOf(0, ucd.ordinalAtOrAfter(Store.lastCodePoint).coerceAtMost(ucd.size - 1)))) }
    val found = remember(hits) { LazyListState() }

    LaunchedEffect(Unit) { if (screen.jump == null && screen.grid.firstVisibleItemIndex == 0) screen.jump = GridJump(section = topBlock) }
    // Asked for: words, a filter, or a kind. Otherwise the grid shows every character in its blocks.
    val active = screen.query.isNotBlank() || screen.filters.isNotEmpty() || screen.kind != null
    LaunchedEffect(Unit) { whole = withContext(Dispatchers.Default) { narrow(context, ucd, null, null, emptyList(), null, SORT_NEAREST) { isActive } } }
    LaunchedEffect(screen.query, Store.regex, SkUi.fontRevision, screen.filters, screen.kind, screen.sort) {
        val query = screen.query
        if (!active) { hits = null; busy = false; return@LaunchedEffect }
        delay(140)
        busy = true
        val begun = System.nanoTime()
        val filters = screen.filters; val kind = screen.kind; val sort = screen.sort
        val result = withContext(Dispatchers.Default) {
            val found = if (query.isBlank()) null else Moji.search.search(query, Store.regex) { isActive }
            narrow(context, ucd, found?.ordinals, found?.error, filters, kind, sort) { isActive }
        }
        Diag.trace(context, "search “$query”" + (if (Store.regex) " (regex)" else "") + " ${filters.joinToString(" ")} ${kind.orEmpty()}: ${result.ordinals.size} in ${(System.nanoTime() - begun) / 1_000_000} ms")
        hits = result
        busy = false
    }

    val all = Store.showUnassigned
    val blocks = remember(ucd, language, all) {
        ucd.blocks.map { if (all) GridSection(it.shown(language), it.range(), it.first, it.last - it.first + 1, ucd::ordinal) else GridSection(it.shown(language), it.range(), it.firstOrdinal, it.count) }
    }
    // The other kind of sections counts its rows otherwise: the grid goes back to the block it was at.
    LaunchedEffect(all) { if (screen.grid.firstVisibleItemIndex > 0) screen.jump = GridJump(section = topBlock) }
    var searching by remember { mutableStateOf(false) }
    // A search that was looked at is remembered, also when nothing in it was opened.
    LaunchedEffect(screen.query, hits) {
        val seen = hits
        if (screen.query.isNotBlank() && seen != null && seen.error == null && seen.ordinals.isNotEmpty()) { delay(1500); Store.searched(screen.query) }
    }
    val results = remember(hits) { hits?.let { listOf(GridSection(null, null, it.ordinals)) } }

    // The filter look: the kinds on the share bar, the lines of the fold-under, and what is on as tokens.
    val counted = if (active) hits else whole
    val typed = typedFilters(screen.query, Store.regex)
    val groups = mainFilterGroups(context, ucd, language, whole, counted, screen.filters, screen.kind, screen.sort,
        onKind = { screen.kind = it }, onFilter = { screen.filters = toggled(screen.filters, it) }, onSort = { screen.sort = it })
    val tokens = mainTokens(context, groups, screen.sort, typed) { term -> screen.query = screen.query.trim().split(Regex("\\s+")).filter { it != term }.joinToString(" ") }
    val clearFilters = {
        screen.filters = emptyList(); screen.kind = null; screen.sort = SORT_NEAREST
        if (typed.isNotEmpty()) screen.query = screen.query.trim().split(Regex("\\s+")).filter { it !in typed }.joinToString(" ")
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(SkUi.color(SkRole.BAR_TOP_GROUND)).padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                screen.query, { screen.query = it }, stringResource(R.string.search_hint), Modifier.weight(1f), warns = hits?.error != null && hits?.error != "han", onFocus = { searching = it },
                found = if (!active) null else if (hits == null || busy) "…" else grouped(hits!!.ordinals.size), total = grouped(ucd.size),
                clears = active || screen.sort != SORT_NEAREST, onClear = { screen.query = ""; clearFilters() },
            ) { Store.searched(screen.query) }
            Spacer(Modifier.width(6.dp))
            TipChip(Store.regex, { Store.storeRegex(!Store.regex) }, stringResource(R.string.search_regex), stringResource(R.string.tip_regex)) { Text(".*", fontFamily = FontFamily.Monospace) }
            Box {
                IconAction(Icons.Rounded.MoreVert, stringResource(R.string.menu), onLongClick = { nav.open(Screen.Ui) }) { menu = true }
                SkMenu(menu, { menu = false }) {
                    SkMenuItem(stringResource(R.string.menu_index), { menu = false; nav.open(Screen.Index()) }, icon = Icons.Rounded.Category, opens = true)
                    SkMenuItem(stringResource(R.string.menu_han), { menu = false; nav.open(Screen.HanLookup()) }, icon = Icons.Rounded.Translate, tint = SkRole.ICON_CONTACT, opens = true)
                    SkMenuItem(stringResource(R.string.menu_fonts), { menu = false; nav.open(Screen.Coverage()) }, icon = Icons.Rounded.FontDownload, tint = SkRole.ICON_MESSAGE, opens = true)
                    SkMenuItem(stringResource(R.string.menu_draw), { menu = false; nav.open(Screen.Draw) }, icon = Icons.Rounded.Draw, tint = SkRole.ICON_CALL, opens = true)
                    SkMenuItem(stringResource(R.string.menu_inspect), { menu = false; nav.open(Screen.Inspect()) }, icon = Icons.Rounded.ManageSearch, tint = SkRole.ICON_SHARE, opens = true)
                    SkMenuItem(stringResource(R.string.menu_sequences), { menu = false; nav.open(Screen.Sequences()) }, icon = Icons.Rounded.EmojiEmotions, tint = SkRole.ICON_BLOCK, opens = true)
                    SkMenuDivider()
                    SkMenuItem(stringResource(R.string.menu_collections), { menu = false; nav.open(Screen.Collections) }, icon = Icons.Rounded.CollectionsBookmark, tint = SkRole.ICON_CONTACT, opens = true)
                    SkMenuItem(stringResource(R.string.menu_favourites), { menu = false; nav.open(Screen.Results(context.getString(R.string.menu_favourites), Screen.Results.Kind.FAVOURITES)) }, icon = Icons.Rounded.Star, tint = SkRole.ICON_SHARE, opens = true)
                    SkMenuItem(stringResource(R.string.menu_recent), { menu = false; nav.open(Screen.Results(context.getString(R.string.menu_recent), Screen.Results.Kind.RECENT)) }, icon = Icons.Rounded.History, tint = SkRole.ICON_CALL, opens = true)
                    SkMenuDivider()
                    SkMenuToggle(stringResource(R.string.menu_codes), Store.showCodes, { Store.storeShowCodes(it) }, icon = Icons.Rounded.Tag)
                    SkMenuToggle(stringResource(R.string.menu_unassigned), Store.showUnassigned, { Store.storeShowUnassigned(it) }, icon = Icons.Rounded.BorderClear)
                    SkMenuToggle(stringResource(R.string.menu_names), Store.listResults, { Store.storeListResults(it) }, icon = Icons.Rounded.ViewList)
                    SkMenuDivider()
                    SkMenuItem(stringResource(R.string.menu_help), { menu = false; help = true }, icon = Icons.AutoMirrored.Rounded.HelpOutline, opens = true)
                    SkMenuItem(stringResource(R.string.sk_ui_title), { menu = false; nav.open(Screen.Ui) }, icon = Icons.Rounded.Palette, opens = true)
                }
            }
        }
        FilterShareBar(kindStates(context, counted), screen.kind, { screen.kind = it }, Modifier.padding(horizontal = 12.dp))
        // What was searched for before, at hand as soon as the field is entered: a tap searches for it again.
        if (searching && screen.query.isEmpty() && Store.searches.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Store.searches.forEach { q ->
                    // A row that scrolls has no width to share out, and the label of a pill takes its share:
                    // each pill gets a width of its own to fit into.
                    Box(Modifier.padding(end = 6.dp).widthIn(max = 280.dp)) {
                        SkPill(q, icon = Icons.Rounded.History, iconTint = SkUi.color(SkRole.ICON_CALL)) { screen.query = q }
                    }
                }
            }
        }
        val now = hits
        FilterRow(head, tokens, groups, now?.ordinals?.size ?: 0, ucd.size, clearFilters, Modifier.padding(horizontal = 6.dp), count = false, actions = {
            Box {
                var history by remember { mutableStateOf(false) }
                IconAction(Icons.Rounded.History, stringResource(R.string.history), SkRole.ICON_CALL, explain = stringResource(R.string.tip_history)) { history = true }
                SkMenu(history, { history = false }) {
                    SkMenuItem(stringResource(R.string.menu_recent), { history = false; nav.open(Screen.Results(context.getString(R.string.menu_recent), Screen.Results.Kind.RECENT)) }, icon = Icons.Rounded.History, tint = SkRole.ICON_CALL, opens = true)
                    if (Store.searches.isNotEmpty()) {
                        SkMenuDivider()
                        SkMenuHeader(stringResource(R.string.history_searches))
                        Store.searches.take(12).forEach { q -> SkMenuItem(q, { history = false; screen.query = q }, icon = Icons.Rounded.Search) }
                        SkMenuDivider()
                        SkMenuItem(stringResource(R.string.history_clear), { history = false; Store.clearSearches() }, icon = Icons.Rounded.DeleteSweep, destructive = true)
                    }
                }
            }
            CollectAction()
        })
        // Open until it is folded; with every chip in view it scrolls within itself, so that the grid keeps its place.
        if (head.open) Box(Modifier.padding(horizontal = 8.dp, vertical = 2.dp).heightIn(max = 340.dp).verticalScroll(rememberScrollState())) { FilterFoldUnder(head, groups, clearFilters) }
        if (!active) {
            // Where the grid is: the block at its top, which opens the index.
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                val block = ucd.blocks[topBlock.coerceIn(0, ucd.blocks.size - 1)]
                SkPill(block.shown(language), opens = true, icon = Icons.Rounded.Category, textSize = noteSize(), onLongClick = null) { nav.open(Screen.Index()) }
                Spacer(Modifier.width(8.dp))
                Text(block.range(), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), fontFamily = FontFamily.Monospace, maxLines = 1, modifier = Modifier.weight(1f))
            }
        } else if (now?.error != null && now.error != "han") {
            Text(stringResource(R.string.search_regex_error, now.error), color = SkUi.color(SkRole.TEXT_UNSET), fontSize = noteSize(), maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (active && now == null) Notice(stringResource(R.string.search_busy))
            else if (active && now != null && now.ordinals.isEmpty() && (now.error == null || now.error == "han")) Notice(stringResource(R.string.search_none))
            else CharacterGrid(
                ucd, nav, results ?: blocks, if (results != null) found else screen.grid,
                jump = if (results == null) screen.jump else null, names = results != null && Store.listResults,
                onTop = { section, ordinal -> if (results == null && section != topBlock) { topBlock = section; Store.storeLast(GridSection.codePoint(ucd, ordinal)) } },
                onPicked = { if (results != null) Store.searched(screen.query) },
            )
        }
        Strip()
    }
    FilterDragLayer(head)
    }

    if (help) SkDialog({ help = false }, title = stringResource(R.string.menu_help), icon = Icons.AutoMirrored.Rounded.HelpOutline, wide = true,
        buttons = { SkPill(stringResource(R.string.close), main = true) { help = false } }) {
        Text(stringResource(R.string.help_body), fontSize = labelSize())
    }
}

/** The grid with what a tap and a long press on a character do: open its page, and the menu of a character. */
@Composable
internal fun CharacterGrid(
    ucd: Ucd, nav: Nav, sections: List<GridSection>, state: LazyListState, modifier: Modifier = Modifier,
    jump: GridJump? = null, names: Boolean = false, onTop: (Int, Int) -> Unit = { _, _ -> }, collection: String? = null, selected: Int = -1, onPicked: () -> Unit = {},
) {
    var held by remember { mutableStateOf<Pair<Int, IntOffset>?>(null) }
    Box(modifier.fillMaxSize()) {
        GlyphGrid(ucd, sections, state, selected = selected, jump = jump, names = names, onTop = onTop, onLongPress = { cell, at -> if (cell >= 0) held = cell to at }) { cell ->
            onPicked()
            // While characters are collected, a tap takes the character; its page is in the long-press menu.
            if (Store.collecting && cell >= 0) Store.addToStrip(Moji.text(ucd.codePoint(cell))) else nav.character(GridSection.codePoint(ucd, cell))
        }
        val now = held
        if (now != null) Box(Modifier.offset { now.second }.size(1.dp)) { CharacterMenu(ucd, nav, ucd.codePoint(now.first), collection) { held = null } }
    }
}

/** What can be done with a character where it stands: copied, put on the strip, kept, shared, opened. */
@Composable
internal fun CharacterMenu(ucd: Ucd, nav: Nav?, cp: Int, collection: String? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = Moji.text(cp)
    SkMenu(true, onDismiss) {
        SkMenuHeader(Moji.hex(cp) + "  " + ucd.label(cp))
        SkMenuItem(stringResource(R.string.copy), { onDismiss(); copy(context, text, Moji.hex(cp)) }, icon = Icons.Rounded.ContentCopy, tint = SkRole.ICON_SHARE)
        SkMenuItem(stringResource(R.string.strip_add), { onDismiss(); Store.addToStrip(text) }, icon = Icons.Rounded.PlaylistAdd, tint = SkRole.ICON_SHARE)
        val kept = Store.isFavourite(cp)
        SkMenuItem(stringResource(if (kept) R.string.favourite_remove else R.string.favourite_add), { onDismiss(); Store.toggleFavourite(cp) }, icon = if (kept) Icons.Rounded.Star else Icons.Rounded.StarBorder, tint = SkRole.ICON_CONTACT)
        SkMenuItem(stringResource(R.string.share), { onDismiss(); share(context, text) }, icon = Icons.Rounded.Share, tint = SkRole.ICON_SHARE, opens = true)
        if (nav != null) {
            SkMenuItem(stringResource(R.string.collections_add), { onDismiss(); nav.addToCollection = cp }, icon = Icons.Rounded.CollectionsBookmark, tint = SkRole.ICON_CONTACT, opens = true)
            if (collection != null) SkMenuItem(stringResource(R.string.collections_remove), { onDismiss(); Store.removeFrom(collection, cp) }, icon = Icons.Rounded.DeleteSweep, destructive = true)
            SkMenuDivider()
            SkMenuItem(stringResource(R.string.open_page), { onDismiss(); nav.character(cp) }, icon = Icons.AutoMirrored.Rounded.OpenInNew, opens = true)
        }
    }
}

/** The switch of collecting: lit while a tap on a character adds it to the strip. */
@Composable
internal fun CollectAction() {
    IconAction(if (Store.collecting) Icons.Rounded.PlaylistAddCheck else Icons.Rounded.PlaylistAdd, stringResource(R.string.collect), if (Store.collecting) SkRole.ICON_SHARE else SkRole.ICON_BUTTON,
        explain = stringResource(R.string.tip_collect)) { Store.storeCollecting(!Store.collecting) }
}

/** The strip of collected characters, at the foot of a grid while it holds any. */
@Composable
internal fun Strip() {
    val words = Store.strip
    if (words.isEmpty() && !Store.collecting) return
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().background(SkUi.color(SkRole.BAR_TOP_GROUND))) {
        Box(Modifier.fillMaxWidth().padding(0.dp).background(SkUi.color(SkRole.LIST_DIVIDER)).padding(top = 1.dp))
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val scroll = rememberScrollState()
            LaunchedEffect(words) { scroll.scrollTo(scroll.maxValue) }
            if (words.isEmpty()) Text(stringResource(R.string.collect_hint), color = SkUi.color(SkRole.TEXT_NOTE), fontSize = noteSize(), modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            else Text(words, color = SkUi.color(SkRole.GLYPH), fontSize = 24.sp, fontFamily = SkFonts.family(context, SkUi.font(SkFont.GLYPH)), maxLines = 1, softWrap = false,
                modifier = Modifier.weight(1f).horizontalScroll(scroll))
            val any = words.isNotEmpty()
            IconAction(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.strip_back), enabled = any, explain = stringResource(R.string.tip_strip_back)) { Store.storeStrip(words.substring(0, words.offsetByCodePoints(words.length, -1))) }
            IconAction(Icons.Rounded.ContentCopy, stringResource(R.string.strip_copy), SkRole.ICON_SHARE, enabled = any, explain = stringResource(R.string.tip_strip_copy)) { copy(context, words) }
            IconAction(Icons.Rounded.DeleteSweep, stringResource(R.string.strip_clear), SkRole.ICON_DELETE, enabled = any, explain = stringResource(R.string.tip_strip_clear)) { Store.storeStrip("") }
        }
    }
}

/** A list of characters under a title: what a filter finds, the favourites, the characters opened last, or a given set. */
@Composable
fun ResultsScreen(ucd: Ucd, nav: Nav, screen: Screen.Results) {
    val context = LocalContext.current
    var ordinals by remember { mutableStateOf(screen.ordinals) }
    when (screen.kind) {
        Screen.Results.Kind.FAVOURITES -> ordinals = Store.favourites.map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray()
        Screen.Results.Kind.RECENT -> ordinals = Store.recents.map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray()
        Screen.Results.Kind.QUERY -> LaunchedEffect(screen.query) { ordinals = withContext(Dispatchers.Default) { Moji.search.search(screen.query).ordinals } }
        Screen.Results.Kind.COLLECTION -> ordinals = Store.collections[screen.query].orEmpty().map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray()
        Screen.Results.Kind.GIVEN -> {}
    }
    val now = ordinals
    val sections = remember(now) { now?.let { listOf(GridSection(null, null, it)) } }
    Column(Modifier.fillMaxSize()) {
        TopBar(screen.title, { nav.back() }, note = now?.let { stringResource(R.string.count_characters, it.size) }) {
            if (screen.kind == Screen.Results.Kind.RECENT && now != null && now.isNotEmpty()) IconAction(Icons.Rounded.DeleteSweep, stringResource(R.string.recent_clear), SkRole.ICON_DELETE, explain = stringResource(R.string.tip_recent_clear)) { Store.clearRecents() }
            CollectAction()
            if (now != null && now.isNotEmpty()) IconAction(Icons.Rounded.ContentCopy, stringResource(R.string.copy), SkRole.ICON_SHARE, explain = stringResource(R.string.tip_copy)) {
                copy(context, buildString { now.take(5000).forEach { appendCodePoint(ucd.codePoint(it)) } }, context.getString(R.string.count_characters, minOf(now.size, 5000)))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                sections == null -> Notice(stringResource(R.string.search_busy))
                now!!.isEmpty() -> Notice(stringResource(when (screen.kind) { Screen.Results.Kind.FAVOURITES -> R.string.empty_favourites; Screen.Results.Kind.RECENT -> R.string.empty_recent; Screen.Results.Kind.COLLECTION -> R.string.collections_empty_one; else -> R.string.search_none }))
                else -> CharacterGrid(ucd, nav, sections, screen.grid, names = Store.listResults && screen.kind != Screen.Results.Kind.GIVEN, collection = screen.query.takeIf { screen.kind == Screen.Results.Kind.COLLECTION })
            }
        }
        Strip()
    }
}
