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
import re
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
REAL_ART = art.main(IMG, os.path.join(ROOT, 'assets'), NAME, VERSION)
# The rule book scan goes in only with RULE_BOOK=1: Mark's own development copies (core-rules "About, Start Screen and
# Privacy": no publisher rule book inside a .vmod anyone else gets; Hasbro publishes no copy to link to instead).
PDF = art.rules_pdf() if os.environ.get('RULE_BOOK') == '1' else None
if PDF:
    shutil.copy(PDF, os.path.join(WORK, L.RULES_PDF))

# ------------------------------------------------------------------ pieces
_gpid = [0]


def gpid():
    _gpid[0] += 1
    return str(_gpid[0])


def delete(cmd, key):
    return ('delete;' + enc([cmd, ks(*key)], ';'), '')


# the Logistics Rosters (20.1): the units with roster boxes (src/logistics.json, from src/logistics.py)
LOGISTICS = json.load(open(os.path.join(HERE, 'logistics.json'), encoding='utf-8'))['units']
SUPPLY_IMAGES = ['OOA.GIF.gif', 'OOF.GIF.gif', 'OOFA.GIF.gif']   # the Out of Ammo / Fuel marker's faces (20.7)


def upside_down(img):
    """The counter turned 180 degrees (a replenishing unit, 20.6): a lossless copy of the picture, as PNG."""
    from PIL import Image
    out = 'rot-' + re.sub(r'\.(gif|png|jpg)$', '', img, flags=re.I) + '.png'
    src = os.path.join(IMG, img)
    if os.path.exists(src) and not os.path.exists(os.path.join(IMG, out)):
        im = Image.open(src)
        im = im.convert('RGBA') if im.mode not in ('RGB', 'RGBA') else im
        im.transpose(Image.Transpose.ROTATE_180).save(os.path.join(IMG, out))
    return out


def follow_layer(name, images, prop, xoff=0, yoff=0, scale=1.0):
    """A Layer whose level follows a property (1 = the first image; '' draws nothing), drawn over the counter."""
    t = ['', 130, '', '', 130, '', '', 130, '', '', '', '1', 'false', xoff, yoff,
         enc(images, ','), enc([''] * len(images), ','), 'false', name, '', '', 'true', prop, 1, 1, 'true', '', '', '',
         name, scale, '', 'true']
    return ('emb2;' + enc(t, ';'), '1')


def logistics_traits(p):
    """A roster unit shows its Out of Ammo / Out of Fuel marker (20.7) and lies upside down while it replenishes
    (20.6), both from the module's global properties OOS and Upside (fleet.Logi)."""
    imgs = p['images']
    rot = [upside_down(i) for i in imgs]
    face = '(Face_Level==2 ? 3 : 2)' if len(imgs) == 2 else '2'
    return [follow_layer('Supply', [''] + SUPPLY_IMAGES, 'SupplyLevel', 22, -22, 0.5),
            calc_prop('SupplyLevel', '{OOS.indexOf("|"+BasicName+"=1|")>=0 ? 2 : OOS.indexOf("|"+BasicName+"=2|")>=0 '
                                     '? 3 : OOS.indexOf("|"+BasicName+"=3|")>=0 ? 4 : 1}'),
            follow_layer('Replenishing', [''] + rot, 'UpsideLevel'),
            calc_prop('UpsideLevel', '{Upside.indexOf("|"+BasicName+"|")>=0 ? ' + face + ' : 1}')]


def counter(p):
    """A counter of the 2nd Fleet v2.0b set. Every command reports in the chat; moves report through the map."""
    who = '$PlayerSide$'
    imgs = p['images']
    # Ctrl+D reports first, then removes (a report after the removal no longer knows the place)
    traits = [trigger('Remove', (KEY_DELETE, 130), [(KEY_REPORT_RM, 195), (KEY_DELETE, 195)], 'Remove'),
              report([(KEY_REPORT_RM, 195)], f'{who} removes $PieceName$ from $CurrentZone$', 'Report removal')]
    if p['name'] in LOGISTICS:
        traits += logistics_traits(p)
    # Detection markers are the module's (fleet.Detect): it turns them and logs why, so no Flip menu or report
    managed = p['name'] == 'Detect'
    if len(imgs) == 2 and not managed:
        traits.append(report([KEY_FLIP], f'{who} flips $oldPieceName$ in $CurrentZone$ (now $Face$)', 'Report flip'))
    elif len(imgs) > 2:
        traits.append(report([KEY_FLIP], f'{who} changes $oldPieceName$ in $CurrentZone$ to step $Face_Level$ '
                             f'of {len(imgs)}', 'Report step'))
    traits.append(delete('', (KEY_DELETE, 195)))
    if len(imgs) == 2:
        traits.append(layer('Face', imgs, ['', ''], flip_cmd='' if managed else 'Flip', flip_key=KEY_FLIP))
        traits.append(calc_prop('Face', '{Face_Level==1 ? "front" : "reverse side"}'))
    elif len(imgs) > 2:
        traits.append(layer('Face', imgs, [''] * len(imgs), flip_cmd='Next step', flip_key=KEY_FLIP))
    traits.append(marker({'Type': 'Counter', 'Side': p['side'], 'Group': p['group']}))
    return add_piece(traits, p['name'], imgs[0] if len(imgs) == 1 else '', gpid())


