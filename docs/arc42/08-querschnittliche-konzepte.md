# 8. Querschnittliche Konzepte

## 1-Bit-Grafik
`Bitmap1` speichert `true` = Tinte. Profil 400×240: Tinte schwarz auf weiß (wie Web/Playdate). Brille: Tinte leuchtet, Grund ist dunkel/durchsichtig. In der BMP-Datei: Palette 0 = weiß, 1 = schwarz, leuchtend = Index 0 (Annahme aus den Demo-Bildern, Spike).

### Polarität im Format tiles-1 (Spec 002)
Die Tilemap `pocket` ist schwarz auf weiß gezeichnet (Variante `mono`: Stil 0 = Tinte Schwarz auf Papier Weiß). Auf der Brille gilt: **Tinte leuchtet**, Papier ist dunkel bzw. durchsichtig. `TileComposer` setzt deshalb `true` = gesetztes Pixel der Zelle, Bit 12 (invertiert) tauscht: Zelle 0 mit Bit 12 leuchtet voll, Zelle 0 ohne Bit 12 ist dunkel. Der Rand (4 px oben und unten, Versatz (0, 4)) ist Papier, also dunkel. `G1Bmp` schreibt leuchtend als Palettenindex 0 wie die Demo-Bilder; der Golden-Test `tiles_basis_g1.bmp` prüft die ganze Kette byte-genau.

## Schrift und Tiles
Tileset `std` (16×16) und `pocket-8x16`/`-bold` (8×16) als Assets aus `vendor/`; eigener PNG-Dekoder liefert Masken, damit der Renderer ohne Android läuft. Für `tiles-1` die Tilemap `pocket` (8×16-Zellen, `pocket.json`), geholt mit `tools/assets/sync-tilemap.sh`; kein Download zur Laufzeit. Kein Code schreibt Zell-IDs fest, Text entsteht über `chars` und `fonts` aus `pocket.json`.

## Zwei Kartenformate
Der Server entscheidet über den Antwortkopf `X-PDC-Format`: mit `tiles-1` zeichnet die App nur die gelieferten Raster (`tiles`), ohne ihn die Karten-JSON mit dem eigenen Renderer (`render`, Spec 001). Jedes Format hat einen eigenen Cursor und eigene gespeicherte Karten; ein Wechsel verbindet sofort neu (ADR-010).

## Fehlerbehandlung
- Karten: jeder Parserfehler wird zur Fehlerkarte (`kind=error`).
- Netz: `ApiException(status)` mit deutscher Meldung; Netzfehler → Backoff.
- BLE: Schreib-Timeouts → Neuverbindung mit Backoff; fehlgeschlagene Übertragung → nächster Versuch bei nächster Änderung.

## Sicherheit
Nur `https://` (auch per Network-Security-Config). Gerätekopplung ohne Schlüssel nur über die Kopplungs-Endpunkte; der abgeholte Geräteschlüssel `pkd_…` wird wie das Token behandelt. Token: AES-GCM mit Schlüssel im Android Keystore, Chiffrat in DataStore; keine Sicherung (allowBackup=false). Token wird nie geloggt oder angezeigt. Logs enthalten keine Kartentexte.

## Nebenläufigkeit
Ein Single-Thread-Dispatcher für die Kartensitzung; Netz auf IO; BLE-Callbacks über Kanäle. Anzeige-Schleife konfliert Zustände.

## Persistenz
DataStore: Server-Adresse, Token-Chiffrat, Cursor und letzte 30 Karten je Format (Roh-JSON), zuletzt gesehenes Format, Brillenpaar, Anzeige-Modus, Tastenbelegung (inkl. Sprechtaste), Kopfsteuerung, Winkel. Dateien: `files/recordings/*.pcm|*.ready`.

## Tests
JVM-Unit-Tests für alle Android-freien Teile, Goldens als PBM (`src/test/resources/golden`; für Tiles unabhängig in Python erzeugt von `tools/assets/tile_goldens.py`), LC3 über einen Host-Build der JNI-Bibliothek (Gradle-Task `hostLc3`). Gerätechecks: `docs/abnahme/`.
