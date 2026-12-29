package it.edicola

enum class Category(val label: String) {
    CRONACA("Cronaca"), ATTUALITA("Attualità"), POLITICA("Politica"), ECONOMIA("Economia"),
    ESTERI("Esteri"), SPORT("Sport"), CULTURA("Cultura e spettacoli"),
    VIDEOGIOCHI("Videogiochi"), FILM("Film"), SERIE("Serie TV"), MUSICA("Musica"), EVENTI("Eventi");

    val leisure get() = this in VIDEOGIOCHI..MUSICA

    /** Gli argomenti che una fonte di quella sezione può produrre. */
    fun from(area: Area) = when (area) {
        Area.EVENTI -> this == EVENTI
        Area.SVAGO -> leisure
        else -> !leisure && this != EVENTI
    }
}

private val LEISURE = listOf(
    Category.VIDEOGIOCHI to "videogiochi videogames giochi games gaming",
    Category.SERIE to "serie serial serietv",
    Category.FILM to "film cinema movie movies",
    Category.MUSICA to "musica music",
).map { (c, w) -> c to w.split(' ').toSet() }

/** Le testate miste si smistano con sezione e indirizzo; altrimenti vale l'argomento della testata. */
fun classifyLeisure(sections: List<String>, url: String, topic: Category): Category {
    if (topic == Category.EVENTI) return topic
    val host = url.substringAfter("://").substringBefore('/').split('.').dropLast(2)
    val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?').split('/').dropLast(1)
    val words = (sections + host + path).flatMap { tokens(it) }.toSet()
    return LEISURE.firstOrNull { (_, keys) -> words.any { it in keys } }?.first ?: topic
}

// Parole cercate nelle sezioni dichiarate dal sito e nell'indirizzo. L'ordine decide in caso di più corrispondenze.
private val SECTIONS = listOf(
    Category.SPORT to "sport calcio juve juventus torino-fc tennis basket volley ciclismo motori formula",
    Category.POLITICA to "politica politics elezioni governo parlamento",
    Category.ECONOMIA to "economia finanza lavoro business aziende mercati",
    Category.ESTERI to "esteri mondo world internazionale europa",
    Category.CULTURA to "cultura spettacoli spettacolo cinema musica eventi libri arte teatro tv gossip",
    Category.CRONACA to "cronaca crime nera giudiziaria incidenti",
).map { (c, w) -> c to w.split(' ').toSet() }

// Se la sezione manca si guarda l'inizio delle parole del titolo.
private val TITLE = listOf(
    Category.SPORT to "juventus calcio campionato tennis sinner ciclismo pallavolo basket",
    Category.CRONACA to "incidente incendi arrest carabinier polizi rapina furt omicidi aggredi aggression investit morto morta ferit sequestr denuncia",
    Category.POLITICA to "governo ministr parlament senato meloni elezion sindac consiglio",
    Category.ECONOMIA to "econom borsa banca inflazion stipend pension aziend sciopero",
    Category.ESTERI to "ucraina russia israele gaza trump cina francia germania",
    Category.CULTURA to "mostra concerto festival film teatro museo libro",
).map { (c, w) -> c to w.split(' ') }

private fun tokens(s: String) = s.lowercase().split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }

fun classify(sections: List<String>, url: String, title: String): Category {
    val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?').split('/').dropLast(1)
    val words = (sections + path).flatMap { tokens(it) }.toSet()
    SECTIONS.firstOrNull { (_, keys) -> words.any { it in keys } }?.let { return it.first }
    val inTitle = tokens(title)
    TITLE.firstOrNull { (_, stems) -> inTitle.any { w -> stems.any { w.startsWith(it) } } }?.let { return it.first }
    return Category.ATTUALITA
}

private const val HOUR = 3_600_000L

/** Le notizie riprese da più testate nelle ultime 24 ore, prima le più diffuse. */
fun important(all: List<News>, now: Long): List<News> =
    all.filter { it.alsoOn.isNotEmpty() && now - it.time < 24 * HOUR }
        .sortedWith(compareByDescending<News> { it.alsoOn.size }.thenByDescending { it.time })

fun lastHours(all: List<News>, now: Long): List<News> = all.filter { now - it.time < 3 * HOUR }
