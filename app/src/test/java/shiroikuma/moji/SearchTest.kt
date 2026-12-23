package shiroikuma.moji

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import shiroikuma.moji.data.Han
import shiroikuma.moji.data.Pack
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.search.Search
import shiroikuma.moji.search.WordIndex

class SearchTest {
    companion object {
        private fun pack(name: String) = Pack(ByteBuffer.wrap(File("src/main/assets/unicode/$name").readBytes()))
        val ucd by lazy { Ucd(pack("core.bin")) }
        val han by lazy { Han(pack("han.bin")) }
        val search by lazy { Search(ucd, WordIndex(pack("index.bin")), { han }) }
    }

    private fun find(query: String, regex: Boolean = false): List<Int> = search.search(query, regex).ordinals.map { ucd.codePoint(it) }
    private fun hex(cps: List<Int>) = cps.joinToString(" ") { it.toString(16).uppercase() }

    @Test fun everyCharacterHasItsPlaceAndItsName() {
        assertEquals(172873, ucd.size)
        assertEquals("18.0.0", ucd.unicodeVersion)
        var last = -1
        for (o in 0 until ucd.size) {
            val cp = ucd.codePoint(o)
            assertTrue(cp > last)
            assertEquals(o, ucd.ordinal(cp))
            last = cp
        }
        File("../.scratch/ucd/UnicodeData.txt").takeIf { it.exists() }?.forEachLine { line ->
            val f = line.split(';')
            if (!f[1].startsWith("<")) assertEquals(f[1], ucd.name(f[0].toInt(16)))
        }
        assertEquals("CJK UNIFIED IDEOGRAPH-6587", ucd.name(0x6587))
        assertEquals("HANGUL SYLLABLE GAG", ucd.name(0xAC01))
        assertEquals("HANGUL SYLLABLE HIH", ucd.name(0xD7A3))
        assertEquals("NULL", ucd.label(0))
        assertEquals("", ucd.name(0xE000))
        assertEquals("Arrows", ucd.blockOf(0x2190)?.name)
        assertEquals("矢印", ucd.blockOf(0x2190)?.nameJa)
    }

    /** The queries the app was written for, each with what has to be among the first hits. */
    @Test fun golden() {
        val failures = ArrayList<String>()
        File("src/test/resources/search-golden.tsv").forEachLine { line ->
            if (line.isBlank() || line.startsWith("#")) return@forEachLine
            val (query, within, expected) = line.split('\t')
            val hits = find(query)
            val top = hits.take(within.toInt())
            val missing = expected.split(' ').map { it.toInt(16) }.filter { it !in top }
            if (missing.isNotEmpty()) failures += "“$query”: ${hex(missing)} not in the first $within of ${hits.size}: ${hex(hits.take(12))}"
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun regularExpressions() {
        val caron = find("/^LATIN .* WITH CARON$/")
        assertTrue(0x010D in caron && 0x017D in caron && 0x00E9 !in caron)
        assertEquals(listOf(0x2190), find("^leftwards arrow$", regex = true))
        assertTrue(search.search("/(/").error != null)
    }

    @Test fun filters() {
        assertEquals(112, find("block:arrows").size)
        assertTrue(find("arrow block:arrows").all { it in 0x2190..0x21FF })
        assertTrue(find("script:grek cat:Lu").all { ucd.category(ucd.ordinal(it)) == "Lu" })
        assertTrue(find("age:18").isNotEmpty() && find("age:18").all { ucd.ageOf(ucd.ordinal(it)) == "18.0" })
        assertTrue(find("num:19").let { 0x249A in it && 0x2472 in it && 0x2473 !in it })
        assertTrue(find("bidi:AN").let { 0x0660 in it && 0x0041 !in it })
        assertTrue(find("eaw:F").let { 0xFF21 in it && 0x0041 !in it })
        assertTrue(find("ccc:230").let { 0x0301 in it && 0x0041 !in it })
        assertTrue(find("is:mirrored").let { 0x0028 in it && 0x0041 !in it })
        assertTrue(find("strokes:4").let { 0x6587 in it && 0x5C71 !in it })
        assertTrue(find("grade:1").let { 0x5C71 in it && 0x9B31 !in it })
        assertTrue(0x6587 in find("han:bun").take(40))
        assertTrue(0x5C71 in find("han:やま").take(5))
        assertTrue(0x6587 in find("han:wen").take(60))
    }

    @Test fun ideographs() {
        assertEquals(67, han.radicalOf(0x6587))
        assertEquals(4, han.strokesOf(0x6587))
        assertTrue(han.readings(0x6587)!!.kana.contains("ブン"))
        assertTrue(han.definition(0x6587).contains("literature"))
        assertTrue(0x6587 in han.byRadical(67, 0))
        assertEquals(214, han.radicals.size)
    }
}