# The Counters window (Mark, 2026-12-05: "the counter pages are a mess - make them much easier to read and navigate"):
# tabs by side, then by kind of unit, then (where there are many) by nation and by type; each page a grid of
# counters in type and name order. PALETTE: side tab -> kind tab -> [piece dicts]
NATIONS = [('', 'United States'), ('UK', 'United Kingdom'), ('UL', 'United Kingdom'), ('NO', 'Norway'),
           ('CA', 'Canada'), ('NE', 'Netherlands'), ('WG', 'West Germany')]
TYPE_PAGES = {
    'Surface': [('Carriers, cruisers', ('CV', 'BB', 'CG', 'CL')), ('Destroyers', ('DD',)),
                ('Frigates, patrol', ('FF', 'PC')), ('Amphibious', ('AA',)), ('Support', ('TK', 'AM', 'AN', 'ST', 'CS')),
                ('Cargo', ('CR',))],
    'Submarine': [('Ballistic missile (SB)', ('SB',)), ('Nuclear (SN)', ('SN',)), ('Diesel (SS)', ('SS',))],
    'Air': [('Interceptors', ('INT',)), ('Attack', ('ATK',)), ('Reconnaissance', ('RCN',)),
            ('Electronic warfare', ('EW',)), ('Early warning', ('AEW',))]}
KINDS = {'Surface': 'Surface ships', 'Submarine': 'Submarines', 'Air': 'Air units', 'CAP': 'Combat Air Patrol',
         'Task Forces': 'Task Forces', 'Markers': 'Markers'}
TYPE_ORDER = [t for pages in TYPE_PAGES.values() for _, ts in pages for t in ts]
PAGE_SIZE = 16          # more counters than this: split into pages by type
COLUMNS = 5             # counters per row (75 px each)


def unit_type(name):
    return next((w for w in name.split() if w in TYPE_ORDER), '')


def nation(p):
    if p['side'] == 'Soviet':
        return 'Soviet Union'
    first = p['name'].split()[0]
    return next((n for code, n in NATIONS if code and code == first), 'United States')


def ordered(ps):
    """Type order (carriers first), then name (the last word)."""
    return sorted(ps, key=lambda p: (TYPE_ORDER.index(unit_type(p['name'])) if unit_type(p['name']) in TYPE_ORDER
                                     else 99, p['name'].split()[-1]))


PALETTE = collections.OrderedDict((t, collections.OrderedDict())
                                  for t in ('NATO', 'Soviet', 'Game markers', 'Bringing in the French'))
for p in L.PIECES:
    tab = 'Bringing in the French' if p.get('expansion') else (p['side'] or 'Game markers')
    kind = f"{p['side']} {KINDS[p['group']].lower()}" if p.get('expansion') else KINDS[p['group']]
    PALETTE[tab].setdefault(kind, []).append(p)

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


def zones(zone_of, names):
    """The board's named places as (name, polygon); first match wins in Vassal, so the small ones come first:
    the display boxes, then the sea zones, then the margin."""
    out = []
    boxes = collections.OrderedDict()
    for h, n in sorted(L.DISPLAYS.items()):
        boxes.setdefault(n, []).append(h)
    for n, hexes in boxes.items():
        out.append((n, L.outline(hexes)))
    by_zone = collections.defaultdict(list)
    for h, z in zone_of.items():
        by_zone[z].append(h)
    for z in names:
        out.append((z, L.outline(by_zone[z])))
    out.append((MARGIN, [(0, 0), (L.MAP_W, 0), (L.MAP_W, L.MAP_H), (0, L.MAP_H)]))
    return out


