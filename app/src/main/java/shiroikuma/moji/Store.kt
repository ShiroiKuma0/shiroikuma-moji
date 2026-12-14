package shiroikuma.moji

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import shiroikuma.moji.sk.SkUi

/**
 * The app's own state, in the preferences file "shiroikuma_moji" — which the backup carries whole —
 * mirrored into Compose state: how far the grid is zoomed, what it shows, the characters looked at
 * last, the favourites, the strip of collected characters, and what is unfolded on a character's page.
 */
object Store {
    private var prefs: SharedPreferences? = null

    const val CELL_MIN = 22f
    const val CELL_MAX = 220f
    private const val RECENT_MAX = 200

    /** The width a cell of the grid is asked to have, in dp; the columns follow from it and the screen. */
    var cellDp by mutableFloatStateOf(48f)
        private set
    var showCodes by mutableStateOf(true)
        private set
    /** Whether what a search finds is listed with its names, one character a line. */
    var listResults by mutableStateOf(false)
        private set
    var metricLines by mutableStateOf(false)
        private set
    var regex by mutableStateOf(false)
        private set
    /** While on, a tap on a character of a grid adds it to the strip instead of opening its page. */
    var collecting by mutableStateOf(false)
        private set
    var recents by mutableStateOf<List<Int>>(emptyList())
        private set
    var favourites by mutableStateOf<List<Int>>(emptyList())
        private set
    var strip by mutableStateOf("")
        private set
    /** Whether the grid of blocks also shows the code points nothing is assigned to. */
    var showUnassigned by mutableStateOf(false)
        private set
    /** What was searched for, the latest first. */
    var searches by mutableStateOf<List<String>>(emptyList())
        private set
    /** The named lists of characters, in the order they were made. The favourites are a list of their own, not one of these. */
    var collections by mutableStateOf<Map<String, List<Int>>>(emptyMap())
        private set
    /** The sections of a character's page that are folded; all are open until one is folded. */
    var folded by mutableStateOf<Set<String>>(emptySet())
        private set
    /** The code point the grid was last left at. */
    var lastCodePoint: Int = 0x20
        private set

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(SkUi.APP_PREFS, Context.MODE_PRIVATE)
        load()
    }

    /** Read again after a backup was restored. */
    fun load() {
        val p = prefs ?: return
        cellDp = p.getFloat("cell_dp", 48f).coerceIn(CELL_MIN, CELL_MAX)
        showCodes = p.getBoolean("show_codes", true)
        listResults = p.getBoolean("list_results", false)
        metricLines = p.getBoolean("metric_lines", false)
        regex = p.getBoolean("regex", false)
        collecting = p.getBoolean("collecting", false)
        showUnassigned = p.getBoolean("show_unassigned", false)
        searches = p.getString("searches", "").orEmpty().split('\n').filter { it.isNotEmpty() }
        collections = runCatching {
            val json = org.json.JSONObject(p.getString("collections", "{}").orEmpty().ifEmpty { "{}" })
            LinkedHashMap<String, List<Int>>().apply { json.keys().forEach { name -> put(name, hex(json.optString(name))) } }
        }.getOrDefault(emptyMap())
        recents = hex(p.getString("recents", ""))
        favourites = hex(p.getString("favourites", ""))
        strip = p.getString("strip", "").orEmpty()
        folded = p.getString("folded", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet()
        lastCodePoint = p.getInt("last_code_point", 0x20)
    }

    private fun hex(text: String?): List<Int> = text.orEmpty().split(' ').mapNotNull { it.toIntOrNull(16) }
    private fun hex(list: List<Int>): String = list.joinToString(" ") { it.toString(16) }

    /** While the fingers move the value only lives in memory; [storeCell] writes it when they lift. */
    fun zoom(cell: Float) { cellDp = cell.coerceIn(CELL_MIN, CELL_MAX) }
    fun storeCell() { prefs?.edit()?.putFloat("cell_dp", cellDp)?.apply() }

    fun storeShowCodes(on: Boolean) { showCodes = on; prefs?.edit()?.putBoolean("show_codes", on)?.apply() }
    fun storeListResults(on: Boolean) { listResults = on; prefs?.edit()?.putBoolean("list_results", on)?.apply() }
    fun storeMetricLines(on: Boolean) { metricLines = on; prefs?.edit()?.putBoolean("metric_lines", on)?.apply() }
    fun storeRegex(on: Boolean) { regex = on; prefs?.edit()?.putBoolean("regex", on)?.apply() }
    fun storeCollecting(on: Boolean) { collecting = on; prefs?.edit()?.putBoolean("collecting", on)?.apply() }
    fun storeShowUnassigned(on: Boolean) { showUnassigned = on; prefs?.edit()?.putBoolean("show_unassigned", on)?.apply() }

    fun searched(query: String) {
        val q = query.trim().replace('\n', ' ')
        if (q.isEmpty() || searches.firstOrNull() == q) return
        // What was typed on the way to it is not a search of its own.
        val before = searches.firstOrNull()?.takeIf { it.length < q.length && q.startsWith(it) }
        searches = (listOf(q) + searches.filter { it != q && it != before }).take(40)
        prefs?.edit()?.putString("searches", searches.joinToString("\n"))?.apply()
    }

    fun clearSearches() { searches = emptyList(); prefs?.edit()?.remove("searches")?.apply() }

    private fun storeCollections(now: Map<String, List<Int>>) {
        collections = now
        val json = org.json.JSONObject()
        now.forEach { (name, list) -> json.put(name, hex(list)) }
        prefs?.edit()?.putString("collections", json.toString())?.apply()
    }

    /** Makes the list [name], or replaces what it holds. An empty or taken name is refused when [replace] is false. */
    fun putCollection(name: String, codePoints: List<Int>, replace: Boolean = false): Boolean {
        val n = name.trim()
        if (n.isEmpty() || (!replace && n in collections)) return false
        storeCollections(LinkedHashMap(collections).apply { put(n, codePoints.distinct()) })
        return true
    }

    fun renameCollection(old: String, new: String): Boolean {
        val n = new.trim()
        if (n.isEmpty() || n == old || n in collections || old !in collections) return false
        storeCollections(LinkedHashMap<String, List<Int>>().apply { collections.forEach { (k, v) -> put(if (k == old) n else k, v) } })
        return true
    }

    fun deleteCollection(name: String) = storeCollections(LinkedHashMap(collections).apply { remove(name) })

    fun addTo(name: String, cp: Int) { collections[name]?.let { if (cp !in it) storeCollections(LinkedHashMap(collections).apply { put(name, it + cp) }) } }
    fun removeFrom(name: String, cp: Int) { collections[name]?.let { storeCollections(LinkedHashMap(collections).apply { put(name, it - cp) }) } }

    /** Called when the favourites change: the home-screen widget shows them. */
    var onFavourites: (() -> Unit)? = null

    fun storeLast(cp: Int) { lastCodePoint = cp; prefs?.edit()?.putInt("last_code_point", cp)?.apply() }

    fun looked(cp: Int) {
        recents = (listOf(cp) + recents.filter { it != cp }).take(RECENT_MAX)
        prefs?.edit()?.putString("recents", hex(recents))?.apply()
    }

    fun clearRecents() { recents = emptyList(); prefs?.edit()?.remove("recents")?.apply() }

    fun isFavourite(cp: Int): Boolean = cp in favourites

    fun toggleFavourite(cp: Int): Boolean {
        val now = cp !in favourites
        favourites = if (now) favourites + cp else favourites - cp
        prefs?.edit()?.putString("favourites", hex(favourites))?.apply()
        onFavourites?.invoke()
        return now
    }

    fun storeStrip(text: String) { strip = text; prefs?.edit()?.putString("strip", text)?.apply() }
    fun addToStrip(text: String) = storeStrip(strip + text)

    fun isOpen(section: String): Boolean = section !in folded

    fun setOpen(section: String, open: Boolean) {
        folded = if (open) folded - section else folded + section
        prefs?.edit()?.putString("folded", folded.joinToString(","))?.apply()
    }
}
