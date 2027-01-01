"""Draws the Imperial Entertainment logo from its outline and writes every icon the apps use: python3 packaging/logo/icons.py"""
import os, re, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

P = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../')
# All measures belong to a sheet of 1254 x 1254 points.
TILE = (286, 123, 968, 818)
def traces():
    """Lines of a circuit that turn away from the middle, each with a ring at its end; one arm, set four times."""
    from shapely.geometry import LineString, Point; from shapely.geometry.polygon import orient; from shapely.ops import unary_union
    def bend(a, b, r, top):  # level from a, a quarter of a circle, then up to the ring
        c = (b[0] - r, b[1] - r); return [a] + [(c[0] + r * np.sin(t), b[1] - r + r * np.cos(t)) for t in np.linspace(0, np.pi / 2, 24)] + [(b[0], top)]
    arm = [bend((-128, -84), (-34, -84), 62, -222), bend((-166, -132), (-88, -132), 48, -192), [(26, -92), (26, -150)]]; W, O, I = 21, 25, 10.5; parts = []
    for q in range(4):
        rot = lambda p: [p, (-p[1], p[0]), (-p[0], -p[1]), (p[1], -p[0])][q]
        for l in arm:
            l = [rot(p) for p in l]; e = Point(l[-1]); parts.append(unary_union([LineString(l).buffer(W / 2, quad_segs=6), e.buffer(O, quad_segs=10)]).difference(e.buffer(I, quad_segs=8)).simplify(.25))
    ring = lambda c: 'M' + ' L'.join(f'{x+634.5:.1f} {y+466.5:.1f}' for x, y in list(c.coords)[:-1]) + ' Z'
    return ' '.join(' '.join([ring(p.exterior)] + [ring(h) for h in p.interiors]) for p in (orient(p) for p in parts))
ONE = traces()
BARS = [(586.5, 453, 480), (610.5, 439, 494), (634.5, 423, 510), (658.5, 439, 494), (682.5, 453, 480)]; THICK = 14
# The colour runs along one line, from the deep side to the light one.
FROM, TO, STOPS = (600, 715), (670, 218), [(0, (35, 96, 190)), (.35, (30, 146, 190)), (.65, (48, 200, 160)), (1, (126, 245, 150))]

def outline(d, sx=1.0, sy=1.0, dx=0.0, dy=0.0):
    n = [float(x) if re.match(r'[-\d.]', x) else x for x in re.findall(r'[A-Z]|-?[\d.]+', d)]; out = []; i = 0
    while i < len(n):
        c = n[i]; i += 1
        if c in 'ML': out.append((n[i], n[i + 1])); i += 2
        elif c == 'C':
            a, (b, q, e) = out[-1], [(n[i + k], n[i + k + 1]) for k in (0, 2, 4)]; i += 6
            for t in np.linspace(0, 1, 40)[1:]: out.append(tuple((1 - t) ** 3 * a[k] + 3 * (1 - t) ** 2 * t * b[k] + 3 * (1 - t) * t * t * q[k] + t ** 3 * e[k] for k in (0, 1)))
    return [(x * sx + dx, y * sy + dy) for x, y in out]

def squircle(x0, y0, x1, y1, r):
    """Corners that begin softly, as on a phone's own icons."""
    k = 1.0 * r; a = 0.47 * k
    return (f'M{x0+k} {y0} L{x1-k} {y0} C{x1-a} {y0} {x1} {y0+a} {x1} {y0+k} L{x1} {y1-k} C{x1} {y1-a} {x1-a} {y1} {x1-k} {y1} L{x0+k} {y1} C{x0+a} {y1} {x0} {y1-a} {x0} {y1-k} L{x0} {y0+k} C{x0} {y0+a} {x0+a} {y0} {x0+k} {y0} Z')

def bar(x, a, b):
    r = THICK / 2; h = r * .5523
    return f'M{x-r} {a+r} C{x-r} {a+r-h} {x-h} {a} {x} {a} C{x+h} {a} {x+r} {a+r-h} {x+r} {a+r} L{x+r} {b-r} C{x+r} {b-r+h} {x+h} {b} {x} {b} C{x-h} {b} {x-r} {b-r+h} {x-r} {b-r} Z'

