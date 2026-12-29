package it.edicola

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.TimeUnit

private const val WORK = "notizie"
private const val MAX_NOTICES = 5
private const val MAX_SEEN = 4000
private const val FRESH = 12 * 3_600_000L

fun chosenCategories(context: Context): Set<Category> {
    val names = context.getSharedPreferences("edicola", Context.MODE_PRIVATE).getStringSet("notify", null).orEmpty()
    return Category.entries.filter { it.name in names }.toSet()
}

/** [restart] dopo un cambio di scelta: il primo giro riparte subito e memorizza soltanto. */
fun scheduleNotifications(context: Context, restart: Boolean) {
    val work = WorkManager.getInstance(context)
    if (chosenCategories(context).isEmpty()) {
        work.cancelUniqueWork(WORK)
        return
    }
    if (restart) context.getSharedPreferences("notifiche", Context.MODE_PRIVATE).edit().clear().apply()
    val request = PeriodicWorkRequestBuilder<NewsWorker>(30, TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    val policy = if (restart) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
    work.enqueueUniquePeriodicWork(WORK, policy, request)
}

/** Le notizie mai viste, nelle categorie scelte; una storia già vista su un'altra testata non conta. */
fun freshNews(all: List<News>, seen: Set<String>, chosen: Set<Category>, now: Long): List<News> {
    val old = all.filter { it.url in seen }.map { words(it.title) }
    val new = all.filter { n -> n.url !in seen && words(n.title).let { w -> old.none { sameStory(w, it) } } }
    return merge(new).filter { it.category in chosen && (it.time == 0L || now - it.time < FRESH) }
}

class NewsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = coroutineScope {
        val context = applicationContext
        val chosen = chosenCategories(context)
        if (chosen.isEmpty()) return@coroutineScope Result.success()
        val settings = context.getSharedPreferences("edicola", Context.MODE_PRIVATE)
        // Si scaricano solo le fonti accese che possono avere le categorie scelte.
        val sources = SOURCES.filter { s ->
            settings.getBoolean("on_${s.id}", s.defaultOn) && chosen.any { it.leisure == (s.area == Area.SVAGO) }
        }
        val all = sources.map { s -> async { loadSource(s, precheck = false).orEmpty() } }.awaitAll().flatten()
        if (all.isEmpty()) return@coroutineScope Result.success()

        val store = context.getSharedPreferences("notifiche", Context.MODE_PRIVATE)
        val before = store.getString("seen", null)?.split('\n')
        val seen = before.orEmpty().toSet()
        if (before != null) {
            val found = freshNews(all, seen, chosen, System.currentTimeMillis())
            // Gli articoli per abbonati non si notificano.
            val free = found.take(MAX_NOTICES * 2).filter { it.source.kind == Kind.GNEWS || isFree(it.url) }.take(MAX_NOTICES)
            free.asReversed().forEach { show(context, it) }
        }
        val kept = (before.orEmpty() + all.map { it.url }.filter { it !in seen }).distinct().takeLast(MAX_SEEN)
        store.edit().putString("seen", kept.joinToString("\n")).apply()
        Result.success()
    }

    private fun show(context: Context, news: News) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        // Un canale per categoria: suono e priorità si regolano anche dalle impostazioni di Android.
        val channel = news.category.name
        manager.createNotificationChannel(NotificationChannel(channel, news.category.label, NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, MainActivity::class.java)
            .setData(Uri.parse(news.url))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("title", news.title).putExtra("excerpt", news.excerpt).putExtra("image", news.image)
            .putExtra("time", news.time).putExtra("source", news.source.id).putExtra("category", news.category.name)
        val tap = PendingIntent.getActivity(context, news.url.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notice = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(news.title)
            .setContentText(news.source.name + " · " + news.category.label)
            .setStyle(NotificationCompat.BigTextStyle().bigText(news.source.name + " · " + news.excerpt.ifEmpty { news.category.label }))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(news.url.hashCode(), notice)
        } catch (e: SecurityException) {
            // Permesso tolto nel frattempo.
        }
    }
}

/** La notizia da aprire quando si tocca una notifica. */
fun newsFrom(intent: Intent?): News? {
    val url = intent?.dataString ?: return null
    val source = SOURCES.firstOrNull { it.id == intent.getStringExtra("source") } ?: return null
    val category = Category.entries.firstOrNull { it.name == intent.getStringExtra("category") } ?: Category.ATTUALITA
    return News(
        url, intent.getStringExtra("title") ?: return null, intent.getStringExtra("excerpt").orEmpty(),
        intent.getStringExtra("image"), intent.getLongExtra("time", 0), source, category = category,
    )
}
