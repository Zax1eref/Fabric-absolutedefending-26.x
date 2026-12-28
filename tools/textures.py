"""Draws all textures of The Absolute Defending. Needs numpy and Pillow: python tools/textures.py"""
import os
import numpy as np
from PIL import Image

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/absolute-defending')
ENTITY = ASSETS + '/textures/entity'
os.makedirs(ENTITY, exist_ok=True)
STEEL = [(9, 10, 14), (24, 26, 33), (43, 47, 57), (74, 81, 95), (128, 138, 156)]
ICE = [(38, 84, 128), (84, 150, 196), (150, 210, 238), (214, 244, 255), (255, 255, 255)]


def ramp(t, colors):
    """A few flat steps between the colors, as pixel art has them."""
    t = np.round(np.clip(t, 0, 1) * 12) / 12 * (len(colors) - 1)
    i = np.minimum(t.astype(int), len(colors) - 2)
    c = np.array(colors, float)
    return c[i] * (1 - (t - i))[..., None] + c[i + 1] * (t - i)[..., None]


def halo(line, size, strength=0.45):
    """A soft shine around bright pixels."""
    out = line.copy()
    for dy in range(-size, size + 1):
        for dx in range(-size, size + 1):
            d = max(abs(dx), abs(dy))
            if d:
                y, x = np.mgrid[0:line.shape[0], 0:line.shape[1]]
                y, x = y - dy, x - dx
                ok = (y >= 0) & (x >= 0) & (y < line.shape[0]) & (x < line.shape[1])
                out[ok] = np.maximum(out[ok], line[y[ok], x[ok]] * strength * (1 - d / (size + 1)))
    return out


def save(name, rgb, alpha):
    Image.fromarray(np.dstack([rgb, alpha * 255]).clip(0, 255).astype(np.uint8)).save(name)


# ---------------------------------------------------------------- the pieces: tiles that are stretched over their sides
T = 32
armor, armor_a = np.zeros((4 * T, 4 * T, 3)), np.zeros((4 * T, 4 * T))
light, light_a = np.full((4 * T, 4 * T, 3), 255.0), np.zeros((4 * T, 4 * T))
y, x = np.mgrid[0:T, 0:T]
cx = np.abs(x - 15.5)  # from the middle
edge = np.minimum.reduce([x, T - 1 - x, y, T - 1 - y])
grain = np.random.default_rng(1).random((T, T)) * 0.06