def draw(w, h, scale, cx, cy, tile=None, bars=True, corner=0.238, rim=False, bg=None):
    """The figure with its middle at (cx, cy); [tile] is the side of the black square around it."""
    z = 4 if max(w, h) > 256 else 8; W, H = w * z, h * z; s = scale * z; mx, my = 634.5, 466.5; dx, dy = cx * z - mx * s, cy * z - my * s
    im = Image.new('RGBA', (W, H), bg or (0, 0, 0, 0))
    def fill(poly, paint):
        m = Image.new('L', (W, H)); ImageDraw.Draw(m).polygon(poly, fill=255); im.paste(paint, (0, 0), m) if isinstance(paint, Image.Image) else im.paste(paint, (0, 0, W, H), m)
    if tile:
        t = tile * z; x0, y0 = (W - t) / 2, (H - t) / 2; r = t * corner
        if rim:  # a hair of light, so that the black square has an edge on black ground too
            g = np.linspace(92, 34, H)[:, None] * np.ones((1, W)); fill(outline(squircle(x0, y0, x0 + t, y0 + t, r)), Image.fromarray(np.dstack([g * .93, g * .88, g, np.full((H, W), 255)]).astype('uint8'), 'RGBA')); e = max(t * .006, z * .8); x0 += e; y0 += e; t -= 2 * e; r -= e
        fill(outline(squircle(x0, y0, x0 + t, y0 + t, r)), (0, 0, 0, 255))
    yy, xx = np.mgrid[0:H, 0:W]; v = np.array(TO, float) - FROM; p = np.clip((((xx - dx) / s - FROM[0]) * v[0] + ((yy - dy) / s - FROM[1]) * v[1]) / (v @ v), 0, 1)
    col = np.dstack([np.interp(p, [q for q, _ in STOPS], [c[k] for _, c in STOPS]) for k in range(3)] + [np.full((H, W), 255.)]).astype('uint8')
    from PIL import ImageChops
    m = Image.new('1', (W, H))  # rings stay open: where two outlines lie on each other nothing is painted
    for part in re.findall(r'M[^M]*', ONE): q = Image.new('1', (W, H)); ImageDraw.Draw(q).polygon(outline(part, s, s, dx, dy), fill=1); m = ImageChops.logical_xor(m, q)
    im.paste(Image.fromarray(col, 'RGBA'), (0, 0), m.convert('L'))
    if bars:
        for b in BARS: fill(outline(bar(*b), s, s, dx, dy), (255, 255, 255, 255))
    return im.resize((w, h), Image.LANCZOS)

def icon(n):
    """The square; the figure grows a little where the picture is small."""
    side = n if n <= 32 else n * .96
    k = side / (TILE[2] - TILE[0]); g = k * (1.16 if n <= 24 else 1.08 if n <= 48 else 1.0)  # it stands a little to the right of the middle, as drawn
    return draw(n, n, g, n / 2 + 0, n / 2 - (4 * k if n > 48 else 0), side, n > 20, 0.238, n > 48)

def place(d, s, dx, dy): return re.sub(r'(-?[\d.]+) (-?[\d.]+)', lambda m: f'{float(m[1])*s+dx:.2f},{float(m[2])*s+dy:.2f}', d)

