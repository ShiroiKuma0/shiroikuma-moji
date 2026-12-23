package shiroikuma.moji.automation

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.PowerManager
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import shiroikuma.moji.R
import shiroikuma.moji.sk.SkBackup
import shiroikuma.moji.sk.SkUi

/**
 * Where the headless export of the batch runs: off the broadcast window, with progress in real
 * counts and exactly one terminal reply. The export itself is [SkBackup], the same one the panel uses.
 */
class StateExportService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // The order is: read the extras, go foreground (guarded), then the early returns.
        val to = intent?.let { StateExportReceiver.ReplyTo.of(it) }
        try {
            AutomationSupport.foreground(this, NOTIFICATION, R.string.sk_automation_exporting, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (e: Exception) {
            to?.send(applicationContext, AutomationSupport.refusal(applicationContext, e))
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent == null || to == null) return stop(startId)
        // The flag is claimed only now, after the promotion: claimed before a refused promotion it would stay set.
        if (!running.compareAndSet(false, true)) {
            to.send(applicationContext, "ERROR:export already running")
            return START_NOT_STICKY
        }
        cancelled = false
        val replied = AtomicBoolean(false)
        val reply: (String) -> Unit = { result -> if (replied.compareAndSet(false, true)) to.send(applicationContext, result) }
        val progress = AutomationProgress(applicationContext, intent.getStringExtra(StateExportReceiver.PROGRESS_ACTION), to.target, to.id, jobDoor = false)
        scope.launch {
            val wakeLock = runCatching {
                getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "shiroikuma-moji:automation-export").apply { setReferenceCounted(false) }
            }.getOrNull()
            try {
                wakeLock?.acquire(10 * 60 * 1000L)
                progress.start(this)
                reply(export(intent, progress))
            } catch (e: Exception) {
                reply("ERROR:export failed: " + AutomationSupport.oneLine(e))
            } finally {
                progress.stop()
                runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                running.set(false)
                // Without the start id: a refused second request must not keep the service alive.
                AutomationSupport.stopForeground(this@StateExportService)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    /** The export, and the one line that answers it. */
    private fun export(request: Intent, progress: AutomationProgress): String {
        val app = applicationContext
        SkUi.init(app)
        // Checked by the receiver already; "items" absent means the default set, not everything.
        val categories = request.getStringExtra(StateExportReceiver.ITEMS).orEmpty().split(',').mapNotNull { SkBackup.Cat.ofId(it.trim()) }.toSet()
            .ifEmpty { SkBackup.Cat.defaults }
        val path = request.getStringExtra(StateExportReceiver.PATH)
        val onProgress = { cat: SkBackup.Cat, position: Int, total: Int -> progress.report(cat, position, total) }
        val written = when {
            !path.isNullOrBlank() -> {
                // The directory of the batch needs all files access. Held or not is asked, not
                // found out by failing: this exact line earns the grant button on the failed row.
                if (Build.VERSION.SDK_INT < 30 || !Environment.isExternalStorageManager()) return "ERROR:no-storage-access"
                SkBackup.exportToDirectory(app, File(path), categories, onProgress) { cancelled }
            }
            SkUi.exportDir.isNotBlank() -> {
                val tree = SkUi.exportDir
                SkBackup.exportToTree(app, Uri.parse(tree), categories, onProgress) { cancelled }
                    ?.let { SkBackup.Written((SkBackup.treePath(tree) ?: tree) + "/" + it.name, it.bytes, it.categories) }
            }
            else -> return "ERROR:no-directory"
        } ?: return "ERROR:cancelled"
        return "OK:${written.name}|${written.bytes}|${SkBackup.humanSize(written.bytes)}|${written.categories} categories"
    }

    private fun stop(startId: Int): Int {
        AutomationSupport.stopForeground(this)
        stopSelf(startId)
        return START_NOT_STICKY
    }

    companion object {
        private const val NOTIFICATION = 91_001

        /** In this process only, never stored: a stored "export running" flag would outlive a crash. */
        private val running = AtomicBoolean(false)

        @Volatile private var cancelled = false

        /** Has the running export unwind at its next boundary; nothing when none runs. */
        fun requestCancel() { if (running.get()) cancelled = true }
    }
}
