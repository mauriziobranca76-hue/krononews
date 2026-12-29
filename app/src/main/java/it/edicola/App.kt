package it.edicola

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface Screen {
    object Home : Screen
    data class Read(val news: News) : Screen
    data class Web(val url: String) : Screen
    object Settings : Screen
    object Search : Screen
    object Sources : Screen
}

private val TABS = listOf(
    "Ultim'ora" to Icons.Default.Notifications, "Italia" to Icons.Default.Home, "Locali" to Icons.Default.LocationOn,
    "Svago" to Icons.Default.PlayArrow, "Eventi" to Icons.Default.DateRange,
)
private val LATEST = listOf("Importanti", "Ultime 3 ore")
private val LOCAL = listOf(Area.TORINO, Area.CANAVESE, Area.PIEMONTE)

@Composable
fun App(model: MainViewModel) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var tab by remember { mutableIntStateOf(0) }
    var latest by remember { mutableIntStateOf(0) }
    var local by remember { mutableIntStateOf(0) }
    var category by remember { mutableStateOf<Category?>(null) }
    val lists = remember { mutableMapOf<Int, LazyListState>() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Da un articolo aperto nella ricerca si torna ai risultati.
    var fromSearch by remember { mutableStateOf(false) }
    fun back() { screen = if (fromSearch) Screen.Search else Screen.Home }
    fun leaveSearch() { fromSearch = false; screen = Screen.Home }

    fun list(i: Int) = lists.getOrPut(i) { LazyListState() }
    fun open(news: News) {
        screen = if (news.source.kind == Kind.GNEWS) Screen.Web(news.url) else Screen.Read(news)
    }

    LaunchedEffect(model.pending) {
        model.pending?.let { open(it); model.pending = null }
    }

    when (val current = screen) {
        is Screen.Read -> {
            BackHandler { back() }
            ReaderScreen(
                current.news,
                onBack = ::back,
                onWeb = { screen = Screen.Web(current.news.url) },
                onLocked = {
                    model.hide(current.news)
                    Toast.makeText(context, "Articolo per abbonati: tolto dalla lista", Toast.LENGTH_SHORT).show()
                    back()
                },
            )
        }
        is Screen.Web -> BrowserScreen(current.url, model, onClose = ::back)
        Screen.Search -> {
            BackHandler { leaveSearch() }
            Scaffold { padding ->
                Box(Modifier.padding(bottom = padding.calculateBottomPadding())) {
                    SearchScreen(model, list(6), ::open, ::leaveSearch)
                }
            }
        }
        Screen.Settings -> {
            BackHandler { screen = Screen.Home }
            Scaffold { padding ->
                Box(Modifier.padding(bottom = padding.calculateBottomPadding())) {
                    SettingsScreen(model, list(5), { screen = Screen.Sources }) { screen = Screen.Home }
                }
            }
        }
        Screen.Sources -> {
            BackHandler { screen = Screen.Settings }
            Scaffold { padding ->
                Box(Modifier.padding(bottom = padding.calculateBottomPadding())) {
                    SourcesScreen(model, list(7)) { screen = Screen.Settings }
                }
            }
        }
        Screen.Home -> Scaffold(
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TABS.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i,
                            // Toccando di nuovo la scheda aperta si torna in cima.
                            onClick = { if (tab == i) scope.launch { list(i).animateScrollToItem(0) } else { tab = i; category = null } },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            },
            floatingActionButton = {
                val state = list(tab)
                val down by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 2 } }
                if (down) ExtendedFloatingActionButton(
                    onClick = { scope.launch { state.scrollToItem(minOf(state.firstVisibleItemIndex, 6)); state.animateScrollToItem(0) } },
                    icon = { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) },
                    text = { Text("Torna all'inizio") },
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            },
        ) { padding ->
            Box(Modifier.padding(bottom = padding.calculateBottomPadding())) {
                val toTop = { scope.launch { list(tab).scrollToItem(0) }; Unit }
                val settings = { screen = Screen.Settings }
                val search = { fromSearch = true; screen = Screen.Search }
                when (tab) {
                    0 -> {
                        val all by remember { derivedStateOf { model.allNews() } }
                        val now = System.currentTimeMillis()
                        FrontPage(
                            model, "Ultim'ora", list(0), LATEST, latest, { latest = it; toTop() },
                            if (latest == 0) important(all, now) else lastHours(all, now),
                            if (latest == 0) "Nessuna notizia ripresa da più testate nelle ultime 24 ore." else "Niente di nuovo nelle ultime 3 ore.",
                            category, { category = it; toTop() }, ::open, settings, search,
                        )
                    }
                    else -> {
                        val area = when (tab) { 1 -> Area.ITALIA; 2 -> LOCAL[local]; 3 -> Area.SVAGO; else -> Area.EVENTI }
                        val news by remember(area) { derivedStateOf { model.news(area) } }
                        val off = SOURCES.none { it.area == area && it.id in model.enabled }
                        FrontPage(
                            model, area.label, list(tab), if (tab == 2) LOCAL.map { it.label } else emptyList(), local, { local = it; toTop() },
                            news,
                            if (off) "Nessuna fonte accesa in questa sezione: scegline qualcuna in Impostazioni, Fonti."
                            else "Nessuna notizia. Controlla la connessione e tocca Aggiorna.",
                            category, { category = it; toTop() }, ::open, settings, search,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Masthead(subtitle: String, onRefresh: (() -> Unit)? = null, onSettings: (() -> Unit)? = null, onBack: (() -> Unit)? = null) {
    val date = SimpleDateFormat("EEEE d MMMM", Locale.ITALIAN).format(Date())
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.linearGradient(LocalPalette.current.header))
            .statusBarsPadding().padding(start = 22.dp, end = 10.dp, top = 14.dp, bottom = 20.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro", tint = Color.White) }
        Column(Modifier.weight(1f)) {
            Text(date.uppercase(Locale.ITALIAN), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_art), null, Modifier.size(52.dp).graphicsLayer(scaleX = 1.35f, scaleY = 1.35f))
                Spacer(Modifier.width(8.dp))
                Text("KronoNews", style = MaterialTheme.typography.displaySmall, color = Color.White, maxLines = 1)
            }
            Text(subtitle, style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.9f))
        }
        if (onRefresh != null) IconButton(onRefresh) { Icon(Icons.Default.Refresh, "Aggiorna", tint = Color.White) }
        if (onSettings != null) IconButton(onSettings) { Icon(Icons.Default.Settings, "Impostazioni", tint = Color.White) }
    }
}

@Composable
private fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, change: (T) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { o -> FilterChip(selected = o == selected, onClick = { change(o) }, label = { Text(label(o)) }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrontPage(
    model: MainViewModel, title: String, state: LazyListState,
    tabs: List<String>, tabSelected: Int, changeTab: (Int) -> Unit,
    all: List<News>, empty: String,
    category: Category?, changeCategory: (Category?) -> Unit, open: (News) -> Unit, settings: () -> Unit, search: () -> Unit,
) {
    val news = if (category == null) all else all.filter { it.category == category }
    PullToRefreshBox(isRefreshing = model.loading, onRefresh = model::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
            item(key = "testata") {
                Masthead(title, model::refresh, settings)
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = search, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Cerca notizie", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (tabs.isNotEmpty()) Chips(tabs.indices.toList(), tabSelected, { tabs[it] }, changeTab)
                val leisure = title == Area.SVAGO.label
                if (title != Area.EVENTI.label) Chips(
                    listOf<Category?>(null) + Category.entries.filter { it.from(if (leisure) Area.SVAGO else Area.ITALIA) },
                    category, { it?.label ?: "Tutte" }, changeCategory,
                )
                val broken = SOURCES.filter { it.id in model.failed && it.id in model.enabled }
                if (broken.isNotEmpty()) Text(
                    "Non rispondono: " + broken.joinToString { it.name },
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                )
            }
            if (news.isEmpty() && !model.loading) item(key = "vuoto") {
                Text(if (category != null && all.isNotEmpty()) "Nessuna notizia in questa categoria." else empty, Modifier.padding(20.dp))
            }
            itemsIndexed(news, key = { _, n -> n.url }) { i, n ->
                // La prima e poi una ogni sette in grande, per spezzare la lista.
                if (i % 7 == 0 && n.image != null) Hero(n) { open(n) } else NewsRow(n) { open(n) }
            }
        }
    }
}

@Composable
private fun SearchScreen(model: MainViewModel, state: LazyListState, open: (News) -> Unit, back: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val results = model.results()
    LaunchedEffect(Unit) { if (model.query.isEmpty()) focus.requestFocus() }
    fun go() {
        keyboard.clearFocus()
        model.search()
        scope.launch { state.scrollToItem(0) }
    }
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = 88.dp)) {
        item(key = "testata") {
            Masthead("Cerca", onBack = back)
            OutlinedTextField(
                model.query, { model.query = it },
                Modifier.fillMaxWidth().padding(16.dp).focusRequester(focus),
                placeholder = { Text("Cosa cerchi?") }, singleLine = true, shape = RoundedCornerShape(50),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { go() }),
                trailingIcon = { IconButton(::go) { Icon(Icons.Default.Search, "Cerca") } },
            )
            if (model.searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            if (model.searchFailed) Text("La ricerca sul web non risponde.", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.primary)
            if (!model.searching && results?.isEmpty() == true) Text("Nessun risultato.", Modifier.padding(20.dp))
        }
        items(results.orEmpty(), key = { it.url }) { n -> NewsRow(n) { open(n) } }
    }
}

