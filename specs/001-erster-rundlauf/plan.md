# Plan 001: Erster Rundlauf

**Spec**: spec.md · **Verfassung**: 1.0.0 · **arc42**: alle Kapitel (Erstfassung)

## Technik
Kotlin 2.4, AGP 9.5 (eingebautes Kotlin), Gradle 9.9 mit Version Catalog, JDK 17, compileSdk 37.1, targetSdk 37, minSdk 29 (ADR-002). Compose Material 3, Coroutines/Flow, OkHttp 5 + okhttp-sse, kotlinx.serialization, DataStore, Android Keystore. NDK 28.2 + CMake 3.31 für liblc3.

## Struktur
| Paket | Inhalt | Android-frei |
| --- | --- | --- |
| `render` | PNG-Maske, Schrift/Tileset, 1-Bit-Canvas, RichText, CardRenderer (zwei Profile), TextFallback | ja |
| `card` | Card-Modell, nachsichtiger Parser, CardDeck (Einsortierregeln der Web-UI) | ja |
| `session` | CardSession: Fokus, Overlay, Seiten, vorgemerkt, Interaktionen | ja |
| `input` | InputMachine (A kurz/lang, Wiederholung, Taste+Achse entprellt), KeyMap | ja |
| `glasses` | G1Bmp, G1Protocol (Pakete, CRC, Ereignisse) — G1Link/G1Glasses (GATT) | teils |
| `audio` | Lc3Stream (seq, PLC), Lc3Decoder (JNI), RecordingStore/Uploader, PhoneMic | teils |
| `net` | ApiClient (REST + SSE) | ja |
| `data` | Settings (DataStore), TokenCipher (Keystore AES-GCM) | nein |
| Wurzel | Communicator (Koordination), G1Service, MainActivity, G1App | nein |
| `ui` | Compose-Bildschirme | nein |

## Entscheidungen
ADR-001 bis ADR-009 in docs/arc42/09-architekturentscheidungen.md.

## Prüfung
- Unit-Tests (JVM): Parser, Deck, Session, Renderer-Goldens (PBM), BMP-Kopf gegen Demo-Bild, Protokoll/CRC, InputMachine, Lc3Stream, echte LC3-Dekodierung (Host-Build der JNI-Bibliothek), ApiClient/Uploader gegen MockWebServer.
- Lint und `assembleDebug` in CI.
- Gerät: docs/abnahme/.
