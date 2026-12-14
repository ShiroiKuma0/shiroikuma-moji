package shiroikuma.moji

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.Toast
import shiroikuma.moji.font.Fonts
import shiroikuma.moji.sk.SkFont
import shiroikuma.moji.sk.SkFonts
import shiroikuma.moji.sk.SkLanguage
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkUi

/**
 * The home-screen widget: the favourite characters, as many as it has room for. A tap on one copies
 * it. Every colour comes from the roles and is set here, in code; the layouts carry none.
 */
class MojiWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { draw(context, manager, it) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = draw(context, manager, id)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_COPY) {
            val cp = intent.getIntExtra(EXTRA_CODE_POINT, -1)
            if (cp < 0) return
            val text = String(Character.toChars(cp))
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("", text))
            // From Android 13 on the system itself shows what was copied.
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, SkLanguage.wrap(context).getString(R.string.widget_copied, text), Toast.LENGTH_SHORT).show()
        } else super.onReceive(context, intent)
    }

    private fun draw(context: Context, manager: AppWidgetManager, id: Int) {
        SkUi.init(context)
        Store.init(context)
        Fonts.init(context)
        val density = context.resources.displayMetrics.density
        val options = manager.getAppWidgetOptions(id)
        val wide = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180)
        val tall = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110)
        val columns = (wide / 52).coerceIn(1, 10)
        val lines = (tall / 52).coerceIn(1, 8)
        val shown = Store.favourites.take(minOf(columns * lines, 48))
        val root = RemoteViews(context.packageName, R.layout.widget_root)
        root.setInt(R.id.widget_root, "setBackgroundColor", SkUi.argb(SkRole.GROUND))
        root.removeAllViews(R.id.widget_root)
        if (shown.isEmpty()) {
            val empty = RemoteViews(context.packageName, R.layout.widget_empty)
            empty.setTextViewText(R.id.widget_text, SkLanguage.wrap(context).getString(R.string.widget_empty))
            empty.setTextColor(R.id.widget_text, SkUi.argb(SkRole.TEXT_NOTE))
            empty.setOnClickPendingIntent(R.id.widget_text, PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            root.addView(R.id.widget_root, empty)
        } else {
            val side = (48 * density).toInt().coerceIn(48, 160)
            val chosen = SkFonts.typeface(context, SkUi.font(SkFont.GLYPH))
            val probe = Paint().apply { typeface = chosen }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
            val metrics = Paint.FontMetrics()
            for (line in 0 until lines) {
                val cells = shown.drop(line * columns).take(columns)
                if (cells.isEmpty()) break
                val row = RemoteViews(context.packageName, R.layout.widget_row)
                for (i in 0 until columns) {
                    val cell = RemoteViews(context.packageName, R.layout.widget_cell)
                    val cp = cells.getOrNull(i)
                    if (cp != null) {
                        val text = String(Character.toChars(cp))
                        val own = probe.hasGlyph(text)
                        paint.typeface = if (own) chosen else Fonts.fallback(cp)?.typeface
                        paint.color = SkUi.argb(if (own) SkRole.GLYPH else SkRole.GLYPH_FALLBACK)
                        paint.textSize = side * 0.62f
                        val width = paint.measureText(text)
                        if (width > side * 0.94f) paint.textSize *= side * 0.94f / width
                        paint.getFontMetrics(metrics)
                        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawText(text, side / 2f, side / 2f - (metrics.ascent + metrics.descent) / 2, paint)
                        cell.setImageViewBitmap(R.id.widget_cell, bitmap)
                        val copy = Intent(context, MojiWidget::class.java).setAction(ACTION_COPY).putExtra(EXTRA_CODE_POINT, cp)
                        cell.setOnClickPendingIntent(R.id.widget_cell, PendingIntent.getBroadcast(context, cp, copy, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                    }
                    row.addView(R.id.widget_row, cell)
                }
                root.addView(R.id.widget_root, row)
            }
        }
        manager.updateAppWidget(id, root)
    }

    companion object {
        const val ACTION_COPY = "shiroikuma.moji.action.WIDGET_COPY"
        const val EXTRA_CODE_POINT = "codePoint"

        /** Draws every widget anew: called when the favourites change. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, MojiWidget::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, MojiWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}
