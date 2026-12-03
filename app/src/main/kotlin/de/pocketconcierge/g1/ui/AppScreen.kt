package de.pocketconcierge.g1.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import de.pocketconcierge.g1.Communicator
import de.pocketconcierge.g1.Link
import de.pocketconcierge.g1.RecSource
import de.pocketconcierge.g1.UiState
import de.pocketconcierge.g1.input.Command
import de.pocketconcierge.g1.render.Bitmap1
import de.pocketconcierge.g1.render.RenderProfile
import kotlinx.coroutines.launch

enum class Screen { MAIN, SETTINGS, CONTROLLER, LICENSES }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(c: Communicator, log: ControllerLog, onRequestPermissions: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.MAIN) }
    val state by c.state.collectAsState()
    MaterialTheme {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text(if (screen == Screen.MAIN) "G1 Communicator" else screenTitle(screen)) },
                navigationIcon = {
                    if (screen != Screen.MAIN) TextButton(onClick = { screen = Screen.MAIN }) { Text("‹ Zurück") }
                },
            )
        }) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (screen) {
                    Screen.MAIN -> MainScreen(c, state, onNavigate = { screen = it })
                    Screen.SETTINGS -> SettingsScreen(c, state, onRequestPermissions)
                    Screen.CONTROLLER -> ControllerScreen(log)
                    Screen.LICENSES -> LicensesScreen()
                }
            }
        }
    }
}

private fun screenTitle(s: Screen) = when (s) {
    Screen.MAIN -> "G1 Communicator"
    Screen.SETTINGS -> "Einstellungen"
    Screen.CONTROLLER -> "Controller testen"
    Screen.LICENSES -> "Lizenzen"
}

@Composable
private fun MainScreen(c: Communicator, state: UiState, onNavigate: (Screen) -> Unit) {
    var profile by rememberSaveable { mutableStateOf(RenderProfile.G1_576X136) }
    var text by rememberSaveable { mutableStateOf("") }
    var sendInfo by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val snap = state.session

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusBlock(state)
        val frame = state.tileFrame
        if (state.tiles && frame != null) {
            // Format tiles-1 (Spec 002): dasselbe Bild 576×136 wie auf der Brille, Tippen = A
            val image = remember(frame) { frame.toImageBitmap(RenderProfile.G1_576X136) }
            Image(
                bitmap = image,
                contentDescription = "Karte auf der Brille",
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(576f / 136f)
                    .background(Color.Black)
                    .pointerInput(Unit) { detectTapGestures { c.command(Command.Confirm) } },
            )
            Text(
                (if (state.tileCount == 0) "Noch keine Karten" else "Tile-Karten (tiles-1) · ${state.tileCount}") +
                    (if (state.tileStatus.isNotBlank()) " · ${state.tileStatus}" else "") +
                    (if (!state.headUp) " · Kopf gesenkt: Brille aus" else ""),
                style = MaterialTheme.typography.bodySmall,
            )
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = profile == RenderProfile.G1_576X136, onClick = { profile = RenderProfile.G1_576X136 }, label = { Text("Brille 576×136") })
            FilterChip(selected = profile == RenderProfile.CARD_400X240, onClick = { profile = RenderProfile.CARD_400X240 }, label = { Text("Karte 400×240") })
        }
        if (snap != null && !state.tiles) {
            val image = remember(snap, profile) {
                c.renderer.render(profile, snap.card, snap.view, snap.nav).bitmap.toImageBitmap(profile)
            }
            Image(
                bitmap = image,
                contentDescription = snap.card?.title ?: "Keine Karte",
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(profile.width.toFloat() / profile.height)
                    .background(Color.Black)
                    .pointerInput(profile) {
                        detectTapGestures { o ->
                            val x = (o.x / size.width * profile.width).toInt()
                            val y = (o.y / size.height * profile.height).toInt()
                            if (profile == RenderProfile.CARD_400X240) c.tapPreview(x, y) else c.command(Command.Confirm)
                        }
                    },
            )
            Text(
                if (snap.cards.isEmpty()) "Noch keine Karten" else "Karte ${snap.nav.index} von ${snap.nav.total} · ${snap.nav.info}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        ButtonPad(c, state)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Text an den Concierge") }, modifier = Modifier.weight(1f))
            Button(enabled = text.isNotBlank() && state.link == Link.LIVE, onClick = {
                val t = text
                scope.launch {
                    val r = c.sendText(t)
                    sendInfo = if (r.isSuccess) "gesendet" else "nicht gesendet: ${r.exceptionOrNull()?.message}"
                    if (r.isSuccess) text = ""
                }
            }) { Text("Senden") }
        }
        sendInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { c.setSilent(!state.silent) }) { Text(if (state.silent) "Ruhemodus aus" else "Ruhemodus") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onNavigate(Screen.SETTINGS) }) { Text("Einstellungen") }
            OutlinedButton(onClick = { onNavigate(Screen.CONTROLLER) }) { Text("Controller testen") }
            OutlinedButton(onClick = { onNavigate(Screen.LICENSES) }) { Text("Lizenzen") }
        }
    }
}

