package it.edicola

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.net.URI
import java.text.SimpleDateFormat
import java.time.OffsetDateTime
import java.util.Locale

data class News(
    val url: String,
    val title: String,
    val excerpt: String,
    val image: String?,
    val time: Long,
    val source: Source,
    val alsoOn: List<String> = emptyList(),
    val category: Category = Category.ATTUALITA,
)

fun parseDate(raw: String): Long {
    val t = raw.trim()
    if (t.isEmpty()) return 0
    runCatching { return OffsetDateTime.parse(t).toInstant().toEpochMilli() }
    for (locale in listOf(Locale.ENGLISH, Locale.ITALIAN))
        for (pattern in listOf("EEE, d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm:ss z", "EEE, d MMM yyyy HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mmXXX", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd"))
            runCatching { return SimpleDateFormat(pattern, locale).parse(t)!!.time }
    return 0
}

fun plainText(html: String, max: Int = 220): String {
    val text = Jsoup.parse(html).text().trim()
    if (text.length <= max) return text
    return text.take(max).substringBeforeLast(' ') + "…"
}

private fun Element.child(vararg names: String): Element? =
    names.firstNotNullOfOrNull { n -> children().firstOrNull { it.tagName().equals(n, true) } }

private fun https(url: String?): String? = url?.takeIf { it.isNotBlank() }?.let {
    if (it.startsWith("//")) "https:$it" else it.replaceFirst("http://", "https://")
}

fun parseFeed(xml: String, source: Source): List<News> {
    val doc = Jsoup.parse(xml, "", Parser.xmlParser())
    return doc.select("item, entry").mapNotNull { item ->
        val linkEl = item.child("link") ?: return@mapNotNull null
        val link = https(linkEl.text().trim().ifEmpty { linkEl.attr("href") }) ?: return@mapNotNull null
        var title = plainText(item.child("title")?.wholeText().orEmpty(), 300)
        if (title.isEmpty()) return@mapNotNull null
        val description = item.child("description", "summary")?.wholeText().orEmpty()
        val content = item.child("content:encoded", "content")?.wholeText().orEmpty()
        val image = https(
            item.child("enclosure")?.takeIf { !it.attr("type").startsWith("audio") && !it.attr("type").startsWith("video") }?.attr("url")?.ifEmpty { null }
                ?: item.child("media:content", "media:thumbnail")?.attr("url")?.ifEmpty { null }
                ?: Jsoup.parse(description + content).selectFirst("img[src]")?.attr("src")
        )
        val time = parseDate(item.child("pubDate", "published", "updated", "dc:date")?.text().orEmpty())
        var excerpt = plainText(description.ifBlank { content })
        if (source.kind == Kind.GNEWS) {
            title = title.substringBeforeLast(" - ")
            excerpt = ""
        }
        val sections = item.children().filter { it.tagName().equals("category", true) }.map { it.text() + " " + it.attr("term") }
        News(link, title, excerpt, image, time, source, category = source.topic?.let { classifyLeisure(sections, link, it) } ?: classify(sections, link, title))
    }
}

data class SitemapEntry(val url: String, val title: String, val time: Long)

fun parseSitemap(xml: String): List<SitemapEntry> =
    Jsoup.parse(xml, "", Parser.xmlParser()).select("url").mapNotNull { u ->
        val loc = https(u.child("loc")?.text()?.trim()) ?: return@mapNotNull null
        val news = u.child("news:news")
        val date = news?.child("news:publication_date")?.text() ?: u.child("lastmod")?.text().orEmpty()
        SitemapEntry(loc, news?.child("news:title")?.text().orEmpty(), parseDate(date))
    }.sortedByDescending { it.time }

/** Link che sembrano articoli: stesso sito e indirizzo con almeno quattro trattini. */
fun articleLinks(html: String, base: String): List<String> {
    val host = URI(base).host.removePrefix("www.")
    return Jsoup.parse(html, base).select("a[href]").map { it.absUrl("href").substringBefore('#').substringBefore('?') }
        .filter { u ->
            u.startsWith("https://") && u.contains(host) && u.trimEnd('/').substringAfterLast('/').count { it == '-' } >= 4
        }.distinct()
}

fun metaNews(doc: Document, url: String, source: Source, fallbackTitle: String = "", fallbackTime: Long = 0): News? {
    fun meta(vararg keys: String) = keys.firstNotNullOfOrNull { k ->
        doc.selectFirst("meta[property=$k], meta[name=$k]")?.attr("content")?.ifBlank { null }
    }
    val title = meta("og:title") ?: fallbackTitle.ifBlank { doc.title() }
    if (title.isBlank()) return null
    val time = parseDate(meta("article:published_time").orEmpty()).takeIf { it > 0 } ?: fallbackTime
    val category = classify(listOfNotNull(meta("article:section")), url, title)
    return News(url, plainText(title, 300), plainText(meta("og:description", "description").orEmpty()), https(meta("og:image")), time, source, category = category)
}

private val NOT_FREE = Regex("""isAccessibleForFree["']?\s*(?::|content=)\s*["']?false""", RegexOption.IGNORE_CASE)
private val LOCKED_TEXT = Regex(
    """(contenuto|articolo)( è)? riservato (agli|ai soli) abbonati|abbonati per (continuare|leggere)|per continuare a leggere[^.]{0,40}abbon""",
    RegexOption.IGNORE_CASE,
)

fun isPaywalled(html: String): Boolean {
    if (NOT_FREE.containsMatchIn(html)) return true
    val doc = Jsoup.parse(html)
    doc.select("nav, header, footer, aside, script, style").remove()
    return LOCKED_TEXT.containsMatchIn(doc.select("p, h2, h3, strong").text())
}

private val STOP = setOf("della", "delle", "degli", "nella", "nelle", "sulla", "sulle", "dopo", "come", "sono", "alla", "alle", "dalla", "torino", "italia", "oggi")

fun words(title: String) = title.lowercase(Locale.ITALIAN).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 3 && it !in STOP }.toSet()

fun sameStory(a: Set<String>, b: Set<String>): Boolean {
    val common = a.count { it in b }
    return common >= 3 && common.toDouble() / minOf(a.size, b.size) >= 0.6
}

/** Unisce la stessa notizia uscita su più testate; resta la prima con immagine. */
fun merge(items: List<News>): List<News> {
    val groups = mutableListOf<Pair<Set<String>, MutableList<News>>>()
    for (n in items.distinctBy { it.url }.sortedByDescending { it.time }) {
        val w = words(n.title)
        val group = groups.firstOrNull { sameStory(w, it.first) }
        if (group != null) group.second.add(n) else groups.add(w to mutableListOf(n))
    }
    return groups.map { (_, list) ->
        val direct = list.filter { it.source.kind != Kind.GNEWS }
        val main = direct.firstOrNull { it.image != null } ?: direct.firstOrNull() ?: list.first()
        main.copy(
            alsoOn = list.map { it.source.name }.distinct() - main.source.name,
            category = list.map { it.category }.firstOrNull { it != Category.ATTUALITA } ?: Category.ATTUALITA,
        )
    }.sortedByDescending { it.time }
}
