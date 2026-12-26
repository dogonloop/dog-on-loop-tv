# The logo of both apps, drawn from the dog's 16 x 16 pixels: sharp at any size, whole in a circle as well as in a square.
import json, pathlib
from PIL import Image, ImageDraw, ImageFont, ImageFilter
R = pathlib.Path(__file__).resolve().parent.parent; g = json.load(open(R / "logo/dog.json")); C1, C2 = (122, 92, 226), (38, 20, 96); PX, OX, OY = 4.05, 54 - 8 * 4.05, 27.5   # in units of Android's 108 x 108 icon
rows = [r[:] for r in g]; rows += [["", "", ""] + ["E0A866"] * 10 + ["", "", ""]] * 0
def runs(rows, want=None):
    for y, r in enumerate(rows):
        x = 0
        while x < 16:
            c = r[x]; k = x
            while k < 16 and r[k] == c: k += 1
            if c and (want is None or c in want): yield c, x, y, k - x
            x = k
body = [r[:] for r in rows[:14]]; last = [c if c else "" for c in rows[13]]; body += [last] * 8   # the chest goes on to the lower edge, whatever shape the phone cuts out
def path(cells): return "".join("M%.2f,%.2fh%.2fv%.2fh-%.2fz" % (OX + x * PX, OY + y * PX, w * PX + .03, PX + .03, w * PX + .03) for _, x, y, w in cells)
cols = []; [cols.append(c) for r in body for c in r if c and c not in cols]
H = '<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
fg = H + "".join('  <path android:fillColor="#%s" android:pathData="%s"/>\n' % (c, path(runs(body, {c}))) for c in cols) + "</vector>\n"
hx = lambda c: "#%02X%02X%02X" % c
bg = H + '  <path android:pathData="M0,0h108v108h-108z"><aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="54" android:centerY="38" android:gradientRadius="74" android:startColor="%s" android:endColor="%s"/></aapt:attr></path>\n</vector>\n' % (hx(C1), hx(C2))
dark = {c for c in cols if int(c[:2], 16) < 60}; mono = H + '  <path android:fillColor="#FFFFFFFF" android:pathData="%s"/>\n  <path android:fillColor="#88FFFFFF" android:pathData="%s"/>\n</vector>\n' % (path(z for z in runs(body) if z[0] not in dark and z[0][:2] not in ("8A", "F0")), path(z for z in runs(body) if z[0][:2] in ("8A",)))
ad = '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n  <background android:drawable="@drawable/icon_back"/>\n  <foreground android:drawable="@drawable/icon_dog"/>\n  <monochrome android:drawable="@drawable/icon_mono"/>\n</adaptive-icon>\n'
def back(w, h, cx, cy, r, k=1):
    im = Image.new("RGB", (160, 90 if w != h else 160)); a, b = im.size
    for y in range(b):
        for x in range(a): t = min(1, (((x / a - cx) * w / h) ** 2 + (y / b - cy) ** 2) ** .5 / r); im.putpixel((x, y), tuple(int(p + (q - p) * t) for p, q in zip(C1, C2)))
    return im.resize((w, h), Image.BICUBIC).convert("RGBA")
def dog(im, px, ox, oy, rows):
    d = ImageDraw.Draw(im)
    for c, x, y, w in runs(rows): d.rectangle((round(ox + x * px), round(oy + y * px), round(ox + (x + w) * px) - 1, round(oy + (y + 1) * px) - 1), fill="#" + c)
def full(n=1080): im = back(n, n, .5, .35, .69); dog(im, PX * n / 108, OX * n / 108, OY * n / 108, body); return im
def cut(n, round_=.23, circle=False):
    im = full(); k = 180; im = im.crop((k, k, 1080 - k, 1080 - k)); m = Image.new("L", im.size); d = ImageDraw.Draw(m); b = (0, 0, im.width - 1, im.height - 1); d.ellipse(b, fill=255) if circle else d.rounded_rectangle(b, im.width * round_, fill=255); o = Image.new("RGBA", im.size); o.paste(im, (0, 0), m); return o.resize((n, n), Image.LANCZOS)
def banner(k):
    w, h = 320 * k, 180 * k; im = back(w, h, .25, .45, 1.5); dog(im, 7 * k, 14 * k, 41 * k, [r[:] for r in g[:14]] + [last] * 8); d = ImageDraw.Draw(im); f = lambda s, n: ImageFont.truetype(str(R / ("tv-app/assets/fonts/outfit%d.ttf" % n)), s * k); d.text((142 * k, 48 * k), "Dog on", font=f(40, 700), fill="#FFFFFF"); d.text((142 * k, 88 * k), "Loop TV", font=f(40, 700), fill="#FFFFFF"); return im.convert("RGB")
if __name__ == "__main__":
    for app, png in (("tv-app", "drawable-xhdpi"), ("phone-app", "drawable-xxxhdpi")):
        q = R / app / "res"; (q / "drawable-anydpi-v26").mkdir(parents=True, exist_ok=True); (q / "drawable").mkdir(exist_ok=True); (q / "drawable-v24").mkdir(exist_ok=True); (q / png).mkdir(exist_ok=True)
        (q / "drawable-anydpi-v26/icon.xml").write_text(ad); (q / "drawable-v24/icon_dog.xml").write_text(fg); (q / "drawable-v24/icon_back.xml").write_text(bg); (q / "drawable-v24/icon_mono.xml").write_text(mono)
        old = q / "drawable/icon.png"; old.unlink(missing_ok=True); cut(192).save(q / png / "icon.png")
    t = R / "tv-app/res"; (t / "drawable-xxxhdpi").mkdir(exist_ok=True); banner(1).save(t / "drawable-xhdpi/banner.png"); banner(2).save(t / "drawable-xxxhdpi/banner.png")
    cut(192).save(R / "tv-app/assets/phone-icon.png"); cut(256).save(R / "website/media/icon.png"); cut(512).save(R / "logo/logo.png"); full().save(R / "logo/logo-square.png"); cut(256).save(R / "installer/app/dog.ico", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (256, 256)])
