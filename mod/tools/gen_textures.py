"""Draws all placeholder textures of the mod with Pillow.

Run from the project root:   python3 tools/gen_textures.py
Add a profession skin by adding a line to SKINS below (or just drop your own 64x64 PNG into
src/main/resources/assets/maniaccity/textures/entity/citizen/<id>.png).
"""
import os
import random
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources",
                    "assets", "maniaccity", "textures")

def hexc(v, a=255):
    return ((v >> 16) & 255, (v >> 8) & 255, v & 255, a)

# id: (shirt, pants, hair, skin)
SKINS = {
    "civilian":    (0x8B6B4A, 0x4A4A5A, 0x3B2A1A, 0xE0B48C),
    "farmer":      (0x5E8C3A, 0x6B4E2E, 0xB8892B, 0xD9A878),
    "butcher":     (0xEEEEEE, 0x555555, 0x2A2A2A, 0xE0B48C),
    "shopkeeper":  (0x7A4FA0, 0x3A3A48, 0x6B3F1F, 0xE8C09A),
    "police":      (0x1C3F94, 0x14286B, 0x1A1A1A, 0xE0B48C),
    "detective":   (0x5A4630, 0x2E2A26, 0x2A1E14, 0xD9A878),
    "firefighter": (0xC8281E, 0x222222, 0x4A3320, 0xE0B48C),
    "medic":       (0xF4F4F4, 0x4FA3C7, 0x8A5A2B, 0xE8C09A),
    "guard":       (0x3E4A3A, 0x2B3328, 0x1A1A1A, 0xD9A878),
    "judge":       (0x1A1A1A, 0x111111, 0xCFCFCF, 0xE0B48C),
    "lawyer":      (0x2F3F5F, 0x23293A, 0x4A3320, 0xE8C09A),
    "prosecutor":  (0x6A2A2A, 0x2A2224, 0x2A1E14, 0xE0B48C),
    "blogger":     (0xFF2DAA, 0x00E5FF, 0xF2E34A, 0xE8C09A),
    "food_seller": (0xF4F4F4, 0xC8C8C8, 0x5A3A1A, 0xE0B48C),
    "clothes_seller": (0xB06AE0, 0x3A2A5A, 0x1A1A1A, 0xE8C09A),
    "car_dealer":  (0x202A44, 0x202A44, 0x8A8A8A, 0xD9A878),
    "office_worker": (0xF2F2F2, 0x23293A, 0x3A2A1A, 0xE8C09A),
}

def skin(name, shirt, pants, hair, tone):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    rnd = random.Random(name)
    def box(x0, y0, x1, y1, col, noise=10):
        for x in range(x0, x1):
            for y in range(y0, y1):
                n = rnd.randint(-noise, noise)
                c = tuple(max(0, min(255, v + n)) for v in col[:3]) + (255,)
                img.putpixel((x, y), c)
    # head 0,0 - 32,16
    box(0, 0, 32, 16, hexc(tone), 6)
    box(8, 0, 16, 8, hexc(hair), 8)        # top
    box(24, 8, 32, 16, hexc(hair), 8)      # back
    box(0, 8, 8, 11, hexc(hair), 8)        # sides
    box(16, 8, 24, 11, hexc(hair), 8)
    box(8, 8, 16, 10, hexc(hair), 8)       # fringe
    for ex in (9, 14):                      # eyes
        img.putpixel((ex, 12), (30, 30, 40, 255))
        img.putpixel((ex + (0 if ex == 9 else 0), 13), (30, 30, 40, 255))
    d.line([(11, 14), (12, 14)], fill=(150, 80, 70, 255))
    # body 16,16 - 40,32
    box(16, 16, 40, 32, hexc(shirt), 6)
    # arms 40,16 - 56,32 and 32,48 - 48,64
    box(40, 16, 56, 32, hexc(shirt), 6)
    box(32, 48, 48, 64, hexc(shirt), 6)
    box(44, 28, 52, 32, hexc(tone), 5)      # hands (bottom faces)
    box(36, 60, 44, 64, hexc(tone), 5)
    # legs 0,16 - 16,32 and 16,48 - 32,64
    box(0, 16, 16, 32, hexc(pants), 6)
    box(16, 48, 32, 64, hexc(pants), 6)
    if name == "butcher":                   # blood stains on the apron
        for _ in range(14):
            x, y = rnd.randint(20, 35), rnd.randint(20, 31)
            img.putpixel((x, y), (140, 20, 20, 255))
    if name == "police":                    # badge
        d.rectangle([29, 20, 30, 21], fill=(240, 200, 60, 255))
    if name == "medic":                     # red cross
        d.rectangle([27, 20, 28, 24], fill=(200, 40, 40, 255))
        d.rectangle([25, 22, 30, 22], fill=(200, 40, 40, 255))
    img.save(os.path.join(ROOT, "entity", "citizen", name + ".png"))

_old_skin = skin
_citizens_done = False


def skin(name, *args, **kwargs):
    """The uniform skins are drawn by tools/gen_citizens.py now (real faces, clothes details, all professions)."""
    global _citizens_done
    if not _citizens_done:
        _citizens_done = True
        import importlib.util
        spec = importlib.util.spec_from_file_location("gen_citizens", os.path.join(os.path.dirname(os.path.abspath(__file__)), "gen_citizens.py"))
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        mod.main()


def item(name, painter):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    painter(ImageDraw.Draw(img), img)
    img.save(os.path.join(ROOT, "item", name + ".png"))

def blade(d, img):          # scalpel
    d.line([(3, 13), (11, 5)], fill=hexc(0x6B4E2E), width=2)
    d.polygon([(10, 6), (14, 2), (13, 7)], fill=hexc(0xD8D8E0))
    d.line([(10, 6), (14, 2)], fill=hexc(0xFFFFFF))

def cleaver(d, img):
    d.line([(2, 14), (7, 9)], fill=hexc(0x6B4E2E), width=2)
    d.rectangle([6, 2, 14, 9], fill=hexc(0xC8C8D0))
    d.rectangle([6, 2, 14, 3], fill=hexc(0xF0F0F6))
    d.rectangle([7, 4, 8, 5], fill=hexc(0x2A2A30))

def brush(d, img):
    d.line([(3, 13), (9, 7)], fill=hexc(0x8B6B4A), width=2)
    d.rectangle([8, 2, 13, 7], fill=hexc(0xD8C48A))
    for x in range(8, 14, 2):
        d.line([(x, 2), (x, 4)], fill=hexc(0xA08A4A))