if __name__ == '__main__':
    icon(512).save(P + 'shared/res/raw/badge.webp', lossless=True, method=6)
    for n in (16, 24, 32, 48, 64, 128, 256, 512): icon(n).save(P + f'desktop/icons/{n}.png', optimize=True)
    # Every size is drawn for itself, not shrunk.
    sizes = (256, 128, 64, 48, 40, 32, 24, 20, 16); pics = [icon(n) for n in sizes]
    pics[0].save(P + 'desktop/icons/1-wave.ico', sizes=[(n, n) for n in sizes], append_images=pics[1:])
    R = P + 'android/src/main/res/'; icon(288).save(R + 'drawable-nodpi/ic_badge.webp', lossless=True)
    # Android cuts the shape itself: 108 dp, of which the middle 66 always show.
    X = '<vector xmlns:android="http://schemas.android.com/apk/res/android"'; s = 51 / 509; dx, dy = 54 - 634.5 * s, 54 - 466.5 * s
    grad = (f'<aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="{FROM[0]*s+dx:.2f}" android:startY="{FROM[1]*s+dy:.2f}" android:endX="{TO[0]*s+dx:.2f}" android:endY="{TO[1]*s+dy:.2f}">'
            + ''.join('<item android:offset="%s" android:color="#FF%02X%02X%02X"/>' % (q, *c) for q, c in STOPS) + '</gradient></aapt:attr>')
    big = 'android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"'; bars = ' '.join(place(bar(*b), s, dx, dy) for b in BARS)
    open(R + 'drawable/ic_front.xml', 'w').write(f'{X} xmlns:aapt="http://schemas.android.com/aapt" {big}><path android:pathData="{place(ONE, s, dx, dy)}">{grad}</path><path android:fillColor="#FFFFFFFF" android:pathData="{bars}"/></vector>\n')
    # In one colour the wave is cut out of the figure.
    def one(size, k):
        m = size / 2; d = [m - 634.5 * k, m - 466.5 * k]
        return f'{X} android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{size}" android:viewportHeight="{size}"><path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{place(ONE, k, *d)} {" ".join(place(bar(*b), k, *d) for b in BARS)}"/></vector>\n'
    open(R + 'drawable/ic_mono.xml', 'w').write(one(108, s)); open(R + 'drawable/ic_note.xml', 'w').write(one(24, 21.5 / 509))
    # The whole sign, with its name and "Premium": every letter an outline, so that no font is needed and nothing turns to pixels.
    font = lambda w: next(os.path.join(a, x) for a, _, l in os.walk(P + 'shared') for x in l if x.startswith(f'figtree_{w}'))
    def letters(text, w, size, x, y, middle=True, tight=0.0):
        from fontTools.ttLib import TTFont; from fontTools.pens.svgPathPen import SVGPathPen; from fontTools.pens.transformPen import TransformPen; from fontTools.pens.boundsPen import BoundsPen
        f = TTFont(font(w)); g = f.getGlyphSet(); names = [f.getBestCmap()[ord(c)] for c in text]; k = size / f['head'].unitsPerEm; at = 0; places = []
        for n in names: places.append(at); at += g[n].width + tight / k
        a, b = BoundsPen(g), BoundsPen(g); g[names[0]].draw(a); g[names[-1]].draw(b); left, right = a.bounds[0], places[-1] + b.bounds[2]; x -= k * (left + right) / 2 if middle else k * left; pen = SVGPathPen(g, lambda v: f'{v:.2f}')
        for n, q in zip(names, places): g[n].draw(TransformPen(pen, (k, 0, 0, -k, x + q * k, y)))
        return pen.getCommands(), k * (right - left)
    def word(*a, **o): d, wide = letters(*a, **o); return f'<path d="{d}" fill="%s"/>', wide
    # The same outlines for the app itself, which draws the logo anew at every size. The words begin at 0, 0 and keep the measures of the sign.
    def bounds(d):
        from fontTools.pens.boundsPen import BoundsPen; from fontTools.svgLib.path import parse_path
        q = BoundsPen(None); parse_path(d, q); return q.bounds
    def set_down(*a, **o): _, top, _, low = bounds(letters(*a, 0, 0, False, **o)[0]); d, wide = letters(*a, 0, -top, False, **o); return d, wide, low - top
    NAME, NW, NH = set_down('Imperial Entertainment', 800, 177.5, tight=-1.5); PREM, PW, PH = set_down('Premium', 600, 108 * .636, tight=108 * .006)
    L = lambda c: '0xFF%02X%02X%02X' % c
    open(P + 'shared/src/app/bbmplay/ui/LogoArt.kt', 'w').write('package app.bbmplay.ui\n\n/** Written by packaging/logo/icons.py: the logo on a square of 682 points. */\ninternal object LogoArt {\n'
        f'    const val TILE = "{place(squircle(0, 0, 682, 682, 162), 1, 0, 0)}"\n    const val ONE = "{place(ONE, 1, -286, -129.5)}"\n    const val WAVE = "{" ".join(place(bar(*b), 1, -286, -129.5) for b in BARS)}"\n'
        f'    const val X0 = {FROM[0]-286}f; const val Y0 = {FROM[1]-129.5}f; const val X1 = {TO[0]-286}f; const val Y1 = {TO[1]-129.5}f\n    val stops = arrayOf({", ".join(f"{q}f to {L(c)}" for q, c in STOPS)})\n'
        f'    /** "Imperial Entertainment" and "Premium" as outlines, at the size they have below the square. */\n    const val NAME = "{NAME}"\n    const val NAME_W = {NW:.2f}f; const val NAME_H = {NH:.2f}f\n    const val PREMIUM = "{PREM}"\n    const val PREMIUM_W = {PW:.2f}f; const val PREMIUM_H = {PH:.2f}f\n}}\n')
    # The start picture of Android, always on dark ground. From Android 12 the system shows the mark itself and only the words are ours; before that, all of it is.
    def group(x, y, k, *parts): return f'<group android:translateX="{x:.2f}" android:translateY="{y:.2f}" android:scaleX="{k:.5f}" android:scaleY="{k:.5f}">{"".join(parts)}</group>'
    def shape(d, fill, more=''): return f'<path android:pathData="{d}" android:fillColor="{fill}"{more}/>'
    def lit(d, x0, y0, x1, y1, stops): return f'<path android:fillType="evenOdd" android:pathData="{d}"><aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="{x0}" android:startY="{y0}" android:endX="{x1}" android:endY="{y1}">' + ''.join(f'<item android:offset="{q}" android:color="{c}"/>' for q, c in stops) + '</gradient></aapt:attr></path>'
    capsule = 'M54 2 L384 2 C413 2 436 25 436 54 C436 83 413 106 384 106 L54 106 C25 106 2 83 2 54 C2 25 25 2 54 2 Z'
    # The name is long: it has the width of the picture, and "Premium" stands below it.
    NP = 120
    words = lambda x, y, k: (group(x - 85, y, 170 / NW, shape(NAME, '#FFFFFFFF')) + group(x - 219 * k, y + (NP) * k, k, lit(capsule, 0, 0, 0, 108, [(0, '#FF4B3B66'), (1, '#FF2C2240')]), shape(capsule, '#00000000', ' android:strokeColor="#FF8D7BB0" android:strokeWidth="3.5"'))
        + group(x - PW * k / 2, y + (NP + 54) * k - PH * k / 2, k, shape(PREM, '#FFF3ECFF')))
    head = lambda w, h: f'{X} xmlns:aapt="http://schemas.android.com/aapt" android:width="{w}dp" android:height="{h}dp" android:viewportWidth="{w}" android:viewportHeight="{h}">'
    open(R + 'drawable/opening_words.xml', 'w').write(head(200, 80) + words(100, 6, .24) + '</vector>\n')
    q = .235; T = [(o, '#FF%02X%02X%02X' % c) for o, c in STOPS]
    open(R + 'drawable/opening_sign.xml', 'w').write(head(180, 250) + group(90 - 341 * q, 4, q, shape(place(squircle(0, 0, 682, 682, 162), 1, 0, 0), '#FF000000', ' android:strokeColor="#FF3A3742" android:strokeWidth="5"'),
        lit(place(ONE, 1, -286, -129.5), FROM[0] - 286, FROM[1] - 129.5, TO[0] - 286, TO[1] - 129.5, T), shape(' '.join(place(bar(*b), 1, -286, -129.5) for b in BARS), '#FFFFFFFF')) + words(90, 4 + (682 + 56) * q, q) + '</vector>\n')
    # The television's banner
    big = draw(1280, 720, .62, 640, 270, None, bg=(16, 8, 30, 255)); f = next(os.path.join(a, x) for a, _, l in os.walk(P + 'shared') for x in l if x.startswith('figtree_') and x.endswith(('ttf', 'otf')) and any(w in x for w in ('700', '800', 'bold')))
    ImageDraw.Draw(big).text((640, 560), 'Imperial Entertainment', font=ImageFont.truetype(f, 88), fill=(255, 255, 255, 255), anchor='mm'); big.convert('RGB').save(R + 'drawable-nodpi/tv_banner.webp', quality=92)
