# 3. Kontextabgrenzung

```plantuml
@startuml
!include C4_Context.puml
!include stil.puml
!pragma layout smetana
LAYOUT_TOP_DOWN()
Person(user, "Nutzer", "Bedient per Touch, Controller, TouchBar oder Kopfbewegung")
System(app, "G1 Communicator", "Zeigt Karten und überträgt Eingaben und Sprache")
System_Ext(glasses, "Even Realities G1", "Anzeige und Mikrofon, zwei Bügel")
System_Ext(server, "Pocket Concierge", "Rendert Karten als Tile-Raster je Gerät")
System_Ext(pad, "USB-Gamepad", "Sprechtaste am Handy (USB-OTG)")
Rel_D(user, app, "Wählt Aktionen und spricht")
Rel_D(user, pad, "Hält A zum Sprechen")
Rel_D(pad, app, "Tasten", "HID")
Rel_D(app, glasses, "Bild aus Tiles, Audio, Kopf heben/senken", "BLE")
Rel_D(app, server, "Tile-Raster, Eingaben, Aufnahmen", "HTTPS im Tailnet")
@enduml
```

| Partner | Schnittstelle | Inhalt |
| --- | --- | --- |
| G1 links/rechts | BLE, Nordic-UART-Dienst `6E400001…`, MTU 251 | Bilder (`0x15/0x20/0x16`), Text `0x4E`, Heartbeat `0x25`, Ereignisse `0xF5` (Tipp, Kopf heben `02`/senken `03`), Winkel `0x0B`, Audio `0xF1` (rechts), Mikrofon `0x0E` |
| Xbox-Controller | Android-Eingabe (KeyEvent, MotionEvent HAT) | Steuerkreuz, A, B |
| USB-Gamepad | Android-Eingabe über USB-OTG (KeyEvent) | Sprechtaste A (anlernbar), X = aktivieren, B, Steuerkreuz |
| Pocket Concierge | HTTPS, `X-Token` (Geräteschlüssel `pkd_…`), `X-PDC-Format: tiles-1` | `/health`, `/inbox`, `/events` (SSE: `card`, `bestand`, `entfernt`), `/interaction`, `/task-text`, `/rec/…`, Kopplung `/geraet/v1/kopplung` und `/abholen` |
| Tailscale-App | VPN auf dem Handy | macht den Server erreichbar; nicht Teil der App |
| Offizielle Even-App | — | muss getrennt sein (nur eine Verbindung je Bügel, im Spike zu prüfen) |
