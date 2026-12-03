# 6. Laufzeitsicht

## Start und Karten empfangen
1. `MainActivity` startet `Communicator` und `G1Service` (nach Berechtigungen).
2. Gespeicherte Karten und Cursor laden, Vorschau zeigen; gespeichertes Brillenpaar verbinden.
3. Server-Schleife: `GET /health` → `/inbox?since=c&limit=20` bis leer → `/events?since=c` (SSE). Jede Karte: `CardDeck.add`, Cursor + Karten speichern, auf neueste Karte springen.
4. Abbruch: Status „offline“, Backoff 1, 2, 4 … 60 s, dann ab 3.

Der SSE-Empfänger wartet bei vollem Puffer auf die Verarbeitung, statt Karten zu
verwerfen. Beim Serverwechsel wird die alte Verbindung beendet und ihr Ende
abgewartet; erst dann werden Karten, Cursor, Fokus und Vormerkungen zurückgesetzt.

## Format tiles-1: Kopplung, Empfang, Anzeige (Spec 002)

```plantuml
@startuml
!include C4_Sequence.puml
!include stil.puml
Person(user, "Nutzer")
System(app, "G1 Communicator")
System_Ext(server, "Pocket Concierge")
System_Ext(glasses, "G1")
Rel(app, server, "Kopplung starten", "POST /geraet/v1/kopplung")
Rel(app, user, "Zeigt Gerätecode")
Rel(user, server, "Bestätigt Code auf /karten/")
Rel(app, server, "Abholen bis Schlüssel", "alle 5 s")
Rel(app, server, "Hüllen holen", "/inbox und /events mit tiles-1")
Rel(app, glasses, "Tiles zusammengesetzt als BMP", "nur bei Änderung")
Rel(glasses, app, "Kopf gesenkt", "F5 03")
Rel(app, glasses, "Anzeige aus", "0x18")
Rel(glasses, app, "Kopf gehoben", "F5 02")
Rel(app, glasses, "Tageskarte neu", "BMP")
@enduml
```

Warum so: Der Server kennt das Layout aller Geräte und rendert die Karte einmal je Profil; die App bleibt ein dünnes Gerät und zeigt pixelgleich, was `/karten/` als Vorschau zeigt. Kopplung per Code, damit kein Schlüssel abgetippt oder über fremde Wege geteilt werden muss.

1. **Kopplung:** `POST /geraet/v1/kopplung {"art":"g1"}` → Code anzeigen → alle `intervall` s `…/abholen` → `pkd_…` verschlüsselt speichern, Serververbindung neu.
2. **Empfang:** `/inbox?since=c` mit `X-PDC-Format: tiles-1` bis leer, dann `/events?since=c&format=tiles-1`. Antwortkopf fehlt → Karten-JSON (Spec 001) mit eigenem Cursor. `card` → einsortieren (gleiche `id` ignorieren, gleicher `key`/`job`/neue Basis ersetzt), `bestand` → Rest verwerfen, `entfernt` → verwerfen.
3. **Anzeige:** Fenster über der Basis, sonst Basis. `TileComposer` setzt 72 × 8 Zellen ab (0, 4) zusammen, Status ins Feld `st`, Fokus invertiert; höhere Raster blättern (←→ seitenweise, ↑↓ mit dem Fokus).
4. **Aktion:** A auf einem Fokusziel → `POST /interaction {id, card, …a}` (bis 6 Versuche), Vormerkung `p` sofort; `choose` schließt das Fenster lokal. B bzw. `close` → Fenster weg, `{"action":"close"}` einmal. `410` → Karte verwerfen.
5. **Kopf:** `F5 03` → `0x18`, keine Übertragung mehr; `F5 02` → aktuelles Bild neu (auch ohne Änderung). Während einer Aufnahme bleibt die Anzeige an.

## Sprechen mit dem USB-Gamepad (Spec 002)
Belegung „USB-Gamepad“: A (bzw. die angelernte Sprechtaste) drücken → sofort `TalkStart` (wie langes Drücken links an der TouchBar), Loslassen → `TalkStop`, Upload wie unten. X übernimmt „A kurz“. Ereignisse kommen wie beim Xbox-Controller nur bei App im Vordergrund an (ADR-003).

## Karte auf die Brille
1. Jede Zustandsänderung stößt die Anzeige-Schleife an (konfliert: neuester Stand gewinnt).
2. Rendern 576×136 → Hash; gleich wie zuletzt → nichts senden.
3. BMP (9856 Byte) in 51 Pakete à 194 Byte (`0x15`, erstes mit Adresse `00 1c 00 00`), an beide Bügel parallel, 5 ms Abstand.
4. `0x20 0x0d 0x0e` (bis zu 10 Versuche, je 3 s), dann `0x16` + CRC32 über Adresse+Datei. Dauer und Erfolg in den Status.
5. Textmodus: `TextFallback` → `0x4E`-Pakete, erst links, dann rechts.

## Abhaken mit Controller
A kurz → Overlay offen → A → `CardSession.confirm`: Eintrag sofort „vorgemerkt“, `Interaction(id=g1-…)` in die Warteschlange → `POST /interaction` (bis 6 Versuche, gleiche id). Die bestätigte Karte kommt per SSE und ersetzt die alte (gleicher `key`).

## Sprechen
1. A ≥ 250 ms oder `0xF5 0x17` → `TalkStart`. Prüft `stt`; wählt Brille (verbunden) oder Handy.
   Der Lebenszyklus reserviert den Start vor dem ersten Warten auf eine BLE-Antwort.
   Weitere Starts werden abgewiesen. Ein Loslassen während des Starts wird gemerkt:
   Sobald der Start abgeschlossen ist, wird das Mikrofon ausgeschaltet und diese
   Aufnahme ohne Upload verworfen.
2. Brille: `0x0E 0x01` an rechts; `0xF1 seq data` → `Lc3Stream` → `Lc3Decoder` (PLC bei Lücken) → PCM-Datei. Anzeige „● Aufnahme n s“.
3. Loslassen / `0xF5 0x18` / 30 s → `0x0E 0x00`, 150 ms warten, Datei abschließen (< 0,5 s → verwerfen).
4. Upload: `GET /rec/{id}` (welche Stücke da) → fehlende `PUT …/chunk/n` (64000 Byte) → `POST …/done`; 409 → fehlende nachsenden. Erst nach Erfolg Datei löschen; bei Netzfehler später erneut.
