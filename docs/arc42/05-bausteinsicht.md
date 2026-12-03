# 5. Bausteinsicht

## Ebene 1
| Baustein | Aufgabe |
| --- | --- |
| `ui` (Compose) | Vorschau mit Tippen, Status, Tasten, Text, Ruhemodus, Einstellungen, Controller-Test, Lizenzen |
| `MainActivity` | empfängt Controller-Ereignisse → `InputMachine` (ADR-003) |
| `G1Service` | Foreground Service, hält den Prozess, Benachrichtigung |
| `Communicator` | Koordination: Server-Schleife, Anzeige-Schleife, Interaktionen, Aufnahme, Upload |
| `session.CardSession` | Bedienlogik: Fokus, Overlay, Seiten, vorgemerkt → `Interaction` (Karten-JSON, Spec 001) |
| `tiles` | Format `tiles-1` (Spec 002): `Tilemap` (pocket.json + PNG), `TileParser`, `TileComposer` (Lage, Seiten, Vormerkung, Status, Fokus → `Bitmap1` 576×136, Textmodus), `TileSession` (Basis/Fenster, Bestand, Aktionen, Schließen) |
| `card` | `CardParser` (nachsichtig), `CardDeck` (Einsortierregeln, 30 Karten) |
| `render` | `CardRenderer` (zwei Profile), `RichText`, `Canvas1`, `RenderAssets`/`PngMask`, `TextFallback` |
| `glasses` | `G1Protocol` (Bytes), `G1Bmp` (Datei), `G1Link` (ein Bügel, GATT), `G1Glasses` (Paar, Heartbeat, Senden) |
| `input` | `InputMachine` (A kurz/lang, Wiederholung, Sprechtaste `TALK`), `KeyMap` (Xbox, A/B getauscht, USB-Gamepad, angelernte Sprechtaste) |
| `audio` | `Lc3Stream` (seq/PLC), `Lc3Decoder` (JNI `libg1lc3`), `RecordingStore`, `RecordingUploader`, `PhoneMic` |
| `net.ApiClient` | REST und SSE gegen die Geräte-API, Formatweiche `tiles-1`, Kopplung mit Gerätecode |
| `data.Settings` | DataStore, `TokenCipher` (Keystore) |
| `cpp/` | liblc3 (unverändert) + `lc3_jni.c` |

## Abhängigkeiten
`ui`/`MainActivity`/`G1Service` → `Communicator` → (`session`, `tiles`, `render`, `glasses`, `audio`, `net`, `data`). `session` → `card`, `render`, `input` (nur Befehle). `tiles` → `render` (nur `Bitmap1`, `PngMask`), `input` (nur Befehle). Kein Baustein des Kerns hängt von Android ab, außer `G1Link`, `G1Glasses`, `PhoneMic`, `Settings`.
