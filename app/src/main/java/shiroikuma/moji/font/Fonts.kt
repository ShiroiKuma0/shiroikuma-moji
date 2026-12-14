package shiroikuma.moji.font

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.SystemFonts
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import shiroikuma.moji.diag.Diag
import shiroikuma.moji.sk.SkFonts

/**
 * A font the app can look into: one of the two bundled fallback fonts, a font file imported on the
 * UI page, or a font file of the system. Its coverage is read from the file itself, when first asked.
 */
class FontRef(val id: String, val label: String, val kind: Kind, private val file: File?, private val asset: String?, private val ttcIndex: Int, private val context: Context) {
    enum class Kind { BUNDLED, IMPORTED, SYSTEM }

    val coverage: Coverage by lazy {
        val started = System.nanoTime()
        val found = runCatching { bytes()?.let { Coverage.read(it, ttcIndex) } }.getOrNull() ?: Coverage.NONE
        Diag.trace(context, "font read: $id, ${(System.nanoTime() - started) / 1_000_000} ms" + if (found.isEmpty) ", nothing found" else "")
        found
    }

    val typeface: Typeface? by lazy {
        runCatching {
            when {
                asset != null -> Typeface.createFromAsset(context.assets, asset)
                file != null && ttcIndex > 0 -> Typeface.Builder(file).setTtcIndex(ttcIndex).build()
                file != null -> Typeface.createFromFile(file)
                else -> null
            }
        }.getOrNull()
    }

    private fun bytes(): ByteBuffer? = when {
        // The bundled fonts are compressed in the APK, so they are read, not mapped; only the character map is kept of it.
        asset != null -> context.assets.open(asset).use { ByteBuffer.wrap(it.readBytes()) }
        file != null -> FileInputStream(file).channel.use { it.map(FileChannel.MapMode.READ_ONLY, 0, it.size()) }
        else -> null
    }
}

object Fonts {
    const val UNIFONT = "@unifont"
    const val UNIFONT_UPPER = "@unifont-upper"

    private var bundled: List<FontRef> = emptyList()
    private var system: List<FontRef>? = null
    private val imported = HashMap<String, FontRef>()

    fun init(context: Context) {
        val app = context.applicationContext
        if (bundled.isEmpty()) bundled = listOf(
            FontRef(UNIFONT, "GNU Unifont", FontRef.Kind.BUNDLED, null, "fonts/unifont.otf", 0, app),
            FontRef(UNIFONT_UPPER, "GNU Unifont Upper", FontRef.Kind.BUNDLED, null, "fonts/unifont_upper.otf", 0, app),
        )
    }

    val lower: FontRef get() = bundled[0]
    val upper: FontRef get() = bundled[1]

    /** The bundled font that draws [cp] when no font of the system does; null when neither has it. */
    fun fallback(cp: Int): FontRef? = when {
        bundled.isEmpty() -> null
        lower.coverage.has(cp) -> lower
        upper.coverage.has(cp) -> upper
        else -> null
    }

    fun bundled(): List<FontRef> = bundled

    fun imported(context: Context): List<FontRef> = synchronized(imported) {
        val names = SkFonts.imported(context)
        imported.keys.retainAll(names.toSet())
        names.map { name -> imported.getOrPut(name) { FontRef(name, SkFonts.label(context, name), FontRef.Kind.IMPORTED, File(SkFonts.dir(context), name), null, 0, context.applicationContext) } }
    }

    /** The font files of the system, each once; empty before Android 10, which does not tell them. */
    fun system(context: Context): List<FontRef> = synchronized(this) {
        system ?: run {
            val found = if (Build.VERSION.SDK_INT < 29) emptyList() else runCatching {
                SystemFonts.getAvailableFonts().mapNotNull { f -> f.file?.let { it to f.ttcIndex } }.distinct().sortedBy { it.first.name.lowercase() + it.second }
                    .map { (file, index) -> FontRef("sys:" + file.name + if (index > 0) "#$index" else "", file.nameWithoutExtension + if (index > 0) " #$index" else "", FontRef.Kind.SYSTEM, file, null, index, context.applicationContext) }
            }.getOrDefault(emptyList())
            system = found
            found
        }
    }

    fun all(context: Context): List<FontRef> = bundled + imported(context) + system(context)

    fun byId(context: Context, id: String): FontRef? = all(context).firstOrNull { it.id == id }

    /** The font a "font:" filter names: by its id, or by a part of its name, imported fonts before the system's. */
    fun find(context: Context, query: String): FontRef? {
        val q = query.lowercase()
        val fonts = imported(context) + bundled + system(context)
        return fonts.firstOrNull { it.id.equals(query, true) } ?: fonts.firstOrNull { it.label.lowercase().replace(" ", "").contains(q.replace("_", "").replace("-", "")) || it.id.lowercase().contains(q) }
    }

    /** The system's font files that have a glyph for [cp]. Reads every font once, so call it off the main thread. */
    fun systemFontsWith(context: Context, cp: Int): List<FontRef> = system(context).filter { it.coverage.has(cp) }
}