@Composable
private fun StatusBlock(s: UiState) {
    val server = when (s.link) {
        Link.LIVE -> "● Server verbunden (live)"
        Link.CONNECTING -> "○ Server: verbinde …"
        Link.OFFLINE -> "✕ Server offline: ${s.linkError ?: ""}"
        Link.NOT_CONFIGURED -> "○ Server nicht eingerichtet (Einstellungen)"
    }
    val stt = when {
        s.health == null -> ""
        s.health.sttReady -> " · Spracherkennung: ${s.health.stt}"
        else -> " · Spracherkennung auf dem Server nicht eingerichtet"
    }
    val g = s.glasses
    val glasses = "Brille: links ${g.left.label()}, rechts ${g.right.label()}" +
        (g.lastTransferMs?.let { " · letzte Übertragung $it ms${if (g.lastTransferOk == false) " (Fehler)" else ""}${if (g.textMode) " (Text)" else ""}" } ?: "")
    Column {
        Text(server + stt, style = MaterialTheme.typography.bodyMedium)
        Text(glasses, style = MaterialTheme.typography.bodyMedium)
        s.recording?.let {
            Text("● Aufnahme (${if (it.source == RecSource.GLASSES) "Brille" else "Handy"}) ${it.seconds} s, verloren: ${it.lost}", color = Color.Red)
        }
        if (s.pendingUploads > 0) Text("Aufnahmen in Warteschlange: ${s.pendingUploads}", style = MaterialTheme.typography.bodySmall)
    }
}

private fun de.pocketconcierge.g1.glasses.G1Link.State.label() = when (this) {
    de.pocketconcierge.g1.glasses.G1Link.State.READY -> "verbunden"
    de.pocketconcierge.g1.glasses.G1Link.State.CONNECTING -> "verbinde"
    de.pocketconcierge.g1.glasses.G1Link.State.DISCONNECTED -> "getrennt"
}

/** Bedienung per Tippen (Tests ohne Controller): Steuerkreuz, A, B und Sprechen (halten). */
@Composable
private fun ButtonPad(c: Communicator, state: UiState) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PadButton("↑") { c.command(Command.Up) }
                Row { PadButton("←") { c.command(Command.Left) }; Spacer(Modifier.size(48.dp)); PadButton("→") { c.command(Command.Right) } }
                PadButton("↓") { c.command(Command.Down) }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PadButton("B") { c.command(Command.Back) }
                    PadButton("A") { c.command(Command.Confirm) }
                }
                HoldButton(
                    label = if (state.recording != null) "● loslassen" else "Halten: Sprechen",
                    onDown = { c.startRecording(RecSource.GLASSES) },
                    onUp = { c.stopRecording() },
                )
            }
        }
    }
}

@Composable
private fun PadButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.size(56.dp, 48.dp)) { Text(label) }
}

@Composable
private fun HoldButton(label: String, onDown: () -> Unit, onUp: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(48.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small)
            .padding(horizontal = 16.dp)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onDown()
                    tryAwaitRelease()
                    onUp()
                })
            },
    ) { Text(label) }
}

/** 1-Bit-Bild für die Vorschau: Brille hell-grün auf schwarz, Karte schwarz auf weiß. */
fun Bitmap1.toImageBitmap(profile: RenderProfile): ImageBitmap {
    val ink = if (profile == RenderProfile.G1_576X136) 0xFF7CFF7C.toInt() else 0xFF000000.toInt()
    val paper = if (profile == RenderProfile.G1_576X136) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    val px = IntArray(width * height) { if (pixels[it]) ink else paper }
    return Bitmap.createBitmap(px, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
}
