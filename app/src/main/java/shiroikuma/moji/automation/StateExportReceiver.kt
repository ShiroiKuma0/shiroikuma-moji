package shiroikuma.moji.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import shiroikuma.moji.sk.SkBackup

/**
 * The exported receiver the backup batch of 白い熊 自由作業盤 fires at. It does no work: it asks
 * the gate, answers LIST_CATEGORIES at once, hands EXPORT_STATE to a foreground service, and
 * signals a running export for CANCEL_EXPORT. This is the unauthenticated half of the contract:
 * it only writes a backup where it is told to and reports what it did. There is no import here.
 */
class StateExportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val token = intent.getStringExtra(TOKEN)
        when (intent.action) {
            app.packageName + ".action.CANCEL_EXPORT" -> {
                // Fire and forget; a silent no-op when nothing runs.
                if (AutomationAuth.refuse(app, token) == null) StateExportService.requestCancel()
            }
            app.packageName + ".action.LIST_CATEGORIES" -> {
                val to = ReplyTo.of(intent) ?: return
                to.send(app, AutomationAuth.refuse(app, token) ?: ("OK:" + SkBackup.Cat.entries.joinToString("\n") { cat ->
                    val label = app.getString(cat.label).replace('\t', ' ').replace('\n', ' ')
                    if (cat.onByDefault) "${cat.id}\t$label" else "${cat.id}\t$label\t\toff"
                }))
            }
            app.packageName + ".action.EXPORT_STATE" -> {
                val to = ReplyTo.of(intent) ?: return
                AutomationAuth.refuse(app, token)?.let { to.send(app, it); return }
                val items = intent.getStringExtra(ITEMS).orEmpty()
                val unknown = items.split(',').map { it.trim() }.filter { it.isNotEmpty() && SkBackup.Cat.ofId(it) == null }
                if (unknown.isNotEmpty()) { to.send(app, "ERROR:unknown category in items: ${unknown.joinToString(",")}"); return }
                // A broadcast is a background start: it can be refused, and an exception that
                // leaves onReceive would end the process. The refusal is answered, not swallowed.
                try {
                    ContextCompat.startForegroundService(app, Intent(app, StateExportService::class.java).apply {
                        putExtra(PATH, intent.getStringExtra(PATH))
                        putExtra(ITEMS, items)
                        putExtra(PROGRESS_ACTION, intent.getStringExtra(PROGRESS_ACTION))
                        putExtra(REPLY_ACTION, to.action)
                        putExtra(REPLY_PACKAGE, to.target)
                        putExtra(REPLY_ID, to.id)
                    })
                } catch (e: Exception) {
                    to.send(app, AutomationSupport.refusal(app, e))
                }
            }
        }
    }

    /** Where a request's one reply goes; the id is echoed back as it came. */
    class ReplyTo(val action: String, val target: String, val id: String) {
        fun send(context: Context, result: String) = AutomationSupport.send(context, action, target) {
            putExtra(REPLY_ID, id)
            putExtra("result", result)
        }

        companion object {
            fun of(intent: Intent): ReplyTo? {
                val action = intent.getStringExtra(REPLY_ACTION)?.takeIf { it.isNotEmpty() } ?: return null
                val target = intent.getStringExtra(REPLY_PACKAGE)?.takeIf { it.isNotEmpty() } ?: return null
                val id = intent.getStringExtra(REPLY_ID) ?: return null
                return ReplyTo(action, target, id)
            }
        }
    }

    companion object {
        const val TOKEN = "token"
        const val PATH = "path"
        const val ITEMS = "items"
        const val PROGRESS_ACTION = "progress_action"
        const val REPLY_ACTION = "reply_action"
        const val REPLY_PACKAGE = "reply_package"
        const val REPLY_ID = "reply_id"
    }
}
