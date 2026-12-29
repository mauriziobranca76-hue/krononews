package it.edicola

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Finestra che compare quando su GitHub c'è una versione più nuova. */
@Composable
fun UpdatePrompt(model: MainViewModel) {
    val info = model.update ?: return
    if (model.updateDismissed) return
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Float?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val busy = progress != null
    AlertDialog(
        onDismissRequest = { if (!busy) model.updateDismissed = true },
        title = { Text("Aggiornamento disponibile: ${info.version}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hai la versione ${BuildConfig.VERSION_NAME}.")
                if (info.notes.isNotEmpty()) Text(info.notes.take(600))
                progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                message?.let { Text(it) }
            }
        },
        confirmButton = {
            Button(enabled = !busy, onClick = {
                scope.launch {
                    progress = 0f
                    message = try {
                        installUpdate(context, info) { progress = it }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        "Aggiornamento non riuscito: ${e.message}"
                    }
                    progress = null
                }
            }) { Text("Scarica e installa") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { model.updateDismissed = true }) { Text("Più tardi") } },
    )
}
