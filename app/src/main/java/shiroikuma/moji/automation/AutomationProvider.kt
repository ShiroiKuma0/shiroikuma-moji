package shiroikuma.moji.automation

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONArray
import org.json.JSONObject
import shiroikuma.moji.sk.SkBackup

/**
 * The data door of the automation contract: export this app's backup into a descriptor the caller
 * opened, and take one back, for a caller that is identified ([AutomationCallers]: exact package
 * name, the uid, the pinned signing certificate). The payload never passes through call(): a
 * foreground service moves it, and the terminal answer comes back as a broadcast.
 *
 * "import" exists only here. The receiver beside it is open to every app and must never overwrite data.
 *
 * describe() answers from the manifest, an enum and string resources alone: a call can be what
 * starts the process, before the application has set anything up.
 */
class AutomationProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    /** Every method answers a Bundle with "result": "OK…" or "ERROR:…". A refusal is returned, never thrown. */
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle = runCatching {
        val app = context?.applicationContext ?: return@runCatching answer("ERROR:not ready")
        when (val verdict = AutomationCallers.verify(app, callingPackage)) {
            is AutomationCallers.Verdict.Refused -> return@runCatching answer(verdict.why)
            AutomationCallers.Verdict.Allowed -> Unit
        }
        AutomationAuth.refuse(app, extras?.getString(TOKEN))?.let { return@runCatching answer(it) }
        when (method) {
            "describe" -> answer(describe(app))
            "export" -> start(app, extras, importing = false)
            "import" -> start(app, extras, importing = true)
            "cancel" -> { AutomationJobs.cancel(extras?.getString(JOB_ID)); answer("OK:cancelled") }
            else -> answer("ERROR:unknown method: $method")
        }
    }.getOrElse { answer("ERROR:" + AutomationSupport.oneLine(it)) }

    private fun describe(app: Context): String {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        return "OK:" + JSONObject().apply {
            put("app_id", app.packageName)
            put("version_code", PackageInfoCompat.getLongVersionCode(info))
            put("version_name", info.versionName.orEmpty())
            put("format", SkBackup.VERSION)
            put("min_format_readable", 1)
            // An import writes this app's own preferences and font files; nothing needs a launch or a grant first.
            put("requires_launch_first", false)
            put("requires_permissions", JSONArray())
            put("contains", JSONArray(SkBackup.Cat.defaults.map { app.getString(it.label) }))
        }
    }

    /**
     * Hands a copy of the descriptor to the service and returns. The one in [extras] belongs to
     * the binder call and is closed when call() returns, so it is duplicated here. When the
     * service cannot be started, the copy is closed and the job dropped before the refusal is
     * returned: no "OK" is ever given for a job that will not run.
     */
    private fun start(app: Context, extras: Bundle?, importing: Boolean): Bundle {
        @Suppress("DEPRECATION")
        val fd = extras?.getParcelable<ParcelFileDescriptor>(FD) ?: return answer("ERROR:no descriptor")
        val copy = runCatching { fd.dup() }.getOrNull() ?: return answer("ERROR:descriptor unusable")
        val job = AutomationJobs.begin()
        return try {
            AutomationDataService.start(app, job, copy, importing, extras)
            answer("OK:$job")
        } catch (e: Exception) {
            AutomationJobs.finish(job)
            AutomationDataService.abandon(job)
            runCatching { copy.close() }
            answer(AutomationSupport.refusal(app, e))
        }
    }

    private fun answer(result: String) = Bundle().apply { putString(RESULT, result) }

    // Reached by call() only; the rest refuses, so that "wrong door" never reads as "no data".
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? =
        throw UnsupportedOperationException("automation is call() only")
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("automation is call() only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = throw UnsupportedOperationException("automation is call() only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int =
        throw UnsupportedOperationException("automation is call() only")

    companion object {
        const val RESULT = "result"
        const val FD = "fd"
        const val TOKEN = "token"
        const val JOB_ID = "job_id"
        const val ITEMS = "items"
        const val REPLY_ACTION = "reply_action"
        const val REPLY_PACKAGE = "reply_package"
        const val PROGRESS_ACTION = "progress_action"
    }
}
