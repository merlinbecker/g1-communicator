# 8. Querschnittliche Konzepte

## 1-Bit-Grafik
`Bitmap1` speichert `true` = Tinte. Profil 400×240: Tinte schwarz auf weiß (wie Web/Playdate). Brille: Tinte leuchtet, Grund ist dunkel/durchsichtig. In der BMP-Datei: Palette 0 = weiß, 1 = schwarz, leuchtend = Index 0 (Annahme aus den Demo-Bildern, Spike).

## Schrift und Tiles
Tileset `std` (16×16) und `pocket-8x16`/`-bold` (8×16) als Assets aus `vendor/`; eigener PNG-Dekoder liefert Masken, damit der Renderer ohne Android läuft.

## Fehlerbehandlung
- Karten: jeder Parserfehler wird zur Fehlerkarte (`kind=error`).
- Netz: `ApiException(status)` mit deutscher Meldung; Netzfehler → Backoff.
- BLE: Schreib-Timeouts → Neuverbindung mit Backoff; fehlgeschlagene Übertragung → nächster Versuch bei nächster Änderung.

## Sicherheit
Nur `https://` (auch per Network-Security-Config). Token: AES-GCM mit Schlüssel im Android Keystore, Chiffrat in DataStore; keine Sicherung (allowBackup=false). Token wird nie geloggt oder angezeigt. Logs enthalten keine Kartentexte.

## Nebenläufigkeit
Ein Single-Thread-Dispatcher für die Kartensitzung; Netz auf IO; BLE-Callbacks über Kanäle. Anzeige-Schleife konfliert Zustände.

## Persistenz
DataStore: Server-Adresse, Token-Chiffrat, Cursor, letzte 30 Karten (Roh-JSON), Brillenpaar, Anzeige-Modus, Tastenbelegung. Dateien: `files/recordings/*.pcm|*.ready`.

## Tests
JVM-Unit-Tests für alle Android-freien Teile, Goldens als PBM (`src/test/resources/golden`), LC3 über einen Host-Build der JNI-Bibliothek (Gradle-Task `hostLc3`). Gerätechecks: `docs/abnahme/`.
