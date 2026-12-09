#!/usr/bin/env python3
"""Our own copper textures (1.12 has no copper; Mojang's 1.17 copper art is not redistributable).
Procedural: riveted plate (block), 2x2 bevelled tiles (cut), patina blobs for the oxidation stages,
plus fallback ingot / nugget / ore. Deterministic (fixed seeds) so re-running gives the same pngs."""
import os, random
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BLOCK = ROOT + '/src/main/resources/assets/alexscaves/textures/block/'
ITEM = ROOT + '/src/main/resources/assets/alexscaves/textures/item/'

def hx(s): return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5))
# dark, mid, light, highlight
PAL = {
    0: [hx('#6e3520'), hx('#a95a37'), hx('#cf8053'), hx('#eeb085')],
    1: [hx('#6f4c3c'), hx('#9c6d55'), hx('#bd8f73'), hx('#d8b096')],
    2: [hx('#355f50'), hx('#548d76'), hx('#6fac92'), hx('#9acdb5')],
    3: [hx('#285f57'), hx('#428f80'), hx('#5aae9b'), hx('#8bd2bf')],
}
PATINA = {1: (2, 0.22), 2: (0, 0.18)}  # stage -> (palette borrowed for blobs, coverage)

def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def noise(seed):
    r = random.Random(seed)
    g = [[r.random() for _ in range(5)] for _ in range(5)]
    def at(x, y):
        fx, fy = x / 4.0, y / 4.0
        ix, iy = int(fx), int(fy)
        tx, ty = fx - ix, fy - iy
        a = g[iy][ix] * (1 - tx) + g[iy][ix + 1] * tx
        b = g[iy + 1][ix] * (1 - tx) + g[iy + 1][ix + 1] * tx
        return a * (1 - ty) + b * ty
    return at

def shade(p, v):
    """v in 0..1 -> along the palette ramp."""
    v = max(0.0, min(0.999, v)) * 3
    i = int(v)
    return lerp(p[i], p[i + 1], v - i)

def patina(img, stage, seed):
    if stage not in PATINA: return
    src, cov = PATINA[stage]
    r = random.Random(seed)
    px = img.load()
    for _ in range(int(cov * 14)):
        cx, cy, rad = r.randrange(16), r.randrange(16), r.uniform(1.2, 2.6)
        for y in range(16):
            for x in range(16):
                d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if d < rad and r.random() > d / rad * 0.6:
                    old = px[x, y]
                    lum = sum(old) / 765.0
                    px[x, y] = shade(PAL[src], 0.25 + lum * 0.7)

def plate(stage):
    p = PAL[stage]
    n = noise(100 + stage)
    r = random.Random(7 + stage)
    img = Image.new('RGBA', (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            v = 0.42 + (n(x, y) - 0.5) * 0.35 + r.uniform(-0.04, 0.04)
            if (x + y) in (9, 10, 11): v += 0.12  # soft shine streak
            if x == 0 or y == 0: v = 0.72
            if x == 15 or y == 15: v = 0.08
            if x in (1, 14) and 0 < y < 15 or y in (1, 14) and 0 < x < 15: v -= 0.08
            px[x, y] = shade(p, v) + (255,)
    for cx, cy in ((2, 2), (12, 2), (2, 12), (12, 12)):  # rivets
        px[cx, cy] = p[3] + (255,); px[cx + 1, cy] = p[2] + (255,)
        px[cx, cy + 1] = p[2] + (255,); px[cx + 1, cy + 1] = p[0] + (255,)
    patina(img, stage, 50 + stage)
    return img

def cut(stage):
    p = PAL[stage]
    n = noise(200 + stage)
    r = random.Random(17 + stage)
    img = Image.new('RGBA', (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            lx, ly = x % 8, y % 8
            v = 0.45 + (n(x, y) - 0.5) * 0.3 + r.uniform(-0.04, 0.04)
            if lx == 0 or ly == 0: v = 0.78
            elif lx == 7 or ly == 7: v = 0.06
            elif lx == 1 or ly == 1: v += 0.1
            elif lx == 6 or ly == 6: v -= 0.1
            px[x, y] = shade(p, v) + (255,)
    patina(img, stage, 70 + stage)
    return img

def ingot():
    p = PAL[0]
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    # slanted bar, top face lighter
    for y in range(5, 12):
        for x in range(2 + (11 - y) // 2, 14 - (y - 5) // 3):
            top = y < 8
            v = 0.8 if top else 0.45
            if y == 11: v = 0.12
            if x == 2 + (11 - y) // 2: v -= 0.25
            if top and (x + y) % 7 == 0: v = 0.98
            px[x, y] = shade(p, v) + (255,)
    return img

def nugget():
    p = PAL[0]
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    for (x, y, v) in [(6, 6, .8), (7, 6, .9), (8, 6, .7), (5, 7, .7), (6, 7, .6), (7, 7, .55), (8, 7, .45), (9, 7, .35),
                      (5, 8, .45), (6, 8, .4), (7, 8, .35), (8, 8, .3), (9, 8, .2), (6, 9, .2), (7, 9, .15), (8, 9, .1),
                      (10, 9, .6), (11, 9, .5), (10, 10, .25), (11, 10, .15)]:
        px[x, y] = shade(p, v) + (255,)
    return img

def ore():
    n = noise(300)
    r = random.Random(31)
    img = Image.new('RGBA', (16, 16))
    px = img.load()
    stone = [hx('#5b5b5b'), hx('#727272'), hx('#868686'), hx('#9a9a9a')]
    for y in range(16):
        for x in range(16):
            px[x, y] = shade(stone, 0.45 + (n(x, y) - 0.5) * 0.5 + r.uniform(-0.08, 0.08)) + (255,)
    for cx, cy in ((3, 4), (10, 3), (6, 10), (12, 11), (2, 13)):
        for dx, dy, v in ((0, 0, .85), (1, 0, .6), (0, 1, .5), (1, 1, .3), (-1, 1, .4)):
            x, y = cx + dx, cy + dy
            if 0 <= x < 16 and 0 <= y < 16: px[x, y] = shade(PAL[0], v) + (255,)
    return img

if __name__ == '__main__':
    pre = ['', 'exposed_', 'weathered_', 'oxidized_']
    for s in range(4):
        plate(s).save(BLOCK + (pre[s] + 'copper' if s else 'copper_block') + '.png')
        cut(s).save(BLOCK + pre[s] + 'cut_copper.png')
    ore().save(BLOCK + 'copper_ore.png')
    ingot().save(ITEM + 'copper_ingot.png')
    nugget().save(ITEM + 'copper_nugget.png')
    print('ok')
