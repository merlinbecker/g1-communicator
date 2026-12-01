# 3. Kontextabgrenzung

```plantuml
@startuml
!include C4_Context.puml
!include stil.puml
!pragma layout smetana
LAYOUT_TOP_DOWN()
Person(user, "Nutzer", "Bedient die App per Touch oder Controller")
System(app, "G1 Communicator", "Zeigt Karten und überträgt Eingaben und Sprache")
System_Ext(glasses, "Even Realities G1", "Anzeige und Mikrofon, zwei Bügel")
System_Ext(server, "Pocket Concierge", "Verarbeitet Anfragen im privaten Netz")
Rel_D(user, app, "Wählt Aktionen und spricht")
Rel_D(app, glasses, "Karten und Audio", "BLE")
Rel_D(app, server, "Karten, Eingaben und Aufnahmen", "HTTPS im Tailnet")
@enduml
```

| Partner | Schnittstelle | Inhalt |
| --- | --- | --- |
| G1 links/rechts | BLE, Nordic-UART-Dienst `6E400001…`, MTU 251 | Bilder (`0x15/0x20/0x16`), Text `0x4E`, Heartbeat `0x25`, Ereignisse `0xF5`, Audio `0xF1` (rechts), Mikrofon `0x0E` |
| Xbox-Controller | Android-Eingabe (KeyEvent, MotionEvent HAT) | Steuerkreuz, A, B |
| Pocket Concierge | HTTPS, `X-Token` | `/health`, `/inbox`, `/events` (SSE), `/interaction`, `/task-text`, `/rec/{id}/chunk/{n}`, `/rec/{id}`, `/rec/{id}/done` |
| Tailscale-App | VPN auf dem Handy | macht den Server erreichbar; nicht Teil der App |
| Offizielle Even-App | — | muss getrennt sein (nur eine Verbindung je Bügel, im Spike zu prüfen) |
