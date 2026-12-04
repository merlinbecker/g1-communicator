# Tilemaps (Kopie aus dem Server-Repo)

| Datei | Inhalt | Herkunft |
| --- | --- | --- |
| `std-table-16-16.png`, `std.json` | Tileset `std` (Spec 001, Renderer für Karten-JSON) | `assets/tilemap/` im Server-Repo, Stand 2026-11-29 |
| `pocket-table-8-16.png`, `pocket.json` | Tilemap `pocket` für das Format `tiles-1` (Server-Spec 042): 8×16-Zellen, 50 je Zeile, 15 Zeilen; Schrift, Icons, Linien, große Ziffern | `assets/tilemap/` im Server-Repo, geholt mit `tools/assets/sync-tilemap.sh`, Commit in `SOURCE.txt` |

`pocket.json` nie von Hand ändern; neue Fassung nur mit dem Skript holen. Kein Code schreibt Zell-IDs fest, alles kommt aus `pocket.json` (Vertrag `specs/042-tilemap-raster/contracts/tile-raster.md` im Server-Repo).

## Lizenz

Die Schriftzellen der Tilemap `pocket` (Bereiche „Schrift normal“ und „Schrift fett“) stammen aus der Bitmap-Schrift `pocket-8x16`. Sie steht unter der **SIL Open Font License 1.1**, Lizenztext und Herkunft in [`../fonts/LICENSE-OFL.txt`](../fonts/LICENSE-OFL.txt) und [`../fonts/README.md`](../fonts/README.md). Der reservierte Name der Ausgangsschrift wird nicht verwendet. Die übrigen Zellen (Icons, Linien, Rahmen, Ziffern) stammen wie das Tileset `std` aus dem Pocket Concierge desselben Eigentümers; sie stehen dort unter der MIT-Lizenz (Copyright (c) 2026 Merlin Becker, `LICENSE` im Server-Repo). Die App zeigt die OFL im Lizenz-Bildschirm.
