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
| tiles-1 | Format des Servers: Karte als Raster aus Tile-IDs (8×16-Zellen der Tilemap `pocket`), die App setzt nur zusammen |
| Hülle | Karte im Format tiles-1: `id`, `key`, `job`, `ansicht` (`basis` oder `fenster`), Raster `r` |
| Basis / Fenster | Tageskarte bzw. alles andere, als Fenster über der Basis |
| Fokusziel | Bereich im Raster mit Aktion (`a`) oder „schließen“ (`close`) |
| Bestand | Liste der Karten-`id`s, die das Gerät zeigen darf; alles andere verwirft die App |
| Geräteschlüssel `pkd_…` | eigener Schlüssel der App beim Kartenverteiler, per Gerätecode-Kopplung geholt |
| Sprechtaste | Taste am USB-Gamepad: drücken = Aufnahme, loslassen = senden |
