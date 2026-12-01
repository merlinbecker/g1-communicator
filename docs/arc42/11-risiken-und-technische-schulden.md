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

Annahmen dürfen erst nach [Spike](../spike.md) und [Rundlauf](../abnahme/rundlauf-1.md) als bestätigt gelten.
