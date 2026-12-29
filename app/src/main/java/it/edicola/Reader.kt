package it.edicola

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(news: News, onBack: () -> Unit, onWeb: () -> Unit, onLocked: () -> Unit) {
    val content by produceState<Content?>(null, news.url) { value = loadArticle(news.url) }
    val context = LocalContext.current
    LaunchedEffect(content) { if (content == Content.Locked) onLocked() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro") } },
                actions = {
                    TextButton(onWeb) { Text("Pagina originale") }
                    IconButton({
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, news.url)
                        context.startActivity(Intent.createChooser(send, null))
                    }) { Icon(Icons.Default.Share, "Condividi") }
                },
            )
        },
    ) { padding ->
        SelectionContainer(Modifier.padding(padding)) {
            LazyColumn(
                Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Byline(news)
                        Text(news.title, style = MaterialTheme.typography.headlineSmall)
                        news.image?.let { Picture(it) }
                    }
                }
                when (val c = content) {
                    null -> item { Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() } }
                    is Content.Article -> items(c.blocks.filterNot { it is Block.Image && it.url == news.image }) { b ->
                        when (b) {
                            is Block.Text -> Text(b.text, style = MaterialTheme.typography.bodyLarge)
                            is Block.Heading -> Text(b.text, style = MaterialTheme.typography.titleMedium)
                            is Block.Quote -> Text(
                                b.text, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge,
                                fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.primary,
                            )
                            is Block.Image -> Picture(b.url)
                        }
                    }
                    Content.Unreadable -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Non riesco a estrarre il testo di questo articolo.")
                            Button(onWeb) { Text("Apri la pagina originale") }
                        }
                    }
                    Content.Locked -> Unit
                }
            }
        }
    }
}

@Composable
private fun Picture(url: String) {
    AsyncImage(url, null, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.FillWidth)
}
