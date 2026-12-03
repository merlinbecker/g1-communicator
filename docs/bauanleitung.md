# Bauanleitung

> **Status:** Ausgefüllt am 2026-11-29, ergänzt am 2026-12-03 (Spec 002: Kopplung mit Gerätecode, Tile-Karten, Kopfbewegung, USB-Gamepad). Weg B (Kommandozeile) ist in einer Linux-Umgebung von vorn geprüft: `assembleDebug`, `testDebugUnitTest` und `lintDebug` laufen durch. Weg A und die Einrichtung am Handy (Abschnitt 3) sind beschrieben, aber noch **nicht am Gerät geprüft** (siehe `docs/abnahme/`). Zielgruppe: ein Mensch ohne Android-Erfahrung.

## 0. Zwei Wege

| Weg | Für wen | Aufwand |
| --- | --- | --- |
| **A: Fertiges APK aus GitHub Actions** | Nutzer, der die App nur installieren will | Kein Build nötig |
| **B: Selbst bauen** | Entwickler | Android Studio bzw. Kommandozeile |

## 1. Weg A: APK aus GitHub laden und installieren

1. Im Repo auf **Actions** gehen, links „Android build“ wählen und den neuesten Lauf mit grünem Haken öffnen. Für eine feste Version stattdessen unter **Releases** das APK der gewünschten Version laden (entsteht bei jedem Tag `v*`, z. B. `v0.1.0`).
2. Unten bei **Artifacts** auf **g1-communicator-debug-apk** klicken. GitHub lädt eine ZIP-Datei; darin liegt `g1-communicator-debug.apk`. Artefakte werden 30 Tage aufbewahrt, danach den Lauf neu starten oder ein Release nehmen. Zum Laden muss man bei GitHub angemeldet sein.
   - **Debug-Signatur:** Das APK ist mit einem Debug-Schlüssel signiert, den GitHub für den Lauf erzeugt. Android installiert ein Update nur über eine App mit derselben Signatur. Meldet Android „App nicht installiert“ oder „Paket steht in Konflikt“, die alte App zuerst deinstallieren (Einstellungen und Brillenpaar gehen dabei verloren, Token neu eintippen).
3. APK aufs Handy bringen: per USB-Kabel in den Ordner „Download“ kopieren, über einen Cloud-Speicher, oder die Actions-Seite direkt im Handy-Browser öffnen und dort laden (die ZIP-Datei dann in der App „Dateien“ entpacken).
4. Installation aus unbekannten Quellen erlauben. Android fragt beim ersten Antippen der APK-Datei selbst danach:
   - **Android 10–15:** Hinweis „Aus Sicherheitsgründen … nicht erlaubt“ → **Einstellungen** → Schalter **„Dieser Quelle vertrauen“** bzw. **„Von dieser Quelle zulassen“** für die App, mit der die Datei geöffnet wird (z. B. „Dateien“ oder „Chrome“) → zurück.
   - Von Hand: Einstellungen → Apps → (Dateien-App bzw. Browser) → **Unbekannte Apps installieren** → erlauben. Bei Samsung: Einstellungen → Apps → ⋮ → Spezieller Zugriff → Unbekannte Apps installieren.
   - Google Play Protect kann warnen („Unbekannte App“): **Trotzdem installieren** bzw. „Details“ → „Trotzdem installieren“.
5. APK antippen und **Installieren**.
6. Alternativ per USB mit `adb` (Android Debug Bridge, ein Kommandozeilenwerkzeug von Google):
   - „SDK Platform Tools“ von <https://developer.android.com/tools/releases/platform-tools> laden und entpacken.
   - USB-Debugging am Handy einschalten (Abschnitt 2.3), Handy per Kabel verbinden, auf dem Handy „USB-Debugging zulassen“ bestätigen.
   - Im entpackten Ordner: `./adb install -r g1-communicator-debug.apk` (Windows: `adb.exe install -r …`). `-r` ersetzt eine vorhandene Version.

## 2. Weg B: Selbst bauen

### 2.1 Voraussetzungen

Geprüfte Versionen:

