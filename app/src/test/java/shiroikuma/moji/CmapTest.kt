package shiroikuma.moji

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import shiroikuma.moji.font.Coverage

class CmapTest {
    private fun font(name: String) = Coverage.read(ByteBuffer.wrap(File("src/main/assets/fonts/$name").readBytes()))

    @Test fun theFallbackFontsSayWhatTheyCover() {
        val lower = font("unifont.otf")
        val upper = font("unifont_upper.otf")
        assertTrue(lower.has(0x41) && lower.has(0x2190) && lower.has(0x6587) && lower.has(0xFFFD))
        assertFalse(lower.has(0x1F600))
        assertTrue(upper.has(0x1F600) && upper.has(0x10840))
        assertFalse(upper.has(0x41))
        assertEquals(112, lower.count(0x2190, 0x21FF))
        assertTrue(Coverage.read(ByteBuffer.wrap(ByteArray(64))).isEmpty)
    }
}
