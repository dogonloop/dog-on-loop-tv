"""Downloads Google's WebKit helper and what it needs into phone-app/libs, as plain jars. Run once: python get-libs.py"""
import io, pathlib, re, urllib.request, zipfile, hashlib
import xml.etree.ElementTree as ET
O = pathlib.Path(__file__).resolve().parent / "libs"; O.mkdir(exist_ok=True); V = "1.4.1"; N = "{http://maven.apache.org/POM/4.0.0}"
REPO = ["https://dl.google.com/dl/android/maven2/", "https://repo1.maven.org/maven2/"]; SKIP = {"com.google.code.findbugs:jsr305", "org.checkerframework:checker-qual", "com.google.errorprone:error_prone_annotations", "com.google.j2objc:j2objc-annotations", "com.google.guava:listenablefuture"}
def get(path):
    for r in REPO:
        try: return urllib.request.urlopen(urllib.request.Request(r + path, headers={"User-Agent": "build-script"}), timeout=60).read()
        except urllib.error.HTTPError as e:
            if e.code != 404: raise
    return None
todo = [("androidx.webkit", "webkit", "1.11.0"), ("androidx.media3", "media3-transformer", V), ("androidx.media3", "media3-effect", V), *(("androidx.media3", "media3-exoplayer-" + m, V) for m in ("hls", "dash", "smoothstreaming"))]; seen = {}
while todo:
    g, a, v = todo.pop(0); v = re.sub(r"[\[\]]", "", v).split(",")[0]; k = g + ":" + a
    if k in SKIP or k in seen: continue
    seen[k] = v; base = f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}"; pom = ET.fromstring(get(base + ".pom")); kind = (pom.findtext(N + "packaging") or "jar").replace("bundle", "jar"); blob = get(f"{base}.{'aar' if kind == 'aar' else 'jar'}")
    if blob is None and kind != "pom": print("no file:", k, v); continue
    if blob:
        sha = (get(f"{base}.{'aar' if kind == 'aar' else 'jar'}.sha1") or b"").decode().split()[0:1]; assert not sha or hashlib.sha1(blob).hexdigest() == sha[0], "checksum " + k
        if kind == "aar":
            z = zipfile.ZipFile(io.BytesIO(blob)); blob = z.read("classes.jar")
            for n in z.namelist():   # the video effects bring small programs for the graphics chip
                if re.fullmatch(r"assets/[\w-]+/[\w.-]+\.glsl", n): f = O.parent / n; f.parent.mkdir(parents=True, exist_ok=True); f.write_bytes(z.read(n))
        (O / f"{a}-{v}.jar").write_bytes(blob)
    print(k, v, kind, len(blob or b"") // 1024, "KB")
    for d in pom.iterfind(f"{N}dependencies/{N}dependency"):
        if (d.findtext(N + "scope") or "compile") in ("compile", "runtime") and d.findtext(N + "optional") != "true" and d.findtext(N + "version"): todo.append((d.findtext(N + "groupId"), d.findtext(N + "artifactId"), d.findtext(N + "version")))
