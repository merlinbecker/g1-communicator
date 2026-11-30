# Bauanleitung

> **Status:** Gliederung und Rahmen vom Auftraggeber. Der Bau-Agent füllt die Abschnitte mit den echten Befehlen, Versionen und Bildschirmschritten und **prüft jede Anleitung einmal von vorn**. Zielgruppe: ein Mensch ohne Android-Erfahrung.

## 0. Zwei Wege

| Weg | Für wen | Aufwand |
| --- | --- | --- |
| **A: Fertiges APK aus GitHub Actions** | Nutzer, der die App nur installieren will | Kein Build nötig |
| **B: Selbst bauen** | Entwickler | Android Studio bzw. Kommandozeile |

## 1. Weg A: APK aus GitHub laden und installieren

1. Im Repo auf **Actions** gehen, den neuesten grünen Lauf des Workflows „Android build“ öffnen.
2. Unten bei **Artifacts** das APK-ZIP laden und entpacken. *(Name, Bedeutung der Debug-Signatur und Aufbewahrungsdauer ergänzen.)*
3. APK aufs Handy bringen (USB, Cloud oder direkt im Handy-Browser laden).
4. Installation aus unbekannten Quellen erlauben. *(Genaue Schritte für Android 10–15 ergänzen.)*
5. APK antippen und installieren.
6. Alternativ per USB: `adb install -r app-debug.apk` *(adb-Installation kurz erklären.)*

## 2. Weg B: Selbst bauen

### 2.1 Voraussetzungen

*(Konkrete, geprüfte Versionen eintragen.)*

- JDK 17 (z. B. Temurin)
- Android SDK mit Platform `android-<targetSdk>` und Build-Tools
- Android NDK `<Version>` und CMake `<Version>` (für liblc3)
- Git
- Optional Android Studio `<Version>`, das bringt SDK, NDK und CMake über den SDK Manager mit

### 2.2 Holen und bauen

```sh
git clone https://github.com/merlinbecker/g1-communicator.git
cd g1-communicator
./gradlew assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew test                 # Unit-Tests
./gradlew lint                 # Lint
```

*(Ergänzen: `local.properties` mit `sdk.dir`, Umgebungsvariablen `ANDROID_HOME`, typische Fehler und ihre Lösung.)*

### 2.3 Auf das Handy

```sh
adb devices                    # Handy mit USB-Debugging verbunden?
./gradlew installDebug
```

*(USB-Debugging aktivieren beschreiben: Einstellungen → Telefoninfo → 7× auf Build-Nummer, dann Entwickleroptionen → USB-Debugging.)*

## 3. Einrichten (beide Wege)

### 3.1 Tailscale auf dem Handy
1. Tailscale-App aus dem Play Store installieren.
2. Mit demselben Konto anmelden wie der Pocket-Concierge-Server.
3. Prüfen: Im Handy-Browser `https://<maschine>.<tailnet>.ts.net/health` öffnen. Es muss `{"ok":true,…}` erscheinen.

### 3.2 App mit dem Server verbinden
1. App öffnen → Einstellungen.
2. **Server-Adresse:** `https://<maschine>.<tailnet>.ts.net` (ohne Pfad).
3. **Geräte-Token:** vom Server-Betreiber, steht dort als `PDC_TOKEN` in `/etc/pocket-concierge/server.env`. Nur in die App eintippen, nie in Chats oder Dateien kopieren.
4. „Verbindung prüfen“ muss Server und Spracherkennung als bereit melden.

### 3.3 Brille koppeln
*(Schritte ergänzen: offizielle Even-App beenden bzw. Brille dort trennen, App → „Brille suchen“, Paar wählen, Berechtigungen erlauben.)*

### 3.4 Controller koppeln
1. Am Xbox-Controller die Pairing-Taste oben halten, bis das Logo schnell blinkt.
2. Android → Einstellungen → Bluetooth → neues Gerät → „Xbox Wireless Controller“.
3. In der App → „Controller testen“: jede Taste einmal drücken.

### 3.5 Erste Karte
1. Den Concierge bitten, eine Testkarte zu schicken, oder in der App „Text senden“: `Zeig mir meine To-dos`.
2. Die Karte erscheint in der Vorschau und auf der Brille.
3. A drücken: Aktionen erscheinen. ↓, A: Auswahl gesendet.

## 4. Bedienung (Kurzreferenz)

| Taste | Funktion |
| --- | --- |
| Steuerkreuz ↑↓ | Eintrag fokussieren bzw. im Overlay wählen |
| Steuerkreuz ←→ | Blättern |
| A kurz | Aktionen öffnen bzw. bestätigen |
| A halten | Sprechen |
| B | Zurück bzw. Overlay schließen |
| TouchBar Tipp links/rechts | ↑ / ↓ |
| TouchBar Doppeltipp | B |
| TouchBar links lang | Sprechen |

## 5. Fehlerbehebung

*(Ergänzen: Server nicht erreichbar (Tailscale aus?), 401 (Token falsch), 403 (falsches Tailscale-Konto), Brille verbindet nur einseitig, Controller-Tasten kommen nicht an, „Spracherkennung nicht eingerichtet“, Akku-Optimierung beendet den Dienst (Ausnahme setzen).)*

## 6. CI

*(Ergänzen: Workflow-Datei, was sie baut und testet, wo das Artefakt liegt, wie ein Release-Tag `v*` ein Release mit APK erzeugt.)*

**Doku und Diagramme** (schon eingerichtet): Der Workflow „Docs“ (`.github/workflows/docs.yml`) rendert alle `plantuml`-Blöcke der Markdown-Dateien lokal, prüft A4 hochkant und dass kein Mermaid vorkommt. Lokal dasselbe (Java, Graphviz und die `plantuml.jar` aus `tools/plantuml/plantuml.lock` nötig):

```sh
PLANTUML_JAR=/pfad/zu/plantuml.jar python3 tools/plantuml/pumldoc.py check --require-render
python3 tools/plantuml/pumldoc.py render docs/arc42/05-bausteinsicht.md --out /tmp/svg   # Vorschau als SVG
```
