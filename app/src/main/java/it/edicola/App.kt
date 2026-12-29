package it.edicola

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface Screen {
    object Home : Screen
    data class Read(val news: News) : Screen
    data class Web(val url: String) : Screen
}

@Composable
fun App(model: MainViewModel) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var tab by remember { mutableIntStateOf(0) }
    val lists = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
    val context = LocalContext.current

    fun open(news: News) {
        screen = if (news.source.kind == Kind.GNEWS) Screen.Web(news.url) else Screen.Read(news)
    }

    when (val current = screen) {
        is Screen.Read -> {
            BackHandler { screen = Screen.Home }
            ReaderScreen(
                current.news,
                onBack = { screen = Screen.Home },
                onWeb = { screen = Screen.Web(current.news.url) },
                onLocked = {
                    model.hide(current.news)
                    Toast.makeText(context, "Articolo per abbonati: tolto dalla lista", Toast.LENGTH_SHORT).show()
                    screen = Screen.Home
                },
            )
        }
        is Screen.Web -> BrowserScreen(current.url, model, onClose = { screen = Screen.Home })
        Screen.Home -> Scaffold(
            bottomBar = {
                NavigationBar {
                    listOf(
                        "Italia" to Icons.Default.Home, "Torino" to Icons.Default.LocationOn,
                        "Canavese" to Icons.Default.Place, "Piemonte" to Icons.Default.Star,
                        "Fonti" to Icons.Default.Settings,
                    ).forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Icon(icon, contentDescription = null) }, label = { Text(label) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                if (tab == 4) SourcesScreen(model)
                else FrontPage(model, Area.entries[tab], lists[tab], ::open)
            }
        }
    }
}

@Composable
private fun Masthead(subtitle: String) {
    val date = SimpleDateFormat("EEEE d MMMM", Locale.ITALIAN).format(Date())
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(date.uppercase(Locale.ITALIAN), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text("KronoNews", style = MaterialTheme.typography.displaySmall)
        Text(subtitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 3.dp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrontPage(
    model: MainViewModel, area: Area, state: androidx.compose.foundation.lazy.LazyListState, open: (News) -> Unit,
) {
    val news by remember(area) { derivedStateOf { model.news(area) } }
    PullToRefreshBox(isRefreshing = model.loading, onRefresh = model::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "testata") {
                Masthead(area.label)
                val broken = SOURCES.filter { it.area == area && it.id in model.failed && it.id in model.enabled }
                if (broken.isNotEmpty()) Text(
                    "Non rispondono: " + broken.joinToString { it.name },
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                )
            }
            if (news.isEmpty() && !model.loading) item(key = "vuoto") {
                Text(
                    if (SOURCES.none { it.area == area && it.id in model.enabled }) "Nessuna fonte accesa: scegline qualcuna in Fonti."
                    else "Nessuna notizia. Controlla la connessione e trascina in basso per riprovare.",
                    Modifier.padding(20.dp),
                )
            }
            news.firstOrNull { it.image != null }?.let { hero ->
                item(key = "apertura") { Hero(hero) { open(hero) } }
            }
            val hero = news.firstOrNull { it.image != null }
            items(news.filter { it.url != hero?.url }, key = { it.url }) { n -> Row(n) { open(n) } }
        }
    }
}

private val BADGES = listOf(0xFFC8381F, 0xFF1D4E89, 0xFF2E7D4F, 0xFF8A4FA3, 0xFFB26A00, 0xFF00727A, 0xFFAD2E5E).map { Color(it) }

@Composable
fun Byline(news: News) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            news.source.name,
            Modifier.clip(RoundedCornerShape(4.dp)).background(BADGES[SOURCES.indexOf(news.source).mod(BADGES.size)])
                .padding(horizontal = 6.dp, vertical = 2.dp),
            color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
        )
        val extra = if (news.alsoOn.isEmpty()) "" else "  +${news.alsoOn.size}"
        Text(
            "  " + ago(news.time) + extra,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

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
private fun Row(news: News, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 20.dp)) {
        Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Byline(news)
                Text(news.title, style = MaterialTheme.typography.titleMedium)
                if (news.excerpt.isNotEmpty()) Text(news.excerpt, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (news.image != null) AsyncImage(
                news.image, null, Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop,
            )
        }
        HorizontalDivider()
    }
}

@Composable
private fun SourcesScreen(model: MainViewModel) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { Masthead("Scegli le tue fonti") }
        item(key = "aggiornamenti") {
            Toggle("Controllo automatico aggiornamenti", "All'apertura, al massimo una volta al giorno", model.autoUpdate, false, model::changeAutoUpdate)
            ListItem(
                headlineContent = { Text("Versione ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium) },
                supportingContent = model.updateStatus?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
                trailingContent = { OutlinedButton({ model.checkForUpdate(manual = true) }) { Text("Controlla ora") } },
            )
            HorizontalDivider()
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
