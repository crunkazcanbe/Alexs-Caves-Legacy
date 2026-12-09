#!/usr/bin/env python3
"""Soft billowing smoke puff for the nuke's mushroom cloud (our own art): a cluster of gaussian lobes with
value noise, smooth alpha falloff, white so the particle colour tints it. 4 variants in a 2x2 sheet (128x128)."""
import math, os, random
from PIL import Image
OUT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))) + '/src/main/resources/assets/alexscaves/textures/particle/nuke_puff.png'
N = 64
def puff(seed):
    r = random.Random(seed)
    lobes = [(0.5, 0.5, 0.2)] + [(0.5 + r.uniform(-0.16, 0.16), 0.5 + r.uniform(-0.16, 0.16), r.uniform(0.09, 0.15)) for _ in range(6)]
    grid = [[r.random() for _ in range(9)] for _ in range(9)]
    def noise(x, y):
        fx, fy = x * 8, y * 8; ix, iy = min(7, int(fx)), min(7, int(fy)); tx, ty = fx - ix, fy - iy
        tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
        a = grid[iy][ix] * (1 - tx) + grid[iy][ix + 1] * tx; b = grid[iy + 1][ix] * (1 - tx) + grid[iy + 1][ix + 1] * tx
        return a * (1 - ty) + b * ty
    img = Image.new('RGBA', (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            u, v = (x + 0.5) / N, (y + 0.5) / N
            d = sum(math.exp(-((u - cx) ** 2 + (v - cy) ** 2) / (2 * s * s)) for cx, cy, s in lobes)
            a = max(0.0, min(1.0, d * 0.75)) * (0.7 + 0.3 * noise(u, v))
            rad = math.hypot(u - 0.5, v - 0.5) / 0.5  # round falloff: no square edges
            a *= max(0.0, 1 - rad) ** 1.3
            shade = int(205 + 50 * noise(u * 0.9 + 0.05, v * 0.9))  # lighter tops, darker folds
            px[x, y] = (shade, shade, shade, int(a * 255))
    return img
sheet = Image.new('RGBA', (N * 2, N * 2))
for i in range(4): sheet.paste(puff(11 + i), ((i % 2) * N, (i // 2) * N))
os.makedirs(os.path.dirname(OUT), exist_ok=True)
sheet.save(OUT)
print('ok')
