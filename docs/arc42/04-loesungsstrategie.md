# 4. Lösungsstrategie

- **Android-freier Kern**: Renderer, Kartenlogik, Eingabe, Protokoll, LC3-Strom, Upload und API sind reines Kotlin/JVM und auf dem Rechner testbar (ADR-001). Android-Teile sind dünne Hüllen (GATT, AudioRecord, Compose, Service).
- **Ein Koordinator** (`Communicator`) hält den Zustand als `StateFlow`; alle Änderungen an der Kartensitzung laufen auf einem Thread, damit es keine Wettläufe gibt.
- **Nachbau der Referenz**: Layout und Bedienung folgen `server/web/render.js` und `app.js` (Spec 006/012 des Servers); die Brille bekommt ein eigenes, seitenbasiertes Profil 576×136 (ADR-005).
- **Store-and-forward**: Cursor und Karten in DataStore, Aufnahmen als Dateien bis zur Quittung, Interaktionen mit fester `id` wiederholbar.
- **Nur bei Änderung übertragen**: Bild wird gerendert, gehasht und nur bei neuem Inhalt gesendet; während einer Übertragung zählt nur der neueste Stand.
- **Rückfälle**: Textmodus `0x4E` statt Bild, Handy-Mikrofon statt Brille, Touch statt Controller.
