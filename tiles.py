import sys, os
import numpy as np
from PIL import Image
DARK = np.array([10, 18, 40], float); LIGHT = np.array([74, 98, 160], float)
PICK = {  # tile id -> raw file
 "sprint": "01-sprint", "long-jump": "02-long-jump", "high-jump": "03-high-jump", "swimming": "04-swimming",
 "diving": "05-diving", "short-track": "06-short-track", "basketball": "07-basketball-b", "soccer": "08-soccer",
 "volleyball": "09-volleyball-b", "tennis": "10-tennis", "badminton": "11-badminton", "table-tennis": "12-table-tennis",
 "baseball": "13-baseball", "taekwondo": "14-taekwondo", "boxing": "15-boxing", "fencing": "16-fencing",
 "rings": "17-rings", "rhythmic-ribbon": "18-ribbon", "weightlifting": "19-weightlifting", "climbing": "20-climbing",
 "cycling": "21-cycling-b",
}
def tint(rgb, stretch):
    a = np.asarray(rgb).astype(float)
    L = (a @ [0.299, 0.587, 0.114]) / 255.0
    if stretch:
        lo, hi = np.percentile(L, [1, 99.5])
        L = np.clip((L - lo) / max(hi - lo, 1e-3), 0, 1)
    base = DARK + np.outer(L.ravel(), LIGHT - DARK).reshape(a.shape)
    out = 0.88 * base + 0.12 * a
    return Image.fromarray(np.clip(out.round(), 0, 255).astype('uint8'))
def build(outdir, stretch, side=384):
    os.makedirs(outdir, exist_ok=True)
    for tid, raw in PICK.items():
        im = Image.open(f"raw/{raw}.png").convert("RGB").resize((side, side), Image.LANCZOS)
        tint(im, stretch).save(f"{outdir}/tile-{tid}.jpg", quality=80, optimize=True, subsampling=2)
if __name__ == "__main__":
    build("tiles_plain", False); build("tiles_stretch", True)
    for d in ("tiles_plain", "tiles_stretch"):
        sizes = [os.path.getsize(f"{d}/{f}") for f in os.listdir(d)]
        print(d, len(sizes), "files, KB min/avg/max", min(sizes)//1024, sum(sizes)//len(sizes)//1024, max(sizes)//1024)
