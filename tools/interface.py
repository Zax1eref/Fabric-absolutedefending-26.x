"""Draws the screen of The Absolute Defending: everything is white and gets its color in the game. Needs numpy and Pillow: python tools/interface.py"""
import math
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

GUI = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/absolute-defending/textures/gui')
os.makedirs(GUI + '/icon', exist_ok=True)


def save(name, alpha, light=1.0):
    """The game may shrink and stretch them, so they are smoothed."""
    alpha = np.asarray(alpha, float)
    rgb = np.broadcast_to(np.asarray(light, float) * 255, alpha.shape)
    Image.fromarray(np.dstack([rgb, rgb, rgb, alpha * 255]).clip(0, 255).astype(np.uint8)).save(GUI + '/' + name + '.png')
    with open(GUI + '/' + name + '.png.mcmeta', 'w', newline='\n') as meta:
        meta.write('{"texture": {"blur": true, "clamp": true}}\n')


def blur(a, radius):
    return np.asarray(Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius)), float) / 255


def turned(points, degrees, x=12, y=12):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return [(x + (px - x) * c - (py - y) * s, y + (px - x) * s + (py - y) * c) for px, py in points]


class Pen:
    """Draws on a field of 24 by 24, much finer than it is saved."""
    FINE = 32

    def __init__(self, turn=0):
        self.image = Image.new('L', (24 * self.FINE,) * 2)
        self.draw = ImageDraw.Draw(self.image)
        self.turn = turn

    def at(self, points):
        return [(x * self.FINE, y * self.FINE) for x, y in turned(points, self.turn)]

    def area(self, *points, light=1.0):
        self.draw.polygon(self.at(points), fill=int(light * 255))

    def line(self, *points, width=1.8, light=1.0):
        p, r = self.at(points), width * self.FINE / 2
        self.draw.line(p, fill=int(light * 255), width=int(2 * r), joint='curve')
        for x, y in p:
            self.draw.ellipse((x - r, y - r, x + r, y + r), fill=int(light * 255))

    def disc(self, x, y, r, light=1.0):
        self.area(*[(x + r * math.sin(a / 32 * math.pi), y + r * math.cos(a / 32 * math.pi)) for a in range(64)], light=light)

    def arc(self, x, y, r, start, end, width=1.8, light=1.0, flat=1.0):
        """From the top, clockwise, in degrees."""
        steps = max(2, int(abs(end - start) / 4))
        angles = [math.radians(start + (end - start) * i / steps) for i in range(steps + 1)]
        self.line(*[(x + r * math.sin(a), y - r * flat * math.cos(a)) for a in angles], width=width, light=light)

    def smooth(self, *points, light=1.0):
        """An area whose corners are round, except where a point is given twice."""
        out, n = [], len(points)
        for i in range(n):
            a, b, c, d = (np.array(points[(i + k) % n], float) for k in (-1, 0, 1, 2))
            if (b == c).all():
                continue
            for t in np.linspace(0, 1, 12, endpoint=False):
                out.append(tuple(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3)))
        self.area(*out, light=light)

    def pixels(self, size):
        return np.asarray(self.image.resize((size, size), Image.LANCZOS), float) / 255


# ---------------------------------------------------------------- the icons
def blows(p):
    for i, top in enumerate((7.2, 5.6, 5.4, 6.6)):
        x = 4.6 + i * 3.7
        p.smooth((x, top), (x + 1.6, top - 1), (x + 3.2, top), (x + 3.2, 12), (x, 12), light=1 - 0.14 * (i % 2))
    p.smooth((4.4, 12.6), (4.4, 12.6), (19.2, 12.6), (19.2, 12.6), (19, 17), (16.6, 21.4), (16.6, 21.4), (7.4, 21.4), (7.4, 21.4), (5, 17), light=0.62)
    p.line((5.6, 14.2), (12.6, 14.2), (14.4, 16.4), width=3)


