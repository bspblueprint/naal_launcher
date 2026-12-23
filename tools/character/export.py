"""Turns the rendered pictures into the app's frames.  usage: export.py rendered_folder app/src/main/assets/people"""
import sys, os, glob
from concurrent.futures import ProcessPoolExecutor
from PIL import Image

SIZE = 512


def one(job):
    f, dst = job
    im = Image.open(f)
    if im.size != (SIZE, SIZE):  # all alike, or the people would flicker between sharper and softer pictures
        im = im.convert("RGBa").resize((SIZE, SIZE), Image.BICUBIC).convert("RGBA")  # RGBa keeps the edges clean
    im.save(os.path.join(dst, os.path.basename(f)[:-4] + ".webp"), quality=82, alpha_quality=88, method=6)


if __name__ == "__main__":
    src, dst = sys.argv[1:3]
    os.makedirs(dst, exist_ok=True)
    # only the clips that were rendered are replaced
    clips = {os.path.basename(f).rsplit("_", 1)[0] for f in glob.glob(src + "/*.png")}
    for f in glob.glob(dst + "/*.webp"):
        if os.path.basename(f).rsplit("_", 1)[0] in clips:
            os.remove(f)
    with ProcessPoolExecutor() as pool:
        list(pool.map(one, [(f, dst) for f in sorted(glob.glob(src + "/*.png"))]))
