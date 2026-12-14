package shiroikuma.moji.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import shiroikuma.moji.Moji
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.font.Fonts
import shiroikuma.moji.sk.SkFont
import shiroikuma.moji.sk.SkFonts
import shiroikuma.moji.sk.SkUi

/** The colours a character is drawn in, read from the roles where the drawing is composed. */
class GlyphInk(val glyph: Int, val fallback: Int, val code: Int)

/**
 * Draws one character into a box, and decides how: by the chosen font (and whatever the system
 * falls back to), by the bundled fallback font where the system has no glyph — in the dimmer
 * fallback colour, so that it is seen to be one — as a dashed box with its short name for what has
 * no shape of its own (controls, blanks, invisible marks), or as an empty dashed box with the code
 * point when nothing can draw it. Only ever called on the main thread.
 */
object Glyphs {
    const val SYSTEM = 1
    const val FALLBACK = 2
    const val LABEL = 3
    const val MISSING = 4

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val probe = Paint()
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.MONOSPACE }
    private val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val metrics = Paint.FontMetrics()

    private var kinds = ByteArray(0)
    private var kindsFor = -1
    private var chosen: Typeface? = null
    private val labels = HashMap<Int, String>()

    /** Takes the chosen font of the characters; what was found out for another font is forgotten. */
    fun prepare(context: Context, ucd: Ucd) {
        val revision = SkUi.fontRevision
        if (kindsFor == revision && kinds.size == ucd.size) return
        kinds = ByteArray(ucd.size)
        kindsFor = revision
        chosen = SkFonts.typeface(context, SkUi.font(SkFont.GLYPH))
        probe.typeface = chosen
    }

    fun text(cp: Int, ucd: Ucd, ordinal: Int): String {
        val own = Moji.text(cp)
        // A mark that sits on another character is shown on the dotted circle.
        return if (ordinal >= 0 && ucd.category(ordinal)[0] == 'M') "◌" + own else own
    }

    fun kind(cp: Int, ordinal: Int, ucd: Ucd): Int {
        if (ordinal < 0 || ordinal >= kinds.size) return MISSING
        val known = kinds[ordinal].toInt()
        if (known != 0) return known
        val category = ucd.category(ordinal)
        val found = when {
            category == "Cc" || category == "Zs" || category == "Zl" || category == "Zp" || ucd.hasFlag(ordinal, Ucd.FLAG_IGNORABLE) -> LABEL
            probe.hasGlyph(Moji.text(cp)) -> SYSTEM
            Fonts.fallback(cp) != null -> FALLBACK
            else -> MISSING
        }
        kinds[ordinal] = found.toByte()
        return found
    }

    /** The short name a shapeless character is known by: "NBSP", "ZWJ", "VS16" — or its code point. */
    fun label(cp: Int, ucd: Ucd): String = labels.getOrPut(cp) {
        ucd.told(cp).firstOrNull { it.kind == Ucd.D_FORMAL && it.text.endsWith("\tabbreviation") }?.text?.substringBefore('\t')
            ?: cp.toString(16).uppercase().padStart(4, '0')
    }

    /**
     * Draws [cp] in the middle of the box at [left], [top]. [fill] is the share of the box's height
     * the letters take. A [typeface] given draws with that font and nothing else decides.
     */
    fun draw(canvas: Canvas, cp: Int, ordinal: Int, ucd: Ucd, left: Float, top: Float, width: Float, height: Float, ink: GlyphInk, fill: Float, typeface: Typeface? = null, color: Int? = null) {
        val kind = if (typeface != null) SYSTEM else kind(cp, ordinal, ucd)
        when (kind) {
            SYSTEM, FALLBACK -> {
                paint.typeface = typeface ?: if (kind == FALLBACK) Fonts.fallback(cp)?.typeface else chosen
                paint.color = color ?: if (kind == FALLBACK) ink.fallback else ink.glyph
                text(canvas, text(cp, ucd, ordinal), left, top, width, height, fill)
            }
            else -> {
                val inset = minOf(width, height) * 0.16f
                box.color = ink.fallback
                box.strokeWidth = maxOf(1f, height / 48f)
                box.pathEffect = DashPathEffect(floatArrayOf(height / 14f, height / 14f), 0f)
                val radius = height / 10f
                canvas.drawRoundRect(left + inset, top + inset, left + width - inset, top + height - inset, radius, radius, box)
                val words = if (kind == LABEL) label(cp, ucd) else cp.toString(16).uppercase().padStart(4, '0')
                small.color = color ?: ink.fallback
                var size = height * 0.26f
                small.textSize = size
                val room = width - 2.6f * inset
                val wide = small.measureText(words)
                if (wide > room) { size *= room / wide; small.textSize = size }
                if (size >= 5f) {
                    small.getFontMetrics(metrics)
                    canvas.drawText(words, left + width / 2, top + height / 2 - (metrics.ascent + metrics.descent) / 2, small)
                }
            }
        }
    }

    /** Draws any text — a sequence — in the middle of a box, with the chosen font. */
    fun drawText(canvas: Canvas, words: String, left: Float, top: Float, width: Float, height: Float, color: Int, fill: Float, typeface: Typeface? = null) {
        paint.typeface = typeface ?: chosen
        paint.color = color
        text(canvas, words, left, top, width, height, fill)
    }

    private fun text(canvas: Canvas, words: String, left: Float, top: Float, width: Float, height: Float, fill: Float) {
        var size = height * fill
        paint.textSize = size
        val wide = paint.measureText(words)
        val room = width * 0.94f
        if (wide > room && wide > 0f) { size *= room / wide; paint.textSize = size }
        paint.getFontMetrics(metrics)
        // Letters far taller than their size (stacked scripts) are brought back into the box.
        val tall = metrics.descent - metrics.ascent
        if (tall > height * 0.98f) { size *= height * 0.98f / tall; paint.textSize = size; paint.getFontMetrics(metrics) }
        val save = canvas.save()
        canvas.clipRect(left, top, left + width, top + height)
        canvas.drawText(words, left + width / 2, top + height / 2 - (metrics.ascent + metrics.descent) / 2, paint)
        canvas.restoreToCount(save)
    }

    /** Where the lines of the font lie for a glyph drawn into a box of [height] with [fill]: baseline, ascent, descent, as distances from the box's top. */
    fun lines(height: Float, fill: Float, typeface: Typeface?): FloatArray {
        paint.typeface = typeface ?: chosen
        paint.textSize = height * fill
        paint.getFontMetrics(metrics)
        val base = height / 2 - (metrics.ascent + metrics.descent) / 2
        return floatArrayOf(base, base + metrics.ascent, base + metrics.descent)
    }

    fun advance(words: String, height: Float, fill: Float, typeface: Typeface?): Float {
        paint.typeface = typeface ?: chosen
        paint.textSize = height * fill
        return paint.measureText(words)
    }
}
