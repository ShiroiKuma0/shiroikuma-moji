package shiroikuma.moji

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import android.content.Intent
import androidx.compose.runtime.LaunchedEffect
import shiroikuma.moji.ui.BlockScreen
import shiroikuma.moji.ui.CollectionPickDialog
import shiroikuma.moji.ui.CollectionsScreen
import shiroikuma.moji.ui.CoverageScreen
import shiroikuma.moji.ui.DrawScreen
import shiroikuma.moji.ui.InspectScreen
import shiroikuma.moji.ui.SequencesScreen
import shiroikuma.moji.ui.DetailScreen
import shiroikuma.moji.ui.HanScreen
import shiroikuma.moji.ui.IndexScreen
import shiroikuma.moji.ui.MainScreen
import shiroikuma.moji.ui.Nav
import shiroikuma.moji.ui.Notice
import shiroikuma.moji.ui.ResultsScreen
import shiroikuma.moji.ui.Screen
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import shiroikuma.moji.sk.SkLanguage
import shiroikuma.moji.sk.SkRole
import shiroikuma.moji.sk.SkTheme
import shiroikuma.moji.sk.SkToastHost
import shiroikuma.moji.sk.SkUi
import shiroikuma.moji.sk.SkUiScreen

/**
 * The app's one window. It paints the window's ground and the strips under the status and
 * navigation bars from their roles, and hosts the screens between them.
 */
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(SkLanguage.wrap(newBase))

    /** A text another app handed over, until the data is there to show it. */
    private var handed by mutableStateOf<String?>(null)

    private fun take(intent: Intent?) {
        intent ?: return
        handed = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            ACTION_SHOW -> intent.getStringExtra("text") ?: intent.getIntExtra("codePoint", -1).takeIf { it in 0..0x10FFFF }?.let { String(Character.toChars(it)) }
            else -> null
        } ?: handed
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); take(intent) }

    override fun onResume() { super.onResume(); inFront = true }

    override fun onPause() { inFront = false; super.onPause() }

    companion object {
        const val ACTION_SHOW = "shiroikuma.moji.action.SHOW"

        /** Whether the app's own window is the one in front, where its own toast shows. */
        @Volatile
        var inFront = false
            private set
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SkUi.init(this)
        Store.init(this)
        Moji.init(this)
        if (savedInstanceState == null) take(intent)
        // The theme can only say black before any code runs; from here on the role decides.
        window.setBackgroundDrawable(ColorDrawable(SkUi.argb(SkRole.GROUND)))
        setContent {
            SkTheme {
                val ground = SkUi.color(SkRole.GROUND)
                val status = SkUi.color(SkRole.BAR_STATUS)
                val navigation = SkUi.color(SkRole.BAR_NAVIGATION)
                val nav = remember { Nav() }
                val ucd = Moji.ucd
                BackHandler(nav.stack.size > 1 && nav.top !is Screen.Ui) { nav.back() }
                LaunchedEffect(handed, ucd) { val text = handed; if (text != null && ucd != null) { handed = null; nav.show(text) } }
                // The system draws its bars' marks light or dark; which one is read off the role behind them.
                SideEffect {
                    window.setBackgroundDrawable(ColorDrawable(SkUi.argb(SkRole.GROUND)))
                    enableEdgeToEdge(statusBarStyle = barStyle(status.luminance() > 0.5f), navigationBarStyle = barStyle(navigation.luminance() > 0.5f))
                }
                Box(Modifier.fillMaxSize().background(ground)) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(status))
                        Box(Modifier.fillMaxWidth().weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                            val screen = nav.top
                            when {
                                screen is Screen.Ui -> SkUiScreen(onBack = { nav.back() }, onOpenAppSettings = null)
                                ucd == null -> Moji.failure.let { why -> Notice(if (why != null) stringResource(R.string.loading_failed, why) else stringResource(R.string.loading), warns = why != null) }
                                // The grid stays composed under the other screens, so that it is where it was on the way back.
                                else -> {
                                    Box(Modifier.fillMaxSize().imePadding().then(if (screen is Screen.Main) Modifier else Modifier.alpha(0f))) { MainScreen(ucd, nav, nav.main) }
                                    if (screen !is Screen.Main) Box(Modifier.fillMaxSize().background(ground).pointerInput(Unit) { detectTapGestures { } }.imePadding()) {
                                        when (screen) {
                                            is Screen.Detail -> DetailScreen(ucd, nav, screen)
                                            is Screen.Results -> ResultsScreen(ucd, nav, screen)
                                            is Screen.BlockGroups -> BlockScreen(ucd, nav, screen)
                                            is Screen.Index -> IndexScreen(ucd, nav, screen)
                                            is Screen.HanLookup -> HanScreen(ucd, nav, screen)
                                            is Screen.Coverage -> CoverageScreen(ucd, nav, screen)
                                            is Screen.Inspect -> InspectScreen(ucd, nav, screen)
                                            is Screen.Sequences -> SequencesScreen(ucd, nav, screen)
                                            is Screen.Collections -> CollectionsScreen(ucd, nav)
                                            is Screen.Draw -> DrawScreen(ucd, nav)
                                            else -> {}
                                        }
                                    }
                                    CollectionPickDialog(ucd, nav)
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).background(navigation))
                    }
                    SkToastHost(Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
                }
            }
        }
    }

    /** A bar the window draws behind itself: nothing of the system's own over it, only its marks. */
    private fun barStyle(lightGround: Boolean): SystemBarStyle =
        if (lightGround) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
}
