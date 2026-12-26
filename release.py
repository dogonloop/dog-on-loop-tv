"""Makes a new version and puts it on GitHub. Every TV then offers it as an update, and the phone app follows from the TV.

    python release.py "What is new" "Another new thing"         builds everything and shows what would be published
    python release.py --publish "What is new" "..."             the same, and publishes it
    python release.py --bigger ...                              3.4 becomes 4.0 instead of 3.5
"""
import sys, re, json, hashlib, subprocess, pathlib, os, datetime
R = pathlib.Path(__file__).resolve().parent; TV, PHONE, OUT = R / "tv-app", R / "phone-app", R / "release"; REPO = "dogonloop/dog-on-loop-tv"
flags = {a for a in sys.argv[1:] if a.startswith("--")}; notes = [a.strip() for a in sys.argv[1:] if not a.startswith("--")]
if not notes or any(len(n) > 60 for n in notes) or len(notes) > 5: sys.exit("Write one to five short lines about what is new, 60 letters at most each. They appear on the TV.")
def run(*a, **k): print(">", " ".join(str(x) for x in a)[:110]); return subprocess.run([str(x) for x in a], check=True, **k)
def newest():
    r = subprocess.run(["gh", "release", "view", "--repo", REPO, "--json", "tagName", "-q", ".tagName"], capture_output=True, text=True); return r.stdout.strip() if r.returncode == 0 else ""
m = TV / "AndroidManifest.xml"; old = m.read_text(encoding="utf-8"); code = int(re.search(r'versionCode="(\d+)"', old).group(1)) + 1; a, b = map(int, re.search(r'versionName="(\d+)\.(\d+)', old).groups()); name = f"{a + 1}.0" if "--bigger" in flags else f"{a}.{b + 1}"
new = re.sub(r'versionCode="\d+"', f'versionCode="{code}"', re.sub(r'versionName="[^"]+"', f'versionName="{name}"', old, count=1), count=1); print(f"Version {name} (number {code}). On GitHub now: {newest() or 'nothing yet'}")
m.write_text(new, encoding="utf-8", newline="\n")
try:
    run(sys.executable, PHONE / "build.py"); run(sys.executable, TV / "build.py", "light"); OUT.mkdir(exist_ok=True); [f.unlink() for f in OUT.iterdir() if f.is_file()]
    tv = OUT / "dog-on-loop-tv.apk"; tv.write_bytes((TV / "player-one.apk").read_bytes()); (OUT / "dog-on-loop-phone.apk").write_bytes((PHONE / "dog-on-loop-phone.apk").read_bytes()); d = tv.read_bytes()
    ph = (OUT / "dog-on-loop-phone.apk").read_bytes(); phone = dict(code=int((TV / "assets/phone.txt").read_text()), apk="dog-on-loop-phone.apk", size=len(ph), sha256=hashlib.sha256(ph).hexdigest())
    (OUT / "version.json").write_text(json.dumps(dict(code=code, name=name, sdk=23, date=str(datetime.date.today()), notes=notes, apk=tv.name, size=len(d), sha256=hashlib.sha256(d).hexdigest(), phone=phone), indent=1), encoding="utf-8")
    run(sys.executable, R / "installer/make-release.py", "--apk", tv, "--project", TV, "--out", OUT / "dog-on-loop-tv-windows.zip"); print("\nReady in", OUT); [print("  %-28s %6.1f MB" % (f.name, f.stat().st_size / 1e6)) for f in sorted(OUT.iterdir())]
    if "--publish" not in flags: print("\nNothing was published. Add --publish to do it."); m.write_text(old, encoding="utf-8", newline="\n"); sys.exit()
    run("git", "add", "tv-app/AndroidManifest.xml", cwd=R); run("git", "commit", "-q", "-m", f"Version {name}", cwd=R); run("git", "push", "-q", cwd=R)   # the tag then points at exactly this version
    run("gh", "release", "create", f"v{name}", *sorted(OUT.iterdir()), "--repo", REPO, "--title", f"Version {name}", "--notes", "\n".join("- " + n for n in notes)); print(f"\nPublished. TVs find version {name} when they are switched on or within half an hour (TVs with 3.2 or older: within six hours).")
except BaseException as e:
    if not isinstance(e, SystemExit): m.write_text(old, encoding="utf-8", newline="\n")   # a failed try doesn't use up a number
    raise
