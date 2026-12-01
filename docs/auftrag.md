# Auftrag: G1 Communicator (Android-App)

Stand: 2026-11-29 · Auftraggeber: der Eigentümer dieses Repos · Verfasst vom „Concierge“ des Pocket Concierge (Erklärung in [kontext/01-pocket-concierge.md](kontext/01-pocket-concierge.md))

Dieses Dokument ist die **verbindliche Anforderung**. Es setzt kein Vorwissen voraus. Alles, was du zum Bauen brauchst, steht hier oder in den verlinkten Dateien unter `docs/kontext/`. Fehlt dir etwas, schreib die offene Frage in `docs/offene-fragen.md` und triff eine begründete Annahme, statt zu raten oder stehen zu bleiben.

---

## 1. Worum es geht

Der **Pocket Concierge** ist ein privates Assistenzsystem auf einem kleinen Linux-Server. Mehrere KI-Agenten (Claude Code) arbeiten dort in Rollen. Der Nutzer spricht mit genau einem davon, dem **Concierge**. Der Concierge antwortet auf kleinen Geräten nicht mit Fließtext, sondern mit **Karten**: kleinen 1-Bit-Bildschirmseiten mit Titel, wenigen Zeilen, Icons und Auswahlmöglichkeiten. Eine Karte ist JSON nach der **Karten-DSL** ([kontext/03-karten-dsl.md](kontext/03-karten-dsl.md)) und wird auf jedem Gerät aus derselben Tilemap und Bitmap-Schrift gezeichnet.

Heute gibt es zwei Geräte: eine **Web-UI** (Referenz) und das **Playdate** (Handheld mit 400×240-1-Bit-Display, Steuerkreuz, A, B und Kurbel).

**Dieses Repo baut das dritte Gerät:** eine Android-App, die

1. sich mit der Datenbrille **Even Realities G1** verbindet (zwei Bluetooth-LE-Verbindungen, eine je Bügel),
2. sich mit einem **Xbox-Wireless-Controller** (Steuerkreuz, A, B) per Bluetooth verbindet,
3. Karten vom Pocket-Concierge-Server empfängt und **auf der Brille anzeigt**,
4. die Bedienung **wie am Playdate** ermöglicht (Steuerkreuz, A, B),
5. **Sprache** über das Brillenmikrofon aufnimmt und an den Server schickt, der sie mit **Voxtral** (Spracherkennung von Mistral) in Text umwandelt und dem Concierge übergibt.

Die App ist nur ein **Gerät**. Sie denkt nicht selbst, sie zeigt an, nimmt Eingaben an und reicht sie weiter. Alle Intelligenz liegt auf dem Server.

## 2. Abgrenzung

| Im Scope | Nicht im Scope |
| --- | --- |
| Android-App in Kotlin in diesem Repo | Änderungen am Server-Repo `pocket-concierge` |
| BLE-Anbindung der G1 nach dem Vorbild der offiziellen Demo | iOS, MentraOS-Miniapp |
| Xbox-Controller über Android-Eingabeereignisse | Play-Store-Veröffentlichung |
| Kartendarstellung auf Brille und Handy-Vorschau | Eigene KI-, Agenten- oder Spracherkennungslogik |
| Audioaufnahme, LC3-Dekodierung, Upload | Eigener Server oder eigener Cloud-Dienst |
| Tests, CI, Doku, Bauanleitung | |

Braucht die App etwas, das der Server heute nicht kann, wird das **nicht hier gebaut**. Beschreibe den Bedarf in `docs/server-wuensche.md` (was, warum, Vorschlag für die Schnittstelle). Der Eigentümer gibt ihn an die Bau-Rolle des Servers weiter.

## 3. Pflichtlektüre vor dem Start

| Datei | Wozu |
| --- | --- |
| [kontext/01-pocket-concierge.md](kontext/01-pocket-concierge.md) | Was das Gesamtsystem ist, welche Rollen es gibt, wie eine Eingabe zur Karte wird |
| [kontext/02-geraete-api.md](kontext/02-geraete-api.md) | Die HTTP-Schnittstelle, über die die App mit dem Server spricht. Das ist die Verkabelung |
| [kontext/03-karten-dsl.md](kontext/03-karten-dsl.md) | Das Kartenformat, die Bedienregeln (Aktionen-Overlay) und die Grenzen |
| [kontext/04-grafik.md](kontext/04-grafik.md) | Tilemap, Bitmap-Schrift, wie gezeichnet wird, Brillenprofil 576×136 |
| [kontext/05-g1-protokoll.md](kontext/05-g1-protokoll.md) | BLE-Protokoll der G1, zusammengefasst und ergänzt aus dem Demo-Quellcode |
| [kontext/even-demo-readme.md](kontext/even-demo-readme.md) | Originalbeschreibung des Protokolls von Even Realities (Kopie) |
| [kontext/06-audio.md](kontext/06-audio.md) | Mikrofon, LC3, Umwandlung, Upload, Voxtral |
| [kontext/07-controller.md](kontext/07-controller.md) | Xbox-Controller auf Android, Tastenbelegung |
| [bauanleitung.md](bauanleitung.md) | Wie die App gebaut und installiert wird. Du hältst sie aktuell |

