#!/usr/bin/env python3
"""Generate the module: art, buildFile.xml, moduledata, help, custom code, and the .vmod.

Usage: build.py <out dir>
Reads module.json (name, version, sides...). Writes <out>/work/ (the unpacked module) and
dist/<Name>_v<version>.vmod. Custom code compiled by build.sh into <out>/modcode/ is packed in and its
components are added to the buildFile; without it the module is plain Vassal and still loads.

This file is the module. Edit it (and layout.py), rebuild, never hand-edit buildFile.xml.

2nd Fleet (Victory Games, 1986): the map with its eight sea zones and its displays, the counters of the
2nd Fleet v2.0b module, the two Strategic Air Displays, a d10 and the Sequence of Play (rule 3.0).
"""
import collections
import json
import os
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)
import art  # noqa: E402
import layout as L  # noqa: E402
import vmod as V  # noqa: E402
from seq import add_piece, calc_prop, enc, ks, layer, marker, report, trigger  # noqa: E402

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'out')
CFG = json.load(open(os.path.join(ROOT, 'module.json'), encoding='utf-8'))
NAME, VERSION, PKG = CFG['name'], CFG['version'], CFG['package']
WORK = os.path.join(OUT, 'work')
IMG = os.path.join(WORK, 'images')
shutil.rmtree(WORK, ignore_errors=True)
os.makedirs(IMG)

MAP = '2nd Fleet'
BOARD = '2nd Fleet map'
MARGIN = 'the map margin'           # the grey sheet around the sea zones and displays
KEY_FLIP = 70                       # Ctrl+F
KEY_DELETE = 68                     # Ctrl+D (Ctrl+Shift+D inside: the removal itself)
KEY_REPORT_RM = 82                  # Ctrl+Shift+R inside: the removal's report

# ------------------------------------------------------------------ art
REAL_ART = art.main(IMG, os.path.join(ROOT, 'assets'), NAME)
PDF = art.rules_pdf()
if PDF:
    shutil.copy(PDF, os.path.join(WORK, L.RULES_PDF))

# ------------------------------------------------------------------ pieces
_gpid = [0]


def gpid():
    _gpid[0] += 1
    return str(_gpid[0])


def delete(cmd, key):
    return ('delete;' + enc([cmd, ks(*key)], ';'), '')


def counter(p):
    """A counter of the 2nd Fleet v2.0b set. Every command reports in the chat; moves report through the map."""
    who = '$PlayerSide$'
    imgs = p['images']
    # Ctrl+D reports first, then removes (a report after the removal no longer knows the place)
    traits = [trigger('Remove', (KEY_DELETE, 130), [(KEY_REPORT_RM, 195), (KEY_DELETE, 195)], 'Remove'),
              report([(KEY_REPORT_RM, 195)], f'{who} removes $PieceName$ from $CurrentZone$', 'Report removal')]
    if len(imgs) == 2:
        traits.append(report([KEY_FLIP], f'{who} flips $oldPieceName$ in $CurrentZone$ (now $Face$)', 'Report flip'))
    elif len(imgs) > 2:
        traits.append(report([KEY_FLIP], f'{who} changes $oldPieceName$ in $CurrentZone$ to step $Face_Level$ '
                             f'of {len(imgs)}', 'Report step'))
    traits.append(delete('', (KEY_DELETE, 195)))
    if len(imgs) == 2:
        traits.append(layer('Face', imgs, ['', ''], flip_cmd='Flip', flip_key=KEY_FLIP))
        traits.append(calc_prop('Face', '{Face_Level==1 ? "front" : "reverse side"}'))
    elif len(imgs) > 2:
        traits.append(layer('Face', imgs, [''] * len(imgs), flip_cmd='Next step', flip_key=KEY_FLIP))
    traits.append(marker({'Type': 'Counter', 'Side': p['side'], 'Group': p['group']}))
    return add_piece(traits, p['name'], imgs[0] if len(imgs) == 1 else '', gpid())


PALETTE = collections.OrderedDict()            # tab -> group -> [(name, piece text, w, h)]
GROUPS = ['Surface', 'Submarine', 'Air', 'CAP', 'Task Forces', 'Markers']
for p in L.PIECES:
    tab = p['side'] or 'Game markers'
    PALETTE.setdefault(tab, collections.OrderedDict())
    PALETTE[tab].setdefault(p['group'], []).append((p['name'], counter(p), *p['size']))

# ------------------------------------------------------------------ zones of the main map


