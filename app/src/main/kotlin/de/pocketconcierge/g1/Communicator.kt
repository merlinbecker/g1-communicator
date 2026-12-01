package de.pocketconcierge.g1

import android.content.Context
import android.util.Log
import de.pocketconcierge.g1.audio.Lc3Decoder
import de.pocketconcierge.g1.audio.Lc3Stream
import de.pocketconcierge.g1.audio.PhoneMic
import de.pocketconcierge.g1.audio.RecordingGate
import de.pocketconcierge.g1.audio.RecordingStore
import de.pocketconcierge.g1.audio.RecordingUploader
import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.data.AppSettings
import de.pocketconcierge.g1.data.Settings
import de.pocketconcierge.g1.glasses.G1Bmp
import de.pocketconcierge.g1.glasses.G1Glasses
import de.pocketconcierge.g1.glasses.G1Protocol
import de.pocketconcierge.g1.glasses.GlassesStatus
import de.pocketconcierge.g1.input.Command
import de.pocketconcierge.g1.net.ApiClient
import de.pocketconcierge.g1.net.ApiException
import de.pocketconcierge.g1.net.Health
import de.pocketconcierge.g1.render.CardRenderer
import de.pocketconcierge.g1.render.RenderAssets
import de.pocketconcierge.g1.render.RenderProfile
import de.pocketconcierge.g1.render.TextFallback
import de.pocketconcierge.g1.session.CardSession
import de.pocketconcierge.g1.session.Interaction
import de.pocketconcierge.g1.session.SessionSnapshot
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher

enum class Link { NOT_CONFIGURED, CONNECTING, LIVE, OFFLINE }

enum class RecSource { GLASSES, PHONE }

data class RecordingState(val source: RecSource, val startedAt: Long, val seconds: Int = 0, val lost: Int = 0)

data class UiState(
    val session: SessionSnapshot? = null,
    val link: Link = Link.NOT_CONFIGURED,
    val linkError: String? = null,
    val health: Health? = null,
    val glasses: GlassesStatus = GlassesStatus(),
    val recording: RecordingState? = null,
    val pendingUploads: Int = 0,
    val silent: Boolean = false,
    val settings: AppSettings = AppSettings(),
)

/**
 * Herz der App: hält Karten, Bedienung, Serververbindung, Brille und Aufnahme zusammen.
 * Lebt so lange wie der Prozess; der Foreground Service hält den Prozess am Leben.
 * Alle Änderungen an der [CardSession] laufen auf [main] (ein Thread), damit sie nicht konkurrieren.
 */
class Communicator(private val context: Context) {
    private val main = Executors.newSingleThreadExecutor { Thread(it, "g1-session") }.asCoroutineDispatcher()
    val scope = CoroutineScope(SupervisorJob() + main)

    val settings = Settings(context)
    val assets: RenderAssets by lazy { RenderAssets.load { context.assets.open(it).use { s -> s.readBytes() } } }
    val renderer: CardRenderer by lazy { CardRenderer(assets) }
    private lateinit var session: CardSession
    val glasses = G1Glasses(context, scope)
    private val store = RecordingStore(File(context.filesDir, "recordings"))
    private val phoneMic = PhoneMic(scope)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private val interactions = Channel<Interaction>(Channel.UNLIMITED)
    private val uploadKick = Channel<Unit>(Channel.CONFLATED)
    private val displayKick = MutableStateFlow(0L)
    private var serverJob: Job? = null
    private var started = false
    @Volatile private var api: ApiClient? = null

    // Aufnahme
    private val recLock = Any()
    private var writer: RecordingStore.Writer? = null
    private var decoder: Lc3Decoder? = null
    private var lc3: Lc3Stream? = null
    private var recTicker: Job? = null
    private val recGate = RecordingGate()

    fun start() {
        if (started) return
        started = true
        scope.launch {
            store.recoverPartial()
            session = CardSession(
                layout = { p, c, v, n -> renderer.render(p, c, v, n) },
                newId = { RecordingStore.newId() },
                initialCards = settings.loadCards(),
                initialSince = settings.since(),
            )
            publish()
            launch { settings.flow.collect { s -> _state.value = _state.value.copy(settings = s) } }
            restartServer()
            launch { glasses.status.collect { g -> _state.value = _state.value.copy(glasses = g); if (g.ready) kickDisplay() } }
            launch { glasses.events.collect { onGlassesEvent(it) } }
            launch { interactionLoop() }
            launch { uploadLoop() }
            launch { displayLoop() }
            val s = settings.current()
            if (s.glassesLeft != null && s.glassesRight != null) glasses.connect(s.glassesLeft, s.glassesRight, null)
            uploadKick.trySend(Unit)
        }
    }

