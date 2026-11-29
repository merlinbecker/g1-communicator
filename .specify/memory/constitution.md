# G1 Communicator Constitution

Grundsätze für alle Specs, Pläne und Umsetzungen in diesem Repo. Vorbild ist die Verfassung des Pocket Concierge; bei Widerspruch zwischen dieser Datei und anderen Dokumenten gilt diese Verfassung.

## Kernprinzipien

### I. Öffentlich und ohne persönliche Daten (nicht verhandelbar)
Das Repo ist öffentlich. Keine Tokens, Passwörter, Hostnamen, Tailnet-Namen, IP-Adressen, E-Mail-Adressen oder sonstigen persönlichen Daten in Code, Doku, Tests oder Commits. Beispielwerte sind sichtbar falsch: `https://example.ts.net`, `TOKEN_HIER`. Das Geräte-Token wird nur auf dem Gerät verschlüsselt gespeichert und nie geloggt.

### II. Dünne App
Die App zeigt Karten an, nimmt Eingaben und Sprache auf und reicht sie weiter. Inhalte und Logik liegen beim Server (Pocket Concierge). Neue Darstellungen kommen über die Karten-DSL, nicht über neue App-Versionen. Die App spricht nur mit der Geräte-API des Servers.

### III. Nichts geht verloren
Cursor (`seq`) dauerhaft speichern, nach Abbruch ab dem Cursor weitermachen. Aufnahmen bleiben lokal, bis der Server sie quittiert. Interaktionen tragen eine eindeutige `id` und dürfen wiederholt werden. Unbekannte oder kaputte Karten werden zur Textkarte, nie zum Absturz.

### IV. Testbar ohne Gerät, ehrlich mit Gerät (nicht verhandelbar)
Logik ohne Android-Abhängigkeit (Renderer, Protokoll, Eingabe, Kartenlogik, Upload, LC3) ist mit Unit-Tests auf dem Rechner abgedeckt. Was nur am echten Gerät prüfbar ist (BLE, Brille, Controller, Mikrofon, Tailnet), steht als Checkliste in `docs/abnahme/` und gilt erst nach dem Haken dort als bestätigt, nie als „getestet“.

### V. Sparsam
Kein Dauer-Polling: SSE mit Ping. Bildübertragung zur Brille nur bei Änderung. Ein Foreground Service, keine weiteren Hintergrunddienste.

### VI. Architektur aktuell
`docs/arc42/` beschreibt die Architektur, ein Dokument pro Kapitel, Entscheidungen als ADR in Kapitel 9. Jede Spec nennt die betroffenen Kapitel, jede Umsetzung zieht sie im selben Commit nach.

### VII. Lizenzen respektieren
Eigener Code steht unter MIT. Übernommene Teile behalten ihre Lizenz (EvenDemoApp BSD-2-Clause, liblc3 Apache-2.0 mit NOTICE, Schrift SIL OFL 1.1 ohne den Namen „Terminus“). Alle Lizenztexte liegen in `LICENSES/` und sind in der App unter „Lizenzen“ einsehbar.

## Sprache

Doku, Kommentare, Specs und Commit-Messages auf Deutsch. Bezeichner im Code auf Englisch.

## Arbeitsablauf

1. Spec Kit: `constitution` → je Vorhaben `specify` → `plan` → `tasks` → `implement`. Kein Code ohne Spec und Plan. Specs unter `specs/NNN-name/`.
2. Offene technische Fragen zuerst im Spike am Gerät klären (`docs/spike.md`).
3. Kleine Commits, Branch und Pull Request auf `main`. CI (`Android build`) muss grün sein: `assembleDebug`, `testDebugUnitTest`, `lintDebug`.
4. Wünsche an den Server nur in `docs/server-wuensche.md`, das Server-Repo wird von hier aus nicht geändert.

## Governance

Diese Verfassung steht über einzelnen Specs und Plänen. Änderungen per Commit mit kurzer Begründung; Version nach SemVer.

**Version**: 1.0.0 | **Ratified**: 2026-11-29 | **Last Amended**: 2026-11-29
