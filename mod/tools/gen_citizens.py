"""Draws the uniform skins of the citizens (textures/entity/citizen/<profession>.png) with Pillow.

Run from the project root:   python3 tools/gen_citizens.py
Every profession has its own face, hair, clothes and details; the hat layer (32,0) carries caps and helmets (the
citizen model shows the head overlay for uniform skins, the jacket/sleeve/trouser layers stay hidden).
Face: white eyes with a coloured pupil (horizontal, like a player), brows, nose and mouth, optional beard or glasses.
"""
import os
import random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources",
                    "assets", "maniaccity", "textures", "entity", "citizen")


def rgb(v):
    return ((v >> 16) & 255, (v >> 8) & 255, v & 255)


def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


def dark(c, t=0.25):
    return mix(c, (0, 0, 0), t)


def light(c, t=0.2):
    return mix(c, (255, 255, 255), t)


class Skin:
    def __init__(self, name):
        self.img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.rnd = random.Random(name)

    def px(self, x, y, c, a=255):
        if 0 <= x < 64 and 0 <= y < 64:
            self.img.putpixel((x, y), tuple(c[:3]) + (a,))

    def rect(self, x0, y0, x1, y1, c, noise=6):
        """x1/y1 inclusive."""
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                n = self.rnd.randint(-noise, noise)
                self.px(x, y, tuple(max(0, min(255, v + n)) for v in c))