@Composable
private fun SourcesScreen(model: MainViewModel, state: LazyListState, back: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = 88.dp)) {
        item {
            Masthead("Scegli le tue fonti", onBack = back)
            Text(
                "All'inizio sono accese solo le principali, per una prima pagina snella e veloce. Accendi quelle che vuoi.",
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyMedium,
            )
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ model.setEnabled(SOURCES, true) }) { Text("Accendi tutte") }
                OutlinedButton(model::defaultSources) { Text("Solo le principali") }
            }
        }
        Area.entries.forEach { area ->
            val group = SOURCES.filter { it.area == area }
            item(key = area.name) {
                Toggle(area.label, "Tutta la sezione", group.all { it.id in model.enabled }, true) { model.setEnabled(group, it) }
            }
            items(group, key = { it.id }) { s ->
                val note = when {
                    s.kind == Kind.GNEWS -> "Si apre nel browser"
                    s.checkPaywall -> "Controllo abbonati su ogni articolo"
                    else -> null
                }
                Toggle(s.name, note, s.id in model.enabled, false) { model.setEnabled(listOf(s), it) }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SettingsScreen(model: MainViewModel, state: LazyListState, sources: () -> Unit, back: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = 88.dp)) {
        item { Masthead("Impostazioni", onBack = back) }
        item {
            SettingsCard("Fonti") {
                Text("Scegli le testate da cui ricevere notizie ed eventi.", style = MaterialTheme.typography.bodyMedium)
                Button(sources) { Text("Scegli le fonti") }
            }
        }
        item { ThemeCard(model) }
        item {
            SettingsCard("Carattere") {
                FontChoice.entries.forEach { f ->
                    Row(Modifier.fillMaxWidth().clickable { model.changeFont(f) }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(model.font == f, { model.changeFont(f) })
                        Text(f.label, fontFamily = f.family, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text("Grandezza del testo: ${(model.textScale * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                // Si applica al rilascio, così il cursore non si sposta sotto il dito.
                var scale by remember { mutableFloatStateOf(model.textScale) }
                Slider(scale, { scale = it }, valueRange = 0.8f..1.4f, steps = 5, onValueChangeFinished = { model.changeTextScale(scale) })
            }
        }
        item { NotificationsCard(model) }
        item {
            SettingsCard("Aggiornamenti") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Controllo automatico all'apertura", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(model.autoUpdate, model::changeAutoUpdate)
                }
                model.updateStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton({ model.checkForUpdate(manual = true) }) { Text("Controlla ora") }
            }
        }
        item {
            SettingsCard("Informazioni") {
                Text("KronoNews, versione ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                Text("Ideata da Maurizio Branca, sviluppata con Claude di Anthropic.", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Notizie e immagini appartengono alle rispettive testate, indicate su ogni articolo. " +
                        "Librerie: Jetpack Compose, jsoup, Readability4J, Coil.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeCard(model: MainViewModel) {
    SettingsCard("Tema") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Palette.entries.forEach { p ->
                val chosen = model.palette == p
                Box(
                    Modifier.size(width = 96.dp, height = 60.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(p.header))
                        .border(if (chosen) 3.dp else 0.dp, if (chosen) MaterialTheme.colorScheme.onSurface else Color.Transparent, RoundedCornerShape(14.dp))
                        .selectable(selected = chosen) { model.changePalette(p) },
                    Alignment.Center,
                ) {
                    Text((if (chosen) "✓ " else "") + p.label, color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { m ->
                FilterChip(selected = model.mode == m, onClick = { model.changeMode(m) }, label = { Text(m.label) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationsCard(model: MainViewModel) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    // Tornando dalle impostazioni di Android lo stato va riletto.
    LifecycleResumeEffect(Unit) {
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    SettingsCard("Notifiche") {
        Text("Scegli per quali argomenti essere avvisato.", style = MaterialTheme.typography.bodyMedium)
        listOf("Notizie" to Area.ITALIA, "Svago" to Area.SVAGO, "Torino e dintorni" to Area.EVENTI).forEach { (title, area) ->
            Text(title, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.filter { it.from(area) }.forEach { c ->
                    FilterChip(selected = c in model.notify, onClick = {
                        if (c !in model.notify && !allowed && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                        model.toggleNotify(c)
                    }, label = { Text(c.label) })
                }
            }
        }
        if (!allowed && model.notify.isNotEmpty()) {
            Text("Le notifiche di KronoNews sono bloccate in Android.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton({
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Apri le impostazioni di Android") }
        }
        Text(
            "Il controllo avviene circa ogni 30 minuti, sulle fonti accese, al massimo 5 avvisi per volta. " +
                "Il risparmio energetico del telefono può ritardarli.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val BADGES = listOf(0xFFC8381F, 0xFF1D4E89, 0xFF2E7D4F, 0xFF8A4FA3, 0xFFB26A00, 0xFF00727A, 0xFFAD2E5E).map { Color(it) }

@Composable
fun Byline(news: News) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            news.source.name,
            Modifier.clip(RoundedCornerShape(50)).background(badge(news)).padding(horizontal = 8.dp, vertical = 2.dp),
            color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
        )
        val extra = if (news.alsoOn.isEmpty()) "" else "  +${news.alsoOn.size}"
        Text(
            "  " + listOf(news.category.label, ago(news.time) + extra).filter { it.isNotEmpty() }.joinToString(" · "),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun badge(news: News) = BADGES[SOURCES.indexOf(news.source).mod(BADGES.size)]

private fun ago(time: Long): String {
    if (time == 0L) return ""
    val minutes = (System.currentTimeMillis() - time) / 60_000
    return when {
        minutes < 1 -> "adesso"
        minutes < 60 -> "$minutes min fa"
        minutes < 24 * 60 -> "${minutes / 60} h fa"
        else -> SimpleDateFormat("d MMM", Locale.ITALIAN).format(Date(time))
    }
}

@Composable
private fun Hero(news: News, onClick: () -> Unit) {
    Card(
        onClick = onClick, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        AsyncImage(news.image, null, Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentScale = ContentScale.Crop)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Byline(news)
            Text(news.title, style = MaterialTheme.typography.headlineSmall)
            if (news.excerpt.isNotEmpty()) Text(news.excerpt, maxLines = 3, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NewsRow(news: News, onClick: () -> Unit) {
    Card(
        onClick = onClick, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
        shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Byline(news)
                Text(news.title, style = MaterialTheme.typography.titleMedium)
                if (news.excerpt.isNotEmpty()) Text(news.excerpt, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val shape = Modifier.size(92.dp).clip(RoundedCornerShape(14.dp))
            if (news.image != null) AsyncImage(news.image, null, shape, contentScale = ContentScale.Crop)
            else Box(shape.background(Brush.linearGradient(listOf(badge(news), LocalPalette.current.ink))), Alignment.Center) {
                Text(news.source.name.take(1), style = MaterialTheme.typography.displaySmall, color = Color.White)
            }
        }
    }
}

@Composable
private fun Toggle(title: String, note: String?, on: Boolean, header: Boolean, change: (Boolean) -> Unit) {
    ListItem(
        headlineContent = {
            Text(title, style = if (header) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyMedium)
        },
        supportingContent = note?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        trailingContent = { Switch(checked = on, onCheckedChange = change) },
        modifier = Modifier.clickable { change(!on) },
    )
}
