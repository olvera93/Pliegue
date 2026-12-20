import math, sys, subprocess, wave
import numpy as np
import cv2
from PIL import Image, ImageDraw, ImageFont

W, H, FPS = 1080, 1920, 30
DUR = 15.5
SH = 16  # subpixel shift factor (shift=4)

def bgr(hexs):
    hexs = hexs.lstrip('#')
    r, g, b = int(hexs[0:2], 16), int(hexs[2:4], 16), int(hexs[4:6], 16)
    return (b, g, r)

C_BG = bgr('#DCD4C5')
C_PAPER = bgr('#F4F0E7')
C_FLAP = bgr('#E8E0D0')
C_FLAP_FRONT = bgr('#F4F0E7')
C_INK = bgr('#1E1D1B')
C_CREASE = bgr('#CBC3B4')
C_CREASE_FOLD = bgr('#B9B0A0')
C_ACCENT = bgr('#D4532F')
C_STAIN = bgr('#6B665E')
C_QUIET = bgr('#8A8479')

L, R, T, B = 70.0, 1010.0, 420.0, 1560.0
SHEET = [(L, T), (R, T), (R, B), (L, B)]

FONT_DIR = '/usr/share/fonts/opentype/inter/'

def font(name, size):
    return ImageFont.truetype(FONT_DIR + name, size)

_sprite_cache = {}
def text_sprite(text, fname, size, color_hex, tracking=0):
    key = (text, fname, size, color_hex, tracking)
    if key in _sprite_cache:
        return _sprite_cache[key]
    f = font(fname, size)
    # measure
    tmp = Image.new('RGBA', (10, 10))
    d = ImageDraw.Draw(tmp)
    if tracking:
        widths = [d.textlength(ch, font=f) for ch in text]
        tw = int(sum(widths) + tracking * (len(text) - 1)) + 8
    else:
        tw = int(d.textlength(text, font=f)) + 8
    asc, desc = f.getmetrics()
    th = asc + desc + 8
    im = Image.new('RGBA', (tw, th), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    rgb = tuple(int(color_hex.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4))
    if tracking:
        x = 4
        for ch, wch in zip(text, widths):
            d.text((x, 4), ch, font=f, fill=rgb + (255,))
            x += wch + tracking
    else:
        d.text((4, 4), text, font=f, fill=rgb + (255,))
    arr = np.array(im)
    sprite = (arr[..., [2, 1, 0]].astype(np.float32), arr[..., 3:4].astype(np.float32) / 255.0, asc)
    _sprite_cache[key] = sprite
    return sprite

def draw_text(frame, text, fname, size, color_hex, x, y, anchor='mm', alpha=1.0, tracking=0):
    """anchor: 'mm' center/middle, 'lm' left/middle, 'rm' right/middle (y = visual middle of caps)."""
    if alpha <= 0.003:
        return
    rgb, a, asc = text_sprite(text, fname, size, color_hex, tracking)
    h, w = a.shape[:2]
    cap_mid = 4 + asc * 0.62  # approx middle of lowercase/caps band
    if anchor[0] == 'm':
        x0 = x - w / 2
    elif anchor[0] == 'l':
        x0 = x - 4
    else:
        x0 = x - w + 4
    y0 = y - cap_mid
    x0, y0 = int(round(x0)), int(round(y0))
    fx0, fy0 = max(x0, 0), max(y0, 0)
    fx1, fy1 = min(x0 + w, W), min(y0 + h, H)
    if fx1 <= fx0 or fy1 <= fy0:
        return
    sx0, sy0 = fx0 - x0, fy0 - y0
    sub_a = a[sy0:sy0 + (fy1 - fy0), sx0:sx0 + (fx1 - fx0)] * alpha
    sub_rgb = rgb[sy0:sy0 + (fy1 - fy0), sx0:sx0 + (fx1 - fx0)]
    region = frame[fy0:fy1, fx0:fx1].astype(np.float32)
    region = region * (1 - sub_a) + sub_rgb * sub_a
    frame[fy0:fy1, fx0:fx1] = region.astype(np.uint8)

def P(pts):
    return np.array([[int(round(x * SH)), int(round(y * SH))] for x, y in pts], dtype=np.int32)

def fill_poly(img, pts, color):
    if len(pts) >= 3:
        cv2.fillPoly(img, [P(pts)], color, lineType=cv2.LINE_AA, shift=4)

def circle(img, c, r, color, thickness=-1):
    cv2.circle(img, (int(round(c[0] * SH)), int(round(c[1] * SH))), int(round(r * SH)), color,
               thickness, lineType=cv2.LINE_AA, shift=4)

def line(img, a, b, color, th):
    cv2.line(img, (int(round(a[0] * SH)), int(round(a[1] * SH))), (int(round(b[0] * SH)), int(round(b[1] * SH))),
             color, th, lineType=cv2.LINE_AA, shift=4)

def blend(frame, alpha, drawfn, bbox=None):
    if alpha <= 0.003:
        return
    if bbox is None:
        x0, y0, x1, y1 = 0, 0, W, H
    else:
        x0, y0, x1, y1 = [int(v) for v in bbox]
        x0, y0 = max(x0, 0), max(y0, 0)
        x1, y1 = min(x1, W), min(y1, H)
        if x1 <= x0 or y1 <= y0:
            return
    roi = frame[y0:y1, x0:x1]
    over = roi.copy()
    # draw on a full-size view offset: use a translated canvas
    drawfn(over, -x0, -y0)
    if alpha >= 0.997:
        frame[y0:y1, x0:x1] = over
    else:
        cv2.addWeighted(over, alpha, roi, 1 - alpha, 0, dst=roi)

# ---------- geometry ----------
def sub(a, b): return (a[0] - b[0], a[1] - b[1])
def add(a, b): return (a[0] + b[0], a[1] + b[1])
def mul(a, s): return (a[0] * s, a[1] * s)
def dot(a, b): return a[0] * b[0] + a[1] * b[1]
def length(a): return math.hypot(a[0], a[1])
def lerp(a, b, t): return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)

