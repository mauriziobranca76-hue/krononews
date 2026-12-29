package it.edicola

import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setUpCache()
        if (savedInstanceState == null) model.pending = newsFrom(intent)
        setContent { KronoNewsTheme(model.font, model.textScale, model.palette, model.mode) { App(model); UpdatePrompt(model) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        model.pending = newsFrom(intent)
    }

    override fun onStart() {
        super.onStart()
        model.refreshIfStale()
        model.checkForUpdate(manual = false)
    }

    /** Immagini al massimo 30 MB; ogni 24 ore si svuota tutto, anche la cache del browser. */
    private fun setUpCache() {
        val disk = DiskCache.Builder().directory(cacheDir.resolve("immagini")).maxSizeBytes(30L * 1024 * 1024).build()
        Coil.setImageLoader(ImageLoader.Builder(applicationContext).diskCache(disk).respectCacheHeaders(false).crossfade(true).build())
        val prefs = getSharedPreferences("edicola", MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("cleaned", 0) > 24 * 3_600_000L) {
            disk.clear()
            WebView(this).apply { clearCache(true); destroy() }
            prefs.edit().putLong("cleaned", System.currentTimeMillis()).apply()
        }
    }
}
