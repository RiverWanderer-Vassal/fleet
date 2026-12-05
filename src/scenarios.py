"""The rule book's scenarios as ready set-ups: Introductory Scenarios 1 to 5 (13.1 to 13.5) and Intermediate
Scenarios 6 to 9 (15.1 to 15.4), transcribed from the scan of the 2nd Fleet rule book (pages 25 to 36), not from the
2nd Fleet v2.0b module's saved set-ups (they stack units the rules say may not be stacked, e.g. 13.2, 13.4).

Each group is placed as its rule says:
  at      a printed hex number (a port or airfield), or ('display', name): a carrier display ("On Iltrs")
  near    (hex, n): within n hexes of that hex; zones: in one of these sea zones; anchor: where to start looking
  how     'together' (one hex), 'any' (may share a hex: set together), 'spread' (each in its own hex, stacked
          with no other unit); clear: not stacked with or adjacent to an enemy unit (set up second)
Hexes chosen for 'near'/'zones' groups are open sea (no land, base, fiord or pack ice), nearest the anchor; the
players may move such units within their rule before play (the chat says so).

Printed hex numbers: the map prints even columns half a hex lower (layout.printed_hex). Rule book misprint: 15.2
lists "3605: MURMANSK" for Klsky; 3605 is Pechenga (13.2, 15.1), Murmansk is 3805 (15.1): set at Murmansk.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))

CARRIER = {'Iltrs': 'Illustrious (UK) Carrier Display', 'Invcl': 'Invincible (UK) Carrier Display',
           'Rsvlt': 'Roosevelt (US) Carrier Display', 'Kiev': 'Kiev Carrier Display', 'Baku': 'Baku Carrier Display'}

ROOSEVELT_WING = ['F14 US/INT*2', 'F18 US/INT*2', 'A6 US/ATK', 'EA6 US/EW', 'S3 US/RCN', 'E2 US/AEW']


def on(carrier, units):
    return dict(side=None, at=('display', CARRIER[carrier]), units=units, text=f'on the carrier {carrier}')


SCENARIOS = [
    dict(n=1, title='Standing Naval Force Atlantic', rule='13.1', maps='north', turns=6, groups=[
        dict(side='NATO', how='together', near=(3721, 6), anchor=3721,
             text='together in any sea hex within 6 hexes of Trondheim',
             units=['Luce US/DD', 'Moldr WG/DD', 'Actve UK/FF', 'PHein NE/FF', 'Ottwa CA/FF']),
        dict(side='NATO', at=2906, units=['Hawes US/FF', 'IJima US/AA', 'Ogden US/AA', 'Austn US/AA']),
        dict(side='NATO', at=3313, units=['P3 NO/RCN']),
        dict(side='Soviet', how='together', near=(2119, 6), anchor=2119,
             text='together in any sea or drift ice hex within 6 hexes of Jan Mayen', units=['Frnze CG', 'Ottuk DD']),
        dict(side='Soviet', at=3806, units=['T16D RCN']),
    ]),
    dict(n=2, title='Sink the Boomers!', rule='13.2', maps='north', turns=9, groups=[
        dict(side='Soviet', how='spread', near=(3605, 4), anchor=3605,
             text='any sea or drift ice hexes within 4 hexes of Pechenga, not stacked with any other unit',
             units=['Krlsk SB', 'Dnsky SB', 'Ukrna SB']),
        dict(side='Soviet', how='spread', zones=['Barents Sea Zone'], anchor=3102,
             text='any sea or drift ice hexes in the Barents Sea Zone, not stacked with any other unit',
             units=['Mgnit SS', 'PPslv SN', 'ABlgn SN']),
        dict(side='Soviet', at=3806, units=['T95F RCN']),
        dict(side='Soviet', at=3605, units=['I38 RCN']),
        dict(side='NATO', how='spread', near=(2106, 4), anchor=2106, clear=True,
             text='any sea or drift ice hexes within 4 hexes of Longyearbyen, not stacked with any other unit',
             units=['NpNws US/SN', 'LaJla US/SN']),
        dict(side='NATO', at=3313, units=['P3 NO/RCN']),
    ]),
    dict(n=3, title='Into the Jaws of the Backfire', rule='13.3', maps='north', turns=7, groups=[
        dict(side='Soviet', at=3806, units=['M23 INT', 'M25 INT', 'T26 ATK', 'T16C ATK', 'T16E EW']),
        dict(side='NATO', how='any', zones=['Norwegian Sea Zone', 'Greenland Sea Zone'], anchor=3120,
             text='any sea or drift ice hexes in the Norwegian Sea or Greenland Sea Zones, with the AA units if '
                  'wished, not necessarily together',
             units=['Iltrs UK/CV', 'Invcl UK/CV', 'Lvrpl UK/DD', 'York UK/DD', 'Glsgw UK/DD', 'Brstl UK/DD',
                    'Actve UK/FF', 'Lndon UK/FF', 'Boxer UK/FF', 'Arrow UK/FF', 'Andrm UK/FF']),
        on('Iltrs', ['HAR UK/INT', 'SKG UK/AEW']),
        on('Invcl', ['HAR UK/INT', 'SKG UK/AEW']),
        dict(side='NATO', at=3120, units=['Intpd UK/AA', 'Elk UK/AA', 'Nrlnd UK/AA', 'SLnct UK/AA', 'STris UK/AA',
                                          'SBdvr UK/AA']),
        dict(side='NATO', at=2314, units=['BWood US/AA', 'IJima US/AA', 'Ogden US/AA']),
    ]),
    dict(n=4, title='Damn the Torpedos!', rule='13.4', maps='south', turns=10, groups=[
        dict(side='NATO', how='any', zones=['Labrador Sea Zone', 'North Atlantic Zone'], anchor=2535,
             text='any sea hexes in the Labrador Sea or North Atlantic Zones, with the CR units if wished, not '
                  'necessarily together',
             units=['Spnce US/DD', 'Rdgrs US/DD', 'Cnoly US/DD', 'Msbgr US/DD', 'Page US/FF', 'James US/FF',
                    'Hawes US/FF', 'Bgley US/FF', 'Gary US/FF', 'Knox US/FF']),
        dict(side='NATO', at=2535, units=['Buyer US/CR', 'Bay US/CR', 'TCldo US/CR', 'Eagle US/CR', 'TClba US/CR',
                                          'Baugh US/CR', 'Lumus US/CR', 'Hauge US/CR']),
        dict(side='NATO', at=1637, units=['Kocak US/CR', 'Mteor US/CR', 'Cgnus US/CR']),
        dict(side='NATO', at=642, units=['Altar US/CR', 'Pllux US/CR']),
        dict(side='NATO', at=1831, units=['P3 US/RCN']),
        dict(side='NATO', how='together', near=(3736, 3), anchor=3736, coastal=True,
             text='together in any sea or coastal hex within 3 hexes of Holy Loch/Faslane',
             units=['Glsgw UK/DD', 'Brmhm UK/DD', 'Nrflk UK/FF', 'Boxer UK/FF']),
        dict(side='Soviet', how='spread', near=(2930, 1), also=(1831, 1), anchor=2930, ring=True,
             text='any hexes adjacent to Vago or Keflavik, not stacked with any other unit',
             units=['PPslv SN', 'IKnev SN', 'Lnsky SN', 'VFgnr SN', 'Mgnit SS', 'MTsky SS']),
    ]),
    dict(n=5, title='The Big Stick', rule='13.5', maps='north', turns=6, groups=[
        dict(side='NATO', at=2119, units=['Rsvlt US/CV', 'Vncns US/CG', 'SClna US/CG', 'Spnce US/DD', 'Luce US/DD',
                                          'Msbgr US/DD', 'James US/FF']),
        on('Rsvlt', ['F14 US/INT*2', 'F18 US/INT*2', 'A6 US/ATK', 'EA6 US/EW']),
        dict(side='Soviet', how='together', zones=['Barents Sea Zone'], anchor=3104,
             text='any sea or drift ice hex or hexes in the Barents Sea Zone (they may split up, and stack with the AA '
                  'or CR units)',
             units=['Kiev CV', 'Baku CV', 'Tula CG', 'Frnze CG', 'Kursk CG', 'Ottuk DD', 'Obrsv DD', 'Sprnv DD',
                    'Udloy DD']),
        on('Kiev', ['Y36 INT']),
        on('Baku', ['Y36 INT']),
        dict(side='Soviet', at=3210, units=['Cshky AA', 'Obsky AA', 'Krsky AA', 'Pchor AA', 'Beloy AA']),
        dict(side='Soviet', at=2901, units=['Yauza CR', 'Ldnev CR', 'Irbit CR']),
    ]),
    dict(n=6, title='Into the Norwegian Sea', rule='15.1', maps='north', turns=6, groups=[
        dict(side='NATO', how='any', near=(2708, 3), anchor=2708,
             text='any sea or drift ice hexes within 3 hexes of Bjornoya (they may share a hex)',
             units=['Olypa US/SN', 'LaJla US/SN', 'Tflgr UK/SN']),
        dict(side='NATO', how='together', near=(3721, 3), anchor=3721,
             text='together in any sea hex within 3 hexes of Trondheim',
             units=['Iltrs UK/CV', 'Brmhm UK/DD', 'Glsgw UK/DD', 'Arrow UK/FF', 'Boxer UK/FF', 'Btaxe UK/FF',
                    'Mnrva UK/FF', 'Andrm UK/FF']),
        on('Iltrs', ['HAR UK/INT', 'SKG UK/AEW']),
        dict(side='NATO', how='together', near=(3311, 3), anchor=3311,
             text='any sea hex within 3 hexes of Tromso', units=['Kaura NO/SS']),
        dict(side='NATO', at=3311, units=['Bergn NO/FF', 'Stvgr NO/FF', 'PCS1 NO/PC', 'PCS2 NO/PC']),
        dict(side='NATO', at=3516, text='airfields in Norway (any; here Bodo)', units=['F16 NO/INT*2', 'NIM UK/RCN']),
        dict(side='NATO', at=3313, text='airfields in Norway (any; here Andoya)', units=['P3 NO/RCN*2']),
        dict(side='Soviet', how='any', zones=['Greenland Sea Zone'], anchor=1913, clear=True,
             text='any sea or drift ice hexes in the Greenland Sea Zone, not stacked with or adjacent to any NATO '
                  'unit (they may stack together)',
             units=['PPslv SN', 'Mgnit SS']),
        dict(side='Soviet', how='together', near=(3605, 2), anchor=3605,
             text='together in any sea hex within 2 hexes of Pechenga', units=['FKzlv SN', 'VFgnr SN', 'MKaln SN']),
        dict(side='Soviet', at=3705, units=['Volga SN']),
        dict(side='Soviet', at=3605, units=['T16D RCN', 'T95F RCN', 'I38 RCN']),
        dict(side='Soviet', at=3805, units=['Kiev CV', 'Frnze CG', 'Tula CG', 'Svtpl CG', 'Nklyv CG', 'Otchy DD',
                                            'Udloy DD', 'Mnshk FF', 'Grmky FF']),
        on('Kiev', ['Y36 INT']),
        dict(side='Soviet', at=3806, units=['M23 INT', 'S27 INT', 'T16C ATK*2', 'T16E EW']),
    ]),
    dict(n=7, title="In Harm's Way", rule='15.2', maps='north', turns=6, groups=[
        dict(side='Soviet', at=3805, text='the rule book misprints the hex number of Murmansk as that of Pechenga',
             units=['Klsky SB']),
        dict(side='Soviet', at=3505, units=['Vlgda SB']),
        dict(side='Soviet', at=3704, units=['Klmya SB']),
        dict(side='Soviet', at=3705, units=['Dnsky SB']),
        dict(side='Soviet', at=3604, units=['Krlsk SB']),
        dict(side='Soviet', how='spread', near=(2708, 3), anchor=2708,
             text='any sea or drift ice hexes within 3 hexes of Bjornoya, not stacked with any other unit',
             units=['Fkzlv SN', 'YGagr SN', 'Don SN', 'PPslv SN', 'Vldmr SS']),
        dict(side='Soviet', how='together', near=(3605, 3), anchor=3605,
             text='together in any sea or drift ice hex within 3 hexes of Pechenga',
             units=['Kiev CV', 'Nkhmv CG', 'Sprnv DD', 'Udloy DD', 'Grzin FF']),
        on('Kiev', ['Y36 INT']),
        dict(side='Soviet', at=3905, units=['M23 INT', 'T16D RCN', 'T95F RCN', 'I38 RCN', 'B12 RCN']),
        dict(side='Soviet', at=3806, units=['T26 ATK', 'T16C ATK', 'M25 INT', 'S27 INT', 'T16E EW']),
        dict(side='NATO', how='spread', zones=['Barents Sea Zone'], anchor=2902, clear=True,
             text='any sea or drift ice hex in the Barents Sea Zone, not stacked with or adjacent to any Soviet unit',
             units=['Tflgr UK/SN']),
        dict(side='NATO', how='spread', near=(2119, 3), anchor=2119,
             text='any sea or drift ice hexes within 3 hexes of Jan Mayen, not stacked with any other unit',
             units=['Pogy US/SN', 'LaJla US/SN', 'NpNws US/SN']),
        dict(side='NATO', how='together', near=(3313, 3), anchor=3313,
             text='together in any sea hex within 3 hexes of Andoya',
             units=['Huron CA/DD', 'Moldr WG/DD', 'Boxer UK/FF', 'James US/FF', 'WdeWt NE/FF']),
        dict(side='NATO', how='together', near=(2119, 3), anchor=2018,
             text='together in any sea or drift ice hex within 3 hexes of Jan Mayen',
             units=['Rsvlt US/CV', 'Vrgna US/CG', 'SClna US/CG', 'Cnoly US/DD', 'Msbgr US/DD']),
        on('Rsvlt', ROOSEVELT_WING),
        dict(side='NATO', at=3516, text='airfields in Norway (any; here Bodo)', units=['F16 NO/INT*2', 'NIM UK/RCN']),
        dict(side='NATO', at=3313, text='airfields in Norway (any; here Andoya)', units=['P3 NO/RCN*2']),
    ]),
    dict(n=8, title='The Battle of the Gap', rule='15.3', maps='both', turns=9, groups=[
        dict(side='NATO', how='any', zones=['British Isles Zone', 'Iceland Zone'], anchor=2930,
             text='any sea or drift ice hexes in the British Isles or Iceland Zone (they may share a hex)',
             units=['Tflgr UK/SN', 'Olypa US/SN']),
        dict(side='NATO', how='any', zones=['Iceland Zone', 'British Isles Zone', 'North Atlantic Zone',
                                            'Labrador Sea Zone'], anchor=2433,
             text='any sea or drift ice hexes in the Iceland, British Isles, North Atlantic or Labrador Sea Zone '
                  '(they may share a hex)',
             units=['Whale US/SN', 'Conqr UK/SN', 'Talnt UK/SN']),
        dict(side='NATO', at=3736, units=['Invcl UK/CV', 'York UK/DD', 'Bdswd UK/FF', 'Mnrva UK/FF', 'Arrow UK/FF']),
        on('Invcl', ['HAR UK/INT', 'SKG UK/AEW']),
        dict(side='NATO', how='together', near=(3531, 3), anchor=3531,
             text='together in any sea hex within 3 hexes of Kirkwall',
             units=['Iltrs UK/CV', 'Brmhm UK/DD', 'Andrm UK/FF', 'Boxer UK/FF']),
        on('Iltrs', ['HAR UK/INT', 'SKG UK/AEW']),
        dict(side='NATO', how='together', zones=['Labrador Sea Zone'], anchor=1437,
             text='together in any sea hex in the Labrador Sea Zone (they may stack with other NATO units)',
             units=['Rsvlt US/CV', 'Vrgna US/CG', 'Rdgrs US/DD', 'Cnoly US/DD', 'Bgley US/FF']),
        on('Rsvlt', ROOSEVELT_WING),
        dict(side='NATO', how='any', zones=['Labrador Sea Zone', 'North Atlantic Zone'], anchor=2240,
             text='any sea hexes in the Labrador Sea or North Atlantic Zone (they may be in different hexes, and '
                  'stack with other NATO units)',
             units=['Knox US/FF', 'Tripe US/FF', 'James US/FF']),
        dict(side='NATO', at=2240, units=['Buyer US/CR', 'Hauge US/CR', 'Baugh US/CR', 'TCldo US/CR', 'Bay US/CR',
                                          'Eagle US/CR', 'TClba US/CR', 'Lumus US/CR']),
        dict(side='NATO', at=1440, units=['Kocak US/CR', 'Cgnus US/CR', 'Mteor US/CR']),
        dict(side='NATO', at=741, units=['Altar US/CR', 'Pllux US/CR']),
        dict(side='NATO', how='together', zones=['Iceland Zone', 'British Isles Zone', 'North Atlantic Zone',
                                                 'Labrador Sea Zone'], anchor=2834,
             text='together in any sea or drift ice hex in the Iceland, British Isles, North Atlantic or Labrador Sea '
                  'Zone (they may stack with other NATO units)',
             units=['Huron CA/DD', 'Msbgr US/DD', 'Moldr WG/DD', 'Scyla UK/FF', 'Krtnr NE/FF']),
        dict(side='NATO', at=3720, text='Orland or Bodo (here Orland)', units=['F16 NO/INT']),
        dict(side='NATO', at=1831, units=['F15 US/INT', 'P3 US/RCN*2']),
        dict(side='NATO', at=3532, units=['TOR UK/INT', 'BUC UK/ATK']),
        dict(side='NATO', at=3334, units=['NIM UK/RCN*2']),
        dict(side='Soviet', how='any', zones=['Norwegian Sea Zone', 'Greenland Sea Zone'], anchor=2920, clear=True,
             text='any sea or drift ice hexes in the Norwegian Sea or Greenland Sea Zone, not stacked with or '
                  'adjacent to any NATO unit (they may share a hex)',
             units=['Volga SN', 'PPslv SN', 'FKzlv SN', 'MKaln SN']),
        dict(side='Soviet', how='any', zones=['British Isles Zone'], anchor=3127, clear=True,
             text='any sea hexes in the British Isles Zone, not stacked with or adjacent to any NATO unit (they may '
                  'share a hex)',
             units=['Lnsky SN', 'CCher SS']),
        dict(side='Soviet', how='any', zones=['North Atlantic Zone'], anchor=2636, clear=True,
             text='any sea hexes in the North Atlantic Zone, not stacked with or adjacent to any NATO unit (they may '
                  'share a hex)',
             units=['IKnev SN', 'MTsky SS']),
        dict(side='Soviet', how='any', zones=['Labrador Sea Zone'], anchor=1030, clear=True,
             text='any sea hexes in the Labrador Sea Zone, not stacked with or adjacent to any NATO unit (they may '
                  'share a hex)',
             units=['ABlgn SN', 'Kvsky SS']),
        dict(side='Soviet', how='any', zones=None, anchor=2425, clear=True,
             text='any sea or drift ice hex on either map, not stacked with or adjacent to any NATO unit (it may '
                  'stack with other Soviet units)',
             units=['Oka SN']),
        dict(side='Soviet', how='together', near=(3311, 5), anchor=3311,
             text='together in any sea hex within 5 hexes of Tromso',
             units=['Baku CV', 'Kursk CG', 'Zozly CG', 'Vryag CG', 'Osmtr DD', 'Sprnv DD', 'Obrsv DD', 'Dzhsk FF',
                    'Grzin FF']),
        on('Baku', ['Y36 INT']),
        dict(side='Soviet', how='together', near=(3516, 8), anchor=3516,
             text='together in any sea hex within 8 hexes of Bodo',
             units=['Kiev CV', 'Frnze CG', 'Tula CG', 'Svtpl CG', 'Nklyv CG', 'Udloy DD', 'Grmky FF', 'Mnshk FF']),
        on('Kiev', ['Y36 INT']),
        dict(side='Soviet', at=3705, units=['T16D RCN', 'T95D RCN', 'T95F RCN', 'I38 RCN']),
        dict(side='Soviet', at=3605, units=['M25 INT', 'S24 INT', 'T26 ATK']),
        dict(side='Soviet', at=3806, units=['S27 INT', 'T16C ATK', 'T16G ATK', 'T16E EW']),
    ]),
    dict(n=9, title='NATO Resurgent', rule='15.4', maps='both', turns=9, groups=[
        dict(side='Soviet', how='spread', zones=['Norwegian Sea Zone'], anchor=2920,
             text='any sea hexes in the Norwegian Sea Zone, not stacked with any other unit',
             units=['IKnev SN', 'MKaln SN', 'Lnsky SN', 'Mgnit SS', 'CCher SS']),
        dict(side='Soviet', how='spread', zones=['Iceland Zone'], anchor=2224,
             text='any sea or drift ice hexes in the Iceland Zone, not stacked with any other unit',
             units=['Volga SN', 'PPslv SN']),
        dict(side='Soviet', how='together', near=(3311, 4), anchor=3311,
             text='together in any sea hex within 4 hexes of Tromso',
             units=['Kiev CV', 'Frnze CG', 'Tula CG', 'Svtpl CG', 'Osmtr DD', 'Udloy DD', 'Grzin FF']),
        on('Kiev', ['Y36 INT']),
        dict(side='Soviet', at=3605, units=['T16D RCN', 'T95D RCN', 'T95F RCN', 'I38 RCN']),
        dict(side='Soviet', at=3705, units=['S24 INT', 'T26 ATK', 'T16E EW']),
        dict(side='Soviet', at=3806, units=['M25 INT', 'T16C ATK', 'T16G ATK']),
        dict(side='NATO', how='any', near=(2930, 2), anchor=2930, clear=True,
             text='any sea hexes within 2 hexes of Vago, not stacked with or adjacent to any Soviet unit (they may '
                  'share a hex)',
             units=['Olypa US/SN', 'Jack US/SN']),
        dict(side='NATO', how='any', near=(3529, 2), anchor=3529, clear=True,
             text='any sea hexes within 2 hexes of Sumburgh (they may share a hex)',
             units=['Conqr UK/SN', 'Tflgr UK/SN']),
        dict(side='NATO', at=3736, units=['Intpd UK/AA', 'STris UK/AA', 'SLnct UK/AA', 'SBdvr UK/AA']),
        dict(side='NATO', at=3736, text='Holy Loch/Faslane or Rosyth, split as wished (here Holy Loch/Faslane)',
             units=['Msbgr US/DD', 'Huron CA/DD', 'Moldr WG/DD', 'Krtnr NE/FF', 'Invcl UK/CV', 'Brmhm UK/DD',
                    'York UK/DD', 'Bdswd UK/FF', 'Andrm UK/FF', 'Mnrva UK/FF', 'Arrow UK/FF']),
        on('Invcl', ['HAR UK/INT', 'SKG UK/AEW']),
        dict(side='NATO', at=3834, units=['Elk UK/AA', 'Nrlnd UK/AA']),
        dict(side='NATO', at=1830, text='Reykjavik or any one hex in the North Atlantic Zone, split as wished (here '
                                        'Reykjavik)',
             units=['Rsvlt US/CV', 'Vrgna US/CG', 'Vncns US/CG', 'Rdgrs US/DD', 'Cnoly US/DD', 'Bgley US/FF',
                    'Knox US/FF', 'Gary US/FF', 'James US/FF']),
        on('Rsvlt', ROOSEVELT_WING),
        dict(side='NATO', at=1830, units=['IJima US/AA', 'Ogden US/AA', 'Sgnaw US/AA', 'Gntwn US/AA']),
        dict(side='NATO', how='together', zones=['North Atlantic Zone'], anchor=2636,
             text='together in any sea hex in the North Atlantic Zone (they may stack with other NATO units)',
             units=['BWood US/AA', 'Austn US/AA', 'Nwprt US/AA', 'FFshr US/AA', 'Alamo US/AA', 'HrCty US/AA']),
        dict(side='NATO', at=3532, units=['PHN UK/INT', 'TOR UK/INT', 'BUC UK/ATK']),
        dict(side='NATO', at=3334, units=['NIM UK/RCN*3']),
    ]),
]


# ------------------------------------------------------------------ placing the units (run with the map picture)

def cube(c, r):
    """Cube coordinates of internal (col, row); odd columns lie half a hex lower (layout.hex_centre)."""
    z = r - (c - (c & 1)) // 2
    return c, -c - z, z


def dist(a, b):
    ax, ay, az = cube(*a)
    bx, by, bz = cube(*b)
    return max(abs(ax - bx), abs(ay - by), abs(az - bz))


SEA, WHITE = (170, 242, 255), (255, 255, 255)
INK = {(0, 0, 0), (0, 0, 1)}
LAND = {(255, 207, 127), (204, 128, 0), (204, 192, 0), (22, 204, 0), (0, 128, 0)}


def open_sea(img, L, coast=False):
    """Internal (col, row) of every open sea hex: sea colour round the centre, and no land, base, fiord, ridge, red
    symbol or pack ice (the map's own colours: tools only, never in player text). coast: also hexes part sea, part
    land, with no base or symbol in them."""
    px = img.load()
    out = set()
    for c in range(0, 54):
        for r in range(0, 56):
            x, y = L.hex_centre(c, r)
            if not (40 <= x < L.MAP_W - 40 and 40 <= y < L.MAP_H - 40):
                continue
            n = sea = white = ink = other = 0
            for dx in range(-33, 34, 3):
                for dy in range(-33, 34, 3):
                    if dx * dx + dy * dy > 33 * 33:
                        continue
                    p = px[int(x + dx), int(y + dy)]
                    n += 1
                    if p == SEA: sea += 1
                    elif p == WHITE: white += 1
                    elif p in INK: ink += 1
                    else: other += 1
            if coast:
                land = sum(1 for dx in range(-33, 34, 3) for dy in range(-33, 34, 3) if dx * dx + dy * dy <= 33 * 33
                           and px[int(x + dx), int(y + dy)] in LAND)
                if sea >= 0.15 * n and other == land and ink <= 0.25 * n:
                    out.add((c, r))
            elif other == 0 and sea >= 0.45 * n and ink <= 0.25 * n:
                out.add((c, r))
    return out


# the rule book's spelling -> the counter's (the counters of the v2.0b set abbreviate some names differently)
SPELLING = {'KRTNR': 'KRNTR', 'MOLDR': 'MLDR', 'MSBGR': 'MSBRG', 'SKG': 'SKNG', 'TCIBA': 'TCLBA', 'TFLGR': 'TFGLR',
            'LNDON': 'LONDON'}


def resolve(token, pieces):
    """A rule book unit ("Iltrs UK/CV", "Kiev CV", "F14 US/INT") to the counter's palette name."""
    name, kind = token.split(' ')
    nat, typ = kind.split('/') if '/' in kind else (None, kind)
    key = name.upper().replace('-', '')
    key = SPELLING.get(key, key)
    hits = []
    for p in pieces:
        if p.get('expansion'):
            continue
        parts = p['name'].split(' ')
        if len(parts) < 2 or parts[-1].upper().replace('-', '') != key or parts[-2] != typ:
            continue
        if nat is None:
            ok = p['side'] == 'Soviet'
        elif nat == 'US':
            ok = p['side'] == 'NATO' and len(parts) == 2
        else:
            ok = p['side'] == 'NATO' and len(parts) == 3 and parts[0] == nat
        if ok:
            hits.append(p['name'])
    if len(hits) != 1:
        raise SystemExit(f'scenario unit {token!r}: {hits or "no counter"}')
    return hits[0]


def place_all(map_path, out_path):
    import sys
    from PIL import Image
    sys.path.insert(0, HERE)
    import layout as L
    img = Image.open(map_path).convert('RGB')
    sea = open_sea(img, L)
    coast = open_sea(img, L, coast=True) | sea
    boxes = {}
    for h, n in L.DISPLAYS.items():
        boxes.setdefault(n, []).append(h)
    zone_of = L.ZONES
    result = []
    for s in SCENARIOS:
        taken = {'NATO': {}, 'Soviet': {}}           # (col, row) -> number of units
        groups = []
        for g in s['groups']:
            side = g['side'] or groups[-1]['side']
            units = []
            for u in g['units']:
                tok, _, k = u.partition('*')
                units += [resolve(tok, L.PIECES)] * (int(k) if k else 1)
            enemy = taken['Soviet' if side == 'NATO' else 'NATO']
            if 'at' in g:
                at = g['at']
                if isinstance(at, tuple):
                    hexes = boxes[at[1]]
                    pts = [L.hex_centre(*h) for h in hexes]
                    xy = [(round(sum(p[0] for p in pts) / len(pts)), round(sum(p[1] for p in pts) / len(pts)))]
                    cells = [None] * len(units)
                else:
                    cells = [L.printed_hex(at)] * len(units)
            else:
                anchor = L.printed_hex(g['anchor'])

                def ok(h):
                    if h not in (coast if g.get('ring') or g.get('coastal') else sea):
                        return False
                    if 'near' in g:
                        ring = [g['near']] + ([g['also']] if 'also' in g else [])
                        ds = [dist(h, L.printed_hex(n)) for n, _ in ring]
                        if not any((d == w if g.get('ring') else d <= w) for d, (_, w) in zip(ds, ring)):
                            return False
                    if g.get('zones') and zone_of.get(h) not in g['zones']:
                        return False
                    if g.get('zones') is None and 'near' not in g and h not in zone_of:
                        return False
                    if g.get('clear') and any(dist(h, e) <= 1 for e in enemy):
                        return False
                    if g.get('how') == 'spread' and (h in taken['NATO'] or h in taken['Soviet']):
                        return False
                    return True
                cand = sorted((h for h in coast if ok(h)), key=lambda h: (dist(h, anchor), h))
                if g.get('how') == 'spread':
                    cells = []
                    for h in cand:
                        if len(cells) == len(units):
                            break
                        cells.append(h)
                else:
                    cells = cand[:1] * len(units)
                if len(cells) < len(units):
                    raise SystemExit(f"scenario {s['n']}: no room for {g['units']}")
            placed = []
            for i, name in enumerate(units):
                h = cells[i]
                x, y = L.hex_centre(*h) if h else xy[0]
                placed.append(dict(name=name, x=round(x), y=round(y)))
                if h:
                    taken[side][h] = taken[side].get(h, 0) + 1
            groups.append(dict(side=side, text=g.get('text', ''), fixed='at' in g, units=placed))
        result.append(dict(n=s['n'], title=s['title'], rule=s['rule'], maps=s['maps'], turns=s['turns'],
                           groups=groups))
    with open(out_path, 'w') as f:
        json.dump(result, f, indent=1)
    return result


if __name__ == '__main__':
    import sys
    place_all(sys.argv[1], os.path.join(HERE, 'scenario_setups.json'))
    print('wrote src/scenario_setups.json')
