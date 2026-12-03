# Recherche 002: Kopf-Ereignisse der G1 und Vertrag `tiles-1`

Stand 2026-12-03. Nur öffentliche Quellen, nur gelesen. Was hier steht, ist **am Gerät zu prüfen** ([docs/abnahme/rundlauf-2.md](../../docs/abnahme/rundlauf-2.md)).

## Kopf heben / senken (`0xF5 0x02` / `0xF5 0x03`)

Bestätigt von vier unabhängigen Quellen, keine widerspricht. Die offizielle EvenDemoApp (README, `lib/ble_manager.dart`) nennt die beiden Codes **nicht**; die Python-Bibliothek `even_glasses` auch nicht.

| Quelle | Datei | Fundstelle |
| --- | --- | --- |
| MentraOS | [`mobile/modules/bluetooth-sdk/android/src/main/java/com/mentra/bluetoothsdk/sgcs/G1.kt`](https://github.com/Mentra-Community/MentraOS/blob/main/mobile/modules/bluetooth-sdk/android/src/main/java/com/mentra/bluetoothsdk/sgcs/G1.kt) | Kommentar `// HEAD UP MOVEMENTS`, Bedingung `0xF5` und `0x02` → „HEAD UP MOVEMENT DETECTED“, `0x03` → „HEAD DOWN MOVEMENT DETECTED“; ausgewertet nur vom rechten Bügel (`deviceName.contains("R_")`) |
| G1BLEManager (Swift) | [`Sources/G1BLEManager/G1BLEManager.swift`](https://github.com/new299/G1BLEManager/blob/main/Sources/G1BLEManager/G1BLEManager.swift) | `case 245: //0xF5` → `case 2: headUp()`, `case 3: headDown()` |
| keyer | [`src/g1.cpp`](https://github.com/mafik/keyer/blob/main/src/g1.cpp) | `case 0x02: callbacks.OnHeadUp`, `case 0x03: callbacks.OnHeadStraight` |
| AGiXT mobile | [`Even Realities G1 BLE Protocol.txt`](https://github.com/AGiXT/mobile) | Tabelle „State Change (0xF5)“: `F5 02 Head Up`, `F5 03 Head Down` |

## Winkel für „Kopf gehoben“ (`0x0B <winkel> 0x01`)

- MentraOS `G1.kt`, `sendHeadUpAngleCommand`: Winkel auf 0–60 begrenzt, drittes Byte „Level (fixed at 0x01)“.
- even_glasses [`even_glasses/utils.py`](https://github.com/emingenc/even_glasses/blob/main/even_glasses/utils.py) `construct_headup_angle` (Fehler außerhalb 0–60), `models.py` `HEADUP_ANGLE = 0x0B`.
- keyer `G1::HeadUpAngle(int angle_0_to_60)`; AGiXT: an den **rechten** Bügel, Antwort `0B C9` (ok) bzw. `0B CA`.

## Eigenes Dashboard der Brille

Laut AGiXT stellt die offizielle App die „Aktion bei Kopf heben“ mit `0x08 06 00 xx 03 00` (Dashboard) bzw. `… 03 02` (nichts) ein; die Firmware-Analyse JohnRThomas/Even-G1-Firmware nennt `BLE_CMD_HEAD_UP_ACTION_SET = 0x08`. Die Ereignisse `F5 02/03` kommen zusätzlich. Folge für die App: Beim Kopfheben überträgt sie das Bild neu, damit es das Dashboard überdeckt. Die Einstellung `0x08` setzt die App **nicht** (nicht nötig, Wirkung unbekannt). Am Gerät zu prüfen: Flackert das Dashboard kurz?

## Weitere `0xF5`-Codes (nur zur Einordnung, nicht genutzt)

`06/07` aufgesetzt/abgenommen (nur mit Trageerkennung `0x27 01`; MentraOS liest sie anders), `08`/`0B` Etui offen/zu, `0E`/`0F` Etui laden/Akku, `1E/1F` Dashboard auf/zu, `20` Doppeltipp im Übersetzungsmodus. Quellen: keyer, AGiXT, MentraOS.

## Vertrag `tiles-1` (Server, nur gelesen)

- `specs/042-tilemap-raster/contracts/tile-raster.md`: Tile-ID (Bit 12 = invertiert, Zell-ID 0 = leer), Raster `{v,w,h,t,f,st,fix}`, Fokusziele mit `a` bzw. `close`, Vormerkung `p`, Formatweiche `X-PDC-Format`, Hüllen `{id,key,job,ansicht,r}`, `bestand`.
- `server/tileraster/grid.py`: Profile `playdate-400x240`, `r1-240x282`, `picpak-400x300`; `g1-576x136` noch nicht auf `main` (Annahme in spec.md).
- `server/web/tiles.js` und `clients/r1/app.js`: Lage von Fenstern (mittig), Scrollen mit `fix`, Schritt mit ↑↓, Einsortieren, `bestand`, `close`, 410.
- `specs/023-kartenverteiler/contracts/geraete-api.md`: Kopplung `POST /geraet/v1/kopplung` → `{kopplung, code, ablauf, intervall}`, `POST /geraet/v1/kopplung/abholen` → `202`/`200 {schluessel, geraet, name}`/`410`; SSE-Ereignisse `card`, `entfernt`, `bestand`.
- `karten/pocket_karten/core.py` `pairing_start`: unbekannte Art wird `playdate`.
