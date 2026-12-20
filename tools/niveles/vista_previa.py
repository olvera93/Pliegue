"""Dibuja las hojas de app/src/main/java/com/pliegue/game/puzzle/Chapter1.kt en vista_previa.png."""
import os, re
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
KT = os.path.join(AQUI, "..", "..", "app/src/main/java/com/pliegue/game/puzzle/Chapter1.kt")
A, HR, SR, DR, S = 1.5, 0.085, 0.075, 0.04, 200

src = open(KT).read()
niveles = re.findall(r'number = (\d+),.*?title = "(.*?)",.*?par = (\d+),.*?dots = (.*?),\n.*?holes = (.*?),\n.*?stains = (.*?),\n', src, re.S)
vec = lambda t: [(float(x), float(y)) for x, y in re.findall(r"Vec2\(([\d.]+)f, ([\d.]+)f\)", t)]
img = Image.new("RGB", (6 * (S + 20) + 20, 2 * (int(S * A) + 60) + 20), (220, 212, 197))
d = ImageDraw.Draw(img)
for k, (num, titulo, par, dots, holes, stains) in enumerate(niveles):
    ox, oy = 20 + (k % 6) * (S + 20), 40 + (k // 6) * (int(S * A) + 60)
    d.rectangle([ox, oy, ox + S, oy + int(S * A)], fill=(244, 240, 231))
    P = lambda p: (ox + p[0] * S, oy + p[1] * S)
    def circ(p, r, **kw):
        c = P(p); d.ellipse([c[0] - r * S, c[1] - r * S, c[0] + r * S, c[1] + r * S], **kw)
    for s in vec(stains): circ(s, SR, fill=(150, 144, 134))
    for h in vec(holes): circ(h, HR, outline=(30, 29, 27), width=2)
    for p in vec(dots): circ(p, DR, fill=(30, 29, 27))
    d.text((ox, oy - 30), f"{num}. {titulo} (par {par})", fill=(30, 29, 27))
img.save(os.path.join(AQUI, "vista_previa.png"))
print(f"{len(niveles)} hojas dibujadas en vista_previa.png")