ZONES = zones(L.ZONES, L.ZONE_NAMES)
ZONES_FRENCH = zones(L.ZONES_FRENCH, L.ZONE_NAMES_FRENCH)


def picker(x, main):
    """Each map offers its base board and its "Bringing in the French" board. With the custom code one question
    at the start of a game picks for all three maps (fleet.GamePicker); plain Vassal asks for each map."""
    cls = f'{PKG}.GamePicker' if custom else V.MAPP + 'BoardPicker'
    x.open(cls, addColumnText='Add column', addRowText='Add row', boardPrompt='Select board',
           slotHeight=125, slotScale=0.1 if main else 0.2, slotWidth=350,
           title='Choose the game' if main else 'Choose the Strategic Air Display')


def main_board(x):
    picker(x, True)
    for name, image, zs in ((BOARD, L.MAP_IMAGE, ZONES), (f'{BOARD} {L.FRENCH}', L.MAP_IMAGE_FRENCH, ZONES_FRENCH)):
        x.open(V.BP + 'Board', image=image, name=name, reversible='false', color='', width=0, height=0)
        x.open(V.BP + 'board.ZonedGrid')
        for n, pts in zs:
            x.leaf(V.BP + 'board.mapgrid.Zone', highlightProperty='', locationFormat='$name$', name=n,
                   path=path(pts), useHighlight='false', useParentGrid='true')
        hex_grid(x)
        x.close()
        x.close()
    x.close()


def plain_board(x, name, images, size):
    """A Strategic Air Display: a board named as one place, base and French."""
    picker(x, False)
    for bname, image in ((name, images[0]), (f'{name} {L.FRENCH}', images[1])):
        x.open(V.BP + 'Board', image=image, name=bname, reversible='false', color='', width=0, height=0)
        x.open(V.BP + 'board.ZonedGrid')
        # each box of the display a place of its own, "<zone>: <box>" (7.1, 7.5); the rest the display itself
        for zone, box, (bx, by, bw, bh) in L.sad_boxes(image):
            x.leaf(V.BP + 'board.mapgrid.Zone', highlightProperty='', locationFormat='$name$', name=f'{zone}: {box}',
                   path=path([(bx, by), (bx + bw, by), (bx + bw, by + bh), (bx, by + bh)]), useHighlight='false',
                   useParentGrid='false')
        x.leaf(V.BP + 'board.mapgrid.Zone', highlightProperty='', locationFormat='$name$', name=name,
               path=path([(0, 0), (size[0], 0), size, (0, size[1])]), useHighlight='false', useParentGrid='false')
        x.close()
        x.close()
    x.close()