def hex_grid(x, snap=True):
    """The map's hex grid (flat-topped columns). Hex numbers (CCRR) are the rule book's; they stay hidden."""
    x.open(V.BP + 'board.HexGrid', color='0,0,0', cornersLegal='false', dotsVisible='false', dx=float(L.DX),
           dy=float(L.DY), edgesLegal='false', sideways='false', snapTo='true' if snap else 'false',
           visible='false', x0=L.X0, y0=L.Y0)
    x.leaf(V.BP + 'board.mapgrid.HexGridNumbering', color='0,0,0', first='H', fontSize=9, hDescend='false',
           hDrawOff=0, hLeading=1, hOff=0, hType='N', locationFormat='$gridLocation$', rotateText=0, sep='',
           stagger='false', vDescend='false', vDrawOff=0, vLeading=1, vOff=0, vType='N', visible='false')
    x.close()


def path(pts):
    return ';'.join(f'{px},{py}' for px, py in pts)


ZONES = []                    # (name, polygon); first match wins in Vassal, so the small ones come first
boxes = collections.OrderedDict()
for h, n in sorted(L.DISPLAYS.items()):
    boxes.setdefault(n, []).append(h)
for n, hexes in boxes.items():
    ZONES.append((n, L.outline(hexes)))
by_zone = collections.defaultdict(list)
for h, z in L.ZONES.items():
    by_zone[z].append(h)
for z in L.ZONE_NAMES:
    ZONES.append((z, L.outline(by_zone[z])))
ZONES.append((MARGIN, [(0, 0), (L.MAP_W, 0), (L.MAP_W, L.MAP_H), (0, L.MAP_H)]))


def main_board(x):
    x.open(V.MAPP + 'BoardPicker', addColumnText='Add column', addRowText='Add row', boardPrompt='Select board',
           slotHeight=125, slotScale=0.2, slotWidth=350, title='Choose Boards')
    x.open(V.BP + 'Board', image=L.MAP_IMAGE, name=BOARD, reversible='false', color='', width=0, height=0)
    x.open(V.BP + 'board.ZonedGrid')
    for n, pts in ZONES:
        x.leaf(V.BP + 'board.mapgrid.Zone', highlightProperty='', locationFormat='$name$', name=n, path=path(pts),
               useHighlight='false', useParentGrid='true')
    hex_grid(x)
    x.close()
    x.close()
    x.close()


def plain_board(x, name, image, size):
    """A board named as one place (the Strategic Air Displays)."""
    x.open(V.MAPP + 'BoardPicker', addColumnText='Add column', addRowText='Add row', boardPrompt='Select board',
           slotHeight=125, slotScale=0.2, slotWidth=350, title='Choose Boards')
    x.open(V.BP + 'Board', image=image, name=name, reversible='false', color='', width=0, height=0)
    x.open(V.BP + 'board.ZonedGrid')
    x.leaf(V.BP + 'board.mapgrid.Zone', highlightProperty='', locationFormat='$name$', name=name,
           path=path([(0, 0), (size[0], 0), size, (0, size[1])]), useHighlight='false', useParentGrid='false')
    x.close()
    x.close()
    x.close()


# ------------------------------------------------------------------ buildFile
custom = os.path.isdir(os.path.join(OUT, 'modcode', PKG))
x = V.XML()
x.open('VASSAL.launch.BasicModule', ModuleOther1='', ModuleOther2='', VassalVersion=CFG['vassalVersion'],
       description=CFG['description'], name=NAME, nextPieceSlotId=_gpid[0] + 1, version=VERSION)
x.leaf('VASSAL.build.module.BasicCommandEncoder')
V.documentation(x, about_image=L.ABOUT_IMAGE, title=f'About {NAME}',
                pdfs=[(L.RULES_PDF, '2nd Fleet rule book (original scan)')] if PDF else ())
V.roster(x, CFG['sides'])
V.global_options(x)
x.leaf('VASSAL.build.module.Chatter')
x.leaf('VASSAL.build.module.KeyNamer')
# rule 2.1: one 10-sided die, read 0 to 9 ("0" is 0, and even)
x.leaf(V.P + 'DiceButton', addToTotal=0, canDisable='false', disabledIcon='', hotkey='68,520', icon='icon_d10.png',
       keepCount=1, keepDice='false', keepOption='>', lockAdd='false', lockDice='false', lockPlus='false',
       lockSides='false', nDice=1, nSides=10, name='d10', plus=-1, prompt='false', propertyGate='',
       reportFormat='** d10 ($PlayerSide$): $result$ *** <$PlayerName$>', reportTotal='false', sortDice='false',
       text='', tooltip='Roll the 10-sided die, 0 to 9 (Alt+D)')
