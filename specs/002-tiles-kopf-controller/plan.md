# Plan 002: Tile-Karten, Kopfbewegung und USB-Controller

**Spec**: [spec.md](spec.md) · **Recherche**: [research.md](research.md) · **Verfassung**: 1.0.0

## Verfassungscheck
- I/II: Server unverändert, Bedarf in `docs/server-wuensche.md` (Profil und Art `g1`). Die App spricht nur mit dem eigenen Server und per Bluetooth/USB mit Brille und Controller.
- III: Beispielwerte sichtbar falsch (`pkd_BEISPIEL`, `https://example.ts.net`, Code `ABCD2345`). Schlüssel nie geloggt.
- V: Gerätechecks in `docs/abnahme/rundlauf-2.md`, nichts als „getestet“.
- VI: Tilemap `pocket` enthält OFL-Schriftzellen → Lizenzhinweis in `vendor/…/tilemap/README.md`, OFL schon im Lizenz-Bildschirm.
- VII: arc42 und PlantUML nachziehen (Kontext und Laufzeit).

## Technik
Keine neuen Abhängigkeiten. Kotlin, Coroutines, OkHttp/SSE, kotlinx.serialization wie in Spec 001.

## Struktur
| Paket/Datei | Inhalt | Android-frei |
| --- | --- | --- |
| `tiles/Tilemap.kt` | `pocket.json` + PNG (über `PngMask`), Zellmasken, Text → Zell-IDs, Zell-ID → Zeichen | ja |
| `tiles/TileRaster.kt` | Raster, Fokusziel, Hülle; nachsichtiger Parser | ja |
| `tiles/G1TileProfile.kt` | Profil `g1-576x136` (eine Stelle für alle Konstanten) | ja |
| `tiles/TileComposer.kt` | Lage (Fenster mittig, Seiten, `fix`), Vorbereitung (Vormerkung, Status, Fokus), Zusammensetzen zu `Bitmap1`, Textmodus | ja |
| `tiles/TileSession.kt` | Bestand an Hüllen, Einsortieren, `bestand`, Fokus/Seiten, Aktivieren/Schließen → `Interaction` | ja |
| `net/ApiClient.kt` | Formatweiche (`X-PDC-Format`), `inboxFeed`, `feed` (SSE mit `card`/`bestand`/`entfernt`), `close` | ja |
| `net/Pairing.kt` | Kopplung starten und abholen | ja |
| `glasses/G1Protocol.kt` | Ereignis `Head(up)`, Befehl `headUpAngle` | ja |
| `input/InputMachine.kt` | logische Taste `TALK` (sofort sprechen), `KeyMap.USB_PTT`, `withTalkKey` (anlernen) | ja |
| `data/Settings.kt` | Hüllen + Cursor `tiles`, Format, Kopfsteuerung, Winkel | nein |
| `Communicator.kt` | Moduswahl, Server-Schleife mit Weiche, Anzeige-Schleife für Tiles, Kopf-Sichtbarkeit, Kopplung | nein |
| `MainActivity.kt`, `ui/*` | Anlernen, Einstellungen (Kopplung, Kopf, Belegung), Vorschau der Tiles | nein |

## Entscheidungen (arc42 Kapitel 9)
- ADR-010 Tile-Raster vom Server statt eigener Kartendarstellung; eigener Renderer bleibt als Rückfall für alte Server.
- ADR-011 Profil `g1-576x136` als Client-Konstante mit Seiten statt zeilenweisem Scrollen für hohe Raster auf der Basis.
- ADR-012 Kopf gesenkt = `0x18`, gehoben = Neuübertragung; Schalter, Startzustand „gehoben“.
- ADR-013 USB-Gamepad über eine eigene logische Taste `TALK` und wählbare Belegung statt automatischer Erkennung.

## Prüfung
- Unit-Tests (JVM): Tilemap gegen `pocket.json`, Parser, Einsortieren und Bestand, Zusammensetzen mit Golden-Bytes (Prüfsumme über das BMP und PBM-Golden), Polarität, Blättern und Fokus, Aktionen und Vormerkung, Textmodus, Formatweiche und Kopplung gegen MockWebServer, `0xF5 0x02/0x03`, Winkelbefehl, InputMachine mit Sprechtaste.
- CI: `assembleDebug testDebugUnitTest lintDebug`, Docs-Check.
- Gerät: `docs/abnahme/rundlauf-2.md`.
