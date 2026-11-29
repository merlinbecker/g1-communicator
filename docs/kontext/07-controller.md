# Kontext 7: Xbox Wireless Controller auf Android

## Gerät

Vom Auftraggeber genutzt: ein handelsüblicher **Xbox Wireless Controller** (Xbox One bzw. Series). Gebraucht werden nur das **Steuerkreuz** (D-Pad) und die Tasten **A** und **B**. Alles andere bleibt ohne Funktion. Später kann man es frei belegen.

- Koppeln: Am Controller die Pairing-Taste (oben) halten, bis das Xbox-Logo schnell blinkt. In den Android-Bluetooth-Einstellungen „Xbox Wireless Controller“ wählen.
- Neuere Controller verbinden sich per **Bluetooth LE**, ältere per Bluetooth Classic. Beides läuft unter Android als HID-Gamepad. Die App muss den Controller **nicht selbst** über BLE ansprechen. Android liefert ihn als Eingabegerät (`InputDevice`, Quelle `SOURCE_GAMEPAD` bzw. `SOURCE_JOYSTICK`).
- Wichtig im Spike: G1 (zwei BLE-Verbindungen) und Controller gleichzeitig verbunden, stabil und ohne Verzögerung.

## Eingaben lesen

Gamepad-Ereignisse kommen in der Activity bzw. der fokussierten View an (`dispatchKeyEvent`, `dispatchGenericMotionEvent`). Sie laufen **nicht** im Hintergrund-Service. Lösungsweg festlegen und begründen (ADR):

- **Variante A (empfohlen für den Start):** Die App läuft im Vordergrund, der Bildschirm darf aus sein, wenn die Activity per `setShowWhenLocked`/`FLAG_KEEP_SCREEN_ON` oder eine schlichte Vollbild-Ansicht aktiv bleibt. Im Spike prüfen, ob Gamepad-Ereignisse bei gesperrtem bzw. dunklem Bildschirm ankommen.
- **Variante B:** Ein `AccessibilityService` mit `FLAG_REQUEST_FILTER_KEY_EVENTS` empfängt Tasten auch im Hintergrund. Mehr Rechte, Nutzer muss es aktiv erlauben. Steuerkreuz als Achse kommt dort ggf. nicht an.
- Ergebnis in `docs/spike.md` und ADR.

## Zuordnung

| Controller | Android-Ereignis | Funktion |
| --- | --- | --- |
| Steuerkreuz ↑ | `KEYCODE_DPAD_UP` **oder** `MotionEvent` `AXIS_HAT_Y = -1` | Fokus hoch bzw. im Overlay Auswahl hoch |
| Steuerkreuz ↓ | `KEYCODE_DPAD_DOWN` oder `AXIS_HAT_Y = +1` | Fokus runter bzw. Auswahl runter |
| Steuerkreuz ← | `KEYCODE_DPAD_LEFT` oder `AXIS_HAT_X = -1` | Vorige Seite bzw. Karte (gesperrt bei offenem Overlay) |
| Steuerkreuz → | `KEYCODE_DPAD_RIGHT` oder `AXIS_HAT_X = +1` | Nächste Seite bzw. Karte |
| A kurz (< 250 ms) | `KEYCODE_BUTTON_A` | Aktionen öffnen bzw. im Overlay bestätigen |
| A halten (≥ 250 ms) | `KEYCODE_BUTTON_A` gedrückt, Loslassen = Ende | Sprechen: Aufnahme läuft, solange A gehalten wird |
| B | `KEYCODE_BUTTON_B` | Overlay schließen bzw. zurück |

- **Steuerkreuz als Achse:** Viele Controller melden das Steuerkreuz nicht als Taste, sondern als Hat-Achse. Beides unterstützen. Aus der Achse Druck und Loslassen ableiten (Wert springt von 0 auf ±1 und zurück). Doppelte Ereignisse vermeiden, wenn ein Gerät beides sendet.
- **Wiederholung:** Hält man ↑↓ gedrückt, nach 400 ms alle 120 ms wiederholen (wie eine Tastatur).
- **Kurz und lang bei A:** Bis 250 ms nach dem Drücken nichts tun. Kommt das Loslassen vorher, ist es „kurz“. Sonst Aufnahme starten und beim Loslassen beenden. Gleiche Schwelle wie beim Playdate (Karten-DSL 1.2).
- Die Zuordnung ist als Tabelle im Code und in den Einstellungen umstellbar (z. B. für einen anderen Controller), mit Standard wie oben.

## Tests

- Unit-Tests für die Zustandsmaschine Kurz/Lang, Wiederholung und Achse → Taste, ohne Android (reine Kotlin-Logik).
- Abnahme am Gerät: Checkliste in `docs/abnahme/` mit jeder Taste und jeder Funktion.
