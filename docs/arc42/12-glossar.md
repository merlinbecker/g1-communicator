# 12. Glossar

**Leitfrage:** Welche Fachbegriffe muss man kennen, und was bedeuten sie hier?

| Begriff | Bedeutung |
| --- | --- |
| Karte | JSON-Dokument mit Titel, Elementen und möglichen Aktionen vom Server |
| seq / Cursor | laufende Karten-Nummer, ab der nach einem Abbruch weitergeladen wird; gilt je Server |
| SSE | Server-Sent Events: langlebige HTTP-Verbindung für neue Karten |
| BLE / GATT | Bluetooth Low Energy und dessen Schnittstelle zu den beiden Brillenbügeln |
| MTU | maximale Größe einer BLE-Übertragungseinheit |
| LC3 | Audio-Codec des Brillenmikrofons; wird auf dem Handy dekodiert |
| PCM s16le | unkomprimiertes Audio: vorzeichenbehaftete 16-Bit-Werte, Little Endian |
| PLC | Ersatz fehlender Audioframes durch den Decoder |
| Tailnet | privates Tailscale-Netz zwischen Handy und Server |
| vorgemerkt | lokal gezeichnetes Abhaken, auf dessen Serverbestätigung noch gewartet wird |
| Golden | gespeichertes Referenzbild für Regressionstests des Renderers |