def fold_frame(A, Bp):
    M = mul(add(A, Bp), 0.5)
    d = sub(Bp, A)
    ln = length(d)
    n = (d[0] / ln, d[1] / ln)
    return M, n

def side(Pt, M, n):
    return dot(sub(Pt, M), n)

def clip_poly(poly, M, n, keep_flap):
    """keep_flap True -> keep side(P)<0 (A side). Sutherland–Hodgman with one plane."""
    out = []
    k = len(poly)
    for i in range(k):
        cur, nxt = poly[i], poly[(i + 1) % k]
        sc, sn = side(cur, M, n), side(nxt, M, n)
        if keep_flap:
            sc, sn = -sc, -sn
        cin, nin = sc >= 0, sn >= 0
        if cin:
            out.append(cur)
        if cin != nin:
            t = sc / (sc - sn)
            out.append(lerp(cur, nxt, t))
    return out

def q_of(Pt, M, n, t):
    """Faux-3D fold: t=0 original, t=1 fully reflected."""
    s = side(Pt, M, n)
    k = (1 - math.cos(math.pi * t))
    return sub(Pt, mul(n, k * s))

def crease_segment(M, n):
    dvec = (-n[1], n[0])
    # intersect line M + s*dvec with sheet rect
    ts = []
    for (px, py), (qx, qy) in zip(SHEET, SHEET[1:] + SHEET[:1]):
        e = (qx - px, qy - py)
        den = dvec[0] * e[1] - dvec[1] * e[0]
        if abs(den) < 1e-9:
            continue
        w = (px - M[0], py - M[1])
        s = (w[0] * e[1] - w[1] * e[0]) / den
        u = (w[0] * dvec[1] - w[1] * dvec[0]) / den
        if -1e-6 <= u <= 1 + 1e-6:
            ts.append(s)
    if len(ts) < 2:
        return None
    return add(M, mul(dvec, min(ts))), add(M, mul(dvec, max(ts)))

def clip_segment(a, b, M, n, keep_flap):
    sa, sb = side(a, M, n), side(b, M, n)
    if keep_flap:
        sa, sb = -sa, -sb
    if sa < 0 and sb < 0:
        return None
    if sa >= 0 and sb >= 0:
        return a, b
    t = sa / (sa - sb)
    m = lerp(a, b, t)
    return (a, m) if sa >= 0 else (m, b)

def ease(t):
    t = min(max(t, 0.0), 1.0)
    return 4 * t * t * t if t < 0.5 else 1 - (-2 * t + 2) ** 3 / 2

def ease_out(t):
    t = min(max(t, 0.0), 1.0)
    return 1 - (1 - t) ** 3

def clamp01(x): return min(max(x, 0.0), 1.0)

def ramp(t, t0, t1):
    if t1 == t0:
        return 1.0 if t >= t1 else 0.0
    return clamp01((t - t0) / (t1 - t0))

