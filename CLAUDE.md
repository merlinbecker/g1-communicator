# G1 Communicator: Regeln für Agenten

Du baust in diesem Repo eine Android-App in Kotlin. Lies **vor allem anderen** [docs/auftrag.md](docs/auftrag.md) vollständig und danach alle Dateien unter `docs/kontext/`. Sie enthalten den gesamten Kontext. Nimm nichts als bekannt an, was dort nicht steht. Fehlt etwas, notiere es in `docs/offene-fragen.md` mit deiner begründeten Annahme.

## Arbeitsweise

- **Spec Kit:** `constitution` → je Feature `specify` → `plan` → `tasks` → `implement`. Kein Code ohne Spec und Plan. Specs unter `specs/NNN-name/`. Verfassung: `.specify/memory/constitution.md`, Skills `/speckit-*` unter `.claude/skills/`.
- **Spike zuerst** (Auftrag, Abschnitt 9). Ergebnisse mit Messwerten in `docs/spike.md`.
- Doku auf Deutsch, Code auf Englisch. arc42 unter `docs/arc42/`, eine Markdown-Datei je Kapitel, ADRs in Kapitel 9.
- Änderungen per Branch und Pull Request auf `main`, kleine Commits.
- **Bauanleitung** (`docs/bauanleitung.md`) bei jeder Änderung an Build, Einrichtung oder Bedienung nachziehen.
- Was nur am echten Gerät prüfbar ist, als Checkliste unter `docs/abnahme/`, nie als „getestet“ ausgeben.

## Diagramme

- **Alle Grafiken als PlantUML mit C4-PlantUML**, direkt als ```` ```plantuml ````-Block im Markdown. Keine Bilder, keine eigenen Diagrammdateien, **kein Mermaid**.
- Includes nur aus der lokalen Kopie: `!include C4_Container.puml` (bzw. `C4_Context`, `C4_Component`, `C4_Deployment`, `C4_Dynamic`, `C4_Sequence`), danach `!include stil.puml`.
- Strukturen als C4, Abläufe als Sequenz. **DIN A4 hochkant** (höchstens 800 × 1200 px), eher vertikal, wenige Elemente, **Fokus auf das Warum**; Details gehören in den Text.
- **Gerendert nur lokal** und in der CI, nie über einen Online-Renderer. Prüfen: `PLANTUML_JAR=<pfad>/plantuml.jar python3 tools/plantuml/pumldoc.py check --require-render` (Java und Graphviz nötig, Jar-Version in `tools/plantuml/plantuml.lock`). Die CI „Docs“ (`.github/workflows/docs.yml`) prüft dasselbe.

## Grenzen

- **Öffentliches Repo:** keine Tokens, Passwörter, Hostnamen, Tailnet-Namen, IP-Adressen, E-Mail-Adressen oder persönlichen Daten, auch nicht in Tests, Logs, Screenshots oder Commit-Nachrichten. Beispielwerte sichtbar falsch (`https://example.ts.net`, `TOKEN_HIER`).
- Der Server (`pocket-concierge`) wird **hier nicht geändert**. Bedarf an den Server kommt in `docs/server-wuensche.md`.
- Die App ruft keine KI-Dienste auf und schickt keine Daten an Dritte. Sie spricht nur mit dem eigenen Server und per Bluetooth mit Brille und Controller.
- Lizenzhinweise fremder Teile erhalten (siehe README).
