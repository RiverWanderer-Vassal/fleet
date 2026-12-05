"""The terrain of each hex, the bases and the all-land hexsides, read from the map picture (rule 5.0, 5.5): writes
src/terrain.json (committed, so a build without the art has it). Not part of the build. Run from the repo:

    python3 src/mapdata/terrain.py art-private/map.gif art-private/map-french.png

Each hex: 'sea', 'coast' (part land, part water), 'fiord' (the map's fiord colour), 'land' or 'pack' (pack ice); drift
ice and the sub-oceanic ridges are marked too. The map's colours are tools only, never player text. A hexside is
"land" when every point along it is land (5.2: a surface unit can never cross a hexside entirely of land). The bases
are listed by hand from the map's symbols (BASES), checked against the symbols found on the picture.
"""
import json
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
import layout as L  # noqa: E402

SEA, WHITE, PURPLE, RIDGE, GREY = (170, 242, 255), (255, 255, 255), (139, 127, 255), (0, 0, 255), (160, 160, 164)
LAND = {(255, 207, 127), (204, 128, 0), (204, 192, 0), (22, 204, 0), (0, 128, 0)}

# printed hex -> (kind, side, name); from the map's symbols (5.5: port, airfield, landing strip)
BASES = {
    '0138': ('strip', 'NATO', 'Narssarssuaq'), '0630': ('strip', 'NATO', 'Angmagssalik'),
    '1420': ('strip', 'NATO', 'Mesters Vig'), '1928': ('strip', 'NATO', 'Akureyri'),
    '2106': ('strip', 'NATO', 'Longyearbyen'), '2119': ('strip', 'NATO', 'Jan Mayen'), '2229': ('strip', 'NATO', 'Hofn'),
    '2930': ('strip', 'NATO', 'Vagar'), '3529': ('strip', 'NATO', 'Sumburgh'), '3531': ('strip', 'NATO', 'Kirkwall'),
    '1831': ('airfield', 'NATO', 'Keflavik'), '3308': ('airfield', 'NATO', 'Banak'), '3313': ('airfield', 'NATO', 'Andoya'),
    '3334': ('airfield', 'NATO', 'Stornoway'), '3411': ('airfield', 'NATO', 'Bardufoss'), '3516': ('airfield', 'NATO', 'Bodo'),
    '3532': ('airfield', 'NATO', 'Wick'), '3720': ('airfield', 'NATO', 'Orland'), '3733': ('airfield', 'NATO', 'Lossiemouth'),
    '3833': ('airfield', 'NATO', 'Leuchars'), '4236': ('airfield', 'NATO', 'Upper Heyford'),
    '1830': ('port', 'NATO', 'Reykjavik'), '3311': ('port', 'NATO', 'Tromso'), '3412': ('port', 'NATO', 'Narvik'),
    '3721': ('port', 'NATO', 'Trondheim'), '3736': ('port', 'NATO', 'Holy Loch/Faslane'), '3834': ('port', 'NATO', 'Rosyth'),
    '3926': ('port', 'NATO', 'Bergen'),
    '3605': ('airfield', 'Soviet', 'Pechenga'), '3705': ('airfield', 'Soviet', 'Polyarnyy'),
    '3805': ('airfield', 'Soviet', 'Murmansk'), '3806': ('airfield', 'Soviet', 'Kilpyavr'),
    '3905': ('airfield', 'Soviet', 'Kildenstroy'), '3906': ('airfield', 'Soviet', 'Olenogorsk'),
    '4006': ('airfield', 'Soviet', 'Monchegorsk'),
    '4406': ('port', 'Soviet', 'Kem'), '4501': ('port', 'Soviet', 'Mezen'), '4503': ('port', 'Soviet', "Arkhangel'sk"),
    '4504': ('port', 'Soviet', 'Severodvinsk'),
}
# "Bringing in the French": the expansion map's bases (NATO; the map's symbols)
BASES_FRENCH = {'4342': ('port', 'NATO', 'Devonport'), '4440': ('port', 'NATO', 'Portland'),
                '4540': ('port', 'NATO', 'Portsmouth'), '4541': ('port', 'NATO', 'Cherbourg'),
                '4544': ('port', 'NATO', 'Brest'), '4343': ('airfield', 'NATO', 'St Mawgen'),
                '4744': ('airfield', 'NATO', 'Lann-Bihoue')}


