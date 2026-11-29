# 10. Qualitätsszenarien

| Nr. | Szenario | Erwartung | Prüfung |
| --- | --- | --- | --- |
| Q1 | WLAN 30 s aus, Server schickt 3 Karten | nach Rückkehr alle 3 Karten da | Unit (Deck/Cursor) + Abnahme R7 |
| Q2 | Aufnahme während Funkloch | wird später hochgeladen | Unit (Uploader) + Abnahme R7 |
| Q3 | Karte mit unbekanntem Element | Element fehlt, Rest wird gezeichnet | Unit (Parser, Golden „long“) |
| Q4 | kaputtes JSON per SSE | Fehlerkarte | Unit (Parser) |
| Q5 | neue Karte trifft ein | ≤ 2 s auf der Brille | Abnahme (Messung im Spike) |
| Q6 | ↓ am Controller | Fokus wechselt ≤ 200 ms | Abnahme |
| Q7 | gleiche Karte erneut | keine BLE-Übertragung | Code (Hash), Abnahme Log |
| Q8 | Token im Log | nie | Code-Review, grep |