def bag(color, stitch):
    def paint(d, img):
        d.rectangle([3, 5, 12, 14], fill=hexc(color))
        d.rectangle([4, 3, 11, 5], fill=hexc(color))
        d.line([(5, 3), (10, 3)], fill=hexc(stitch))
        d.line([(3, 8), (12, 8)], fill=hexc(stitch))
        d.rectangle([7, 9, 8, 10], fill=hexc(0xCCCCCC))
    return paint

def part(kind):
    def paint(d, img):
        skin_c, bone, blood = hexc(0xE0B48C), hexc(0xF0EAD8), hexc(0x8C1414)
        if kind == "head":
            d.ellipse([3, 2, 12, 12], fill=skin_c)
            d.rectangle([5, 6, 6, 7], fill=hexc(0x222222)); d.rectangle([9, 6, 10, 7], fill=hexc(0x222222))
            d.rectangle([4, 11, 11, 14], fill=blood)
        elif kind == "torso":
            d.rectangle([3, 2, 12, 13], fill=skin_c)
            d.rectangle([3, 12, 12, 14], fill=blood); d.rectangle([6, 5, 8, 7], fill=blood)
        elif kind == "arm":
            d.rectangle([6, 1, 9, 12], fill=skin_c); d.rectangle([6, 12, 9, 14], fill=blood)
            d.rectangle([7, 14, 8, 14], fill=bone)
        else:
            d.rectangle([5, 1, 9, 13], fill=skin_c); d.rectangle([5, 12, 9, 14], fill=blood)
            d.rectangle([6, 14, 8, 14], fill=bone)
    return paint

def organ(kind):
    cols = {"heart": 0xB01830, "liver": 0x6A2A1E, "kidney": 0x8A2A3A}
    def paint(d, img):
        c = hexc(cols[kind])
        if kind == "heart":
            d.ellipse([2, 3, 8, 9], fill=c); d.ellipse([7, 3, 13, 9], fill=c)
            d.polygon([(3, 8), (12, 8), (7, 14)], fill=c)
            d.rectangle([6, 1, 7, 3], fill=hexc(0xD05060))
        elif kind == "liver":
            d.ellipse([1, 4, 14, 12], fill=c); d.rectangle([2, 5, 5, 6], fill=hexc(0x8A3A2A))
        else:
            d.ellipse([3, 3, 11, 13], fill=c); d.ellipse([7, 6, 10, 10], fill=hexc(0x00000000))
            d.rectangle([9, 7, 12, 8], fill=hexc(0xD05060))
    return paint

def license_(d, img):
    d.rectangle([2, 2, 13, 13], fill=hexc(0xF2E8C8))
    d.rectangle([2, 2, 13, 3], fill=hexc(0x2E7D32))
    for y in (6, 8, 10):
        d.line([(4, y), (11, y)], fill=hexc(0x8A7A55))
    d.rectangle([10, 10, 12, 12], fill=hexc(0xC8A020))

def block_blood(level):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rnd = random.Random(level)
    blobs = {1: 4, 2: 8, 3: 14}[level]
    d = ImageDraw.Draw(img)
    for _ in range(blobs):
        cx, cy, r = rnd.randint(2, 13), rnd.randint(2, 13), rnd.randint(1, 3)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=hexc(rnd.choice([0x7A0E0E, 0x8C1414, 0x6A0A0A]), 235))
    img.save(os.path.join(ROOT, "block", "blood_%d.png" % level))

def block_terminal():
    for name, base in (("top", 0x4A5560), ("side", 0x39424B), ("bottom", 0x2A3036)):
        img = Image.new("RGBA", (16, 16), hexc(base))
        d = ImageDraw.Draw(img)
        d.rectangle([0, 0, 15, 15], outline=hexc(0x1E2328))
        if name == "side":
            d.rectangle([3, 3, 12, 8], fill=hexc(0x14301C)); d.rectangle([4, 4, 11, 7], fill=hexc(0x3DDC6A))
            for x in range(4, 12, 3):
                d.rectangle([x, 11, x + 1, 12], fill=hexc(0xAAAAAA))
        if name == "top":
            d.rectangle([3, 3, 12, 12], outline=hexc(0x6A7782))
        img.save(os.path.join(ROOT, "block", "business_terminal_%s.png" % name))

def phone(d, img):
    d.rectangle([5, 1, 10, 14], fill=hexc(0x20242A)); d.rectangle([6, 2, 9, 10], fill=hexc(0x3DB8E8))
    d.rectangle([7, 12, 8, 13], fill=hexc(0x888888))

def lockpick(d, img):
    d.line([(3, 12), (11, 4)], fill=hexc(0xB8B8B8)); d.line([(4, 12), (12, 4)], fill=hexc(0x8A8A8A))
    d.rectangle([11, 2, 13, 5], outline=hexc(0xC8A020))

def _faces(u, v, w, h, d):
    return dict(top=(u + d, v, w, d), bottom=(u + d + w, v, w, d), left=(u, v + d, d, h),
                front=(u + d, v + d, w, h), right=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))

def _fill(d, region, col, box=None):
    x, y, w, h = region
    if box is None:
        box = (0, 0, w - 1, h - 1)
    x0, y0, x1, y1 = box
    d.rectangle([x + x0, y + y0, x + min(x1, w - 1), y + min(y1, h - 1)], fill=col)

def _paint_box(d, dims, uv, col, faces=("top", "bottom", "left", "front", "right", "back")):
    f = _faces(*uv, *dims)
    for k in faces:
        _fill(d, f[k], col)
    return f

def block_payphone():
    for name, base in (("top", 0x3A6EA5), ("side", 0x2F5C8C)):
        img = Image.new("RGBA", (16, 16), hexc(base))
        d = ImageDraw.Draw(img)
        d.rectangle([0, 0, 15, 15], outline=hexc(0x1E3A5C))
        if name == "side":
            d.rectangle([4, 3, 11, 8], fill=hexc(0x9FD4F0)); d.rectangle([5, 11, 10, 13], fill=hexc(0xCCCCCC))
        img.save(os.path.join(ROOT, "block", "payphone_%s.png" % name))

def block_fuel_pump():
    img = Image.new("RGBA", (16, 16), hexc(0xC62828))
    d = ImageDraw.Draw(img)
    d.rectangle([3, 0, 12, 1], fill=hexc(0x222222))
    d.rectangle([4, 3, 11, 7], fill=hexc(0x101010)); d.rectangle([5, 4, 10, 6], fill=hexc(0x1F6F3A))
    d.rectangle([5, 5, 7, 5], fill=hexc(0x9CFFB0)); d.rectangle([9, 5, 10, 5], fill=hexc(0x9CFFB0))
    d.rectangle([4, 9, 11, 13], fill=hexc(0x8A8A8A)); d.rectangle([9, 9, 10, 13], fill=hexc(0x222222))
    d.rectangle([3, 14, 12, 15], fill=hexc(0x222222))
    d.rectangle([3, 8, 12, 8], fill=hexc(0xFFD600))
    img.save(os.path.join(ROOT, "block", "fuel_pump.png"))