def furniture(x, zoom_start=4, hexes=True, main=False, checked=False):
    """The map's standard parts and toolbar buttons (Mark, 2026-12-04: the standard buttons where they apply,
    no zoom buttons). Zoom stays on the keys (Ctrl+= and Ctrl+-) and the mouse wheel: a Zoomer whose buttons have
    no text and no icon, which Vassal hides."""
    x.leaf(V.MAPP + 'StackMetrics', bottom=40, color='', disabled='false', downDistance=-6, exSepX=10, exSepY=16,
           unexSepX=6, unexSepY=8, top=38)
    own = custom and main   # the main map's own classes: FleetMap draws the three views (fleet.LastMoved, fleet.ZoomKeys)
    for cls in ('ForwardToKeyBuffer', 'Scroller', 'ForwardToChatter', 'MenuDisplayer', 'MapCenterer',
                'StackExpander', 'PieceMover', 'KeyBufferer', 'SelectionHighlighters'):
        # the main map's mover checks each move by the rules (fleet.RulesMover, rule 5.0), and so do the Strategic Air
    # Displays' (7.1, 7.5)
        x.leaf(f'{PKG}.RulesMover' if custom and (main or checked) and cls == 'PieceMover' else V.MAPP + cls)
    x.leaf(f'{PKG}.LastMoved' if own else V.MAPP + 'HighlightLastMoved', color='255,200,0', enabled='true', thickness=3)
    x.leaf(f'{PKG}.ZoomKeys' if own else V.MAPP + 'Zoomer', inButtonText='', inIconName='', inTooltip='Zoom in', outButtonText='', outIconName='',
           outTooltip='Zoom out', pickButtonText='', pickIconName='', pickTooltip='Select Zoom', zoomInKey='61,130',
           zoomLevels='0.2,0.25,0.35,0.5,0.7,1.0,1.4', zoomOutKey='45,130', zoomPickKey='61,195',
           zoomStart=zoom_start)
    x.leaf(V.MAPP + 'CounterDetailViewer', borderWidth=0, centerAll='false', centerText='false',
           combineCounterSummary='false', counterReportFormat='', delay=500, description='Mouse-over zoom',
           display='from top-most layer only', emptyHexReportForma='', enableHTML='true', extraTextPadding=0,
           fgColor='0,0,0', fontSize=11, graphicsZoom=1.0, hotkey='', layerList='', minDisplayPieces=1,
           propertyFilter='{Type=="Counter"}', showDeck='false', showMoveSelected='false', showNoStack='false',
           showNonMovable='false', showOverlap='false', showgraph='true', showtext='false', showtextsingle='false',
           stretchWidthSummary='false', summaryReportFormat='', unrotatePieces='false', version=4,
           verticalOffset=0, verticalTopText=5, zoomlevel=1.5)
    if hexes:
        x.leaf(V.MAPP + 'GlobalMap', buttonText='Overview', color='255,0,0', hotkey='79,520', icon='icon_overview.png',
               scale=0.06, tooltip='Show or hide the overview of the whole map (Alt+O)')
        # ranges count hexes (rule 5.0); the report names zones and boxes, never hex numbers
        x.leaf(V.MAPP + 'LOS_Thread', drawRange='true', **{'global': 'Always'}, hideCounters='false', hideOpacity=0,
               hotkey='82,520', iconName='icon_range.png', label='Range', persistence='Ctrl-Click & Drag', persistentIconName='',
               rangeBg='0,0,0', rangeFg='255,255,255',
               report='* $PlayerSide$ measures $Range$ hexes from $FromLocation$ to $ToLocation$',
               round='Nearest whole number', scale=0, snapEnd='true', snapStart='true', threadColor='255,0,0',
               threadName='Range', tooltip='Measure a range in hexes: drag from one hex to another (Alt+R)')
    x.leaf(V.MAPP + 'HidePiecesButton', buttonText='Hide counters', hiddenIcon='icon_show.png', hotkey='72,520', icon='icon_hide.png',
           showingIcon='icon_hide.png', tooltip='Hide or show the counters on this map to see the map beneath (Alt+H)')
    x.leaf(V.MAPP + 'ImageSaver', buttonText='Save image', canHide='false', hotkey='', icon='icon_camera.png',
           tooltip='Save this map as an image')
    x.leaf(V.MAPP + 'Flare', circleColor='255,0,0', circleScale='true', circleSize=100, flareKey='keyAlt',
           flareName='Point', flarePulses=6, flarePulsesPerSec=3, noFlareAnimation='false',
           reportFormat='* $PlayerSide$ points at $FlareLocation$')

# ------------------------------------------------------------------ buildFile
custom = os.path.isdir(os.path.join(OUT, 'modcode', PKG))
x = V.XML()
x.open('VASSAL.launch.BasicModule', ModuleOther1='', ModuleOther2='', VassalVersion=CFG['vassalVersion'],
       description=CFG['description'], name=NAME, nextPieceSlotId=_gpid[0] + 1, version=VERSION)
x.leaf('VASSAL.build.module.BasicCommandEncoder')
V.documentation(x, about_image=L.ABOUT_IMAGE, title=f'About {NAME}',
                pdfs=[(L.RULES_PDF, '2nd Fleet rule book (original scan)')] if PDF else ())
# first custom component, after the About Screen (the Vassal fix hides its Help item): its addTo starts the fix,
# which may restart the Player for the Mac Dock name (core-rules, "Vassal fixes")
if custom:
    x.leaf(f'{PKG}.Welcome')         # custom component: see java/src/<package>/Welcome.java
V.roster(x, CFG['sides'])
# HTML in the chat: a refused action shows "Not allowed" in bold red (Mark, 2026-12-05); so no "<name>" in reports
V.global_options(x, chatterHTMLSupport='Always')
x.leaf('VASSAL.build.module.Chatter')
x.leaf('VASSAL.build.module.KeyNamer')
# rule 2.1: one 10-sided die, read 0 to 9 ("0" is 0, and even)
x.open(V.P + 'DiceButton', addToTotal=0, canDisable='false', disabledIcon='', hotkey='68,520', icon='icon_d10.png',
       keepCount=1, keepDice='false', keepOption='>', lockAdd='false', lockDice='false', lockPlus='false',
       lockSides='false', nDice=1, nSides=10, name='d10', plus=-1, prompt='false', propertyGate='',
       reportFormat='** d10 ($PlayerSide$): $result$ *** ($PlayerName$)', reportTotal='false', sortDice='false',
       text='d10', tooltip='Roll the 10-sided die, 0 to 9 (Alt+D)')
