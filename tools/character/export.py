"""Turns the rendered pictures into the app's frames.  usage: export.py rendered_folder app/src/main/assets/people"""
import sys, os, glob
from PIL import Image
src, dst = sys.argv[1:3]
os.makedirs(dst, exist_ok=True)
for f in glob.glob(dst + "/*.webp"):
    os.remove(f)
for f in sorted(glob.glob(src + "/*.png")):
    Image.open(f).save(os.path.join(dst, os.path.basename(f)[:-4] + ".webp"), quality=82, alpha_quality=88, method=6)
