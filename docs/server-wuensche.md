# Wünsche an den Server (pocket-concierge)

Nicht hier bauen. Der Eigentümer gibt sie an die Bau-Rolle des Servers weiter.

| Wunsch | Warum | Vorschlag | Status |
| --- | --- | --- | --- |
| Profil-Hinweis `g1` | Karten für 576×136 kürzer schreiben lassen | Query `?profile=g1` an `/events` bzw. Kopfzeile `X-Profile` bei Eingaben | offen |
| Geräte-Kennung je App | eigener Cursor und eigene Quittung je Gerät (Server-Spec 004) | Kopfzeile `X-Device: g1-<id>` | offen |
| Assets über die Geräte-API | Tileset und Schrift aktuell halten ohne neues APK | `/assets/{name}` mit ETag | offen |