def block_casino_oil():
    # oil derrick: black/steel/yellow
    img = Image.new("RGBA", (16, 16), hexc(0x2B2B2B)); d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 3], fill=hexc(0x555B61)); d.rectangle([8, 0, 12, 11], fill=hexc(0xFFC107))
    for y in range(0, 12, 3): d.line([(8, y), (12, y + 2)], fill=hexc(0x333333)); d.line([(12, y), (8, y + 2)], fill=hexc(0x333333))
    d.rectangle([0, 13, 15, 15], fill=hexc(0x1A1A1A)); d.rectangle([0, 4, 6, 8], fill=hexc(0x3A3A3A))
    img.save(os.path.join(ROOT, "block", "oil_derrick.png"))
    # casino table: green felt top with chips, dark wood sides
    top = Image.new("RGBA", (16, 16), hexc(0x0E6B34)); d = ImageDraw.Draw(top)
    d.rectangle([0, 0, 15, 15], outline=hexc(0x4A2B12)); d.ellipse([3, 4, 6, 7], fill=hexc(0xC62828)); d.ellipse([8, 8, 11, 11], fill=hexc(0x1565C0))
    d.ellipse([10, 3, 13, 6], fill=hexc(0x111111)); d.line([(2, 12), (13, 12)], fill=hexc(0xD4AF37))
    top.save(os.path.join(ROOT, "block", "casino_table_top.png"))
    side = Image.new("RGBA", (16, 16), hexc(0x3B2314)); d = ImageDraw.Draw(side)
    d.rectangle([0, 0, 15, 2], fill=hexc(0x0E6B34)); d.rectangle([0, 3, 15, 4], fill=hexc(0xD4AF37))
    side.save(os.path.join(ROOT, "block", "casino_table_side.png"))
    deed = Image.new("RGBA", (16, 16), hexc(0x151515)); d = ImageDraw.Draw(deed)
    d.rectangle([0, 0, 15, 7], fill=hexc(0xD4AF37), outline=hexc(0x6B5412)); d.rectangle([2, 2, 13, 5], fill=hexc(0x151515))
    d.text((3, 1), "$$", fill=hexc(0xD4AF37))
    d.rectangle([0, 8, 3, 15], fill=hexc(0x333333))
    deed.save(os.path.join(ROOT, "block", "casino_deed.png"))
    # items
    barrel = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(barrel)
    d.rectangle([4, 2, 11, 14], fill=hexc(0x1C1C1C), outline=hexc(0x000000)); d.rectangle([4, 5, 11, 6], fill=hexc(0xFFC107)); d.rectangle([4, 10, 11, 11], fill=hexc(0xFFC107))
    d.rectangle([6, 0, 9, 1], fill=hexc(0x555555))
    barrel.save(os.path.join(ROOT, "item", "oil_barrel.png"))
    sc = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(sc)
    d.rectangle([3, 3, 12, 13], fill=hexc(0x444A50), outline=hexc(0x1A1A1A)); d.rectangle([5, 5, 10, 9], fill=hexc(0x0B3D20))
    d.line([(5, 8), (7, 6), (8, 8), (10, 6)], fill=hexc(0x7CFC00)); d.rectangle([5, 11, 10, 11], fill=hexc(0xC62828))
    sc.save(os.path.join(ROOT, "item", "seismic_scanner.png"))

def block_garage_bay():
    top = Image.new("RGBA", (16, 16), hexc(0x37474F)); d = ImageDraw.Draw(top)
    d.rectangle([0, 0, 15, 15], outline=hexc(0xFFC107)); d.rectangle([4, 4, 11, 11], fill=hexc(0x546E7A))
    d.line([(5, 10), (10, 5)], fill=hexc(0xFFC107), width=2)
    top.save(os.path.join(ROOT, "block", "garage_bay_top.png"))
    side = Image.new("RGBA", (16, 16), hexc(0x263238)); d = ImageDraw.Draw(side)
    d.rectangle([0, 0, 15, 3], fill=hexc(0xFFC107))
    for x in range(0, 16, 4): d.line([(x, 0), (x + 3, 3)], fill=hexc(0x222222))
    d.rectangle([3, 6, 12, 13], fill=hexc(0x455A64), outline=hexc(0x90A4AE)); d.rectangle([5, 8, 10, 10], fill=hexc(0xFF7043))
    side.save(os.path.join(ROOT, "block", "garage_bay_side.png"))

def block_property_sign():
    img = Image.new("RGBA", (16, 16), hexc(0x8A5A2B))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 7], fill=hexc(0xF4F4F4), outline=hexc(0x5A3A18))
    d.rectangle([1, 1, 14, 3], fill=hexc(0xC62828))
    d.line([(3, 5), (12, 5)], fill=hexc(0x333333))
    img.save(os.path.join(ROOT, "block", "property_sign.png"))


# ---------------- phase 9 ----------------
CIVILIAN_LOOKS = [  # shirt, pants, hair, skin
    (0xC0392B, 0x2C3E50, 0x2A1A0A, 0xE0B48C), (0x2E86C1, 0x1B2631, 0x1A1A1A, 0xD9A878),
    (0x27AE60, 0x5D4E37, 0xB8892B, 0xE8C09A), (0xF1C40F, 0x34495E, 0x4A3320, 0xE0B48C),
    (0x8E44AD, 0x1C1C1C, 0x8A5A2B, 0xC68E5E), (0xECF0F1, 0x2874A6, 0x1A1A1A, 0x8D5A3A),
    (0xE67E22, 0x4A4A5A, 0x3B2A1A, 0xE8C09A), (0x16A085, 0x7B6B4A, 0xCFCFCF, 0xD9A878)]
OFFICE_LOOKS = [(0xF2F2F2, 0x23293A, 0x3A2A1A, 0xE8C09A), (0xD6EAF8, 0x1B2631, 0x1A1A1A, 0xD9A878),
                (0xFADBD8, 0x2C3E50, 0x8A5A2B, 0xE0B48C), (0xE8E8E8, 0x4A4A5A, 0xCFCFCF, 0x8D5A3A)]

