#!/usr/bin/env python3
"""Testfälle und Referenzbilder für den Tile-Zusammensetzer (Spec 002), unabhängig vom Kotlin-Code.

Baut aus vendor/pocket-concierge-assets/tilemap/pocket.json Testraster (Zell-IDs nur aus der JSON, nie fest),
schreibt sie nach app/src/test/resources/tiles/ und setzt sie hier in Python ein zweites Mal zusammen
(Profil g1-576x136: 72 × 8 Zellen à 8×16, Versatz (0, 4), Bild 576×136; Regeln wie server/web/tiles.js mit
Seiten auch für die Basis). Ergebnis: app/src/test/resources/golden/tiles_<fall>.pbm (P4, 1 = Tinte = leuchtet).

Der Kotlin-Test TileComposerGoldenTest vergleicht seine Bilder byte-genau mit diesen Dateien. Nur Standardbibliothek.

Aufruf (im Repo-Wurzelverzeichnis): python3 -I tools/assets/tile_goldens.py
"""
import json
import struct
import sys
import unicodedata
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TILEMAP = ROOT / "vendor/pocket-concierge-assets/tilemap"
OUT_TILES = ROOT / "app/src/test/resources/tiles"
OUT_GOLDEN = ROOT / "app/src/test/resources/golden"

# Profil g1-576x136 (wie TileProfile.G1)
W, H, COLS, ROWS, OX, OY = 576, 136, 72, 8, 0, 4
WIN = (0, 0, 72, 8)
CW, CH = 8, 16


# ---------------------------------------------------------------- PNG (nur was die Tilemap braucht)

