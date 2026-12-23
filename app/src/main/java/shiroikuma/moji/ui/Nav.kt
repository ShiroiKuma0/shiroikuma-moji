package shiroikuma.moji.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A screen of the app. What a screen has to keep while another lies over it, it keeps here. */
sealed class Screen {
    /** The grid of everything, with the search. */
    class Main : Screen() {
        var query by mutableStateOf("")
        val grid = LazyListState()
        var jump by mutableStateOf<GridJump?>(null)
        /** The filters that are on ("script:Latn", "is:emoji"), the chosen kind of the share bar ("kind:S") and the order. */
        var filters by mutableStateOf<List<String>>(emptyList())
        var kind by mutableStateOf<String?>(null)
        var sort by mutableStateOf(SORT_NEAREST)
    }

    /** The page of one character. */
    class Detail(codePoint: Int) : Screen() {
        var codePoint by mutableStateOf(codePoint)
    }

    /** A list of characters under a title: what a filter finds, the favourites, a font's part of a block. */
    class Results(val title: String, val kind: Kind = Kind.QUERY, val query: String = "", val ordinals: IntArray? = null) : Screen() {
        enum class Kind { QUERY, FAVOURITES, RECENT, GIVEN, COLLECTION }
        val grid = LazyListState()
    }

    /** The block of a character, cut into the groups of the names list, at that character or at the head of its group. */
    class BlockGroups(val codePoint: Int, val atGroup: Boolean) : Screen() {
        val grid = LazyListState()
        /** Until the screen was left once: coming back to it must not move the grid. */
        var fresh = true
    }

    class Index : Screen() {
        var tab by mutableStateOf(0)
        var filter by mutableStateOf("")
        val lists = List(4) { LazyListState() }
    }

    class HanLookup(radical: Int = 0) : Screen() {
        var byReading by mutableStateOf(false)
        var radical by mutableStateOf(radical)
        var residual by mutableStateOf(-1)
        var reading by mutableStateOf("")
        val grid = LazyListState()
    }

    class Coverage : Screen() {
        var font by mutableStateOf<String?>(null)
        var other by mutableStateOf<String?>(null)
        var allBlocks by mutableStateOf(false)
        val list = LazyListState()
    }

    /** A text taken apart character by character. */
    class Inspect(text: String = "") : Screen() {
        var text by mutableStateOf(text)
    }

    class Sequences : Screen() {
        var filter by mutableStateOf("")
        val list = LazyListState()
    }

    object Collections : Screen()
    object Draw : Screen()
    object Ui : Screen()
}

/** The screens that are open, the one in front last. */
class Nav {
    val main = Screen.Main()
    val stack = mutableStateListOf<Screen>(main)
    val top: Screen get() = stack.last()

    fun open(screen: Screen) { stack += screen }
    fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.size - 1); true } else false

    fun character(codePoint: Int) = open(Screen.Detail(codePoint))

    /** The character whose long-press menu asked for a collection to be put into; the dialog is the window's. */
    var addToCollection by mutableStateOf<Int?>(null)

    /** What another app handed over: one character opens its page, a longer text the inspector. */
    fun show(text: String) {
        val t = text.take(20000)
        if (t.isEmpty()) return
        if (t.codePointCount(0, t.length) == 1) character(t.codePointAt(0)) else open(Screen.Inspect(t))
    }

    /** Back to the grid, at a block or at a character. */
    fun grid(jump: GridJump) {
        while (stack.size > 1) stack.removeAt(stack.size - 1)
        main.query = ""
        main.jump = jump
    }
}
