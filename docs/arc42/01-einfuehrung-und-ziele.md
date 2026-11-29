# 1. Einführung und Ziele

Der G1 Communicator ist eine Android-App, die den Pocket Concierge (KI-Assistent auf eigenem Server) auf die Datenbrille **Even Realities G1** bringt. Karten des Servers erscheinen als 1-Bit-Bild in der Brille; bedient wird mit Xbox-Controller, TouchBar der Brille oder dem Handy; Sprache wird über das Brillenmikrofon aufgenommen und an den Server geschickt.

## Wesentliche Aufgaben
| Nr. | Aufgabe | Prio |
| --- | --- | --- |
| F1 | Server verbinden (health, inbox, SSE, Cursor, 30 Karten offline) | P1 |
| F2 | Karten zeichnen (Profile 400×240 und 576×136) | P1 |
| F3 | Brille verbinden, BMP übertragen, Text-Rückfall | P1 |
| F4 | Bedienung Controller, TouchBar, Handy | P1 |
| F5 | Sprechen: LC3 → PCM, Upload in Stücken | P1 |
| F6 | Text senden, Ruhemodus, Statusbenachrichtigung | P2 |

## Qualitätsziele
1. **Nichts geht verloren** (Cursor, Aufnahmen bis zur Quittung, idempotente Interaktionen).
2. **Schnell**: Karte ≤ 2 s auf der Brille, Tastendruck → Reaktion ≤ 200 ms.
3. **Sicher**: nur HTTPS, Token verschlüsselt, nie geloggt.
4. **Robust**: kaputte Karten werden zur Textkarte.
5. **Prüfbar**: Logik ohne Gerät testbar.

## Stakeholder
| Rolle | Erwartung |
| --- | --- |
| Eigentümer/Nutzer | trägt die Brille, will einen verlässlichen Rundlauf |
| Bau-Agent / später „arborist“ | klare Struktur, Tests, aktuelle Doku |
| Server (Pocket Concierge) | App hält sich an die Geräte-API |