x.close()  # open/close: XML.leaf would take "text" as the element's content, leaving the button Vassal's "2d6"
# rule 3.0: the Sequence of Play
PHASES = ['A. Political Events (AM)', 'B. Weather (AM)', 'C. Reinforcement (AM)', 'D. Submarine Mode (AM)',
          'E. Strategic Air (AM)', 'F. Invasion (AM)', 'G. CAP', 'H. Minesweeping', 'I. Replenishment',
          'J. Local Detection', 'K. Action', 'L. Local Detection Removal', 'M. CAP Landing', 'N. Fuel (Night)',
          'O. Repair (Night)', 'P. Strategic Air Mission Termination (Night)',
          'Q. Strategic Detection Removal (Night)']
if custom:
    # the Sequence of Play is the module's own (fleet.Play): the state in global properties, for every computer,
    # the saved game and a bot; the map's card shows it (fleet.PlayPanel)
    V.global_properties(x, [('Play', '', 'The Sequence of Play state (fleet.Play)'), ('GameTurn', '1', 'Game Turn'),
                            ('Phase', '', 'Phase of the Sequence of Play'), ('Level', 'Advanced', 'Game level'),
                            ('Turns', '0', 'Game length in Game Turns (0: none set)'),
                            ('Moves', '', 'The units activated in this Action Segment (fleet.Moves)'),
                            ('Strat', '', 'Air units on strategic missions and where they came from (fleet.Strat)'),
                            ('Detected', '', 'Each ship and submarine detected, Local or Strategic (fleet.Detect)'),
                            ('SubTry', '', 'A submarine detection roll waiting for its result (fleet.Detect)'),
                            ('Air', '', 'Air-to-Air Combat fought this Game Turn and losses to take (fleet.Combat)'),
                            ('Attack', '', 'An attack under way in the Action Phase (fleet.Attack)'),
                            ('Attacks', '', 'The attacks made by the current activation (fleet.Attack, 4.3)'),
                            ('AswHit', '', 'Submarines attacked by ASW Combat in this segment (fleet.Attack, 10.6)'),
                            ('Flight', '', 'The flying air units of the current activation (fleet.Flight, 5.4, 10.2)'),
                            ('Cap', '', 'Air units on CAP: box and where they flew from (fleet.Cap, 8.1)'),
                            ('CapWait', '', 'CAP missions deciding whether to attack a flight (fleet.Cap, 8.2)'),
                            ('StepNo', '0', 'The number of the last step, for Undo and Redo (fleet.Steps)'),
                            ('CapLoss', '', 'Steps of damage from CAP combat to share out (fleet.Cap, 10.7)'),
                            ('NorStrike', '', 'Non-Norwegian air attacks from Norwegian airfields this Action Phase (10.2)'),
                            ('Logistics', '', 'The optional Logistics rules (20.0) are used: on, or empty (fleet.Logi)'),
                            ('Logi', '', 'The roster boxes checked off, by unit (fleet.Logi, 20.1)'),
                            ('Repl', '', 'This Replenishment Phase: the units replenishing and the points used (fleet.Logi, 20.6)'),
                            ('OOS', '', 'Units out of ammunition (1), fuel (2) or both (3), for their markers (20.7)'),
                            ('Upside', '', 'Units replenishing, turned upside down until the end of the Action Phase (20.6)'),
                            ('Deploy', '', 'The Advanced Game set-up under way (28.3; fleet.Deploy)'),
                            ('Scenario', '', 'The scenario being played, or Advanced Game (Discord status)'),
                            ('Sosus', '', 'Soviet submarines that may keep a Strategic marker (SOSUS, 19.2)')])