| Werkzeug | Version | Hinweis |
| --- | --- | --- |
| JDK | 17 (z. B. Temurin 17) | `java -version` muss 17 zeigen |
| Android SDK Platform | `android-37.1` (compileSdk 37.1) | targetSdk 37, minSdk 29 |
| Android SDK Build-Tools | 36.1.0 | lädt AGP sonst selbst |
| Android NDK | 28.2.13676358 | für liblc3 |
| CMake | 3.31.6 | aus dem SDK Manager |
| Gradle | 9.9.3 | kommt über den Wrapper `./gradlew`, nichts installieren |
| Android Gradle Plugin | 9.5.3 | über Gradle |
| C-Compiler `cc` (gcc oder clang) | beliebig aktuell | nur für die Unit-Tests der LC3-Dekodierung; Linux: Paket `build-essential`, macOS: `xcode-select --install`. Windows: WSL nutzen |
| Git | beliebig | |

Optional **Android Studio** (aktuelle stabile Version): bringt JDK, SDK, NDK und CMake mit. Unter *Settings → Languages & Frameworks → Android SDK* auf **SDK Platforms** „Android 37.1“ und auf **SDK Tools** „NDK (Side by side)“ 28.2.13676358 und „CMake“ 3.31.6 anhaken (dazu „Show Package Details“ einschalten).

Ohne Android Studio, nur Kommandozeile:

```sh
# "Command line tools only" von https://developer.android.com/studio#command-tools laden
export ANDROID_HOME=$HOME/android-sdk
mkdir -p $ANDROID_HOME/cmdline-tools
unzip commandlinetools-*.zip -d $ANDROID_HOME/cmdline-tools
mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$PATH
yes | sdkmanager --licenses
sdkmanager "platforms;android-37.1" "build-tools;36.1.0" "ndk;28.2.13676358" "cmake;3.31.6"
```

### 2.2 Holen und bauen

```sh
git clone https://github.com/merlinbecker/g1-communicator.git
cd g1-communicator
./gradlew assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # Unit-Tests (Bericht: app/build/reports/tests/testDebugUnitTest/index.html)
./gradlew lintDebug            # Lint (Bericht: app/build/reports/lint-results-debug.html)
```

Gradle muss das SDK finden. Entweder die Umgebungsvariable setzen (`export ANDROID_HOME=$HOME/android-sdk`, am besten in `~/.bashrc`) oder im Projektordner eine Datei `local.properties` anlegen (wird nicht eingecheckt):

```properties
sdk.dir=/home/NAME/android-sdk
```

Android Studio legt `local.properties` beim Öffnen des Projekts selbst an.

Golden-Bilder des Renderers neu erzeugen (nur nach gewollten Änderungen an der Darstellung, Bilder danach ansehen):

```sh
./gradlew testDebugUnitTest -Pg1.updateGolden=true
```

**Tilemap `pocket` und Tile-Goldens** (Format `tiles-1`, Spec 002). Die Tilemap liegt gebündelt unter `vendor/pocket-concierge-assets/tilemap/` und kommt ins APK; die App lädt nichts nach. Neue Fassung aus dem Server-Repo holen (klont nur lesend, Python 3 nötig), danach die Referenzbilder neu erzeugen und die Tests laufen lassen:

```sh
tools/assets/sync-tilemap.sh                 # oder: tools/assets/sync-tilemap.sh <pfad-zu-einem-klon>
python3 -I tools/assets/tile_goldens.py      # Testraster und Referenzbilder (unabhängig vom Kotlin-Code)
./gradlew testDebugUnitTest
```

**Typische Fehler**

| Meldung | Lösung |
| --- | --- |
| `SDK location not found` | `ANDROID_HOME` setzen oder `local.properties` anlegen |
| `Dependency … requires … compileSdk 37.1` / `Failed to find target android-37.1` | Platform `android-37.1` installieren |
| `NDK … not configured` / `CMake '3.31.6' was not found` | NDK 28.2.13676358 und CMake 3.31.6 installieren |
| `Unsupported class file major version` bzw. `requires Java 17` | JDK 17 nutzen (`JAVA_HOME` darauf setzen) |
| Task `hostLc3` scheitert: `cc: not found` | C-Compiler installieren (siehe 2.1); betrifft nur die Unit-Tests |
| `UnsatisfiedLinkError … libg1lc3` in Tests | `./gradlew clean testDebugUnitTest` |

### 2.3 Auf das Handy

USB-Debugging einschalten (einmalig):
1. Einstellungen → **Telefoninfo** (bzw. „Über das Telefon“) → **Softwareinformationen** → 7× auf **Build-Nummer** tippen, bis „Sie sind jetzt Entwickler“ erscheint.
2. Einstellungen → System → **Entwickleroptionen** → **USB-Debugging** einschalten.
3. Handy per USB verbinden, auf dem Handy „USB-Debugging zulassen“ bestätigen.

