package shiroikuma.moji.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import shiroikuma.moji.Moji
import shiroikuma.moji.data.Ucd
import shiroikuma.moji.diag.Diag
import shiroikuma.moji.font.Fonts
import shiroikuma.moji.sk.SkFont
import shiroikuma.moji.sk.SkFonts
import shiroikuma.moji.sk.SkUi

/**
 * Finding a character by its shape. Every character worth comparing is drawn once, small, cut to
 * its ink, brought to a 16 × 16 picture and blurred — its signature. A drawing is brought to the
 * same form, and the characters whose signatures lie nearest to it are the answer. The signatures
 * are made the first time they are asked for, on a thread of their own, and kept in the cache.
 */
object Shapes {
    private const val N = 16
    private const val DIM = N * N
    private const val SIDE = 48
    private const val FORMAT = 2

    /** How far the signatures are made, 0–100; 100 when they are ready. */
    var progress by mutableIntStateOf(0)
        private set

    private var ordinals = IntArray(0)
    private var aspects = ByteArray(0)
    private var signatures = ByteArray(0)
    private var started = false

    fun prepare(context: Context, ucd: Ucd) {
        if (started) return
        started = true
        val app = context.applicationContext
        val font = SkUi.font(SkFont.GLYPH)
        thread(name = "shapes") {
            val begun = System.nanoTime()
            val file = File(app.cacheDir, "shapes-$FORMAT-${ucd.unicodeVersion}-${font.hashCode().toUInt().toString(16)}.bin")
            if (!runCatching { read(file) }.getOrDefault(false)) {
                build(app, ucd, font)
                runCatching { write(file) }
                Diag.trace(app, "shapes made: ${ordinals.size} in ${(System.nanoTime() - begun) / 1_000_000} ms")
            } else Diag.trace(app, "shapes read: ${ordinals.size} in ${(System.nanoTime() - begun) / 1_000_000} ms")
            progress = 100
        }
    }

    private fun read(file: File): Boolean {
        if (!file.isFile) return false
        DataInputStream(file.inputStream().buffered(1 shl 16)).use { input ->
            val count = input.readInt()
            if (count <= 0 || file.length() != 4L + count * (4L + 1 + DIM)) return false
            val o = IntArray(count) { input.readInt() }
            val a = ByteArray(count).also { input.readFully(it) }
            val s = ByteArray(count * DIM).also { input.readFully(it) }
            ordinals = o; aspects = a; signatures = s
        }
        return true
    }

    private fun write(file: File) {
        file.parentFile?.listFiles()?.filter { it.name.startsWith("shapes-") && it != file }?.forEach { it.delete() }
        DataOutputStream(file.outputStream().buffered(1 shl 16)).use { out ->
            out.writeInt(ordinals.size)
            ordinals.forEach { out.writeInt(it) }
            out.write(aspects)
            out.write(signatures)
        }
    }

    /** The characters that are compared: everything with a shape of its own outside the huge blocks, and of the ideographs those taught in Japan. */
    private fun candidates(ucd: Ucd): IntArray {
        val out = ArrayList<Int>()
        val han = Moji.han()
        for (block in ucd.blocks) {
            val huge = block.count > 2500
            for (o in block.firstOrdinal until block.firstOrdinal + block.count) {
                val category = ucd.category(o)
                if (category[0] == 'C' || category[0] == 'Z' || category[0] == 'M' || ucd.hasFlag(o, Ucd.FLAG_IGNORABLE)) continue
                if (huge && (han == null || han.gradeOf(ucd.codePoint(o)) == 0)) continue
                out += o
            }
        }
        return out.toIntArray()
    }

