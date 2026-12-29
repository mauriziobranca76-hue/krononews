package it.edicola

import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    private val src = SOURCES.first()

    @Test fun feedRss() {
        val xml = """<?xml version="1.0"?><rss><channel><item><title><![CDATA[Un titolo di prova]]></title>
            <link>http://example.it/a</link><description><![CDATA[<img src="//example.it/f.jpg"/><p>Trafiletto &egrave; qui</p>]]></description>
            <pubDate>Tue, 29 Dec 2026 13:52:31 +0100</pubDate></item></channel></rss>"""
        val n = parseFeed(xml, src).single()
        assertEquals("https://example.it/a", n.url)
        assertEquals("Trafiletto è qui", n.excerpt)
        assertEquals("https://example.it/f.jpg", n.image)
        assertTrue(n.time > 0)
    }

    @Test fun sitemapNewestFirst() {
        fun u(p: String, d: String) = "<url><loc>https://x.it/$p</loc><news:news><news:publication_date>$d</news:publication_date><news:title>$p</news:title></news:news></url>"
        val xml = "<urlset>${u("vecchia", "2026-12-28T10:00:00+01:00")}${u("nuova", "2026-12-29T10:00:00+01:00")}</urlset>"
        assertEquals(listOf("nuova", "vecchia"), parseSitemap(xml).map { it.title })
    }

    @Test fun paywall() {
        assertTrue(isPaywalled("""<script type="application/ld+json">{"isAccessibleForFree": "False"}</script>"""))
        assertTrue(isPaywalled("<article><p>Il contenuto è riservato agli abbonati.</p></article>"))
        assertFalse(isPaywalled("<nav><p>Abbonati per leggere</p></nav><p>Testo libero, torneo riservato ai bambini.</p>"))
    }

    @Test fun sameStoryIsMerged() {
        fun n(t: String, s: Source, u: String) = News(u, t, "", null, 1, s)
        val out = merge(listOf(
            n("Incendio nel magazzino di Settimo, evacuate trenta famiglie", SOURCES[0], "a"),
            n("Settimo, incendio in un magazzino: trenta famiglie evacuate", SOURCES[1], "b"),
            n("Il consiglio comunale approva il bilancio", SOURCES[2], "c"),
        ))
        assertEquals(2, out.size)
        assertEquals(1, out.first { it.url != "c" }.alsoOn.size)
    }

    @Test fun adHosts() {
        assertTrue(isAdHost("securepubads.g.doubleclick.net"))
        assertFalse(isAdHost("www.fanpage.it"))
        assertFalse(isAdHost("notdoubleclick.net"))
    }

    @Test fun releaseUpdate() {
        fun json(tag: String, url: String) = """{"tag_name":"$tag","body":null,"assets":[{"browser_download_url":"$url"}]}"""
        val ok = "https://github.com/mauriziobranca76-hue/krononews/releases/download/v1.10/KronoNews.apk"
        assertEquals("1.10", parseRelease(json("v1.10", ok), "1.9")?.version)
        assertNull(parseRelease(json("v1.2", ok), "1.2"))
        assertNull(parseRelease(json("v2.0", "https://example.org/altro.apk"), "1.2"))
    }

    @Test fun categories() {
        assertEquals(Category.SPORT, classify(listOf("Sport"), "https://x.it/a", "Titolo"))
        assertEquals(Category.CRONACA, classify(emptyList(), "https://x.it/cronaca/fatto", "Titolo"))
        assertEquals(Category.CRONACA, classify(emptyList(), "https://x.it/a", "Incidente sulla statale"))
        assertEquals(Category.ATTUALITA, classify(emptyList(), "https://x.it/a", "Domani scuole aperte"))
    }

    @Test fun importantAndLatest() {
        val now = 100 * 3_600_000L
        fun n(u: String, hoursAgo: Int, others: List<String>) = News(u, u, "", null, now - hoursAgo * 3_600_000L, SOURCES[0], others)
        val all = listOf(n("a", 1, emptyList()), n("b", 5, listOf("X")), n("c", 6, listOf("X", "Y")), n("d", 30, listOf("X")))
        assertEquals(listOf("c", "b"), important(all, now).map { it.url })
        assertEquals(listOf("a"), lastHours(all, now).map { it.url })
    }

    @Test fun leisureTopics() {
        assertEquals(Category.SERIE, classifyLeisure(listOf("Serie TV"), "https://x.it/a", Category.FILM))
        assertEquals(Category.FILM, classifyLeisure(emptyList(), "https://cinema.x.it/notizie/a", Category.VIDEOGIOCHI))
        assertEquals(Category.MUSICA, classifyLeisure(emptyList(), "https://www.x.it/a", Category.MUSICA))
    }

    @Test fun uniqueIds() = assertEquals(SOURCES.size, SOURCES.map { it.id }.toSet().size)

    @Test
    fun onlyNewChosenStoriesAreNotified() {
        val now = 100 * 3_600_000L
        val a = SOURCES[0]
        val b = SOURCES[1]
        fun n(url: String, title: String, source: Source, category: Category, time: Long = now) =
            News(url, title, "", null, time, source, category = category)
        val seen = n("u1", "Incendio distrugge capannone industriale Settimo", a, Category.CRONACA)
        val all = listOf(
            seen,
            n("u2", "Settimo, incendio distrugge capannone industriale", b, Category.CRONACA),
            n("u3", "Rapina in farmacia arrestato ragazzo", a, Category.CRONACA),
            n("u4", "Nuovo videogioco annunciato questa mattina", a, Category.VIDEOGIOCHI),
            n("u5", "Vecchia vicenda giudiziaria chiusa ieri", a, Category.CRONACA, now - 20 * 3_600_000L),
        )
        assertEquals(listOf("u3"), freshNews(all, setOf("u1"), setOf(Category.CRONACA), now).map { it.url })
    }

    @Test
    fun searchSkipsPaidSitesAndKeepsPublisher() {
        fun item(n: Int, site: String) = "<item><title>Titolo $n - Testata</title><link>https://news.google.com/a/$n</link>" +
            "<pubDate>Mon, 28 Dec 2026 10:00:00 GMT</pubDate><source url=\"$site\">Testata $n</source></item>"
        val xml = "<rss><channel>" + item(1, "https://www.ansa.it") + item(2, "https://torino.repubblica.it") + "</channel></rss>"
        val found = parseSearch(xml)
        assertEquals(listOf("Titolo 1"), found.map { it.title })
        assertEquals("Testata 1", found[0].source.name)
        assertTrue(matches(found[0], "titolo"))
        assertFalse(matches(found[0], "titolo assente"))
    }
}
