# Spec 002: Tile-Karten, Kopfbewegung und USB-Controller

**Branch**: `002-tiles-kopf-controller` · **Erstellt**: 2026-12-03 · **Status**: umgesetzt (Code und Unit-Tests), Gerätechecks offen ([docs/abnahme/rundlauf-2.md](../../docs/abnahme/rundlauf-2.md))
**Grundlage**: docs/auftrag.md (F1, F3, F4, F5), Vertrag `tiles-1` des Servers (`specs/042-tilemap-raster/contracts/tile-raster.md`), Geräte-API des Kartenverteilers (`specs/023-kartenverteiler/contracts/geraete-api.md`), Recherche in [research.md](research.md)
**Betroffene arc42-Kapitel**: 3, 5, 6, 8, 9 (ADR-010 bis ADR-013), 11, 12, 13

## Ziel

Die App wird ein vollwertiges Gerät des Kartenverteilers: Sie koppelt sich mit Gerätecode, bekommt einen eigenen Geräteschlüssel `pkd_…` und empfängt die Karten als **Tile-Raster** (`tiles-1`), die der Server schon für die Brille gerendert hat (Profil `g1-576x136`). Die App setzt nur noch Tiles zu einem 1-Bit-Bild zusammen. Dazu kommen zwei Bedienwege: **Kopf heben** zeigt die Tageskarte, **Kopf senken** blendet sie aus. Ein **USB-Gamepad** am Handy dient als Sprechtaste (A drücken = Aufnahme, loslassen = senden).

## User Stories

### US1 (P1): Mit Gerätecode koppeln
Als Nutzer koppele ich die App wie den Playdate: Die App zeigt einen Code, ich bestätige ihn auf `/karten/`, die App holt sich ihren Schlüssel.

**Unabhängiger Test**: Gegen einen Testserver (MockWebServer) Kopplung starten und abholen; Schlüssel landet verschlüsselt in den Einstellungen.

**Akzeptanz**
1. **Gegeben** eine gespeicherte Server-Adresse, **wenn** ich in den Einstellungen „Mit Gerätecode koppeln“ tippe, **dann** ruft die App `POST /geraet/v1/kopplung` mit `{"art":"g1","name":"G1 Communicator"}` auf und zeigt den Code groß in einem Feld, dazu die Restzeit.
2. Die App fragt alle `intervall` Sekunden `POST /geraet/v1/kopplung/abholen`. `202` = weiter warten, `200` = Schlüssel `pkd_…` wird im Android Keystore verschlüsselt gespeichert (ADR-007) und die Serververbindung startet neu. `410` = „Code abgelaufen“, neuer Versuch per Knopf. `404` = „Server kennt die Kopplung nicht“, `429` = „Zu viele Kopplungen, später erneut“.
3. Der Schlüssel erscheint nie im Log und nie in der Oberfläche. Das bisherige Feld „Geräte-Token“ bleibt als manueller Weg (Schlüssel einfügen).

### US2 (P1): Tile-Karten empfangen und zeigen
Als Nutzer sehe ich auf der Brille genau das Layout, das der Server für 576×136 rendert.

**Unabhängiger Test**: Unit-Tests für Parser, Einsortieren, Zusammensetzen (Golden-Bytes), Paging, Fokus und Aktionen, ohne Android.

