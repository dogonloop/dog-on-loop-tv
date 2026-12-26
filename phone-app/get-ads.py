"""Builds the ad blocker's data from public filter lists (EasyList, EasyPrivacy, AdGuard, HaGeZi). Run again for fresh lists: python get-ads.py FOLDER_FOR_DOWNLOADS"""
import sys, re, pathlib, urllib.request, hashlib, concurrent.futures as cf
W = pathlib.Path(sys.argv[1]); A = pathlib.Path(__file__).resolve().parent / "assets"
L = dict(easylist="https://easylist.to/easylist/easylist.txt", privacy="https://easylist.to/easylist/easyprivacy.txt", india="https://easylist-downloads.adblockplus.org/indianlist.txt",
  adguard="https://filters.adtidy.org/extension/ublock/filters/2_without_easylist.txt", mobile="https://filters.adtidy.org/extension/ublock/filters/11.txt", annoy="https://filters.adtidy.org/extension/ublock/filters/14.txt", ublock="https://ublockorigin.github.io/uAssets/filters/filters.txt", hagezi="https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/domains/pro.txt")
def get(n):
    f = W / (n + ".txt")
    if not f.exists():
        try: f.write_bytes(urllib.request.urlopen(urllib.request.Request(L[n], headers={"User-Agent": "filter-builder"}), timeout=50).read())
        except Exception as e: print("left out:", n, e); return n, []
    return n, f.read_text(encoding="utf-8", errors="ignore").splitlines()
with cf.ThreadPoolExecutor(8) as e: T = dict(e.map(get, L))
HOST = re.compile(r"^(?:[a-z0-9_](?:[a-z0-9_-]*[a-z0-9_])?\.)+[a-z0-9-]{2,}$"); block, allow, hide, site, parts = set(), set(), set(), {}, set()
OK = re.compile(r"^[\w\-#.\[\]=\"'^$*: >~+()/]{2,160}$"); BAD = re.compile(r":(?:has-text|contains|matches|xpath|upward|remove|style|-abp|min-text|watch|others|if|nth-ancestor)|^(?:html|body|div|a|img|p|span)$")
for n, lines in T.items():
    for l in lines:
        l = l.strip()
        if not l or l[0] in "!#[" and not l.startswith("##"): continue
        if n == "hagezi":
            if HOST.match(l): block.add(l)
            continue
        m = re.match(r"^([^#$]*)##([^+^].*)$", l)
        if m:
            s = m.group(2).strip()
            if not OK.match(s) or BAD.search(s): continue
            d = [x for x in m.group(1).split(",") if x]
            if not d: hide.add(s) if re.match(r"^[.#][\w-]+$", s) or "[" in s else None
            elif not any(x[0] == "~" or "*" in x for x in d): [site.setdefault(x, set()).add(s) for x in d if HOST.match(x)]
            continue
        if "##" in l or "#@#" in l or "#?#" in l or "#%#" in l or "#$#" in l: continue
        m = re.match(r"^(@@)?\|\|([a-z0-9._-]+)\^?(?:\$(.*))?$", l)
        if m and HOST.match(m.group(2)):
            o = set((m.group(3) or "").split(","))
            if m.group(1): (allow.add(m.group(2)) if not any(x.startswith("domain=") for x in o) else None); continue
            if not any(x.startswith(("domain=", "badfilter", "redirect-rule", "removeparam", "csp", "to=")) for x in o) and o <= {"", "third-party", "3p", "popup", "script", "image", "all", "important", "doc", "document", "subdocument", "xmlhttprequest", "xhr", "~third-party"} : block.add(m.group(2))
            continue
        m = re.match(r"^(/[a-z0-9_./-]{6,60}|[&?][a-z_]{3,24}=)(?:\$(?:third-party|script|image|subdocument|~stylesheet|,)*)?$", l)
        if m and re.search(r"(^|[^a-z])(ad|ads|adv|advert|banner|popup|popunder|sponsor|promo)", m.group(1)): parts.add(m.group(1))
KEEP = {"google.com", "gstatic.com", "googleapis.com", "youtube.com", "googlevideo.com", "ytimg.com", "cloudflare.com", "jsdelivr.net", "akamaihd.net", "cloudfront.net", "fbcdn.net", "github.com", "w3schools.com", "jwpcdn.com", "jwplayer.com", "bunnycdn.com", "b-cdn.net", "challenges.cloudflare.com", "hcaptcha.com", "recaptcha.net"}
block |= {"googlesyndication.com", "googleadservices.com", "adservice.google.com", "amazon-adsystem.com", "adnxs.com", "2mdn.net", "imasdk.googleapis.com", "app-measurement.com"}
block -= allow | KEEP
def covered(h):   # a blocked parent already covers it
    p = h.split("."); return any(".".join(p[i:]) in block for i in range(1, len(p) - 1))
block = {h for h in block if not covered(h)}
H = sorted({int.from_bytes(hashlib.md5(h.encode()).digest()[:5], "big") for h in block}); (A / "ads.bin").write_bytes(b"".join(x.to_bytes(5, "big") for x in H)); (A / "ads.txt").unlink(missing_ok=True)
(A / "hide.txt").write_text("\n".join(sorted(hide)), encoding="utf-8", newline="\n"); (A / "sites.txt").write_text("\n".join(d + "\t" + ",".join(sorted(s)) for d, s in sorted(site.items())), encoding="utf-8", newline="\n"); (A / "paths.txt").write_text("\n".join(sorted(parts)), encoding="utf-8", newline="\n")
print(len(H), "ad servers,", len(hide), "general and", sum(map(len, site.values())), "special hiding rules for", len(site), "sites,", len(parts), "address parts"); print({f.name: f.stat().st_size // 1024 for f in A.glob("*.*")}, "KB")
for h in ("doubleclick.net", "googlesyndication.com", "popads.net", "exoclick.com", "propellerads.com", "adsterra.com", "taboola.com", "outbrain.com", "criteo.com", "juicyads.com", "onclickads.net", "google.com", "cdn.jsdelivr.net", "crunchyroll.com", "anilist.co"): print(h, "blocked" if h in block or covered(h) else "open", end="; ")
