import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
ORDER = ["soccer", "high-jump", "boxing",
         "swimming", "tennis", "fencing",
         "long-jump", "rings", "short-track",
         "table-tennis", "diving", "taekwondo",
         "badminton", "weightlifting", "cycling",
         "basketball", "rhythmic-ribbon", "sprint",
         "climbing", "baseball", "volleyball"]
def render(tiledir, out, scale=3, W=402, H=874):
    w, h = W*scale, H*scale
    deep = (14, 23, 48)
    img = Image.new("RGB", (w, h), deep)
    side = W/3*scale; gap = 2*scale
    for i, tid in enumerate(ORDER):
        r, c = divmod(i, 3)
        t = Image.open(f"{tiledir}/tile-{tid}.jpg").resize((int(side-gap), int(side-gap)), Image.LANCZOS)
        img.paste(t, (int(c*side + gap/2), int(r*side + gap/2)))
    # glow behind logo: radial deep 0.62 -> 0, radius = logoWidth*0.8, y squashed 0.42
    logo_w = min(280, W-72)*scale; radius = logo_w*0.8; cy = h/2
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    d = np.sqrt(((xx - w/2)/radius)**2 + ((yy - cy)/(radius*0.42))**2)
    alpha = np.clip(1 - d, 0, 1) * 0.62
    arr = np.asarray(img).astype(float)
    arr = arr*(1-alpha[...,None]) + np.array(deep)[None,None,:]*alpha[...,None]
    img = Image.fromarray(arr.round().astype('uint8'))
    logo = Image.open("old/splash-logo.png").convert("RGBA")
    lw = int(logo_w); lh = int(logo.height * lw / logo.width)
    logo = logo.resize((lw, lh), Image.LANCZOS)
    img.paste(logo, (int(w/2 - lw/2), int(cy - lh/2)), logo)
    img.save(out, quality=88)
render("tiles_plain", "mosaic_plain.jpg"); render("tiles_stretch", "mosaic_stretch.jpg")
for f in ("mosaic_plain.jpg", "mosaic_stretch.jpg"):
    Image.open(f).resize((402, 874), Image.LANCZOS).save(f.replace(".jpg", "_small.jpg"), quality=85)
