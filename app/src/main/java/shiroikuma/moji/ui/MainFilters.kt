package shiroikuma.moji.ui

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Abc
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.EmojiSymbols
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale
import shiroikuma.moji.Moji
import shiroikuma.moji.R
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.font.Fonts
import shiroikuma.moji.sk.FilterGroup
import shiroikuma.moji.sk.FilterItem
import shiroikuma.moji.sk.FilterState
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkUi

/*
 * The filters of the main search (the black-yellow theme, “Filters”; 白い熊, 2026-12-23, over the picture of the proposal).
 *
 * A filter is a key: "kind:L" (one of the six kinds of the share bar, exclusive), "script:Latn", "age:18", "font:<id>"
 * (one of each at a time), "is:emoji" (any number), "sort:code". What is typed into the search as a filter ("bidi:AN")
 * narrows as before and stands in the row as a token of its own.
 */

/** The six kinds of character the share bar shows, by the first letter of the general category; everything else is the last. */
internal enum class CharKind(val letter: Char, val role: SkRole, val label: Int, val icon: ImageVector) {
    LETTER('L', SkRole.KIND_LETTER, R.string.filter_kind_letter, Icons.Rounded.Abc),
    MARK('M', SkRole.KIND_MARK, R.string.filter_kind_mark, Icons.Rounded.Height),
    NUMBER('N', SkRole.KIND_NUMBER, R.string.filter_kind_number, Icons.Rounded.Numbers),
    PUNCTUATION('P', SkRole.KIND_PUNCTUATION, R.string.filter_kind_punctuation, Icons.Rounded.FormatQuote),
    SYMBOL('S', SkRole.KIND_SYMBOL, R.string.filter_kind_symbol, Icons.Rounded.EmojiSymbols),
    OTHER('O', SkRole.KIND_OTHER, R.string.filter_kind_other, Icons.Rounded.MoreHoriz);

    val key get() = "kind:$letter"
}

private val FLAGS = listOf(
    Triple("is:emoji", Ucd.FLAG_EMOJI, R.string.filter_is_emoji), Triple("is:mirrored", Ucd.FLAG_MIRRORED, R.string.filter_is_mirrored),
    Triple("is:space", Ucd.FLAG_WHITE_SPACE, R.string.filter_is_space), Triple("is:invisible", Ucd.FLAG_IGNORABLE, R.string.filter_is_invisible),
    Triple("is:ideograph", Ucd.FLAG_IDEOGRAPHIC, R.string.filter_is_ideograph),
)

internal const val SORT_NEAREST = "sort:nearest"
internal const val SORT_CODE = "sort:code"
internal const val SORT_NAME = "sort:name"

/** One of each of these at a time: a second script would leave nothing. */
private val SINGLE = setOf("script", "age", "font")

/** [filters] with [key] switched: on when it was off, off when it was on; of a kind that allows one, the others go. */
internal fun toggled(filters: List<String>, key: String): List<String> {
    if (key in filters) return filters - key
    val kind = key.substringBefore(':')
    return (if (kind in SINGLE) filters.filter { it.substringBefore(':') != kind } else filters) + key
}

/** What the filters leave of a search, and how what they were tried on falls into kinds, scripts, versions and flags. */
internal class Narrowed(
    val ordinals: IntArray, val error: String?,
    /** How many passed everything but the kind. */
    val base: Int,
    val kinds: IntArray, val scripts: IntArray, val majors: Map<Int, Int>, val flags: IntArray,
)

private fun major(age: String) = age.substringBefore('.').toIntOrNull() ?: 0

/** The kind of every general category of [ucd], by its index. */
private fun kindOfCategory(ucd: Ucd) = IntArray(ucd.categories.size) { i ->
    val letter = ucd.categories[i].firstOrNull() ?: 'C'
    CharKind.entries.indexOfFirst { it.letter == letter }.let { if (it < 0) CharKind.OTHER.ordinal else it }
}

/**
 * [found] — what the search found, the nearest first, or null for every character — narrowed by [filters] and [kind], in
 * the order [sort] asks for. Not on the main thread.
 */
