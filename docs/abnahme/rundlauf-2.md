# Rundlauf 2: Tile-Karten, Kopfbewegung, USB-Gamepad (Spec 002)

**Datum:** ____ · **App-Version:** ____ · **Android:** ____ · **Brillen-Firmware:** ____ · **Server-Stand:** ____ (mit Profil `g1-576x136`? ja / nein)

> Noch nicht durchgeführt. Nur Unit-Tests und CI sind grün; nichts hier gilt als geprüft, bevor es abgehakt ist. Belege ohne Adressen, Schlüssel, Codes oder persönliche Kartentexte.

## 1. Kopplung mit Gerätecode
- [ ] Einstellungen → Server-Adresse eingetragen → **Mit Gerätecode koppeln**: Code erscheint groß, mit Restzeit.
- [ ] Code auf `/karten/` (Gerät anmelden → Gerät zeigt einen Code) bestätigt: App meldet binnen 10 s „Gekoppelt“.
- [ ] Auf `/karten/` steht das Gerät mit Art ____ und Profil ____, Spalte „Format“ = `tiles-1`.
- [ ] `adb logcat | grep -i pkd_` bleibt leer (Schlüssel nie im Log).
- [ ] Code verfallen lassen (10 min): „Code abgelaufen“, erneutes Koppeln geht.
Beleg: ____

## 2. Tile-Karten auf Brille und Handy
- [ ] Startseite zeigt „Tile-Karten (tiles-1)“ und die Vorschau 576×136.
- [ ] Die Tageskarte auf der Brille gleicht der Vorschau auf `/karten/` (Profil Brille), Text lesbar, Rand oben/unten dunkel.
- [ ] **Polarität:** Schrift leuchtet, Grund dunkel; invertierte Zeilen (Kopf, Fokus) leuchten als Fläche mit dunkler Schrift.
- [ ] ↑↓ (Controller) bzw. Tipp links/rechts (TouchBar) wandern über die To-dos, Fokus invertiert.
- [ ] A auf einem To-do: sofort „vorgemerkt“-Kästchen, kurz darauf die bestätigte Karte. Noch einmal A: wieder offen.
- [ ] Testkarte von `/karten/` an das Gerät: erscheint als Fenster über der Tageskarte; A sendet die Auswahl, B bzw. Doppeltipp schließt; geschlossenes Fenster kommt nicht wieder.
- [ ] Karte höher als 8 Zeilen: Status „S1/2“, ←→ blättert seitenweise, feste Zeilen bleiben stehen.
- [ ] Textmodus (Einstellungen → Text): sichtbare Zeilen erscheinen als Text, fokussierte Zeile mit „>“.
- [ ] Netz 30 s aus, dabei eine Karte schicken lassen: danach ist sie da (Cursor), gelöschte Karten verschwinden (Bestand).
- [ ] Übertragungsdauer laut App: ____ ms
Beleg: ____

## 3. Kopf heben und senken
- [ ] Kopf senken: Anzeige geht aus (Log `F5 03`), keine weiteren Übertragungen.
- [ ] Kopf heben: Tageskarte erscheint (Log `F5 02`). Dashboard der Brille dazwischen? ja / nein
- [ ] Neue Karte bei gesenktem Kopf: erscheint erst beim Heben.
- [ ] Während einer Aufnahme bleibt die Anzeige an, auch mit gesenktem Kopf.
- [ ] Schalter „Kopfbewegung“ aus: Anzeige bleibt immer an.
- [ ] Winkel 30° setzen: „an die Brille gesendet“; Kopfheben löst bei etwa 30° aus.
Beleg: ____

## 4. USB-Gamepad
- [ ] Gamepad per USB-OTG angesteckt: „Controller testen“ zeigt Tasten mit Drücken und Loslassen.
- [ ] Belegung „USB-Gamepad“: A halten → „● Aufnahme“ sofort, loslassen → „gesendet“, Antwortkarte erscheint.
- [ ] X wirkt wie „A kurz“ (abhaken bzw. auswählen), B schließt, Steuerkreuz bewegt den Fokus.
- [ ] „Sprechtaste anlernen“ → andere Taste drücken: diese Taste spricht jetzt, A nicht mehr.
- [ ] Gamepad während der Aufnahme abziehen: Aufnahme endet und wird hochgeladen bzw. als zu kurz verworfen.
- [ ] Xbox-Controller (Bluetooth) mit Belegung „Standard“: A kurz/halten wie bisher.
Beleg: ____

## Ergebnis
- [ ] Rundlauf 2 abgenommen. Kürzel: ____
