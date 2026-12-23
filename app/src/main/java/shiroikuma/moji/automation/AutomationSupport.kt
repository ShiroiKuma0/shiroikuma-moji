package shiroikuma.moji.automation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import shiroikuma.moji.R
import shiroikuma.moji.sk.SkBackup

/** What the two automation services share: the refusal of a foreground start, the notification, the progress lines. */
internal object AutomationSupport {
    private const val CHANNEL = "shiroikuma_automation"

    /**
     * The answer to a refused foreground start. The reserved key earns a 「電池最適化を除外」
     * button on the batch's failed row, so it is sent only when that button would help: the start
     * was refused as a background start (matched by name: the class is API 31) and the app is not
     * yet exempt from battery optimisation. Anything else is described in one line.
     */
    fun refusal(context: Context, failure: Throwable?): String {
        val notAllowed = failure?.javaClass?.simpleName == "ForegroundServiceStartNotAllowedException"
        val exempt = runCatching {
            Build.VERSION.SDK_INT < 23 || context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(true)
        return if (notAllowed && !exempt) "ERROR:no-foreground-start"
        else "ERROR:cannot start export service: " + oneLine(failure)
    }

    /** A reply is one line: a line break in it would corrupt the answer. */
    fun oneLine(failure: Throwable?): String =
        (failure?.message ?: failure?.javaClass?.simpleName ?: "refused").replace('\n', ' ').replace('\r', ' ')

    /**
     * Makes [service] a foreground service. The typed call exists from API 34 and is asked for
     * only there: the phone reports API 31 on a platform that is not stock Android of any level.
     * May throw; every caller guards it.
     */
    fun foreground(service: Service, id: Int, text: Int, type: Int) {
        val notification = notification(service, text)
        if (Build.VERSION.SDK_INT >= 34) service.startForeground(id, notification, type) else service.startForeground(id, notification)
    }

    private fun notification(context: Context, text: Int): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.sk_automation_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(text))
            .setOngoing(true)
            .build()
    }

    fun stopForeground(service: Service) {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 24) service.stopForeground(Service.STOP_FOREGROUND_REMOVE) else service.stopForeground(true)
    }

    /** The terminal reply and every progress line: a fresh broadcast to one named package, never a binder. */
    fun send(context: Context, action: String?, target: String?, fill: Intent.() -> Unit) {
        // Without a package there is nobody to answer: an implicit broadcast reaches no manifest receiver.
        if (action.isNullOrEmpty() || target.isNullOrEmpty()) return
        context.sendBroadcast(Intent(action).apply {
            setPackage(target)
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            fill()
        })
    }
}

/**
 * The progress lines of one export: real counts, the category being written as "item", and a
 * heartbeat that sends the last true line again every 20 s while a step takes long (a caller's
 * descriptor may be a pipe that is slow to drain), so that the caller knows the export is alive.
 */
internal class AutomationProgress(private val context: Context, private val action: String?, private val target: String?, private val id: String, private val jobDoor: Boolean) {
    @Volatile private var last: (Intent.() -> Unit)? = null
    private var beat: Job? = null

    fun report(cat: SkBackup.Cat, position: Int, total: Int, bytes: Long? = null) {
        val label = context.getString(cat.label)
        val fill: Intent.() -> Unit = {
            putExtra("reply_id", id)
            if (jobDoor) putExtra("job_id", id)
            putExtra("app", context.getString(R.string.app_name))
            putExtra("item", cat.id)
            putExtra("text", "区分 $position/$total — $label")
            putExtra("current", position.toLong())
            putExtra("total", total.toLong())
            putExtra("unit", "区分")
            if (bytes != null) putExtra("bytes", bytes)
        }
        last = fill
        AutomationSupport.send(context, action, target, fill)
    }

    fun start(scope: CoroutineScope) {
        if (action.isNullOrEmpty() || target.isNullOrEmpty()) return
        beat = scope.launch {
            while (isActive) {
                delay(20_000)
                last?.let { AutomationSupport.send(context, action, target, it) }
            }
        }
    }

    fun stop() { beat?.cancel() }
}
