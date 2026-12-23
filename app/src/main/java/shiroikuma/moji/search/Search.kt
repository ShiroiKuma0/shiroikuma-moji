package shiroikuma.moji.search

import java.util.Locale
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import shiroikuma.moji.data.Fold
import shiroikuma.moji.data.Han
import shiroikuma.moji.data.Ucd

/** What a search found: the characters, the nearest first, as ordinals — or why it could not be run. */
class Hits(val ordinals: IntArray, val error: String? = null, val kind: Kind = Kind.WORDS) {
    enum class Kind { WORDS, REGEX, DIRECT, JAPANESE, FILTER }
}

/**
 * The search. What is typed is read as, in this order:
 *
 *  - a regular expression, between slashes ("/^LATIN .* WITH CARON$/") or when [regex] is set: tried
 *    on every written-out name and alias, without regard to case;
 *  - filters, "block:arrows", "script:latn", "cat:Sm", "age:>=15", "han:bun", "font:…", "bidi:AN",
 *    "eaw:W", "ccc:230", "num:19", "strokes:4", "grade:1", which narrow
 *    whatever else is asked, or stand alone;
 *  - a code point ("U+2190", "0x2190", "←", "&#8592;", "#8592", or the bare "2190"), which comes first;
 *  - characters themselves — a pasted "→" or any text that is not Latin words: each of its characters,
 *    after what a Japanese name or keyword holding the text finds;
 *  - words: every word has to be found, in any order, as a whole word, as the beginning of one, or
 *    (from three letters) inside one — in the name, an alias, a keyword, a synonym, the meaning of an
 *    ideograph, a note, or the name of the block. When a word is neither a word nor the beginning of
 *    one, the words spelt nearly like it are taken as well.
 */
class Search(private val ucd: Ucd, private val index: WordIndex, private val han: () -> Han?, private val fontFilter: (String) -> ((Int) -> Boolean)? = { null }) {
    private val blockWords: List<List<String>> = ucd.blocks.map { Fold.tokens(it.name) }

    /** The written-out names, read once: what a regular expression is tried on. */
    private val names: Array<String> by lazy { Array(ucd.namedCount) { ucd.namedName(it) } }

    /** The aliases, read once: the code point and the alias. */
    private val aliases: List<Pair<Int, String>> by lazy {
        val out = ArrayList<Pair<Int, String>>()
        for (i in 0 until ucd.toldCount()) {
            val cp = ucd.toldCodePoint(i)
            for (t in ucd.told(cp)) when (t.kind) {
                Ucd.D_FORMAL -> out += cp to t.text.substringBefore('\t')
                Ucd.D_ALIAS, Ucd.D_NAME_EN, Ucd.D_INDEX -> out += cp to t.text
            }
        }
        out
    }

    /** The characters of every numeric value, read once: the value as the data writes it ("19", "1/2"). */
    private val numeric: Map<String, java.util.BitSet> by lazy {
        val out = HashMap<String, java.util.BitSet>()
        for (i in 0 until ucd.toldCount()) {
            val cp = ucd.toldCodePoint(i)
            val value = ucd.told(cp).firstOrNull { it.kind == Ucd.D_NUMERIC }?.text ?: continue
            val ordinal = ucd.ordinal(cp)
            if (ordinal >= 0) out.getOrPut(value) { java.util.BitSet(ucd.size) }.set(ordinal)
        }
        out
    }

    private val japanese: Array<String> by lazy { Array(ucd.japaneseCps.size) { Fold.kana(ucd.japanese[it]) } }

