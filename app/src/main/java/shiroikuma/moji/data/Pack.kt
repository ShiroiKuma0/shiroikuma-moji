package shiroikuma.moji.data

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * One file of the character data, as tools/unicode/build.py writes it: "MOJI", a format number, a
 * count, a table of sections (a four-letter tag, where it starts, how long it is), and the sections,
 * little-endian. The buffer is usually the file mapped into memory straight out of the APK: a
 * section is copied onto the heap only when it is asked for as an array.
 */
class Pack(source: ByteBuffer) {
    private val buffer: ByteBuffer = source.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    private val sections = HashMap<String, IntArray>()

    init {
        require(buffer.remaining() >= 12 && buffer.getInt(0) == MAGIC) { "not a pack of character data" }
        require(buffer.getInt(4) == FORMAT) { "character data of format ${buffer.getInt(4)}, this build reads $FORMAT" }
        val tag = ByteArray(4)
        repeat(buffer.getInt(8)) { i ->
            val at = 12 + 12 * i
            for (k in 0 until 4) tag[k] = buffer.get(at + k)
            sections[String(tag, Charsets.US_ASCII).trim { it <= ' ' }] = intArrayOf(buffer.getInt(at + 4), buffer.getInt(at + 8))
        }
    }

    private fun place(tag: String): IntArray = sections[tag] ?: error("the character data has no section $tag")

    /** The section as it lies in the file; positions in it count from 0. */
    fun bytes(tag: String): ByteBuffer {
        val (offset, length) = place(tag)
        val copy = buffer.duplicate()
        copy.position(offset).limit(offset + length)
        return copy.slice().order(ByteOrder.LITTLE_ENDIAN)
    }

    fun byteArray(tag: String): ByteArray = bytes(tag).let { b -> ByteArray(b.remaining()).also { b.get(it) } }

    fun ints(tag: String): IntArray = bytes(tag).asIntBuffer().let { b -> IntArray(b.remaining()).also { b.get(it) } }

    fun text(tag: String): String = String(byteArray(tag), Charsets.UTF_8)

    /** A section of lines, each of tab-separated fields. */
    fun rows(tag: String): List<List<String>> = text(tag).split('\n').filter { it.isNotEmpty() }.map { it.split('\t') }

    companion object {
        private const val MAGIC = 0x494A4F4D // "MOJI", little-endian
        const val FORMAT = 1
    }
}

/** Texts written end to end, with where each begins: read one at a time, never all at once. */
class Texts(private val offsets: IntArray, private val bytes: ByteBuffer) {
    val size: Int get() = offsets.size - 1

    operator fun get(i: Int): String {
        val from = offsets[i]
        val length = offsets[i + 1] - from
        if (length == 0) return ""
        val out = ByteArray(length)
        val copy = bytes.duplicate()
        copy.position(from)
        copy.get(out)
        return String(out, Charsets.UTF_8)
    }

    fun raw(i: Int): ByteArray {
        val from = offsets[i]
        val out = ByteArray(offsets[i + 1] - from)
        val copy = bytes.duplicate()
        copy.position(from)
        copy.get(out)
        return out
    }

    fun isEmpty(i: Int): Boolean = offsets[i + 1] == offsets[i]
}
