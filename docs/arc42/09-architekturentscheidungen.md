# 9. Architekturentscheidungen

## ADR-001: Eigener 1-Bit-Renderer in reinem Kotlin
**Kontext**: Goldens müssen in CI ohne Emulator laufen; Android-Canvas glättet Kanten.
**Entscheidung**: Eigener Renderer mit `Bitmap1`/`Canvas1`, eigenem PNG-Dekoder und Bitmap-Schrift, nachgebaut nach `render.js`.
**Folgen**: pixelgenau, schnell, JVM-testbar. Abweichungen zur Web-UI in Einzelpixeln möglich (abgerundete Ecken); Abgleich offen (Kapitel 13).

## ADR-002: minSdk 29, targetSdk 37, compileSdk 37.1
**Kontext**: BLE mit zwei Verbindungen, Foreground-Service-Typen (ab 29), neue Bluetooth-Berechtigungen (ab 31). OkHttp 5.5 und aktuelle AndroidX verlangen compileSdk ≥ 37.1.
**Entscheidung**: minSdk 29 (Android 10), targetSdk 37, compileSdk 37.1. Für 29/30 Standort-Berechtigung (`maxSdkVersion=30`), ab 31 `BLUETOOTH_SCAN` mit `neverForLocation`.
**Folgen**: Geräte ab Android 10.

## ADR-003: Controller-Eingaben über die Activity (Variante A)
**Kontext**: Android liefert Gamepad-Ereignisse nur an das Fenster im Vordergrund; Alternativen (Accessibility-Service, Root) sind invasiv.
**Entscheidung**: `MainActivity` nimmt `dispatchKeyEvent`/`dispatchGenericMotionEvent` an, hält den Bildschirm an und darf über dem Sperrbildschirm laufen. TouchBar funktioniert auch im Hintergrund.
**Folgen**: Für Controller-Bedienung muss die App vorn sein. Prüfen im Spike (Punkt 5).

## ADR-004: BMP an beide Bügel parallel
**Kontext**: Auftrag: erst links, dann rechts, außer parallel ist erlaubt. Die EvenDemoApp sendet an beide gleichzeitig.
**Entscheidung**: parallel wie die Demo, 5 ms Paketabstand, Ende-Befehl bis zu 10 Versuche, CRC danach.
**Folgen**: halbe Übertragungszeit. Falls der Spike Probleme zeigt: auf nacheinander umstellen (eine Stelle in `G1Glasses.sendBmp`).

## ADR-005: Brillenprofil mit Seiten statt Scrollen
**Kontext**: 136 px Höhe, Bild muss komplett übertragen werden.
**Entscheidung**: Inhalt in Seiten (90 px); ←→ blättert erst Seiten, dann Karten; ↑↓ fokussiert Checklisten-Einträge (Seite folgt) bzw. blättert ohne Checkliste. Die Handy-Vorschau 400×240 folgt demselben Zustand und scrollt.
**Folgen**: eine Bedienlogik für beide Ansichten.

## ADR-006: LC3 auf dem Handy per JNI, Host-Build für Tests
**Entscheidung**: liblc3 unverändert, eigene kleine JNI-Brücke; Decoder je Aufnahme, `null`-Frame = PLC. Für Unit-Tests baut Gradle dieselben Quellen mit `cc` für den Rechner.
**Folgen**: echte Dekodierung in CI geprüft; braucht einen C-Compiler auf dem Build-Rechner (auf GitHub vorhanden).

## ADR-007: Token per Android Keystore statt EncryptedSharedPreferences
**Kontext**: EncryptedSharedPreferences ist abgekündigt.
**Entscheidung**: AES-256-GCM-Schlüssel im Keystore, Chiffrat in DataStore.
**Folgen**: Token geht bei Neuinstallation/Gerätewechsel verloren (gewollt).

## ADR-008: AGP 9 mit eingebautem Kotlin
**Entscheidung**: AGP 9.5.3, kein separates `kotlin-android`-Plugin, nur Compose- und Serialization-Plugin.
**Folgen**: aktueller Stand; Gradle 9.9 nötig.

