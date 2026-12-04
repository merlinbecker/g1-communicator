# G1 Communicator

Android-App (Kotlin), die die Datenbrille **Even Realities G1** und einen **Xbox Wireless Controller** mit dem **Pocket Concierge** verbindet, einem privaten Assistenzsystem aus KI-Agenten ([merlinbecker/pocket-concierge](https://github.com/merlinbecker/pocket-concierge)).

- Zeigt die **Karten** des Concierge auf der Brille, im selben 1-Bit-Tilemap-Stil wie Web-UI und Playdate.
- Bedienung wie am Playdate: Steuerkreuz, **A** (Aktionen, halten = sprechen), **B** (zurück). Die TouchBar der Brille dient als Rückfall.
- Koppelt sich per Gerätecode beim Kartenverteiler und zeigt die Karten als **Tile-Raster** (`tiles-1`), die der Server für die Brille rendert. **Kopf heben** zeigt die Tageskarte, **Kopf senken** blendet sie aus. Ein **USB-Gamepad** am Handy dient als Sprechtaste.
- Nimmt Sprache über das Brillenmikrofon auf (LC3), wandelt sie auf dem Handy in PCM um und schickt sie an den Server. Dort transkribiert **Voxtral** sie.

> **Status:** Erster Rundlauf (F1–F6) und Spec 002 (Tile-Karten `tiles-1` mit Gerätecode-Kopplung, Kopf heben/senken, USB-Gamepad als Sprechtaste) sind umgesetzt: App baut, Unit-Tests und Lint sind grün. **Am echten Gerät noch nicht geprüft** – Spike und Abnahme stehen als Checklisten in [docs/spike.md](docs/spike.md) und [docs/abnahme/](docs/abnahme/). Gebaut nach Spec Kit ([specs/001-erster-rundlauf](specs/001-erster-rundlauf/), [specs/002-tiles-kopf-controller](specs/002-tiles-kopf-controller/)).

## Schnellstart

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Voraussetzungen und Installation aufs Handy: [docs/bauanleitung.md](docs/bauanleitung.md). Fertige APKs: GitHub Actions → „Android build“ → Artefakt `g1-communicator-debug-apk`.

## Einstieg

| Für | Lies |
| --- | --- |
| Bau-Agent bzw. Entwickler | **[docs/auftrag.md](docs/auftrag.md)**, die verbindliche Anforderung, danach `docs/kontext/` |
| Nutzer | [docs/bauanleitung.md](docs/bauanleitung.md) (Installation, Einrichtung, Bedienung) |
| Agenten-Regeln | [CLAUDE.md](CLAUDE.md), [.specify/memory/constitution.md](.specify/memory/constitution.md) |
| Architektur | [docs/arc42/](docs/arc42/README.md), arc42 mit PlantUML-Diagrammen (C4) im Markdown |
| Offenes | [docs/offene-fragen.md](docs/offene-fragen.md), [docs/server-wuensche.md](docs/server-wuensche.md) |
| Arbeitsweise | Spec Kit, Verfassung in [.specify/memory/constitution.md](.specify/memory/constitution.md) |

## Kontext

| Datei | Inhalt |
| --- | --- |
| [docs/kontext/01-pocket-concierge.md](docs/kontext/01-pocket-concierge.md) | Gesamtsystem, Rollen, Ablauf Eingabe → Karte |
| [docs/kontext/02-geraete-api.md](docs/kontext/02-geraete-api.md) | HTTP-Schnittstelle zum Server (Verkabelung) |
| [docs/kontext/03-karten-dsl.md](docs/kontext/03-karten-dsl.md) | Kartenformat (Kopie aus dem Server-Repo) |
| [docs/kontext/04-grafik.md](docs/kontext/04-grafik.md) | Tilemap, Schrift, Renderer, Brillenprofil 576×136 |
| [docs/kontext/05-g1-protokoll.md](docs/kontext/05-g1-protokoll.md) | BLE-Protokoll der G1 |
| [docs/kontext/06-audio.md](docs/kontext/06-audio.md) | LC3, PCM, Upload, Voxtral |
| [docs/kontext/07-controller.md](docs/kontext/07-controller.md) | Xbox-Controller unter Android |
| [docs/kontext/even-demo-readme.md](docs/kontext/even-demo-readme.md) | Originalprotokoll von Even Realities (Kopie, BSD-2) |

## Lizenzen fremder Teile

- `docs/kontext/even-demo-readme.md` und übernommener Demo-Code: BSD 2-Clause, Copyright (c) 2024 even-realities, siehe [LICENSES/EvenDemoApp-BSD-2-Clause.txt](LICENSES/EvenDemoApp-BSD-2-Clause.txt).
- `vendor/pocket-concierge-assets/fonts/`: aus Terminus abgeleitete Bitmap-Schrift, SIL Open Font License 1.1, siehe `vendor/pocket-concierge-assets/fonts/LICENSE-OFL.txt`.
- `vendor/pocket-concierge-assets/tilemap/pocket-table-8-16.png` (Tilemap `pocket`): aus pocket-concierge, dort unter MIT (Copyright (c) 2026 Merlin Becker); die enthaltenen Zeichen der Schrift bleiben unter OFL 1.1 (wie oben), Hinweis in `vendor/pocket-concierge-assets/tilemap/README.md`; geholt mit `tools/assets/sync-tilemap.sh`.
- liblc3 (`app/src/main/cpp/liblc3`): Apache-2.0 mit NOTICE, siehe [LICENSES/liblc3-Apache-2.0.txt](LICENSES/liblc3-Apache-2.0.txt).
- `tools/plantuml/c4/`: lokale Kopie von C4-PlantUML (v2.14.0, leicht angepasst, siehe `VERSION`), MIT, Copyright (c) Ricardo Niepel, kirchsth and contributors, siehe [LICENSES/C4-PlantUML-MIT.txt](LICENSES/C4-PlantUML-MIT.txt). Nur Werkzeug für die Doku, nicht Teil der App.

Eigener Code und Doku: **MIT**, siehe [LICENSE](LICENSE). Das ist mit den Lizenzen der fremden Teile vereinbar: BSD-2 und Apache-2.0 erlauben die Einbindung in ein MIT-Projekt, solange ihre Hinweise erhalten bleiben (bei Apache-2.0 auch LICENSE und NOTICE im APK, z. B. in einem Lizenz-Bildschirm der App). Die Schrift bleibt eigenständig unter OFL 1.1.