else:
    x.open(V.P + 'turn.TurnTracker', buttonText='Turn', hotkey='', icon='icon_turn.png', length=-1, lengthStyle='Maximum',
           nexthotkey='84,585', prevhotkey='84,195', reportFormat='* $PlayerName$: Game Turn $turn$: $level2$',
           turnButtonHeight=22, turnFormat='Game Turn $level1$: $level2$', tooltip='Game Turn and phase (rule 3.0)')
    x.open(V.P + 'turn.CounterTurnLevel', description='Game Turn', incr=1, loop='false', loopLimit=-1,
           property='GameTurn', start=1, turnFormat='$value$')
    x.leaf(V.P + 'turn.ListTurnLevel', configFirst='false', configList='false', description='Phase',
           list=','.join(p.replace(',', '\\,') for p in PHASES), property='Phase', turnFormat='$value$')
    x.close()
    x.close()
x.leaf('VASSAL.build.module.PrototypesContainer')

V.open_map(x, MAP)
if custom:
    # the main map draws the Flat and the two Standing views and has its own buttons (fleet.FleetMap, a Vassal Map)
    x.lines[-1] = x.lines[-1].replace('<VASSAL.build.module.Map ', f'<{PKG}.FleetMap ', 1)
    x.stack[-1] = f'{PKG}.FleetMap'
main_board(x)
furniture(x, main=True)
x.close(f'{PKG}.FleetMap' if custom else 'VASSAL.build.module.Map')

for side, (title, image, size) in L.SAD.items():
    V.open_map(x, title, button=f'{side} Strategic Air', icon='icon_air.png', launch='true')
    plain_board(x, title, (image, L.SAD_FRENCH[side]), size)
    furniture(x, zoom_start=4, hexes=False, checked=True)
    x.close('VASSAL.build.module.Map')

x.open(V.P + 'PieceWindow', hidden='false', hotkey='67,520', icon='icon_counters.png', name='Counters', scale=1.0, text='Counters',
       tooltip='The counters and markers (Alt+C)')
x.open('VASSAL.build.widget.TabWidget', entryName='Counters')


def page_of(name, ps):
    """A grid of counters (fixed cells, COLUMNS to a row), in type and name order."""
    x.open('VASSAL.build.widget.PanelWidget', entryName=name, fixed='true', nColumns=COLUMNS, vert='false', scale=1.0)
    for p in ordered(ps):
        x.leaf('VASSAL.build.widget.PieceSlot', counter(p), entryName=p['name'], gpid=x.slot_gpid(), height=p['size'][1],
               width=p['size'][0])
    x.close()


def by_type(name, ps):
    """Pages by type when there are many counters, else one page."""
    pages = TYPE_PAGES.get(ps[0]['group'])
    split = [(lab, [p for p in ps if unit_type(p['name']) in ts]) for lab, ts in pages] if pages else []
    split = [(lab, q) for lab, q in split if q]
    if len(ps) <= PAGE_SIZE or len(split) < 2:
        page_of(name, ps)
        return
    x.open('VASSAL.build.widget.TabWidget', entryName=name)
    for lab, q in split:
        page_of(lab, q)
    x.close()


kind_order = list(KINDS.values())
for tab, kinds in PALETTE.items():
    x.open('VASSAL.build.widget.TabWidget', entryName=tab)
    for kind, ps in sorted(kinds.items(), key=lambda kv: (kv[0].startswith('Soviet'), next(
            (i for i, k in enumerate(kind_order) if kv[0].lower().endswith(k.lower())), 9))):
        nations = list(dict.fromkeys(nation(p) for p in ordered(ps)))
        if ps[0]['group'] in ('Surface', 'Submarine') and len(nations) > 1 and not ps[0].get('expansion'):
            x.open('VASSAL.build.widget.TabWidget', entryName=kind)
            for n in dict.fromkeys(n for _, n in NATIONS if n in nations):
                by_type(n, [p for p in ps if nation(p) == n])
            x.close()
        else:
            by_type(kind, ps)
    x.close()
x.close()
x.close()

x.open(V.P + 'Inventory', centerOnPiece='true', cutRoot=0, cutLeaves=0, drawPieces='true', foldersOnly='false',
       forwardKeystroke='true', groupBy='Side,CurrentMap,LocationName', hotkey='73,520', icon='icon_inventory.png',
       include='{Type=="Counter"}', launchFunction='functionHide', leafFormat='$PieceName$', name='Inventory',
       nonLeafFormat='$PropertyValue$', pieceZoom=0.33, pieceZoom2=0.5, pieceZoom3=0.6, showMenu='true', sides='',
       sortFormat='$PieceName$', sortPieces='true', sorting='alpha', text='Inventory', zoomOn='false',
       tooltip='Where every counter is, by side, map and place; double-click one to centre on it (Alt+I)')
