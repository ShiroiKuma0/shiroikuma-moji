package shiroikuma.moji.diag

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The writing of a diagnostic line, with nothing of the UI in it. A file is "moji-<kind>_<yyyy-MM-dd>.txt" —
 * never ".log", which the phone's clean-up deletes — opened, appended to and closed for every
 * line, so a file deleted under the app is simply made again.
 */
object DiagFile {
    const val APP = "moji"
    const val TRACE = "trace"

    /** A day's file grows no larger than this, so that a recording gone wild cannot fill the phone. */
    private const val DAY_CAP = 64L * 1024 * 1024

    /** The app's own diag directory, readable over adb without a permission; null while the storage is not there. */
    fun dir(context: Context): File? = context.getExternalFilesDir(null)?.let { File(it, "diag").apply { mkdirs() } }

    fun append(context: Context, kind: String, line: String) {
        val dir = dir(context) ?: return
        val now = Date()
        runCatching {
            val file = File(dir, "$APP-${kind}_" + SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(now) + ".txt")
            if (file.length() < DAY_CAP) file.appendText(SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(now) + " " + line + "\n")
        }
    }
}