**Akzeptanz**
1. Alle Abrufe (`/inbox`, `/events`) tragen `X-PDC-Format: tiles-1` (bei `/events` zusätzlich `?format=tiles-1`). Antwortet der Server mit demselben Kopf, verarbeitet die App **Hüllen** (`id`, `key`, `job`, `ansicht`, `r`). Fehlt der Kopf (alter Server), bleibt alles wie in Spec 001 (Karten-JSON, eigener Renderer). Jeder Modus hat einen eigenen Cursor (wie der R1-Client).
2. Empfang wie beim R1-Client: erst `/inbox?since=&limit=20` bis leer, dann `/events` (Push per SSE), nach Abbruch Backoff 1–60 s. Ereignisse `card` (Hülle) und `bestand` (`{"ids":[…]}`) werden ausgewertet; `bestand` aus `/inbox` ebenso. Karten außerhalb des Bestands verwirft die App.
3. Einsortieren: gleiche `id` ignorieren; gleicher `key`, gleicher `job` oder neue `basis` ersetzt. Es gibt höchstens eine Basis (Tageskarte) und eine Liste offener Fenster; gezeigt wird das älteste offene Fenster über der Basis, sonst die Basis. Die letzten 30 Hüllen bleiben gespeichert (offline).
4. Zusammensetzen: Jede Zelle `id & 0x0FFF` wird aus der gebündelten Tilemap `pocket` (8×16) an `(x·8, y·16 + 4)` gesetzt; Bit 12 tauscht Tinte und Papier, Zelle 0 = nur Papier. Ergebnis ist ein 1-Bit-Bild 576×136 (72 × 8 Zellen, Versatz (0, 4), Rand = Papier). **Tinte leuchtet** auf der Brille, Papier ist dunkel bzw. durchsichtig (Kapitel 8, Polarität). Das Bild geht als BMP wie in Spec 001 an die Brille, nur bei Änderung.
5. Fenster stehen mittig in der Fläche 72 × 8 ab (0, 0). Ist ein Raster (Basis oder Fenster) höher als 8 Zeilen, wird geblättert: ←→ (Controller) springt um eine Seite, ↑↓ bzw. Tipp links/rechts an der TouchBar gehen zum vorigen/nächsten Fokusziel und blättern mit, ohne Fokusziele blättern sie seitenweise. Zeilen aus `fix` bleiben stehen.
6. Lokaler Zustand wie im Vertrag: Fokus = Fokusziel mit `id ^ 0x1000`, Vormerkung `p` sofort nach dem Senden, Statusfeld `st` mit eigenem Text aus den Schrift-Glyphs von `pocket.json` (nie Systemschrift). Kommt eine neue Fassung, bleibt der Fokus auf dem Ziel mit gleichem `item`/`value`.
7. Eingaben ohne Tilemap-Lücken: Unbekannte Zell-IDs werden als Papier gezeichnet, kaputte Hüllen übersprungen; nichts stürzt ab.
8. Die Handy-Vorschau zeigt dasselbe 576×136-Bild (grün auf schwarz). Der Textmodus (Rückfall `0x4E`) liest die sichtbaren Zeilen über `chars` aus den Zell-IDs zurück.

### US3 (P1): Kartenaktionen
**Akzeptanz**
1. A (bzw. Tippen in die Vorschau) auf einem Fokusziel mit `a` sendet `POST /interaction` mit `{"id":<neu>,"card":<id der Hülle>, …a}` (gleiche `id` bei Wiederholungen, bis 6 Versuche) und setzt die Vormerkung `p`. Ein `choose` auf einem Fenster schließt es lokal (der Server schließt mit).
2. Fokusziel mit `close: true` oder B bzw. Doppeltipp schließt das oberste Fenster lokal und sendet `{"id":…,"card":…,"action":"close"}` ohne Wiederholung. Auf der Basis tut B nichts.
3. Antwort `410` verwirft die Karte und wiederholt nicht („Karte nicht mehr aktuell“).
4. Ein Aktionen-Overlay gibt es in `tiles-1` nicht (Vertrag § 2); A kurz bleibt „aktivieren“.

### US4 (P2): Kopf heben und senken
Als Nutzer sehe ich die Tageskarte, wenn ich den Kopf hebe, und nichts, wenn ich ihn senke.

**Akzeptanz**
1. Die Brille meldet `0xF5 0x02` (Kopf gehoben) und `0xF5 0x03` (Kopf gesenkt); Quellen in [research.md](research.md). Bei Kopf gesenkt sendet die App `0x18` (Anzeige verlassen) an beide Bügel und überträgt nichts mehr; bei Kopf gehoben zeigt sie die aktuelle Ansicht (ohne offenes Fenster: die Tageskarte) und überträgt sie neu, auch wenn sie sich nicht geändert hat (die Brille kann inzwischen ihr eigenes Dashboard zeigen).
2. Schalter in den Einstellungen „Kopfbewegung steuert die Anzeige“ (Standard an). Aus = Verhalten wie in Spec 001.
3. Bis zum ersten Ereignis gilt „gehoben“ (nichts bleibt dunkel, wenn die Codes am Gerät anders sind). Während einer Aufnahme bleibt die Anzeige an.
4. Optional: Winkel für „Kopf gehoben“ einstellen (0–60°, Befehl `0x0B <winkel> 0x01` an den rechten Bügel, Antwort `0x0B 0xC9`). Wird nur gesendet, wenn der Nutzer ihn in den Einstellungen setzt.

