package de.pocketconcierge.g1.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import de.pocketconcierge.g1.Communicator
import de.pocketconcierge.g1.PairState
import de.pocketconcierge.g1.UiState
import de.pocketconcierge.g1.data.AppSettings
import de.pocketconcierge.g1.input.KeyMap
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(c: Communicator, state: UiState, onRequestPermissions: () -> Unit) {
    val s = state.settings
    var url by remember(s.serverUrl) { mutableStateOf(s.serverUrl) }
    var token by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val found by c.glasses.found.collectAsState()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Server", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = url, onValueChange = { url = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text("Server-Adresse") }, placeholder = { Text("https://example.ts.net") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        OutlinedTextField(
            value = token, onValueChange = { token = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (s.hasToken) "Geräteschlüssel pkd_… bzw. Token (gespeichert, leer lassen = behalten)" else "Geräteschlüssel pkd_… bzw. Token (oder unten koppeln)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    result = try {
                        c.saveServer(url, token.ifBlank { null })
                        token = ""
                        "Gespeichert"
                    } catch (e: Exception) {
                        e.message ?: "Ungültig"
                    }
                }
            }) { Text("Speichern") }
            OutlinedButton(onClick = {
                scope.launch {
                    val r = c.checkHealth()
                    result = r.fold(
                        { h -> "Server erreichbar · Agent ${h.agent ?: "?"} · " + if (h.sttReady) "Spracherkennung bereit (${h.stt})" else "Spracherkennung auf dem Server nicht eingerichtet" },
                        { e -> "Fehler: ${e.message ?: e.javaClass.simpleName}" },
                    )
                }
            }) { Text("Verbindung prüfen") }
        }
        result?.let { Text(it) }
        PairingBlock(c, url)

        HorizontalDivider()
        Text("Brille", style = MaterialTheme.typography.titleMedium)
        Text("Vorher die offizielle Even-App beenden bzw. dort die Brille trennen.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRequestPermissions) { Text("Berechtigungen") }
            Button(onClick = { c.glasses.startScan() }) { Text("Brille suchen") }
            OutlinedButton(onClick = { c.glasses.disconnect(); scope.launch { c.settings.setGlasses(null, null) } }) { Text("Trennen") }
        }
        if (s.glassesLeft != null) Text("Gekoppelt: L ${s.glassesLeft} · R ${s.glassesRight}", style = MaterialTheme.typography.bodySmall)
        found.forEach { p ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kanal ${p.channel}: ${if (p.left != null) "L" else "–"} ${if (p.right != null) "R" else "–"}", modifier = Modifier.padding(top = 12.dp))
                Button(enabled = p.complete, onClick = {
                    c.glasses.stopScan()
                    scope.launch { c.settings.setGlasses(p.left, p.right) }
                    c.glasses.connect(p.left!!, p.right!!, "G1 ${p.channel}")
                }) { Text("Verbinden") }
            }
        }

        HorizontalDivider()
        Text("Anzeige auf der Brille", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = s.displayMode == AppSettings.MODE_BMP, onClick = { scope.launch { c.settings.setDisplayMode(AppSettings.MODE_BMP) } }, label = { Text("Bild (BMP)") })
            FilterChip(selected = s.displayMode == AppSettings.MODE_TEXT, onClick = { scope.launch { c.settings.setDisplayMode(AppSettings.MODE_TEXT) } }, label = { Text("Text (Rückfall)") })
        }

        HorizontalDivider()
        Text("Kopfbewegung", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = s.headControl, onCheckedChange = { c.setHeadControl(it) })
            Text("Kopf heben zeigt die Karte, Kopf senken blendet sie aus", modifier = Modifier.weight(1f))
        }
        var angle by remember(s.headUpAngle) { mutableStateOf(s.headUpAngle?.toString() ?: "") }
        var angleInfo by remember { mutableStateOf<String?>(null) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = angle, onValueChange = { v -> angle = v.filter { it.isDigit() }.take(2) }, singleLine = true,
                label = { Text("Winkel 0–60° (leer = Brille entscheidet)") }, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedButton(onClick = {
                scope.launch {
                    val deg = angle.toIntOrNull()?.coerceIn(0, 60)
                    val ok = c.setHeadUpAngle(deg)
                    angleInfo = when {
                        deg == null -> "Kein Winkel gesetzt"
                        ok -> "Winkel $deg° an die Brille gesendet"
                        else -> "Gespeichert, wird beim nächsten Verbinden gesendet"
                    }
                }
            }) { Text("Setzen") }
        }
        angleInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        HorizontalDivider()
        Text("Controller-Belegung", style = MaterialTheme.typography.titleMedium)
        val km = KeyMap.parse(s.keyMap)
        val swapped = km == KeyMap.SWAPPED_AB
        val usb = km.talkKey != null
        val learning by c.learnTalkKey.collectAsState()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !swapped && !usb, onClick = { scope.launch { c.settings.setKeyMap(KeyMap.DEFAULT.serialize()) } }, label = { Text("Standard (Xbox)") })
            FilterChip(selected = swapped, onClick = { scope.launch { c.settings.setKeyMap(KeyMap.SWAPPED_AB.serialize()) } }, label = { Text("A/B getauscht") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = usb, onClick = { scope.launch { c.settings.setKeyMap(KeyMap.USB_PTT.serialize()) } }, label = { Text("USB-Gamepad (A = Sprechen)") })
            OutlinedButton(onClick = { c.learnTalkKey.value = !learning }) { Text(if (learning) "Abbrechen" else "Sprechtaste anlernen") }
        }
        Text(
            when {
                learning -> "Jetzt die gewünschte Taste am Gamepad drücken …"
                usb -> "Sprechtaste: ${keyName(km.talkKey)} halten = Aufnahme, loslassen = senden. X = Aktion, B = zurück."
                else -> "A kurz = Aktion, A halten = Sprechen, B = zurück."
            },
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun keyName(code: Int?): String = when (code) {
    null -> "–"
    KeyMap.KEYCODE_BUTTON_A -> "A"
    KeyMap.KEYCODE_BUTTON_B -> "B"
    KeyMap.KEYCODE_BUTTON_X -> "X"
    KeyMap.KEYCODE_BUTTON_Y -> "Y"
    else -> android.view.KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
}

/** Kopplung mit Gerätecode: Code anzeigen, auf /karten/ bestätigen lassen, Schlüssel abholen (Spec 002, US1). */
@Composable
private fun PairingBlock(c: Communicator, url: String) {
    val p by c.pairing.collectAsState()
    Text("Mit Gerätecode koppeln", style = MaterialTheme.typography.titleSmall)
    Text(
        "Die App holt einen Code vom Server. Auf der Seite /karten/ des Servers „Gerät anmelden → Gerät zeigt einen Code“ wählen und ihn eingeben. Danach holt die App ihren Geräteschlüssel selbst.",
        style = MaterialTheme.typography.bodySmall,
    )
    when (val st = p) {
        is PairState.Waiting -> {
            OutlinedTextField(
                value = st.code.chunked(4).joinToString(" "), onValueChange = {}, readOnly = true, singleLine = true,
                label = { Text("Gerätecode") }, modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 32.sp),
            )
            val left = ((st.untilMs - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
            Text("Warte auf Bestätigung … (gültig noch etwa $left min)", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { c.cancelPairing() }) { Text("Abbrechen") }
        }
        PairState.Starting -> Text("Hole Code …")
        is PairState.Done -> {
            Text("Gekoppelt${st.name?.let { " als „$it“" } ?: ""}. Der Schlüssel ist verschlüsselt gespeichert.")
            OutlinedButton(onClick = { c.startPairing(url) }) { Text("Neu koppeln") }
        }
        is PairState.Failed -> {
            Text(st.message)
            Button(onClick = { c.startPairing(url) }) { Text("Erneut koppeln") }
        }
        PairState.Idle -> Button(enabled = url.isNotBlank(), onClick = { c.startPairing(url) }) { Text("Mit Gerätecode koppeln") }
    }
}

/** Letzte Controller-Ereignisse zum Prüfen der Tasten. */
class ControllerLog {
    val lines = mutableStateListOf<String>()

    fun add(s: String) {
        lines.add(0, s)
        while (lines.size > 40) lines.removeAt(lines.lastIndex)
    }
}

@Composable
fun ControllerScreen(log: ControllerLog) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Jede Taste einmal drücken: Steuerkreuz ↑↓←→, A kurz, A halten, B. Jede Eingabe erscheint unten.")
        HorizontalDivider()
        Column(Modifier.verticalScroll(rememberScrollState())) {
            log.lines.forEach { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun LicensesScreen() {
    val context = LocalContext.current
    val files = remember { context.assets.list("licenses").orEmpty().sorted() }
    var open by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("G1 Communicator steht unter der MIT-Lizenz. Enthaltene fremde Teile behalten ihre Lizenz:")
        Text("• Even Realities EvenDemoApp (BSD-2-Clause): Protokoll- und BLE-Abläufe\n• Google liblc3 (Apache-2.0, mit NOTICE): LC3-Dekodierung\n• Schrift pocket-8x16 (SIL OFL 1.1), abgeleitet aus einer freien Konsolenschrift\n• Tileset std aus dem Pocket Concierge")
        files.forEach { f ->
            OutlinedButton(onClick = { open = if (open == f) null else f }) { Text(f) }
            if (open == f) {
                val text = remember(f) { context.assets.open("licenses/$f").bufferedReader().use { it.readText() } }
                Text(text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