def phone_item(body, screen, trim, camera=False, flip=False):
    def paint(d, img):
        if flip:
            d.rectangle([4, 1, 11, 6], fill=hexc(body)); d.rectangle([5, 2, 10, 5], fill=hexc(screen))
            d.rectangle([4, 7, 11, 14], fill=hexc(trim))
            for yy in (9, 11, 13):
                for xx in (6, 8, 10): d.point((xx, yy), fill=hexc(0xDDDDDD))
            return
        d.rectangle([4, 0, 11, 15], fill=hexc(body)); d.rectangle([5, 1, 10, 12], fill=hexc(screen))
        d.rectangle([4, 0, 11, 0], fill=hexc(trim)); d.rectangle([4, 15, 11, 15], fill=hexc(trim))
        d.rectangle([7, 13, 8, 14], fill=hexc(trim))
        if camera:
            d.rectangle([9, 2, 10, 3], fill=hexc(0x101010)); d.point((9, 5), fill=hexc(0x101010))
    return paint

def rope_item(d, img):
    for i in range(12):
        x, y = 2 + i, 12 - i
        d.rectangle([x, y, x + 1, y + 1], fill=hexc(0xC8A878 if i % 2 else 0x9C7A4A))
    d.arc([1, 8, 7, 14], 90, 270, fill=hexc(0x9C7A4A))

def pepper_item(d, img):
    d.rectangle([5, 4, 10, 14], fill=hexc(0xC62828)); d.rectangle([5, 4, 10, 6], fill=hexc(0x8E1B1B))
    d.rectangle([6, 1, 9, 3], fill=hexc(0x202020)); d.rectangle([9, 1, 12, 2], fill=hexc(0x202020))
    d.rectangle([6, 8, 9, 11], fill=hexc(0xF4F4F4)); d.point((7, 9), fill=hexc(0xC62828))

def flag_item(d, img):
    d.rectangle([3, 1, 4, 15], fill=hexc(0x5A3A1A)); d.rectangle([5, 2, 13, 9], fill=hexc(0x111111))
    d.rectangle([7, 4, 11, 7], fill=hexc(0xC62828)); d.point((8, 5), fill=hexc(0xFFFFFF)); d.point((10, 5), fill=hexc(0xFFFFFF))

# ---------------------------------------------------------------- clothing
# Every garment is a light, neutral base (it is tinted with the dye colour in game) plus an untinted overlay with seams,
# pockets, zips, stripes and logos. Armour-layout textures are 64x32: head (0,0), body (16,16), arms (40,16), legs (0,16).
GARMENTS = {
    "hoodie": "chest", "leather_jacket": "chest", "tracksuit": "chest", "tshirt": "chest", "shirt": "chest",
    "suit_jacket": "chest", "army_jacket": "chest",
    "jeans": "legs", "shorts": "legs", "trousers": "legs", "army_pants": "legs",
    "sneakers": "feet", "boots": "feet", "army_boots": "feet",
    "cap": "head", "beanie": "head", "balaclava": "head", "beret": "head",
}

CLEAR = (0, 0, 0, 0)

def grey(rnd, base=214, n=7, weave=True, x=0, y=0):
    v = base + rnd.randint(-n, n) + (3 if weave and (x + y) % 2 == 0 else 0)
    v = max(0, min(255, v))
    return (v, v, v, 255)

def cloth(img, x0, y0, x1, y1, rnd, base=214, n=7):
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), grey(rnd, base, n, True, x, y))

def px(img, x, y, col):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), col)

def over(img, x, y, col):
    """Alpha-blend an overlay pixel onto the overlay layer (so shading lines can overlap details)."""
    if not (0 <= x < img.width and 0 <= y < img.height):
        return
    r0, g0, b0, a0 = img.getpixel((x, y))
    r, g, b, a = col
    if a >= 255 or a0 == 0:
        img.putpixel((x, y), col); return
    t = a / 255.0
    img.putpixel((x, y), (int(r0 * (1 - t) + r * t), int(g0 * (1 - t) + g * t), int(b0 * (1 - t) + b * t), max(a0, a)))

def hline(img, x0, x1, y, col):
    for x in range(x0, x1): over(img, x, y, col)

def vline(img, x, y0, y1, col):
    for y in range(y0, y1): over(img, x, y, col)

def box(img, x0, y0, x1, y1, col):                      # outline, x1/y1 inclusive
    hline(img, x0, x1 + 1, y0, col); hline(img, x0, x1 + 1, y1, col); vline(img, x0, y0, y1 + 1, col); vline(img, x1, y0, y1 + 1, col)

def blob(img, rnd, x0, y0, x1, y1, n, dark=(0, 0, 0, 70), light=(255, 255, 255, 45)):
    for _ in range(n):
        cx, cy = rnd.randint(x0, x1 - 1), rnd.randint(y0, y1 - 1)
        col = dark if rnd.random() < 0.65 else light
        for dx in range(-1, 2):
            for dy in range(-1, 1):
                if rnd.random() < 0.7: over(img, cx + dx, cy + dy, col)

DARK = (0, 0, 0, 80); DARKER = (0, 0, 0, 125); SOFT = (0, 0, 0, 40); LIGHT = (255, 255, 255, 70)
BODY_FACES = {"front": (20, 20, 28, 32), "back": (32, 20, 40, 32), "right": (16, 20, 20, 32), "left": (28, 20, 32, 32)}
ARM_FACES = {"outer": (40, 20, 44, 32), "front": (44, 20, 48, 32), "inner": (48, 20, 52, 32), "back": (52, 20, 56, 32)}
LEG_FACES = {"outer": (0, 20, 4, 32), "front": (4, 20, 8, 32), "inner": (8, 20, 12, 32), "back": (12, 20, 16, 32)}
HEAD_FACES = {"right": (0, 8, 8, 16), "front": (8, 8, 16, 16), "left": (16, 8, 24, 16), "back": (24, 8, 32, 16)}