internal fun narrow(context: Context, ucd: Ucd, found: IntArray?, error: String?, filters: List<String>, kind: String?, sort: String, alive: () -> Boolean): Narrowed {
    val tests = ArrayList<(Int) -> Boolean>()
    for (f in filters) {
        val value = f.substringAfter(':')
        when (f.substringBefore(':')) {
            "script" -> { val i = ucd.scripts.indexOfFirst { it.code == value }; tests += { o -> ucd.sc[o].toInt() and 0xFF == i } }
            "age" -> { val chosen = BooleanArray(ucd.ages.size) { major(ucd.ages[it]).toString() == value }; tests += { o -> chosen[ucd.age[o].toInt() and 0xFF] } }
            "is" -> { val flag = FLAGS.firstOrNull { it.first == f }?.second ?: 0; tests += { o -> ucd.hasFlag(o, flag) } }
            "font" -> { val has = Fonts.byId(context, value)?.coverage; tests += { o -> has != null && has.has(ucd.codePoint(o)) } }
        }
    }
    val kindOf = kindOfCategory(ucd)
    val wanted = CharKind.entries.indexOfFirst { it.key == kind }
    val kinds = IntArray(CharKind.entries.size)
    val scripts = IntArray(ucd.scripts.size)
    val ages = IntArray(ucd.ages.size)
    val flags = IntArray(FLAGS.size)
    val size = found?.size ?: ucd.size
    val out = IntArray(size)
    var n = 0
    var base = 0
    for (i in 0 until size) {
        if (i and 0x3FFF == 0 && !alive()) break
        val o = found?.get(i) ?: i
        if (!tests.all { it(o) }) continue
        base++
        val k = kindOf[ucd.gc[o].toInt()]
        kinds[k]++
        scripts[ucd.sc[o].toInt() and 0xFF]++
        ages[ucd.age[o].toInt() and 0xFF]++
        for (j in FLAGS.indices) if (ucd.hasFlag(o, FLAGS[j].second)) flags[j]++
        if (wanted < 0 || k == wanted) out[n++] = o
    }
    var ordinals = out.copyOf(n)
    // Every character in the order of the code points is what "nearest" means when nothing was asked for.
    when (sort) {
        SORT_CODE -> ordinals.sort()
        SORT_NAME -> if (found != null || filters.isNotEmpty() || wanted >= 0) ordinals = ordinals.map { it to ucd.name(ucd.codePoint(it)) }.sortedBy { it.second }.map { it.first }.toIntArray()
    }
    val majors = HashMap<Int, Int>()
    for (i in ages.indices) majors.merge(major(ucd.ages[i]), ages[i], Int::plus)
    return Narrowed(ordinals, error, base, kinds, scripts, majors, flags)
}

/** 160081 as "160 081". */
internal fun grouped(n: Int): String = String.format(Locale.ROOT, "%,d", n).replace(',', '\u202F')

/** The scripts first in their line, before the rest in the order of their names. */
private val FIRST_SCRIPTS = listOf("Zyyy", "Hani", "Latn", "Hira", "Kana", "Grek", "Cyrl")

/** What stands in the row before anything was pinned by hand. */
internal val MAIN_PINS = listOf("is:emoji", "script:Hani", "script:Latn", CharKind.SYMBOL.key)

/** The terms of [query] that are filters, as they were typed. */
internal fun typedFilters(query: String, regex: Boolean): List<String> =
    if (regex || query.trim().startsWith("/")) emptyList() else query.trim().split(Regex("\\s+")).filter { Moji.search.narrows(it) }

/** The share bar's states, from what [now] counted. */
internal fun kindStates(context: Context, now: Narrowed?): List<FilterState> =
    CharKind.entries.map { FilterState(it.key, context.getString(it.label), SkUi.color(it.role), it.icon, now?.kinds?.get(it.ordinal) ?: 0) }