## ADR-009: Aufnahme bleibt als Datei bis zur Quittung
**Entscheidung**: PCM direkt in `*.pcm`, nach Ende `*.ready`; Upload-Schleife arbeitet alle `*.ready` ab, setzt per `GET /rec/{id}` fort, löscht erst nach `done` = 200. Abgebrochene `*.pcm` (App beendet) werden beim Start übernommen.
**Folgen**: keine Aufnahme geht still verloren; 400/404/413 werden angezeigt und verworfen.

## ADR-010: Tile-Raster vom Server (tiles-1), eigener Renderer nur als Rückfall
**Kontext**: Der Server rendert Karten seit seiner Spec 042 je Geräteprofil als Raster aus Tile-IDs; Web, R1 und Playdate zeichnen nur noch Tiles. Der eigene Kotlin-Renderer (ADR-001) bildet `render.js` nach und kann davon abweichen.
**Entscheidung**: Die App fragt mit `X-PDC-Format: tiles-1` und setzt die gelieferten Raster mit der gebündelten Tilemap `pocket` zusammen. Fehlt der Antwortkopf (alter Server), bleibt der Weg aus Spec 001. Eigener Cursor und eigener Speicher je Format; ein Formatwechsel verbindet sofort neu.
**Folgen**: gleiches Bild wie auf `/karten/`, weniger Logik in der App; neue Glyphs brauchen ein neues APK (`tools/assets/sync-tilemap.sh`). Zwei Darstellungswege bis alle Server `tiles-1` können.

## ADR-011: Profil g1-576x136 als Client-Konstante, Seiten auch für die Basis
**Kontext**: Das Profil fehlt noch im Server; die Brille zeigt nur 8 Zeilen à 16 px. Im Vertrag scrollt nur ein Fenster, die Basis nie.
**Entscheidung**: `TileProfile.G1` = 72 × 8 Zellen, Versatz (0, 4), Fensterfläche 72 × 8 ab (0, 0). Ist ein Raster höher, scrollt es mit festen Zeilen (`fix`); ←→ blättert seitenweise, ↑↓ folgt den Fokuszielen, ohne Ziele seitenweise.
**Folgen**: eine Stelle für alle Werte; weicht der Server ab, ändert sich nur die Konstante. Jedes Blättern ist eine volle BMP-Übertragung.

## ADR-012: Kopf heben/senken steuert die Anzeige
**Kontext**: Die G1 meldet `F5 02`/`F5 03` (nicht in der Demo, vier öffentliche Quellen, Spec 002 research.md). Die Brille kann beim Kopfheben ihr eigenes Dashboard zeigen.
**Entscheidung**: Gesenkt → `0x18` und keine Übertragung; gehoben → aktuelles Bild neu senden, auch ohne Änderung. Startzustand „gehoben“, Schalter in den Einstellungen (Standard an), Winkel optional (`0x0B`, 0–60°). Während einer Aufnahme bleibt die Anzeige an.
**Folgen**: weniger Übertragungen bei gesenktem Kopf. Stimmen die Codes am Gerät nicht, bleibt alles wie vorher (nur „gehoben“).

## ADR-013: USB-Gamepad über eine eigene Sprechtaste und wählbare Belegung
**Kontext**: Ein USB-Gamepad am Handy soll Push-to-Talk sein. Android liefert es wie ein Bluetooth-Gamepad; die Busart ist keine öffentliche API.
**Entscheidung**: Logische Taste `TALK` in der `InputMachine` (drücken = `TalkStart`, loslassen = `TalkStop`), Belegung „USB-Gamepad“ mit A = `TALK`, X = „A kurz“; „Sprechtaste anlernen“ setzt eine andere Taste. Xbox-Belegung bleibt Standard.
**Folgen**: keine Erkennung nötig, Xbox-Logik unverändert; der Nutzer wählt die Belegung einmal.
