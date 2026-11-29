# Wünsche an den Server (pocket-concierge)

Nicht hier bauen. Der Eigentümer gibt sie an die Bau-Rolle des Servers weiter.

| Wunsch | Warum | Vorschlag | Status |
| --- | --- | --- | --- |
| Profil-Hinweis `g1` | Karten für 576×136 kürzer schreiben lassen | Query `?profile=g1` an `/events` bzw. Kopfzeile `X-Profile` bei Eingaben | offen |
| Geräte-Kennung je App | eigener Cursor und eigene Quittung je Gerät (Server-Spec 004) | Kopfzeile `X-Device: g1-<id>` | offen |
| Assets über die Geräte-API | Tileset und Schrift aktuell halten ohne neues APK | `/assets/{name}` mit ETag | offen |
| Referenzbilder aus `render.js` | pixelgenauer Abgleich der App mit der Web-UI (Golden-Tests) | Skript im Server-Repo, das für eine Liste von Testkarten PBM-Dateien 400×240 aus der Canvas-Nachbildung schreibt | offen |
| `/health` mit Grenzwerten | App soll Grenzen nicht raten | Felder `rec_max_s` (30) und `chunk_max` (65536) | offen |
| Quittung für Interaktionen | App kann „vorgemerkt“ gezielt auflösen statt auf die nächste Karte zu warten | Antwort von `POST /interaction` mit `{"id":…,"card":<seq>}` oder SSE-Ereignis `ack` | offen |
| Ereignis „Aufnahme angekommen, Transkription läuft“ | Brille kann nach „gesendet“ den Zwischenstand zeigen | Statuskarte bzw. SSE-Ereignis mit Aufnahme-`id` | offen |