```sh
adb devices                    # Gerät muss als "device" erscheinen, nicht "unauthorized"
./gradlew installDebug
```

## 3. Einrichten (beide Wege)

### 3.1 Tailscale auf dem Handy
1. Tailscale-App aus dem Play Store installieren.
2. Mit demselben Konto anmelden wie der Pocket-Concierge-Server.
3. Prüfen: Im Handy-Browser `https://<maschine>.<tailnet>.ts.net/health` öffnen (Beispiel: `https://example.ts.net/health`). Es muss `{"ok":true,…}` erscheinen.

### 3.2 App mit dem Server verbinden
1. App öffnen. Beim ersten Start fragt Android nach Berechtigungen: **Geräte in der Nähe** (Bluetooth), **Mikrofon** und **Benachrichtigungen** erlauben. Fehlt eine, zeigt die App oben „Berechtigungen“.
2. **Einstellungen** öffnen.
3. **Server-Adresse:** `https://<maschine>.<tailnet>.ts.net` (ohne Pfad, nur `https://`).
4. **Koppeln mit Gerätecode (empfohlen, Server mit Kartenverteiler):**
   1. **Mit Gerätecode koppeln** tippen. Die App zeigt groß einen Code mit 8 Zeichen (Beispiel: `ABCD 2345`), gültig 10 Minuten.
   2. Am Rechner im Tailnet die Seite `/karten/` des Servers öffnen (z. B. `https://example.ts.net/karten/`) → **Gerät anmelden** → **Gerät zeigt einen Code** → Code eingeben, Name z. B. „G1“.
   3. Binnen weniger Sekunden meldet die App „Gekoppelt“. Sie hat ihren eigenen Geräteschlüssel (`pkd_…`) abgeholt und verschlüsselt gespeichert; er erscheint nirgends. Die Verbindung startet von selbst.
   4. Meldungen: „Code abgelaufen“ → erneut koppeln. „Server kennt die Kopplung nicht (404)“ → Adresse prüfen. „Zu viele Kopplungen (429)“ → später erneut.
5. **Oder von Hand:** Feld **Geräteschlüssel bzw. Token**: einen Schlüssel `pkd_…` (auf `/karten/` „Gerät mit Schlüssel“) oder das alte gemeinsame Token (`PDC_TOKEN` in `/etc/pocket-concierge/server.env`). Nur in die App eintippen, nie in Chats oder Dateien kopieren. Die App speichert ihn verschlüsselt; das Feld bleibt danach leer („gespeichert, leer lassen = behalten“).
6. **Speichern**, dann **Verbindung prüfen**: muss Server und Spracherkennung als bereit melden. Steht dort „Spracherkennung auf dem Server nicht eingerichtet“, gehen nur Text und Auswahl.
7. **Format:** Kann der Server Tile-Karten (`tiles-1`), zeigt die Startseite „Tile-Karten (tiles-1)“ unter der Vorschau. Die Karten sehen dann aus wie in der Vorschau auf `/karten/`. Sonst zeichnet die App die Karten selbst wie bisher.

### 3.3 Brille koppeln
1. Die offizielle **Even-App** beenden (in Android: Einstellungen → Apps → Even → **Beenden erzwingen**) bzw. dort die Brille trennen. Jeder Bügel nimmt nur eine Verbindung an.
2. Brille aus dem Etui nehmen und einschalten. **Nicht** in den Android-Bluetooth-Einstellungen koppeln, das macht die App selbst.
3. App → **Einstellungen** → **Brille suchen**. Nach einigen Sekunden erscheint ein Eintrag wie „Kanal 12: L R“; nur vollständige Paare (links und rechts gefunden) sind wählbar.
4. Paar antippen → **Verbinden**. Der Status auf der Startseite zeigt „Brille: links verbunden, rechts verbunden“. Die App merkt sich das Paar und verbindet beim nächsten Start selbst.
5. Die aktuelle Karte erscheint auf der Brille. Erscheint sie invertiert oder gar nicht: Einstellungen → Anzeige auf der Brille → **Text (Rückfall)** und die Beobachtung in `docs/spike.md` notieren.

