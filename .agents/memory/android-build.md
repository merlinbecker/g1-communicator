---
name: Android-Build in Replit
description: Stolpersteine beim Bauen/Testen der Android-App in der Replit-Umgebung (SDK-Versionen, AGP 9, Host-JNI-Tests, Lint)
---

- compileSdk muss 37.1 sein (`release(37){ minorApiLevel = 1 }`): okhttp 5.5 und aktuelle androidx verweigern sonst den Build. targetSdk bleibt 37.
  **Why:** Abhängigkeits-Metadaten verlangen minCompileSdk 37.1. **How to apply:** bei Versions-Updates zuerst die Platform im SDK prüfen.
- Host-Build der LC3-JNI-Bibliothek für Unit-Tests NICHT mit `-lm` linken: der Nix-cc verlinkt sonst gegen eine neuere glibc als die der JVM (UnsatisfiedLinkError GLIBC_2.43). Mathe-Symbole kommen aus dem JVM-Prozess.
- Generierte Assets unter AGP 9 nur über `androidComponents.onVariants { sources.assets.addGeneratedSourceDirectory(...) }` einhängen, sonst scheitert lintDebug an „implicit dependency“.
- Lint-Fehlalarm RestrictedApi bei `super.dispatchKeyEvent` in ComponentActivity: per @SuppressLint unterdrücken.
- Gradle-Läufe im Vordergrund werden vom Werkzeug abgeschnitten: im Hintergrund mit Log-Datei und `echo EXIT $?` starten.
- Goldens sind PBM-Regressionsbilder des Kotlin-Renderers, nicht aus render.js; neu erzeugen mit `-Pg1.updateGolden=true` und ansehen.