    private fun build(context: Context, ucd: Ucd, font: String) {
        val list = candidates(ucd)
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val chosen = SkFonts.typeface(context, font)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER }
        val probe = Paint().apply { typeface = chosen }
        val pixels = IntArray(SIDE * SIDE)
        val keptOrdinals = IntArray(list.size)
        val keptAspects = ByteArray(list.size)
        val kept = ByteArray(list.size * DIM)
        val signature = FloatArray(DIM)
        val metrics = Paint.FontMetrics()
        var n = 0
        for ((at, o) in list.withIndex()) {
            if (at and 0x1FF == 0) progress = min(99, at * 100 / list.size)
            val cp = ucd.codePoint(o)
            val text = Moji.text(cp)
            paint.typeface = if (probe.hasGlyph(text)) chosen else (Fonts.fallback(cp)?.typeface ?: continue)
            paint.textSize = 30f
            val wide = paint.measureText(text)
            if (wide > SIDE - 6f) paint.textSize = 30f * (SIDE - 6f) / wide
            paint.getFontMetrics(metrics)
            val tall = metrics.descent - metrics.ascent
            if (tall > SIDE - 4f) { paint.textSize *= (SIDE - 4f) / tall; paint.getFontMetrics(metrics) }
            canvas.drawColor(0, PorterDuff.Mode.CLEAR)
            canvas.drawText(text, SIDE / 2f, SIDE / 2f - (metrics.ascent + metrics.descent) / 2, paint)
            bitmap.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
            val aspect = sign(pixels, signature) ?: continue
            keptOrdinals[n] = o
            keptAspects[n] = aspect
            for (i in 0 until DIM) kept[n * DIM + i] = (signature[i] * 255f).toInt().coerceIn(0, 255).toByte()
            n++
        }
        bitmap.recycle()
        ordinals = keptOrdinals.copyOf(n)
        aspects = keptAspects.copyOf(n)
        signatures = kept.copyOf(n * DIM)
    }

    /**
     * Makes the signature of the picture in [pixels] (SIDE × SIDE, the ink in the alpha) into [out],
     * of length 1. Returns how much wider than tall the ink is, as 8 × the logarithm — or null when
     * there is no ink.
     */
    private fun sign(pixels: IntArray, out: FloatArray): Byte? {
        var left = SIDE; var top = SIDE; var right = -1; var bottom = -1
        for (y in 0 until SIDE) for (x in 0 until SIDE) if (pixels[y * SIDE + x] ushr 24 > 48) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
        if (right < 0) return null
        val w = right - left + 1
        val h = bottom - top + 1
        // A dot and a dash are told apart by their proportions; neither is stretched to a square.
        val scale = (N - 2f) / max(w, h)
        val dx = (N - w * scale) / 2
        val dy = (N - h * scale) / 2
        val raw = FloatArray(DIM)
        for (y in top..bottom) for (x in left..right) {
            val a = pixels[y * SIDE + x] ushr 24
            if (a == 0) continue
            val tx = ((x - left + 0.5f) * scale + dx).toInt().coerceIn(0, N - 1)
            val ty = ((y - top + 0.5f) * scale + dy).toInt().coerceIn(0, N - 1)
            raw[ty * N + tx] += a.toFloat()
        }
        var peak = 0f
        for (v in raw) if (v > peak) peak = v
        if (peak <= 0f) return null
        // Ink or none, softened to its neighbours: a line drawn a little off still meets the line of the glyph.
        for (i in 0 until DIM) raw[i] = min(1f, raw[i] / (peak * 0.35f))
        var sum = 0f
        for (y in 0 until N) for (x in 0 until N) {
            var v = 0f
            for (j in -1..1) for (i in -1..1) {
                val xx = x + i; val yy = y + j
                if (xx in 0 until N && yy in 0 until N) v += raw[yy * N + xx] * (if (i == 0 && j == 0) 4f else if (i == 0 || j == 0) 2f else 1f)
            }
            out[y * N + x] = v
            sum += v * v
        }
        val length = sqrt(sum)
        if (length <= 0f) return null
        for (i in 0 until DIM) out[i] /= length
        return (8f * ln(w.toFloat() / h)).toInt().coerceIn(-127, 127).toByte()
    }

    /** The ordinals of the characters nearest in shape to the [strokes] (points in any one scale), the nearest first. */
    fun match(strokes: List<List<Pair<Float, Float>>>, limit: Int = 120): IntArray {
        if (progress < 100 || ordinals.isEmpty()) return IntArray(0)
        val points = strokes.flatten()
        if (points.isEmpty()) return IntArray(0)
        val minX = points.minOf { it.first }; val maxX = points.maxOf { it.first }
        val minY = points.minOf { it.second }; val maxY = points.maxOf { it.second }
        val span = max(max(maxX - minX, maxY - minY), 1f)
        val room = SIDE - 10f
        val k = room / span
        val ox = (SIDE - (maxX - minX) * k) / 2 - minX * k
        val oy = (SIDE - (maxY - minY) * k) / 2 - minY * k
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        for (stroke in strokes) {
            if (stroke.isEmpty()) continue
            val path = Path()
            path.moveTo(stroke[0].first * k + ox, stroke[0].second * k + oy)
            if (stroke.size == 1) path.lineTo(stroke[0].first * k + ox + 0.1f, stroke[0].second * k + oy)
            for (i in 1 until stroke.size) path.lineTo(stroke[i].first * k + ox, stroke[i].second * k + oy)
            canvas.drawPath(path, paint)
        }
        val pixels = IntArray(SIDE * SIDE)
        bitmap.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        bitmap.recycle()
        val drawn = FloatArray(DIM)
        val aspect = sign(pixels, drawn) ?: return IntArray(0)
        val count = ordinals.size
        val scores = FloatArray(count)
        val s = signatures
        for (n in 0 until count) {
            var dot = 0f
            val base = n * DIM
            for (i in 0 until DIM) dot += drawn[i] * (s[base + i].toInt() and 0xFF)
            scores[n] = dot / 255f - 0.22f * min(1f, abs(aspects[n] - aspect) / 8f)
        }
        return (0 until count).sortedByDescending { scores[it] }.take(limit).map { ordinals[it] }.toIntArray()
    }
}
