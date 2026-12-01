# Tasks 001: Erster Rundlauf

**Tests**: `./gradlew testDebugUnitTest` (Auftrag Abschnitt 7, Verfassung V)

## Phase 0: Grundlage
- [x] T001 Gradle-Projekt (Version Catalog, AGP 9.5, compileSdk 37.1), Assets aus `vendor/`, Lizenz-Assets
- [x] T002 Verfassung, Spec, Plan, arc42-Gerüst

## Phase 1: Renderer (US2)
- [x] T003 [P] PNG-Dekoder (Maske), Tileset und Bitmap-Schrift (`.fnt`)
- [x] T004 1-Bit-Canvas mit Clipping, abgerundeten Rechtecken, Blit
- [x] T005 RichText (`*fett*`, `_kursiv_`, Umbruch, Kürzung)
- [x] T006 CardRenderer 400×240 nach render.js, Profil 576×136 mit Seiten
- [x] T007 Golden-Tests (PBM)

## Phase 2: Karten und Server (US1)
- [x] T008 CardParser nachsichtig, Fehlerkarte
- [x] T009 CardDeck (Duplikate, key, Status→Ergebnis, 30 Karten)
- [x] T010 ApiClient: health, inbox, events (SSE), interaction, task-text, rec
- [x] T011 Settings (DataStore), Token per Keystore
- [x] T012 Serverschleife: health → inbox → events, Backoff, Cursor speichern

## Phase 3: Bedienung (US4)
- [x] T013 InputMachine und KeyMap mit Tests
- [x] T014 CardSession (Fokus, Overlay, Seiten, vorgemerkt) mit Tests
- [x] T015 Interaktionen mit Wiederholung (gleiche id)

## Phase 4: Brille (US3)
- [x] T016 G1Bmp (Kopf wie Demo) und G1Protocol (Pakete, CRC, Text, Ereignisse) mit Tests
- [x] T017 G1Link (GATT, MTU, Notify, Request/Antwort)
- [x] T018 G1Glasses: Scan, Paar, Heartbeat, Neuverbindung, sendBmp, sendText, Mikrofon
- [x] T019 Anzeige nur bei Änderung, Textmodus-Rückfall

## Phase 5: Sprechen (US5)
- [x] T020 liblc3 + JNI (CMake), Host-Build für Tests
- [x] T021 Lc3Stream (seq, Überlauf, Duplikate, PLC) mit Tests
- [x] T022 RecordingStore und Uploader (Fortsetzen, 409) mit Tests
- [x] T023 Aufnahme-Ablauf, 30-s-Grenze, Anzeige, Handy-Mikrofon

## Phase 6: App (US1–US6)
- [x] T024 Foreground Service (connectedDevice, microphone), Benachrichtigung
- [x] T025 MainActivity: Controller-Ereignisse, Bildschirm an
- [x] T026 Compose: Vorschau mit Tippen, Status, Tasten, Text senden, Ruhemodus, Einstellungen, Controller-Test, Lizenzen

## Phase 7: Abschluss
- [x] T027 CI „Android build“ (APK-Artefakt, Release bei Tag `v*`)
- [x] T028 Bauanleitung, Spike-Vorlage, Abnahme-Checklisten, offene Fragen, Server-Wünsche
- [ ] T029 Spike am Gerät durchführen und `docs/spike.md` ausfüllen (Eigentümer mit Gerät)
- [ ] T030 Rundlauf 1 am Gerät abnehmen (`docs/abnahme/rundlauf-1.md`)

## Abhängigkeiten
T003–T005 vor T006; T008 vor T009/T010; T013/T014 vor T025; T016/T017 vor T018; T020/T021 vor T023; T029 klärt Annahmen, die T018/T019 betreffen.
