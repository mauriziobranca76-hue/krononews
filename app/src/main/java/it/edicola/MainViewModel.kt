package it.edicola

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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

    init { refresh() }

    fun news(area: Area): List<News> = merge(
        SOURCES.filter { it.area == area && it.id in enabled }.flatMap { items[it.id].orEmpty() }.filter { it.url !in hidden }
    )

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