Externe Quellen, die du lesen darfst und solltest:

- Demo-App von Even Realities: <https://github.com/even-realities/EvenDemoApp>. Flutter-UI plus nativer Android-Teil in Kotlin, BSD-2-Clause. Wichtig sind `android/app/src/main/kotlin/.../bluetooth/BleManager.kt`, `lib/ble_manager.dart`, `lib/services/proto.dart`, `lib/services/evenai.dart`, `lib/controllers/bmp_update_manager.dart` und `android/app/src/main/cpp/` (LC3-Dekodierung über JNI).
- Server-Repo (öffentlich): <https://github.com/merlinbecker/pocket-concierge>. Vor allem `docs/karten-dsl.md`, `server/web/render.js` (**Referenz-Renderer**, den du nachbaust), `server/cards.py` (Prüfung der Karten), `specs/007-web-poc/` (Geräte-API), `specs/010-tilemap-und-schrift/`, `specs/012-kartendarstellung/`, `assets/`.
- LC3-Codec: <https://github.com/google/liblc3> (Apache-2.0).

## 4. Arbeitsweise (verbindlich)

1. **Spec Kit** (<https://github.com/github/spec-kit>) wie im Server-Repo: zuerst `constitution`, dann je Feature `specify` → `plan` → `tasks` → `implement`. Kein Code ohne Spec und Plan. Die Specs liegen unter `specs/NNN-name/`.
2. **Spike zuerst** (Abschnitt 9): offene technische Fragen am echten Gerät klären und das Ergebnis in `docs/spike.md` festhalten, bevor die große Umsetzung beginnt.
3. **Doku auf Deutsch**, Code und Bezeichner auf Englisch. arc42 knapp unter `docs/arc42/`, ein Dokument pro Kapitel, mit Entscheidungen (ADR) in Kapitel 9.
   **Diagramme:** alle Grafiken als PlantUML mit C4-PlantUML direkt im Markdown (```` ```plantuml ````), keine Bilder, kein Mermaid. DIN A4 hochkant, wenige Elemente, Fokus auf das Warum. Gerendert nur lokal und in der CI (`tools/plantuml/pumldoc.py`, Workflow „Docs“). Das arc42-Gerüst liegt unter `docs/arc42/`, die Verfassung unter `.specify/memory/constitution.md`.
4. **Kleine, nachvollziehbare Commits**. Änderungen per Branch und Pull Request auf `main`.
5. **Öffentliches Repo:** keine Tokens, Passwörter, Hostnamen, Tailnet-Namen, IP-Adressen, E-Mail-Adressen oder sonstigen persönlichen Daten. Beispielwerte sind sichtbar falsch (`https://example.ts.net`, `TOKEN_HIER`).
6. **Ehrlich dokumentieren:** Was nur am echten Gerät prüfbar ist, steht als Checkliste in `docs/abnahme/`, statt als „getestet“ zu gelten.
7. **Lizenzen:** Übernimmst du Code aus der Demo, behältst du den BSD-2-Copyright-Hinweis (Text in `LICENSES/`). liblc3 unter Apache-2.0 mit NOTICE. Die Schrift unter `vendor/pocket-concierge-assets/fonts/` steht unter der SIL OFL 1.1, Lizenz mitliefern und den Namen „Terminus“ nicht verwenden.

## 5. Technik (vorgegeben)

| Thema | Vorgabe |
| --- | --- |
| Sprache | **Kotlin** |
| UI | Jetpack Compose (Material 3), schlicht |
| Build | Gradle (Kotlin DSL) mit Version Catalog, Android Gradle Plugin aktuell stabil, JDK 17 |
| minSdk / targetSdk | minSdk 29 (Android 10) oder höher, wenn die BLE-Berechtigungen es nahelegen. targetSdk aktuell stabil. Begründen |
| Nativ | NDK und CMake für liblc3 (JNI), wie in der Demo |
| Nebenläufigkeit | Kotlin Coroutines und Flow |
| HTTP | OkHttp, inklusive SSE (`okhttp-sse`) |
| JSON | kotlinx.serialization |
| Hintergrund | **Foreground Service** (Typ `connectedDevice`, für Audio zusätzlich `microphone`), der BLE, Controller-Eingaben und Serververbindung hält |
| Speicher | DataStore für Einstellungen. Das Geräte-Token in EncryptedSharedPreferences oder per Android Keystore verschlüsselt |
| Tests | JUnit 5 bzw. JUnit 4 nach AGP-Standard, Robolectric nur wenn nötig. Renderer-Tests mit Referenzbildern (Golden Files) |
| CI | GitHub Actions: Build (`assembleDebug`), Unit-Tests, Lint. Debug-APK als Artefakt |
| Paketname | `de.pocketconcierge.g1` (Vorschlag, darfst du begründet ändern) |

## 6. Funktionen

Priorität P1 = erster Rundlauf, P2 = danach.

### F1 (P1): Server verbinden
- Einstellungen: Server-Adresse (HTTPS-URL im Tailnet, z. B. `https://<maschine>.<tailnet>.ts.net`) und Geräte-Token.
- `GET /health` prüfen und den Zustand anzeigen (erreichbar, Spracherkennung `stt`).
- Karten live über `GET /events?since=<seq>` (Server-Sent Events). Den Cursor `seq` dauerhaft speichern. Nach einem Abbruch mit Backoff neu verbinden und ab dem letzten `seq` weitermachen. Rückfall `GET /inbox?since=&limit=`.
- Die letzten 30 Karten lokal halten (offline ansehen).
- Details: [kontext/02-geraete-api.md](kontext/02-geraete-api.md).

### F2 (P1): Karten zeichnen (Renderer)
- Ein Renderer, der eine Karte (JSON) in ein **1-Bit-Bitmap** zeichnet, mit Tileset `std` und Schrift `pocket-8x16` bzw. `pocket-8x16-bold`. Beide liegen in `vendor/pocket-concierge-assets/` und gehören als Android-Assets ins APK.
- **Zwei Profile:**
  - `card-400x240`: wie Web-UI und Playdate, für die Handy-Vorschau und die Golden-Tests gegen die Web-UI.
  - `g1-576x136`: für die Brille. Layout in [kontext/04-grafik.md](kontext/04-grafik.md).
- Das Verhalten folgt `server/web/render.js`: Elementtypen, Kürzung, `*fett*` und `_kursiv_`, Kopf, Fußzeile „A Aktionen“, Aktionen-Overlay, Fokus in Checklisten, „vorgemerkt“-Zustand, Blättern bei Überlänge.
- Unbekannte Elementtypen überspringen, nie abstürzen.

### F3 (P1): Brille verbinden und anzeigen
- Brille suchen (Namensschema `G1_<kanal>_L_<x>` bzw. `_R_`), beide Bügel desselben Kanals koppeln und verbinden, MTU anfordern, Heartbeat senden, nach einem Abbruch neu verbinden.
- Karte als BMP auf die Brille übertragen (Befehle `0x15`, `0x20 0x0d 0x0e`, `0x16` mit CRC). Erst links, nach Quittung rechts, außer das Protokoll erlaubt parallel.
- Nur bei Änderung neu übertragen. Wenn möglich nur geänderte Inhalte. Dauer messen und in `docs/spike.md` festhalten.
- Rückfall, wenn die Bildübertragung nicht trägt: Textmodus (`0x4E`) mit derselben Information, reduziert.
- Status in der App: links und rechts verbunden, Akku (falls auslesbar), letzte Übertragung.

### F4 (P1): Bedienung
- **Xbox-Controller** ([kontext/07-controller.md](kontext/07-controller.md)): Steuerkreuz ↑↓←→, A, B, A halten (ab 250 ms) = Sprechen.
- **TouchBar der Brille als Rückfall:** Tipp rechts = ↓, Tipp links = ↑, Doppeltipp = B. Langes Drücken links (Even-AI-Start `0xF5 0x17`) = Sprechen.
- Regeln wie in der Karten-DSL ab 1.2: A öffnet das Aktionen-Overlay (Checklisten-Aktion des fokussierten Eintrags zuerst, dann die `choices`). Im Overlay wählt ↑↓, A bestätigt und sendet, B schließt. ←→ blättert zwischen Karten, ↑↓ ohne Overlay fokussiert Checklisten-Einträge bzw. scrollt.
- Abhaken wird sofort als „vorgemerkt“ gezeichnet und als Interaktion gesendet (`POST /interaction` mit eigener, eindeutiger `id`).
- Dieselbe Bedienung auch auf dem Handy-Bildschirm (Tippen) für Tests ohne Controller.

### F5 (P1): Sprechen
- Start: A halten am Controller oder langes Drücken links an der Brille. Dann Mikrofon rechts einschalten (`0x0E 0x01`), LC3-Pakete (`0xF1`, `seq`) sammeln. Ende beim Loslassen bzw. `0xF5 0x18`, dann Mikrofon aus (`0x0E 0x00`).
- LC3 **auf dem Handy** zu PCM s16le mono 16 kHz dekodieren (wie die Demo, liblc3 per JNI). Lücken über `seq` erkennen (Überlauf 255 → 0 beachten). Fehlende Frames mit der Packet-Loss-Concealment von liblc3 auffüllen.
- Hochladen über `PUT /rec/{id}/chunk/{n}` (≤ 64 KB je Stück) und `POST /rec/{id}/done` mit `{"rate":16000,"chunks":n,"format":"s16le"}`. Die Aufnahme lokal halten, bis der Server sie quittiert hat. Abgebrochene Uploads wiederholen (`GET /rec/{id}` zeigt, welche Stücke da sind).
- Auf der Brille während der Aufnahme eine kleine Anzeige „● Aufnahme“ (Profil-Overlay). Danach „gesendet“, bis die Antwortkarte kommt.
- Grenze: höchstens 30 s je Aufnahme (Vorgabe der Brille). Rechtzeitig vorher auf der Brille warnen.
- Rückfall: Mikrofon des Handys bzw. Headsets mit demselben Format.
- Details und Prüfpunkte: [kontext/06-audio.md](kontext/06-audio.md).

### F6 (P2): Komfort
- Text vom Handy senden (`POST /task-text`).
- Ruhemodus: Brille zeigt nichts, Karten werden gesammelt. Mit A wieder ein.
- Benachrichtigung in der Android-Statusleiste mit Verbindungszustand (Pflicht durch den Foreground Service).

## 7. Nichtfunktionale Anforderungen

| Ziel | Messbar |
| --- | --- |
| Nichts geht verloren | Nach Netz- oder BLE-Abbruch fehlt keine Karte (Cursor). Jede Aufnahme kommt an oder wird als fehlgeschlagen angezeigt |
| Schnell | Karte auf der Brille ≤ 2 s nach Eingang auf dem Handy (Ziel, im Spike messen). Tastendruck bis zur sichtbaren Reaktion ≤ 200 ms |
| Akku | Kein Dauer-Polling, SSE mit Ping. Bildübertragung nur bei Änderung |
| Sicher | Token verschlüsselt gespeichert, nie geloggt. Nur HTTPS. Keine persönlichen Daten im Repo |
| Robust | Unbekannte Karten-Elemente und kaputtes JSON führen zu einer Textkarte statt zu einem Absturz |
| Prüfbar | Renderer, Paketierung (BMP-Pakete, CRC), LC3-Dekodierung (Testdatei) und Controller-Zuordnung sind mit Unit-Tests abgedeckt |

## 8. Verkabelung mit dem Pocket Concierge

Kurz, Details in [kontext/02-geraete-api.md](kontext/02-geraete-api.md):

- Die App spricht **nur** mit der Geräte-API des Servers per HTTPS.
- Die Geräte-API ist **nur im Tailnet** erreichbar (Tailscale, ein privates VPN). Auf dem Handy muss die **Tailscale-App** laufen und mit dem Konto des Nutzers angemeldet sein. Der Server prüft, dass die Anfrage von einem freigegebenen Tailscale-Login kommt (`tailscale serve` setzt dafür eine Kopfzeile). Aus dem Internet sind die Geräte-Endpunkte absichtlich gesperrt.
- Jede Anfrage trägt die Kopfzeile `X-Token: <Geräte-Token>`. Das Token gibt der Nutzer einmal in der App ein.
- Damit Sprache funktioniert, muss auf dem Server die Spracherkennung eingerichtet sein (`PDC_STT=voxtral`, Mistral-API-Schlüssel). `GET /health` meldet das im Feld `stt`. Bei `none` zeigt die App „Spracherkennung auf dem Server nicht eingerichtet“ und erlaubt nur Text und Auswahl.
- Ob es zum Server-Repo noch Bedarf gibt, schreibst du in `docs/server-wuensche.md`. Schon bekannt und dort aufzunehmen: (a) ein Profil-Hinweis `g1`, damit der Agent Karten auch für 576×136 kurz genug schreibt, (b) eine Geräte-Kennung je App für eigene Cursor und Quittungen (heute ein gemeinsames Token für alle Geräte), (c) die Frage, ob die Assets über die Geräte-API (`/assets/{name}`) statt gebündelt kommen sollen.

## 9. Spike (zuerst, am echten Gerät)

Ergebnis in `docs/spike.md`, mit Messwerten und Entscheidungen:

1. **BLE G1:** Verbindung beider Bügel, MTU (Demo fordert 251 an), Heartbeat (`0x25`, alle 8 s in der Demo), Verhalten, wenn die offizielle Even-App gleichzeitig verbunden ist. Vermutlich muss sie getrennt bzw. beendet sein, bitte klären.
2. **Bild:** Dauer einer BMP-Übertragung 576×136, ob das Bild stehen bleibt oder erneuert werden muss, wie es wieder verschwindet, ob links und rechts parallel gesendet werden dürfen.
3. **Text-Rückfall:** Darstellung über `0x4E` (Breite 488 px, 5 Zeilen).
4. **Audio:** LC3-Frame-Größe am Gerät bestätigen (Demo: 10 ms, 16 kHz, 20 Byte pro Frame). Probeaufnahme dekodieren, als WAV speichern, an den Server schicken und Qualität der Transkription bewerten.
5. **Controller:** Xbox-Controller und G1 gleichzeitig verbunden. Welche Ereignisse liefert das Steuerkreuz (Tastencodes oder Achsen `AXIS_HAT_X/Y`)? Geht A halten zuverlässig?
6. **Server:** `/health`, `/events` und `/rec` aus der App gegen den echten Server im Tailnet.

## 10. Erster Rundlauf (Abnahme)

Jede Stufe einzeln vorführbar. Ergebnis mit Foto bzw. Bildschirmfoto und Log-Auszug in `docs/abnahme/rundlauf-1.md`.

1. **Ohne Brille:** App installiert, Server eingetragen, `/health` grün. Der Nutzer bittet den Concierge um eine Testkarte, sie erscheint als Vorschau auf dem Handy.
2. **Brille, Bild:** Dieselbe Karte erscheint auf der G1, im Profil 576×136, lesbar.
3. **Controller:** A öffnet die Aktionen auf der Brille, ↓ wählt, A sendet. Die Antwortkarte des Concierge erscheint auf der Brille. B schließt ein offenes Overlay.
4. **Checkliste:** Eine Tageskarte mit To-dos: Eintrag mit ↓ fokussieren, A, A hakt ab. Sofort „vorgemerkt“, kurz darauf die bestätigte Karte.
5. **TouchBar:** Schritte 3 und 4 mit der Brille statt dem Controller.
6. **Sprechen:** A halten und „Erinnere mich morgen um neun an den Funkschlüssel“ sagen. Der Server transkribiert, der Concierge legt die Erinnerung an, die Bestätigungskarte erscheint auf der Brille.
7. **Robustheit:** WLAN bzw. Mobilfunk kurz aus und die Brille kurz außer Reichweite. Danach fehlt keine Karte, eine währenddessen gemachte Aufnahme kommt an.

## 11. Lieferumfang

- Lauffähige App (Debug-APK als CI-Artefakt) mit F1 bis F5.
- `specs/` (Spec Kit), `docs/arc42/`, `docs/spike.md`, `docs/abnahme/`, `docs/server-wuensche.md`, `docs/offene-fragen.md`.
- Tests und grüne CI.
- **[docs/bauanleitung.md](bauanleitung.md), vollständig und geprüft.** Ein Mensch ohne Android-Erfahrung muss damit die App bauen bzw. das CI-APK holen, aufs Handy bringen und einrichten können: Tailscale, Server-Adresse, Token, Brille koppeln, Controller koppeln, erste Karte. Die Datei enthält schon eine Gliederung, die du füllst und aktuell hältst.

## 12. Entscheidungen des Auftraggebers (schon getroffen)

| Frage | Entscheidung |
| --- | --- |
| Repo | `merlinbecker/g1-communicator`, öffentlich |
| Sprache | Kotlin, mit Bauanleitung |
| Controller | Xbox Wireless Controller (Steuerkreuz und zwei Tasten A, B werden genutzt) |
| Wer baut | Ein eigener Agent in diesem Repo. Später übernimmt die Bau-Rolle „arborist“ des Pocket Concierge die Pflege |
| Darstellung | Gleiche Tilemap und Schrift wie Playdate, eigenes Layout für 576×136 |
| Lizenz | MIT für eigenen Code. Fremde Teile (BSD-2, Apache-2.0, OFL) behalten ihre Lizenz, ihre Hinweise kommen in einen Lizenz-Bildschirm der App |
| Audio | Brillenmikrofon, Umwandlung LC3 → PCM auf dem Handy, Transkription mit Voxtral auf dem Server |
