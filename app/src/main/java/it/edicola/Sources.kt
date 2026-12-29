package it.edicola

enum class Area(val label: String) { ITALIA("Italia e mondo"), TORINO("Torino"), CANAVESE("Canavese"), PIEMONTE("Piemonte"), SVAGO("Svago"), EVENTI("Eventi") }

/** FEED = RSS/Atom; SITEMAP = mappa notizie; PAGE = link presi dalla home; GNEWS = titoli da Google News, lettura nel browser. */
enum class Kind { FEED, SITEMAP, PAGE, GNEWS }

data class Source(
    val id: String,
    val name: String,
    val area: Area,
    val kind: Kind,
    val urls: List<String>,
    val defaultOn: Boolean = false,
    /** La testata pubblica anche articoli per abbonati: si controlla ogni pagina prima di mostrarla. */
    val checkPaywall: Boolean = false,
    /** Argomento fisso delle testate di svago. */
    val topic: Category? = null,
)

private fun s(id: String, name: String, area: Area, vararg urls: String, on: Boolean = false, kind: Kind = Kind.FEED, check: Boolean = false) =
    Source(id, name, area, kind, urls.toList(), on, check)

private fun fun_(id: String, name: String, topic: Category, url: String, on: Boolean = true) =
    Source(id, name, Area.SVAGO, Kind.FEED, listOf(url), on, false, topic)

private fun ev(id: String, name: String, url: String) =
    Source(id, name, Area.EVENTI, Kind.FEED, listOf(url), true, false, Category.EVENTI)