def reflect(Pt, M, n):
    return sub(Pt, mul(n, 2 * side(Pt, M, n)))

# ---------- scene data ----------
HOLE_R = 36.0
DOT_R = 17.0

def make_fold(A, Bf, dots, t_in, t_drag0, t_drag1, t_unf0, overshoot=None, gain='+100', mult='', perfect=False):
    M, n = fold_frame(A, Bf)
    holes = [reflect(d, M, n) for d in dots]
    for h in holes:
        assert L + 50 < h[0] < R - 50 and T + 50 < h[1] < B - 50, h
        assert side(h, M, n) > 0
    for d in dots:
        assert side(d, M, n) < 0
    return dict(A=A, Bf=Bf, dots=dots, holes=holes, t_in=t_in, t_drag0=t_drag0, t_drag1=t_drag1,
                t_unf0=t_unf0, t_unf1=t_unf0 + 0.32, t_out0=t_unf0 + 0.32, t_out1=t_unf0 + 0.65,
                overshoot=overshoot, gain=gain, mult=mult, perfect=perfect, M=M, n=n)

INTRO = dict(A=(R, B), Bf=(780.0, 1300.0), t_drag0=0.35, t_drag1=1.15, t_unf0=1.5)
im_, in_ = fold_frame(INTRO['A'], INTRO['Bf'])
INTRO['M'], INTRO['n'] = im_, in_
INTRO['t_unf1'] = INTRO['t_unf0'] + 0.32

FOLDS = [
    make_fold((L, 990.0), (890.0, 990.0), [(250.0, 860.0)],
              t_in=2.0, t_drag0=2.6, t_drag1=3.8, t_unf0=4.2, gain='+100'),
    make_fold((R, 1300.0), (640.0, 1000.0), [(900.0, 1410.0), (960.0, 1230.0)],
              t_in=5.0, t_drag0=5.5, t_drag1=6.8, t_unf0=7.3, gain='+480', mult='×2'),
    make_fold((400.0, T), (560.0, 990.0), [(200.0, 510.0), (520.0, 560.0), (800.0, 490.0)],
              t_in=8.4, t_drag0=8.9, t_drag1=10.5, t_unf0=11.2, overshoot=(612.0, 1075.0),
              gain='+1.450', mult='×3', perfect=True),
]
STAIN = dict(pos=(450.0, 925.0), r=44.0, t_in=8.4)

SCORES = [(0.0, 0), (3.8, 100), (6.8, 580), (10.5, 2030)]
STREAK = [(0.0, '×1'), (3.8, '×1,2'), (6.8, '×1,5'), (10.5, '×2')]

CAPTIONS = [
    (2.15, 4.85, 'Dobla el papel.'),
    (5.15, 8.25, 'Un doblez puede llevar varios.'),
    (8.55, 12.0, 'Tres a la vez. Esquiva las manchas.'),
    (12.55, 14.05, 'Partidas de 45 segundos.'),
]

def drag_point(f, t):
    u = ramp(t, f['t_drag0'], f['t_drag1'])
    if f.get('overshoot'):
        if u < 0.72:
            return lerp(f['A'], f['overshoot'], ease(u / 0.72))
        return lerp(f['overshoot'], f['Bf'], ease((u - 0.72) / 0.28))
    return lerp(f['A'], f['Bf'], ease(u))

# stain sprite (hatched)
def make_stain_sprite(r):
    s = 4
    size = int(2 * r + 8)
    im = Image.new('L', (size * s, size * s), 0)
    d = ImageDraw.Draw(im)
    c = size * s / 2
    d.ellipse([c - r * s, c - r * s, c + r * s, c + r * s], fill=70)
    hatch = Image.new('L', im.size, 0)
    hd = ImageDraw.Draw(hatch)
    for k in range(-size * s, size * s * 2, 11 * s):
        hd.line([(k, 0), (k + size * s, size * s)], fill=255, width=3 * s)
    mask = Image.new('L', im.size, 0)
    ImageDraw.Draw(mask).ellipse([c - r * s, c - r * s, c + r * s, c + r * s], fill=255)
    from PIL import ImageChops
    hatch = ImageChops.multiply(hatch, mask)
    im = ImageChops.lighter(im, hatch)
    ring = Image.new('L', im.size, 0)
    ImageDraw.Draw(ring).ellipse([c - r * s, c - r * s, c + r * s, c + r * s], outline=255, width=3 * s)
    im = ImageChops.lighter(im, ring)
    im = im.resize((size, size), Image.LANCZOS)
    return np.array(im).astype(np.float32)[..., None] / 255.0