### 3.4 Controller koppeln
1. Am Xbox-Controller die Pairing-Taste oben halten, bis das Logo schnell blinkt.
2. Android → Einstellungen → Bluetooth → neues Gerät → „Xbox Wireless Controller“.
3. In der App → **Controller testen**: jede Taste einmal drücken; jede Eingabe erscheint in der Liste. Sind A und B vertauscht: Einstellungen → Controller-Belegung → **A/B getauscht**.
4. Controller-Tasten wirken nur, solange die App im Vordergrund ist. Die App hält dazu den Bildschirm an und läuft auch über dem Sperrbildschirm.

### 3.4a USB-Gamepad als Sprechtaste
1. Ein normales USB-Gamepad mit einem **USB-OTG-Adapter** (USB-C auf USB-A) ans Handy stecken. Android erkennt es ohne Kopplung.
2. App → **Einstellungen** → Controller-Belegung → **USB-Gamepad (A = Sprechen)**.
3. **A halten** = Aufnahme läuft sofort, **loslassen** = Ende und Upload. **X** = Aktion (wie „A kurz“ beim Xbox-Controller), **B** = zurück, Steuerkreuz wie gewohnt.
4. Andere Taste zum Sprechen: **Sprechtaste anlernen** tippen und die gewünschte Taste am Gamepad drücken.
5. In **Controller testen** prüfen, dass Drücken und Loslassen ankommen. Auch hier gilt: nur mit der App im Vordergrund.

### 3.4b Kopf heben und senken
1. Einstellungen → Kopfbewegung → **Kopf heben zeigt die Karte, Kopf senken blendet sie aus** (Standard an).
2. Kopf heben: die Brille zeigt die Tageskarte (bzw. ein offenes Fenster). Kopf senken: die Anzeige geht aus. Während einer Aufnahme bleibt sie an.
3. Optional **Winkel** (0–60°) eintragen und **Setzen**: ab diesem Winkel gilt der Kopf als gehoben. Leer lassen = die Brille behält ihre Einstellung.
4. Zeigt die Brille beim Kopfheben kurz ihr eigenes Dashboard oder reagiert nicht: Schalter aus und die Beobachtung in `docs/abnahme/rundlauf-2.md` notieren.

### 3.5 Akku-Optimierung ausnehmen
Damit Android den Dienst nicht beendet: Einstellungen → Apps → G1 Communicator → **Akku** → **Nicht eingeschränkt** (bzw. „Akkuverbrauch → Uneingeschränkt“). Die Benachrichtigung „G1 Communicator“ muss sichtbar bleiben.

### 3.6 Erste Karte
1. Den Concierge bitten, eine Testkarte zu schicken, oder in der App unten im Feld „Text an den Concierge“ eingeben: `Zeig mir meine To-dos` → **Senden**.
2. Die Karte erscheint in der Vorschau und auf der Brille. Über „Brille 576×136“ / „Karte 400×240“ wechselt die Vorschau zwischen Brillen- und Web-Ansicht.
3. A drücken: Aktionen erscheinen. ↓, A: Auswahl gesendet.

## 4. Bedienung (Kurzreferenz)

| Taste | Funktion |
| --- | --- |
| Steuerkreuz ↑↓ | Eintrag fokussieren bzw. im Overlay wählen; ohne Checkliste blättern; halten = wiederholen |
| Steuerkreuz ←→ | Blättern: erst Seiten der Karte (Brille zeigt „S1/2“), dann Karten |
| A kurz | Aktionen öffnen bzw. bestätigen; im Ruhemodus: aufwachen |
| A halten (ab 250 ms) | Sprechen, bis zum Loslassen, höchstens 30 s (ab 25 s „gleich Ende“) |
| B | Zurück bzw. Overlay schließen |
| TouchBar Tipp links/rechts | ↑ / ↓ |
| TouchBar Doppeltipp | B |
| TouchBar links lang | Sprechen (Ende durch Loslassen) |
| Handy | dieselben Tasten unter der Vorschau; Tippen in die Vorschau wählt Eintrag bzw. Aktion |
| USB-Gamepad (Belegung „USB-Gamepad“) | A halten = Sprechen sofort, loslassen = senden; X = Aktion; B, Steuerkreuz wie oben |
| Kopf heben / senken | Karte zeigen / Anzeige aus (abschaltbar) |

