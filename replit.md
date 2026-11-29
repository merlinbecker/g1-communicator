# G1 Communicator

Android-App (Kotlin) für die Even Realities G1 und den Pocket Concierge. Kein Webserver, daher kein Workflow und keine Vorschau in Replit; das Ergebnis ist ein APK.

## Regeln
- Verbindlich: docs/auftrag.md, CLAUDE.md, .specify/memory/constitution.md.
- Doku Deutsch, Code Englisch. Öffentliches Repo: keine Tokens, Hostnamen, IPs; Beispiele `https://example.ts.net`, `TOKEN_HIER`.
- Server-Repo nicht ändern, Wünsche in docs/server-wuensche.md.
- Gerätechecks nur als Checkliste (docs/abnahme/), nie als „getestet“ behaupten.

## Bauen in Replit
SDK, NDK und CMake liegen lokal unter `.toolchain/android-sdk` (gitignored):

```sh
export ANDROID_HOME=$PWD/.toolchain/android-sdk
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Lange Gradle-Läufe im Hintergrund mit Log-Datei starten. CI: .github/workflows/android.yml.
