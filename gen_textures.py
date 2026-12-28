"""Gera as texturas equirretangulares dos planetas (sem emenda)."""
import numpy as np
from PIL import Image

W, H = 512, 256
lon = (np.arange(W) / W) * 2 * np.pi
lat = (0.5 - (np.arange(H) + 0.5) / H) * np.pi
lon, lat = np.meshgrid(lon, lat)
XYZ = np.stack([np.cos(lat) * np.cos(lon), np.sin(lat), np.cos(lat) * np.sin(lon)], -1)

def noise(seed, freq):
    grid = np.random.default_rng(seed).random((64, 64, 64))
    p = XYZ * freq + 17.3
    i = np.floor(p).astype(int)
    f = p - i
    f = f * f * (3 - 2 * f)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = 1
                for axis, d in enumerate((dx, dy, dz)):
                    w = w * (f[..., axis] if d else 1 - f[..., axis])
                out = out + w * grid[(i[..., 0] + dx) % 64, (i[..., 1] + dy) % 64, (i[..., 2] + dz) % 64]
    return out

def fbm(seed, freq=2.0):
    total = sum(noise(seed + o, freq * 2 ** o) * 0.5 ** o for o in range(6))
    return (total - total.min()) / (total.max() - total.min())

def ramp(v, stops):
    xs = [s[0] for s in stops]
    return np.stack([np.interp(v, xs, [s[1][c] for s in stops]) for c in range(3)], -1)

def save(name, img):
    Image.fromarray(img.clip(0, 255).astype(np.uint8), "RGB").save(
        f"src/main/resources/assets/incursion/textures/planets/{name}.png")

def clouds(img, seed, amount):
    c = np.clip((fbm(seed, 3) - 0.52) * 3.5, 0, 1)[..., None] * amount
    return img * (1 - c) + 245 * c

e = fbm(1)
save("terra", clouds(ramp(e, [(0, (8, 22, 70)), (.5, (24, 80, 150)), (.53, (190, 175, 120)),
                              (.6, (50, 120, 50)), (.78, (100, 85, 55)), (1, (235, 235, 240))]), 40, .85))
e = fbm(11)
img = ramp(e, [(0, (35, 8, 8)), (.45, (120, 30, 18)), (.7, (185, 80, 35)), (1, (225, 160, 100))])
lava = np.clip(1 - np.abs(fbm(55, 3) - 0.5) * 22, 0, 1)[..., None]
save("carmesim", img * (1 - lava) + np.array([255, 150, 30]) * lava)
e = fbm(21)
img = ramp(e, [(0, (50, 90, 140)), (.45, (140, 190, 220)), (.65, (225, 240, 250)), (1, (255, 255, 255))])
crack = np.clip(1 - np.abs(fbm(66, 3) - 0.5) * 30, 0, 1)[..., None]
save("gelo", img * (1 - crack) + np.array([40, 100, 160]) * crack)
e = fbm(31)
bands = (np.sin(lat * 11 + e * 9) + 1) / 2
save("violeta", ramp(bands, [(0, (30, 8, 55)), (.4, (95, 35, 140)), (.7, (170, 80, 190)), (1, (240, 190, 235))]))
