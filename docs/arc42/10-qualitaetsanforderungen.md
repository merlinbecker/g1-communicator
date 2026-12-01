# 10. Qualitätsanforderungen

**Leitfrage:** Welche Qualitätsanforderungen gelten konkret, und wie werden sie in Szenarien geprüft?

| Nr. | Szenario | Erwartung | Prüfung |
| --- | --- | --- | --- |
| Q1 | WLAN 30 s aus, Server schickt 3 Karten | nach Rückkehr alle 3 Karten da | Unit-Tests und Rundlauf R7 |
| Q2 | Aufnahme während Funkloch | wird später hochgeladen | Unit-Tests Uploader und Rundlauf R7 |
| Q3 | unbekanntes Element / kaputtes JSON | Element überspringen / Fehlerkarte | Parser- und Renderer-Tests |
| Q4 | neue Karte trifft ein | ≤ 2 s auf der Brille | Messung im Spike, noch offen |
| Q5 | ↓ am Controller | Fokus wechselt ≤ 200 ms | Gerätetest, noch offen |
| Q6 | gleiche Karte erneut | keine BLE-Übertragung | Hashvergleich, Gerätetest offen |
| Q7 | Token im Log | nie | keine Protokollierung von Anfragen oder Token |
| Q8 | A während des Mikrofonstarts loslassen | Stopp merken, Aufnahme verwerfen, kein Upload | RecordingGate-Tests |
| Q9 | neuer Server mit niedrigerer seq | alter Cursor und alte Vormerkungen gelöscht | Deck-/Session-Tests |
| Q10 | SSE-Karten schneller als Speicherung | alle Karten geordnet erhalten | Burst-Test mit langsamem Empfänger |
