"""Fetches the wallpapers from their own project into tv-app/assets.   python get-walls.py          what a build needs (about 5 MB)
                                                                       python get-walls.py --all    every large wallpaper as well (about 180 MB)"""
import json, pathlib, re, sys, time, urllib.request
from concurrent.futures import ThreadPoolExecutor
R = pathlib.Path(__file__).resolve().parent; A = R / "tv-app/assets"; FROM = "https://raw.githubusercontent.com/dogonloop/dog-on-loop-walls/main/"
first = re.search(r'START = \{n \+ "\.webp" for n in "([^"]+)"', (R / "tv-app/build.py").read_text(encoding="utf-8")).group(1).split()   # these are inside the app
def load(path):
    for k in range(4):
        try: return urllib.request.urlopen(FROM + path, timeout=90).read()
        except OSError as e: err = e
        time.sleep(1 + 2 * k)
    raise SystemExit(f"{path}: {err}")
def split(pack, folder):   # a pack is one picture after another
    b = load("packs/" + pack["file"]); at = 0
    for name, kind, size, _ in pack["items"]:
        to = folder(name, kind)
        if to: to.parent.mkdir(parents=True, exist_ok=True); to.write_bytes(b[at:at + size])
        at += size
    print(pack["file"], len(b) // 1000, "KB")
l = json.loads(load("packs/list.json")); split(l["app"], lambda n, k: A / ("depth" if k == "d" else "thumbs") / (n + ".webp"))
for p in l["packs"]:
    if any(i[0] in first for i in p["items"]): split(p, lambda n, k: A / "walls" / (n + ".webp") if k == "w" and n in first else None)
if "--all" in sys.argv:
    def big(n):
        f = A / "walls" / (n + ".astc")
        if not f.exists(): f.write_bytes(load(n + ".astc"))
    with ThreadPoolExecutor(8) as x: list(x.map(big, sorted({i[0] for i in l["app"]["items"]})))
