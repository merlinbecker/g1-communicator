# 11. Risiken und technische Schulden

**Leitfrage:** Welche Risiken und technischen Schulden sind bekannt, und wie wird mit ihnen umgegangen?

| Risiko | Auswirkung | Maßnahme |
| --- | --- | --- |
| BMP-Polarität falsch angenommen | Bild invertiert | `inkIsLit` in `G1Bmp.encode`; Spike Punkt 2 |
| Parallele Übertragung stört die Brille | Bild fehlt einseitig | ADR-004 umstellbar |
| Gamepad nur im Vordergrund | Controller bei gesperrtem Handy wirkungslos | Bildschirm an, Anzeige über Sperrbildschirm; TouchBar als Rückfall |
| Offizielle Even-App hält die Verbindung | Verbindung scheitert | Hinweis in UI und Bauanleitung |
| Akku-Optimierung beendet den Dienst | Karten kommen verspätet | Bauanleitung: Ausnahme setzen |
| Renderer weicht von render.js ab | Unterschiede zur Web-UI | Goldens sind Regressions-Goldens; exakter Abgleich offen |
| Akku der Brille nicht auslesbar | keine Anzeige | offene Frage |
| Wechselnde Debug-Signatur | Updates anderer Builds scheitern | Bauanleitung; feste Release-Signatur später |
| Profil `g1-576x136` und Art `g1` fehlen im Server | Raster im falschen Profil (Playdate 50×15) | Server-Wunsch; Profil als eine Konstante (`TileProfile.G1`), Blättern fängt höhere Raster ab |
| Kopf-Codes `0xF5 0x02/0x03` nicht offiziell | Anzeige bleibt aus oder an | Startzustand „gehoben“, Schalter in den Einstellungen; Quellen in Spec 002 research.md, Gerätecheck |
| Eigenes Dashboard der Brille beim Kopfheben | Bild flackert oder wird überdeckt | Bild bei „gehoben“ neu senden; Gerätecheck |
| USB-Gamepad nicht von Bluetooth unterscheidbar | falsche Belegung | Belegung wählbar, Sprechtaste anlernbar |

Annahmen dürfen erst nach [Spike](../spike.md) und den Rundläufen [1](../abnahme/rundlauf-1.md) und [2](../abnahme/rundlauf-2.md) als bestätigt gelten.
