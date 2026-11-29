# Kontext 2: Geräte-API (die Verkabelung)

Quelle: `pocket-concierge`, `specs/007-web-poc/contracts/http.md` und `data-model.md`, `specs/008-zugang-von-aussen/`, `specs/011-frontdoor/`, Code in `server/main.py`. Stand 2026-11-29. Bei Widerspruch gilt der Code im Server-Repo.

## Netz und Zugang

1. **Nur Tailnet.** Der Server ist im Tailnet unter `https://<maschine>.<tailnet>.ts.net/` erreichbar (`tailscale serve`, HTTPS mit gültigem Zertifikat). Die Geräte-Endpunkte liegen an der Wurzel, ohne Präfix.
2. **Tailscale-Login.** `tailscale serve` setzt bei jeder Anfrage aus dem Tailnet die Kopfzeile `Tailscale-User-Login`. Der Server lässt nur Logins aus seiner Allowlist zu, sonst `403`. Für die App heißt das: Auf dem Handy läuft die **Tailscale-App**, angemeldet mit dem Konto des Nutzers. Die App selbst setzt diese Kopfzeile nicht.
3. **Geräte-Token.** Alle Geräte-Endpunkte außer `/health` verlangen `X-Token: <Token>`, sonst `401`. Das Token kennt nur der Nutzer, er trägt es in der App ein.
4. **Internet:** Es gibt einen optionalen öffentlichen Eingang (Funnel). Über ihn sind die Geräte-Endpunkte **gesperrt**. Die App funktioniert also nur mit Tailscale.

## Endpunkte

| Methode und Pfad | Zweck | Antwort |
| --- | --- | --- |
| `GET /health` | Erreichbarkeit, ohne Token | `{"ok":true,"agent":"…","stt":"voxtral"\|"none"\|…,"access":"…"}` |
| `GET /events?since=<seq>` | Karten live (Server-Sent Events) | `text/event-stream`. Je Karte `id: <seq>`, `event: card`, `data: <Karte als JSON>`. Alle 15 s eine Kommentarzeile `: ping` |
| `GET /inbox?since=<seq>&limit=<n>` | Karten nachholen | `{"cards":[…],"next":<seq>}`, höchstens 20 |
| `POST /task-text` | Text als Eingabe | Body: UTF-8-Text. Antwort `{"job":"…"}` |
| `POST /interaction` | Auswahl bzw. Abhaken | Antwort `{"job":"…"}` bzw. `{"job":"…","already":true}` bei Wiederholung |
| `PUT /rec/{id}/chunk/{n}` | Stück `n` (ab 0) einer Aufnahme, höchstens 64 KB, Body roh | `200` |
| `GET /rec/{id}` | Welche Stücke da sind, Zustand | JSON |
| `POST /rec/{id}/done` | Aufnahme abschließen | Body `{"rate":16000,"chunks":<Anzahl>,"format":"s16le"}`. Ohne `format` nimmt der Server 8 Bit wie beim Playdate an, also **immer** `format` senden |
| `GET /assets/{name}` | Dateien aus dem Asset-Speicher des Servers | Für dich zunächst nicht nötig, Tileset und Schrift sind gebündelt |

`/internal/*` ist nur für den Server selbst und für Geräte nie erreichbar.

## Karten im Stream

Jede Karte ist JSON nach der Karten-DSL ([03-karten-dsl.md](03-karten-dsl.md)), ergänzt vom Server um:

| Feld | Bedeutung |
| --- | --- |
| `id` | = `seq`, fortlaufend, Cursor für `since` |
| `job` | Job, zu dem die Karte gehört (z. B. die ID deiner Interaktion oder Aufnahme) |
| `ts` | Zeitstempel |

Regeln für die App:

- Den höchsten gesehenen `seq` dauerhaft speichern. Beim Start bzw. nach einem Abbruch mit `since=<seq>` neu verbinden. Doppelte `seq` ignorieren.
- Gleicher `key` ersetzt die alte Karte in der Ansicht (z. B. Tageskarte, Erinnerung).
- Karten zum eigenen Job (Antwort auf eine Aufnahme oder Interaktion) sofort zeigen. Andere Karten (z. B. eine fällige Erinnerung) ebenfalls zeigen. Sie sind für den Nutzer bestimmt, egal von welchem Gerät der Anstoß kam.
- Bei Netzfehlern exponentielles Backoff (1 s bis höchstens 60 s), danach `/inbox` zum Aufholen, dann wieder `/events`.

## Interaktion senden

```json
{"id": "g1-7f3a9c", "card": 17, "action": "choose", "value": "later"}
{"id": "g1-8b21d0", "card": 17, "action": "check", "item": "t1"}
{"id": "g1-8b21d1", "card": 17, "action": "uncheck", "item": "t1"}
```

| Feld | Pflicht | Bedeutung |
| --- | --- | --- |
| `id` | ja | Von der App vergeben, eindeutig, wird Job-ID. Zweimal senden ändert nichts (idempotent), also bei Unsicherheit ruhig wiederholen |
| `card` | nein (empfohlen) | `seq` der Karte |
| `action` | nein | `choose` (Standard), `check`, `uncheck` |
| `item` | bei `check`/`uncheck` | `id` des Checklisten-Eintrags |
| `value` | bei `choose` | `value` der gewählten Aktion |

Erinnerungskarten haben Werte wie `remind:r3:1:done`. Die führt der Server selbst sofort aus. Für die App ist das eine normale Auswahl.

## Aufnahme senden (Ablauf)

```text
id = "g1-<zufällig>"                      # eigene, eindeutige ID
PCM (s16le, mono, 16 kHz) in Stücke ≤ 64 KB teilen
für n = 0 … k-1:  PUT /rec/{id}/chunk/{n}   (Body: rohe Bytes)
POST /rec/{id}/done  {"rate":16000,"chunks":k,"format":"s16le"}
→ später kommt über /events eine Karte mit job = id (Antwort des Concierge)
```

- Bei Abbruch: `GET /rec/{id}` und nur fehlende Stücke nachsenden.
- Der Server baut daraus eine WAV-Datei und schickt sie an Voxtral. Der erkannte Text geht an den Concierge.
- 30 s Audio sind 30 × 16000 × 2 Byte = 960 000 Byte, also 15 Stücke à 64 KB.

## Beispiele mit curl (zum Testen vom Rechner im Tailnet)

```sh
BASE=https://example.ts.net          # eigene Adresse einsetzen
TOKEN=TOKEN_HIER                     # Geräte-Token, nie committen

curl -s "$BASE/health"
curl -s -H "X-Token: $TOKEN" "$BASE/inbox?since=0&limit=5"
curl -N -H "X-Token: $TOKEN" "$BASE/events?since=0"
curl -s -H "X-Token: $TOKEN" -X POST --data-binary 'Zeig mir meine To-dos' "$BASE/task-text"
curl -s -H "X-Token: $TOKEN" -H 'Content-Type: application/json' \
     -d '{"id":"test-1","action":"choose","value":"ok"}' "$BASE/interaction"
```

## Offene Punkte auf der Serverseite

Nicht hier lösen, sondern in `docs/server-wuensche.md` sammeln:

- **Profil-Hinweis:** Der Concierge schreibt Karten für 400×240. Ein Hinweis `profile=g1` (z. B. Query-Parameter an `/events` oder eine Kopfzeile bei Eingaben) könnte ihn kürzer schreiben lassen.
- **Geräte-Kennung:** Heute gibt es ein gemeinsames Token für alle Geräte und keinen eigenen Cursor bzw. keine eigene Quittung je Gerät (geplant in Spec 004 des Servers).
- **Assets:** Ob Tileset und Schrift künftig über die Geräte-API kommen statt im APK.