def projectiles(p):
    p.turn = 45
    for x, y, light in ((12, 0, 1), (6.4, 5, 0.62), (17.6, 5, 0.62)):
        p.line((x, y), (x, y + 15), width=1.4, light=light)
        p.area((x, y - 4), (x + 2.5, y + 2), (x - 2.5, y + 2), light=light)
        p.line((x - 2, y + 17), (x, y + 14.8), (x + 2, y + 17), width=1.2, light=light)


def fire(p):
    p.smooth((12.6, 0.6), (12.6, 0.6), (13.6, 6), (18.4, 10.4), (19.4, 16.4), (15.6, 22.2), (8.6, 22.4), (4.6, 17), (5.6, 11), (8, 8), (8, 8), (9, 10.6), (10.8, 10.6), (11.4, 6))
    p.smooth((12.4, 11), (12.4, 11), (13.4, 14), (15.6, 16.4), (14.6, 20), (11.8, 21), (9, 19.4), (8.8, 16), (10.8, 14), light=0.3)


def cold(p):
    for i in range(6):
        p.turn = i * 60
        p.line((12, 12), (12, 1.4), width=1.6)
        p.line((8.8, 2.8), (12, 6), (15.2, 2.8), width=1.4, light=0.85)
        p.line((10.2, 7), (12, 8.8), (13.8, 7), width=1.1, light=0.6)


def blasts(p):
    star = [(12 + r * math.sin(i * math.pi / 9 + 0.1), 12 - r * math.cos(i * math.pi / 9 + 0.1)) for i, r in enumerate([11.4, 6.2, 9, 5.8, 11, 6, 9.4, 6, 10.6] * 2)]
    p.area(*star)
    p.area(*[(12 + (x - 12) * 0.62, 12 + (y - 12) * 0.62) for x, y in star], light=0.35)
    p.disc(12, 12, 2.6)


def falls(p):
    p.area((9.6, 1), (14.4, 1), (14.4, 8), (18.6, 8), (12, 15.6), (5.4, 8), (9.6, 8))
    p.line((2, 19), (8.6, 19), (10.6, 21.6), (13, 18.6), (15.4, 19), (22, 19), width=1.8, light=0.75)


def airlessness(p):
    p.arc(9, 15, 6.8, 0, 360, width=1.9), p.arc(17.6, 7.6, 4, 0, 360, width=1.6, light=0.85), p.arc(8.6, 3.6, 2.2, 0, 360, width=1.3, light=0.65)
    p.arc(9, 15, 4, -80, -20, width=1.4, light=0.7)


def toxins(p):
    p.line((9.4, 1.8), (14.6, 1.8), width=1.8)
    p.line((10, 2), (10, 8.6), (4, 19), (5.4, 22), (18.6, 22), (20, 19), (14, 8.6), (14, 2), width=1.7)
    p.area((7.4, 15), (16.6, 15), (18.4, 19), (17.6, 20.4), (6.4, 20.4), (5.6, 19), light=0.6)
    p.disc(10.4, 17.8, 1.2), p.disc(13.8, 16.6, 0.9), p.disc(12.6, 12, 0.9, light=0.7)


def lightning(p):
    p.area((14.6, 0.6), (4.6, 13.4), (11, 13.4), (8.6, 23.4), (19.6, 9.4), (13, 9.4), (17.6, 0.6))
    p.area((14.6, 0.6), (4.6, 13.4), (11, 13.4), (12, 9), light=0.62)


def sound(p):
    p.disc(12, 12, 2.6)
    for r, light in ((5.6, 1), (8.6, 0.75), (11.4, 0.48)):
        p.arc(12, 12, r, 50, 130, width=1.7, light=light), p.arc(12, 12, r, 230, 310, width=1.7, light=light)


def hunger(p):
    p.turn = 45
    p.smooth((12, -1), (17.6, 2), (18, 8.6), (13.6, 14.4), (10.4, 14.4), (6, 8.6), (6.4, 2))
    p.smooth((8.6, 3), (11, 1.4), (10, 5), (8.6, 8), light=0.45)
    p.line((12, 14), (12, 21.4), width=2.2, light=0.75)
    p.disc(10.4, 22.4, 1.8, light=0.75), p.disc(13.6, 22.4, 1.8, light=0.75)