val SOURCES: List<Source> = listOf(
    s("ansa", "ANSA", Area.ITALIA, "https://www.ansa.it/sito/ansait_rss.xml", on = true),
    s("ilpost", "Il Post", Area.ITALIA, "https://www.ilpost.it/italia/feed/", "https://www.ilpost.it/mondo/feed/", on = true),
    s("open", "Open", Area.ITALIA, "https://www.open.online/feed/", on = true),
    s("today", "Today", Area.ITALIA, "https://www.today.it/rss", on = true, check = true),
    s("agi", "AGI", Area.ITALIA, "https://www.agi.it/cronaca/rss", on = true),
    s("adnkronos", "Adnkronos", Area.ITALIA, "https://www.adnkronos.com/RSS_PrimaPagina.xml", on = true),
    s("fanpage", "Fanpage", Area.ITALIA, "https://news.google.com/rss/search?q=site:fanpage.it+when:1d&hl=it&gl=IT&ceid=IT:it", on = true, kind = Kind.GNEWS),
    s("tgcom", "TGCOM24", Area.ITALIA, "https://www.tgcom24.mediaset.it/rss/homepage.xml"),
    s("sky", "Sky TG24", Area.ITALIA, "https://tg24.sky.it/rss/tg24.xml"),
    s("rainews", "RaiNews", Area.ITALIA, "https://www.rainews.it/rss/tutti"),
    s("euronews", "Euronews", Area.ITALIA, "https://it.euronews.com/rss"),
    s("notizie", "Notizie.it", Area.ITALIA, "https://www.notizie.it/feed/"),
    s("lapresse", "LaPresse", Area.ITALIA, "https://www.lapresse.it/feed/"),
    s("globalist", "Globalist", Area.ITALIA, "https://www.globalist.it/feed/"),
    s("blitz", "Blitz Quotidiano", Area.ITALIA, "https://www.blitzquotidiano.it/feed/"),
    s("affari", "Affaritaliani", Area.ITALIA, "https://www.affaritaliani.it/rss"),
    s("linkiesta", "Linkiesta", Area.ITALIA, "https://www.linkiesta.it/feed/", check = true),
    s("libero", "Libero", Area.ITALIA, "https://www.liberoquotidiano.it/arc/outboundfeeds/sitemap-news/latest/", kind = Kind.SITEMAP, check = true),
    s("iltempo", "Il Tempo", Area.ITALIA, "https://www.iltempo.it/arc/outboundfeeds/sitemap-news/latest/", kind = Kind.SITEMAP, check = true),

    s("torinocronaca", "Torino Cronaca", Area.TORINO, "https://www.torinocronaca.it/rss.jsp?sezione=794", on = true),
    s("torinotoday", "TorinoToday", Area.TORINO, "https://www.torinotoday.it/rss", on = true, check = true),
    s("torinoggi", "Torino Oggi", Area.TORINO, "https://www.torinoggi.it/rss.xml", on = true),
    s("mole24", "Mole24", Area.TORINO, "https://mole24.it/sitemap-news.xml", on = true, kind = Kind.SITEMAP),
    s("torinotop", "Torino Top News", Area.TORINO, "https://www.torinotopnews.it/feed/"),
    s("zipnews", "Zipnews", Area.TORINO, "https://www.zipnews.it/feed/"),

    s("qcanavese", "Quotidiano Canavese", Area.CANAVESE, "https://www.quotidianocanavese.it/sitemap-news.xml", on = true, kind = Kind.SITEMAP),
    s("primacanavese", "Prima il Canavese", Area.CANAVESE, "https://primailcanavese.it/feed/", on = true),
    s("obiettivo", "ObiettivoNews", Area.CANAVESE, "https://www.obiettivonews.it/feed/", on = true),
    s("lavoce", "La Voce", Area.CANAVESE, "https://www.giornalelavoce.it/rss.jsp?sezione=761", "https://www.giornalelavoce.it/rss.jsp?sezione=760", on = true),

    s("ansapiemonte", "ANSA Piemonte", Area.PIEMONTE, "https://www.ansa.it/piemonte/notizie/piemonte_rss.xml"),
    s("qpiemontese", "Quotidiano Piemontese", Area.PIEMONTE, "https://www.quotidianopiemontese.it/feed/"),
    s("spiffero", "Lo Spiffero", Area.PIEMONTE, "https://lospiffero.com/rss.php"),
    s("nuovasocieta", "Nuova Società", Area.PIEMONTE, "https://nuovasocieta.it/feed/"),
    s("novaratoday", "NovaraToday", Area.PIEMONTE, "https://www.novaratoday.it/rss", check = true),
    s("cuneodice", "CuneoDice", Area.PIEMONTE, "https://www.cuneodice.it/rss/attualita/cuneo-e-valli/rss2.0.xml"),
    s("targatocn", "TargatoCn", Area.PIEMONTE, "https://www.targatocn.it/rss.xml"),
    s("ideawebtv", "IdeaWebTV", Area.PIEMONTE, "https://www.ideawebtv.it/feed/"),
    s("primacuneo", "Prima Cuneo", Area.PIEMONTE, "https://primacuneo.it/feed/"),
    s("vocealba", "La Voce di Alba", Area.PIEMONTE, "https://www.lavocedialba.it/rss.xml"),
    s("newsbiella", "NewsBiella", Area.PIEMONTE, "https://www.newsbiella.it/rss.xml"),
    s("atnews", "ATNews", Area.PIEMONTE, "https://www.atnews.it/feed/"),
    s("radiogold", "RadioGold", Area.PIEMONTE, "https://radiogold.it/feed/"),
    s("ossolanews", "OssolaNews", Area.PIEMONTE, "https://www.ossolanews.it/rss.xml"),
    s("vercelli", "InfoVercelli24", Area.PIEMONTE, "https://www.infovercelli24.it/rss.xml"),
    s("valsusa", "ValsusaOggi", Area.PIEMONTE, "https://www.valsusaoggi.it/feed/"),

    fun_("everyeye", "Everyeye", Category.VIDEOGIOCHI, "https://www.everyeye.it/feed/feed_news_rss.asp"),
    fun_("spaziogames", "SpazioGames", Category.VIDEOGIOCHI, "https://www.spaziogames.it/feed/"),
    fun_("ign", "IGN Italia", Category.VIDEOGIOCHI, "https://it.ign.com/feed.xml"),
    fun_("tgm", "The Games Machine", Category.VIDEOGIOCHI, "https://www.thegamesmachine.it/feed/", on = false),
    fun_("badtaste", "BadTaste", Category.FILM, "https://www.badtaste.it/feed"),
    fun_("movieplayer", "Movieplayer", Category.FILM, "https://movieplayer.it/rss/news.xml"),
    fun_("comingsoon", "ComingSoon", Category.FILM, "https://www.comingsoon.it/feedrss/cinema"),
    fun_("tvserial", "TVSerial", Category.SERIE, "https://www.tvserial.it/feed/"),
    fun_("tvblog", "TVBlog", Category.SERIE, "https://www.tvblog.it/feed"),
    fun_("rockol", "Rockol", Category.MUSICA, "https://www.rockol.it/rss/news"),
    fun_("rollingstone", "Rolling Stone", Category.MUSICA, "https://www.rollingstone.it/musica/feed/"),
    fun_("allmusic", "All Music Italia", Category.MUSICA, "https://www.allmusicitalia.it/feed"),

    ev("guidatorino", "Guida Torino", "https://www.guidatorino.com/feed/"),
    ev("qpeventi", "Quotidiano Piemontese", "https://www.quotidianopiemontese.it/category/eventi/feed/"),
    ev("obiettivoeventi", "ObiettivoNews (Canavese)", "https://www.obiettivonews.it/category/eventi/feed/"),
)