x.close()  # open/close, not leaf: XML.leaf takes "text" as the element's content, and the button needs it as attribute

V.notes(x, icon='icon_notes.png')
if custom:
    x.leaf(f'{PKG}.Scenarios')       # the rule book's scenarios, chosen at a new game (src/scenarios.py)
x.close('VASSAL.launch.BasicModule')

# the scenarios' set-ups (src/scenario_setups.json, made by src/scenarios.py from the map), for fleet.Scenarios:
# S<TAB>n<TAB>title<TAB>rule<TAB>maps<TAB>turns / G<TAB>side<TAB>rule text<TAB>where<TAB>fixed|choice / U<TAB>name<TAB>x<TAB>y
PLACES = {3806: 'Kilpyavr', 3605: 'Pechenga', 3805: 'Murmansk', 3705: 'Polyarnyy', 3905: 'Kildenstroy',
          3313: 'Andoya', 3311: 'Tromso', 3516: 'Bodo', 3720: 'Orland', 1831: 'Keflavik', 1830: 'Reykjavik',
          3736: 'Holy Loch/Faslane', 3834: 'Rosyth', 3532: 'Wick', 3334: 'Stornoway', 2119: 'Jan Mayen'}


def where(units):
    out = []
    for u in units:
        cell = next(((c, r) for c in range(60) for r in range(60) if tuple(map(round, L.hex_centre(c, r))) == (u['x'], u['y'])), None)
        if cell is None:
            name = next((n for n in sorted(set(L.DISPLAYS.values())) if n.endswith('Carrier Display')
                         and abs(sum(L.hex_centre(*h)[0] for h in L.DISPLAYS if L.DISPLAYS[h] == n)
                                 / sum(1 for h in L.DISPLAYS if L.DISPLAYS[h] == n) - u['x']) < 2), 'its display')
            place = f'on the {name}'
        else:
            number = int(L.hex_number(*cell))
            place = f'at {PLACES[number]}' if number in PLACES else f'in the {L.ZONES.get(cell, "map margin")}'
        if place not in out:
            out.append(place)
    return ', '.join(out)


with open(os.path.join(ROOT, 'src', 'scenario_setups.json')) as f:
    SETUPS = json.load(f)
lines = []
for sc in SETUPS:
    lines.append('\t'.join(['S', str(sc['n']), sc['title'], sc['rule'], sc['maps'], str(sc['turns'])]))
    for g in sc['groups']:
        lines.append('\t'.join(['G', g['side'], g['text'], where(g['units']), 'fixed' if g['fixed'] else 'choice']))
        lines += ['\t'.join(['U', u['name'], str(u['x']), str(u['y'])]) for u in g['units']]
with open(os.path.join(WORK, 'scenarios.txt'), 'w', encoding='utf-8') as f:
    f.write('\n'.join(lines) + '\n')

# the Advanced Game's deployment (28.3) from the Deployment/Reinforcement Cards (src/deployment.py), for fleet.Deploy
sys.path.insert(0, os.path.join(ROOT, 'src'))
import deployment as DEPLOY
with open(os.path.join(WORK, 'deploy.txt'), 'w', encoding='utf-8') as f:
    f.write('\n'.join(DEPLOY.lines(L)) + '\n')

# the Logistics Rosters (fleet.Logi, 20.1): one line per unit, its boxes by kind. Lines: L name nat kind type
# key=value;... (fuel -1 = unlimited; ssm2 = boxes/range/attack/port; air = name/boxes/range/attack,...)
lg = []
for name, u in sorted(LOGISTICS.items()):
    kv = []
    for k in ('fuel', 'ssm', 'asw', 'aaa', 'torp', 'bomb', 'ap', 'fp'):
        if k in u:
            kv.append(f'{k}={u[k]}')
    if u.get('ssmPort'):
        kv.append('ssmPort=1')
    if 'ssm2' in u:
        s2 = u['ssm2']
        kv.append(f"ssm2={s2['n']}/{s2['range']}/{s2['attack']}/{1 if s2['port'] else 0}")
    if 'airssm' in u:
        kv.append('air=' + ','.join(f"{a['name']}/{a['n']}/{a['range']}/{a['attack']}" for a in u['airssm']))
    lg.append('\t'.join(['L', name, u['nat'], u['kind'], u['type'], ';'.join(kv)]))
with open(os.path.join(WORK, 'logistics.txt'), 'w', encoding='utf-8') as f:
    f.write('\n'.join(lg) + '\n')