def void(p):
    p.disc(12, 12, 8.4), p.disc(12, 12, 6.6, light=0)
    p.turn = -24
    p.arc(12, 12, 11.6, 0, 360, width=1.6, light=0.7, flat=0.3)
    p.disc(12, 11, 4.6), p.disc(12, 11, 3.2, light=0)
    p.disc(23, 12, 1.6)


def unknown(p):
    p.arc(12, 8, 5.6, -90, 130, width=2.6)
    p.line((16.2, 11.7), (12.4, 14), (12, 16.6), width=2.6)
    p.disc(12, 21.4, 1.8)


ICONS = blows, projectiles, fire, cold, blasts, falls, airlessness, toxins, lightning, sound, hunger, void, unknown


for drawing in ICONS:
    pen = Pen()
    # a little smaller, or what is turned would be cut
    drawing(pen)
    shape = pen.pixels(80)
    solid = np.zeros((96, 96))
    solid[8:88, 8:88] = shape
    save('icon/' + drawing.__name__, solid + 0.4 * blur(solid, 3.5) * (1 - solid))

# ---------------------------------------------------------------- hexagons, standing on a point
N = 192
y, x = (np.mgrid[0:N, 0:N] + 0.5) / N * 2 - 1
hexagon = np.maximum(np.abs(x) / 0.866, np.abs(x) * 0.5 / 0.866 + np.abs(y))  # 1 on a hexagon that fills the picture
soft = 2.5 / N


def inside(d, at):
    return np.clip((at - d) / soft + 0.5, 0, 1)


save('hex', inside(hexagon, 0.86))
save('hex_shine', inside(hexagon, 0.84) * np.clip(0.15 + 0.85 * (y + 0.8) / 1.6, 0, 1) ** 1.5)
rim = inside(hexagon, 0.88) - inside(hexagon, 0.815)
thin = inside(hexagon, 0.75) - inside(hexagon, 0.725)
edge = rim + 0.5 * thin * (np.abs(y) < 0.36)
save('hex_edge', edge + 0.7 * blur(edge, 6) * (1 - edge))

# ---------------------------------------------------------------- circles
N = 640
y, x = (np.mgrid[0:N, 0:N] + 0.5) / N * 2 - 1
r, angle = np.hypot(x, y), np.degrees(np.arctan2(x, -y)) % 360
soft = 2.5 / N


def circle(at, width, *arcs):
    """Parts are given in degrees; without any it is whole."""
    line = np.clip((width / 2 - np.abs(r - at)) / soft + 0.5, 0, 1)
    return line * np.any([(angle >= a) & (angle < b) for a, b in arcs], axis=0) if arcs else line


def every(step, long, offset=0):
    return [(a + offset, a + offset + long) for a in np.arange(0, 360, step)]


ring = np.maximum.reduce([
    circle(0.95, 0.006), circle(0.905, 0.035, *every(3, 0.7)) * 0.55, circle(0.89, 0.065, *every(30, 0.9)),
    circle(0.83, 0.022, (8, 82), (128, 202), (248, 322)), circle(0.83, 0.006) * 0.5, circle(0.975, 0.02, (20, 50), (140, 170), (260, 290))])
save('ring', ring + 0.55 * blur(ring, 5) * (1 - ring))
orbit = np.maximum.reduce([circle(0.93, 0.05, (0, 74), (120, 194), (240, 314)), circle(0.84, 0.018, *every(12, 6)) * 0.7, circle(0.76, 0.012) * 0.5])
save('orbit', np.asarray(Image.fromarray(((orbit + 0.6 * blur(orbit, 9) * (1 - orbit)).clip(0, 1) * 255).astype(np.uint8)).resize((256, 256), Image.LANCZOS)) / 255)
rays = np.clip(np.cos(np.radians(angle * 9)) * 0.5 + np.cos(np.radians(angle * 5 + 40)) * 0.5, 0, 1) ** 1.6 * np.clip(1 - r, 0, 1) ** 1.3
save('rays', rays[::2, ::2])
save('glow', (np.clip(1 - r, 0, 1) ** 2.2)[::5, ::5])