STAIN_A = make_stain_sprite(STAIN['r'])

def draw_stain(frame, alpha):
    if alpha <= 0.003:
        return
    a = STAIN_A * alpha
    hh, ww = a.shape[:2]
    x0 = int(round(STAIN['pos'][0] - ww / 2))
    y0 = int(round(STAIN['pos'][1] - hh / 2))
    region = frame[y0:y0 + hh, x0:x0 + ww].astype(np.float32)
    col = np.array(C_STAIN, dtype=np.float32)
    frame[y0:y0 + hh, x0:x0 + ww] = (region * (1 - a) + col * a).astype(np.uint8)

def value_at(table, t):
    v = table[0][1]
    for tt, vv in table:
        if t >= tt:
            v = vv
    return v

def fmt_score(v):
    return f'{v:,}'.replace(',', '.')

def score_display(t):
    # animated count-up over 0.5 s after each gain
    prev = 0
    for i, (tt, vv) in enumerate(SCORES):
        if t < tt:
            break
        prev_v = SCORES[i - 1][1] if i > 0 else 0
        u = ease_out(ramp(t, tt, tt + 0.55))
        prev = int(round(prev_v + (vv - prev_v) * u))
    return prev

# ---------- render ----------
BASE = np.zeros((H, W, 3), np.uint8)
BASE[:] = C_BG

def draw_sheet_and_fold(frame, t, creases, active):
    """active: dict with M, n, k (fold amount 0..1) or None."""
    if active is None:
        fill_poly(frame, SHEET, C_PAPER)
        for a, b in creases:
            line(frame, a, b, C_CREASE, 3)
        return None
    M, n, k = active['M'], active['n'], active['k']
    fixed = clip_poly(SHEET, M, n, keep_flap=False)
    flap = clip_poly(SHEET, M, n, keep_flap=True)
    fill_poly(frame, fixed, C_PAPER)
    for a, b in creases:
        seg = clip_segment(a, b, M, n, keep_flap=False)
        if seg:
            line(frame, seg[0], seg[1], C_CREASE, 3)
    if len(flap) < 3 or k <= 0.001:
        return None
    moved = [q_of(p, M, n, k) for p in flap]
    # shadow (quarter-size blur)
    sw, shh = W // 4, H // 4
    m = np.zeros((shh, sw), np.uint8)
    off = (10.0 * math.sin(math.pi * k) + 6, 16.0 * math.sin(math.pi * k) + 8)
    pts = np.array([[(x + off[0]) / 4 * SH, (y + off[1]) / 4 * SH] for x, y in moved], dtype=np.int32)
    cv2.fillPoly(m, [pts], 255, lineType=cv2.LINE_AA, shift=4)
    m = cv2.GaussianBlur(m, (0, 0), 5)
    m = cv2.resize(m, (W, H), interpolation=cv2.INTER_LINEAR)
    strength = 0.20 * min(1.0, k * 2)
    mf = (m.astype(np.float32) * (strength / 255.0))[..., None]
    frame[:] = (frame.astype(np.float32) * (1 - mf)).astype(np.uint8)
    col = C_FLAP if k > 0.5 else C_FLAP_FRONT
    fill_poly(frame, moved, col)
    # old creases carried on the flap
    for a, b in creases:
        seg = clip_segment(a, b, M, n, keep_flap=True)
        if seg:
            line(frame, q_of(seg[0], M, n, k), q_of(seg[1], M, n, k), C_CREASE, 2)
    # fold edge
    cs = crease_segment(M, n)
    if cs:
        line(frame, cs[0], cs[1], C_CREASE_FOLD, 3)
    return moved