# the movement data (fleet.Terrain): each hex's terrain, the all-land hexsides, the bases and the Norwegian coastal
# hexes, for the base map and the French map (src/terrain.json, made by src/mapdata/terrain.py from the map pictures);
# each unit's Movement Allowance, front and reverse (src/movement.json, read from the counters); and the Task Force
# Display boxes; and the mainland coasts of Great Britain and Norway (9.2). Lines: MAP base|french / H c r terrain
# flags / W c r c r / B c r kind side name / N c r / D c r /
# U name front back / T side n c r
with open(os.path.join(ROOT, 'src', 'terrain.json')) as f:
    TERRAIN = json.load(f)
with open(os.path.join(ROOT, 'src', 'movement.json')) as f:
    MA = json.load(f)
# each unit's combat values (src/combat.json, read from the counters, rule 2.3): C name front|back values (- for N);
# and the noisy Soviet submarines (Y name)
with open(os.path.join(ROOT, 'src', 'combat.json')) as f:
    COMBAT = json.load(f)
mv = []
for key, data in (('base', TERRAIN), ('french', TERRAIN['french'])):
    mv.append(f'MAP\t{key}')
    for h, v in sorted(data['hexes'].items()):
        mv.append('\t'.join(['H', *h.split(','), v['t'], ('d' if v.get('drift') else '') + ('r' if v.get('ridge') else '')]))
    for w in data['walls']:
        mv.append('\t'.join(['W', *w.replace('|', ',').split(',')]))
    for h, b in sorted(data['bases'].items()):
        mv.append('\t'.join(['B', *h.split(','), b['kind'], b['side'], b['name']]))
    for h in data['norway']:
        mv.append('\t'.join(['N', *h.split(',')]))
    for h in data['detect_coast']:
        mv.append('\t'.join(['D', *h.split(',')]))
for name, v in sorted(MA.items()):
    mv.append('\t'.join(['U', name, str(v[0]), str(v[1]) if len(v) > 1 else '-']))
for name, v in sorted({**COMBAT['air'], **COMBAT['surface'], **COMBAT['submarine']}.items()):
    for face in ('front', 'back'):
        if v[face] is not None:
            mv.append('\t'.join(['C', name, face, *('-' if x is None else str(x) for x in v[face])]))
for name in COMBAT['noisy']:
    mv.append('\t'.join(['Y', name]))
# the Strategic Air Displays (fleet.Strat): each box, by side and map (base|french), and the zones next to each other
for side, (_, image, _) in L.SAD.items():
    for variant, img in (('base', image), ('french', L.SAD_FRENCH[side])):
        for zone, box, (bx, by, bw, bh) in L.sad_boxes(img):
            mv.append('\t'.join(['S', side, variant, zone, box, str(bx), str(by), str(bw), str(bh)]))
for variant, links in (('base', L.ZONE_LINKS), ('french', L.ZONE_LINKS_FRENCH)):
    for a, b in links:
        mv.append('\t'.join(['Z', variant, a, b]))
for (c, r), n in sorted(L.DISPLAYS.items()):
    m = re.match(r'(NATO|Soviet) Task Force Display, TF(\d) box', n)
    if m:
        mv.append('\t'.join(['T', m.group(1), m.group(2), str(c), str(r)]))
# the tracks (fleet.Tracks): Game Turn, Actions, Armistice, Time of Year, Soviet Strategy
for (c, r), n in sorted(L.DISPLAYS.items()):
    if re.match(r'(Game Turn \d|Actions: |Armistice Track|Time of Year|Soviet Strategy Track)', n):
        mv.append('\t'.join(['K', n, str(c), str(r)]))
with open(os.path.join(WORK, 'movement.txt'), 'w', encoding='utf-8') as f:
    f.write('\n'.join(mv) + '\n')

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
    V.custom_code(OUT, WORK, PKG)   # the game's package and core's vmcore

vmod_name = f"{NAME.replace(' ', '')}_v{VERSION}.vmod"
dist = os.path.join(ROOT, 'dist', vmod_name)
V.pack(WORK, dist)
with open(os.path.join(OUT, 'vmod.txt'), 'w') as f:   # for build.sh and the tests
    f.write(dist)
print(f'wrote {dist}: {len(L.PIECES)} counters, {len(ZONES)} named places, '
      f'art {"real" if REAL_ART else "placeholder"}, rule book {"in" if PDF else "not in"} Help, '
      f'custom code {"in" if custom else "none"}')
