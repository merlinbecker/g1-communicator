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
| Kartenprofil `g1-576x136` in `server/tileraster/grid.py` (Spec 002) | Die App setzt Tiles für die Brille zusammen und braucht Raster in Brillengröße | `Profile("g1-576x136", (576, 136), (72, 8), (0, 4), (72, 8, 0, 0), "mono", 2, True)`; Fenster höchstens 8 Zeilen, sonst `fix` setzen; Tageskarte gern ≤ 8 Zeilen oder mit sinnvollem Umbruch alle 8 Zeilen; Statusfeld `st` vorsehen. Abweichende Werte bitte melden: die App ändert dann nur `TileProfile.G1` | erledigt (Server-Spec 050, gemergt 03.12.): 72 × 8 sichtbar bei (0,4), Fenster (72, 8, 0, 0); Tageskarte 72 × 16 in zwei Seiten, Fenster mit Zeile „Zurück“ |
| Geräteart `g1` im Kartenverteiler | Kopplung mit `{"art":"g1"}` soll das Profil `g1-576x136`, interaktiv und Weg `push-sse` ergeben; heute wird eine unbekannte Art zu `playdate` | Eintrag `"g1": ("g1-576x136", 1, "push-sse", {"art": "live"})` in `ARTS`; auf `/karten/` als Art „Even G1“ wählbar | erledigt (Server-Spec 050): Art `g1`, Kopplung „Even G1“ |
| Antwortkopf `X-PDC-Format` auch beim SSE-Strom | Die App erkennt das Format am Antwortkopf von `/events` | prüfen, dass Frontdoor und `tailscale serve` den Kopf durchreichen | Server setzt den Kopf auch bei `/events` (Spec 042); Durchreichen über Frontdoor am Gerät prüfen |
| Lizenzangabe für Tilemaps und Assets | Das APK bündelt `std` und `pocket`; nur die Schrift hat eine Lizenzdatei (OFL) | Lizenzdatei bzw. Hinweis in `assets/README.md` | erledigt: Server-Repo unter MIT (`LICENSE`, `THIRD_PARTY.md`, PR #53) |