def build(name, s):
    k = Skin(name)
    tone = rgb(s["tone"])
    hair = rgb(s["hair"])
    shirt = rgb(s["shirt"])
    pants = rgb(s["pants"])
    shoes = rgb(s.get("shoes", 0x222222))
    sleeve = s.get("sleeve", "long")           # long | short
    # ---- head: all six faces skin, then hair
    k.rect(0, 8, 31, 15, tone, 4)
    k.rect(8, 0, 23, 7, tone, 4)
    style = s.get("style", "short")
    if style != "bald":
        k.rect(8, 0, 15, 7, hair, 8)                   # top
        k.rect(24, 8, 31, 15, hair, 8)                 # back of the head
        side_h = {"short": 10, "buzz": 9, "side": 11, "long": 15, "slick": 10}.get(style, 10)
        for x0 in (0, 16):
            k.rect(x0, 8, x0 + 7, side_h, hair, 8)     # temples
            if style == "long":
                k.rect(x0, 8, x0 + 1, 15, hair, 8)
        fringe = {"short": 9, "buzz": 8, "side": 10, "long": 10, "slick": 8}.get(style, 9)
        k.rect(8, 8, 15, fringe, hair, 8)
        if style == "side":                            # parting: one eyebrow-high flap
            k.rect(8, 10, 10, 10, hair, 8)
        if style == "long":
            k.rect(8, 8, 8, 12, hair, 8)
            k.rect(15, 8, 15, 12, hair, 8)
            k.rect(24, 8, 31, 15, hair, 8)
    else:
        k.rect(8, 0, 15, 7, mix(tone, hair, 0.12), 3)
    # ---- face (front 8..15 x 8..15): eyes y=12, brows y=11, nose y=13, mouth y=14
    eye = rgb(s.get("eyes", 0x4A6FA5))
    brow = mix(hair, (0, 0, 0), 0.3) if style != "bald" else dark(tone, 0.45)
    for ex, left in ((9, True), (13, False)):
        k.px(ex, 12, (245, 245, 250))
        k.px(ex + 1, 12, (245, 245, 250))
        k.px(ex + (1 if left else 0), 12, eye)         # pupil towards the nose
        k.px(ex + (1 if left else 0), 13, dark(tone, 0.12))
        k.px(ex, 11, brow)
        k.px(ex + 1, 11, brow)
    k.px(11, 13, dark(tone, 0.14))                     # nose
    k.px(12, 13, dark(tone, 0.14))
    mouth = mix(tone, (170, 70, 70), 0.55)
    k.px(11, 14, mouth)
    k.px(12, 14, mouth)
    beard = s.get("beard")
    bcol = mix(hair, tone, 0.12)
    if beard == "stubble":
        for x in range(9, 15):
            for y in (14, 15):
                if (x + y) % 2 == 0:
                    k.px(x, y, mix(tone, (60, 50, 45), 0.35))
    elif beard == "mustache":
        for x in (10, 11, 12, 13):
            k.px(x, 13 if x in (10, 13) else 14, bcol)
        k.px(11, 14, bcol)
        k.px(12, 14, bcol)
    elif beard == "beard":
        k.rect(9, 14, 14, 15, bcol, 6)
        k.px(10, 13, bcol)
        k.px(13, 13, bcol)
        k.px(11, 14, mouth)
        k.px(12, 14, mouth)
        k.rect(0, 13, 7, 15, bcol, 6)
        k.rect(16, 13, 23, 15, bcol, 6)
    if s.get("glasses"):
        frame = rgb(s.get("frame", 0x20232B))
        for x in (8, 9, 10, 11, 12, 13, 14, 15):
            k.px(x, 12, frame if x in (8, 11, 12, 15) else (200, 215, 230))
        k.px(9, 12, (210, 225, 240))
        k.px(10, 12, eye)
        k.px(13, 12, eye)
        for x in (9, 10, 13, 14):
            k.px(x, 11, frame)
            k.px(x, 13, frame)
        k.px(11, 12, frame)
        k.px(12, 12, frame)
    # ---- body, arms, legs
    k.rect(16, 20, 39, 31, shirt, 5)                   # torso: sides, front, back
    k.rect(20, 16, 35, 19, shirt, 4)                   # torso top/bottom
    sk = tone
    for ax, ay, vx in ((40, 16, 40), (32, 48, 32)):    # arms
        k.rect(ax + 4, ay, ax + 11, ay + 3, shirt, 4)
        k.rect(ax, ay + 4, ax + 15, ay + 15, shirt, 5)
        if sleeve == "short":
            k.rect(ax, ay + 9, ax + 15, ay + 15, sk, 4)
            k.rect(ax + 8, ay, ax + 11, ay + 3, sk, 3)
        else:
            k.rect(ax, ay + 13, ax + 15, ay + 15, s.get("cuff") and rgb(s["cuff"]) or sk, 3)   # hands
            k.rect(ax + 8, ay, ax + 11, ay + 3, sk, 3)
    for lx, ly in ((0, 16), (16, 48)):                 # legs
        k.rect(lx + 4, ly, lx + 11, ly + 3, pants, 4)
        k.rect(lx, ly + 4, lx + 15, ly + 15, pants, 5)
        k.rect(lx, ly + 12, lx + 15, ly + 15, shoes, 4)
        k.rect(lx + 8, ly, lx + 11, ly + 3, shoes, 3)
    # ---- clothes details on the torso front (20..27, 20..31) and back (32..39)
    coll = rgb(s.get("collar", s["shirt"]))
    if s.get("collar_style", "v") == "v":
        for i, x in enumerate((22, 23, 24, 25)):
            k.px(x, 20, sk)
        k.px(23, 21, sk)
        k.px(24, 21, sk)
        k.px(22, 21, light(coll, 0.2))
        k.px(25, 21, light(coll, 0.2))
    elif s["collar_style"] == "shirt":
        k.rect(22, 20, 25, 20, sk)
        k.px(22, 21, light(coll, 0.3))
        k.px(25, 21, light(coll, 0.3))
        k.px(23, 21, sk)
        k.px(24, 21, sk)
    elif s["collar_style"] == "high":
        k.rect(21, 20, 26, 20, light(coll, 0.15))
    if s.get("vest"):
        v = rgb(s["vest"])
        k.rect(20, 22, 22, 31, v, 4)
        k.rect(25, 22, 27, 31, v, 4)
        k.rect(32, 22, 39, 31, v, 4)
        k.rect(16, 22, 19, 31, v, 4)
        k.rect(28, 22, 31, 31, v, 4)
    if s.get("apron"):
        a = rgb(s["apron"])
        k.rect(21, 23, 26, 31, a, 4)
        k.px(21, 22, a)
        k.px(26, 22, a)
    if s.get("tie"):
        t = rgb(s["tie"])
        for y in range(21, 28):
            k.px(23, y, t)
            k.px(24, y, t if y > 21 else dark(t))
        k.px(23, 28, dark(t))
        k.px(24, 28, dark(t))
    if s.get("bowtie"):
        t = rgb(s["bowtie"])
        k.px(22, 21, t)
        k.px(23, 21, dark(t))
        k.px(24, 21, dark(t))
        k.px(25, 21, t)
    if s.get("buttons"):
        b = rgb(s["buttons"])
        for y in (23, 25, 27, 29):
            k.px(23, y, b)
    if s.get("belt"):
        b = rgb(s["belt"])
        k.rect(20, 30, 27, 30, b, 3)
        k.rect(16, 30, 19, 30, b, 3)
        k.rect(28, 30, 39, 30, b, 3)
        k.px(24, 30, (214, 190, 90))
    if s.get("stripes"):                               # reflective bands
        st = rgb(s["stripes"])
        for y in (25, 28):
            k.rect(16, y, 39, y, st, 2)
            k.rect(40, y, 55, y, st, 2)
    if s.get("pockets"):
        p = dark(shirt, 0.18)
        k.rect(21, 24, 22, 25, p, 2)
        k.rect(25, 24, 26, 25, p, 2)
    if s.get("badge"):
        b = rgb(s["badge"])
        k.rect(25, 22, 26, 23, b, 2)
    if s.get("cross"):
        c = rgb(s["cross"])
        k.rect(23, 22, 24, 26, c, 2)
        k.rect(22, 23, 25, 24, c, 2)
    if s.get("id_tag"):
        k.rect(21, 23, 22, 24, (240, 240, 235), 2)
        k.px(21, 23, (70, 90, 150))
    if s.get("press"):
        k.rect(25, 22, 27, 24, (245, 245, 120), 2)
        k.px(26, 23, (20, 20, 20))
    for x0, y0, x1, y1, col in s.get("patches", []):   # arbitrary stripes: (x0,y0,x1,y1,0xRRGGBB)
        k.rect(x0, y0, x1, y1, rgb(col), 3)
    for x0, y0, x1, y1, col in s.get("smudge", []):
        k.rect(x0, y0, x1, y1, rgb(col), 12)
    # ---- hat layer (32,0)-(63,15) over the head
    hat = s.get("hat")
    if hat:
        h = rgb(hat[1])
        acc = rgb(hat[2]) if len(hat) > 2 else light(h, 0.3)
        kind = hat[0]
        top = (40, 0, 47, 7)
        sides = ((32, 8, 39, 15), (48, 8, 55, 15))
        front = (40, 8, 47, 15)
        back = (56, 8, 63, 15)
        if kind in ("cap", "police", "beret", "chef", "helmet", "hardhat"):
            k.rect(40, 0, 47, 7, h, 5)
            k.rect(32, 8, 39, 10, h, 5)                # temple bands
            k.rect(48, 8, 55, 10, h, 5)
            k.rect(56, 8, 63, 10, h, 5)
            k.rect(40, 8, 47, 9, h, 5)                 # front band
            if kind in ("cap", "police"):
                k.rect(40, 10, 47, 10, dark(h, 0.35), 3)   # peak
                if kind == "police":
                    k.rect(43, 8, 44, 9, acc, 2)       # cap badge
            if kind == "helmet":
                k.rect(32, 8, 39, 12, h, 5)
                k.rect(48, 8, 55, 12, h, 5)
                k.rect(56, 8, 63, 12, h, 5)
                k.rect(42, 8, 45, 9, acc, 2)
            if kind == "hardhat":
                k.rect(40, 10, 47, 10, dark(h, 0.25), 3)
                k.rect(43, 0, 44, 7, light(h, 0.25), 3)
            if kind == "chef":
                k.rect(40, 0, 47, 7, (245, 245, 245), 3)
                k.rect(32, 8, 63, 9, (245, 245, 245), 3)
    k.img.save(os.path.join(ROOT, name + ".png"))