def png_mask(path):
    b = path.read_bytes()
    assert b[:8] == b"\x89PNG\r\n\x1a\n"
    pos, idat, trns = 8, b"", None
    while pos < len(b):
        n = struct.unpack(">I", b[pos:pos + 4])[0]
        t, d = b[pos + 4:pos + 8], b[pos + 8:pos + 8 + n]
        if t == b"IHDR":
            w, h, depth, ctype, _, _, inter = struct.unpack(">IIBBBBB", d)
        elif t == b"tRNS":
            trns = d
        elif t == b"IDAT":
            idat += d
        pos += 12 + n
    assert ctype == 0 and inter == 0 and depth in (1, 2, 4, 8), "nur Graustufen ohne Interlace"
    stride = (w * depth + 7) // 8
    raw = zlib.decompress(idat)
    rows, prev = [], bytearray(stride)
    for y in range(h):
        f, line = raw[y * (stride + 1)], bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - 1] if i >= 1 else 0
            up = prev[i]
            c = prev[i - 1] if i >= 1 else 0
            if f == 1: line[i] = (line[i] + a) & 255
            elif f == 2: line[i] = (line[i] + up) & 255
            elif f == 3: line[i] = (line[i] + (a + up) // 2) & 255
            elif f == 4:
                p = a + up - c
                pa, pb, pc = abs(p - a), abs(p - up), abs(p - c)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else up if pb <= pc else c)) & 255
        rows.append(line)
        prev = line
    maxv = (1 << depth) - 1
    tv = struct.unpack(">H", trns[:2])[0] if trns else None
    mask = []
    for y in range(h):
        for x in range(w):
            bit = x * depth
            v = (rows[y][bit // 8] >> (8 - depth - bit % 8)) & maxv
            g = v * 255 // maxv
            alpha = 0 if tv is not None and v == tv else 255
            mask.append(alpha >= 128 and g < 128)
    return w, h, mask


# ---------------------------------------------------------------- Tilemap

meta = json.loads((TILEMAP / "pocket.json").read_text(encoding="utf-8"))
IW, IH, MASK = png_mask(TILEMAP / meta["image"])
CHARS = list(meta["chars"])
TCOLS, TROWS = meta["columns"], meta["rows"]


def ink(n, px, py):
    if n <= 0 or n > TCOLS * TROWS:
        return False
    x, y = (n - 1) % TCOLS * CW + px, (n - 1) // TCOLS * CH + py
    return x < IW and y < IH and MASK[y * IW + x]


def text(s, bold=False):
    base = meta["fonts"]["bold" if bold else "regular"]
    out = []
    for ch in s:
        i = CHARS.index(ch) if ch in CHARS else -1
        if i < 0:
            plain = unicodedata.normalize("NFD", ch)[0]
            i = CHARS.index(plain) if plain in CHARS else CHARS.index("�")
        out.append(base + i)
    return out


def glyph(name):
    return meta["glyphs"][name]


def fit(s, n):
    return s if len(s) <= n else ("" if n <= 0 else s[:n - 1] + "…")


# ---------------------------------------------------------------- Testraster bauen

class R:
    def __init__(self, w, h):
        self.w, self.h, self.t, self.f, self.st, self.fix = w, h, [0] * (w * h), [], None, None

    def put(self, x, y, cell, inv=False):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.t[y * self.w + x] = (cell & 0x0FFF) | (0x1000 if inv else 0)

    def text(self, x, y, s, bold=False, inv=False):
        for i, c in enumerate(text(s, bold)):
            self.put(x + i, y, c, inv)

    def glyph(self, x, y, name, inv=False):
        for r, row in enumerate(glyph(name)):
            for c, cell in enumerate(row):
                self.put(x + c, y + r, cell, inv)

    def fill(self, x, y, w, h):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.put(xx, yy, 0, True)

    def wire(self):
        o = {"v": 1, "w": self.w, "h": self.h, "t": self.t}
        if self.f: o["f"] = self.f
        if self.st: o["st"] = self.st
        if self.fix: o["fix"] = self.fix
        return o


def todo(r, y, item, label, done=False):
    r.glyph(1, y, "box-done" if done else "box-open")
    r.text(4, y, label)
    box = glyph("box-pending")[0]
    r.f.append({"y": y, "x": 0, "w": r.w, "a": {"action": "uncheck" if done else "check", "item": item},
                "p": [[1, y, box[0]], [2, y, box[1]]]})


def basis():
    r = R(72, 8)
    r.fill(0, 0, 72, 1)
    r.glyph(1, 0, "info", inv=True)
    r.text(4, 0, "Heute · Mittwoch 3.12.", bold=True, inv=True)
    for x in range(72):
        r.glyph(x, 1, "rule-mid")
    r.glyph(1, 2, "now")
    r.text(4, 2, "Gerade dran: Testkarte prüfen")
    todo(r, 3, "t1", "Funkschlüssel suchen")
    todo(r, 4, "t2", "Kaffee kaufen (ÄÖÜ ß)", done=True)
    todo(r, 5, "t3", "Rückruf beim Beispielverein")
    r.st = [7, 1, 70]
    return r


def fenster():
    r = R(40, 5)
    for x in range(1, 39):
        r.glyph(x, 0, "frame-t"); r.glyph(x, 4, "frame-b")
    for y in range(1, 4):
        r.glyph(0, y, "frame-l"); r.glyph(39, y, "frame-r")
    r.glyph(0, 0, "frame-tl"); r.glyph(39, 0, "frame-tr"); r.glyph(0, 4, "frame-bl"); r.glyph(39, 4, "frame-br")
    r.text(2, 1, "Antwort vom Concierge", bold=True)
    r.text(3, 2, "Ok, mach ich")
    r.text(3, 3, "Zurück")
    r.f.append({"y": 2, "x": 1, "w": 38, "a": {"action": "choose", "value": "ok"}})
    r.f.append({"y": 3, "x": 1, "w": 38, "close": True})
    return r


def lang():
    r = R(72, 14)
    r.text(1, 0, "Lange Liste", bold=True)
    for i in range(12):
        todo(r, 1 + i, f"l{i}", f"Eintrag {i + 1}")
    r.text(1, 13, "Fuß", bold=True)
    r.fix = [1, 1]
    r.st = [13, 10, 30]
    return r


# ---------------------------------------------------------------- Zusammensetzen (Referenz)

def place(r, base):
    def scrolling(x, y, vis):
        if r["h"] <= vis:
            return dict(x=x, y=y, vis=r["h"], ft=0, fb=0, ms=0)
        fix = r.get("fix", [0, 0])
        ft = max(0, min(fix[0], vis - 1))
        fb = max(0, min(fix[1], vis - 1 - ft))
        mid = vis - ft - fb
        return dict(x=x, y=y, vis=vis, ft=ft, fb=fb, ms=max(0, r["h"] - ft - fb - mid))
    if base:
        return scrolling(0, 0, ROWS)
    wx, wy, ww, wh = WIN
    x = max(0, wx + (ww - r["w"]) // 2)
    if r["h"] <= wh:
        return dict(x=x, y=wy + (wh - r["h"]) // 2, vis=r["h"], ft=0, fb=0, ms=0)
    return scrolling(x, wy, wh)


def rows_of(r, pl, scroll):
    if pl["ms"] == 0:
        return list(range(min(r["h"], pl["vis"])))
    s = max(0, min(pl["ms"], scroll))
    page = max(1, pl["vis"] - pl["ft"] - pl["fb"])
    return list(range(pl["ft"])) + [pl["ft"] + s + i for i in range(page)] + [r["h"] - i for i in range(pl["fb"], 0, -1)]


def prepare(r, pending, status, focus):
    t = list(r["t"])
    for x, y, i in pending:
        if 0 <= x < r["w"] and 0 <= y < r["h"]:
            t[y * r["w"] + x] = i & 0x7FFF
    st = r.get("st")
    if st and status is not None and 0 <= st[0] < r["h"] and 0 <= st[1] < r["w"]:
        n = min(st[2], r["w"] - st[1])
        ids, space = text(fit(status, n)), text(" ")[0]
        for i in range(n):
            k = st[0] * r["w"] + st[1] + i
            t[k] = (t[k] & 0x7000) | (ids[i] if i < len(ids) else space)
    fs = r.get("f", [])
    if 0 <= focus < len(fs):
        f = fs[focus]
        for x in range(max(0, f["x"]), min(r["w"], f["x"] + f["w"])):
            t[f["y"] * r["w"] + x] ^= 0x1000
    return t


def compose(case, rasters):
    img = [False] * (W * H)
    base = rasters.get(case.get("base"))
    win = rasters.get(case.get("window"))

    def draw(r, t, pl, rows):
        for i, ry in enumerate(rows):
            dy = OY + (pl["y"] + i) * CH
            for x in range(r["w"]):
                dx = OX + (pl["x"] + x) * CW
                if dx < 0 or dy < 0 or dx >= W or dy >= H:
                    continue
                tid = t[ry * r["w"] + x]
                n, inv = tid & 0x0FFF, (tid >> 12) & 1 == 1
                for py in range(CH):
                    if dy + py >= H: break
                    for px in range(CW):
                        if dx + px >= W: break
                        img[(dy + py) * W + dx + px] = ink(n, px, py) != inv

    if base:
        pl = place(base, True)
        scroll = case.get("scroll", 0) if not win else case.get("baseScroll", 0)
        t = prepare(base, case.get("basePending", []), case.get("status"), -1 if win else case.get("focus", 0))
        draw(base, t, pl, rows_of(base, pl, scroll))
    if win:
        pl = place(win, False)
        t = prepare(win, case.get("windowPending", []), case.get("status"), case.get("focus", 0))
        draw(win, t, pl, rows_of(win, pl, case.get("scroll", 0)))
    return img


def pbm(img):
    out = bytearray(f"P4\n{W} {H}\n".encode())
    for y in range(H):
        for xb in range(W // 8):
            v = 0
            for bit in range(8):
                if img[y * W + xb * 8 + bit]:
                    v |= 0x80 >> bit
            out.append(v)
    return bytes(out)


def g1_bmp(img):
    """BMP wie G1Bmp.encode (Demo-Aufbau): Index 0 (weiß) leuchtet, also Bit 0 = Tinte; Zeilen von unten."""
    row_bytes, pixel_bytes = W // 8, W // 8 * H
    size = 62 + pixel_bytes + 2
    head = b"BM" + struct.pack("<IHHI", size, 0, 0, 62)
    head += struct.pack("<IiiHHIIiiII", 40, W, H, 1, 1, 0, pixel_bytes + 2, 2834, 2834, 0, 0)
    head += bytes([0xFF, 0xFF, 0xFF, 0, 0, 0, 0, 0])
    data = bytearray()
    for y in range(H - 1, -1, -1):
        for xb in range(row_bytes):
            v = 0
            for bit in range(8):
                if not img[y * W + xb * 8 + bit]:
                    v |= 0x80 >> bit
            data.append(v)
    return head + bytes(data) + b"\0\0"


def main():
    rasters = {"basis": basis().wire(), "fenster": fenster().wire(), "lang": lang().wire()}
    box = glyph("box-pending")[0]
    cases = [
        {"name": "basis", "base": "basis", "focus": 0, "status": "bereit"},
        {"name": "basis_vorgemerkt", "base": "basis", "focus": 1, "status": "vorgemerkt",
         "basePending": [[1, 3, box[0]], [2, 3, box[1]]]},
        {"name": "fenster", "base": "basis", "window": "fenster", "focus": 0, "status": "1 weitere · bereit"},
        {"name": "lang_seite2", "base": "lang", "focus": 6, "scroll": 6, "status": "S2/2"},
        {"name": "leer", "status": "Keine Karte"},
    ]
    OUT_TILES.mkdir(parents=True, exist_ok=True)
    for k, r in rasters.items():
        env = {"id": {"basis": 812, "fenster": 815, "lang": 820}[k], "key": f"test-{k}",
               "ansicht": "fenster" if k == "fenster" else "basis", "r": r}
        (OUT_TILES / f"{k}.json").write_text(json.dumps(env, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    (OUT_TILES / "cases.json").write_text(json.dumps(cases, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    for c in cases:
        img = compose(c, rasters)
        (OUT_GOLDEN / f"tiles_{c['name']}.pbm").write_bytes(pbm(img))
        if c["name"] == "basis":
            (OUT_GOLDEN / "tiles_basis_g1.bmp").write_bytes(g1_bmp(img))
    print(f"{len(rasters)} Raster, {len(cases)} Fälle geschrieben")
    return 0


if __name__ == "__main__":
    sys.exit(main())
