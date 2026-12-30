"""Makes the wallpapers that move: short films without sound that run in a circle without a visible seam.
All footage is in the public domain: films by the US National Park Service (Yosemite) and by NASA.
  python make-moving.py <folder with yose1.mp4 yose2.mp4 earth.mp4 sun.mp4> <folder for the results> [names]
Writes <name>.mp4, <name>.jpg (its first picture), <name>.s.jpg (small) and assets/moving.txt.
Where the footage comes from:
  yose1, yose2  nps.gov/yose/learn/photosmultimedia/b-roll.htm
  earth         images.nasa.gov, jsc2023m000111 "Earth in 4K, Space Station Expedition 67-68"
  sun           images.nasa.gov, GSFC_20160212_SDO_m12144_Year6"""
import pathlib, subprocess, sys
from concurrent.futures import ThreadPoolExecutor
NPS, JSC, SDO = "National Park Service", "NASA", "NASA, Solar Dynamics Observatory"
WIDE = "crop=1620:911"
CLIPS = [  # name, title, film, from, to, seconds of overlap, credit, crop
    ("earth-nile", "Earth · The Nile at Night", "earth", 2903, 2924, 2.5, JSC, WIDE),
    ("earth-lights", "Earth · City Lights", "earth", 2201, 2222.5, 2.5, JSC, WIDE),
    ("earth-aurora", "Earth · Aurora", "earth", 1967, 1986, 2.5, JSC, WIDE),
    ("earth-moonlight", "Earth · By Moonlight", "earth", 22, 44, 2.5, JSC, WIDE),
    ("earth-sunrise", "Earth · Sun over the Edge", "earth", 2988, 3011, 2.5, JSC, WIDE),
    ("earth-clouds", "Earth · Sea of Clouds", "earth", 1512, 1534, 2.5, JSC, WIDE),
    ("earth-coast", "Earth · Coast and Desert", "earth", 740, 762, 2.5, JSC, WIDE),
    ("earth-window", "Earth · Through the Window", "earth", 1580, 1602, 2.5, JSC, WIDE),
    ("sun-alive", "The Sun · Alive", "sun", 12, 34, 2.5, SDO, "null"),
    ("yosemite-rainbow", "Yosemite · Rainbow in the Mist", "yose2", 35.1, 40.5, 1.2, NPS, "null"),
    ("yosemite-fall", "Yosemite · The Upper Fall", "yose2", 393.7, 402.9, 1.5, NPS, "null"),
    ("yosemite-vernal", "Yosemite · Vernal Fall", "yose2", 409.0, 416.1, 1.4, NPS, "null"),
    ("yosemite-spring", "Yosemite · Falls in Spring", "yose1", 32.5, 41.0, 1.5, NPS, "null"),
    ("yosemite-river", "Yosemite · The Quiet River", "yose1", 105.1, 113.1, 1.5, NPS, "null"),
    ("yosemite-valley", "Yosemite · The Valley", "yose1", 0.1, 8.4, 1.5, NPS, "null"),
    ("yosemite-lake", "Yosemite · Mountain Lake", "yose2", 10.1, 15.0, 1.2, NPS, "null"),
    ("yosemite-autumn", "Yosemite · Autumn Stream", "yose2", 416.5, 420.9, 1.2, NPS, "null"),
    ("yosemite-rapids", "Yosemite · White Water", "yose2", 461.0, 465.5, 1.2, NPS, "null"),
]
def make(c):
    name, title, film, a, b, x, credit, crop = c; n = round(b - a, 3); out = TO / name
    fit = f"{crop},scale=1920:1080:flags=lanczos,setsar=1,fps=30,format=yuv420p"
    f = f"[0:v]{fit},split[p][q];[p]trim={x}:{n},setpts=PTS-STARTPTS,fps=30[m];[q]trim=0:{x},setpts=PTS-STARTPTS,fps=30[h];[m][h]xfade=transition=fade:duration={x - .034:.3f}:offset={n - 2 * x:.3f},format=yuv420p[o]"
    run = lambda *k: subprocess.run(["ffmpeg", "-v", "error", "-y", *map(str, k)], check=True)
    run("-ss", a, "-t", n, "-i", FROM / f"{film}.mp4", "-filter_complex", f, "-map", "[o]", "-an", "-c:v", "libx264", "-threads", 4, "-preset", "medium", "-crf", 22, "-maxrate", "4.6M", "-bufsize", "9M", "-profile:v", "high", "-level", "4.1", "-g", 60, "-bf", 2, "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", f"{out}.mp4")
    run("-i", f"{out}.mp4", "-frames:v", 1, "-q:v", 2, f"{out}.jpg"); run("-i", f"{out}.jpg", "-vf", "scale=480:270:flags=area", "-q:v", 4, f"{out}.s.jpg")
    return f"{name}: {(TO / (name + '.mp4')).stat().st_size / 1e6:.1f} MB"
if __name__ == "__main__":
    FROM, TO = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]); TO.mkdir(parents=True, exist_ok=True); only = sys.argv[3:]
    with ThreadPoolExecutor(3) as e:
        for r in e.map(make, [c for c in CLIPS if not only or c[0] in only]): print(r, flush=True)
    (pathlib.Path(__file__).parent / "assets/moving.txt").write_text("".join(f"{c[0]}|{c[1]}|{c[6]}\n" for c in CLIPS), encoding="utf-8", newline="\n")