# ------------------------------------------------------------------ the professions
T_LIGHT, T_MID, T_TAN, T_DARK = 0xF0C8A0, 0xE0B48C, 0xC8946A, 0x8D5A3A

P = {
    "civilian": dict(tone=T_MID, hair=0x3B2A1A, shirt=0x8B6B4A, pants=0x4A4A5A, style="short", buttons=0x5A4630, collar_style="shirt", belt=0x2A2A2A),
    "office_worker": dict(tone=T_LIGHT, hair=0x3A2A1A, shirt=0xF2F2F2, pants=0x23293A, style="side", tie=0x8A2A3A, collar_style="shirt", belt=0x14161C, id_tag=True, glasses=True),
    "farmer": dict(tone=T_TAN, hair=0xB8892B, shirt=0x4F7F9A, pants=0x6B4E2E, style="short", hat=("cap", 0xC9B26A, 0xA89040), patches=[(21, 20, 22, 31, 0x5E7A3A), (25, 20, 26, 31, 0x5E7A3A)], collar_style="shirt", shoes=0x3A2A18, beard="stubble"),
    "butcher": dict(tone=T_MID, hair=0x2A2A2A, shirt=0xEEEEEE, pants=0x555555, style="buzz", apron=0xF4F4F4, smudge=[(21, 25, 26, 30, 0x8C1C1C)], beard="mustache", collar_style="shirt", shoes=0x1E1E1E, belt=0x3A2A1A),
    "mechanic": dict(tone=T_TAN, hair=0x2A1E14, shirt=0x2E5C8A, pants=0x2E5C8A, style="short", hat=("cap", 0x2E5C8A, 0xE0E0E0), collar_style="shirt", buttons=0xC8C8C8, belt=0x3A2A18, pockets=True, shoes=0x2A2A2A, beard="stubble",
                    smudge=[(21, 26, 24, 29, 0x14161C), (42, 22, 46, 26, 0x14161C), (6, 22, 9, 27, 0x14161C)], patches=[(25, 22, 27, 23, 0xE0C040)]),
    "bartender": dict(tone=T_LIGHT, hair=0x1E1410, shirt=0xF4F4F4, pants=0x111111, style="slick", vest=0x1C1C22, bowtie=0xB01E2E, collar_style="shirt", belt=0x111111, beard="mustache", shoes=0x0E0E0E),
    "journalist": dict(tone=T_MID, hair=0x6B3F1F, shirt=0xC8B58A, pants=0x3A3A48, style="side", glasses=True, frame=0x5A3A1E, collar_style="shirt", press=True, pockets=True, belt=0x4A3A24, shoes=0x4A3A24, sleeve="short"),
    "croupier": dict(tone=T_LIGHT, hair=0x14100C, shirt=0xF8F8F8, pants=0x0E0E12, style="slick", vest=0x7A1224, bowtie=0x111111, collar_style="shirt", buttons=0xD4B44A, belt=0x0E0E12, shoes=0x0A0A0A),
    "shopkeeper": dict(tone=T_LIGHT, hair=0x6B3F1F, shirt=0x7A4FA0, pants=0x3A3A48, style="side", apron=0x5A3A7A, collar_style="shirt", id_tag=True),
    "police": dict(tone=T_MID, hair=0x1A1A1A, shirt=0x2B4FA8, pants=0x14286B, style="buzz", hat=("police", 0x14286B, 0xE0C040), collar_style="shirt", tie=0x0E1A44, belt=0x111111, badge=0xE8C840, pockets=True, shoes=0x111111, patches=[(40, 18, 43, 19, 0xE8C840), (52, 18, 55, 19, 0xE8C840)]),
    "detective": dict(tone=T_TAN, hair=0x2A1E14, shirt=0x6A5A44, pants=0x2E2A26, style="side", hat=("cap", 0x4A3C2A, 0x7A6A4A), collar_style="shirt", tie=0x7A1F1F, beard="stubble", shoes=0x24201C, vest=0x4A3C2A, buttons=0xC8C8C8),
    "firefighter": dict(tone=T_MID, hair=0x4A3320, shirt=0xC8281E, pants=0x2A2A2A, style="short", hat=("helmet", 0xD8B01E, 0xC8281E), collar_style="high", stripes=0xE8E060, belt=0x111111, shoes=0x2A1E14, beard="mustache"),
    "medic": dict(tone=T_LIGHT, hair=0x8A5A2B, shirt=0xF4F4F4, pants=0x4FA3C7, style="side", cross=0xCC2E2E, collar_style="v", id_tag=True, shoes=0xE8E8E8, pockets=True, sleeve="short"),
    "guard": dict(tone=T_TAN, hair=0x1A1A1A, shirt=0x3E4A3A, pants=0x2B3328, style="buzz", hat=("cap", 0x2B3328, 0xB8B8B8), collar_style="shirt", belt=0x111111, badge=0xB8B8B8, shoes=0x151515, beard="stubble", pockets=True),
    "judge": dict(tone=T_LIGHT, hair=0xCFCFCF, shirt=0x1A1A1A, pants=0x111111, style="side", collar_style="shirt", patches=[(22, 20, 25, 22, 0xF4F4F4)], beard="mustache", glasses=True, frame=0x777777, shoes=0x0A0A0A),
    "lawyer": dict(tone=T_LIGHT, hair=0x4A3320, shirt=0x2F3F5F, pants=0x23293A, style="slick", tie=0xC8B04A, collar_style="shirt", patches=[(23, 20, 24, 20, 0xF4F4F4)], buttons=0xB0B0B0, shoes=0x14141A, belt=0x14141A),
    "prosecutor": dict(tone=T_MID, hair=0x2A1E14, shirt=0x6A2A2A, pants=0x2A2224, style="side", tie=0xE0E0E0, collar_style="shirt", glasses=True, frame=0x20232B, shoes=0x14141A),
    "blogger": dict(tone=T_LIGHT, hair=0xF2E34A, shirt=0xFF2DAA, pants=0x00E5FF, style="long", collar_style="v", shoes=0xF4F4F4, sleeve="short", patches=[(21, 24, 26, 26, 0x8A1EE0)]),
    "food_seller": dict(tone=T_MID, hair=0x5A3A1A, shirt=0xF4F4F4, pants=0xC8C8C8, style="short", hat=("chef", 0xF4F4F4), apron=0xFFFFFF, smudge=[(21, 27, 25, 30, 0xC8A070)], collar_style="shirt", shoes=0x8A8A8A),
    "clothes_seller": dict(tone=T_LIGHT, hair=0x1A1A1A, shirt=0xB06AE0, pants=0x3A2A5A, style="long", collar_style="v", tie=None, patches=[(21, 28, 26, 28, 0xE8D0F4)], shoes=0xE8E8E8, id_tag=True),
    "car_dealer": dict(tone=T_TAN, hair=0x8A8A8A, shirt=0x202A44, pants=0x202A44, style="slick", tie=0xC82E2E, collar_style="shirt", patches=[(21, 20, 26, 20, 0xF4F4F4)], beard="mustache", shoes=0x0E0E14, belt=0x0E0E14, id_tag=True),
    "bum": dict(tone=0xC9A07C, hair=0x2A2A22, shirt=0x5A4A3A, pants=0x3A3A33, style="long", beard="beard", collar_style="v", smudge=[(17, 22, 30, 31, 0x2A2418), (0, 20, 15, 31, 0x2A2418)], shoes=0x2A241C, sleeve="long"),
    "bandit": dict(tone=T_MID, hair=0x111111, shirt=0x222222, pants=0x1A1A22, style="buzz", hat=("cap", 0x111111, 0xAA2222), beard="stubble", collar_style="high", patches=[(40, 20, 55, 21, 0x8A1E1E)], shoes=0x0A0A0A, belt=0x5A4A2A),
    "worker": dict(tone=T_TAN, hair=0x3A2A1A, shirt=0xE08A1E, pants=0x3A3A48, style="short", hat=("hardhat", 0xE8C42A), collar_style="shirt", stripes=0xE8E8D0, belt=0x3A2A18, beard="stubble", shoes=0x3A2A18, pockets=True),
    "mayor": dict(tone=T_LIGHT, hair=0x9A9A9A, shirt=0x1F3A5F, pants=0x1A2438, style="side", tie=0xC8A030, collar_style="shirt", patches=[(21, 20, 26, 20, 0xF4F4F4), (40, 16, 55, 17, 0xC8A030)], buttons=0xD4B44A, beard="mustache", glasses=True, frame=0x8A6A20, shoes=0x0E0E14),
    "president": dict(tone=T_LIGHT, hair=0x555555, shirt=0x101820, pants=0x0A0E14, style="slick", tie=0x1E3C8A, collar_style="shirt", patches=[(21, 20, 26, 20, 0xFFFFFF), (25, 22, 26, 23, 0xC8A030)], shoes=0x050608, belt=0x050608),
    "king": dict(tone=T_LIGHT, hair=0xCFCFCF, shirt=0x6A1E8A, pants=0x3A104F, style="long", beard="beard", collar_style="high", hat=("cap", 0xE8C42A, 0xFFFFFF), patches=[(16, 20, 39, 21, 0xF4F4F4), (20, 24, 27, 24, 0xE8C42A), (20, 28, 27, 28, 0xE8C42A)], shoes=0x2A1050),
    "leader": dict(tone=T_MID, hair=0x1A1A1A, shirt=0x4A1E1E, pants=0x2A1414, style="slick", collar_style="high", hat=("cap", 0x2A1414, 0xC83030), patches=[(40, 18, 43, 19, 0xC83030), (52, 18, 55, 19, 0xC83030)], belt=0x111111, beard="stubble", badge=0xC83030, shoes=0x0A0A0A),
    "soldier": dict(tone=T_MID, hair=0x2A1A0A, shirt=0x4B5320, pants=0x3E4A2A, style="buzz", hat=("helmet", 0x4B5320, 0x2E3818), collar_style="high", pockets=True, belt=0x2A2A1A, shoes=0x1E1A10, patches=[(40, 18, 43, 19, 0x2E3818), (52, 18, 55, 19, 0x2E3818)], smudge=[(16, 20, 39, 31, 0x3A4418)]),
    "recruiter": dict(tone=T_TAN, hair=0x1A1A1A, shirt=0x4B5320, pants=0x2E381E, style="buzz", hat=("beret", 0x7A1E1E, 0xE0C040), collar_style="shirt", tie=0x2E381E, badge=0xE0C040, belt=0x2A2A1A, shoes=0x1E1A10, beard="mustache"),
    "builder": dict(tone=T_MID, hair=0x4A3320, shirt=0xE67E22, pants=0x3A3A48, style="short", hat=("hardhat", 0xF0F0F0, 0xE0E0E0), collar_style="shirt", stripes=0xE8E8D0, belt=0x3A2A18, pockets=True, shoes=0x3A2A18, beard="stubble", sleeve="short"),
}

