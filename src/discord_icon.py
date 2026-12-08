"""The module's Discord pictures (art assets in the shared "Vassal" Discord application).

Mark, 6-7 Dec 2026: "do me some discord pngs for the fleet series!" and "you can get the other fleet covers from
BGG". One 1024 x 1024 PNG per game (Discord recommends 1024 x 1024, 512 minimum), named by its asset key, plus one
for the series:

  2ndfleet, 3rdfleet, 5thfleet, 6thfleet, 7thfleet: a square from the box cover, with the title and the ship.
  fleet: the five covers side by side on navy, for the series (or when no game is chosen yet).

Covers: the main box-front image of each game on BoardGameGeek (2nd Fleet pic147226, 3rd Fleet pic147227, 5th Fleet
pic149810, Sixth Fleet pic48153, 7th Fleet pic522554), at the size BGG serves (792 px wide; Sixth Fleet 437 px;
7th Fleet 950 px). The pixels are only cropped and resized, never redrawn. The art is the publisher's, so the
covers and PNGs stay out of git (docs/copyright.md): the project's files 2ndfleet/discord/ and the delivery folder
(Discord/).

Usage: python3 src/discord_icon.py [covers dir, default art-private/covers] [out dir, default out/discord]
"""
import os
import sys
from PIL import Image

SIZE = 1024
NAVY = (12, 22, 40)

# asset key: (cover file, crop box (left, top, right, bottom) of a square, or a list of bands stacked top to bottom)
GAMES = {
    "2ndfleet": ("2nd Fleet (BGG pic147226).jpg", [(0, 14, 792, 340), (0, 500, 792, 966)]),
    "3rdfleet": ("3rd Fleet (BGG pic147227).jpg", (0, 152, 792, 944)),
    "5thfleet": ("5th Fleet (BGG pic149810).jpg", (240, 0, 760, 520)),
    "6thfleet": ("Sixth Fleet (BGG pic48153).jpg", (0, 96, 437, 533)),
    "7thfleet": ("7th Fleet (BGG pic522554).jpg", (0, 24, 950, 974)),
}


def square(cover, crop, size=None):
    """The square from the cover, resized to size (default SIZE); size=0 keeps the cover's own pixels."""
    size = SIZE if size is None else size
    im = Image.open(cover).convert("RGB")
    if isinstance(crop, tuple):
        sq = im.crop(crop)
    else:                                   # bands of the cover's full width, stacked with no gap
        w = crop[0][2] - crop[0][0]
        sq = Image.new("RGB", (w, sum(b[3] - b[1] for b in crop)))
        y = 0
        for b in crop:
            sq.paste(im.crop(b), (0, y))
            y += b[3] - b[1]
    assert abs(sq.width - sq.height) <= 2, (cover, sq.size)
    return sq.resize((size, size), Image.LANCZOS) if size else sq


def series(covers):
    """The five covers in a row, each at its own aspect, on navy, centred."""
    ims = [Image.open(os.path.join(covers, f)).convert("RGB") for f, _ in GAMES.values()]
    gap, margin = 12, 16
    h = 480
    row = [im.resize((round(im.width * h / im.height), h), Image.LANCZOS) for im in ims]
    # two rows: three covers, then two
    rows = [row[:3], row[3:]]
    widths = [sum(r.width for r in rr) + gap * (len(rr) - 1) for rr in rows]
    scale = min(1.0, (SIZE - 2 * margin) / max(widths), (SIZE - 2 * margin - gap) / (2 * h))
    c = Image.new("RGB", (SIZE, SIZE), NAVY)
    th = round(h * scale)
    top = (SIZE - 2 * th - gap) // 2
    for i, rr in enumerate(rows):
        rr = [r.resize((round(r.width * scale), th), Image.LANCZOS) for r in rr]
        w = sum(r.width for r in rr) + gap * (len(rr) - 1)
        x = (SIZE - w) // 2
        for r in rr:
            c.paste(r, (x, top + i * (th + gap)))
            x += r.width + gap
    return c


if __name__ == "__main__":
    covers = sys.argv[1] if len(sys.argv) > 1 else "art-private/covers"
    out = sys.argv[2] if len(sys.argv) > 2 else "out/discord"
    os.makedirs(out, exist_ok=True)
    for key, (f, crop) in GAMES.items():
        square(os.path.join(covers, f), crop).save(os.path.join(out, key + ".png"), optimize=True)
        print("wrote", key + ".png")
    series(covers).save(os.path.join(out, "fleet.png"), optimize=True)
    print("wrote fleet.png")
