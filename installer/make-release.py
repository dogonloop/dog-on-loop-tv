"""Builds the full app and packs "Dog on Loop TV.zip", ready for any computer.
   python make-release.py              builds with ../build.py first
   python make-release.py --apk X.apk  packs an app that is already built"""
import argparse, os, pathlib, subprocess, sys, zipfile
HERE = pathlib.Path(__file__).resolve().parent; NAME = "Dog on Loop TV"
FILES = ["Install on a TV.bat", "Undo.bat", "install.ps1", "README.txt"]   # nothing else goes in, above all not signing.keystore

def check(apk, walls=None):
    """A quick test build has no wallpapers; that one must not be shipped."""
    if not zipfile.is_zipfile(apk): sys.exit(f"{apk} is not an app file.")
    with zipfile.ZipFile(apk) as z: names = z.namelist()
    missing = [n for n in ("AndroidManifest.xml", "classes.dex") if n not in names]
    if missing: sys.exit(f"{apk} is damaged: no {', '.join(missing)}.")
    inside = {n.split("/")[-1] for n in names if n.startswith("assets/walls/")}
    if not inside or (walls and walls - inside): sys.exit(f"{apk} has {len(inside)} wallpapers and should have {len(walls or []) or 'some'}. Is it a fast test build?")
    return len(inside)

def main():
    a = argparse.ArgumentParser(); a.add_argument("--apk"); a.add_argument("--project", default=HERE.parent, type=pathlib.Path); a.add_argument("--out", type=pathlib.Path); a = a.parse_args()
    lost = [f for f in FILES if not (HERE / f).is_file()]
    if lost: sys.exit("Missing next to this script: " + ", ".join(lost))
    if a.apk: apk, walls = pathlib.Path(a.apk).resolve(), None
    else:
        if not os.environ.get("JAVA_HOME"): sys.exit("Set JAVA_HOME to a JDK first.")
        subprocess.run([sys.executable, str(a.project / "build.py")], check=True, cwd=a.project)
        apk, walls = a.project / "player-one.apk", {p.name for p in (a.project / "assets/walls").iterdir()}
    n = check(apk, walls); out = (a.out or a.project / f"{NAME}.zip").resolve(); new = out.with_suffix(".new")
    with zipfile.ZipFile(new, "w", zipfile.ZIP_DEFLATED) as z:
        for f in FILES: z.write(HERE / f, f"{NAME}/{f}")
        z.write(apk, f"{NAME}/home.apk", zipfile.ZIP_STORED)
    with zipfile.ZipFile(new) as z:
        if z.testzip(): sys.exit("The zip came out damaged. Try again.")
    os.replace(new, out); print(f"Made {out}, {out.stat().st_size // 1048576} MB, {n} wallpapers")

if __name__ == "__main__": main()
