package it.edicola

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import net.dankito.readability4j.extended.Readability4JExtended
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private const val AGENT = "PersonalFeedReader/1.0"
private const val MAX_BYTES = 4_000_000

/** Scarica un documento senza cache su disco, con la codifica dichiarata dal sito o dal documento. */
fun download(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 12_000
        c.readTimeout = 15_000
        c.useCaches = false
        c.setRequestProperty("User-Agent", AGENT)
        check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
        val out = ByteArrayOutputStream()
        c.inputStream.use { input ->
            val buffer = ByteArray(16_384)
            while (out.size() < MAX_BYTES) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
            }
        }
        val bytes = out.toByteArray()
        val head = String(bytes, 0, minOf(bytes.size, 2000), Charsets.ISO_8859_1)
        val declared = Regex("""(?:charset|encoding)=["']?([\w-]+)""", RegexOption.IGNORE_CASE)
        val name = declared.find(c.contentType.orEmpty())?.groupValues?.get(1) ?: declared.find(head)?.groupValues?.get(1)
        val charset = name?.let { runCatching { charset(it) }.getOrNull() } ?: Charsets.UTF_8
        return String(bytes, charset).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
    } finally {
        c.disconnect()
    }
}

private inline fun <T> attempt(block: () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

private val net = Semaphore(8)

private suspend fun <T> online(block: () -> T): T? = net.withPermit { withContext(Dispatchers.IO) { attempt(block) } }

/** Null se la fonte non risponde. */
suspend fun loadSource(source: Source, precheck: Boolean = true): List<News>? = coroutineScope {
    when (source.kind) {
        Kind.FEED, Kind.GNEWS -> {
            val feeds = source.urls.map { url -> async { online { parseFeed(download(url), source) } } }.awaitAll()
            if (feeds.all { it == null }) return@coroutineScope null
            val items = feeds.filterNotNull().flatMap { it.take(20) }
            if (!source.checkPaywall || !precheck) items
            else items.map { n ->
                async { online { download(n.url) }?.let { html -> n.takeUnless { isPaywalled(html) } } }
            }.awaitAll().filterNotNull()
        }
        Kind.SITEMAP, Kind.PAGE -> {
            val url = source.urls.first()
            val entries = online {
                val body = download(url)
                if (source.kind == Kind.SITEMAP) parseSitemap(body) else articleLinks(body, url).map { SitemapEntry(it, "", 0) }
            } ?: return@coroutineScope null
            entries.take(10).map { e ->
                async {
                    online { download(e.url) }?.let { html ->
                        if (isPaywalled(html)) null else metaNews(Jsoup.parse(html, e.url), e.url, source, e.title, e.time)
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }
}

sealed interface Block {
    data class Text(val text: String) : Block
    data class Heading(val text: String) : Block
    data class Quote(val text: String) : Block
    data class Image(val url: String) : Block
}

sealed interface Content {
    data class Article(val blocks: List<Block>) : Content
    object Locked : Content
    /** Testo non estraibile: si apre la pagina originale. */
    object Unreadable : Content
}

private val NOISE = Regex("""^(leggi anche|iscriviti|segui(ci)? |riproduzione riservata|© )""", RegexOption.IGNORE_CASE)

fun extract(html: String, url: String): Content {
    if (isPaywalled(html)) return Content.Locked
    val clean = Readability4JExtended(url, html).parse().content ?: return Content.Unreadable
    val blocks = mutableListOf<Block>()
    fun walk(e: Element) {
        when (e.tagName()) {
            "p", "li" -> {
                e.select("img[src]").forEach { walk(it) }
                val t = e.text().trim()
                if (t.isNotEmpty() && !NOISE.containsMatchIn(t)) blocks.add(Block.Text(if (e.tagName() == "li") "•  $t" else t))
            }
            "h1", "h2", "h3", "h4" -> e.text().trim().takeIf { it.isNotEmpty() && !NOISE.containsMatchIn(it) }?.let { blocks.add(Block.Heading(it)) }
            "blockquote" -> e.text().trim().takeIf { it.isNotEmpty() }?.let { blocks.add(Block.Quote(it)) }
            "img" -> e.absUrl("src").takeIf { it.startsWith("https://") }?.let { blocks.add(Block.Image(it)) }
            "script", "style", "aside", "nav", "figcaption", "form", "iframe", "button" -> Unit
            "div", "section", "article" -> {
                if (e.children().none { it.isBlock } && e.ownText().length > 80) blocks.add(Block.Text(e.text()))
                else e.children().forEach { walk(it) }
            }
            else -> e.children().forEach { walk(it) }
        }
    }
    Jsoup.parse(clean, url).body().children().forEach { walk(it) }
    val length = blocks.filterIsInstance<Block.Text>().sumOf { it.text.length }
    return if (length < 300) Content.Unreadable else Content.Article(blocks.distinct())
}

suspend fun isFree(url: String): Boolean = online { !isPaywalled(download(url)) } ?: false

suspend fun loadArticle(url: String): Content =
    withContext(Dispatchers.IO) { attempt { extract(download(url), url) } } ?: Content.Unreadable