def garment_layers(name, kind):
    rnd = random.Random(name)
    base = Image.new("RGBA", (64, 32), CLEAR); ov = Image.new("RGBA", (64, 32), CLEAR)
    if kind == "chest":
        cloth(base, 16, 16, 40, 32, rnd); cloth(base, 40, 16, 56, 32, rnd)
        short = name == "tshirt"
        if short:                                                    # bare forearms
            for x in range(40, 56):
                for y in range(26, 32): base.putpixel((x, y), CLEAR)
        for f in ARM_FACES.values():                                 # cuffs / hems
            row = 25 if short else 30
            hline(ov, f[0], f[2], row, SOFT); hline(ov, f[0], f[2], row + 1, DARK if not short else SOFT)
        for f in BODY_FACES.values():
            hline(ov, f[0], f[2], 30, SOFT); hline(ov, f[0], f[2], 31, DARK)
        hline(ov, 20, 28, 20, SOFT); hline(ov, 32, 40, 20, SOFT)     # collar line, back
        vline(ov, 20, 20, 32, SOFT); vline(ov, 27, 20, 32, SOFT)     # side seams
        if name == "hoodie":
            hline(ov, 21, 27, 20, DARKER); hline(ov, 22, 26, 21, DARK)
            vline(ov, 23, 21, 26, (245, 245, 245, 200)); vline(ov, 25, 21, 26, (245, 245, 245, 200))
            box(ov, 22, 27, 25, 30, DARK); hline(ov, 22, 26, 28, SOFT)
            box(ov, 34, 20, 37, 23, DARK)                            # hood folded on the back
        elif name == "leather_jacket":
            for y in range(20, 32):
                over(ov, 23, y, (205, 205, 210, 255)); over(ov, 24, y, (150, 150, 158, 255) if y % 2 else (225, 225, 230, 255))
            for i in range(5):                                       # lapels
                over(ov, 21 + i // 2, 20 + i, DARKER); over(ov, 26 - i // 2, 20 + i, DARKER)
            hline(ov, 21, 23, 28, DARKER); hline(ov, 25, 27, 28, DARKER)       # pockets
            for f in ARM_FACES.values(): over(ov, f[0] + 1, 29, (205, 205, 210, 255))
            hline(ov, 20, 28, 30, DARK)
            blob(ov, rnd, 16, 20, 56, 32, 14, (0, 0, 0, 45), (255, 255, 255, 25))
        elif name == "tracksuit":
            for x in (17, 18, 29, 30): vline(ov, x, 20, 32, (245, 245, 245, 255))
            for x in (41, 42): vline(ov, x, 20, 32, (245, 245, 245, 255))
            for x in (53, 54): vline(ov, x, 20, 32, (245, 245, 245, 255))
            vline(ov, 23, 20, 32, (225, 225, 225, 255)); vline(ov, 24, 20, 32, (170, 170, 170, 255))
            hline(ov, 20, 28, 20, DARKER); hline(ov, 20, 28, 21, DARK)
        elif name == "tshirt":
            hline(ov, 22, 26, 20, DARKER); over(ov, 22, 21, DARK); over(ov, 25, 21, DARK); hline(ov, 23, 25, 22, DARK)
            hline(ov, 20, 28, 31, DARK)
        elif name == "shirt":
            for i in range(3):
                over(ov, 22 + i, 20 + i, DARKER); over(ov, 25 - i, 20 + i, DARKER)
            over(ov, 23, 23, (255, 255, 255, 255)); over(ov, 24, 23, (255, 255, 255, 255))
            for y in (25, 28):
                over(ov, 23, y, (255, 255, 255, 255)); over(ov, 24, y, (255, 255, 255, 255))
            box(ov, 21, 24, 22, 26, DARK)                            # breast pocket
            for f in ARM_FACES.values():
                hline(ov, f[0], f[2], 29, DARK); hline(ov, f[0], f[2], 30, LIGHT)
            hline(ov, 33, 39, 22, SOFT)                              # yoke
        elif name == "suit_jacket":
            for i in range(6):                                       # lapels and the shirt V
                over(ov, 21 + i // 2, 20 + i, DARKER); over(ov, 26 - i // 2, 20 + i, DARKER)
            for i in range(3):
                over(ov, 23, 20 + i, (240, 240, 246, 255)); over(ov, 24, 20 + i, (240, 240, 246, 255))
            for y in range(21, 27):
                over(ov, 23, y, (150, 20, 28, 255)); over(ov, 24, y, (120, 12, 20, 255))
            over(ov, 24, 27, DARKER); over(ov, 24, 29, DARKER)
            hline(ov, 21, 24, 28, DARKER); hline(ov, 26, 28, 28, DARKER)
            for f in ARM_FACES.values(): hline(ov, f[0], f[2], 31, (240, 240, 246, 255))
            vline(ov, 36, 20, 31, DARK)                              # back vent
        elif name == "army_jacket":
            blob(ov, rnd, 16, 16, 56, 32, 70, (0, 0, 0, 80), (255, 255, 255, 55))
            box(ov, 21, 22, 23, 24, DARK); box(ov, 25, 22, 27, 24, DARK)                    # chest pockets
            hline(ov, 24, 27, 27, DARKER)                                                   # name tape
            vline(ov, 24, 20, 32, DARK)
    elif kind == "legs":
        shorts = name == "shorts"
        cloth(base, 16, 28, 40, 32, rnd); cloth(base, 28, 16, 36, 20, rnd)
        cloth(base, 0, 16, 16, 26 if shorts else 32, rnd)
        belt = (58, 40, 22, 255)
        for f in BODY_FACES.values(): hline(ov, f[0], f[2], 28, belt)
        over(ov, 23, 28, (205, 180, 60, 255)); over(ov, 24, 28, (205, 180, 60, 255))
        for x in range(20, 40, 3): over(ov, x, 29, SOFT)
        if name == "jeans":
            for i in range(3): over(ov, 21 + i, 29 + i // 2, DARK); over(ov, 27 - i, 29 + i // 2, DARK)
            vline(ov, 24, 29, 32, DARK)
            for y in range(20, 32, 2): over(ov, 0, y, (255, 205, 90, 190)); over(ov, 11, y, (255, 205, 90, 120))
            hline(ov, 4, 8, 26, (255, 255, 255, 40)); hline(ov, 4, 8, 27, (255, 255, 255, 50))
            hline(ov, 0, 16, 30, (255, 255, 255, 45)); hline(ov, 0, 16, 31, DARK)
            box(ov, 33, 29, 35, 31, (255, 205, 90, 170)); box(ov, 36, 29, 38, 31, (255, 205, 90, 170))
            box(ov, 12, 20, 14, 23, (255, 205, 90, 170))
        elif name == "trousers":
            vline(ov, 5, 20, 32, SOFT); vline(ov, 6, 20, 32, LIGHT)
            vline(ov, 24, 29, 32, DARK)
            box(ov, 33, 29, 35, 30, DARK); box(ov, 36, 29, 38, 30, DARK)
            hline(ov, 0, 16, 31, DARK)
        elif name == "shorts":
            hline(ov, 0, 16, 24, DARK); hline(ov, 0, 16, 25, SOFT)
            vline(ov, 24, 29, 32, DARK)
            box(ov, 33, 29, 35, 31, DARK)
        elif name == "army_pants":
            blob(ov, rnd, 0, 16, 16, 32, 36, (0, 0, 0, 80), (255, 255, 255, 55))
            blob(ov, rnd, 16, 28, 40, 32, 10, (0, 0, 0, 80), (255, 255, 255, 55))
            box(ov, 0, 24, 3, 27, DARKER); box(ov, 8, 24, 11, 27, DARKER)                   # cargo pockets
            hline(ov, 0, 16, 31, DARK)
    elif kind == "feet":
        top = 24 if name in ("boots", "army_boots") else 27
        cloth(base, 0, top, 16, 32, rnd); cloth(base, 8, 16, 12, 20, rnd)
        for f in LEG_FACES.values():
            hline(ov, f[0], f[2], 31, (40, 40, 40, 255) if name != "sneakers" else (245, 245, 245, 255))
            hline(ov, f[0], f[2], 30, DARK)
        if name == "sneakers":
            hline(ov, 4, 8, 30, (245, 245, 245, 255))                                      # toe cap
            for y in (27, 28):
                over(ov, 5, y, (255, 255, 255, 255)); over(ov, 7, y, (255, 255, 255, 255))
            for i in range(4): over(ov, i, 28 + i // 2, (200, 30, 30, 255))                 # side flash
            hline(ov, 0, 4, 27, SOFT)
        elif name == "boots":
            hline(ov, 0, 16, top, (255, 255, 255, 60)); hline(ov, 0, 16, top + 1, SOFT)
            over(ov, 1, 26, (210, 180, 60, 255)); over(ov, 2, 26, (210, 180, 60, 255)); over(ov, 9, 26, (210, 180, 60, 255)); over(ov, 10, 26, (210, 180, 60, 255))
            hline(ov, 4, 8, 29, DARK); hline(ov, 12, 16, 29, SOFT)
        else:
            hline(ov, 0, 16, top, (255, 255, 255, 50))
            for y in range(top + 2, 30, 2):
                over(ov, 5, y, (20, 20, 20, 200)); over(ov, 6, y, (20, 20, 20, 200)); over(ov, 7, y, (20, 20, 20, 200))
            blob(ov, rnd, 0, 24, 16, 32, 8, (0, 0, 0, 55), (255, 255, 255, 25))
        cloth(base, 4, 16, 8, 20, rnd)
    else:                                                                                  # head
        cloth(base, 8, 0, 16, 8, rnd)
        if name == "balaclava":
            cloth(base, 0, 8, 32, 16, rnd)
            for x in range(8, 16):
                for y in (12, 13): base.putpixel((x, y), CLEAR)                            # eye slit
            hline(ov, 8, 16, 11, DARKER)
            for x in range(0, 32):
                for y in range(8, 16):
                    if (x + y) % 2: over(ov, x, y, (0, 0, 0, 22))
        else:
            bottom = 12 if name == "beanie" else 11 if name == "cap" else 10
            cloth(base, 0, 8, 32, bottom, rnd)
            cloth(base, 8, 0, 16, 8, rnd)
            if name == "cap":
                hline(ov, 8, 16, 10, DARKER); hline(ov, 8, 16, 11, (0, 0, 0, 0))
                hline(ov, 8, 16, 10, DARKER)
                for x in range(10, 14): over(ov, x, 9, (255, 255, 255, 235))
                over(ov, 11, 8, (255, 255, 255, 235)); over(ov, 12, 8, (255, 255, 255, 235))
                over(ov, 11, 3, (255, 255, 255, 120)); over(ov, 12, 3, (255, 255, 255, 120))
                vline(ov, 12, 0, 8, SOFT); hline(ov, 8, 16, 4, SOFT)
                for f in HEAD_FACES.values(): hline(ov, f[0], f[2], 10, SOFT)
            elif name == "beanie":
                for x in range(0, 32, 2): vline(ov, x, 8, 12, SOFT)
                for f in HEAD_FACES.values(): hline(ov, f[0], f[2], 11, DARK)
                for x in (11, 12):
                    for y in (3, 4): over(ov, x, y, (245, 245, 245, 255))
            else:                                                                          # beret
                hline(ov, 0, 32, 9, SOFT); hline(ov, 0, 32, 8, DARK)
                over(ov, 11, 3, DARKER); over(ov, 12, 3, DARKER); over(ov, 12, 4, DARKER)
    return base, ov

def garment_icon(name, kind):
    """16x16 item icon: tinted base plus untinted overlay."""
    rnd = random.Random(name + "i")
    base = Image.new("RGBA", (16, 16), CLEAR); ov = Image.new("RGBA", (16, 16), CLEAR)
    def fillr(x0, y0, x1, y1, b=214, n=6):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                px(base, x, y, grey(rnd, b - (14 if x in (x0, x1) or y == y1 else 0), n, True, x, y))
    if kind == "chest":
        short = name == "tshirt"
        fillr(4, 3, 11, 14)
        if short:
            fillr(1, 3, 4, 6); fillr(11, 3, 14, 6)
        else:
            fillr(1, 3, 4, 12); fillr(11, 3, 14, 12)
        for x in (6, 7, 8, 9): px(base, x, 3, CLEAR)
        if name == "hoodie":
            fillr(5, 1, 10, 3, 200); px(base, 7, 3, grey(rnd, 120)); px(base, 8, 3, grey(rnd, 120))
            hline(ov, 6, 10, 10, DARK); box(ov, 6, 10, 9, 13, DARK)
            vline(ov, 7, 4, 7, (245, 245, 245, 220)); vline(ov, 9, 4, 7, (245, 245, 245, 220))
        elif name == "leather_jacket":
            vline(ov, 7, 3, 15, (210, 210, 215, 255)); vline(ov, 8, 3, 15, (150, 150, 158, 255))
            for i in range(4): over(ov, 5 + i // 2, 3 + i, DARKER); over(ov, 10 - i // 2, 3 + i, DARKER)
            hline(ov, 5, 7, 10, DARKER); hline(ov, 9, 11, 10, DARKER)
        elif name == "tracksuit":
            for x in (2, 13): vline(ov, x, 4, 13, (245, 245, 245, 255))
            vline(ov, 7, 3, 15, (230, 230, 230, 255)); vline(ov, 8, 3, 15, (160, 160, 160, 255))
            vline(ov, 4, 4, 15, (245, 245, 245, 255)); vline(ov, 11, 4, 15, (245, 245, 245, 255))
        elif name == "tshirt":
            hline(ov, 6, 10, 3, DARKER); hline(ov, 4, 12, 13, SOFT)
        elif name == "shirt":
            for i in range(3): over(ov, 5 + i, 3 + i, DARKER); over(ov, 10 - i, 3 + i, DARKER)
            for y in (6, 8, 10, 12):
                over(ov, 7, y, (255, 255, 255, 255)); over(ov, 8, y, (255, 255, 255, 255))
            box(ov, 5, 7, 6, 9, DARK)
        elif name == "suit_jacket":
            for i in range(5): over(ov, 5 + i // 2, 3 + i, DARKER); over(ov, 10 - i // 2, 3 + i, DARKER)
            for y in range(3, 6): over(ov, 7, y, (240, 240, 246, 255)); over(ov, 8, y, (240, 240, 246, 255))
            for y in range(4, 10): over(ov, 7, y, (150, 20, 28, 255)); over(ov, 8, y, (120, 12, 20, 255))
            hline(ov, 5, 7, 11, DARKER); hline(ov, 9, 11, 11, DARKER)
        else:                                                                              # army jacket
            blob(ov, rnd, 1, 3, 15, 14, 14, (0, 0, 0, 80), (255, 255, 255, 55))
            box(ov, 5, 6, 6, 8, DARK); box(ov, 9, 6, 10, 8, DARK)
    elif kind == "legs":
        shorts = name == "shorts"
        fillr(4, 2, 11, 5)
        fillr(4, 6, 7, 8 if shorts else 14); fillr(8, 6, 11, 8 if shorts else 14)
        hline(ov, 4, 12, 2, (58, 40, 22, 255)); over(ov, 7, 2, (205, 180, 60, 255)); over(ov, 8, 2, (205, 180, 60, 255))
        if name == "jeans":
            vline(ov, 7, 3, 7, DARK); over(ov, 5, 3, DARK); over(ov, 10, 3, DARK)
            for y in range(6, 14, 2): over(ov, 4, y, (255, 205, 90, 190)); over(ov, 11, y, (255, 205, 90, 190))
            hline(ov, 4, 8, 12, (255, 255, 255, 45)); hline(ov, 8, 12, 12, (255, 255, 255, 45))
        elif name == "trousers":
            vline(ov, 5, 6, 14, SOFT); vline(ov, 10, 6, 14, SOFT)
        elif name == "army_pants":
            blob(ov, rnd, 4, 2, 12, 14, 18, (0, 0, 0, 80), (255, 255, 255, 55))
            box(ov, 4, 8, 5, 10, DARKER); box(ov, 10, 8, 11, 10, DARKER)
    elif kind == "feet":
        tall = name in ("boots", "army_boots")
        fillr(2, 5 if tall else 8, 6, 12); fillr(9, 5 if tall else 8, 13, 12)
        fillr(1, 12, 6, 13, 190); fillr(9, 12, 14, 13, 190)
        sole = (245, 245, 245, 255) if name == "sneakers" else (35, 35, 35, 255)
        hline(ov, 1, 7, 14, sole); hline(ov, 9, 15, 14, sole)
        if name == "sneakers":
            for x in (3, 4, 5): over(ov, x, 9, (255, 255, 255, 255)); over(ov, x + 7, 9, (255, 255, 255, 255))
            hline(ov, 1, 5, 12, (200, 30, 30, 255)); hline(ov, 9, 14, 12, (200, 30, 30, 255))
        elif name == "boots":
            hline(ov, 2, 7, 5, (255, 255, 255, 70)); hline(ov, 9, 14, 5, (255, 255, 255, 70))
            over(ov, 3, 8, (210, 180, 60, 255)); over(ov, 12, 8, (210, 180, 60, 255))
        else:
            for y in (7, 9, 11):
                hline(ov, 3, 6, y, (20, 20, 20, 200)); hline(ov, 9, 12, y, (20, 20, 20, 200))
            blob(ov, rnd, 1, 5, 14, 13, 6, (0, 0, 0, 55), (255, 255, 255, 25))
    else:
        if name == "balaclava":
            fillr(3, 3, 12, 13)
            for x in range(5, 11): px(base, x, 8, CLEAR); px(base, x, 9, CLEAR)
            hline(ov, 5, 11, 7, DARKER)
        elif name == "cap":
            fillr(3, 4, 12, 9); fillr(1, 9, 13, 10, 190)
            for x in range(6, 10): over(ov, x, 6, (255, 255, 255, 235))
            hline(ov, 1, 14, 10, DARK)
        elif name == "beanie":
            fillr(3, 4, 12, 11)
            for x in range(3, 13, 2): vline(ov, x, 8, 12, SOFT)
            hline(ov, 3, 13, 8, DARK)
            for x in (7, 8):
                for y in (2, 3): over(ov, x, y, (245, 245, 245, 255))
        else:                                                                              # beret
            fillr(2, 6, 13, 10); fillr(4, 4, 11, 6)
            over(ov, 7, 3, DARKER); over(ov, 8, 3, DARKER); hline(ov, 2, 14, 9, DARK)
    return base, ov

def garments():
    adir = os.path.join(ROOT, "models", "armor")
    os.makedirs(adir, exist_ok=True)
    for f in os.listdir(adir):
        if f.endswith(".png"): os.remove(os.path.join(adir, f))
    for name, kind in GARMENTS.items():
        base, ov = garment_layers(name, kind)
        layer = 2 if kind == "legs" else 1
        base.save(os.path.join(adir, "%s_layer_%d.png" % (name, layer)))
        ov.save(os.path.join(adir, "%s_layer_%d_overlay.png" % (name, layer)))
        ib, io = garment_icon(name, kind)
        ib.save(os.path.join(ROOT, "item", name + ".png")); io.save(os.path.join(ROOT, "item", name + "_overlay.png"))

def block_tex(name, painter, size=16):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0)); painter(ImageDraw.Draw(img), img)
    img.save(os.path.join(ROOT, "block", name + ".png"))

def display_case_textures():
    def wood(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x6B4A2B)); d.rectangle([0, 0, 15, 15], outline=hexc(0x4A321C))
        for y in (4, 8, 12): d.line([(1, y), (14, y)], fill=hexc(0x5A3E24))
    def glass(d, img):
        d.rectangle([0, 0, 15, 15], fill=(190, 225, 240, 70)); d.rectangle([0, 0, 15, 15], outline=(220, 240, 250, 190))
        d.line([(2, 2), (5, 5)], fill=(255, 255, 255, 200))
    block_tex("display_case_base", wood); block_tex("display_case_glass", glass)
    def phones(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x20242A))
        for i, col in enumerate((0x3DB8E8, 0x8E44AD, 0xF1C40F)):
            d.rectangle([1 + i * 5, 2, 4 + i * 5, 13], fill=hexc(0x101418)); d.rectangle([2 + i * 5, 3, 3 + i * 5, 11], fill=hexc(col))
    def clothes(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x3A2A4A))
        d.rectangle([3, 3, 12, 13], fill=hexc(0xC62828)); d.rectangle([0, 3, 3, 8], fill=hexc(0xC62828)); d.rectangle([12, 3, 15, 8], fill=hexc(0xC62828))
        d.rectangle([6, 2, 9, 3], fill=hexc(0xF4F4F4))
    def tools(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x2A2E34))
        d.rectangle([2, 4, 4, 13], fill=hexc(0xC62828)); d.rectangle([6, 3, 8, 13], fill=hexc(0xC8A878)); d.rectangle([10, 6, 13, 7], fill=hexc(0xB8B8B8))
        d.rectangle([10, 9, 13, 10], fill=hexc(0xB8B8B8))
    def gems(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x14142A))
        for (x, y, col) in ((3, 4, 0x4DD0E1), (8, 8, 0x2ECC71), (4, 10, 0xF4D03F), (11, 4, 0xE74C3C)):
            d.polygon([(x, y + 2), (x + 2, y), (x + 4, y + 2), (x + 2, y + 4)], fill=hexc(col))
    for i, f in enumerate((phones, clothes, tools, gems)): block_tex("display_case_k%d" % i, f)