    // ------------------------------------------------------------ Zustand

    private fun publish() {
        _state.value = _state.value.copy(session = session.snapshot(), pendingUploads = store.pending().size, silent = session.silent)
        kickDisplay()
    }

    private fun kickDisplay() { displayKick.value = displayKick.value + 1 }

    /** Befehl aus Controller, TouchBar oder Handy. */
    fun command(cmd: Command) = scope.launch {
        if (!::session.isInitialized) return@launch
        when (cmd) {
            Command.TalkStart -> startRecording(RecSource.GLASSES)
            Command.TalkStop -> stopRecording()
            Command.Confirm -> if (session.silent) { setSilent(false); return@launch } else handle(cmd)
            else -> handle(cmd)
        }
    }

    private fun handle(cmd: Command) {
        session.handle(cmd)?.let { send(it) }
        publish()
    }

    fun tapPreview(x: Int, y: Int) = scope.launch {
        if (!::session.isInitialized) return@launch
        session.tap(x, y)?.let { send(it) }
        publish()
    }

    fun showCard(i: Int) = scope.launch {
        if (!::session.isInitialized) return@launch
        session.show(i); publish()
    }

    fun setSilent(on: Boolean) = scope.launch {
        session.setSilent(on)
        if (on) glasses.exit()
        publish()
    }

    private fun setInfo(s: String) {
        session.setInfo(s)
        publish()
    }

    private fun send(i: Interaction) {
        session.setInfo("sende: ${i.label}")
        interactions.trySend(i)
    }

    // ------------------------------------------------------------ Server

    private suspend fun restartServer() {
        serverJob?.cancelAndJoin()
        val s = settings.current()
        val token = settings.token()
        api = null
        if (s.serverUrl.isBlank() || token.isNullOrBlank()) {
            _state.value = _state.value.copy(link = Link.NOT_CONFIGURED, health = null)
            return
        }
        val client = try { ApiClient(s.serverUrl, token) } catch (e: IllegalArgumentException) {
            _state.value = _state.value.copy(link = Link.NOT_CONFIGURED, linkError = e.message)
            return
        }
        api = client
        serverJob = scope.launch { serverLoop(client) }
        uploadKick.trySend(Unit)
    }

    /** Ablauf: /health, /inbox aufholen, /events live. Bei Fehler Backoff 1–60 s, dann von vorn. */
    private suspend fun serverLoop(client: ApiClient) {
        var backoff = 1000L
        while (scope.isActive) {
            _state.value = _state.value.copy(link = Link.CONNECTING)
            try {
                val h = client.health()
                _state.value = _state.value.copy(health = h)
                catchUp(client)
                _state.value = _state.value.copy(link = Link.LIVE, linkError = null)
                backoff = 1000L
                client.events(session.deck.since).collect { card -> addCards(listOf(card)) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? ApiException)?.message ?: "Server nicht erreichbar (Tailscale an?)"
                Log.w(TAG, "Serververbindung: ${e.javaClass.simpleName}")
                _state.value = _state.value.copy(link = Link.OFFLINE, linkError = msg)
            }
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(60_000)
        }
    }

    private suspend fun catchUp(client: ApiClient) {
        while (true) {
            val inbox = client.inbox(session.deck.since, 20)
            if (inbox.cards.isEmpty()) break
            addCards(inbox.cards)
            if (inbox.cards.size < 20) break
        }
    }

    private suspend fun addCards(cards: List<Card>) {
        val before = session.deck.since
        if (session.addCards(cards) > 0 || session.deck.since != before) {
            settings.saveCards(session.deck.since, session.deck.cards)
        }
        publish()
    }