# ---------------------------------------------------------------- one light of a gauge, a streak of light, bands and panels
y, x = (np.mgrid[0:32, 0:32] + 0.5) / 16 - 1
bar = np.clip((0.56 - np.abs(x)) * 16 + 0.5, 0, 1) * np.clip((0.5 - np.abs(y)) * 16 + 0.5, 0, 1)
save('light', bar + 0.45 * blur(bar, 3) * (1 - bar))
y, x = (np.mgrid[0:32, 0:512] + 0.5) / np.array([16, 256])[:, None, None] - 1
save('beam', np.clip(1 - np.abs(x), 0, 1) ** 0.8 * (np.exp(-(y * 9) ** 2) + 0.45 * np.exp(-(y * 2.6) ** 2) * (1 - np.abs(x)) ** 1.5))
save('band', np.repeat(np.sin(np.clip((1 - np.abs(x[:4])) * 1.5, 0, 1) * np.pi / 2) ** 2, 2, axis=0))
W, H = 288, 56
y, x = np.mgrid[0:H, 0:W] + 0.5
end = W - 10 - y * 0.6
card = np.clip(end - x, 0, 1)
save('card', card * np.clip(1.15 - (x / W) ** 2 * 0.75, 0, 1))
save('card_edge', card * np.maximum.reduce([(y > H - 3) * 1.0, (y < 2) * 0.4, (np.abs(end - x - 2) < 1.5) * 0.8]) * np.clip(0.15 + x / W, 0, 1))
W, H, CUT = 384, 468, 36
y, x = np.mgrid[0:H, 0:W] + 0.5
d = np.minimum.reduce([x, y, W - x, H - y, (x + W * 0 + y - CUT) * 0.707, ((W - x) + (H - y) - CUT) * 0.707])
save('panel', np.clip(d - 4, 0, 1) * (0.86 + 0.14 * (y.astype(int) % 6 < 3)))
corner = (np.minimum(x, W - x) < 70) & (np.minimum(y, H - y) < 70)
line = np.clip(1.5 - np.abs(d - 5), 0, 1) * 0.55 + np.clip(2.6 - np.abs(d - 5), 0, 1) * corner
save('panel_edge', np.clip(line + 0.6 * blur(line, 5) * (1 - np.clip(line, 0, 1)), 0, 1))
y, x = (np.mgrid[0:180, 0:320] + 0.5) / np.array([90, 160])[:, None, None] - 1
save('edges', np.clip(np.maximum(np.abs(x) * 1.05, np.abs(y)) - 0.5, 0, 1) ** 2 * 2.4)

# ---------------------------------------------------------------- what is behind everything: a honeycomb that fades away
W, H, SIZE = 960, 540, 26.0
y, x = np.mgrid[0:H, 0:W].astype(float)
best = np.full((H, W), 9.0)
wide, high = SIZE * 1.732, SIZE * 3
for ox, oy in ((0, 0), (wide / 2, high / 2)):
    dx, dy = (x - ox + wide / 2) % wide - wide / 2, (y - oy + high / 2) % high - high / 2
    best = np.minimum(best, np.maximum(np.abs(dx) / 0.866, np.abs(dx) * 0.5 / 0.866 + np.abs(dy)) / SIZE)
cells = np.clip((best - 0.93) * 26, 0, 1)
noise = np.random.default_rng(3).random((H // 27 + 1, W // 48 + 1))
noise = np.asarray(Image.fromarray((noise * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), float) / 255
save('honeycomb', cells * np.clip(noise * 1.5 - 0.35, 0, 1))