def gang_flag_textures():
    def pole(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x5A3A1A)); d.line([(8, 0), (8, 15)], fill=hexc(0x3E2812))
    def cloth(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x111111)); d.rectangle([2, 2, 13, 13], outline=hexc(0xC62828))
        d.rectangle([5, 5, 10, 9], fill=hexc(0xC62828)); d.point((6, 6), fill=hexc(0xFFFFFF)); d.point((9, 6), fill=hexc(0xFFFFFF))
    block_tex("gang_flag_pole", pole); block_tex("gang_flag_cloth", cloth)

def phase9():
    os.makedirs(os.path.join(ROOT, "models", "armor"), exist_ok=True)
    for i, (sh, pa, ha, to) in enumerate(CIVILIAN_LOOKS): skin("civilian_%d" % i, sh, pa, ha, to)
    for i, (sh, pa, ha, to) in enumerate(OFFICE_LOOKS): skin("office_worker_%d" % i, sh, pa, ha, to)
    skin("soldier", 0x4B5320, 0x3E4A2A, 0x2A1A0A, 0xE0B48C)
    skin("recruiter", 0x4B5320, 0x2E381E, 0x1A1A1A, 0xD9A878)
    skin("builder", 0xE67E22, 0x3A3A48, 0x4A3320, 0xE0B48C)
    item("rope", rope_item); item("pepper_spray", pepper_item); item("gang_flag", flag_item)
    item("phone_smart", phone_item(0x1B2A3A, 0x4FC3F7, 0x0E1620, camera=True))
    item("phone_pro", phone_item(0x2A1E3A, 0xB388FF, 0x120C1C, camera=True))
    item("phone_gold", phone_item(0xC9A227, 0x1E1E1E, 0x8A6D12, camera=True))
    garments()
    display_case_textures(); gang_flag_textures()


