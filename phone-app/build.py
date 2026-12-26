"""Builds dog-on-loop-phone.apk with Google's command line tools, without Gradle."""
import os, pathlib, shutil, subprocess, time, zipfile
R = pathlib.Path(__file__).resolve().parent; O = R / "build"; SDK = pathlib.Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk"
BT = sorted((SDK / "build-tools").iterdir())[-1]; JAR = sorted((SDK / "platforms").iterdir())[-1] / "android.jar"; J = pathlib.Path(os.environ["JAVA_HOME"]) / "bin"
LIBS = sorted((R / "libs").glob("*.jar")); assert LIBS, "run get-libs.py first"
run = lambda *a: subprocess.run([str(x) for x in a], check=True)
shutil.rmtree(O, ignore_errors=True); (O / "classes").mkdir(parents=True); (O / "dex").mkdir()
if os.environ.get("DOL_PLACES"): shutil.copytree(R / "assets", O / "assets"); (O / "assets/place.txt").write_text(os.environ["DOL_PLACES"].split()[0])   # only for tests: another address than GitHub
run(BT / "aapt2.exe", "compile", "--dir", R / "res", "-o", O / "res.zip")
run(BT / "aapt2.exe", "link", "-I", JAR, "--manifest", R / "AndroidManifest.xml", "-A", O / "assets" if os.environ.get("DOL_PLACES") else R / "assets", "--version-code", str(int(time.time() // 60)), "--java", O / "gen", "-o", O / "base.apk", O / "res.zip")
run(J / "javac.exe", "-encoding", "UTF-8", "--release", "8", "-Xlint:-options", "-nowarn", "-cp", os.pathsep.join(map(str, [JAR, *LIBS])), "-d", O / "classes", *(R / "src").rglob("*.java"), *(O / "gen").rglob("*.java"))
run(J / "jar.exe", "cf", O / "app.jar", "-C", O / "classes", ".")
run(J / "java.exe", "-cp", BT / "lib/d8.jar", "com.android.tools.r8.R8", "--release", "--min-api", "24", "--lib", JAR, "--pg-conf", R / "keep.txt", "--output", O / "dex", O / "app.jar", *LIBS)
with zipfile.ZipFile(O / "base.apk", "a", zipfile.ZIP_DEFLATED) as z: z.write(O / "dex/classes.dex", "classes.dex")
run(BT / "zipalign.exe", "-f", "4", O / "base.apk", O / "aligned.apk")
KEY = R.parent / "tv-app/signing.keystore"   # both apps have the same key
if not KEY.exists(): run(J / "keytool.exe", "-genkeypair", "-keystore", KEY, "-storepass", "android", "-keypass", "android", "-alias", "p1", "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000", "-dname", "CN=Player One")
run(J / "java.exe", "-jar", BT / "lib/apksigner.jar", "sign", "--ks", KEY, "--ks-pass", "pass:android", "--out", R / "dog-on-loop-phone.apk", O / "aligned.apk")
A = R.parent / "tv-app/assets"; shutil.copy(R / "dog-on-loop-phone.apk", A / "phone.apk"); (A / "phone.txt").write_text(str(int(os.environ.get("V") or subprocess.run([str(BT / "aapt2.exe"), "dump", "badging", str(R / "dog-on-loop-phone.apk")], capture_output=True, text=True, encoding="utf-8").stdout.split("versionCode='")[1].split("'")[0])))   # the TV hands the app to phones and tells them when there is a newer one
print("Built", (R / "dog-on-loop-phone.apk").stat().st_size // 1024, "KB")
