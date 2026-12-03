# Spike am Gerät

> **Status:** Vorlage, **noch nicht durchgeführt**. Der Bau-Agent hatte keine Brille, keinen Controller und kein Handy. Die App enthält alles, was für den Spike nötig ist (Status, Controller-Test, Übertragungsdauer, Text-Modus). Wer das Gerät hat, füllt die Felder aus und hakt ab.

Vorbereitung: APK installieren und einrichten wie in [bauanleitung.md](bauanleitung.md). Logs mitschneiden:

```sh
adb logcat -s G1Link G1Glasses Communicator G1Service
```

## 1. BLE G1
- [ ] Beide Bügel verbinden sich (Status „Brille: links verbunden, rechts verbunden“).
- [ ] MTU laut Log (`MTU …`): ____ (angefordert 251)
- [ ] Heartbeat alle 8 s ohne Abbruch über 10 min: ja / nein
- [ ] Offizielle Even-App gleichzeitig verbunden: Verhalten ____
- [ ] Neuverbindung nach Ausschalten/Einschalten der Brille: ____ s

## 2. Bild
- [ ] Dauer einer Übertragung 576×136 (Status „letzte Übertragung“): ____ ms (Ziel ≤ 2000 ms ab Eingang)
- [ ] Polarität: Schrift leuchtet, Grund dunkel? ja / nein (sonst `inkIsLit` umschalten, offene-fragen.md)
- [ ] Parallel links/rechts ohne Fehler? ja / nein (sonst ADR-004 umstellen)
- [ ] Bild bleibt stehen über ____ min / verschwindet nach ____
- [ ] Ruhemodus: Brille wird dunkel? ja / nein
- [ ] CRC-Antwort laut Log: ____

## 3. Text-Rückfall
- [ ] Einstellungen → Anzeige „Text“: Karte erscheint mit höchstens 5 Zeilen, lesbar.
- [ ] Umlaute korrekt? ja / nein

## 4. Audio
- [ ] Paketgröße laut Log (`0xF1`, Bytes je Paket): ____ (erwartet 202: Befehl, seq, 200 Byte LC3)
- [ ] Probeaufnahme: Datei vor dem Upload mit `adb pull` aus `/data/data/de.pocketconcierge.g1/files/recordings/` holen (nur Debug-Build, `run-as`) und als WAV abspielen:
  `sox -t raw -r 16000 -e signed -b 16 -c 1 g1-….pcm probe.wav`
- [ ] Verständlich? ja / nein · Transkription des Servers: ____

## 5. Controller
- [ ] Xbox-Controller und G1 gleichzeitig verbunden: stabil? ja / nein
- [ ] Steuerkreuz kommt als (Controller-Test zeigt es): Tasten `KEYCODE_DPAD_*` / Achsen `HAT` / beides
- [ ] A halten ≥ 250 ms startet Sprechen zuverlässig (10 Versuche): __/10
- [ ] Mit gesperrtem Bildschirm: Ereignisse kommen an? ja / nein

## 6. Server
- [ ] `/health` grün, `stt` = ____
- [ ] `/events` liefert neue Karten live (Zeit bis Vorschau): ____ s
- [ ] `/rec`: Aufnahme kommt an, Datei wird danach gelöscht.

## 7. Kopf heben/senken und Tile-Karten (Spec 002)

Die Codes stehen **nicht** in der offiziellen Demo. Recherche (nur öffentliche Quellen, Fundstellen in [specs/002-tiles-kopf-controller/research.md](../specs/002-tiles-kopf-controller/research.md)):

| Quelle | Fundstelle | Aussage |
| --- | --- | --- |
| MentraOS, `mobile/modules/bluetooth-sdk/android/src/main/java/com/mentra/bluetoothsdk/sgcs/G1.kt` | `0xF5` + `0x02` „HEAD UP MOVEMENT DETECTED“, `0x03` „HEAD DOWN“, nur vom rechten Bügel ausgewertet | bestätigt |
| new299/G1BLEManager, `Sources/G1BLEManager/G1BLEManager.swift` | `case 245: //0xF5` → `case 2: headUp()`, `case 3: headDown()` | bestätigt |
| mafik/keyer, `src/g1.cpp` | `case 0x02: OnHeadUp`, `case 0x03: OnHeadStraight` | bestätigt |
| AGiXT/mobile, „Even Realities G1 BLE Protocol.txt“ | `F5 02 Head Up`, `F5 03 Head Down`; Winkel `0x0B <0–60> 0x01` an rechts | bestätigt |
| EvenDemoApp (README), emingenc/even_glasses | keine Kopf-Codes; even_glasses: `HEADUP_ANGLE = 0x0B`, 0–60 | – |

Am Gerät prüfen (Checkliste auch in [abnahme/rundlauf-2.md](abnahme/rundlauf-2.md)):
- [ ] Kopf heben meldet `F5 02` (Log `G1Link`), von welchem Bügel: ____
- [ ] Kopf senken meldet `F5 03`: ja / nein
- [ ] Winkel setzen (`0x0B`, z. B. 30°) wird mit `0B C9` quittiert: ja / nein
- [ ] Beim Kopfheben erscheint zuerst das Dashboard der Brille: ja / nein, Dauer ____ ms bis unser Bild steht
- [ ] Tile-Karte 576×136: oberer und unterer Rand (je 4 px) sichtbar? Text vollständig lesbar? ____
- [ ] Dauer einer Tile-Übertragung (Status „letzte Übertragung“): ____ ms

## Entscheidungen nach dem Spike
| Punkt | Ergebnis | Folge |
| --- | --- | --- |
| Polarität | | |
| parallel/nacheinander | | |
| Übertragungsdauer | | |
