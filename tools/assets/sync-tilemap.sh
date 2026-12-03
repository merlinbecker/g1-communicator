#!/usr/bin/env bash
# Holt die Tilemap „pocket“ (Spec 042 im Server-Repo) in die gebündelten Assets der App:
#   assets/tilemap/pocket-table-8-16.png und assets/tilemap/pocket.json
#   → vendor/pocket-concierge-assets/tilemap/
# Die App lädt zur Laufzeit nichts nach; app/build.gradle.kts packt den Ordner als Assets ins APK (tilemap/…).
#
# Aufruf:
#   tools/assets/sync-tilemap.sh                  # klont das öffentliche Server-Repo (nur lesend) in ein Temp-Verzeichnis
#   tools/assets/sync-tilemap.sh <pfad-zum-klon>  # nimmt einen vorhandenen Klon
#   REF=<branch> tools/assets/sync-tilemap.sh     # anderer Stand als main
#
# Danach: Diff prüfen, Tests laufen lassen (./gradlew testDebugUnitTest), committen.
# Lizenz: Die Schriftzellen der Tilemap stammen aus der Schrift pocket-8x16 (SIL OFL 1.1, Lizenz in
# vendor/pocket-concierge-assets/fonts/LICENSE-OFL.txt); Hinweis in vendor/pocket-concierge-assets/tilemap/README.md.
set -euo pipefail

repo_url="https://github.com/merlinbecker/pocket-concierge.git"
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
dest="$root/vendor/pocket-concierge-assets/tilemap"
ref="${REF:-main}"

src="${1:-}"
tmp=""
cleanup() { if [[ -n $tmp ]]; then rm -rf "$tmp"; fi; }
trap cleanup EXIT

if [[ -z $src ]]; then
  tmp="$(mktemp -d)"
  git clone -q --depth 1 --branch "$ref" "$repo_url" "$tmp/pc"
  src="$tmp/pc"
fi

for f in assets/tilemap/pocket-table-8-16.png assets/tilemap/pocket.json; do
  if [[ ! -f "$src/$f" ]]; then echo "fehlt: $src/$f" >&2; exit 1; fi
done

commit="$(git -C "$src" rev-parse HEAD 2>/dev/null || echo unbekannt)"
mkdir -p "$dest"
cp "$src/assets/tilemap/pocket-table-8-16.png" "$dest/pocket-table-8-16.png"
cp "$src/assets/tilemap/pocket.json" "$dest/pocket.json"

# Kurze Prüfung: JSON lesbar und wie im Vertrag (Zelle 8×16, Pflichtfelder)
python3 -I - "$dest/pocket.json" <<'PY'
import json, sys
d = json.load(open(sys.argv[1], encoding="utf-8"))
assert d.get("name") == "pocket", "name != pocket"
assert d.get("cell") == [8, 16], "Zelle != 8x16"
for k in ("chars", "fonts", "glyphs", "variants", "columns", "rows", "image"):
    assert k in d, f"Feld {k} fehlt"
assert "mono" in d["variants"], "Farbvariante mono fehlt"
print(f"pocket.json Version {d.get('version')}, {len(d['glyphs'])} Glyphs, {len(d['chars'])} Zeichen")
PY

cat > "$dest/SOURCE.txt" <<TXT
Quelle: $repo_url
Commit: $commit
Dateien: assets/tilemap/pocket-table-8-16.png, assets/tilemap/pocket.json
Geholt mit: tools/assets/sync-tilemap.sh
TXT
echo "Tilemap pocket nach $dest kopiert (Commit $commit)."
