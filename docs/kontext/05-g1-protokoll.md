# Kontext 5: BLE-Protokoll der Even Realities G1

Zusammenfassung aus der offiziellen Demo [`even-realities/EvenDemoApp`](https://github.com/even-realities/EvenDemoApp), BSD-2-Clause. Grundlage sind das README (Kopie: [even-demo-readme.md](even-demo-readme.md)) und der Quellcode (`BleManager.kt`, `lib/ble_manager.dart`, `lib/services/proto.dart`), Stand 2026-11-29. Was hier steht, ist **zu prüfen**, nicht garantiert. Bestätige es im Spike am Gerät.

## Die Brille

- Monochromes grünes Display in beiden Gläsern, Bild 576×136 bei Bildübertragung.
- **Zwei Bügel = zwei getrennte BLE-Geräte**, links (`L`) und rechts (`R`). Das Mikrofon sitzt rechts.
- TouchBar an beiden Bügeln (Tippen, Doppeltippen, Dreifachtippen, langes Drücken links).
- Die Brille verbindet sich sonst mit der offiziellen „Even“-App. Vermutlich darf nur eine App gleichzeitig verbunden sein. Im Spike klären, wie man sauber zwischen beiden wechselt.

## Verbindung

| Punkt | Wert aus der Demo |
| --- | --- |
| Gerätename | `G1_<kanal>_L_<id>` bzw. `G1_<kanal>_R_<id>`, z. B. `G1_45_L_92333`. Ein Paar hat denselben `<kanal>` |
| Service (Nordic UART) | `6E400001-B5A3-F393-E0A9-E50E24DCCA9E` |
| Schreiben (Handy → Brille) | `6E400002-B5A3-F393-E0A9-E50E24DCCA9E` |
| Lesen/Notify (Brille → Handy) | `6E400003-B5A3-F393-E0A9-E50E24DCCA9E` |
| MTU | Die Demo fordert `251` an (`gatt.requestMtu(251)`) |
| Reihenfolge | Erst an **links** senden, nach erfolgreicher Antwort an **rechts**. Ausnahme: Befehle nur für eine Seite (Mikrofon rechts). Bild-Pakete dürfen laut README links und rechts gleichzeitig unabhängig gesendet werden |
| Heartbeat | Alle **8 s**: `[0x25, len & 0xff, (len >> 8) & 0xff, seq, 0x04, seq]` mit `len = 6` und laufendem `seq % 0xff`. Erst links (Timeout 1,5 s), dann rechts. Antwort beginnt mit `0x25` |

Android-Berechtigungen ab Android 12: `BLUETOOTH_SCAN` (mit `neverForLocation`, wenn möglich), `BLUETOOTH_CONNECT`. Darunter `ACCESS_FINE_LOCATION` für den Scan. Foreground Service mit Typ `connectedDevice`.

## Ereignisse von der Brille (`0xF5`)

| Bytes | Bedeutung |
| --- | --- |
| `F5 00` | Doppeltipp: Funktion schließen bzw. Anzeige weg |
| `F5 01` | Einzeltipp. Von welchem Bügel er kommt, erkennt man an der Verbindung (links bzw. rechts). In der Demo: links = Seite zurück, rechts = Seite vor |
| `F5 04` / `F5 05` | Dreifachtipp: Ruhemodus an bzw. aus |
| `F5 17` | Langes Drücken links: „Even AI“ starten. Hier: **Sprechen starten** |
| `F5 18` | Even-AI-Aufnahme beendet. Hier: **Sprechen beenden** |

Bei `F5 17` verlangt die Demo vom Handy, das Mikrofon einzuschalten (siehe unten). Prüfe, ob die Brille dabei eigene Anzeigen einblendet, die mit unseren kollidieren.

## Mikrofon

| Befehl | Bedeutung |
| --- | --- |
| `0E 01` (nur an **rechts**) | Mikrofon an. Antwort `0E C9 01` = Erfolg, `0E CA 01` = Fehler |
| `0E 00` | Mikrofon aus |
| `F1 <seq> <daten…>` (von rechts) | Audiodaten, `seq` 0–255 fortlaufend. Daten sind **LC3** |

Höchstens 30 s je Aufnahme. LC3-Parameter in der Demo (`android/app/src/main/cpp/liblc3.cpp`): Frame-Dauer 10 ms (`dtUs = 10000`), 16 kHz (`srHz = 16000`), 20 Byte pro kodiertem Frame, Ausgabe PCM 16 Bit mono. Details in [06-audio.md](06-audio.md).

## Bild senden (BMP)

1. BMP-Daten (1 Bit, 576×136, ganze Datei) in Pakete à **194 Byte** teilen.
2. Paket `i` senden als `[0x15, i & 0xff, <daten>]`. Das **erste** Paket bekommt zusätzlich die Speicheradresse: `[0x15, 0x00, 0x00, 0x1c, 0x00, 0x00, <daten>]`.
3. Danach Ende-Befehl `[0x20, 0x0d, 0x0e]` an beide Seiten und auf die Antwort warten.
4. Dann CRC-Befehl `0x16` mit **CRC32 (Variante CRC-32/XZ), big endian**, berechnet über **Adresse `00 1c 00 00` + Bilddaten**.
5. Die Demo hat dafür `lib/controllers/bmp_update_manager.dart`. Lies sie, bevor du eigene Zeitabstände und Wiederholungen festlegst.

## Text senden (Rückfall, `0x4E`)

`[0x4E, seq, total_package_num, current_package_num, newscreen, new_char_pos0, new_char_pos1, current_page_num, max_page_num, <utf-8-daten>]`

- `newscreen`: untere 4 Bit `0x01` = neuer Inhalt, obere 4 Bit `0x70` = „Text Show“, zusammen also `0x71`.
- Die Demo bricht Text auf 488 px Breite bei Schriftgröße 21 um, mit 5 Zeilen je Bildschirm, aufgeteilt in zwei Pakete (3 + 2 Zeilen).
- Genaues Format in [even-demo-readme.md](even-demo-readme.md), Abschnitt „Text Sending“, und in `lib/services/text_service.dart` bzw. `lib/services/proto.dart` der Demo.

## Zu klären im Spike

- Wie lange eine BMP-Übertragung dauert und ob man Teilbilder schicken kann.
- Wie man ein Bild wieder ausblendet bzw. zur Brillenübersicht zurückkehrt (vermutlich `F5 00`-ähnlicher Befehl vom Handy, in der Demo „Exit“ auf der Features-Seite).
- Ob `F5 01` links und rechts unterscheidbar ist (über die Verbindung) und wie schnell es kommt (Doppeltipp-Erkennung).
- Ob die Brille während der Bildanzeige TouchBar-Ereignisse sendet.
- Akkustand und Trageerkennung (in der Demo prüfen, ob es Befehle dafür gibt).