# rule 3.0: the Sequence of Play
PHASES = ['A. Political Events (AM)', 'B. Weather (AM)', 'C. Reinforcement (AM)', 'D. Submarine Mode (AM)',
          'E. Strategic Air (AM)', 'F. Invasion (AM)', 'G. CAP', 'H. Minesweeping', 'I. Replenishment',
          'J. Local Detection', 'K. Action', 'L. Local Detection Removal', 'M. CAP Landing', 'N. Fuel (Night)',
          'O. Repair (Night)', 'P. Strategic Air Mission Termination (Night)',
          'Q. Strategic Detection Removal (Night)']
x.open(V.P + 'turn.TurnTracker', buttonText='Turn', hotkey='', icon='', length=-1, lengthStyle='Maximum',
       nexthotkey='84,585', prevhotkey='84,195', reportFormat='* <$PlayerName$> Game Turn $turn$: $level2$',
       turnButtonHeight=22, turnFormat='Game Turn $level1$: $level2$', tooltip='Game Turn and phase (rule 3.0)')
x.open(V.P + 'turn.CounterTurnLevel', description='Game Turn', incr=1, loop='false', loopLimit=-1,
       property='GameTurn', start=1, turnFormat='$value$')
x.leaf(V.P + 'turn.ListTurnLevel', configFirst='false', configList='false', description='Phase',
       list=','.join(p.replace(',', '\\,') for p in PHASES), property='Phase', turnFormat='$value$')
x.close()
x.close()
x.leaf('VASSAL.build.module.PrototypesContainer')

V.open_map(x, MAP)
main_board(x)
V.map_furniture(x, detail_filter='{Type=="Counter"}')
x.close('VASSAL.build.module.Map')

for side, (title, image, size) in L.SAD.items():
    V.open_map(x, title, button=f'{side} Strategic Air', launch='true')
    plain_board(x, title, image, size)
    V.map_furniture(x, zoom_start=3, detail_filter='{Type=="Counter"}')
    x.close('VASSAL.build.module.Map')

x.open(V.P + 'PieceWindow', hidden='false', hotkey='67,520', icon='', name='Counters', scale=1.0, text='Counters',
       tooltip='The counters and markers (Alt+C)')
x.open('VASSAL.build.widget.TabWidget', entryName='Counters')
for tab, groups in PALETTE.items():
    x.open('VASSAL.build.widget.TabWidget', entryName=tab)
    for g in GROUPS:
        if g not in groups:
            continue
        x.open('VASSAL.build.widget.PanelWidget', entryName=g, fixed='false', nColumns=10, vertical='false',
               scale=1.0)
        for entry, pdef, w, h in groups[g]:
            x.leaf('VASSAL.build.widget.PieceSlot', pdef, entryName=entry, gpid=0, height=h, width=w)
        x.close()
    x.close()
x.close()
x.close()

V.notes(x, icon='icon_notes.png')
if custom:
    x.leaf(f'{PKG}.Welcome')         # custom component: see java/src/<package>/Welcome.java
x.close('VASSAL.launch.BasicModule')

with open(os.path.join(WORK, 'buildFile.xml'), 'w', encoding='utf-8') as f:
    f.write(x.text())
with open(os.path.join(WORK, 'moduledata'), 'w', encoding='utf-8') as f:
    f.write(V.moduledata(NAME, VERSION, CFG['description'], CFG['vassalVersion']))

# ------------------------------------------------------------------ help, licence, custom code
shutil.copytree(os.path.join(ROOT, 'help'), os.path.join(WORK, 'help'))
idx = os.path.join(WORK, 'help', 'index.html')
html = open(idx, encoding='utf-8').read().replace('@NAME@', NAME).replace('@VERSION@', VERSION)
open(idx, 'w', encoding='utf-8').write(html)
for f in ('LICENSE.txt', 'CREDITS.txt', 'CHANGELOG.txt'):
    p = os.path.join(ROOT, 'module', f)
    if os.path.exists(p):
        shutil.copy(p, os.path.join(WORK, f))
if custom:
    shutil.copytree(os.path.join(OUT, 'modcode', PKG), os.path.join(WORK, PKG))

vmod_name = f"{NAME.replace(' ', '')}_v{VERSION}.vmod"
dist = os.path.join(ROOT, 'dist', vmod_name)
V.pack(WORK, dist)
with open(os.path.join(OUT, 'vmod.txt'), 'w') as f:   # for build.sh and the tests
    f.write(dist)
print(f'wrote {dist}: {len(L.PIECES)} counters, {len(ZONES)} named places, '
      f'art {"real" if REAL_ART else "placeholder"}, rule book {"in" if PDF else "not in"} Help, '
      f'custom code {"in" if custom else "none"}')
