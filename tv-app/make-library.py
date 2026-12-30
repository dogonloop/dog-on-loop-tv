"""Makes assets/library.txt: the film and series wallpapers that the TV offers to install.

Only names and numbers are kept here. The pictures belong to the studios; the TV gets them straight from
MetaHub, the service it already uses for Discover, and only when somebody chooses one.

    python make-library.py [contact-sheet.jpg]      the list
    python make-library.py --depth depth-small.onnx  how far away each part of a picture is, for the 3D effect (assets/deep)
The model is Depth Anything V2 Small, Apache 2.0: huggingface.co/onnx-community/depth-anything-v2-small
"""
import concurrent.futures as cf, json, pathlib, sys, time, urllib.parse, urllib.request
import cv2, numpy as np
R = pathlib.Path(__file__).resolve().parent
LIST = {
"bollywood": "Dilwale Dulhania Le Jayenge 1995|Lagaan 2001|Dil Chahta Hai 2001|Kabhi Khushi Kabhie Gham 2001|Devdas 2002|Munna Bhai M.B.B.S. 2003|Swades 2004|Rang De Basanti 2006|Lage Raho Munna Bhai 2006|Taare Zameen Par 2007|Om Shanti Om 2007|Jab We Met 2007|Ghajini 2008|Jodhaa Akbar 2008|3 Idiots 2009|My Name Is Khan 2010|Dabangg 2010|Don 2 2011|Zindagi Na Milegi Dobara 2011|Rockstar 2011|Gangs of Wasseypur 2012|Barfi! 2012|Yeh Jawaani Hai Deewani 2013|Bhaag Milkha Bhaag 2013|Dhoom 3 2013|PK 2014|Haider 2014|Queen 2013|Bajrangi Bhaijaan 2015|Bajirao Mastani 2015|Baahubali: The Beginning 2015|Dangal 2016|Baahubali 2: The Conclusion 2017|Padmaavat 2018|Tumbbad 2018|Andhadhun 2018|Sanju 2018|Uri: The Surgical Strike 2019|Gully Boy 2019|War 2019|Shershaah 2021|Pushpa: The Rise - Part 1 2021|K.G.F: Chapter 2 2022|RRR 2022|Vikram 2022|Kantara 2022|Brahmastra Part One: Shiva 2022|Pathaan 2023|Jawan 2023|Animal 2023|Salaar 2023|Leo 2023|Kalki 2898 AD 2024|Stree 2 2024|Pushpa: The Rule - Part 2 2024|Chhaava 2025|Dhurandhar 2025|Tiger Zinda Hai 2017|Krrish 2006|Drishyam 2 2022|Bhool Bhulaiyaa 2 2022|Raazi 2018|Fighter 2024|Tamasha 2015|Raees 2017",
"hollywood": "The Matrix 1999|The Matrix Reloaded 2003|John Wick 2014|John Wick: Chapter 2 2017|John Wick: Chapter 3 - Parabellum 2019|John Wick: Chapter 4 2023|Inception 2010|Interstellar 2014|The Dark Knight 2008|Joker 2019|The Batman 2022|Blade Runner 2049 2017|Dune: Part One 2021|Dune: Part Two 2024|Mad Max: Fury Road 2015|Gladiator 2000|Fight Club 1999|Pulp Fiction 1994|The Godfather 1972|Scarface 1983|The Lord of the Rings: The Fellowship of the Ring 2001|The Lord of the Rings: The Two Towers 2002|The Lord of the Rings: The Return of the King 2003|Star Wars: Episode IV - A New Hope 1977|Star Wars: Episode V - The Empire Strikes Back 1980|Avatar 2009|Avatar: The Way of Water 2022|Oppenheimer 2023|Top Gun: Maverick 2022|Tenet 2020|Drive 2011|Tron: Legacy 2010|Kill Bill: Vol. 1 2003|Django Unchained 2012|The Wolf of Wall Street 2013|Pirates of the Caribbean: The Curse of the Black Pearl 2003|Jurassic Park 1993|Terminator 2: Judgment Day 1991|Alien 1979|300 2006|Fast Five 2011|F1: The Movie 2025|Mission: Impossible - Fallout 2018|No Time to Die 2021|Spectre 2015|Sicario 2015|Prisoners 2013|Heat 1995|Ford v Ferrari 2019|Baby Driver 2017|La La Land 2016|The Shawshank Redemption 1994|Forrest Gump 1994|Se7en 1995|Inglourious Basterds 2009",
"series": "Game of Thrones 2011|House of the Dragon 2022|Breaking Bad 2008|Better Call Saul 2015|Peaky Blinders 2013|Stranger Things 2016|Vikings 2013|The Witcher 2019|The Last of Us 2023|The Mandalorian 2019|Dark 2017|Money Heist 2017|Squid Game 2021|The Boys 2019|Wednesday 2022|Chernobyl 2019|Arcane 2021|Sherlock 2010|Narcos 2015|Lucifer 2016|The Walking Dead 2010|True Detective 2014|Westworld 2016|Mr. Robot 2015|Black Mirror 2011|Severance 2022|Fallout 2024|One Piece 2023|Mirzapur 2018|The Family Man 2019|Scam 1992 2020|Panchayat 2020|Farzi 2023|Paatal Lok 2020|Rana Naidu 2023|Loki 2021|The Crown 2016|Prison Break 2005",
}
KNOWN = {"likestarsonearth"}   # the same film under another name
PINS = {"War 2019": "tt7430722", "Lagaan 2001": "tt0169102", "Dune: Part One 2021": "tt1160419", "Se7en 1995": "tt0114369"}   # the search does not find these by name
def get(u, n=3):
    for k in range(n):
        try: return urllib.request.urlopen(urllib.request.Request(u, headers={"User-Agent": "Mozilla/5.0"}), timeout=15).read()
        except Exception as e:
            if k == n - 1: raise
            time.sleep(1 + k)