def desk_textures():
    def top(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x3E2A18)); d.rectangle([1, 1, 14, 14], fill=hexc(0x1F5A3A)); d.rectangle([1, 1, 14, 14], outline=hexc(0xC9A227))
        d.rectangle([5, 4, 10, 8], fill=hexc(0xF4F0E0)); d.line([(6, 5), (9, 5)], fill=hexc(0x555555)); d.line([(6, 7), (9, 7)], fill=hexc(0x555555))
        d.rectangle([11, 10, 13, 13], fill=hexc(0xC9A227))
    def side(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x4A321C)); d.rectangle([0, 0, 15, 15], outline=hexc(0x2E1E10))
        d.rectangle([2, 2, 13, 13], outline=hexc(0x6B4A2B)); d.rectangle([6, 6, 9, 9], fill=hexc(0xC9A227))
    def bottom(d, img):
        d.rectangle([0, 0, 15, 15], fill=hexc(0x4A321C))
    block_tex("mayor_desk_top", top); block_tex("mayor_desk_side", side); block_tex("mayor_desk_bottom", bottom)

def phase11():
    skin("bum", 0x5A4A3A, 0x3A3A33, 0x2A2A22, 0xC9A07C)
    skin("bandit", 0x222222, 0x1A1A22, 0x111111, 0xD9A878)
    skin("worker", 0x37474F, 0x263238, 0x3A2A1A, 0xE0B48C)
    skin("mayor", 0x1F2A44, 0x1F2A44, 0x6A6A6A, 0xE8C09A)
    skin("president", 0x15151A, 0x15151A, 0x2A2A2A, 0xE0B48C)
    skin("king", 0x6A1B9A, 0xF4F4F4, 0xC9A227, 0xE8C09A)
    skin("leader", 0x3A3F45, 0x24282C, 0x1A1A1A, 0xE0B48C)
    desk_textures()

