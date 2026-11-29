# Kontext 4: Grafik, Tilemap, Schrift und Brillenprofil

## Grundsatz

Alle Geräte des Pocket Concierge zeichnen Karten aus **denselben Bitmap-Dateien**: einem Tileset mit 16×16-Icons und einer 8×16-Bitmap-Schrift. Alles ist 1 Bit, also schwarz oder weiß, ohne Graustufen und ohne Kantenglättung. Dadurch sieht eine Karte auf Web, Playdate und Brille gleich aus, nur die Fläche unterscheidet sich.

Die Dateien liegen als Kopie in [`vendor/pocket-concierge-assets/`](../../vendor/pocket-concierge-assets/). Original: `assets/` im Server-Repo. Die dortige [README](../../vendor/pocket-concierge-assets/README.md) erklärt das Format ausführlich.

| Datei | Inhalt | Zelle |
| --- | --- | --- |
| `tilemap/std-table-16-16.png` | Tileset `std` | 16×16, 8 pro Zeile |
| `tilemap/std.json` | Name und Bedeutung jeder Zelle | – |
| `fonts/pocket-8x16-table-8-16.png` + `pocket-8x16.fnt` | Schrift normal | 8×16, 16 pro Zeile |
| `fonts/pocket-8x16-bold-table-8-16.png` + `pocket-8x16-bold.fnt` | Schrift fett | 8×16 |
| `fonts/LICENSE-OFL.txt`, `fonts/README.md` | Lizenz und Herkunft (aus Terminus abgeleitet, SIL OFL 1.1) | – |

## Lesen der Dateien

- **Zellen zählen ab 1**, von links nach rechts, dann die nächste Zeile (wie `imagetable:getImage(n)` beim Playdate). Die Zellgröße steht im Dateinamen `-table-<b>-<h>.png`.
- **Pixel:** Schwarz (`#000000`) heißt gesetzt. Weiß oder durchsichtig heißt leer. Die PNG kann 1 Bit, Graustufen, RGB oder RGBA sein. Lies sie robust und schwelle bei Alpha < 128 oder Helligkeit ≥ 128 auf „leer“.
- **`.fnt`** (Playdate-Format, Text): je Zeile `Zeichen<Tab>Breite`, in Zellenreihenfolge. `space` steht für das Leerzeichen, `U+XXXX` für ein Zeichen per Codepunkt. Eine Zeile `tracking=N` gibt den Zusatzabstand an. Unbekannte Zeichen werden zu `U+FFFD` bzw. `?`. Umlaute sind enthalten. Für Zeichen mit Akzent nimmt der Referenz-Renderer, wenn sie fehlen, den Grundbuchstaben (Unicode NFD, erstes Zeichen).
- **Tileset `std`:** Zellen 1–8 sind die Icons der DSL (Info, Häkchen, Fehler, Uhr, Datei, Git, Globus, Frage). Dazu kommen 9 Rahmen, 10 Kästchen offen, 11 Kästchen erledigt, 12 Kästchen vorgemerkt und 13 Haken. `kind` im Kopf: `status` → 4, `result` → 2, `question` → 8, `error` → 3.

## Referenz-Renderer

`server/web/render.js` im Server-Repo (etwa 420 Zeilen JavaScript) ist die Referenz. Konstanten für das Profil 400×240:

```text
W=400 H=240 HEADER=24 FOOTER=20 PAD=8 LINE=18 (16 Glyphe + 2)
Fußzeile rechts: "A Aktionen" bzw. bei offenem Overlay "↑↓ wählen · A ok · B zurück"
Overlay: X=24 W=352 Zeilenhöhe 22, oben 24, Abstand 6, Rand und Schatten, fokussierte Zeile invertiert
Glyphe in der Zeile: y+1. Durchstreichen y+9. Unterstreichen y+14
```

Bau den Renderer in Kotlin **profilgesteuert** nach, mit denselben Regeln für Elemente, Kürzung, Fett und Kursiv, Fokus, Overlay und „vorgemerkt“. Prüfe ihn mit Golden-Tests: Gleiche Karte im Profil 400×240 gibt dasselbe Bitmap wie die Web-UI. Erzeuge Referenzbilder, z. B. per Headless-Browser aus `render.js`, oder lass sie beim Eigentümer erzeugen und lege sie unter `app/src/test/resources/golden/` ab.

## Profil `g1-576x136` (Brille)

Die G1 nimmt Bilder als **1-Bit-BMP mit 576×136 Pixeln** an (siehe [05-g1-protokoll.md](05-g1-protokoll.md)). Das ergibt bei 16er-Tiles 36×8 Tiles (576×128) plus 8 px Rest. Vorschlag für das Layout, im Spike an der echten Brille prüfen und anpassen:

```text
y   0–17   Kopf: Icon (16×16) + Titel fett, rechts ggf. Seitenzahl "2/3" bzw. "● Aufnahme"
y  18      Trennlinie (1 px)
y  21–110  Inhalt: 5 Zeilen à 18 px (je 16 px Glyphe + 2), links 8 px Rand
y 111–119  Luft
y 120–135  Fußzeile: links Status (z. B. "gesendet"), rechts "A Aktionen"
Breite: Text bis 576 − 2×8 = 560 px, also bis 70 Zeichen à 8 px
```

- **Weniger Höhe als 400×240:** Was im Profil 400×240 nicht auf 5 Zeilen passt, wird **seitenweise geblättert** (←→ bzw. TouchBar) mit Seitenzahl im Kopf. Nie kleiner skalieren.
- **Mehr Breite:** `kv` und Listen nutzen die Breite. Die Kürzungsgrenzen der DSL (40 Zeichen je Listeneintrag) gelten trotzdem, weil der Server sie durchsetzt.
- **Aktionen-Overlay:** über dem Inhalt, höchstens 4 Zeilen à 22 px (wie die DSL, ≤ 4 `choices` plus ggf. die Checklisten-Aktion: Dann 5 Zeilen, etwa mit 18 px Zeilenhöhe). Fokussierte Zeile invertiert.
- **Sichtbarer Bereich:** Die Demo nennt für Text eine nutzbare Breite von 488 px. Prüfe im Spike, ob ein 576-px-BMP vollständig sichtbar ist oder ob links bzw. rechts Ränder freizuhalten sind. Lege das Ergebnis als Profil-Konstante fest.
- **Polarität:** Auf der Brille leuchten gesetzte Pixel (grün). Prüfe, welche Bit-Polarität das BMP braucht, damit Text hell auf dunklem Grund erscheint. Ein „schwarzer“ Hintergrund ist auf der Brille durchsichtig. Die Karte soll Inhalt hell zeigen, Rahmen nur wo nötig. Lege fest, ob das Profil invertiert zeichnet.

## BMP erzeugen

- Format wie die Beispielbilder `image_1.bmp`/`image_2.bmp` der Demo (`assets/images/` im Demo-Repo): 1 Bit pro Pixel, 576×136, BMP-Header mit Palette. Zeilen bottom-up, jede Zeile auf 4 Byte aufgefüllt (576 / 8 = 72 Byte, schon durch 4 teilbar).
- Unit-Test: Ein selbst erzeugtes BMP ist byte-gleich mit dem Aufbau der Demo-Beispielbilder (Header-Felder, Größe, Palette). Lies dafür eines der Demo-Bilder ein und vergleiche die Header.
