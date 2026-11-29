# Kontext 1: Was ist der Pocket Concierge?

Diese Seite erklärt das Gesamtsystem, zu dem die App gehört. Sie setzt nichts voraus.

## In einem Absatz

Der Pocket Concierge ist ein privates Assistenzsystem. Es läuft auf einem kleinen Linux-Server (Ubuntu), der nur über **Tailscale** erreichbar ist, ein privates VPN zwischen den Geräten des Nutzers (das „Tailnet“). Auf dem Server laufen mehrere Instanzen von **Claude Code**, einem KI-Agenten von Anthropic, jede in einer eigenen **Rolle** mit eigenem Arbeitsverzeichnis. Der Nutzer spricht mit genau einer davon, dem **Concierge**. Der nimmt Eingaben an, erledigt Kleines selbst und verteilt größere Arbeit an die anderen Rollen. Auf kleinen Geräten antwortet er mit **Karten**.

Quellcode und Doku (öffentlich): <https://github.com/merlinbecker/pocket-concierge>. Architektur in `docs/arc42/`, Features als Specs in `specs/NNN-*/`.

## Die Rollen (Stand 2026-11-29)

| Rolle | Aufgabe |
| --- | --- |
| `concierge` | Einziger Gesprächspartner des Nutzers. Ordnet, verteilt, merkt sich To-dos, stellt Erinnerungen, antwortet mit Karten |
| `arborist` | Bau-Rolle. Entwickelt das System selbst und weitere Projekte, übernimmt später die Pflege dieser App |
| `armarius` | Wissens-Rolle. Bibliothekar eines persönlichen Wissensspeichers |

Die Rollen sprechen über Dateien miteinander („Inbox“, `pocket-inbox`). Für die App ist das unsichtbar: Sie spricht nur mit dem **Server** (siehe unten), und der reicht Eingaben an den Concierge weiter.

## Der Server (`pocket-server`)

Ein Python-Dienst (FastAPI) auf dem Host. Er ist die Brücke zwischen Geräten und Agenten:

1. **Eingang:** Ein Gerät schickt Text, eine Sprachaufnahme oder eine Interaktion (Auswahl, Abhaken).
2. **Job:** Der Server legt einen Job an. Sprache wird vorher transkribiert, mit **Voxtral** über die Mistral-API, wenn so eingerichtet.
3. **Auftrag:** Der Server schreibt den Job als Auftrag in die Inbox des Concierge.
4. **Antwort:** Der Concierge antwortet mit einer oder mehreren Karten (Werkzeug `pocket-card`). Der Server prüft und repariert sie (`server/cards.py`), vergibt eine fortlaufende Nummer `seq` und legt sie ab.
5. **Ausgabe:** Geräte holen Karten ab (`/inbox?since=`) oder bekommen sie live (`/events?since=`, Server-Sent Events).

```text
 Brille/Controller ──BLE/BT──▶ Android-App ──HTTPS (Tailnet)──▶ pocket-server ──Inbox──▶ Concierge (Claude Code)
        ▲                          │                                 ▲                         │
        └──── BMP (BLE) ◀── Renderer ◀──── Karten (SSE /events) ─────┴──────── pocket-card ◀───┘
```

Die Antwort kommt **asynchron**. Ein Agent braucht Sekunden bis Minuten. Die App darf nie auf eine Antwort warten und blockieren. Sie zeigt „gesendet“ und reagiert, wenn eine neue Karte über `/events` kommt.

## Geräte heute

| Gerät | Rolle für dich |
| --- | --- |
| **Web-UI** (`server/web/`, Browser) | **Referenz** für Darstellung und Bedienung. `server/web/render.js` ist der Renderer, den du nachbaust |
| **Playdate** (Handheld, 400×240, 1 Bit, Steuerkreuz, A, B, Kurbel) | Vorbild für die Bedienung mit wenigen Tasten. A kurz = Aktionen, A halten = Sprechen, B = zurück |
| **G1-App (dieses Repo)** | Neues Gerät: Brille als Display, Xbox-Controller bzw. TouchBar als Eingabe, Brillenmikrofon für Sprache |

## Wichtige Begriffe

| Begriff | Bedeutung |
| --- | --- |
| Karte | Eine Bildschirmseite als JSON nach der Karten-DSL ([03-karten-dsl.md](03-karten-dsl.md)) |
| Kartenprofil | Zielauflösung und Layoutregeln. Bisher nur `400×240`. Für die Brille kommt `576×136` dazu |
| Tileset `std` | 16×16-Icons als 1-Bit-PNG ([04-grafik.md](04-grafik.md)) |
| `seq` | Fortlaufende Nummer einer Karte auf dem Server, dient als Cursor („alles seit `seq`“) |
| `key` | Schlüssel einer Karte. Eine neue Karte mit gleichem `key` ersetzt die alte, z. B. die Tageskarte `todos-2026-11-29` |
| Job | Ein Vorgang auf dem Server (Text, Sprache, Interaktion) mit eigener ID |
| Interaktion | Auswahl einer Aktion oder Abhaken auf einer Karte, gesendet an `POST /interaction` |
| Aktionen-Overlay | Seit Karten-DSL 1.2 stehen Auswahlmöglichkeiten nicht auf der Karte. A blendet sie ein |
| Tailnet | Privates Netz von Tailscale. Nur Geräte des Nutzers sind darin |
| Voxtral | Spracherkennungsmodell von Mistral, vom Server über die Mistral-API aufgerufen |

## Was die App nie tun soll

- Selbst KI-Modelle aufrufen oder Antworten erzeugen.
- Daten an andere Dienste als den eigenen Server schicken. Ausnahme: die Brille und der Controller per Bluetooth.
- Karten verändern oder erfinden. Sie zeigt an, was kommt. Kaputtes wird eine Textkarte mit Hinweis.
