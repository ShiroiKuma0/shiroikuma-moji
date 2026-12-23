package shiroikuma.moji.data

import java.nio.ByteBuffer

/** A block of the standard: its range, its names, and where its characters lie among all of them. */
class Block(val first: Int, val last: Int, val name: String, val nameJa: String, val nameCs: String, val firstOrdinal: Int, val count: Int) {
    val key: String = name.lowercase().filter { it.isLetterOrDigit() }
}

/** A script: its four-letter code and its names. */
class Script(val code: String, val name: String, val nameJa: String, val nameCs: String)

/** One thing told of a character: its kind (the D_ numbers of [Ucd]) and the text. */
class Told(val kind: Int, val text: String)

/** A sequence of code points that has a name of its own: an emoji sequence or a named sequence. */
class Sequence(val codePoints: IntArray, val name: String) {
    val text: String get() = buildString { codePoints.forEach { appendCodePoint(it) } }
}

/**
 * The character data: every assigned character of the standard, its properties, its names and what
 * else is told of it. A character is known by its code point or by its ORDINAL — its place among
 * all assigned characters in code point order, which is what the grid and the search count in.
 */
class Ucd(pack: Pack) {
    val unicodeVersion: String
    val cldrVersion: String
    val categories: List<String>
    val bidiClasses: List<String>
    val widths: List<String>
    val ages: List<String>

    private val runFirst: IntArray
    private val runLast: IntArray
    private val runBase: IntArray

    /** How many characters there are. */
    val size: Int

    val gc: ByteArray = pack.byteArray("GC")
    val sc: ByteArray = pack.byteArray("SC")
    val age: ByteArray = pack.byteArray("AGE")
    val bidi: ByteArray = pack.byteArray("BIDI")
    val ccc: ByteArray = pack.byteArray("CCC")
    val eaw: ByteArray = pack.byteArray("EAW")
    val flags: ByteArray = pack.byteArray("FLAG")

    private val namedCps: IntArray = pack.ints("NAMC")
    private val names = Texts(pack.ints("NAMO"), pack.bytes("NAMB"))
    private val ruled: List<Triple<Int, Int, String>> = pack.rows("RNGS").map { Triple(it[0].toInt(), it[1].toInt(), it[2]) }

    private val toldCps: IntArray = pack.ints("DETC")
    private val toldOffsets: IntArray = pack.ints("DETO")
    private val toldBytes: ByteBuffer = pack.bytes("DETB")

    val blocks: List<Block>
    val scripts: List<Script> = pack.rows("SCRS").map { Script(it[0], it.getOrElse(1) { "" }, it.getOrElse(2) { "" }, it.getOrElse(3) { "" }) }

    val sequences: List<Sequence> by lazy {
        pack.rows("SEQS").map { row -> Sequence(row[0].split(' ').map { it.toInt(16) }.toIntArray(), row.getOrElse(1) { "" }) }
    }

    /** The characters that have a Japanese name or Japanese keywords, and those texts, "name|keyword|keyword". */
    val japaneseCps: IntArray = pack.ints("JAC")
    val japanese = Texts(pack.ints("JAO"), pack.bytes("JAB"))

    init {
        val meta = pack.rows("META").associate { it[0] to it.getOrElse(1) { "" } }
        unicodeVersion = meta["unicode"].orEmpty()
        cldrVersion = meta["cldr"].orEmpty()
        categories = meta["gc"].orEmpty().split(' ')
        bidiClasses = meta["bidi"].orEmpty().split(' ')
        widths = meta["eaw"].orEmpty().split(' ')
        ages = meta["ages"].orEmpty().split(' ')
        val runs = pack.ints("RUNS")
        val count = runs.size / 2
        runFirst = IntArray(count) { runs[2 * it] }
        runLast = IntArray(count) { runs[2 * it + 1] }
        runBase = IntArray(count)
        var total = 0
        for (i in 0 until count) { runBase[i] = total; total += runLast[i] - runFirst[i] + 1 }
        size = total
        blocks = pack.rows("BLKS").mapNotNull { row ->
            val first = row[0].toInt()
            val last = row[1].toInt()
            val from = ordinalAtOrAfter(first)
            val to = ordinalAtOrAfter(last + 1)
            if (to <= from) null else Block(first, last, row[2], row.getOrElse(3) { "" }, row.getOrElse(4) { "" }, from, to - from)
        }
    }

    // ------------------------------------------------------------------ ordinal <-> code point

