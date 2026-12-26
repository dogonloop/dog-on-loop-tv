"""Shows every call in an app that is newer than the oldest Android it runs on. Each one must be behind a version check.   python api-check.py tv-app 23"""
import os, pathlib, re, struct, sys, xml.etree.ElementTree as X
R = pathlib.Path(__file__).resolve().parent; app, low = R / sys.argv[1], int(sys.argv[2]); SDK = pathlib.Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platforms"; api = {}
for c in X.parse(sorted(SDK.glob("*/data/api-versions.xml"))[-1]).getroot().findall("class"): api[c.get("name")] = (int(float(c.get("since", "1"))), {m.get("name"): int(float(m.get("since", c.get("since", "1")))) for m in c if m.tag in ("method", "field")}, [(e.get("name"), int(float(e.get("since", "1")))) for e in c if e.tag in ("extends", "implements")])
def since(c, m, seen=()):
    if c not in api or c in seen: return None
    s, mem, up = api[c]; best = mem.get(m); best = max(best, s) if best else None
    for u, w in up:
        x = since(u, m, (*seen, c)); x = max(x, w) if x else None
        if x and (best is None or x < best): best = x
    return best
def pool(b):
    n = struct.unpack(">H", b[8:10])[0]; c = [None] * n; i, p = 1, 10
    while i < n:
        t = b[p]
        if t == 1: k = struct.unpack(">H", b[p + 1:p + 3])[0]; c[i] = b[p + 3:p + 3 + k].decode("utf-8", "replace"); p += 3 + k
        elif t in (7, 8, 16, 19, 20): c[i] = (t, struct.unpack(">H", b[p + 1:p + 3])[0]); p += 3
        elif t == 15: p += 4
        elif t in (5, 6): p += 9; i += 1
        elif t in (9, 10, 11, 12, 17, 18): c[i] = (t, *struct.unpack(">HH", b[p + 1:p + 5])); p += 5
        else: p += 5
        i += 1
    return c
found = {}; m_ok = lambda k, n: not (k.startswith("java/lang/invoke") or n in ("floorMod",) or (k, n) == ("java/lang/String", "join"))   # the build tool replaces these
for f in (app / "build/classes").rglob("*.class"):
    c = pool(f.read_bytes()); own = f.stem.split("$")[0]
    for e in c:
        if isinstance(e, tuple) and e[0] in (9, 10, 11):
            k = c[c[e[1]][1]]; n = c[e[2]]; name, sig = c[n[1]], c[n[2]]; v = since(k, name + sig if e[0] != 9 else name)
            if v and v > low and not name.startswith("lambda") and m_ok(k, name): found.setdefault((v, k.split("/")[-1] + "." + name), set()).add(own)
        elif isinstance(e, tuple) and e[0] == 7 and isinstance(c[e[1]], str) and c[e[1]] in api and api[c[e[1]]][0] > low and "invoke" not in c[e[1]]: found.setdefault((api[c[e[1]]][0], c[e[1]].split("/")[-1] + " (class)"), set()).add(own)
src = {f.stem: f.read_text(encoding="utf-8") for f in (app / "src").rglob("*.java")}
for (v, m), where in sorted(found.items()):
    for w in sorted(where):
        t = src.get(w, ""); word = re.escape(re.split(r"[.$ ]", m)[1] if ".<init>" not in m and " (class)" not in m else re.split(r"[.$ ]", m)[0]); hit = [x for x in re.finditer(r"\b" + word + r"\b", t)]; safe = bool(hit) and all(re.search(r"SDK_INT\s*[<>]=?\s*\d+|TargetApi|RequiresApi", t[max(0, h.start() - 420):h.start() + 60]) for h in hit); print("%-6s %s  %-46s %s" % ("ok" if safe else "LOOK", v, m, w))