# civilian_0..7 and office_worker_0..3 are alternative looks of the two commonest professions
CIVILIAN_LOOKS = [
    dict(tone=T_MID, hair=0x3B2A1A, shirt=0x8B6B4A, pants=0x4A4A5A, style="short"),
    dict(tone=T_LIGHT, hair=0xB8892B, shirt=0x4A7A9A, pants=0x2E3A4A, style="side"),
    dict(tone=T_TAN, hair=0x1A1A1A, shirt=0x9A4A4A, pants=0x3A3A3A, style="buzz", beard="stubble"),
    dict(tone=T_DARK, hair=0x111111, shirt=0xE0C050, pants=0x2A3A5A, style="short"),
    dict(tone=T_LIGHT, hair=0x8A3A1A, shirt=0x5A8A5A, pants=0x5A4A3A, style="long"),
    dict(tone=T_MID, hair=0x6B5A3A, shirt=0xC8C8C8, pants=0x2A2A3A, style="side", glasses=True),
    dict(tone=T_TAN, hair=0x2A2A2A, shirt=0x6A4A8A, pants=0x3A3A4A, style="slick", beard="mustache"),
    dict(tone=T_DARK, hair=0x1A1A1A, shirt=0xD8D8D8, pants=0x3A5A7A, style="buzz"),
]
OFFICE_LOOKS = [
    dict(tone=T_LIGHT, hair=0x3A2A1A, shirt=0xF2F2F2, pants=0x23293A, style="side", tie=0x8A2A3A, glasses=True),
    dict(tone=T_MID, hair=0x1A1A1A, shirt=0xBFD4EA, pants=0x2A2A33, style="slick", tie=0x1E3C6A),
    dict(tone=T_LIGHT, hair=0x8A5A2B, shirt=0xF8F0F0, pants=0x3A2A3A, style="long", collar_style="v"),
    dict(tone=T_TAN, hair=0x111111, shirt=0xE8E8E0, pants=0x1E2430, style="short", tie=0x2A6A4A, beard="stubble"),
]