def find(name, year, kind, flat):
    m = json.loads(get(f"https://v3-cinemeta.strem.io/catalog/{kind}/top/search=" + urllib.parse.quote(name) + ".json"))["metas"]
    near = [q for q in m if (q.get("releaseInfo") or "")[:4].isdigit() and abs(int(q["releaseInfo"][:4]) - int(year)) <= 1 and str(q.get("imdb_id") or q["id"]).startswith("tt")]
    same = [q for q in near if flat(q["name"]) == flat(name)]; near = same or [q for q in near if len(flat(name)) > 7 and (flat(q["name"]).startswith(flat(name)[:8]) or flat(name) in flat(q["name"]) or flat(q["name"]) in KNOWN)]
    near.sort(key=lambda q: (flat(q["name"]) != flat(name), not flat(q["name"]).startswith(flat(name)[:8])))
    return near
def one(x):
    group, text = x; name, year = text.rsplit(" ", 1); kind = "series" if group == "series" else "movie"; flat = lambda s: "".join(c for c in s.lower() if c.isalnum())
    try:
        if text in PINS: near = [{"name": name, "id": PINS[text]}]
        else: near = find(name, year, kind, flat)
        if not near: return group, name, year, "", 0, 0, None, "not found"
        q = near[0]; i = q.get("imdb_id") or q["id"]; p = cv2.imdecode(np.frombuffer(get(f"https://images.metahub.space/background/big/{i}/img"), np.uint8), 1)
        return group, q["name"], year, i, p.shape[1], p.shape[0], cv2.resize(p, (320, 180), interpolation=cv2.INTER_AREA), "" if p.shape[1] >= 1280 and abs(p.shape[1] / p.shape[0] - 16 / 9) < .12 else "too small or another shape"
    except Exception as e: return group, name, year, "", 0, 0, None, f"{type(e).__name__} {e}"[:60]