def classify(px, c, r):
    x, y = L.hex_centre(c, r)
    n = sea = white = purple = ridge = land = grey = 0
    for dx in range(-50, 51, 2):
        for dy in range(-46, 47, 2):
            if abs(dx) * 0.5 + abs(dy) * 0.866 > 46 or abs(dx) > 58:   # inside the hex, clear of its edges
                continue
            p = px[int(x + dx), int(y + dy)]
            n += 1
            if p == SEA: sea += 1
            elif p == WHITE: white += 1
            elif p == PURPLE: purple += 1
            elif p == RIDGE: ridge += 1
            elif p in LAND: land += 1
            elif p == GREY: grey += 1
    water = sea + purple + ridge
    out = {}
    if purple >= 0.15 * n: out['t'] = 'fiord'
    elif water < 0.02 * n: out['t'] = 'pack' if white > 0.7 * n and land < 0.05 * n else 'land'   # (white on land: lettering)
    elif land >= 0.02 * n: out['t'] = 'coast'
    else: out['t'] = 'sea'
    if out['t'] in ('sea', 'coast') and white >= 0.08 * n and sea > 0.3 * n: out['drift'] = 1
    if ridge >= 0.4 * n: out['ridge'] = 1
    return out


def corners(c, r):
    x, y = L.hex_centre(c, r)
    s, h = L.SIDE, L.DY / 2
    return [(x + s, y), (x + s / 2, y - h), (x - s / 2, y - h), (x - s, y), (x - s / 2, y + h), (x + s / 2, y + h)]


def neighbours(c, r):
    odd = c % 2
    for dc, dr in ((0, -1), (0, 1), (-1, -1 + odd), (-1, odd), (1, -1 + odd), (1, odd)):
        yield c + dc, r + dr


def land_side(px, a, b):
    """Every point along the hexside between hexes a and b is land (ignoring the black lines drawn on it)."""
    ca = {(round(p[0]), round(p[1])) for p in corners(*a)}
    shared = [p for p in corners(*b) if (round(p[0]), round(p[1])) in ca]
    if len(shared) != 2:
        return False
    (x1, y1), (x2, y2) = shared
    seen = 0
    for centre in (L.hex_centre(*a), L.hex_centre(*b)):
        for i in range(2, 19):
            t = i / 20
            ex, ey = x1 + (x2 - x1) * t, y1 + (y2 - y1) * t
            dx, dy = centre[0] - ex, centre[1] - ey
            k = 4 / (dx * dx + dy * dy) ** 0.5
            p = px[int(round(ex + dx * k)), int(round(ey + dy * k))]
            if p in (SEA, WHITE, PURPLE, RIDGE):
                return False
            if p in LAND:
                seen += 1
    return seen > 0


def run(path, zones):
    px = Image.open(path).convert('RGB').load()
    hexes = {h: classify(px, *h) for h in sorted(zones)}
    walls = set()
    for a in hexes:
        for b in neighbours(*a):
            if b in hexes and a < b and hexes[a]['t'] != 'land' and hexes[b]['t'] != 'land' and land_side(px, a, b):
                walls.add((a, b))
    return hexes, walls


TAN = (255, 207, 127)


def norway(px, hexes):
    """The Norwegian coastal hexes (5.2): coast and fiord hexes with Norway's land in them, on the mainland's shore and
    its islands, from the North Cape to south of Bergen (Svalbard, Jan Mayen and the Shetlands left out)."""
    out = set()
    for (c, r), v in hexes.items():
        if v['t'] not in ('coast', 'fiord') or c < 31 or r > 28 or (c <= 36 and r >= 27):
            continue
        x, y = L.hex_centre(c, r)
        if any(px[int(x + dx), int(y + dy)] == TAN for dx in range(-50, 51, 3) for dy in range(-46, 47, 3)
               if abs(dx) * 0.5 + abs(dy) * 0.866 <= 46):
            out.add((c, r))
    return out


def dataset(path, zones, bases):
    hexes, walls = run(path, zones)
    px = Image.open(path).convert('RGB').load()
    out = {'hexes': {f'{h[0]},{h[1]}': v for h, v in hexes.items()},
           'walls': sorted(f'{a[0]},{a[1]}|{b[0]},{b[1]}' for a, b in walls), 'bases': {}}
    for n, (kind, side, name) in bases.items():
        c, r = L.printed_hex(n)
        out['bases'][f'{c},{r}'] = {'kind': kind, 'side': side, 'name': name}
    out['norway'] = sorted(f'{c},{r}' for c, r in norway(px, hexes)
                           if out['bases'].get(f'{c},{r}', {}).get('side') != 'Soviet')
    print(path, len(out['hexes']), 'hexes', len(out['walls']), 'land hexsides', len(out['bases']), 'bases',
          len(out['norway']), 'Norwegian coastal hexes')
    return out


def main(base_map, french_map):
    out = dataset(base_map, L.ZONES, BASES)
    out['french'] = dataset(french_map, L.ZONES_FRENCH, {**BASES, **BASES_FRENCH})
    json.dump(out, open(os.path.join(os.path.dirname(HERE), 'terrain.json'), 'w'), separators=(',', ':'), sort_keys=True)


if __name__ == '__main__':
    main(*sys.argv[1:3])
