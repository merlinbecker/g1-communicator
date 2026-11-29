# 3. Kontextabgrenzung

```
   Xbox-Controller ──BT HID──┐
                             ▼
  G1 links ◀──BLE (NUS)──▶ [ G1 Communicator (Android) ] ──HTTPS im Tailnet──▶ Pocket Concierge
  G1 rechts ◀──BLE (NUS)──▶        ▲                                           (Geräte-API)
                                   │
                              Nutzer (Touch)
```

| Partner | Schnittstelle | Inhalt |
| --- | --- | --- |
| G1 links/rechts | BLE, Nordic-UART-Dienst `6E400001…`, MTU 251 | Bilder (`0x15/0x20/0x16`), Text `0x4E`, Heartbeat `0x25`, Ereignisse `0xF5`, Audio `0xF1` (rechts), Mikrofon `0x0E` |
| Xbox-Controller | Android-Eingabe (KeyEvent, MotionEvent HAT) | Steuerkreuz, A, B |
| Pocket Concierge | HTTPS, `X-Token` | `/health`, `/inbox`, `/events` (SSE), `/interaction`, `/task-text`, `/rec/{id}/chunk/{n}`, `/rec/{id}`, `/rec/{id}/done` |
| Tailscale-App | VPN auf dem Handy | macht den Server erreichbar; nicht Teil der App |
| Offizielle Even-App | — | muss getrennt sein (nur eine Verbindung je Bügel, im Spike zu prüfen) |
