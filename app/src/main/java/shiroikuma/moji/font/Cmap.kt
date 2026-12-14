package shiroikuma.moji.font

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Which characters a font file has a glyph for, read from its "cmap" table: ascending runs of code
 * points, first and last. The system can only say whether SOME font of its fallback chain draws a
 * character; this says whether THIS font does.
 */
class Coverage(private val runs: IntArray) {
    val isEmpty: Boolean get() = runs.isEmpty()

    fun has(cp: Int): Boolean {
        var low = 0
        var high = runs.size / 2 - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cp < runs[2 * mid]) high = mid - 1 else if (cp > runs[2 * mid + 1]) low = mid + 1 else return true
        }
        return false
    }

    /** How many code points from [first] to [last] the font covers. */
    fun count(first: Int, last: Int): Int {
        var n = 0
        var i = 0
        while (i < runs.size) {
            val a = maxOf(runs[i], first)
            val b = minOf(runs[i + 1], last)
            if (a <= b) n += b - a + 1
            if (runs[i] > last) break
            i += 2
        }
        return n
    }

    companion object {
        val NONE = Coverage(IntArray(0))

        /** The coverage of the font in [file] — of its font number [index] when it is a collection. Empty when it cannot be read. */
        fun read(file: ByteBuffer, index: Int = 0): Coverage = runCatching { parse(file.duplicate().order(ByteOrder.BIG_ENDIAN), index) }.getOrDefault(NONE)

        private fun parse(b: ByteBuffer, index: Int): Coverage {
            var font = 0
            if (b.getInt(0) == 0x74746366) { // "ttcf"
                val count = b.getInt(8)
                font = b.getInt(12 + 4 * index.coerceIn(0, count - 1))
            }
            val tables = b.getShort(font + 4).toInt() and 0xFFFF
            var cmap = -1
            for (i in 0 until tables) {
                val at = font + 12 + 16 * i
                if (b.getInt(at) == 0x636D6170) { cmap = b.getInt(at + 8); break } // "cmap"
            }
            if (cmap < 0) return NONE
            // The widest table wins: the one for all of Unicode over the one for its first plane.
            var best = -1
            var bestRank = -1
            for (i in 0 until (b.getShort(cmap + 2).toInt() and 0xFFFF)) {
                val at = cmap + 4 + 8 * i
                val platform = b.getShort(at).toInt() and 0xFFFF
                val encoding = b.getShort(at + 2).toInt() and 0xFFFF
                val table = cmap + b.getInt(at + 4)
                val format = b.getShort(table).toInt() and 0xFFFF
                val rank = when {
                    format == 12 || format == 13 -> 3
                    format == 4 && (platform == 0 || platform == 3 && encoding == 1) -> 2
                    format == 4 -> 1
                    else -> -1
                }
                if (rank > bestRank) { bestRank = rank; best = table }
            }
            if (best < 0) return NONE
            val runs = ArrayList<Int>()
            fun add(first: Int, last: Int) {
                if (runs.isNotEmpty() && first <= runs[runs.size - 1] + 1) { if (last > runs[runs.size - 1]) runs[runs.size - 1] = last }
                else { runs += first; runs += last }
            }
            when (b.getShort(best).toInt() and 0xFFFF) {
                12, 13 -> {
                    val groups = b.getInt(best + 12)
                    for (g in 0 until groups) {
                        val at = best + 16 + 12 * g
                        // In format 12 a group that begins at glyph 0 begins with the "missing" glyph.
                        add(b.getInt(at), b.getInt(at + 4))
                    }
                }
                4 -> {
                    val segments = (b.getShort(best + 6).toInt() and 0xFFFF) / 2
                    val ends = best + 14
                    val starts = ends + 2 * segments + 2
                    val deltas = starts + 2 * segments
                    val offsets = deltas + 2 * segments
                    for (s in 0 until segments) {
                        val last = b.getShort(ends + 2 * s).toInt() and 0xFFFF
                        val first = b.getShort(starts + 2 * s).toInt() and 0xFFFF
                        if (first == 0xFFFF) continue
                        val offset = b.getShort(offsets + 2 * s).toInt() and 0xFFFF
                        if (offset == 0) {
                            val delta = b.getShort(deltas + 2 * s).toInt()
                            // A whole run maps to glyph 0 only where the delta leads there, at one code at most.
                            var from = first
                            for (c in first..minOf(last, 0xFFFE)) {
                                if ((c + delta) and 0xFFFF == 0) { if (from < c) add(from, c - 1); from = c + 1 }
                            }
                            if (from <= minOf(last, 0xFFFE)) add(from, minOf(last, 0xFFFE))
                        } else {
                            var from = -1
                            for (c in first..minOf(last, 0xFFFE)) {
                                val glyph = b.getShort(offsets + 2 * s + offset + 2 * (c - first)).toInt() and 0xFFFF
                                if (glyph != 0) { if (from < 0) from = c } else if (from >= 0) { add(from, c - 1); from = -1 }
                            }
                            if (from >= 0) add(from, minOf(last, 0xFFFE))
                        }
                    }
                }
            }
            // Runs need not come sorted from a format 4 table with odd segments: put them in order.
            val pairs = (0 until runs.size / 2).map { runs[2 * it] to runs[2 * it + 1] }.sortedBy { it.first }
            val merged = ArrayList<Int>()
            for ((first, last) in pairs) {
                if (merged.isNotEmpty() && first <= merged[merged.size - 1] + 1) { if (last > merged[merged.size - 1]) merged[merged.size - 1] = last }
                else { merged += first; merged += last }
            }
            return Coverage(merged.toIntArray())
        }
    }
}
