package shiroikuma.moji.automation

import android.annotation.SuppressLint
import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * The gate of the automation contract (v2): a master switch that is ON by default, and a token
 * that is asked for only when 白い熊 switches that on. A token sent while none is asked for is
 * ignored, never refused.
 *
 * The three values live in a preferences file of their own, which no backup carries: a token must
 * never travel. Every write is a commit(): the switch's default is "on", so a write lost to a
 * force-stop would silently reopen the door.
 */
@SuppressLint("ApplySharedPref")
object AutomationAuth {
    private const val PREFS = "shiroikuma_automation"
    private const val ENABLED = "automation_enabled"
    private const val REQUIRE_TOKEN = "automation_require_token"
    private const val TOKEN = "automation_token"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(ENABLED, true)
    fun setEnabled(context: Context, value: Boolean) { prefs(context).edit().putBoolean(ENABLED, value).commit() }

    fun requireToken(context: Context): Boolean = prefs(context).getBoolean(REQUIRE_TOKEN, false)
    fun setRequireToken(context: Context, value: Boolean) { prefs(context).edit().putBoolean(REQUIRE_TOKEN, value).commit() }

    /** The token, made on first read so that the row is never empty. */
    fun token(context: Context): String = prefs(context).getString(TOKEN, null)?.takeIf { it.isNotBlank() } ?: regenerate(context)

    fun regenerate(context: Context): String {
        val token = ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        prefs(context).edit().putString(TOKEN, token).commit()
        return token
    }

    private fun isTokenValid(context: Context, candidate: String?): Boolean =
        !candidate.isNullOrBlank() && MessageDigest.isEqual(candidate.toByteArray(), token(context).toByteArray())

    /** The whole gate, asked by every entry point: null to go on, or the exact "ERROR:" line to answer with. */
    fun refuse(context: Context, candidate: String?): String? = when {
        !enabled(context) -> "ERROR:automation disabled"
        requireToken(context) && !isTokenValid(context, candidate) -> "ERROR:bad token"
        else -> null
    }

    /** "80922d8c…4c49a87c": what the settings row shows. */
    fun abbreviated(token: String): String = if (token.length <= 20) token else "${token.take(8)}…${token.takeLast(8)}"
}