### US5 (P1): USB-Gamepad als Sprechtaste
Als Nutzer stecke ich ein normales USB-Gamepad per USB-OTG ans Handy und spreche, solange ich A gedrückt halte.

**Akzeptanz**
1. Belegung „USB-Gamepad (A = Sprechen)“ in den Einstellungen: A drücken startet die Aufnahme sofort, Loslassen beendet sie und lädt hoch (gleiche Logik wie langes Drücken links an der TouchBar: `TalkStart`/`TalkStop`). X übernimmt „A kurz“ (aktivieren), B bleibt zurück, Steuerkreuz bleibt.
2. „Sprechtaste anlernen“: Die nächste Gamepad-Taste wird die Sprechtaste (ersetzt A in der USB-Belegung). Standard ist A.
3. Die Belegungen „Standard (Xbox)“ (A kurz = aktivieren, A ab 250 ms = Sprechen) und „A/B getauscht“ bleiben unverändert und sind weiter der Standard.
4. Gerät getrennt bzw. App im Hintergrund während der Aufnahme: `TalkStop` (wie bisher `InputMachine.reset`).
5. Unit-Tests für die `InputMachine` (Sprechtaste, Anlernen, Zusammenspiel mit A lang).

## Funktionale Anforderungen (Kurzform)
- FR-001 Kopplung per Gerätecode, Art `g1`, Schlüssel per Keystore (US1).
- FR-002 Formatweiche `tiles-1` mit Rückfall auf Karten-JSON (US2.1).
- FR-003 Push per SSE mit `bestand`, Abruf als Rückfall (US2.2).
- FR-004 Tilemap `pocket` im APK, geholt mit `tools/assets/sync-tilemap.sh`, kein Download zur Laufzeit.
- FR-005 Zusammensetzen 576×136, Golden-Bytes im Test (US2.4).
- FR-006 Blättern bei mehr als 8 Zeilen (US2.5).
- FR-007 Aktionen `check`/`uncheck`/`choose`/`close` nach Vertrag (US3).
- FR-008 Kopf heben/senken (US4).
- FR-009 Sprechtaste am USB-Gamepad (US5).
- Audio bleibt PCM s16le 16 kHz, kein Opus.

## Annahmen (bis zur Klärung am Gerät bzw. mit dem Server)
- **Profil `g1-576x136`** gibt es im Server noch nicht auf `main`; die App übernimmt die Werte aus dem Auftrag: Zelle 8×16, 72 Spalten, 8 sichtbare Zeilen, Bild 576×136, Versatz (0, 4) (4 px Rand oben und unten, zusammen die 8 px Rest), Variante `mono`, interaktiv, Fensterfläche 72 × 8 ab (0, 0). Weicht der Server ab, ändert sich nur `G1TileProfile` (eine Stelle). Server-Wunsch in docs/server-wuensche.md.
- **Art `g1`** bei der Kopplung: Ein Server ohne diese Art legt das Gerät als `playdate` an (Profil 400×240, Abruf). Dann sind die Raster 50 breit; die App zeigt die linken 72 Spalten bzw. das ganze Raster mittig und blättert. Server-Wunsch: Art `g1` mit Profil `g1-576x136`, Weg `push-sse`.
- **Kopplung**: Der Vertrag lässt das Gerät den Code anzeigen und den Eigentümer ihn auf `/karten/` bestätigen. Das „Feld für den Code“ in den Einstellungen zeigt deshalb den Code an; eine Eingabe eines Codes am Handy kennt der Server nicht.
- **Kopf-Ereignisse** kommen laut MentraOS nur vom rechten Bügel; die App wertet beide aus (doppelte Ereignisse schaden nicht).
- **USB vs. Bluetooth**: Android unterscheidet ein USB-Gamepad nicht zuverlässig von einem Bluetooth-Gamepad (die Busart ist keine öffentliche API). Darum wählt der Nutzer die Belegung; Standard bleibt Xbox, weil der Auftrag (Abschnitt 12) den Xbox-Controller festlegt.
- Ein Raster breiter als 72 Zellen wird links abgeschnitten gezeigt (kommt mit dem Profil `g1-576x136` nicht vor).

## Nicht im Umfang
Opus, Assets über `/assets/{name}`, eigene Glyphs, Vier-Farben-Stile (die Brille hat zwei Farben: Stil `s & 1`), Änderungen am Server.
