<!--
Sync Impact Report (neu → 1.0.0, 2026-11-30)
- Erste Fassung. Prinzipien I–VI fassen nur zusammen, was in CLAUDE.md und docs/auftrag.md schon steht.
- Prinzip VII „Spec Kit, arc42 und Diagramme“: Regel des Nutzers für alle Repos (wie pocket-concierge, dort Prinzip VIII).
- Angeglichen: CLAUDE.md (= AGENTS.md), docs/auftrag.md (Abschnitt 4), docs/bauanleitung.md (Abschnitt 6)
- Vorlagen von Spec Kit: unverändert
-->
# G1 Communicator Constitution

Grundsätze für alle Specs, Pläne und Umsetzungen in diesem Repo. Sie fassen die Regeln aus `CLAUDE.md` und die verbindliche Anforderung `docs/auftrag.md` zusammen. Bei Widerspruch gilt `docs/auftrag.md`; diese Verfassung und `CLAUDE.md` werden angeglichen.

## Kernprinzipien

### I. Der Auftrag ist verbindlich
`docs/auftrag.md` ist die verbindliche Anforderung, `docs/kontext/` der gesamte Kontext. Nichts gilt als bekannt, was dort nicht steht. Fehlt etwas, kommt die Frage mit einer begründeten Annahme nach `docs/offene-fragen.md`, statt zu raten oder stehen zu bleiben. Die Entscheidungen des Auftraggebers (Auftrag, Abschnitt 12) und die Technik-Vorgaben (Abschnitt 5) gelten.

### II. Die App ist nur ein Gerät
Die App zeigt an, nimmt Eingaben an und reicht sie weiter; alle Intelligenz liegt auf dem Server. Sie spricht nur mit der Geräte-API des eigenen Servers per HTTPS und per Bluetooth mit Brille und Controller, ruft keine KI-Dienste auf und schickt keine Daten an Dritte. Der Server (`pocket-concierge`) wird hier nicht geändert; Bedarf an ihn kommt in `docs/server-wuensche.md`.

### III. Öffentliches Repo
Keine Tokens, Passwörter, Hostnamen, Tailnet-Namen, IP-Adressen, E-Mail-Adressen oder persönlichen Daten, auch nicht in Tests, Logs, Screenshots oder Commit-Nachrichten. Beispielwerte sind sichtbar falsch (`https://example.ts.net`, `TOKEN_HIER`).

### IV. Spike zuerst
Offene technische Fragen (Auftrag, Abschnitt 9) werden am echten Gerät geklärt und mit Messwerten und Entscheidungen in `docs/spike.md` festgehalten, bevor die große Umsetzung beginnt.

### V. Ehrlich dokumentieren
Was nur am echten Gerät prüfbar ist, steht als Checkliste unter `docs/abnahme/` und gilt nicht als „getestet“. Es gelten die nichtfunktionalen Ziele aus Auftrag, Abschnitt 7. Die Bauanleitung (`docs/bauanleitung.md`) wird bei jeder Änderung an Build, Einrichtung oder Bedienung nachgezogen.

### VI. Lizenzen fremder Teile erhalten
Eigener Code und Doku stehen unter MIT. Fremde Teile behalten ihre Lizenz und ihre Hinweise (BSD-2 der Demo, Apache-2.0 mit NOTICE für liblc3, OFL 1.1 für die Schrift, MIT für C4-PlantUML); Texte unter `LICENSES/`, Übersicht im README.

### VII. Spec Kit, arc42 und Diagramme (gilt für alle Repos des Nutzers)
Das Repo arbeitet mit Spec Kit und beschreibt seine Architektur als arc42 unter `docs/arc42/`, ein Kapitel je Markdown-Datei, Entscheidungen (ADR) in Kapitel 9. Alle Grafiken entstehen als PlantUML mit C4-PlantUML aus der lokalen Kopie unter `tools/plantuml/c4/`, direkt als ```` ```plantuml ````-Block im Markdown; Bilder oder eigene Diagrammdateien werden nicht eingecheckt. Strukturen als C4 (Kontext, Container, Komponente, Verteilung), Abläufe als Sequenz. Jedes Diagramm passt auf DIN A4 hochkant (höchstens 800 × 1200 px), ist eher vertikal, hat wenige Elemente und zeigt das Warum statt Implementierungsdetails, die in den Text gehören. Gerendert wird nur lokal und in der CI, nie über einen fremden Online-Renderer. Mermaid ist nicht erlaubt; die CI „Docs“ prüft Renderbarkeit, Format und dass kein Mermaid vorkommt (`tools/plantuml/pumldoc.py check --require-render`).

## Sprache und Doku

Doku auf Deutsch, Code und Bezeichner auf Englisch. arc42 knapp, ein Dokument pro Kapitel.

## Arbeitsablauf

1. Spec Kit: `constitution`, dann je Feature `/speckit-specify` → `/speckit-plan` → `/speckit-tasks` → `/speckit-implement`. Kein Code ohne Spec und Plan. Specs unter `specs/NNN-name/`.
2. Kleine, nachvollziehbare Commits. Änderungen per Branch und Pull Request auf `main`.
3. arc42 und Diagramme mit der Änderung nachziehen, die sie betrifft.

## Governance

Diese Verfassung steht über einzelnen Specs und Plänen. Änderungen per Commit mit kurzer Begründung; Version nach SemVer (MAJOR: Prinzip entfällt oder ändert sich grundlegend, MINOR: neues Prinzip, PATCH: Klarstellung).

**Version**: 1.0.0 | **Ratified**: 2026-11-30 | **Last Amended**: 2026-11-30
