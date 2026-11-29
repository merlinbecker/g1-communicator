# 2. Randbedingungen

| Bereich | Vorgabe |
| --- | --- |
| Sprache | Kotlin; Doku Deutsch, Bezeichner Englisch |
| UI | Jetpack Compose, Material 3, schlicht |
| Build | Gradle Kotlin DSL, Version Catalog, AGP aktuell stabil (9.5), JDK 17 |
| SDK | minSdk 29, targetSdk 37, compileSdk 37.1 (ADR-002) |
| Nativ | NDK 28.2 und CMake 3.31 für liblc3 |
| Netz | OkHttp 5 inkl. SSE, kotlinx.serialization |
| Hintergrund | Foreground Service `connectedDevice` (+ `microphone` bei Handy-Aufnahme) |
| Speicher | DataStore; Token per Android Keystore (AES-GCM) |
| Server | nur Geräte-API des Pocket Concierge, nur im Tailnet (Tailscale-App nötig) |
| Repo | öffentlich, MIT; keine persönlichen Daten |
| Lizenzen | EvenDemoApp BSD-2, liblc3 Apache-2.0, Schrift OFL 1.1 |
| Arbeitsumgebung | Der Bau-Agent hat keine Brille, keinen Controller, kein Handy: Gerätechecks in `docs/abnahme/` |
