# Architektur (arc42)

Architekturdoku des G1 Communicator nach [arc42](https://arc42.org/), ein Kapitel je Markdown-Datei. Knapp halten, Entscheidungen (ADR) in Kapitel 9. Fokus auf das Warum.

| Nr. | Kapitel | Leitfrage |
| --- | --- | --- |
| 1 | [Einführung und Ziele](01-einfuehrung-und-ziele.md) | Was soll das System leisten, welche Qualitätsziele sind am wichtigsten, und wer sind die Stakeholder? |
| 2 | [Randbedingungen](02-randbedingungen.md) | Welche technischen, organisatorischen und rechtlichen Vorgaben schränken die Lösung ein? |
| 3 | [Kontextabgrenzung](03-kontextabgrenzung.md) | Womit spricht das System, über welche Schnittstellen, und was gehört nicht dazu? |
| 4 | [Lösungsstrategie](04-loesungsstrategie.md) | Welche grundlegenden Entscheidungen und Lösungsansätze prägen die Architektur, und warum? |
| 5 | [Bausteinsicht](05-bausteinsicht.md) | Aus welchen Bausteinen besteht das System, welche Verantwortung hat jeder, und wie hängen sie zusammen? |
| 6 | [Laufzeitsicht](06-laufzeitsicht.md) | Wie arbeiten die Bausteine in wichtigen Abläufen zur Laufzeit zusammen? |
| 7 | [Verteilungssicht](07-verteilungssicht.md) | Auf welcher Infrastruktur und welchen Geräten läuft das System, und wie sind die Bausteine darauf verteilt? |
| 8 | [Querschnittliche Konzepte](08-querschnittliche-konzepte.md) | Welche übergreifenden Regeln und Lösungsmuster gelten in mehreren Teilen des Systems? |
| 9 | [Architekturentscheidungen](09-architekturentscheidungen.md) | Welche wichtigen Entscheidungen wurden getroffen, mit welchen Alternativen und aus welchem Grund (ADR)? |
| 10 | [Qualitätsanforderungen](10-qualitaetsanforderungen.md) | Welche Qualitätsanforderungen gelten konkret, und wie werden sie in Szenarien geprüft? |
| 11 | [Risiken und technische Schulden](11-risiken-und-technische-schulden.md) | Welche Risiken und technischen Schulden sind bekannt, und wie wird mit ihnen umgegangen? |
| 12 | [Glossar](12-glossar.md) | Welche Fachbegriffe muss man kennen, und was bedeuten sie hier? |
| 13 | [Offene Fragen](13-offene-fragen.md) | Welche Annahmen brauchen einen Gerätetest? |

Meilensteine und Geräteabnahme: [Abnahme](../abnahme/README.md) und [Spec 001](../../specs/001-erster-rundlauf/tasks.md).

## Diagramme

Alle Grafiken als PlantUML mit C4-PlantUML direkt im Markdown (```` ```plantuml ````), keine Bilder, kein Mermaid. Strukturen als C4, Abläufe als Sequenz, DIN A4 hochkant (höchstens 800 × 1200 px), wenige Elemente. Includes nur aus der lokalen Kopie unter `tools/plantuml/`, zuletzt `!include stil.puml`. Gerendert wird nur lokal und in der CI „Docs“:

```sh
PLANTUML_JAR=/pfad/zu/plantuml.jar python3 tools/plantuml/pumldoc.py check --require-render
```

Regeln: [Verfassung, Prinzip VII](../../.specify/memory/constitution.md) und [CLAUDE.md](../../CLAUDE.md), Abschnitt „Diagramme“.
