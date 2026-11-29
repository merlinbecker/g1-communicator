# 11. Risiken und technische Schulden

| Risiko | Auswirkung | Maßnahme |
| --- | --- | --- |
| BMP-Polarität falsch angenommen | Bild invertiert | Schalter `inkIsLit` in `G1Bmp.encode`; Spike Punkt 2 |
| Parallele Übertragung stört die Brille | Bild fehlt einseitig | ADR-004 umstellbar |
| Gamepad nur im Vordergrund | Controller wirkungslos bei gesperrtem Handy | Bildschirm an, über Sperrbildschirm; TouchBar als Rückfall |
| Offizielle Even-App hält die Verbindung | Verbindung scheitert | Hinweis in UI und Bauanleitung |
| Akku-Optimierung beendet den Dienst | Karten kommen verspätet | Bauanleitung: Ausnahme setzen |
| Renderer weicht von render.js ab | Unterschiede zur Web-UI | Goldens sind Regressions-Goldens; Abgleich offen |
| Akku der Brille nicht auslesbar | keine Anzeige | offene Frage |
| Debug-Signatur | Updates über andere Builds scheitern | Bauanleitung; Release-Signatur später |