    fun search(text: String, regex: Boolean = false, alive: () -> Boolean = { true }): Hits {
        val query = text.trim()
        if (query.isEmpty()) return Hits(IntArray(0))
        if (regex) return byRegex(query, alive)
        if (query.length > 2 && query.startsWith("/")) {
            val end = query.lastIndexOf('/')
            return byRegex(if (end > 0) query.substring(1, end) else query.substring(1), alive)
        }

        // Filters first: what is left is the question itself.
        val filters = ArrayList<(Int) -> Boolean>()
        val rest = ArrayList<String>()
        var readings: IntArray? = null
        for (term in query.split(Regex("\\s+"))) {
            val colon = term.indexOf(':')
            val key = if (colon > 0) term.substring(0, colon).lowercase(Locale.ROOT) else ""
            val value = if (colon > 0) term.substring(colon + 1) else ""
            if (key == "han" && value.isNotEmpty()) {
                readings = (han() ?: return Hits(IntArray(0), "han")).byReading(value, alive)
                continue
            }
            val filter = if (value.isEmpty()) null else filter(key, value)
            if (filter != null) filters += filter else rest += term
        }
        val words = rest.joinToString(" ")
        fun passes(ordinal: Int): Boolean = filters.all { it(ordinal) }

        if (readings != null) {
            val set = readings.map { ucd.ordinal(it) }.filter { it >= 0 && passes(it) }
            return Hits(set.toIntArray(), kind = Hits.Kind.FILTER)
        }
        if (words.isEmpty()) {
            if (filters.isEmpty()) return Hits(IntArray(0))
            val out = IntArray(ucd.size)
            var n = 0
            for (o in 0 until ucd.size) if (passes(o)) out[n++] = o
            return Hits(out.copyOf(n), kind = Hits.Kind.FILTER)
        }

        val direct = codePoints(words)
        val tokens = Fold.tokens(words)
        // Text that is not Latin words: Japanese names and keywords, then its own characters.
        val latin = Fold.fold(words).all { it.code < 0x250 }
        if (direct == null && (tokens.isEmpty() || !latin || words.codePointCount(0, words.length) == 1)) {
            val out = LinkedHashSet<Int>()
            val single = words.codePointCount(0, words.length) == 1
            if (single) ucd.ordinal(words.codePointAt(0)).let { if (it >= 0) out += it }
            if (!latin) byJapanese(words, alive).forEach { out += it }
            if (!single) {
                var i = 0
                while (i < words.length) {
                    val cp = words.codePointAt(i)
                    i += Character.charCount(cp)
                    if (!Character.isWhitespace(cp)) ucd.ordinal(cp).let { if (it >= 0) out += it }
                }
            }
            // One Latin letter or digit is also a word: "a" finds LATIN SMALL LETTER A and its kin.
            if (single && tokens.isNotEmpty()) byWords(tokens, alive).forEach { out += it }
            return Hits(out.filter(::passes).toIntArray(), kind = if (!latin) Hits.Kind.JAPANESE else Hits.Kind.DIRECT)
        }

        val out = LinkedHashSet<Int>()
        direct?.forEach { cp -> ucd.ordinal(cp).let { if (it >= 0) out += it } }
        // A code point written out in full is that and nothing else; a bare "2190" or "face" may be a word too.
        val bare = direct != null && words.all { it.isLetterOrDigit() }
        if (direct == null || bare) byWords(tokens, alive).forEach { out += it }
        return Hits(out.filter(::passes).toIntArray(), kind = if (direct != null && !bare) Hits.Kind.DIRECT else Hits.Kind.WORDS)
    }

    // ------------------------------------------------------------------ code points

    private val writtenCodePoint = Regex("(?i)^(?:u\\+|0x|\\\\u\\{?|\\\\x\\{?|&#x)([0-9a-f]{1,6})[};]?$")
    private val decimalCodePoint = Regex("^(?:&#|#)([0-9]{1,7});?$")
    private val bareHex = Regex("(?i)^[0-9a-f]{4,6}$")