def render(t):
    frame = BASE.copy()
    creases = []
    if t >= INTRO['t_unf0']:
        cs = crease_segment(INTRO['M'], INTRO['n'])
        creases.append(cs)
    for f in FOLDS:
        if t >= f['t_unf0']:
            creases.append(crease_segment(f['M'], f['n']))

    # which fold is active
    active = None
    finger = None
    cur = None
    # intro corner fold
    if INTRO['t_drag0'] <= t < INTRO['t_unf1']:
        if t < INTRO['t_unf0']:
            u = ease(ramp(t, INTRO['t_drag0'], INTRO['t_drag1']))
            Bp = lerp(INTRO['A'], INTRO['Bf'], u)
            if length(sub(Bp, INTRO['A'])) > 3:
                M, n = fold_frame(INTRO['A'], Bp)
                active = dict(M=M, n=n, k=1.0)
        else:
            k = 1 - ease(ramp(t, INTRO['t_unf0'], INTRO['t_unf1']))
            active = dict(M=INTRO['M'], n=INTRO['n'], k=k)
        creases_draw = [c for c in creases]
    for f in FOLDS:
        if f['t_in'] <= t < f['t_out1'] + 0.01:
            cur = f
    if cur is not None:
        f = cur
        if f['t_drag0'] <= t < f['t_drag1']:
            Bp = drag_point(f, t)
            if length(sub(Bp, f['A'])) > 3:
                M, n = fold_frame(f['A'], Bp)
                active = dict(M=M, n=n, k=1.0)
            finger = Bp
        elif f['t_drag1'] <= t < f['t_unf0']:
            active = dict(M=f['M'], n=f['n'], k=1.0)
        elif f['t_unf0'] <= t < f['t_unf1']:
            k = 1 - ease(ramp(t, f['t_unf0'], f['t_unf1']))
            active = dict(M=f['M'], n=f['n'], k=k)
        # creases list excludes the current fold's crease while it is folded (drawn as edge)
    if active is not None and cur is not None and cur['t_unf0'] <= t:
        creases_eff = [c for c in creases if c is not None and c != crease_segment(cur['M'], cur['n'])]
    else:
        creases_eff = [c for c in creases if c is not None]
    if active is not None and t < INTRO['t_unf1'] + 0.01 and t >= INTRO['t_unf0']:
        creases_eff = [c for c in creases_eff if c != crease_segment(INTRO['M'], INTRO['n'])]

    draw_sheet_and_fold(frame, t, creases_eff, active)

    # ----- dots, holes, stain -----
    if t >= STAIN['t_in']:
        draw_stain(frame, ease_out(ramp(t, STAIN['t_in'], STAIN['t_in'] + 0.4)) * (1 - ramp(t, 11.6, 12.1)))

    if cur is not None:
        f = cur
        appear = ease_out(ramp(t, f['t_in'], f['t_in'] + 0.4))
        out = ramp(t, f['t_out0'], f['t_out1'])
        hit = t >= f['t_drag1']
        # current reflected positions for preview glow
        if active is not None:
            M, n, k = active['M'], active['n'], active['k']
        for i, (dpt, hpt) in enumerate(zip(f['dots'], f['holes'])):
            # hole
            if not hit:
                glow = False
                if active is not None and side(dpt, M, n) < 0 and k > 0.99:
                    rp = q_of(dpt, M, n, k)
                    glow = length(sub(rp, hpt)) < HOLE_R
                r = HOLE_R * (0.6 + 0.4 * appear)
                colr = C_ACCENT if glow else C_INK
                blend(frame, 0.10 * appear, lambda img, ox, oy: circle(img, (hpt[0] + ox, hpt[1] + oy), r, colr, -1),
                      (hpt[0] - 50, hpt[1] - 50, hpt[0] + 50, hpt[1] + 50))
                blend(frame, (0.95 if glow else 0.55) * appear,
                      lambda img, ox, oy: circle(img, (hpt[0] + ox, hpt[1] + oy), r, colr, 3 if not glow else 4),
                      (hpt[0] - 50, hpt[1] - 50, hpt[0] + 50, hpt[1] + 50))
            else:
                # filled hole, then shrink away
                fill_u = ease_out(ramp(t, f['t_drag1'], f['t_drag1'] + 0.22))
                rr = HOLE_R * (1.0 - 0.9 * ease(out))
                a_out = 1 - out
                blend(frame, a_out, lambda img, ox, oy: circle(img, (hpt[0] + ox, hpt[1] + oy), rr * (0.45 + 0.55 * fill_u), C_ACCENT, -1),
                      (hpt[0] - 60, hpt[1] - 60, hpt[0] + 60, hpt[1] + 60))
                # burst ring
                bu = ramp(t, f['t_drag1'], f['t_drag1'] + 0.6)
                if 0 < bu < 1:
                    br = HOLE_R + 70 * ease_out(bu)
                    blend(frame, 0.8 * (1 - bu), lambda img, ox, oy: circle(img, (hpt[0] + ox, hpt[1] + oy), br, C_ACCENT, 3),
                          (hpt[0] - 120, hpt[1] - 120, hpt[0] + 120, hpt[1] + 120))
                if f['perfect']:
                    pu = ramp(t, f['t_drag1'] + 0.08, f['t_drag1'] + 0.8)
                    if 0 < pu < 1:
                        br = HOLE_R + 120 * ease_out(pu)
                        blend(frame, 0.5 * (1 - pu), lambda img, ox, oy: circle(img, (hpt[0] + ox, hpt[1] + oy), br, C_ACCENT, 2),
                              (hpt[0] - 170, hpt[1] - 170, hpt[0] + 170, hpt[1] + 170))
            # dot
            if not hit:
                if active is not None and side(dpt, M, n) < 0:
                    pos = q_of(dpt, M, n, k)
                else:
                    pos = dpt
                rd = DOT_R * (0.4 + 0.6 * appear)
                blend(frame, appear, lambda img, ox, oy: circle(img, (pos[0] + ox, pos[1] + oy), rd, C_INK, -1),
                      (pos[0] - 40, pos[1] - 40, pos[0] + 40, pos[1] + 40))

        # floating gain text
        if hit:
            gu = ramp(t, f['t_drag1'] + 0.05, f['t_drag1'] + 1.1)
            if 0 < gu < 1:
                cx = sum(h[0] for h in f['holes']) / len(f['holes'])
                cy = min(h[1] for h in f['holes']) - 70
                a = min(1.0, gu * 6) * (1 - ramp(gu, 0.7, 1.0))
                yy = cy - 60 * ease_out(gu)
                if f['perfect']:
                    draw_text(frame, 'PERFECTO', 'Inter-SemiBold.otf', 34, '#D4532F', cx, yy - 62, alpha=a, tracking=6)
                draw_text(frame, f['gain'], 'Inter-SemiBold.otf', 64, '#D4532F', cx, yy, alpha=a)
                if f['mult']:
                    draw_text(frame, f['mult'], 'Inter-Medium.otf', 36, '#1E1D1B', cx, yy + 56, alpha=a * 0.8)

    # finger
    for f in FOLDS:
        fa_in = ramp(t, f['t_drag0'] - 0.25, f['t_drag0'])
        fa_out = ramp(t, f['t_drag1'], f['t_drag1'] + 0.25)
        if 0 < fa_in and fa_out < 1:
            if t < f['t_drag0']:
                pos = f['A']
                press = 0.0
            elif t < f['t_drag1']:
                pos = drag_point(f, t)
                press = 1.0
            else:
                pos = f['Bf']
                press = 1 - fa_out
            a = fa_in * (1 - fa_out)
            rr = 44 + 14 * (1 - fa_in) + 10 * fa_out
            blend(frame, 0.13 * a, lambda img, ox, oy: circle(img, (pos[0] + ox, pos[1] + oy), rr, C_INK, -1),
                  (pos[0] - 80, pos[1] - 80, pos[0] + 80, pos[1] + 80))
            blend(frame, 0.45 * a, lambda img, ox, oy: circle(img, (pos[0] + ox, pos[1] + oy), rr, C_INK, 3),
                  (pos[0] - 80, pos[1] - 80, pos[0] + 80, pos[1] + 80))
    # intro finger
    fa_in = ramp(t, INTRO['t_drag0'] - 0.25, INTRO['t_drag0'])
    fa_out = ramp(t, INTRO['t_drag1'] + 0.2, INTRO['t_drag1'] + 0.45)
    if 0 < fa_in and fa_out < 1:
        u = ease(ramp(t, INTRO['t_drag0'], INTRO['t_drag1']))
        pos = lerp(INTRO['A'], INTRO['Bf'], u)
        pos = (min(pos[0], R - 30), min(pos[1], B - 30)) if u < 0.05 else pos
        a = fa_in * (1 - fa_out)
        rr = 44 + 14 * (1 - fa_in) + 10 * fa_out
        blend(frame, 0.13 * a, lambda img, ox, oy: circle(img, (pos[0] + ox, pos[1] + oy), rr, C_INK, -1),
              (pos[0] - 80, pos[1] - 80, pos[0] + 80, pos[1] + 80))
        blend(frame, 0.45 * a, lambda img, ox, oy: circle(img, (pos[0] + ox, pos[1] + oy), rr, C_INK, 3),
              (pos[0] - 80, pos[1] - 80, pos[0] + 80, pos[1] + 80))

    # ----- intro wordmark -----
    wa = ramp(t, 0.0, 0.35) * (1 - ramp(t, 1.65, 2.05))
    if wa > 0:
        draw_text(frame, 'pliegue', 'InterDisplay-Light.otf', 168, '#1E1D1B', 540, 950, alpha=wa)
        draw_text(frame, 'Un doblez. Una decisión.', 'Inter-Regular.otf', 44, '#6B665E', 540, 1080, alpha=wa)

    # ----- HUD -----
    hud = ramp(t, 1.9, 2.3) * (1 - ramp(t, 12.2, 12.6))
    if hud > 0:
        draw_text(frame, fmt_score(score_display(t)), 'InterDisplay-Light.otf', 86, '#1E1D1B', L, 330, anchor='lm', alpha=hud)
        draw_text(frame, 'racha ' + value_at(STREAK, t), 'Inter-Medium.otf', 34, '#8A8479', R, 330, anchor='rm', alpha=hud)
        # time line
        tl = 1 - 0.85 * ramp(t, 2.3, 12.2)
        x1 = L + (R - L) * tl
        blend(frame, 0.15 * hud, lambda img, ox, oy: line(img, (L + ox, 386 + oy), (R + ox, 386 + oy), C_INK, 4), (0, 374, W, 399))
        blend(frame, 0.85 * hud, lambda img, ox, oy: line(img, (L + ox, 386 + oy), (x1 + ox, 386 + oy), C_INK, 4), (0, 374, W, 399))

    # ----- captions -----
    for t0, t1, txt in CAPTIONS:
        a = ramp(t, t0, t0 + 0.3) * (1 - ramp(t, t1 - 0.3, t1))
        if a > 0:
            dy = 18 * (1 - ease_out(ramp(t, t0, t0 + 0.35)))
            draw_text(frame, txt, 'Inter-Medium.otf', 50, '#1E1D1B', 540, 1648 + dy, alpha=a)

    # ----- outro: final score -----
    sa = ramp(t, 12.35, 12.8) * (1 - ramp(t, 13.95, 14.3))
    if sa > 0:
        blend(frame, 0.82 * sa, lambda img, ox, oy: fill_poly(img, [(L + ox, T + oy), (R + ox, T + oy), (R + ox, B + oy), (L + ox, B + oy)], C_PAPER))
        draw_text(frame, '2.030', 'InterDisplay-Light.otf', 210, '#1E1D1B', 540, 990, alpha=sa)
        draw_text(frame, 'puntos  ·  4 pliegues', 'Inter-Regular.otf', 42, '#6B665E', 540, 1140, alpha=sa)
        draw_text(frame, 'NUEVO RÉCORD', 'Inter-SemiBold.otf', 34, '#D4532F', 540, 830, alpha=sa * ramp(t, 12.7, 12.95), tracking=6)

    # ----- end card -----
    ea = ramp(t, 14.05, 14.45)
    if ea > 0:
        blend(frame, ea, lambda img, ox, oy: fill_poly(img, [(0, 0), (W, 0), (W, H), (0, H)], C_PAPER))
        # small folded-corner sheet icon
        ic = (540, 790)
        s = 120
        sq = [(ic[0] - s, ic[1] - s), (ic[0] + s, ic[1] - s), (ic[0] + s, ic[1] + s), (ic[0] - s, ic[1] + s)]
        cut = 78
        body = [sq[0], sq[1], (sq[2][0], sq[2][1] - cut), (sq[2][0] - cut, sq[2][1]), sq[3]]
        corner = [(sq[2][0], sq[2][1] - cut), (sq[2][0] - cut, sq[2][1]), (sq[2][0] - cut, sq[2][1] - cut)]
        def icon(img, ox, oy):
            fill_poly(img, [(x + ox, y + oy) for x, y in body], C_BG)
            fill_poly(img, [(x + ox, y + oy) for x, y in corner], C_FLAP)
            line(img, (corner[0][0] + ox, corner[0][1] + oy), (corner[1][0] + ox, corner[1][1] + oy), C_CREASE_FOLD, 3)
            circle(img, (ic[0] - 20 + ox, ic[1] - 18 + oy), 24, C_ACCENT, -1)
        blend(frame, ea, icon)
        draw_text(frame, 'pliegue', 'InterDisplay-Light.otf', 168, '#1E1D1B', 540, 1080, alpha=ea)
        draw_text(frame, '¿Una más?', 'Inter-Regular.otf', 52, '#6B665E', 540, 1210, alpha=ramp(t, 14.4, 14.75))
        draw_text(frame, 'PRÓXIMAMENTE EN ANDROID', 'Inter-Medium.otf', 32, '#D4532F', 540, 1560, alpha=ramp(t, 14.6, 14.95), tracking=5)
    return frame