    fun codePoint(ordinal: Int): Int {
        var low = 0
        var high = runBase.size - 1
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (runBase[mid] <= ordinal) low = mid else high = mid - 1
        }
        return runFirst[low] + (ordinal - runBase[low])
    }

    /** The ordinal of [cp], or -1 when it is not an assigned character. */
    fun ordinal(cp: Int): Int {
        val run = runOf(cp)
        return if (run >= 0 && cp <= runLast[run]) runBase[run] + (cp - runFirst[run]) else -1
    }

    /** The ordinal of the first character at or after [cp]; [size] when there is none. */
    fun ordinalAtOrAfter(cp: Int): Int {
        val run = runOf(cp)
        if (run >= 0 && cp <= runLast[run]) return runBase[run] + (cp - runFirst[run])
        return if (run + 1 < runBase.size) runBase[run + 1] else size
    }

    /** The last run that begins at or before [cp]; -1 when there is none. */
    private fun runOf(cp: Int): Int {
        var low = 0
        var high = runFirst.size - 1
        var found = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (runFirst[mid] <= cp) { found = mid; low = mid + 1 } else high = mid - 1
        }
        return found
    }

    fun isAssigned(cp: Int): Boolean = ordinal(cp) >= 0

    // ------------------------------------------------------------------ names

    /** The name of the standard; empty for what has none (a code point that is not assigned). */
    fun name(cp: Int): String {
        val i = namedCps.binarySearch(cp)
        if (i >= 0) return names[i]
        for ((first, last, prefix) in ruled) {
            if (cp in first..last) return if (prefix.startsWith("HANGUL")) prefix + hangul(cp) else prefix + cp.toString(16).uppercase()
        }
        return ""
    }

    /** The name to show: for a control character, which the standard leaves unnamed, its first alias. */
    fun label(cp: Int): String {
        val n = name(cp)
        if (n != "<control>") return n
        return told(cp).firstOrNull { it.kind == D_FORMAL }?.text?.substringBefore('\t') ?: n
    }

    /** How many names are written out, and each of them: what a regular expression is tried on. */
    val namedCount: Int get() = namedCps.size
    fun namedCodePoint(i: Int): Int = namedCps[i]
    fun namedName(i: Int): String = names[i]

    private fun hangul(cp: Int): String {
        val s = cp - 0xAC00
        return LEAD[s / 588] + VOWEL[s % 588 / 28] + TAIL[s % 28]
    }

    // ------------------------------------------------------------------ what is told of a character

    fun told(cp: Int): List<Told> {
        val i = toldCps.binarySearch(cp)
        if (i < 0) return emptyList()
        val out = ArrayList<Told>()
        var at = toldOffsets[i]
        val end = toldOffsets[i + 1]
        val copy = toldBytes.duplicate().order(java.nio.ByteOrder.LITTLE_ENDIAN)
        while (at < end) {
            val kind = copy.get(at).toInt() and 0xFF
            val length = copy.getShort(at + 1).toInt() and 0xFFFF
            val raw = ByteArray(length)
            copy.position(at + 3)
            copy.get(raw)
            out += Told(kind, String(raw, Charsets.UTF_8))
            at += 3 + length
        }
        return out
    }

    /** The subheading of the names list the character stands under; empty where it stands under none. */
    fun subhead(cp: Int): String = told(cp).firstOrNull { it.kind == D_SUBHEAD }?.text.orEmpty()

    /** Every character something is told of, with what: for the one-time reading of all aliases. */
    fun toldCount(): Int = toldCps.size
    fun toldCodePoint(i: Int): Int = toldCps[i]

    // ------------------------------------------------------------------ blocks, properties

    fun blockOf(cp: Int): Block? {
        var low = 0
        var high = blocks.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val b = blocks[mid]
            if (cp < b.first) high = mid - 1 else if (cp > b.last) low = mid + 1 else return b
        }
        return null
    }

    /** The block the character at [ordinal] lies in, as an index into [blocks]. */
    fun blockIndexOfOrdinal(ordinal: Int): Int {
        var low = 0
        var high = blocks.size - 1
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (blocks[mid].firstOrdinal <= ordinal) low = mid else high = mid - 1
        }
        return low
    }

    fun category(ordinal: Int): String = categories[gc[ordinal].toInt()]
    fun script(ordinal: Int): Script = scripts[sc[ordinal].toInt() and 0xFF]
    fun ageOf(ordinal: Int): String = ages[age[ordinal].toInt() and 0xFF]
    fun hasFlag(ordinal: Int, flag: Int): Boolean = flags[ordinal].toInt() and flag != 0

    companion object {
        const val D_FORMAL = 1
        const val D_ALIAS = 2
        const val D_NOTE = 3
        const val D_XREF = 4
        const val D_DECOMP = 5
        const val D_JA = 6
        const val D_KW_EN = 7
        const val D_KW_JA = 8
        const val D_KW_CS = 9
        const val D_NAME_EN = 10
        const val D_NAME_CS = 11
        const val D_ENTITY = 12
        const val D_LATEX = 13
        const val D_NUMERIC = 14
        const val D_CASE = 15
        const val D_LOOKALIKE = 16
        const val D_COMPOSES = 17
        const val D_VARIANT = 18
        const val D_SUBHEAD = 19
        const val D_INDEX = 20
        const val D_SYNONYM = 21
        const val D_SCX = 22

        const val FLAG_EMOJI = 1
        const val FLAG_EMOJI_PRESENTATION = 2
        const val FLAG_WHITE_SPACE = 4
        const val FLAG_MIRRORED = 8
        const val FLAG_VARIATION_SELECTOR = 16
        const val FLAG_IGNORABLE = 32
        const val FLAG_PICTOGRAPHIC = 64
        const val FLAG_IDEOGRAPHIC = 128

        private val LEAD = "G GG N D DD R M B BB S SS  J JJ C K T P H".split(' ')
        private val VOWEL = "A AE YA YAE EO E YEO YE O WA WAE OE YO U WEO WE WI YU EU YI I".split(' ')
        private val TAIL = " G GG GS N NJ NH D L LG LM LB LS LT LP LH M B BS S SS NG J C K T P H".split(' ')

        /** Code points written as hex, space-separated, as the data has them. */
        fun codePoints(text: String): IntArray = text.split(' ').filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull(16) }.toIntArray()
    }
}
