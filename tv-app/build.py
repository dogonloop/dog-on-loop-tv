"""Builds player-one.apk with Google's command line tools, without Gradle."""
import os, pathlib, shutil, subprocess, zipfile
R = pathlib.Path(__file__).resolve().parent; O = R / "build"
SDK = pathlib.Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk"
BT = sorted((SDK / "build-tools").iterdir())[-1]; JAR = sorted((SDK / "platforms").iterdir())[-1] / "android.jar"
J = pathlib.Path(os.environ["JAVA_HOME"]) / "bin"; LIBS = sorted((R / "libs").glob("*.jar")); assert LIBS, "run get-libs.py first"
import sys; FAST = "fast" in sys.argv   # test builds leave out the big wallpapers; the TV keeps its copy
LIGHT = "light" in sys.argv   # what is published: only a few wallpapers inside, the TV fetches the others from their own place on GitHub
START = {n + ".astc" for n in "jjk-gojo-throne spider-man potter-hogwarts-legacy ghost-of-tsushima lofi-girl marvel-iron-man your-name demon-slayer-tanjiro".split()}
if LIGHT: FAST = True; shutil.rmtree(R / "build-assets", ignore_errors=True); shutil.copytree(R / "assets", R / "build-assets", ignore=lambda d, n: [x for x in n if x not in START] if pathlib.Path(d).name == "walls" else [])
elif FAST: shutil.rmtree(R / "build-assets", ignore_errors=True); shutil.copytree(R / "assets", R / "build-assets", ignore=lambda d, n: n if pathlib.Path(d).name in ("walls",) else [])
if FAST and os.environ.get("DOL_PLACES"): (R / "build-assets/update.txt").write_text(os.environ["DOL_PLACES"].replace(" ", "\n") + "\n")   # only for tests: other addresses than GitHub
run = lambda *a: subprocess.run([str(x) for x in a], check=True)
shutil.rmtree(O, ignore_errors=True); (O / "classes").mkdir(parents=True); (O / "dex").mkdir()
run(BT / "aapt2.exe", "compile", "--dir", R / "res", "-o", O / "res.zip")
run(BT / "aapt2.exe", "link", "-I", JAR, "--manifest", R / "AndroidManifest.xml", "-A", R / ("build-assets" if FAST else "assets"), "-0", ".astc", "-0", ".ogg", "--java", O / "gen", "-o", O / "base.apk", O / "res.zip")
src = [*(R / "src").rglob("*.java"), *(O / "gen").rglob("*.java")]
run(J / "javac.exe", "-encoding", "UTF-8", "--release", "8", "-Xlint:-options", "-cp", os.pathsep.join(map(str, [JAR, *LIBS])), "-d", O / "classes", *src)
run(J / "jar.exe", "cf", O / "app.jar", "-C", O / "classes", ".")
run(J / "java.exe", "-cp", BT / "lib/d8.jar", "com.android.tools.r8.R8", "--release", "--min-api", "23", "--lib", JAR, "--pg-conf", R / "keep.txt", "--output", O / "dex", O / "app.jar", *LIBS)
with zipfile.ZipFile(O / "base.apk", "a", zipfile.ZIP_DEFLATED) as z: z.write(O / "dex/classes.dex", "classes.dex")
run(BT / "zipalign.exe", "-f", "4", O / "base.apk", O / "aligned.apk")
key = R / "signing.keystore"   # keep this file: updates must be signed with the same key
if not key.exists():
    run(J / "keytool.exe", "-genkeypair", "-keystore", key, "-storepass", "android", "-keypass", "android", "-alias", "p1", "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000", "-dname", "CN=Player One")
run(J / "java.exe", "-jar", BT / "lib/apksigner.jar", "sign", "--ks", key, "--ks-pass", "pass:android", "--out", R / "player-one.apk", O / "aligned.apk")
print("Built", R / "player-one.apk", (R / "player-one.apk").stat().st_size // 1024, "KB")