def render_video(path):
    n = int(round(DUR * FPS))
    cmd = ['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'bgr24', '-s', f'{W}x{H}', '-r', str(FPS),
           '-i', '-', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '18', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', path]
    p = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    for i in range(n):
        p.stdin.write(render(i / FPS).tobytes())
    p.stdin.close()
    return p.wait()

# ---------- audio ----------
SR = 44100

def make_audio(path):
    n = int(DUR * SR)
    out = np.zeros(n, np.float32)
    rng = np.random.default_rng(7)

    def put(t0, sig):
        i0 = int(t0 * SR)
        i1 = min(n, i0 + len(sig))
        out[i0:i1] += sig[:i1 - i0]

    def swish(dur, gain, lo=900, hi=5000):
        m = int(dur * SR)
        noise = rng.standard_normal(m).astype(np.float32)
        # band-limit via FFT mask
        spec = np.fft.rfft(noise)
        freqs = np.fft.rfftfreq(m, 1 / SR)
        spec[(freqs < lo) | (freqs > hi)] = 0
        sig = np.fft.irfft(spec, m).astype(np.float32)
        sig /= np.max(np.abs(sig)) + 1e-9
        tt = np.linspace(0, 1, m, dtype=np.float32)
        env = np.sin(np.pi * tt) ** 2 * (1 - 0.4 * tt)
        return sig * env * gain

    def thump(gain):
        m = int(0.12 * SR)
        noise = rng.standard_normal(m).astype(np.float32)
        spec = np.fft.rfft(noise)
        freqs = np.fft.rfftfreq(m, 1 / SR)
        spec[freqs > 1800] = 0
        spec[freqs < 120] = 0
        sig = np.fft.irfft(spec, m).astype(np.float32)
        sig /= np.max(np.abs(sig)) + 1e-9
        tt = np.arange(m) / SR
        return sig * np.exp(-tt * 38) * gain

    def tone(freq, dur, gain):
        m = int(dur * SR)
        tt = np.arange(m) / SR
        env = np.minimum(1, tt / 0.006) * np.exp(-tt * 5.5)
        sig = np.sin(2 * np.pi * freq * tt) + 0.25 * np.sin(2 * np.pi * freq * 2 * tt) + 0.08 * np.sin(2 * np.pi * freq * 3 * tt)
        return (sig * env * gain).astype(np.float32)

    notes = [523.25, 659.25, 783.99, 1046.5]  # C E G C
    put(INTRO['t_drag0'], swish(0.75, 0.22))
    put(INTRO['t_unf0'], swish(0.3, 0.10))
    for f in FOLDS:
        put(f['t_drag0'], swish(f['t_drag1'] - f['t_drag0'] + 0.1, 0.20))
        put(f['t_drag1'], thump(0.35))
        for j in range(len(f['dots'])):
            put(f['t_drag1'] + 0.03 + j * 0.075, tone(notes[j], 1.2, 0.20))
        if f['perfect']:
            put(f['t_drag1'] + 0.3, tone(notes[3], 1.4, 0.14))
        put(f['t_unf0'], swish(0.3, 0.09))
    for j, fr in enumerate([392.0, 523.25, 659.25]):
        put(12.4 + j * 0.02, tone(fr, 1.6, 0.11))
    for j, fr in enumerate([523.25, 783.99]):
        put(14.1 + j * 0.12, tone(fr, 1.4, 0.12))
    # simple room: short feedback delay
    d = int(0.09 * SR)
    wet = np.zeros_like(out)
    wet[d:] = out[:-d] * 0.25
    wet[2 * d:] += out[:-2 * d] * 0.1
    out = out + wet
    out /= max(1.0, np.max(np.abs(out)) / 0.9)
    pcm = (out * 32767).astype(np.int16)
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())

if __name__ == '__main__':
    mode = sys.argv[1]
    if mode == 'stills':
        for ts in sys.argv[2:]:
            tt = float(ts)
            cv2.imwrite(f'./still_{ts}.png', render(tt))
    elif mode == 'video':
        rc = render_video('./video_tmp.mp4')
        print('rc', rc)
    elif mode == 'audio':
        make_audio('./audio.wav')
