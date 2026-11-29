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

## Entscheidungen nach dem Spike
| Punkt | Ergebnis | Folge |
| --- | --- | --- |
| Polarität | | |
| parallel/nacheinander | | |
| Übertragungsdauer | | |
