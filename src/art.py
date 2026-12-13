#!/usr/bin/env python3
"""The art for 2nd Fleet: the real pictures from ART_DIR or assets/, else placeholders.

Usage: art.py <images out dir> [assets dir]
The map, the counters and the Strategic Air Displays are the 2nd Fleet v2.0b module's pictures, which may
not be committed: they live in ART_DIR (art-private/ in a clone, 2ndfleet/art-private in the project's files).
Each is copied byte for byte (never re-encoded). Without them, a placeholder of the same size and name is
drawn so the module still builds and tests.
"""
import os
import shutil
import sys

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(__file__))
import layout as L  # noqa: E402


def font(size):
    for f in ('DejaVuSans-Bold.ttf', '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',
              '/System/Library/Fonts/Supplemental/Arial Bold.ttf', 'arialbd.ttf'):
        try:
            return ImageFont.truetype(f, size)
        except OSError:
            pass
    return ImageFont.load_default()


def centred(d, box, text, size, fill):
    f = font(size)
    l, t, r, b = d.textbbox((0, 0), text, font=f)
    x = (box[0] + box[2] - (r - l)) / 2 - l
    y = (box[1] + box[3] - (b - t)) / 2 - t
    d.text((x, y), text, font=f, fill=fill)


ZONE_FILL = [(170, 242, 255), (150, 225, 245), (185, 235, 250), (160, 215, 240)]


def board(path, zones=None, names=None):
    """A placeholder map: the sea zones and display boxes as hexes on grey."""
    zones, names = zones or L.ZONES, names or L.ZONE_NAMES
    im = Image.new('RGB', (L.MAP_W, L.MAP_H), (160, 160, 164))
    d = ImageDraw.Draw(im)
    for (c, r), z in zones.items():
        pts = [(x / 2, y / 2) for x, y in L.hex_corners(c, r)]
        d.polygon(pts, fill=ZONE_FILL[names.index(z) % 4], outline=(60, 90, 110))
    for (c, r) in L.DISPLAYS:
        d.polygon([(x / 2, y / 2) for x, y in L.hex_corners(c, r)], fill=(255, 255, 255), outline=(90, 90, 90))
    for z in names:
        hexes = [h for h, n in zones.items() if n == z]
        cx = sum(L.hex_centre(*h)[0] for h in hexes) / len(hexes)
        cy = sum(L.hex_centre(*h)[1] for h in hexes) / len(hexes)
        centred(d, (cx - 300, cy - 40, cx + 300, cy + 40), z, 48, (40, 60, 80))
    centred(d, (0, 0, L.MAP_W, 160), 'placeholder map: build with ART_DIR for the real one', 60, (255, 255, 255))
    im.save(path)


def counter(path, p):
    w, h = p['size']
    rgb = L.SIDE_COLOURS[p['side']]
    im = Image.new('RGB', (w, h), rgb)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, w - 1, h - 1], outline=(20, 20, 20), width=2)
    words = p['name'].split()
    for i, wd in enumerate(words[:3]):
        centred(d, (0, 6 + i * (h - 12) / 3, w, 6 + (i + 1) * (h - 12) / 3), wd, 12 if w > 60 else 9,
                (255, 255, 255))
    im.save(path, format='GIF')


