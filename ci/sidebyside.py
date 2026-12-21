#!/usr/bin/env python3
"""Puts one of our screenshots next to the FilGoal reference shot, with labels."""
import sys
from PIL import Image, ImageDraw, ImageFont

ours, theirs, out, our_label, their_label = sys.argv[1:6]
H = 1500
def fit(p):
    im = Image.open(p).convert("RGB")
    w = int(im.width * H / im.height)
    return im.resize((w, H), Image.LANCZOS)

a, b = fit(ours), fit(theirs)
pad, top = 24, 64
canvas = Image.new("RGB", (a.width + b.width + pad * 3, H + top + pad), (24, 16, 32))
canvas.paste(b, (pad, top))
canvas.paste(a, (pad * 2 + b.width, top))
d = ImageDraw.Draw(canvas)
try:
    font = ImageFont.truetype("/workspace/ingoal2/app/assets/Almarai-Bold.ttf", 30)
except Exception:
    font = ImageFont.load_default()
d.text((pad, 18), their_label, fill=(242, 198, 77), font=font)
d.text((pad * 2 + b.width, 18), our_label, fill=(242, 198, 77), font=font)
canvas.save(out, quality=90)
print(out, canvas.size)
