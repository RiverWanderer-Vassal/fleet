"""Sizes, positions and names shared by art.py (drawing) and build.py (the module): 2nd Fleet.

The map is the 2nd Fleet map sheet as redrawn for the 2nd Fleet v2.0b module (map.gif, 5120 x 5940 px). Its
hexes are flat-topped columns; the printed hex numbers are CCRR (rule 5.0's examples: Jan Mayen 2119,
Longyearbyen 2106), and column C, row R has its centre at (X0 + C * DX, Y0 + R * DY + DY / 2 if C is odd).
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))

MAP_IMAGE = 'map.gif'
MAP_W, MAP_H = 5120, 5940
DX, DY = 96, 109          # hex grid: column spacing, row spacing (px)
X0, Y0 = 64, 0            # centre of hex 0000
SIDE = DX * 2 / 3         # hex side length (flat-topped)

ABOUT_IMAGE = 'about.png'
RULES_PDF = '2nd_Fleet_Rules.PDF'          # the rule book scan (ART_DIR only: publisher material)

# the Strategic Air Displays (one per side; the same image as in the 2nd Fleet v2.0b module)
SAD = {'NATO': ('NATO Strategic Air Display', 'SA-NATO.gif', (1040, 1760)),
       'Soviet': ('Soviet Strategic Air Display', 'SA-SOV.gif', (1040, 1760))}

# "Bringing in the French" (The General, Vol. 25 No. 1): the map with the Biscay Zone added, and the Strategic Air
# Displays with a Biscay box. The map is map.gif with the expansion map's new and Biscay hexes pasted in
# (src/mapdata/french.py; a lossless PNG); the displays are the 2nd Fleet Upgrade + Expansion v1.6 module's.
FRENCH = 'with the Biscay Zone'          # board names: '<base board name> with the Biscay Zone'
MAP_IMAGE_FRENCH = 'map-french.png'
SAD_FRENCH = {'NATO': 'SA-NATO-Biscay.gif', 'Soviet': 'SA-SOV-Biscay.gif'}

# The Strategic Air Displays' zone blocks (7.1, 7.5): the top left corner of each block's black frame (its title
# row is 59 high, then three rows of three 80-pixel boxes), measured on each picture. Boxes, by row: Recon, Int,
# 3 Zones; Tac Co-ord, Mine, 2 Zones; Occupy, 1 Zone, and the "Return to Base" label (not a box).
_SV, _BA, _GS, _NS, _IC, _BI, _LS, _NA, _BZ = (
    'Svalbard Zone', 'Barents Sea Zone', 'Greenland Sea Zone', 'Norwegian Sea Zone', 'Iceland Zone',
    'British Isles Zone', 'Labrador Sea Zone', 'North Atlantic Zone', 'Biscay Zone')
SAD_BLOCKS = {
    'SA-NATO.gif': {_SV: (240, 81), _BA: (640, 81), _GS: (239, 480), _NS: (639, 481), _IC: (239, 882),
                    _BI: (641, 881), _LS: (241, 1280), _NA: (642, 1281)},
    'SA-SOV.gif': {_SV: (242, 81), _BA: (641, 81), _GS: (242, 479), _NS: (642, 477), _IC: (242, 880),
                   _BI: (640, 879), _LS: (240, 1277), _NA: (642, 1280)},
    'SA-NATO-Biscay.gif': {_SV: (48, 80), _BA: (448, 80), _GS: (47, 479), _NS: (447, 480), _IC: (47, 881),
                           _BI: (449, 880), _LS: (49, 1279), _NA: (450, 1280), _BZ: (763, 1281)},
    'SA-SOV-Biscay.gif': {_SV: (57, 90), _BA: (456, 90), _GS: (57, 488), _NS: (457, 486), _IC: (57, 889),
                          _BI: (455, 888), _LS: (55, 1286), _NA: (457, 1289), _BZ: (769, 1289)},
}
SAD_BOXES = [('Reconnaissance', 0, 0), ('Interception', 1, 0), ('Return to Base, 3 Zones', 2, 0),
             ('Tactical Coordination', 0, 1), ('Mining', 1, 1), ('Return to Base, 2 Zones', 2, 1),
             ('Return to Base, Occupy', 0, 2), ('Return to Base, 1 Zone', 1, 2)]


def sad_boxes(image):
    """(zone, box name, (x, y, w, h)) for every box of a Strategic Air Display picture."""
    out = []
    for zone, (x0, y0) in SAD_BLOCKS[image].items():
        for box, c, r in SAD_BOXES:
            out.append((zone, box, (x0 + 80 * c, y0 + 59 + 80 * r, 80, 80)))
    return out


# The zones next to each other: each block's "1 Zone" initials on the Strategic Air Display (the lines between the
# blocks leave out Iceland to North Atlantic); its "2 Zones" and "3 Zones" initials agree. The Biscay Zone joins the British Isles and North Atlantic.
ZONE_LINKS = [(_SV, _BA), (_SV, _GS), (_BA, _GS), (_BA, _NS), (_GS, _NS), (_GS, _IC), (_NS, _IC), (_NS, _BI),
              (_IC, _BI), (_IC, _LS), (_IC, _NA), (_BI, _NA), (_LS, _NA)]
ZONE_LINKS_FRENCH = ZONE_LINKS + [(_BZ, _BI), (_BZ, _NA)]

COUNTER = 75              # ship, air and submarine counters; markers are 50
SIDES = ['NATO', 'Soviet']
SIDE_COLOURS = {'NATO': (0, 128, 0), 'Soviet': (220, 30, 30), '': (90, 90, 90)}

# toolbar icons, drawn by art.py: every toolbar button has an icon beside its text (Mark, 2026-12-04: text-only
# buttons had their first letter cut off on the Mac)
ICONS = {'icon_d10.png': 'd10', 'icon_notes.png': 'notes', 'icon_overview.png': 'overview', 'icon_range.png': 'range',
         'icon_hide.png': 'hide', 'icon_show.png': 'show', 'icon_camera.png': 'camera', 'icon_inventory.png': 'inventory',
         'icon_counters.png': 'counters', 'icon_turn.png': 'turn', 'icon_air.png': 'air'}

# hex -> sea zone (the eight zones of the map and the Strategic Air Display), and hex -> display box
ZONES = {tuple(map(int, k.split(','))): v for k, v in json.load(open(os.path.join(HERE, 'zones.json'))).items()}
DISPLAYS = {tuple(map(int, k.split(','))): v
            for k, v in json.load(open(os.path.join(HERE, 'displays.json'))).items()}
ZONES_FRENCH = {tuple(map(int, k.split(','))): v
                for k, v in json.load(open(os.path.join(HERE, 'zones_french.json'))).items()}
ZONE_NAMES = ['Svalbard Zone', 'Barents Sea Zone', 'Greenland Sea Zone', 'Norwegian Sea Zone', 'Iceland Zone',
              'British Isles Zone', 'Labrador Sea Zone', 'North Atlantic Zone']
ZONE_NAMES_FRENCH = ZONE_NAMES + ['Biscay Zone']

# the counters: name, side, palette group, images (front first; a second image is the reverse side)
PIECES = json.load(open(os.path.join(HERE, 'pieces.json')))


def hex_centre(col, row):
    return X0 + col * DX, Y0 + row * DY + (DY / 2 if col % 2 else 0)


def hex_number(col, row):
    """The printed hex number (for Mark and the code only, never in player text). The map prints even columns half a
    hex lower than odd ones, so an even column's printed row is one less than its row here: Kilpyavr (38, 7) is 3806,
    Reykjavik (18, 31) is 1830, Rosyth (38, 35) is 3834; odd columns match (Jan Mayen (21, 19) is 2119)."""
    return f'{col:02d}{row - (0 if col % 2 else 1):02d}'


def printed_hex(number):
    """The (col, row) of a printed hex number CCRR (the inverse of hex_number)."""
    col, r = divmod(int(number), 100)
    return col, r + (0 if col % 2 else 1)


def hex_corners(col, row):
    """The six corners, anticlockwise on screen from the east one, in half pixels (exact integers)."""
    x, y = hex_centre(col, row)
    s, h = SIDE, DY / 2
    pts = [(x + s, y), (x + s / 2, y - h), (x - s / 2, y - h), (x - s, y), (x - s / 2, y + h), (x + s / 2, y + h)]
    return [(round(px * 2), round(py * 2)) for px, py in pts]


def outline(hexes):
    """The outline of a set of hexes as one polygon [(x, y)] in pixels; raises if they are not one piece
    without holes."""
    edges = {}
    for c in hexes:
        p = hex_corners(*c)
        for i in range(6):
            a, b = p[i], p[(i + 1) % 6]
            if (b, a) in edges:
                del edges[(b, a)]
            else:
                edges[(a, b)] = True
    nxt = {}
    for a, b in edges:
        if a in nxt:
            raise ValueError(f'outline touches itself at {a}')
        nxt[a] = b
    rings = []
    while nxt:
        start = next(iter(nxt))
        ring, p = [], start
        while True:
            ring.append(p)
            p = nxt.pop(p)
            if p == start:
                break
        rings.append(ring)
    if len(rings) != 1:
        raise ValueError(f'{len(rings)} outlines')
    pts = rings[0]
    # drop the corners on a straight line
    out = []
    for i, p in enumerate(pts):
        a, b = pts[i - 1], pts[(i + 1) % len(pts)]
        if (p[0] - a[0]) * (b[1] - p[1]) != (p[1] - a[1]) * (b[0] - p[0]):
            out.append(p)
    return [(round(x / 2), round(y / 2)) for x, y in out]

