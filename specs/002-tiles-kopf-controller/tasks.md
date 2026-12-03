# Tasks 002: Tile-Karten, Kopfbewegung und USB-Controller

**Tests**: `./gradlew testDebugUnitTest` (Verfassung V)

## Phase 0: Grundlage
- [x] T001 Spec, Recherche, Plan, Tasks
- [x] T002 `tools/assets/sync-tilemap.sh`, Tilemap `pocket` nach `vendor/pocket-concierge-assets/tilemap/`, Lizenzhinweis

## Phase 1: Tiles (US2, US3)
- [x] T003 [P] `Tilemap` (pocket.json, Zellen, Text, Rücklesen) mit Tests
- [x] T004 [P] `TileRaster`/`TileEnvelope` mit nachsichtigem Parser und Tests
- [x] T005 `G1TileProfile`, `TileComposer` (Lage, Seiten, Vorbereitung, Bild, Text) mit Golden-Tests
- [x] T006 `TileSession` (Einsortieren, Bestand, Fokus, Blättern, Aktivieren, Schließen) mit Tests

## Phase 2: Server (US1, US2)
- [x] T007 `ApiClient`: Formatweiche, `inboxFeed`, `feed` (SSE `card`/`bestand`/`entfernt`) mit Tests
- [x] T008 `Pairing` (starten, abholen) mit Tests
- [x] T009 `Settings`: Hüllen, Cursor, Format, Kopfsteuerung, Winkel

## Phase 3: Brille und Bedienung (US4, US5)
- [x] T010 `G1Protocol`: `Head`-Ereignis, `headUpAngle` mit Tests
- [x] T011 `InputMachine`: Taste `TALK`, `KeyMap.USB_PTT`, Anlernen, mit Tests

## Phase 4: App
- [x] T012 `Communicator`: Moduswahl, Server-Schleife, Anzeige für Tiles, Kopf, Kopplung, 410
- [x] T013 `MainActivity`: Anlernen der Sprechtaste
- [x] T014 UI: Kopplung, Kopfsteuerung, Winkel, Belegung, Vorschau der Tiles

## Phase 5: Doku
- [x] T015 arc42 (3, 5, 6, 8, 9, 11, 12, 13), Bauanleitung, Server-Wünsche, offene Fragen, Spike, Abnahme `rundlauf-2.md`
- [ ] T016 Gerätechecks am echten Gerät (`docs/abnahme/rundlauf-2.md`, Eigentümer)

## Abhängigkeiten
T003/T004 vor T005; T005 vor T006; T006/T007/T008 vor T012; T010/T011 vor T012/T013.
