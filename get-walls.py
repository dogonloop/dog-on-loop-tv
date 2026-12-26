"""Fetches the wallpapers from their own project into tv-app/assets.   python get-walls.py          what a normal build needs (about 25 MB)
                                                                       python get-walls.py --all    every large wallpaper as well (about 180 MB)"""
import pathlib, re, sys, time, urllib.request
from concurrent.futures import ThreadPoolExecutor
R = pathlib.Path(__file__).resolve().parent; A = R / "tv-app/assets"; FROM = "https://raw.githubusercontent.com/dogonloop/dog-on-loop-walls/main/"
names = [l.split("|")[0] for l in (A / "walls.txt").read_text(encoding="utf-8").splitlines() if "|" in l]; first = re.search(r'START = \{n \+ "\.astc" for n in "([^"]+)"', (R / "tv-app/build.py").read_text(encoding="utf-8")).group(1).split()
want = [("thumbs/%s.jpg" % n, A / "thumbs" / (n + ".jpg"), True) for n in names] + [("depth/%s.jpg" % n, A / "depth" / (n + ".jpg"), False) for n in names] + [(n + ".astc", A / "walls" / (n + ".astc"), True) for n in (names if "--all" in sys.argv else first)]
def get(w):
    path, to, must = w
    if to.exists(): return 0
    for k in range(4):
        try: b = urllib.request.urlopen(FROM + path, timeout=60).read(); to.parent.mkdir(parents=True, exist_ok=True); to.write_bytes(b); return len(b)
        except urllib.error.HTTPError as e:
            if e.code == 404 and not must: return 0   # a flat wallpaper has no depth picture
            err = e
        except OSError as e: err = e
        time.sleep(1 + 2 * k)
    raise SystemExit(f"{path}: {err}")
with ThreadPoolExecutor(8) as x: n = list(x.map(get, want))
print(len([k for k in n if k]), "files,", sum(n) // 1000000, "MB fetched into", A)
