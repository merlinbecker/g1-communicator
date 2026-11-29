# 7. Verteilungssicht

| Knoten | Was läuft dort |
| --- | --- |
| Android-Handy (≥ Android 10) | APK `de.pocketconcierge.g1`, Tailscale-App |
| Even Realities G1 | Firmware (zwei BLE-Geräte, links/rechts) |
| Xbox Wireless Controller | per Bluetooth mit Android gekoppelt |
| Server (Pocket Concierge) | Geräte-API hinter `tailscale serve`, nur im Tailnet |
| GitHub Actions | Workflow „Android build“: Debug-APK als Artefakt, Release bei Tag `v*` |

Das APK ist mit dem Debug-Schlüssel des CI-Laufs signiert. Wechselt der Schlüssel (anderer Rechner/Lauf mit neuem Debug-Keystore), muss die App vor dem Update deinstalliert werden (siehe Bauanleitung).