def youth():
    tones = [0xEDBA99, 0x9E684C, 0xCE9976, 0x82543F]
    hairs = [0x844C2D, 0x30251F, 0x25212A, 0x432B20]
    for role, colors in {
        "pupil": [0x256A90, 0xA44557, 0x4B7656, 0xC37C30],
        "preschooler": [0xDF9644, 0x51B3A0, 0xAF71BA, 0x589CDB],
        "street_child": [0x697A6A, 0x8D6558, 0x647385, 0x796E86],
    }.items():
        for i, color in enumerate(colors):
            patches = ([(33, 22, 38, 29, 0xA97442), (21, 21, 21, 27, 0x9A6B40), (26, 21, 26, 27, 0x9A6B40)] if role == "pupil"
                       else [(22, 24, 25, 27, 0xFFE477), (23, 23, 24, 28, 0xFFE477)] if role == "preschooler"
                       else [(5, 25, 7, 27, 0x7D7057), (22, 27, 25, 29, 0x585044)])
            build(role + "_" + str(i), dict(tone=tones[i], hair=hairs[i], style=["side", "long", "short", "buzz"][i],
                shirt=color, pants=0x36455A, shoes=0x39373C, collar_style="high", patches=patches))
    build("educator", dict(tone=tones[2], hair=0x54382C, style="long", glasses=True, shirt=0x598777,
                           pants=0x3D4149, id_tag=True, buttons=0xF3DFBF))


def main():
    os.makedirs(ROOT, exist_ok=True)
    for name, spec in P.items():
        s = dict(spec)
        s.setdefault("collar_style", "v")
        build(name, s)
    for i, look in enumerate(CIVILIAN_LOOKS):
        s = dict(P["civilian"]); s.update(look)
        build("civilian_%d" % i, s)
    for i, look in enumerate(OFFICE_LOOKS):
        s = dict(P["office_worker"]); s.update(look)
        build("office_worker_%d" % i, s)
    youth()
    print("drew", len(P) + len(CIVILIAN_LOOKS) + len(OFFICE_LOOKS) + 13, "skins")


if __name__ == "__main__":
    main()
