package shiroikuma.moji

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.FileInputStream
import java.nio.channels.FileChannel
import kotlin.concurrent.thread
import shiroikuma.moji.data.Han
import shiroikuma.moji.data.Pack
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.diag.Diag
import shiroikuma.moji.font.Fonts
import shiroikuma.moji.search.Search
import shiroikuma.moji.search.WordIndex

/**
 * The character data as the app holds it: mapped into memory out of the APK when the app starts, on
 * a thread of its own. [ucd] is null until that is done, and a screen that needs it shows nothing
 * but a line saying so.
 */
object Moji {
    var ucd by mutableStateOf<Ucd?>(null)
        private set
    var failure by mutableStateOf<String?>(null)
        private set

    lateinit var search: Search
        private set

    private lateinit var app: Context
    private var hanPack: Han? = null
    private var started = false

    fun init(context: Context) {
        if (started) return
        started = true
        app = context.applicationContext
        Fonts.init(app)
        thread(name = "character-data") {
            val begun = System.nanoTime()
            runCatching {
                val data = Ucd(pack("core.bin"))
                val index = WordIndex(pack("index.bin"))
                search = Search(data, index, ::han) { name -> Fonts.find(app, name)?.coverage?.let { c -> { cp: Int -> c.has(cp) } } }
                // Read here, not when the first cell is drawn: the grid asks them of every character without a system glyph.
                Fonts.lower.coverage
                Fonts.upper.coverage
                ucd = data
                Diag.trace(app, "character data: ${data.size} characters of Unicode ${data.unicodeVersion}, ${index.words.size} words, ${(System.nanoTime() - begun) / 1_000_000} ms")
            }.onFailure {
                failure = it.toString()
                Diag.trace(app, "character data failed: $it")
            }
        }
    }

    /** The ideographs; opened when first asked for, which takes a moment — never on the main thread first. */
    fun han(): Han? = synchronized(this) {
        hanPack ?: runCatching {
            val begun = System.nanoTime()
            Han(pack("han.bin")).also { hanPack = it; Diag.trace(app, "ideograph data: ${it.size}, ${(System.nanoTime() - begun) / 1_000_000} ms") }
        }.getOrNull()
    }

    private fun pack(name: String): Pack = app.assets.openFd("unicode/$name").use { fd ->
        FileInputStream(fd.fileDescriptor).channel.use { Pack(it.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.length)) }
    }

    fun hex(cp: Int): String = "U+" + cp.toString(16).uppercase().padStart(4, '0')
    fun text(cp: Int): String = String(Character.toChars(cp))
}
