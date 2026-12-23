package shiroikuma.moji.data

/** The readings of an ideograph, each as the data writes it: several are separated by blanks. */
class Readings(val on: String, val kun: String, val kana: String, val mandarin: String, val cantonese: String, val hangul: String, val vietnamese: String) {
    val isEmpty: Boolean get() = on.isEmpty() && kun.isEmpty() && kana.isEmpty() && mandarin.isEmpty() && cantonese.isEmpty() && hangul.isEmpty() && vietnamese.isEmpty()
}

/** A radical of the Kangxi dictionary: its number, its own character, and the ideograph that is the same shape. */
class Radical(val number: Int, val radical: Int, val ideograph: Int)

/**
 * The ideographs, from the Unihan database: radical and strokes, readings, meaning, variants. Kept
 * in a file of its own, which is opened only when an ideograph is looked at or looked for.
 */
class Han(pack: Pack) {
    private val cps: IntArray = pack.ints("CPS")
    private val rad: ByteArray = pack.byteArray("RAD")
    private val res: ByteArray = pack.byteArray("RES")
    private val strokes: ByteArray = pack.byteArray("STRK")
    private val grade: ByteArray = pack.byteArray("GRAD")
    private val read = Texts(pack.ints("REDO"), pack.bytes("REDB"))
    private val defs = Texts(pack.ints("DEFO"), pack.bytes("DEFB"))
    private val vars = Texts(pack.ints("VARO"), pack.bytes("VARB"))

    val radicals: List<Radical> = pack.rows("RADS").map { Radical(it[0].toInt(), it[1].toInt(16), it[2].toInt(16)) }
    val size: Int get() = cps.size

    fun indexOf(cp: Int): Int = cps.binarySearch(cp)
    fun has(cp: Int): Boolean = indexOf(cp) >= 0

    fun radicalOf(cp: Int): Int = indexOf(cp).let { if (it < 0) 0 else rad[it].toInt() and 0xFF }
    /** The strokes beside the radical; negative in the few characters that are less than their radical. */
    fun residualOf(cp: Int): Int = indexOf(cp).let { if (it < 0) 0 else res[it].toInt() }
    fun strokesOf(cp: Int): Int = indexOf(cp).let { if (it < 0) 0 else strokes[it].toInt() and 0xFF }
    /** 1–6: the school year it is taught in; 8: another jōyō kanji; 9: jinmeiyō; 0: none of them. */
    fun gradeOf(cp: Int): Int = indexOf(cp).let { if (it < 0) 0 else grade[it].toInt() }
    fun definition(cp: Int): String = indexOf(cp).let { if (it < 0) "" else defs[it] }

    fun readings(cp: Int): Readings? {
        val i = indexOf(cp)
        if (i < 0 || read.isEmpty(i)) return null
        val f = read[i].split('\t')
        fun at(n: Int) = f.getOrElse(n) { "" }
        return Readings(at(0), at(1), at(2), at(3), at(5), at(6), at(7))
    }

    /** The variants, by kind: S simplified, T traditional, M same meaning, P same meaning in one sense, Z same character, N new Japanese form, O old Japanese form, X mistaken for. */
    fun variants(cp: Int): List<Pair<Char, IntArray>> {
        val i = indexOf(cp)
        if (i < 0 || vars.isEmpty(i)) return emptyList()
        return vars[i].split('\t').filter { it.length > 2 }.map { it[0] to Ucd.codePoints(it.substring(2)) }
    }

    /** The ideographs under [radical], those with [residual] strokes beside it when that is not negative, in the order of their strokes. */
    fun byRadical(radical: Int, residual: Int = -1): IntArray {
        val found = ArrayList<Long>()
        for (i in cps.indices) {
            if (rad[i].toInt() and 0xFF != radical) continue
            val r = res[i].toInt()
            if (residual >= 0 && r != residual) continue
            found += (r + 128).toLong() shl 32 or cps[i].toLong()
        }
        found.sort()
        return IntArray(found.size) { found[it].toInt() }
    }

    /** How many strokes beside the radical occur under [radical], ascending. */
    fun residuals(radical: Int): IntArray {
        val seen = java.util.TreeSet<Int>()
        for (i in cps.indices) if (rad[i].toInt() and 0xFF == radical) seen += res[i].toInt()
        return seen.toIntArray()
    }

    /** The ideographs of the school year or list [grade], as [gradeOf] names it. */
    fun byGrade(grade: Int): IntArray = cps.filterIndexed { i, _ -> this.grade[i].toInt() == grade }.toIntArray()

    fun byStrokes(count: Int): IntArray = cps.filterIndexed { i, _ -> strokes[i].toInt() and 0xFF == count }.toIntArray()

    /**
     * The ideographs read [query]: a Japanese reading in kana or Latin letters, pinyin with or
     * without its tone marks, Cantonese with or without its tone number, hangul, Vietnamese. The
     * whole reading has to be the same; the commoner characters come first.
     */
    fun byReading(query: String, alive: () -> Boolean = { true }): IntArray {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return IntArray(0)
        val hira = Fold.kana(q)
        val kata = buildString { for (c in hira) append(if (c in 'ぁ'..'ゖ') (c.code + 0x60).toChar() else c) }
        val plain = Fold.fold(q)
        val needles = linkedSetOf(q, hira, kata, plain)
        val found = ArrayList<Long>()
        for (i in cps.indices) {
            if (i and 0x3FF == 0 && !alive()) return IntArray(0)
            if (read.isEmpty(i)) continue
            val record = read[i]
            if (needles.none { record.contains(it) }) continue
            var hit = false
            for (reading in record.split('\t', ' ')) {
                // A kun reading marks where the okurigana begins ("おか.す" is not in this data, but a hyphen is); Cantonese carries its tone.
                val bare = reading.trimEnd('1', '2', '3', '4', '5', '6').replace("-", "")
                if (reading in needles || bare in needles) { hit = true; break }
            }
            if (!hit) continue
            val rank = when (val g = grade[i].toInt()) { 0 -> 20; else -> g }
            found += rank.toLong() shl 40 or (strokes[i].toLong() and 0xFF shl 32) or cps[i].toLong()
        }
        found.sort()
        return IntArray(found.size) { found[it].toInt() }
    }
}