def main():
    os.makedirs(os.path.join(ROOT, "entity", "car"), exist_ok=True)
    for sub in ("entity/citizen", "item", "block"):
        os.makedirs(os.path.join(ROOT, sub), exist_ok=True)
    for name, (shirt, pants, hair, tone) in SKINS.items():
        skin(name, shirt, pants, hair, tone)
    item("scalpel", blade); item("cleaver", cleaver); item("scrub_brush", brush)
    item("butcher_bag", bag(0x6B4E2E, 0xC8A878)); item("sealed_bag", bag(0x2F3A44, 0x9FB4C4))
    for k in ("head", "torso", "arm", "leg"):
        item("body_part_" + k, part(k))
    for k in ("heart", "liver", "kidney"):
        item("organ_" + k, organ(k))
    item("business_license", license_)
    for lv in (1, 2, 3):
        block_blood(lv)
    block_terminal()
    item("phone", phone); item("lockpick", lockpick)
    # cars: no textures here. Models, icons and the colour atlas come from the car catalogue:
    #   java -cp out CarPreview icons src/main/resources   (see README, "Car library")
    block_payphone()
    block_property_sign()
    block_fuel_pump()
    block_casino_oil()
    block_garage_bay()
    phase9()
    phase11()
    print("textures written to", os.path.normpath(ROOT))

if __name__ == "__main__":
    main()
