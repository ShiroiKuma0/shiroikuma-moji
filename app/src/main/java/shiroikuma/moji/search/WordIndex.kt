package shiroikuma.moji.search

import java.nio.ByteBuffer
import shiroikuma.moji.data.Pack

/**
 * The words characters are found by, in the order of [String.compareTo], and for each word the
 * characters it finds with the field it was seen in: (ordinal shl 3 or field), ascending, each
 * written as its difference to the one before in groups of seven bits.
 */
class WordIndex(pack: Pack) {
    val words: Array<String> = pack.text("WORD").split('\n').toTypedArray()
    private val offsets: IntArray = pack.ints("POFF")
    private val postings: ByteBuffer = pack.bytes("POST")

    /** How many words the name of each character has: of two that match alike, the shorter name is the nearer. */
    val nameWords: ByteArray = pack.byteArray("NTOK")

    /** Calls [each] with the ordinal and the field of every character [word] finds. */
    inline fun forEach(word: Int, each: (ordinal: Int, field: Int) -> Unit) {
        val raw = raw(word)
        var at = 0
        var value = 0
        while (at < raw.size) {
            var delta = 0
            var shift = 0
            while (true) {
                val b = raw[at++].toInt()
                delta = delta or (b and 0x7F shl shift)
                if (b and 0x80 == 0) break
                shift += 7
            }
            value += delta
            each(value ushr 3, value and 7)
        }
    }

    fun raw(word: Int): ByteArray {
        val out = ByteArray(offsets[word + 1] - offsets[word])
        val copy = postings.duplicate()
        copy.position(offsets[word])
        copy.get(out)
        return out
    }

    /** The place of [word], or of the first word after it, negated and less one, as [java.util.Arrays.binarySearch] says it. */
    fun find(word: String): Int = words.binarySearch(word)

    companion object {
        const val F_NAME = 0
        const val F_ALIAS = 1
        const val F_KEYWORD = 2
        const val F_SYNONYM = 3
        /** The meaning of an ideograph, said in one word. */
        const val F_HAN = 4
        /** A note of the standard, or a keyword of a character this one is related to. */
        const val F_FAINT = 5
        /** Any other word in the meaning of an ideograph. */
        const val F_HAN_MINOR = 6
        /** The name of the block, which the index does not hold: the search adds it. */
        const val F_BLOCK = 7
    }
}