/** The lines of the fold-under: State, Script, Is, Version, Font, Sort by. */
internal fun mainFilterGroups(
    context: Context, ucd: Ucd, language: String, whole: Narrowed?, now: Narrowed?, filters: List<String>, kind: String?, sort: String,
    onKind: (String?) -> Unit, onFilter: (String) -> Unit, onSort: (String) -> Unit,
): List<FilterGroup> {
    val accent = SkUi.color(SkRole.FILTER_ON)
    fun text(id: Int) = context.getString(id)
    val state = FilterGroup("state", text(R.string.filter_group_state), accent, Icons.Rounded.Category,
        listOf(FilterItem("kind:all", text(R.string.filter_all), accent, Icons.Rounded.Category, now?.base, kind == null, fixed = true, note = text(R.string.filter_note_kind)) { onKind(null) }) +
            CharKind.entries.map { k -> FilterItem(k.key, text(k.label), SkUi.color(k.role), k.icon, now?.kinds?.get(k.ordinal), kind == k.key, note = text(R.string.filter_note_kind)) { onKind(if (kind == k.key) null else k.key) } })

    val scriptColor = SkUi.color(SkRole.ICON_CONTACT)
    val named = ucd.scripts.indices.filter { (whole?.scripts?.get(it) ?: 1) > 0 }.map { i ->
        val s = ucd.scripts[i]
        Triple(i, s.code, when (language) { "ja" -> s.nameJa; "cs" -> s.nameCs; else -> "" }.ifEmpty { s.name })
    }
    val ordered = FIRST_SCRIPTS.mapNotNull { code -> named.firstOrNull { it.second == code } }.let { first -> first + (named - first.toSet()).sortedBy { it.third } }
    val script = FilterGroup("script", text(R.string.filter_group_script), scriptColor, Icons.Rounded.Translate, ordered.map { (i, code, name) ->
        val key = "script:$code"
        FilterItem(key, name, scriptColor, null, now?.scripts?.get(i)?.takeIf { it > 0 }, key in filters, note = text(R.string.filter_note_script)) { onFilter(key) }
    })

    val isColor = SkUi.color(SkRole.ICON_SHARE)
    val flags = FilterGroup("is", text(R.string.filter_group_is), isColor, Icons.Rounded.Tune, FLAGS.mapIndexed { j, (key, _, label) ->
        FilterItem(key, text(label), isColor, null, now?.flags?.get(j)?.takeIf { it > 0 }, key in filters) { onFilter(key) }
    })

    val versionColor = SkUi.color(SkRole.ICON_CALL)
    val version = FilterGroup("version", text(R.string.filter_group_version), versionColor, Icons.Rounded.NewReleases,
        ucd.ages.map { major(it) }.distinct().sortedDescending().map { m ->
            val key = "age:$m"
            FilterItem(key, m.toString(), versionColor, null, now?.majors?.get(m)?.takeIf { it > 0 }, key in filters, note = text(R.string.filter_note_version)) { onFilter(key) }
        })

    val fontColor = SkUi.color(SkRole.ICON_MESSAGE)
    val font = FilterGroup("font", text(R.string.filter_group_font), fontColor, Icons.Rounded.FontDownload, (Fonts.bundled() + Fonts.imported(context)).map { f ->
        val key = "font:${f.id}"
        FilterItem(key, f.label, fontColor, null, null, key in filters, note = text(R.string.filter_note_font)) { onFilter(key) }
    })

    val sorting = FilterGroup("sort", text(R.string.filter_group_sort), accent, Icons.AutoMirrored.Rounded.Sort,
        listOf(SORT_NEAREST to R.string.filter_sort_nearest, SORT_CODE to R.string.filter_sort_code, SORT_NAME to R.string.filter_sort_name).map { (key, label) ->
            FilterItem(key, text(label), accent, null, null, sort == key, fixed = key == SORT_NEAREST, note = text(R.string.filter_note_sort)) { onSort(key) }
        })
    return listOf(state, script, flags, version, font, sorting)
}

/** What is on, as the tokens of the row: the kind, the filters, the order when it is not the usual one, and the typed filters. */
internal fun mainTokens(context: Context, groups: List<FilterGroup>, sort: String, typed: List<String>, onUntype: (String) -> Unit): List<FilterItem> {
    val accent = SkUi.color(SkRole.FILTER_ON)
    val on = groups.flatMap { g -> g.items.filter { it.on && it.key != "kind:all" && !(g.key == "sort" && it.key == SORT_NEAREST) } }
    return on + typed.map { term -> FilterItem("typed:$term", term, accent, Icons.Rounded.Search, on = true, note = context.getString(R.string.filter_note_typed)) { onUntype(term) } }
}