    /** The code points [text] writes out, when every part of it is one; null when it is something else. */
    private fun codePoints(text: String): IntArray? {
        val out = ArrayList<Int>()
        for (part in text.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }) {
            val cp = writtenCodePoint.find(part)?.groupValues?.get(1)?.toIntOrNull(16)
                ?: decimalCodePoint.find(part)?.groupValues?.get(1)?.toIntOrNull()
                ?: (if (bareHex.matches(part)) part.toIntOrNull(16)?.takeIf { ucd.isAssigned(it) } else null)
                ?: return null
            if (cp > 0x10FFFF) return null
            out += cp
        }
        return if (out.isEmpty()) null else out.toIntArray()
    }

    // ------------------------------------------------------------------ filters

    /** Whether [term] is read as a filter ("script:latn") and not as a word of the question. */
    fun narrows(term: String): Boolean {
        val colon = term.indexOf(':')
        if (colon <= 0 || colon == term.length - 1) return false
        val key = term.substring(0, colon).lowercase(Locale.ROOT)
        return key == "han" || filter(key, term.substring(colon + 1)) != null
    }

    private fun filter(key: String, value: String): ((Int) -> Boolean)? {
        val folded = Fold.fold(value).filter { it.isLetterOrDigit() }
        when (key) {
            "block", "b" -> {
                val chosen = ucd.blocks.filter { it.key == folded }.ifEmpty { ucd.blocks.filter { it.key.contains(folded) || it.nameJa.contains(value) || Fold.fold(it.nameCs).contains(Fold.fold(value)) } }
                if (chosen.isEmpty()) return { false }
                return { o -> chosen.any { o >= it.firstOrdinal && o < it.firstOrdinal + it.count } }
            }
            "script", "sc" -> {
                val chosen = BooleanArray(ucd.scripts.size) { i ->
                    val s = ucd.scripts[i]
                    s.code.equals(value, true) || Fold.fold(s.name).filter { it.isLetterOrDigit() }.startsWith(folded) || s.nameJa == value || Fold.fold(s.nameCs).startsWith(Fold.fold(value))
                }
                return { o -> chosen[ucd.sc[o].toInt() and 0xFF] }
            }
            "cat", "gc", "category" -> {
                val chosen = BooleanArray(ucd.categories.size) { ucd.categories[it].startsWith(value, ignoreCase = true) }
                return { o -> chosen[ucd.gc[o].toInt()] }
            }
            "age", "v", "version" -> {
                val m = Regex("^(>=|<=|>|<|=)?(\\d+)(?:\\.(\\d+))?$").find(value) ?: return { false }
                val op = m.groupValues[1]
                val major = m.groupValues[2].toInt()
                val minor = m.groupValues[3].toIntOrNull()
                val chosen = BooleanArray(ucd.ages.size) { i ->
                    val parts = ucd.ages[i].split('.')
                    val a = parts[0].toInt() * 100 + parts.getOrElse(1) { "0" }.toInt()
                    val low = major * 100 + (minor ?: 0)
                    val high = major * 100 + (minor ?: 99)
                    when (op) { ">=" -> a >= low; "<=" -> a <= high; ">" -> a > high; "<" -> a < low; else -> a in low..high }
                }
                return { o -> chosen[ucd.age[o].toInt() and 0xFF] }
            }
            "font", "f" -> {
                val covers = fontFilter(value) ?: return { false }
                return { o -> covers(ucd.codePoint(o)) }
            }
            "bidi", "bc" -> {
                val chosen = ucd.bidiClasses.indexOfFirst { it.equals(value, true) }
                return { o -> ucd.bidi[o].toInt() and 0xFF == chosen }
            }
            "eaw", "width" -> {
                val chosen = ucd.widths.indexOfFirst { it.equals(value, true) }
                return { o -> ucd.eaw[o].toInt() and 0xFF == chosen }
            }
            "ccc" -> {
                val chosen = value.toIntOrNull() ?: return { false }
                return { o -> ucd.ccc[o].toInt() and 0xFF == chosen }
            }
            "num", "numeric" -> {
                val chosen = numeric[value] ?: return { false }
                return { o -> chosen[o] }
            }
            "strokes", "grade" -> {
                val data = han() ?: return { false }
                val n = value.toIntOrNull() ?: return { false }
                val chosen = java.util.BitSet(ucd.size)
                (if (key == "strokes") data.byStrokes(n) else data.byGrade(n)).forEach { cp -> ucd.ordinal(cp).let { if (it >= 0) chosen.set(it) } }
                return { o -> chosen[o] }
            }
            "is" -> {
                val flag = when (folded) {
                    "emoji" -> Ucd.FLAG_EMOJI; "space", "whitespace" -> Ucd.FLAG_WHITE_SPACE; "mirrored" -> Ucd.FLAG_MIRRORED
                    "ignorable", "invisible" -> Ucd.FLAG_IGNORABLE; "ideographic" -> Ucd.FLAG_IDEOGRAPHIC; else -> return null
                }
                return { o -> ucd.hasFlag(o, flag) }
            }
        }
        return null
    }

    // ------------------------------------------------------------------ regular expression

    private fun byRegex(pattern: String, alive: () -> Boolean): Hits {
        val compiled = try {
            Pattern.compile(pattern, Pattern.CASE_INSENSITIVE)
        } catch (e: PatternSyntaxException) {
            return Hits(IntArray(0), e.description + (if (e.index >= 0) " (" + (e.index + 1) + ")" else ""), Hits.Kind.REGEX)
        }
        val found = java.util.TreeSet<Int>()
        val all = names
        for (i in all.indices) {
            if (i and 0xFFF == 0 && !alive()) return Hits(IntArray(0), kind = Hits.Kind.REGEX)
            if (compiled.matcher(all[i]).find()) found += ucd.namedCodePoint(i)
        }
        for ((cp, alias) in aliases) if (compiled.matcher(alias).find()) found += cp
        return Hits(found.map { ucd.ordinal(it) }.filter { it >= 0 }.toIntArray(), kind = Hits.Kind.REGEX)
    }

    // ------------------------------------------------------------------ Japanese

    private fun byJapanese(text: String, alive: () -> Boolean): List<Int> {
        val needle = Fold.kana(text.trim())
        if (needle.isEmpty()) return emptyList()
        val all = japanese
        val found = ArrayList<Long>()
        for (i in all.indices) {
            val entry = all[i]
            val at = entry.indexOf(needle)
            if (at < 0) continue
            val whole = entry.split('|').any { it == needle }
            val rank = if (whole) 0 else if (at == 0 || entry[at - 1] == '|') 1 else 2
            found += rank.toLong() shl 32 or ucd.ordinal(ucd.japaneseCps[i]).toLong()
        }
        found.sort()
        val out = found.map { it.toInt() }.toMutableList()
        // In kana alone it may be a reading: the ideographs read so, the commoner first.
        if (Fold.isKana(text.trim()) && alive()) han()?.byReading(text.trim(), alive)?.forEach { cp -> ucd.ordinal(cp).let { if (it >= 0) out += it } }
        return out
    }

    // ------------------------------------------------------------------ words

    private fun byWords(tokens: List<String>, alive: () -> Boolean): IntArray {
        if (tokens.isEmpty()) return IntArray(0)
        val n = ucd.size
        val total = IntArray(n)
        val best = ByteArray(n)
        val inName = ByteArray(n)
        val named = BooleanArray(n)
        for (token in tokens.distinct()) {
            if (!alive()) return IntArray(0)
            best.fill(NONE)
            named.fill(false)
            var any = credit(token, best, named)
            // "arrows" is asked as "arrow" too.
            if (token.length > 3 && token.endsWith("s")) any = credit(token.dropLast(if (token.endsWith("es") && token.length > 4) 2 else 1), best, named, extra = 2) || any
            // Found neither as a word nor as the beginning of one: it may be misspelt.
            if (!any) near(token).forEach { (word, distance) -> spread(word, best, named, FUZZY + distance * 4) }
            for (o in 0 until n) {
                val b = best[o]
                if (b == NONE || total[o] < 0) total[o] = -1 else { total[o] += b; if (named[o]) inName[o]++ }
            }
        }
        val keys = LongArray(n)
        var count = 0
        val nameWords = index.nameWords
        for (o in 0 until n) {
            val t = total[o]
            if (t < 0) continue
            // A name that says more than was asked is further off, by two for every word too many;
            // what was found by something other than its name is as far as a name one word too long.
            val words = nameWords[o].toInt() and 0xFF
            val beside = if (inName[o] > 0) minOf(2 * maxOf(0, words - inName[o]), 24) else 3
            keys[count++] = ((t + beside).toLong() shl 40) or (words.toLong() shl 32) or o.toLong()
        }
        java.util.Arrays.sort(keys, 0, count)
        return IntArray(count) { keys[it].toInt() }
    }

    /** Marks in [best] what [token] finds as a whole word, as the beginning of one and inside one. True when any word was found. */
    private fun credit(token: String, best: ByteArray, named: BooleanArray, extra: Int = 0): Boolean {
        var any = false
        val words = index.words
        val at = index.find(token)
        var i = if (at >= 0) at else -at - 1
        while (i < words.size && words[i].startsWith(token)) {
            val longer = words[i].length - token.length
            spread(i, best, named, extra + if (longer == 0) 0 else PREFIX + minOf(longer, 5))
            any = true
            i++
        }
        if (token.length >= 3) {
            for (w in words.indices) {
                val word = words[w]
                if (word.length > token.length && word.indexOf(token, 1) > 0) spread(w, best, named, extra + INNER)
            }
        }
        for (b in ucd.blocks.indices) {
            val quality = blockWords[b].minOfOrNull { if (it == token) 0 else if (it.startsWith(token)) PREFIX else Int.MAX_VALUE } ?: Int.MAX_VALUE
            if (quality == Int.MAX_VALUE) continue
            val cost = (FIELD[WordIndex.F_BLOCK] + quality + extra).toByte()
            val block = ucd.blocks[b]
            for (o in block.firstOrdinal until block.firstOrdinal + block.count) if (best[o] > cost) best[o] = cost
            any = true
        }
        return any
    }

    private fun spread(word: Int, best: ByteArray, named: BooleanArray, quality: Int) {
        index.forEach(word) { ordinal, field ->
            val cost = (FIELD[field] + quality).toByte()
            if (best[ordinal] > cost) best[ordinal] = cost
            if (field == WordIndex.F_NAME) named[ordinal] = true
        }
    }

    /** The words spelt nearly like [token]: one slip in a short word, two in a longer one. */
    private fun near(token: String): List<Pair<Int, Int>> {
        if (token.length < 3) return emptyList()
        val allowed = if (token.length < 6) 1 else 2
        val out = ArrayList<Pair<Int, Int>>()
        val words = index.words
        for (w in words.indices) {
            val word = words[w]
            if (kotlin.math.abs(word.length - token.length) > allowed) continue
            val d = distance(token, word, allowed)
            if (d <= allowed) out += w to d
        }
        return out
    }

    /** Letters put in, left out, changed, or two swapped; more than [limit] is not counted further. */
    private fun distance(a: String, b: String, limit: Int): Int {
        var before = IntArray(b.length + 1)
        var row = IntArray(b.length + 1) { it }
        var next = IntArray(b.length + 1)
        for (i in 1..a.length) {
            next[0] = i
            var least = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, before[j - 2] + 1)
                next[j] = v
                if (v < least) least = v
            }
            if (least > limit) return limit + 1
            val t = before; before = row; row = next; next = t
        }
        return row[b.length]
    }

    companion object {
        private const val NONE: Byte = 127
        private const val PREFIX = 20
        private const val INNER = 40
        private const val FUZZY = 60

        /** What a field costs: the name nothing, the name of the block the most. */
        private val FIELD = intArrayOf(0, 2, 4, 4, 4, 13, 14, 16)
    }
}