def display(path, title, size, names=None):
    im = Image.new('RGB', size, (200, 220, 240))
    d = ImageDraw.Draw(im)
    centred(d, (0, 0, size[0], 120), title, 36, (40, 60, 80))
    for i, z in enumerate(names or L.ZONE_NAMES):
        x0, y0 = 60 + (i % 2) * 480, 160 + (i // 2) * 318
        d.rectangle([x0, y0, x0 + 440, y0 + 290], outline=(40, 60, 80), width=3)
        centred(d, (x0, y0, x0 + 440, y0 + 50), z, 24, (40, 60, 80))
    im.save(path, format='GIF')


def icon(path, glyph):
    n = 96  # drawn at 4x, saved at 24 px
    im = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    ink = (43, 58, 85, 255)
    if glyph == 'd10':
        d.polygon([(48, 6), (90, 40), (48, 90), (6, 40)], fill=(250, 250, 245, 255), outline=ink, width=7)
        centred(d, (0, 20, n, 76), '10', 34, ink)
    elif glyph == 'notes':
        d.rectangle([20, 8, 76, 88], fill=(250, 250, 245, 255), outline=ink, width=6)
        for y in (30, 48, 66):
            d.line([32, y, 64, y], fill=ink, width=6)
    elif glyph == 'overview':                       # a map sheet with a view frame
        d.rectangle([8, 16, 88, 80], fill=(200, 230, 245, 255), outline=ink, width=6)
        d.rectangle([40, 34, 70, 60], outline=(200, 40, 40, 255), width=6)
    elif glyph == 'range':                          # two points joined by a thread
        d.line([18, 76, 78, 20], fill=(200, 40, 40, 255), width=7)
        for cx, cy in ((18, 76), (78, 20)):
            d.ellipse([cx - 12, cy - 12, cx + 12, cy + 12], fill=(250, 250, 245, 255), outline=ink, width=6)
    elif glyph in ('hide', 'show'):                 # a stack of counters, crossed out when hidden
        for i, y in enumerate((52, 38, 24)):
            d.rectangle([22 + i * 4, y, 62 + i * 4, y + 30], fill=(250, 250, 245, 255), outline=ink, width=5)
        if glyph == 'hide':
            d.line([10, 86, 86, 10], fill=(200, 40, 40, 255), width=9)
    elif glyph == 'camera':
        d.rounded_rectangle([8, 28, 88, 80], radius=10, fill=(250, 250, 245, 255), outline=ink, width=6)
        d.rectangle([30, 16, 60, 30], fill=ink)
        d.ellipse([32, 38, 64, 70], outline=ink, width=7)
    elif glyph == 'inventory':                      # a list
        for y in (20, 46, 72):
            d.rectangle([8, y - 7, 22, y + 7], fill=ink)
            d.line([32, y, 88, y], fill=ink, width=7)
    elif glyph == 'counters':                       # two counters
        d.rectangle([8, 30, 52, 74], fill=(0, 128, 0, 255), outline=ink, width=5)
        d.rectangle([44, 18, 88, 62], fill=(220, 30, 30, 255), outline=ink, width=5)
    elif glyph == 'turn':                           # a clock
        d.ellipse([10, 10, 86, 86], fill=(250, 250, 245, 255), outline=ink, width=7)
        d.line([48, 48, 48, 22], fill=ink, width=7)
        d.line([48, 48, 68, 58], fill=ink, width=7)
    elif glyph == 'air':                            # an aircraft seen from above
        d.polygon([(48, 6), (56, 36), (90, 56), (90, 64), (56, 56), (54, 78), (66, 88), (30, 88), (42, 78),
                   (40, 56), (6, 64), (6, 56), (40, 36)], fill=ink)
    else:
        centred(d, (0, 0, n, n), glyph, 60, ink)
    im.resize((24, 24), Image.LANCZOS).save(path)


def about(path, title):
    im = Image.new('RGB', (480, 320), (20, 50, 90))
    d = ImageDraw.Draw(im)
    centred(d, (0, 70, 480, 170), title, 40, (246, 239, 220))
    centred(d, (0, 180, 480, 230), '2nd Fleet (Victory Games, 1986)', 20, (210, 220, 235))
    im.save(path)


def box_about(out):
    """The About picture from the 2nd Fleet box cover (Mark, 2026-12-08: the Dock icon "bland and near useless. Need
    something based on the box art"): the Discord square (title above the ship, src/discord_icon.py) at the cover's
    own pixels, never resized. Core's Vassal fix draws the Mac Dock icon from the About picture. The cover is the
    publisher's art, so it comes from ART_DIR only (docs/copyright.md); without it the plain title card is used."""
    import discord_icon
    key = '2ndfleet'
    f, crop = discord_icon.GAMES[key]
    a = os.environ.get('ART_DIR')
    src = os.path.join(a, f) if a else None
    if not src or not os.path.exists(src):
        return False
    discord_icon.square(src, crop, 0).save(os.path.join(out, L.ABOUT_IMAGE))
    return True


ABOUT_WINDOW = 'about-window.png'


def about_window(out, title, version):
    """The About window's picture (core-rules "About"; Mark, 2026-12-13): the box art, the module's title and its
    version, and no other words. The 2nd Fleet box cover at its own pixels (from ART_DIR: publisher art) with a panel
    beside it; without the cover, the plain title card. The Dock icon keeps about.png (the Vassal fix)."""
    import discord_icon
    f, _ = discord_icon.GAMES['2ndfleet']
    a = os.environ.get('ART_DIR')
    src = os.path.join(a, f) if a else None
    if src and os.path.exists(src):
        cover = Image.open(src).convert('RGB')
    else:
        cover = Image.open(os.path.join(out, L.ABOUT_IMAGE)).convert('RGB')
    w, h = cover.size
    pw = max(560, h * 3 // 5)
    im = Image.new('RGB', (w + pw, h), (20, 50, 90))
    im.paste(cover, (0, 0))
    d = ImageDraw.Draw(im)
    big, small = max(40, h // 10), max(20, h // 24)
    while big > 20 and d.textlength(title, font=font(big)) > pw - 2 * (pw // 10):   # the title fits the panel, margins
        big -= 2
    centred(d, (w, 0, w + pw, h // 2 + big // 2), title, big, (246, 239, 220))
    centred(d, (w, h // 2 + big // 2, w + pw, h // 2 + big // 2 + 2 * small), 'Version ' + version, small, (210, 220, 235))
    im.save(os.path.join(out, ABOUT_WINDOW))


def main(out, assets=None, title='Module', version=''):
    os.makedirs(out, exist_ok=True)
    srcs = [a for a in (os.environ.get('ART_DIR'), assets) if a and os.path.isdir(a)]

    def have(name):
        for s in srcs:
            p = os.path.join(s, name)
            if os.path.exists(p):
                shutil.copy(p, os.path.join(out, name))
                return True
        return False

    real = have(L.MAP_IMAGE)
    if not real:
        board(os.path.join(out, L.MAP_IMAGE))
    if not have(L.MAP_IMAGE_FRENCH):
        board(os.path.join(out, L.MAP_IMAGE_FRENCH), L.ZONES_FRENCH, L.ZONE_NAMES_FRENCH)
    for side, (title_, img, size) in L.SAD.items():
        if not have(img):
            display(os.path.join(out, img), title_, size)
        if not have(L.SAD_FRENCH[side]):
            display(os.path.join(out, L.SAD_FRENCH[side]), title_, size, L.ZONE_NAMES_FRENCH)
    for p in L.PIECES:
        for f in p['images']:
            if not have(f):
                counter(os.path.join(out, f), p)
    for f, g in L.ICONS.items():
        if not have(f):
            icon(os.path.join(out, f), g)
    if not have(L.ABOUT_IMAGE) and not box_about(out):
        about(os.path.join(out, L.ABOUT_IMAGE), title)
    about_window(out, title, version)
    return real


def rules_pdf():
    """The rule book scan's path, if ART_DIR has it."""
    a = os.environ.get('ART_DIR')
    p = a and os.path.join(a, L.RULES_PDF)
    return p if p and os.path.exists(p) else None


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
