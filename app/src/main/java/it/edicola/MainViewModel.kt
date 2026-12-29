package it.edicola

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("edicola", Context.MODE_PRIVATE)

    var enabled by mutableStateOf(
        SOURCES.filter { prefs.getBoolean("on_${it.id}", it.defaultOn) }.map { it.id }.toSet()
    )
        private set
    var items by mutableStateOf(mapOf<String, List<News>>())
        private set
    var failed by mutableStateOf(setOf<String>())
        private set
    var loading by mutableStateOf(false)
        private set
    private var hidden by mutableStateOf(setOf<String>())
    private var job: Job? = null
    private var loadedAt = 0L

    var update by mutableStateOf<UpdateInfo?>(null)
        private set
    var updateDismissed by mutableStateOf(false)
    var updateStatus by mutableStateOf<String?>(null)
        private set
    var autoUpdate by mutableStateOf(prefs.getBoolean("auto_update", true))
        private set
    private var checkedAt = 0L

    /** Notizia toccata in una notifica, da aprire. */
    var pending by mutableStateOf<News?>(null)
    var notify by mutableStateOf(chosenCategories(app))
        private set

    init {
        refresh()
        scheduleNotifications(app, restart = false)
    }

    fun toggleNotify(category: Category) {
        notify = if (category in notify) notify - category else notify + category
        prefs.edit().putStringSet("notify", notify.map { it.name }.toSet()).apply()
        scheduleNotifications(getApplication(), restart = true)
    }

    fun changeAutoUpdate(on: Boolean) {
        autoUpdate = on
        prefs.edit().putBoolean("auto_update", on).apply()
    }

    /** Controllo all'apertura, al massimo una volta al giorno; [manual] dal pulsante in Fonti. */
    fun checkForUpdate(manual: Boolean) {
        if (!manual && (!autoUpdate || System.currentTimeMillis() - checkedAt < 24 * 3_600_000L)) return
        viewModelScope.launch {
            if (manual) updateStatus = "Controllo in corso…"
            try {
                val found = checkUpdate()
                checkedAt = System.currentTimeMillis()
                if (manual || found?.version != update?.version) updateDismissed = false
                update = found
                updateStatus = found?.let { "Disponibile la versione ${it.version}" } ?: "KronoNews è aggiornato"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (manual) updateStatus = "Impossibile controllare: ${e.message ?: "errore di rete"}"
            }
        }
    }

    fun news(area: Area): List<News> = merge(
        SOURCES.filter { it.area == area && it.id in enabled }.flatMap { items[it.id].orEmpty() }.filter { it.url !in hidden }
    )

    /** Tutte le fonti accese, con i doppioni uniti. */
    fun allNews(): List<News> = merge(
        SOURCES.filter { it.id in enabled && it.area != Area.SVAGO && it.area != Area.EVENTI }.flatMap { items[it.id].orEmpty() }.filter { it.url !in hidden }
    )

    var font by mutableStateOf(FontChoice.entries.firstOrNull { it.name == prefs.getString("font", null) } ?: FontChoice.CLASSICO)
        private set
    var textScale by mutableStateOf(prefs.getFloat("text_scale", 1f))
        private set

    var query by mutableStateOf("")
    var searching by mutableStateOf(false)
        private set
    /** Null finché non si è cercato niente. */
    private var found by mutableStateOf<List<News>?>(null)
    var searchFailed by mutableStateOf(false)
        private set
    private var searchJob: Job? = null

    fun results(): List<News>? = found?.filter { it.url !in hidden }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            searching = true
            searchFailed = false
            // Prima le notizie già caricate, poi quelle dal web nella stessa lista.
            val local = items.values.flatten().filter { matches(it, q) }
            found = merge(local).ifEmpty { null }
            val web = searchWeb(q)
            searchFailed = web == null
            found = merge(local + web.orEmpty())
            searching = false
        }
    }

    var palette by mutableStateOf(Palette.entries.firstOrNull { it.name == prefs.getString("palette", null) } ?: Palette.TIMELINE)
        private set
    var mode by mutableStateOf(ThemeMode.entries.firstOrNull { it.name == prefs.getString("mode", null) } ?: ThemeMode.SISTEMA)
        private set

    fun changePalette(choice: Palette) {
        palette = choice
        prefs.edit().putString("palette", choice.name).apply()
    }

    fun changeMode(choice: ThemeMode) {
        mode = choice
        prefs.edit().putString("mode", choice.name).apply()
    }

    fun changeFont(choice: FontChoice) {
        font = choice
        prefs.edit().putString("font", choice.name).apply()
    }

    fun changeTextScale(scale: Float) {
        textScale = scale
        prefs.edit().putFloat("text_scale", scale).apply()
    }

    fun defaultSources() {
        setEnabled(SOURCES.filter { it.defaultOn }, true)
        setEnabled(SOURCES.filter { !it.defaultOn }, false)
    }

    fun refresh() {
        job?.cancel()
        loadedAt = System.currentTimeMillis()
        job = viewModelScope.launch {
            loading = true
            failed = emptySet()
            SOURCES.filter { it.id in enabled }.map { s -> launch { load(s) } }.joinAll()
            loading = false
        }
    }

    /** Alla riapertura dell'app dopo un quarto d'ora le notizie si ricaricano. */
    fun refreshIfStale() {
        if (!loading && System.currentTimeMillis() - loadedAt > 15 * 60_000) refresh()
    }

    private suspend fun load(source: Source) {
        val result = loadSource(source)
        if (result == null) failed = failed + source.id else items = items + (source.id to result)
    }

    fun setEnabled(sources: List<Source>, on: Boolean) {
        val ids = sources.map { it.id }.toSet()
        enabled = if (on) enabled + ids else enabled - ids
        prefs.edit().apply { ids.forEach { putBoolean("on_$it", on) } }.apply()
        if (on) sources.filter { it.id !in items }.forEach { viewModelScope.launch { load(it) } }
    }

    fun hide(news: News) { hidden = hidden + news.url }

    fun adBlockOn(host: String) = prefs.getBoolean("ads_$host", true)
    fun setAdBlock(host: String, on: Boolean) = prefs.edit().putBoolean("ads_$host", on).apply()
}
