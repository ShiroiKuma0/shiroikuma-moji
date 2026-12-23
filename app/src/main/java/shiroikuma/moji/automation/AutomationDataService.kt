package shiroikuma.moji.automation

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shiroikuma.moji.R
import shiroikuma.moji.sk.SkBackup
import shiroikuma.moji.sk.SkUi

/**
 * Where an export or import through the data door runs. The descriptor arrives through [HANDOVER]
 * (one open copy, one owner) and is closed here on every way out; the job id the provider gave
 * out is what every progress line and the one terminal reply carry.
 */
class AutomationDataService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // The order is: read the extras, go foreground inside a try, take the descriptor, then the early returns.
        val importing = intent?.getBooleanExtra(IMPORTING, false) == true
        val job = intent?.getStringExtra(JOB)
        val replyAction = intent?.getStringExtra(AutomationProvider.REPLY_ACTION)
        val replyPackage = intent?.getStringExtra(AutomationProvider.REPLY_PACKAGE)
        val replied = AtomicBoolean(false)
        val reply: (String) -> Unit = { result ->
            if (job != null && replied.compareAndSet(false, true)) {
                AutomationJobs.finish(job)
                AutomationSupport.send(applicationContext, replyAction, replyPackage) {
                    putExtra(AutomationProvider.JOB_ID, job)
                    putExtra(AutomationProvider.RESULT, result)
                }
            }
        }
        val refused = try {
            AutomationSupport.foreground(
                this, NOTIFICATION, if (importing) R.string.sk_automation_importing else R.string.sk_automation_exporting,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
            null
        } catch (e: Exception) {
            e
        }
        val fd = job?.let { HANDOVER.remove(it) }
        if (refused != null) {
            // The provider has answered "OK:<job>" already, so this refusal is the job's terminal reply.
            runCatching { fd?.close() }
            if (fd != null) reply(AutomationSupport.refusal(applicationContext, refused))
            stopSelf(startId)
            return START_NOT_STICKY
        }
        // A job id that is unknown or already taken has had its one reply: stop without another.
        if (intent == null || job == null || fd == null) return stop(startId)

        val progress = AutomationProgress(applicationContext, intent.getStringExtra(AutomationProvider.PROGRESS_ACTION), replyPackage, job, jobDoor = true)
        val items = intent.getStringExtra(AutomationProvider.ITEMS)
        scope.launch {
            try {
                progress.start(this)
                fd.use { open -> reply(if (importing) import(open) else export(job, open, items, progress)) }
            } catch (e: Throwable) {
                reply("ERROR:" + (if (importing) "import" else "export") + " failed: " + AutomationSupport.oneLine(e))
            } finally {
                progress.stop()
                stop(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun export(job: String, fd: ParcelFileDescriptor, items: String?, progress: AutomationProgress): String {
        SkUi.init(applicationContext)
        val wanted = items.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val categories = if (wanted.isEmpty()) SkBackup.Cat.defaults else wanted.mapNotNull { SkBackup.Cat.ofId(it) }.toSet()
        if (categories.size != wanted.toSet().size && wanted.isNotEmpty()) return "ERROR:unknown category in items: $items"
        // Counted while written: the caller owns the file, and it may be a pipe that cannot be measured.
        val counter = SkBackup.Counting(ParcelFileDescriptor.AutoCloseOutputStream(fd))
        val written = SkBackup.writeZip(
            applicationContext, categories, counter,
            onProgress = { cat, position, total -> progress.report(cat, position, total, counter.count) },
            isCancelled = { AutomationJobs.isCancelled(job) },
        )
        return if (AutomationJobs.isCancelled(job)) "ERROR:cancelled"
        else "OK:${counter.count}|${SkBackup.humanSize(counter.count)}|${written.size} categories"
    }

    /**
     * The whole archive is taken into a cache file first, so that nothing is applied from one
     * that arrived only in part. What an archive may set is decided by [SkBackup.read]: the look,
     * the app's own state (favourites, collections, what was looked at and searched for, the
     * options of the grid) and font files. None of it guards another surface of the app, so an
     * import has nothing it could loosen; the automation gate is in a file of its own that no
     * backup carries.
     */
    @SuppressLint("ApplySharedPref")
    private suspend fun import(fd: ParcelFileDescriptor): String {
        val spool = File(cacheDir, "automation-import-${System.nanoTime()}.zip")
        try {
            ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
                spool.outputStream().use { output ->
                    val buffer = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_IMPORT_BYTES) return "ERROR:archive too large"
                        output.write(buffer, 0, n)
                    }
                }
            }
            if (spool.length() == 0L) return "ERROR:empty archive"
            val pending = spool.inputStream().use { SkBackup.read(applicationContext, it, SkBackup.Cat.entries.toSet()) }
            val restored = withContext(Dispatchers.Main) { pending.apply(applicationContext) }
            if (restored.categories == 0) return "ERROR:archive carries no categories"
            // The caller ends this process as soon as it hears "OK". Every preferences file the
            // restore wrote is therefore put on disk now: an empty commit() writes the file's
            // whole pending state on this thread.
            for (name in listOf(SkUi.APP_PREFS, SkUi.PREFS)) getSharedPreferences(name, Context.MODE_PRIVATE).edit().commit()
            return "OK:${restored.categories} restored"
        } finally {
            spool.delete()
        }
    }

    private fun stop(startId: Int): Int {
        AutomationSupport.stopForeground(this)
        stopSelf(startId)
        return START_NOT_STICKY
    }

    companion object {
        private const val NOTIFICATION = 91_002
        private const val JOB = "job"
        private const val IMPORTING = "importing"
        private const val MAX_IMPORT_BYTES = 512L * 1024 * 1024
        private val HANDOVER = ConcurrentHashMap<String, ParcelFileDescriptor>()

        fun start(context: Context, job: String, fd: ParcelFileDescriptor, importing: Boolean, extras: Bundle?) {
            HANDOVER[job] = fd
            ContextCompat.startForegroundService(context, Intent(context, AutomationDataService::class.java).apply {
                putExtra(JOB, job)
                putExtra(IMPORTING, importing)
                for (key in listOf(AutomationProvider.ITEMS, AutomationProvider.REPLY_ACTION, AutomationProvider.REPLY_PACKAGE, AutomationProvider.PROGRESS_ACTION)) {
                    putExtra(key, extras?.getString(key))
                }
            })
        }

        /** Drops a descriptor that never reached the service; the provider closes it. */
        fun abandon(job: String) { HANDOVER.remove(job) }
    }
}