    /** Prüft die Verbindung einmal (Button „Verbindung prüfen“). */
    suspend fun checkHealth(): Result<Health> {
        val c = api ?: return Result.failure(IllegalStateException("Server-Adresse und Token eintragen"))
        return try { Result.success(c.health().also { h -> _state.value = _state.value.copy(health = h) }) } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val serverSettingsMutex = Mutex()

    suspend fun saveServer(url: String, token: String?) = withContext(main) { serverSettingsMutex.withLock {
        ApiClient.parseBase(url) // wirft bei ungültiger Adresse
        val old = settings.current().serverUrl
        if (old.isNotBlank() && old != url.trim().trimEnd('/')) {
            // Erst die alte Verbindung ganz beenden, damit sie keine Karten mehr einsortiert,
            // dann Karten und Cursor zurücksetzen (neuer Server hat eigene seq-Nummern).
            serverJob?.cancelAndJoin()
            serverJob = null
            api = null
            session.resetServer()
            settings.resetCards()
            publish()
        }
        if (token != null) settings.setToken(token)
        settings.setServer(url)
        restartServer()
    } }

    suspend fun sendText(text: String): Result<String?> {
        val c = api ?: return Result.failure(IllegalStateException("Nicht verbunden"))
        return try { Result.success(c.taskText(text)) } catch (e: Exception) { Result.failure(e) }
    }

    /** Interaktionen mit gleicher id bis zu 6× wiederholen (idempotent auf dem Server). */
    private suspend fun interactionLoop() {
        for (i in interactions) {
            var delayMs = 1000L
            var done = false
            for (attempt in 1..6) {
                val c = api ?: break
                try {
                    c.interaction(i)
                    done = true
                    break
                } catch (e: ApiException) {
                    if (e.status in 400..499) break
                } catch (e: Exception) {
                    // Netzfehler: wiederholen
                }
                delay(delayMs)
                delayMs = (delayMs * 2).coerceAtMost(8000)
            }
            setInfo(if (done) "gesendet: ${i.label}" else "nicht gesendet: ${i.label}")
        }
    }

    // ------------------------------------------------------------ Brille

    private var lastBmpHash: Int? = null
    private var lastText: String? = null

    /** Zeichnet bei jeder Änderung neu und überträgt nur, wenn sich das Bild geändert hat (neuester Stand gewinnt). */
    private suspend fun displayLoop() {
        combine(displayKick, glasses.status.map { it.ready }.distinctUntilChanged()) { _, ready -> ready }
            .conflate() // während einer Übertragung nur den neuesten Stand merken, nichts abbrechen
            .collect { ready ->
                if (!ready || !::session.isInitialized) { lastBmpHash = null; lastText = null; return@collect }
                if (session.silent) { lastBmpHash = null; lastText = null; return@collect }
                val snap = session.snapshot()
                val mode = settings.current().displayMode
                if (mode == AppSettings.MODE_TEXT) {
                    val text = TextFallback.format(snap.card, snap.view, snap.nav)
                    if (text == lastText) return@collect
                    if (glasses.sendText(text)) lastText = text
                    return@collect
                }
                val bmp = withContext(Dispatchers.Default) {
                    renderer.render(RenderProfile.G1_576X136, snap.card, snap.view, snap.nav).bitmap
                }
                val hash = bmp.contentHash()
                if (hash == lastBmpHash) return@collect
                if (glasses.sendBmp(G1Bmp.encode(bmp))) lastBmpHash = hash
            }
    }

    private suspend fun onGlassesEvent(e: G1Protocol.Event) {
        when (e) {
            is G1Protocol.Event.Audio -> onAudio(e.seq, e.data)
            is G1Protocol.Event.Tap -> command(if (e.side == G1Protocol.Side.LEFT) Command.Up else Command.Down)
            G1Protocol.Event.DoubleTap -> command(Command.Back)
            G1Protocol.Event.TalkStart -> startRecording(RecSource.GLASSES)
            G1Protocol.Event.TalkStop -> stopRecording()
            is G1Protocol.Event.Silent -> setSilent(e.on)
            is G1Protocol.Event.Other -> Unit
        }
    }

    // ------------------------------------------------------------ Aufnahme

    /** Startet eine Aufnahme. Quelle Brille, wenn verbunden, sonst Handy-Mikrofon. */
    fun startRecording(preferred: RecSource) = scope.launch {
        if (!recGate.tryStart()) return@launch
        val h = _state.value.health
        if (h != null && !h.sttReady) { recGate.reset(); setInfo("Spracherkennung auf dem Server nicht eingerichtet"); return@launch }
        try {
        val source = if (preferred == RecSource.GLASSES && glasses.status.value.ready) RecSource.GLASSES else RecSource.PHONE
        val w = store.start()
        synchronized(recLock) { writer = w }
        if (source == RecSource.GLASSES) {
            val d = try { Lc3Decoder() } catch (e: Throwable) { null }
            if (d == null) { abortRecording("LC3-Decoder fehlt"); return@launch }
            synchronized(recLock) {
                decoder = d
                lc3 = Lc3Stream { frame -> synchronized(recLock) { writer?.write(d.decode(frame)) } }
            }
            if (!glasses.mic(true)) { abortRecording("Mikrofon der Brille antwortet nicht"); return@launch }
        } else {
            if (!PermissionState.hasMic(context)) { abortRecording("Mikrofon-Berechtigung fehlt"); return@launch }
            G1Service.startMicrophone(context, true)
            if (!phoneMic.start { pcm, n -> synchronized(recLock) { writer?.write(pcm, n) } }) {
                abortRecording("Handy-Mikrofon nicht verfügbar"); return@launch
            }
        }
        val t0 = System.currentTimeMillis()
        _state.value = _state.value.copy(recording = RecordingState(source, t0))
        session.setRecording("● Aufnahme 0 s")
        publish()
        // Wurde A schon losgelassen, während das Mikrofon startete? Dann jetzt beenden.
        if (recGate.started()) { abortRecording("Aufnahme während des Starts beendet"); return@launch }
        recTicker = scope.launch {
            while (isActive) {
                delay(1000)
                val sec = ((System.currentTimeMillis() - t0) / 1000).toInt()
                val lost = synchronized(recLock) { lc3?.lostPackets ?: 0 }
                _state.value = _state.value.copy(recording = _state.value.recording?.copy(seconds = sec, lost = lost))
                session.setRecording(
                    if (sec >= RecordingStore.WARN_SECONDS) "● Aufnahme $sec s – gleich Ende" else "● Aufnahme $sec s",
                )
                publish()
                if (sec >= RecordingStore.MAX_SECONDS) { stopRecording(); break }
            }
        }
        } catch (e: kotlinx.coroutines.CancellationException) {
            withContext(kotlinx.coroutines.NonCancellable) { abortRecording("Aufnahme abgebrochen") }
            throw e
        } catch (e: Exception) {
            abortRecording("Aufnahme konnte nicht gestartet werden")
        }
    }

    private fun onAudio(seq: Int, data: ByteArray) {
        synchronized(recLock) { lc3?.push(seq, data) }
    }

    private suspend fun abortRecording(msg: String) {
        phoneMic.stop()
        G1Service.startMicrophone(context, false)
        glasses.mic(false)
        synchronized(recLock) {
            writer?.let { store.discard(it) }
            writer = null
            decoder?.close(); decoder = null; lc3 = null
        }
        _state.value = _state.value.copy(recording = null)
        session.setRecording(null)
        recGate.reset()
        setInfo(msg)
    }

    /** Stopp-Wunsch (Loslassen, 0xF5 0x18, 30-s-Grenze). Während des Starts wird er gemerkt. */
    fun stopRecording() = scope.launch {
        if (recGate.requestStop() == RecordingGate.StopAction.STOP_NOW) finishRecording()
    }

    private suspend fun finishRecording() {
        try {
            finishRecordingInner()
        } finally {
            recGate.reset()
        }
    }

    private suspend fun finishRecordingInner() {
        val rec = _state.value.recording ?: return
        recTicker?.cancel()
        if (rec.source == RecSource.GLASSES) glasses.mic(false) else { phoneMic.stop(); G1Service.startMicrophone(context, false) }
        delay(150) // letzte Pakete abwarten
        val w: RecordingStore.Writer?
        val stats: Lc3Stream?
        synchronized(recLock) {
            w = writer; writer = null
            stats = lc3; lc3 = null
            decoder?.close(); decoder = null
        }
        _state.value = _state.value.copy(recording = null)
        session.setRecording(null)
        if (w == null) { publish(); return }
        stats?.let { Log.i(TAG, "Aufnahme: ${it.packets} Pakete, ${it.lostPackets} verloren, ${it.duplicates} doppelt") }
        if (w.bytes < RecordingStore.MIN_BYTES) {
            store.discard(w)
            setInfo("Zu kurz. A halten und sprechen.")
            return
        }
        store.finish(w)
        setInfo("gesendet, warte auf Antwort …")
        uploadKick.trySend(Unit)
    }

    private val uploadMutex = Mutex()

    /** Lädt alle offenen Aufnahmen hoch; bei Fehler später erneut (Backoff), Dateien bleiben bis zur Quittung. */
    private suspend fun uploadLoop() {
        var backoff = 2000L
        for (u in uploadKick) {
            uploadMutex.withLock {
                val c = api ?: return@withLock
                for (id in store.pending()) {
                    try {
                        RecordingUploader(c).upload(id, withContext(Dispatchers.IO) { store.data(id) })
                        store.delete(id)
                        backoff = 2000L
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Upload fehlgeschlagen: ${e.javaClass.simpleName}")
                        if (e is ApiException && e.status in setOf(400, 404, 413)) {
                            store.delete(id)
                            setInfo("Aufnahme abgelehnt (${e.status})")
                        } else {
                            setInfo("Aufnahme wartet auf Netz")
                            scope.launch { delay(backoff); uploadKick.trySend(Unit) }
                            backoff = (backoff * 2).coerceAtMost(60_000)
                            break
                        }
                    }
                }
                publish()
            }
        }
    }

    companion object {
        private const val TAG = "Communicator"
    }
}
