package it.edicola

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URLEncoder
import java.util.Locale

/** Testate con articoli a pagamento: dai risultati di Google News non si riconoscono, quindi restano fuori. */
private val PAID = listOf(
    "repubblica.it", "corriere.it", "lastampa.it", "ilsole24ore.com", "ilfattoquotidiano.it", "ilmessaggero.it",
    "ilgazzettino.it", "ilmattino.it", "quotidiano.net", "ilrestodelcarlino.it", "lanazione.it", "ilgiorno.it",
    "ilsecoloxix.it", "gelocal.it", "lasentinella.it", "ilfoglio.it", "editorialedomani.it", "italiaoggi.it",
    "milanofinanza.it", "huffingtonpost.it", "avvenire.it", "gazzetta.it",
)

/** Siti la cui ricerca risponde con un feed (provati uno per uno). */
private val SITE_SEARCH = setOf(
    "lapresse", "affari", "torinotop", "zipnews", "primacanavese", "obiettivo", "nuovasocieta",
    "ideawebtv", "primacuneo", "radiogold", "tgm", "tvblog",
)

fun isPaidSite(url: String): Boolean {
    val host = url.substringAfter("://").substringBefore('/').lowercase()
    return PAID.any { host == it || host.endsWith(".$it") }
}

/** Risultati di Google News: ognuno porta il nome della propria testata. */
fun parseSearch(xml: String): List<News> =
    Jsoup.parse(xml, "", Parser.xmlParser()).select("item").mapNotNull { item ->
        val publisher = item.selectFirst("source") ?: return@mapNotNull null
        val site = publisher.attr("url")
        val link = item.selectFirst("link")?.text()?.trim().orEmpty()
        val title = item.selectFirst("title")?.text().orEmpty().substringBeforeLast(" - ").trim()
        if (link.isEmpty() || title.isEmpty() || isPaidSite(site)) return@mapNotNull null
        val source = Source("web", publisher.text(), Area.ITALIA, Kind.GNEWS, emptyList())
        News(link, title, "", null, parseDate(item.selectFirst("pubDate")?.text().orEmpty()), source,
            category = classify(emptyList(), site, title))
    }

/** Tutte le parole cercate compaiono nel titolo o nel trafiletto. */
fun matches(news: News, query: String): Boolean {
    val text = (news.title + " " + news.excerpt).lowercase(Locale.ITALIAN)
    return query.lowercase(Locale.ITALIAN).split(' ').filter { it.isNotBlank() }.all { it in text }
}

/** Google News e le ricerche dei siti insieme. Null se non risponde nessuno. */
suspend fun searchWeb(query: String): List<News>? = coroutineScope {
    val q = URLEncoder.encode(query, "UTF-8")
    val google = async {
        online { parseSearch(download("https://news.google.com/rss/search?q=$q&hl=it&gl=IT&ceid=IT:it")) }
    }
    val sites = SOURCES.filter { it.id in SITE_SEARCH }.map { s ->
        async {
            val base = s.urls.first().split('/').take(3).joinToString("/")
            online { parseFeed(download("$base/?s=$q&feed=rss2"), s).take(15) }
        }
    }
    val answers = sites.awaitAll() + google.await()
    if (answers.all { it == null }) null else answers.filterNotNull().flatten()
}
