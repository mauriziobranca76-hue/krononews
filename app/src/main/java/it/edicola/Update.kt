package it.edicola

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val REPO = "mauriziobranca76-hue/krononews"

/** Una release su GitHub più nuova di quella installata. */
data class UpdateInfo(val version: String, val notes: String, val apkUrl: String)

/** Confronto numerico per parti ("1.10" > "1.9"); un tag illeggibile non è mai più nuovo. */
fun isNewer(tag: String, current: String): Boolean {
    fun parts(v: String): List<Int>? {
        val raw = v.trim().removePrefix("v").split('.')
        return raw.mapNotNull { it.toIntOrNull() }.takeIf { it.size == raw.size }
    }
    val a = parts(tag) ?: return false
    val b = parts(current) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

fun parseRelease(json: String, current: String): UpdateInfo? {
    val o = JSONObject(json)
    if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null
    val tag = o.optString("tag_name")
    if (!isNewer(tag, current)) return null
    val assets = o.optJSONArray("assets") ?: return null
    // Solo APK allegati alle release di questo repository.
    val apk = (0 until assets.length()).map { assets.getJSONObject(it).optString("browser_download_url") }
        .firstOrNull { it.startsWith("https://github.com/$REPO/releases/download/") && it.endsWith(".apk") } ?: return null
    return UpdateInfo(tag.removePrefix("v"), if (o.isNull("body")) "" else o.optString("body").trim(), apk)
}

private fun connect(url: String): HttpURLConnection {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15_000
    c.readTimeout = 30_000
    c.useCaches = false
    c.setRequestProperty("User-Agent", "KronoNews")
    check(c.responseCode == 200) { "GitHub ha risposto HTTP ${c.responseCode}" }
    return c
}

/** Null se si è aggiornati; lancia eccezione se GitHub non risponde. */
suspend fun checkUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
    val c = connect("https://api.github.com/repos/$REPO/releases/latest")
    try {
        parseRelease(c.inputStream.bufferedReader().readText(), BuildConfig.VERSION_NAME)
    } finally {
        c.disconnect()
    }
}

/** Scarica l'APK e apre l'installer di Android, dove l'utente conferma. Restituisce il messaggio da mostrare. */
suspend fun installUpdate(app: Context, update: UpdateInfo, progress: (Float) -> Unit): String {
    if (!app.packageManager.canRequestPackageInstalls()) {
        app.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "Consenti a KronoNews di installare app, poi torna qui e riprova."
    }
    val file = withContext(Dispatchers.IO) {
        val dir = File(app.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "krononews.apk")
        val c = connect(update.apkUrl)
        try {
            val total = c.contentLengthLong
            var done = 0L
            c.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) progress(done.toFloat() / total)
                    }
                }
            }
            check(total <= 0 || done == total) { "download interrotto" }
        } finally {
            c.disconnect()
        }
        out
    }
    val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", file)
    app.startActivity(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    return "Download completato: conferma l'installazione."
}