Bei **Tile-Karten** (`tiles-1`) gibt es kein Aktionen-Overlay: A auf einem To-do hakt direkt ab (sofort „vorgemerkt“), noch einmal A macht es wieder offen; in einem Fenster schickt A die gewählte Antwort, B schließt es. Ist eine Karte höher als die Brille, blättert ←→ seitenweise (Status „S1/2“), ↑↓ bzw. Tipp links/rechts gehen von Eintrag zu Eintrag und blättern mit. Tippen in die Vorschau wirkt wie A.

## 5. Fehlerbehebung

| Anzeige / Problem | Ursache | Lösung |
| --- | --- | --- |
| „Server nicht erreichbar (Tailscale an?)“ | Tailscale aus oder anderes Konto | Tailscale-App öffnen, verbinden; Test aus 3.1 |
| „Token falsch (401)“ | Token falsch eingetippt | Token neu eingeben, Speichern |
| „Kein Zugang … (403)“ | Tailscale-Konto nicht freigegeben | mit dem freigegebenen Konto anmelden |
| Fehler 5xx | Server-Problem | später erneut; Betreiber fragen |
| Nur ein Bügel verbunden | Bügel außer Reichweite, im Etui oder von der Even-App belegt | Even-App beenden, Brille aus dem Etui, Trennen → Verbinden |
| Brille nicht gefunden | Bluetooth oder Berechtigung „Geräte in der Nähe“ fehlt | Bluetooth einschalten, Berechtigung erlauben, erneut suchen |
| Controller-Tasten kommen nicht an | App nicht im Vordergrund, oder Controller anders belegt | App öffnen; „Controller testen“ prüfen; ggf. A/B tauschen |
| „Spracherkennung auf dem Server nicht eingerichtet“ | `PDC_STT` am Server nicht gesetzt | Server-Betreiber; bis dahin Text und Auswahl nutzen |
| „Zu kurz“ | A kürzer als 0,5 s gesprochen | länger halten |
| „Karte nicht mehr aktuell“ | Karte auf dem Server gelöscht (410) | nichts tun, die aktuelle Fassung kommt von selbst |
| Brille bleibt dunkel | Kopf gilt als gesenkt | Kopf heben oder Einstellungen → Kopfbewegung aus |
| Gamepad-Taste spricht nicht | Belegung „Standard (Xbox)“ aktiv | Belegung „USB-Gamepad“ wählen bzw. Sprechtaste anlernen |
| „Aufnahme wartet auf Netz“ | kein Netz | kommt automatisch an, sobald der Server erreichbar ist |
| Karten kommen nur verspätet | Akku-Optimierung beendet den Dienst | Abschnitt 3.5 |
| Bild auf der Brille invertiert/leer | BMP-Annahme passt nicht | Anzeige „Text (Rückfall)“, in `docs/spike.md` melden |

Logs für Fehlermeldungen (enthalten nie das Token): `adb logcat -s G1Link G1Glasses Communicator G1Service`.

## 6. CI

- Datei: `.github/workflows/android.yml`, Name „Android build“.
- Läuft bei jedem Push auf `main`, bei Pull Requests, bei Tags `v*` und von Hand („Run workflow“).
- Schritte: JDK 17, Android SDK mit Platform 37.1, Build-Tools 36.1.0, NDK 28.2.13676358, CMake 3.31.6, dann `./gradlew assembleDebug testDebugUnitTest lintDebug`.
- Ergebnisse: Artefakt **g1-communicator-debug-apk** (30 Tage) und **berichte** (Test- und Lint-Bericht, 14 Tage), unten auf der Seite des Laufs.
- **Release:** Ein Tag `v*` erzeugt nach grünem Build ein GitHub-Release mit dem APK:

```sh
git tag v0.1.0
git push origin v0.1.0
```

Vorher `versionName`/`versionCode` in `app/build.gradle.kts` erhöhen.

**Doku und Diagramme** (schon eingerichtet): Der Workflow „Docs“ (`.github/workflows/docs.yml`) rendert alle `plantuml`-Blöcke der Markdown-Dateien lokal, prüft A4 hochkant und dass kein Mermaid vorkommt. Lokal dasselbe (Java, Graphviz und die `plantuml.jar` aus `tools/plantuml/plantuml.lock` nötig):

```sh
PLANTUML_JAR=/pfad/zu/plantuml.jar python3 tools/plantuml/pumldoc.py check --require-render
python3 tools/plantuml/pumldoc.py render docs/arc42/05-bausteinsicht.md --out /tmp/svg   # Vorschau als SVG
```