def tile(k, rgb=None, shine=None):
    at = slice(k // 4 * T, k // 4 * T + T), slice(k % 4 * T, k % 4 * T + T)
    if rgb is not None:
        armor[at], armor_a[at] = rgb, 1
    if shine is not None:
        light_a[at] = np.clip(shine, 0, 1)


# PLATE: bevelled, with a seam and two lines of light that meet at the end
t = 0.36 + 0.14 * (x + T - y) / T / 2 + grain
t[edge < 2] = 0.8
t[(edge < 2) & ((x > 29) | (y < 2))] = 0.12
t[(edge == 2)] = 0.1
t[(np.abs(cx - 10 + y * 0.12) < 0.8) & (edge > 2)] = 0.05
line = ((np.abs(cx - (12 - y * 0.32)) < 1) & (y > 4) & (y < 28) | (np.abs(y - 27) < 1) & (cx < 4)).astype(float)
tile(0, ramp(t, STEEL), halo(line, 2))
# BLADE: dark in the middle, light along both edges and at the point
t = 0.2 + 0.3 * (cx < 2) + 0.12 * (cx > 8) + grain
tile(1, ramp(t, STEEL), np.clip((cx - 10.5) / 4, 0, 1) ** 1.4 + 0.9 * np.clip((y - 25) / 7, 0, 1) + 0.5 * (cx < 1) * (y < 24))
# CRYSTAL: facets
t = 0.3 + 0.35 * ((x + y // 2) % 16 < 8) + 0.3 * y / T + grain
t[np.abs((x - y * 0.45) % 14 - 7) < 0.8] = 1
tile(2, ramp(t, ICE), 0.16 + 0.5 * (cx > 14) + 0.45 * y / T)
# VENT: light between slats
slat = y % 8
t = 0.5 - 0.09 * slat + grain
t[cx > 12] = 0.62
t[edge < 1] = 0.1
tile(3, ramp(t, STEEL), np.where((slat > 4) & (cx <= 12), [0.5, 0.9, 1][1], 0) * (0.65 + 0.35 * (slat == 6)))
# CORE: a ring around a bright middle
r = np.maximum(cx, np.abs(y - 15.5))
t = 0.42 + 0.2 * (r > 12) - 0.3 * (np.abs(r - 11) < 1) + grain
tile(4, ramp(t, STEEL), halo((r < 5) * 1.0 + (np.abs(r - 9) < 1) * 0.75, 3))
# LIGHT
tile(5, ramp(np.full((T, T), 1.0), STEEL), np.full((T, T), 1.0))
# ENERGY: nothing solid, clear at the edges and in the middle, fading towards the end
fade = 1 - 0.45 * y / T
tile(6, None, fade * (0.5 + 0.6 * np.clip((cx - 11) / 4, 0, 1) + 0.45 * np.clip(1 - cx / 3, 0, 1) + 0.12 * ((y + cx.astype(int)) % 8 < 2)))
# EDGE: the narrow sides of a plate
tile(7, ramp(0.24 + 0.2 * y / T + 0.3 * (y > 27) + grain, STEEL), 0 * edge)
# RING: only its rim
tile(8, None, np.clip(1 - np.abs(np.hypot(x - 15.5, y - 15.5) - 14.2) / 1.7, 0, 1) * 0.8)
save(ENTITY + '/armor.png', armor, armor_a)
save(ENTITY + '/armor_light.png', light, light_a)

# ---------------------------------------------------------------- the suit: a player skin in twice the resolution
S = 2


def suit(level, boxes):
    rgb, a, la = np.zeros((64 * S, 64 * S, 3)), np.zeros((64 * S, 64 * S)), np.zeros((64 * S, 64 * S))
    for (u, v), (w, h, d), paint in boxes:
        for face, (fx, fy, fw, fh) in {'top': (d, 0, w, d), 'bottom': (d + w, 0, w, d), 'right': (0, d, d, h), 'front': (d, d, w, h), 'left': (d + w, d, d, h),
                                       'back': (d + w + d, d, w, h)}.items():
            Y, X = np.mgrid[0:fh * S, 0:fw * S]
            Y, X = (Y + 0.5) / S, (X + 0.5) / S  # in the units of the model
            C = np.abs(X - fw / 2)
            t = 0.3 + 0.12 * (1 - Y / fh) + 0.05 * np.random.default_rng(fx + fy).random(Y.shape)
            seam, shine = paint(face, X, Y, C)
            t[np.roll(seam, 1, 0)] = 0.5  # light falls on the lower edge of a seam
            t[seam] = 0.06
            at = slice((v + fy) * S, (v + fy + fh) * S), slice((u + fx) * S, (u + fx + fw) * S)
            rgb[at], a[at], la[at] = ramp(t, STEEL), 1, halo(shine.astype(float), 1, 0.7)
    save(f'{ENTITY}/suit_{level}.png', rgb, a)
    save(f'{ENTITY}/suit_{level}_light.png', np.full_like(rgb, 255.0), la)


def torso(face, X, Y, C):
    none = np.zeros(X.shape, bool)
    if face == 'front':
        return (np.abs(Y - 5.2 - C * 0.3) < 0.25) | (Y > 6) & (np.abs(Y % 2 - 0.3) < 0.25) & (C < 2.6) | (np.abs(C - 2.7) < 0.25) & (Y > 6), \
            (np.abs(Y - 3.4 + C * 0.75) < 0.3) & (C > 1) | (C < 0.4) & (Y > 5) & (Y < 9.5) | (np.abs(C - 3.3) < 0.3) & (Y > 7) & (Y < 11)
    if face == 'back':
        return (np.abs(Y % 2.8 - 1.4) < 0.25) & (C > 1), (C < 0.4) & (Y < 11) | (np.abs(Y - 2 - C * 0.6) < 0.3) & (C > 1.2)
    if face in ('right', 'left'):
        return np.abs(Y % 2 - 0.5) < 0.25, (np.abs(Y - 8.2) < 0.3)
    return none, none


def limb(outer, leg):
    def paint(face, X, Y, C):
        none = np.zeros(X.shape, bool)
        if face in ('top', 'bottom'):
            return none, none
        joint = 5.2 if leg else 4.6
        seam = (np.abs(Y - joint) < 0.25) | (np.abs(Y - joint - 1.6) < 0.25) | (np.abs(Y - 9.6) < 0.25)
        shine = np.abs(Y - 10.4) < 0.3
        if face == outer:
            shine |= (C < 0.3) & (Y < joint) | (np.abs(C - 0.9) < 0.3) & (Y > joint + 2) & (Y < 9.2)
        return seam, shine

    return paint


def head(face, X, Y, C):
    none = np.zeros(X.shape, bool)
    if face == 'front':
        return (Y > 5.8) & (np.abs(X % 1 - 0.75) < 0.25) & (C < 2), (np.abs(Y - 4.5 + C * 0.4) < 0.55) & (C > 0.9) & (C < 3.7)
    if face == 'back':
        return np.abs(Y % 2 - 1) < 0.25, C < 0.4
    if face in ('right', 'left'):
        return np.abs(Y - 6) < 0.25, (np.abs(Y - 3.2) < 0.3)
    return none, (C < 0.4) if face == 'top' else none


suit(1, [((16, v), (8, 12, 4), torso) for v in (16, 32)])
suit(2, [((40, v), (4, 12, 4), limb('right', False)) for v in (16, 32)] + [((u, 48), (4, 12, 4), limb('left', False)) for u in (32, 48)]
     + [((0, v), (4, 12, 4), limb('right', True)) for v in (16, 32)] + [((u, 48), (4, 12, 4), limb('left', True)) for u in (16, 0)])
suit(3, [((u, 0), (8, 8, 8), head) for u in (0, 32)])

# ---------------------------------------------------------------- the icon: the helmet from the front
N = 32
y, x = np.mgrid[0:N, 0:N]
c = np.abs(x - 15.5)
back = ramp(0.25 - np.hypot(x - 15.5, y - 15.5) / 90, STEEL) * [0.6, 0.7, 1.3]
helmet = (c < 10.5) & (y > 7) & (y < 21) | (c < 10.5 - (y - 20) * 0.9) & (y >= 21) & (y < 28)
horn = (np.abs(c - 12 - (8 - y) * 0.25) < 1.8 - (12 - y) * 0.12) & (y > 1) & (y < 15)
crest = (c < 1.5) & (y > 2) & (y <= 8)
t = 0.62 - 0.03 * c - 0.012 * y
t[np.abs(c - 7) < 0.6] = 0.15
visor = (np.abs(y - 16 + c * 0.35) < 3.4) & (c < 9.2)
rgb = np.where((helmet | horn | crest)[..., None], ramp(t, STEEL), back)
rgb[visor] = (10, 11, 16)
eye = (np.abs(y - 16.5 + c * 0.45) < 1.1) & (c > 1.6) & (c < 8.4)
lines = halo((eye | (np.abs(c - (27 - y) * 0.8) < 0.7) & (y > 21) & (y < 27) | (c < 1) & (y > 3) & (y < 12) | horn & (np.abs(c - 12.6 - (8 - y) * 0.25) < 0.6)) * 1.0, 2, 0.5)[..., None]
rgb = rgb * (1 - lines) + np.array([70, 215, 255]) * lines
rgb[eye] = (225, 250, 255)
Image.fromarray(rgb.clip(0, 255).astype(np.uint8)).resize((256, 256), Image.NEAREST).save(ASSETS + '/icon.png')