def sign(p):
    """What a picture looks like in 64 bits. If MetaHub changes a picture, the TV notices and leaves out the depth that no longer fits."""
    g = cv2.cvtColor(cv2.resize(p, (8, 8), interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2GRAY).astype(float).ravel(); return "%016x" % sum(1 << k for k in range(64) if g[k] > g.mean())
def full(p):
    """The middle 16:9 part, as the TV shows it."""
    h, w = p.shape[:2]; k = max(1920 / w, 1080 / h); q = cv2.resize(p, (round(w * k), round(h * k)), interpolation=cv2.INTER_AREA if k < 1 else cv2.INTER_CUBIC); x, y = (q.shape[1] - 1920) // 2, int((q.shape[0] - 1080) * .3); return q[y:y + 1080, x:x + 1920]
def depth(model):
    import onnxruntime as ort
    o = ort.SessionOptions(); o.intra_op_num_threads = 5; o.enable_cpu_mem_arena = False; s = ort.InferenceSession(model, o, providers=["CPUExecutionProvider"]); inp = s.get_inputs()[0].name; D = R / "assets/deep"; D.mkdir(exist_ok=True); L = [l.split("|") for l in (R / "assets/library.txt").read_text(encoding="utf-8").splitlines()]; M, SD = np.float32([.485, .456, .406]), np.float32([.229, .224, .225]); t = time.time()
    box = lambda x, r: cv2.blur(x, (2 * r + 1, 2 * r + 1))
    for n, l in enumerate(L):
        f = D / (l[0] + ".webp")
        if f.exists() and len(l) > 4: continue
        p = full(cv2.imdecode(np.frombuffer(get(f"https://images.metahub.space/background/big/{l[0]}/img"), np.uint8), 1)); a = cv2.cvtColor(cv2.resize(p, (924, 518), interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2RGB).astype(np.float32) / 255
        d = s.run(None, {inp: ((a - M) / SD).transpose(2, 0, 1)[None]})[0].squeeze().astype(np.float32); lo, hi = np.percentile(d, (1, 99)); d = cv2.resize(np.clip((d - lo) / (hi - lo + 1e-6), 0, 1), (1280, 720), interpolation=cv2.INTER_CUBIC)
        g = cv2.cvtColor(cv2.resize(p, (1280, 720), interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2GRAY).astype(np.float32) / 255; mg, md = box(g, 6), box(d, 6); A = (box(g * d, 6) - mg * md) / (box(g * g, 6) - mg * mg + 1e-3); d = np.clip(box(A, 6) * g + box(md - A * mg, 6), 0, 1)
        d = cv2.GaussianBlur(cv2.dilate(d, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (41, 41))), (0, 0), 12); r = cv2.resize(d, (640, 360), interpolation=cv2.INTER_AREA); z = np.zeros_like(r); cv2.imwrite(str(f), (np.dstack([z, z, r]) * 255 + .5).clip(0, 255).astype(np.uint8), [cv2.IMWRITE_WEBP_QUALITY, 80]); l[4:] = [sign(p)]
        (R / "assets/library.txt").write_text("\n".join("|".join(x) for x in L) + "\n", encoding="utf-8", newline="\n")
        if n % 20 == 0: print(n, l[1], round(time.time() - t), "s", flush=True)
    print("depth for", len(list(D.glob("*.webp"))), "pictures,", sum(f.stat().st_size for f in D.glob("*.webp")) // 1024, "KB,", round(time.time() - t), "s")
if __name__ == "__main__":
    if "--depth" in sys.argv: depth(sys.argv[sys.argv.index("--depth") + 1]); sys.exit()
    todo = [(g, t) for g, l in LIST.items() for t in l.split("|")]
    with cf.ThreadPoolExecutor(10) as p: got = list(p.map(one, todo))
    good = [x for x in got if not x[7]]; [print("left out:", *x[:6], x[7]) for x in got if x[7]]; seen = set(); lines = []
    for g, n, y, i, w, h, pic, _ in good:
        if i not in seen: seen.add(i); lines.append(f"{i}|{n.replace('|', ' ')}|{y}|{g}")
    (R / "assets/library.txt").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n"); print(len(lines), "titles", {g: sum(l.endswith(g) for l in lines) for g in LIST})
    if len(sys.argv) > 1:
        t = []
        for x in good: q = x[6].copy(); cv2.putText(q, f"{x[1][:30]} {x[4]}", (5, 16), 0, .45, (0, 0, 0), 3); cv2.putText(q, f"{x[1][:30]} {x[4]}", (5, 16), 0, .45, (0, 255, 255), 1); t.append(q)
        while len(t) % 12: t.append(np.zeros((180, 320, 3), np.uint8))
        cv2.imwrite(sys.argv[1], np.vstack([np.hstack(t[k:k + 12]) for k in range(0, len(t), 12)]))
