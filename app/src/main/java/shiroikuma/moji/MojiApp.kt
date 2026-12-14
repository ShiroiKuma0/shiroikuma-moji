package shiroikuma.moji

import android.app.Application
import android.content.Context
import kotlin.concurrent.thread
import shiroikuma.moji.diag.Diag
import shiroikuma.moji.sk.SkLanguage
import shiroikuma.moji.sk.SkUi

class MojiApp : Application() {
    // Below Android 13 the chosen language does not reach the application context by itself, and
    // what is built off it (a notification) would come out in the system's language.
    override fun attachBaseContext(base: Context) = super.attachBaseContext(SkLanguage.wrap(base))

    override fun onCreate() {
        super.onCreate()
        SkUi.init(this)
        Diag.init(this)
        // Asserted at every start: the system forgets the per-app language over a sideloaded update.
        SkLanguage.reassert(this)
        Store.init(this)
        Store.onFavourites = { MojiWidget.refresh(this) }
        val keepDays = SkUi.diagKeepDays
        thread(name = "diag-clean-up") { Diag.cleanUp(this, keepDays) }
    }
}
