"""The Advanced Game's deployment (28.3), transcribed from the NATO and Soviet Deployment/Reinforcement Cards of
2nd Fleet (scans of the original cards, found in the "2nd Fleet II" Vassal module's images NATO_Deployment_Card.jpg
and Soviet_Deployment_Card.jpg; copies in the project files at 2nd Fleet/Images).

Each Preparedness Level adds to the one before (28.3): Moderate is Low plus its own list, High is all three.
  rigid   (printed hex, place, [units]): set up there at the start (28.3 step 3). A unit token is "Name NAT/TYPE"
          (NATO) or "Name TYPE" (Soviet), *n for n counters; a leading "~" marks a replenishment unit, printed in
          italics on the card and set up only with the Logistics option (28.3 note, 20.0).
  carrier (carrier, [units]): air units "On <carrier>", set on its Carrier Display.
  free    surface groups and submarines of the free set-up procedure (28.3 step 4): title, the card's own words for
          where, terrain ('sea'; 'sea+drift'; 'sea+drift+coast'), zones (in these; or 'except' these), near
          (printed hex, n, 'sea' when the card says "sea hexes" (counted through water) or 'any').
  para    the Parachute markers (28.3 step 2) and the Reinforcement Track box (step 5).
"""
import os

HERE = os.path.dirname(os.path.abspath(__file__))

BARENTS, NORWEGIAN, GREENLAND, SVALBARD = 'Barents Sea Zone', 'Norwegian Sea Zone', 'Greenland Sea Zone', 'Svalbard Zone'
ICELAND, BRITISH, ATLANTIC, LABRADOR = 'Iceland Zone', 'British Isles Zone', 'North Atlantic Zone', 'Labrador Sea Zone'


def group(n, where, terrain, units, zones=None, except_=None, near=None):
    return dict(kind='group', title=f'Surface Group {n}', where=where, terrain=terrain, zones=zones, except_=except_,
                near=near, units=units)


def subs(where, terrain, units, zones=None, except_=None, near=None):
    return [dict(kind='sub', title=u.split(' ')[0], where=where, terrain=terrain, zones=zones, except_=except_,
                 near=near, units=[u]) for u in units]


NOT_BARENTS = 'Any sea or drift ice hexes except in the Barents Sea Zone'
NEAR_TROMSO = 'Any sea or drift ice hex within 6 hexes of Tromso'

DEPLOYMENT = {
    'NATO': {
        'Low': dict(
            rigid=[(3311, 'Tromso', ['PCS1 NO/PC', 'Kya NO/SS']),
                   (3721, 'Trondheim', ['Bergn NO/FF', 'Nrvik NO/FF']),
                   (1830, 'Reykjavik', ['~Cnsto US/TK']),
                   (3834, 'Rosyth', ['Scyla UK/FF', 'STris UK/AA', 'SBdvr UK/AA', '~FAust UK/AM', '~Olna UK/TK']),
                   (1342, None, ['Knox US/FF', 'James US/FF', 'TCldo US/CR', 'Bay US/CR']),
                   (3313, 'Andoya', ['P3 NO/RCN*2']),
                   (3516, 'Bodo', ['F16 NO/INT']),
                   (3720, 'Orland', ['F16 NO/INT']),
                   (1831, 'Keflavik', ['F15 US/INT', 'P3 US/RCN*3']),
                   (3733, 'Lossiemouth', ['BUC UK/ATK*2', 'NIM UK/RCN*4']),
                   (3833, 'Leuchars', ['PHN UK/INT'])],
            carrier=[('Iltrs', ['HAR UK/INT', 'SKG UK/AEW'])],
            free=[group(1, 'Any sea or drift ice hex except in the Barents Sea Zone', 'sea+drift',
                        ['Iroqs CA/DD', 'Moldr WG/DD', 'Bgley US/FF', 'Actve UK/FF', 'Krtnr NE/FF'], except_=[BARENTS]),
                  group(2, 'Any sea hex within 6 sea hexes of Holy Loch/Faslane', 'sea',
                        ['Iltrs UK/CV', 'York UK/DD', 'Mnctr UK/DD', 'Lndon UK/FF', 'Btaxe UK/FF', 'Arrow UK/FF'],
                        near=(3736, 6, 'sea'))]
                 + subs(NOT_BARENTS, 'sea+drift', ['NpNws US/SN', 'Whale US/SN', 'Snook US/SN', 'Tfglr UK/SN',
                                                   'Conqr UK/SN'], except_=[BARENTS])
                 + subs(NEAR_TROMSO, 'sea+drift', ['Sklna NO/SS'], near=(3311, 6, 'any')),
            para=(3, 'Susa, 1/PR, 1/RCR'), reinforcement=0),
        'Moderate': dict(
            rigid=[(3311, 'Tromso', ['Stvgr NO/FF', 'PCS2 NO/PC', 'Stord NO/SS']),
                   (1830, 'Reykjavik', ['Huron CA/DD', 'Elrod US/FF', 'Ford US/FF', 'BWood US/AA', 'Ogden US/AA',
                                        'Austn US/AA', 'Sgnaw US/AA']),
                   (3931, None, ['WdeWt NE/FF', 'Bnkrt NE/FF', 'Evtsn NE/FF']),
                   (3834, 'Rosyth', ['Intpd UK/AA', '~Olwen UK/TK', '~Rgent UK/AM']),
                   (342, None, ['Ottwa CA/FF', 'Gary US/FF', 'Hawes US/FF', 'Mteor US/CR', 'Cgnus US/CR',
                                'Kocak US/CR', '~Kaisr US/TK', '~Butte US/AM']),
                   (1342, None, ['Baugh US/CR', 'Lumus US/CR']),
                   (1831, 'Keflavik', ['P3 US/RCN*2', 'P3 NE/RCN']),
                   (3532, 'Wick', ['TOR UK/INT']),
                   (3733, 'Lossiemouth', ['CAN UK/EW']),
                   (3334, 'Stornoway', ['NIM UK/RCN']),
                   (4236, 'Upper Heyford', ['F111 US/INT'])],
            carrier=[('Rsvlt', ['F14 US/INT*2', 'F18 US/INT*2', 'A6 US/ATK', 'E2 US/AEW', 'EA6 US/EW', 'S3 US/RCN']),
                     ('Invcl', ['HAR UK/INT', 'SKG UK/AEW'])],
            free=[group(3, 'Any sea hex in the Labrador Sea Zone', 'sea',
                        ['Rsvlt US/CV', 'Vrgna US/CG', 'SClna US/CG', 'Msbgr US/DD', 'Cnoly US/DD', 'Luce US/DD',
                         '~Cmden US/CS'], zones=[LABRADOR]),
                  group(4, 'Any sea hex in the British Isles, Norwegian Sea, North Atlantic, or Iceland Zone', 'sea',
                        ['Invcl UK/CV', 'Glsgw UK/DD', 'Lvrpl UK/DD', 'Shfld UK/FF', 'Andrm UK/FF', 'Nrflk UK/FF'],
                        zones=[BRITISH, NORWEGIAN, ATLANTIC, ICELAND])]
                 + subs(NOT_BARENTS, 'sea+drift', ['Tunny US/SN', 'Sprtn UK/SN'], except_=[BARENTS])
                 + subs('Any sea or drift ice hexes except in the Barents Sea, Norwegian Sea, Greenland Sea, and '
                        'Svalbard Zones', 'sea+drift', ['Pogy US/SN', 'Talnt UK/SN'],
                        except_=[BARENTS, NORWEGIAN, GREENLAND, SVALBARD])
                 + subs(NEAR_TROMSO, 'sea+drift', ['Kaura NO/SS'], near=(3311, 6, 'any'))
                 + subs('Any sea hex in the Labrador Sea Zone', 'sea', ['Phenx US/SN'], zones=[LABRADOR]),
            para=(3, '2/RCR, 2/22, 3/22'), reinforcement=15),
        'High': dict(
            rigid=[(3311, 'Tromso', ['Oslo NO/FF', 'PCS3 NO/PC', 'Stadt NO/SS']),
                   (3736, 'Holy Loch/Faslane', ['Bdswd UK/FF', 'Boxer UK/FF', 'Cmbia UK/FF', 'Nrlnd UK/AA',
                                                'SLnct UK/AA', '~FGrge UK/AM', '~Baylf UK/TK']),
                   (741, None, ['Tripe US/FF']),
                   (142, None, ['Davis US/FF', 'Sides US/FF', 'Altar US/CR', 'Pllux US/CR']),
                   (1342, None, ['Scott US/DD', 'Sgnay CA/FF', 'Npgon CA/FF', 'Eagle US/CR', 'TClba US/CR',
                                 'Hauge US/CR', 'Buyer US/CR']),
                   (3516, 'Bodo', ['F16 NO/INT']),
                   (1831, 'Keflavik', ['P3 US/RCN']),
                   (3833, 'Leuchars', ['PHN UK/INT']),
                   (3334, 'Stornoway', ['NIM UK/RCN']),
                   (4236, 'Upper Heyford', ['F15 US/INT'])],
            carrier=[('CrSea', ['F18 US/INT*4', 'A6 US/ATK', 'E2 US/AEW'])],
            free=[group(5, 'Any sea or drift ice hex within the Labrador Sea, North Atlantic, or Iceland Zone',
                        'sea+drift', ['CrSea US/CV', 'BHill US/CG', 'Leahy US/CG', 'Byrd US/DD', 'Gdbor US/DD',
                                      'Rdgrs US/DD', '~Mlwke US/CS'], zones=[LABRADOR, ATLANTIC, ICELAND]),
                  group(6, 'Any sea hex in the British Isles or North Atlantic Zone', 'sea',
                        ['DeRuy NE/DD', 'PHein NE/FF', 'VGaln NE/FF', 'BTres NE/FF'], zones=[BRITISH, ATLANTIC]),
                  group(7, 'Any sea or drift ice hex in the Labrador Sea, North Atlantic, or Iceland Zone', 'sea+drift',
                        ['Stein US/FF', 'Clark US/FF', 'Carr US/FF', 'IJima US/AA', 'Gntwn US/AA', 'Alamo US/AA',
                         'Nwprt US/AA'], zones=[LABRADOR, ATLANTIC, ICELAND]),
                  group(8, 'Any sea hex in the British Isles or Norwegian Sea Zone', 'sea',
                        ['Brmhm UK/DD', 'Brstl UK/DD'], zones=[BRITISH, NORWEGIAN])]
                 + subs(NOT_BARENTS, 'sea+drift', ['Olypa US/SN', 'Suprb UK/SN'], except_=[BARENTS])
                 + subs('Any sea or drift ice hexes in the Barents Sea, Greenland Sea, Norwegian Sea, and Iceland Zones',
                        'sea+drift', ['Jack US/SN', 'Wrspt UK/SN'], zones=[BARENTS, GREENLAND, NORWEGIAN, ICELAND])
                 + subs(NEAR_TROMSO, 'sea+drift', ['Kunna NO/SS'], near=(3311, 6, 'any'))
                 + subs('Any sea or drift ice hex within the Labrador Sea, North Atlantic, or Iceland Zone',
                        'sea+drift', ['Grotn US/SN'], zones=[LABRADOR, ATLANTIC, ICELAND]),
            para=(3, '4/325, 2/PR, 3/PR'), reinforcement=31),
    },
    'Soviet': {
        'Low': dict(
            rigid=[(4503, "Arkhangel'sk", ['Bshky FF', 'Mnshk FF', 'Irbit CR', 'Yauza CR', 'Ldnev CR', 'Ufa CR']),
                   (3605, 'Pechenga', ['Sdrzy DD', 'Dzhsk FF', '~Venta AM', '~Chlkn CS', '~Koida TK', '~Klykn ST']),
                   (3805, 'Murmansk', ['Baku CV', 'Kursk CG', 'Svtpl CG', 'Otchy DD', 'Strny DD', 'Gori FF',
                                       'Bsmny FF', 'Orlvy FF', 'Pchor AA', 'Obsky AA', 'Cshky AA']),
                   (3705, 'Polyarnyy', ['M25 INT', 'S24 INT']),
                   (3806, 'Kilpyavr', ['T16C ATK', 'T16G ATK', 'S27 INT', 'T16E EW']),
                   (4006, 'Monchegorsk', ['T95D RCN', 'T16D RCN', 'T95F RCN', 'B12 RCN', 'I38 RCN'])],
            carrier=[('Baku', ['Y36 INT']), ('Kiev', ['Y36 INT'])],
            free=[group(1, 'Any sea or drift ice hex in the Barents Sea, Norwegian Sea, or Greenland Sea Zone',
                        'sea+drift', ['Kiev CV', 'Frnze CG', 'Tula CG', 'Tmshk CG', 'Udloy DD', 'Osmtr DD'],
                        zones=[BARENTS, NORWEGIAN, GREENLAND])]
                 + subs('Any sea, drift ice, or coastal hexes in the Barents Sea Zone', 'sea+drift+coast',
                        ['Ukrna SB', 'Vlgda SB', 'Krlsk SB', 'PPslv SN', 'FKzlv SN', 'VFgnr SN', 'VChkv SN'],
                        zones=[BARENTS])
                 + subs('Any sea or drift ice hexes in the Norwegian Sea, Svalbard, Greenland Sea, and Iceland Zones',
                        'sea+drift', ['CCher SS', 'Volga SN', 'ABlgn SN'],
                        zones=[NORWEGIAN, SVALBARD, GREENLAND, ICELAND])
                 + subs('Any sea hexes in the Labrador Sea, North Atlantic, and British Isles Zones', 'sea',
                        ['YGagr SN', 'Dnepr SN', 'FDzhr SN', 'Chsky SS'], zones=[LABRADOR, ATLANTIC, BRITISH]),
            para=(9, '1/234, 2/234, 3/234, 1/237, 2/237, 3/237, 1/239, 2/239, 3/239'), reinforcement=0),
        'Moderate': dict(
            rigid=[(4503, "Arkhangel'sk", ['Silny FF']),
                   (3605, 'Pechenga', ['Gnvny DD', '~Gsnov CS', '~Ilim TK']),
                   (3805, 'Murmansk', ['Grval FF', 'Beloy AA']),
                   (3705, 'Polyarnyy', ['M31 INT']),
                   (3905, 'Kildenstroy', ['T16D RCN', 'B12 RCN', 'I38 RCN']),
                   (3906, 'Olenogorsk', ['T26 ATK', 'T16C ATK', 'M29 INT'])],
            carrier=[],
            free=[group(2, 'Any sea or drift ice hex in the Barents Sea, Greenland Sea, Norwegian Sea, British Isles, '
                           'or Iceland Zone', 'sea+drift', ['Nkylv CG', 'Ottuk DD', 'Vslyv DD', 'Sprnv DD'],
                        zones=[BARENTS, GREENLAND, NORWEGIAN, BRITISH, ICELAND])]
                 + subs('Any sea, drift ice, or coastal hexes in the Barents Sea Zone', 'sea+drift+coast',
                        ['Dnsky SB', 'Klsky SB', 'IKnev SN', 'MKaln SN'], zones=[BARENTS])
                 + subs('Any sea or drift ice hexes in the Norwegian Sea, Greenland Sea, Svalbard, and Iceland Zones',
                        'sea+drift', ['Lnsky SN', 'Kvsky SS', 'SGrch SS'], zones=[NORWEGIAN, GREENLAND, SVALBARD, ICELAND])
                 + subs('Any sea hexes in the Labrador Sea, North Atlantic, or British Isles Zones', 'sea',
                        ['Oka SN', 'Amur SN'], zones=[LABRADOR, ATLANTIC, BRITISH]),
            para=(3, '1/393, 2/393, 3/393'), reinforcement=9),
        'High': dict(
            rigid=[(3805, 'Murmansk', ['Nktmy FF', 'Krsky AA', 'T26 ATK', 'T16G ATK', 'M23 INT', 'T16E EW']),
                   (3705, 'Polyarnyy', ['M25 INT']),
                   (3905, 'Kildenstroy', ['T95F RCN', 'T16D RCN', 'B12 RCN'])],
            carrier=[],
            free=[group(3, 'Any sea or drift ice hex in the Barents Sea Zone', 'sea+drift',
                        ['Zozly CG', 'Vryag CG', 'Krsdt CG', 'Nkhmv CG', 'KKrym DD', 'Ukrny DD', 'Svrpy FF', 'Grzin FF',
                         '~Rybkv AM', '~Vdyev ST'], zones=[BARENTS])]
                 + subs('Any sea, drift ice, or coastal hexes in the Barents Sea Zone', 'sea+drift+coast',
                        ['Ksngv SB', 'Klmya SB', 'Desna SN'], zones=[BARENTS])
                 + subs('Any sea or drift ice hexes in the Norwegian Sea, Greenland Sea, Svalbard, and Iceland Zones',
                        'sea+drift', ['Lena SN', 'MTsky SS'], zones=[NORWEGIAN, GREENLAND, SVALBARD, ICELAND])
                 + subs('Any sea hexes in the Labrador Sea, North Atlantic, and British Isles Zones', 'sea',
                        ['Don SN', 'Mgnit SS'], zones=[LABRADOR, ATLANTIC, BRITISH]),
            para=(3, '1/688, 2/688, 3/688'), reinforcement=17),
    },
}

# "Bringing in the French" (The General Vol. 25 No. 1, Joseph Balkoski, p. 24 and 33): added to the cards' deployment
# when the game uses the map with the Biscay Zone. The article numbers hexes on its own add-on map, so places are
# given by name (its Brest 2206, Cherbourg 2203, Portsmouth 2202, Devonport 2004, St. Mawgen 2005, Lann-Bihoue 2406),
# found on the joined map. Counters by their palette names (the expansion's own, not resolved from the base set).
# Its NATO Reinforcements (Add to Box 3, 6, 11, 19, 24, 27, and 11 again for the High units, a likely misprint) wait
# for the Reinforcement rules (26.0), not yet in the module.
FRENCH = {
    'NATO': {
        'Low': dict(
            rigid=[('Lann-Bihoue', ['RCN ATL', 'RCN ATL']), ('St Mawgen', ['RCN NIM', 'RCN NIM'])],
            free=[dict(kind='group', title='Surface Group 3 (French)', where='Any sea hex within six hexes of Brest',
                       terrain='sea', zones=None, except_=None, near=('Brest', 6, 'any'),
                       units=['CG CLBRT', 'DD JBART', 'DD DUQNE', 'DD PQUET', 'FF DORVS', 'FF INVLE'])]
                 + [dict(kind='sub', title=u, where='Any hex in the Biscay Zone', terrain='sea+drift+coast',
                         zones=['Biscay Zone'], except_=None, near=None, units=[u]) for u in ['SN SAPHR', 'SS LPRYA']]),
        'Moderate': dict(
            rigid=[('Cherbourg', ['DD VIENE', 'DD DGRSE', 'FF DCING', 'FF BOUAN']), ('Brest', ['SN CASAB']),
                   ('Lann-Bihoue', ['RCN ATL'])],
            free=[]),
        'High': dict(
            rigid=[('Cherbourg', ['CG JDARC', 'DD PRMGT', 'FF MLHER']), ('Brest', ['SS PSYCH']), ('Lann-Bihoue', ['RCN ATL']),
                   ('Devonport', ['FF AVNGR', 'FF CHARY']), ('Portsmouth', ['DD GLSTR', 'FF BRAVE'])],
            free=[]),
    },
    'Soviet': {
        'Low': dict(rigid=[], free=[dict(kind='sub', title=u, where='Any hex in the Biscay, North Atlantic, or British Isles '
                                         'Zones', terrain='sea+drift+coast', zones=['Biscay Zone', ATLANTIC, BRITISH],
                                         except_=None, near=None, units=[u])
                                    for u in ['SN GVROV', 'SN POPOV', 'SS LIVNY', 'SS SEVRS', 'SS ULVSK', 'SS YLETS']]),
    },
}

# the card's spelling -> the counter's, beyond scenarios.SPELLING
SPELLING = {'VSLYV': 'VSYLV', 'EVTSN': 'EVSTN', 'GDBOR': 'GBDOR', 'KLYKN': 'KLKYN', 'NKYLV': 'NKLYV'}
TYPE_NOTES = []
CARRIER = {'Iltrs': 'Illustrious (UK) Carrier Display', 'Invcl': 'Invincible (UK) Carrier Display',
           'Rsvlt': 'Roosevelt (US) Carrier Display', 'CrSea': 'Coral Sea (US) Carrier Display',
           'Kiev': 'Kiev Carrier Display', 'Baku': 'Baku Carrier Display'}


def units(tokens, pieces):
    """[(counter name, side, replenishment unit?)] for the card's tokens."""
    import scenarios
    out = []
    for t in tokens:
        repl = t.startswith('~')
        tok, _, k = t.lstrip('~').partition('*')
        name, kind = tok.split(' ')
        key = name.upper().replace('-', '')
        tok = SPELLING.get(key, key).capitalize() + ' ' + kind
        try:
            counter = scenarios.resolve(tok, pieces)
        except SystemExit:
            # the card's type differs from the counter's (e.g. Gnvny "DD" on the card, a FF counter): the name decides
            hits = [p['name'] for p in pieces if not p.get('expansion') and p['name'].split(' ')[-1] == SPELLING.get(key, key)
                    and (p['side'] == 'Soviet') == ('/' not in kind)
                    and (kind.split('/')[0] in ('US',) and len(p['name'].split(' ')) == 2
                         or '/' not in kind or p['name'].startswith(kind.split('/')[0] + ' '))]
            if len(hits) != 1:
                raise
            counter = hits[0]
            TYPE_NOTES.append(f'{t}: the counter is {counter}')
        side = next(p['side'] for p in pieces if p['name'] == counter and not p.get('expansion'))
        out += [(counter, side, repl)] * (int(k) if k else 1)
    return out


def lines(L):
    """deploy.txt for fleet.Deploy (tab separated):
    R side level x y place|zone name repl     a rigid unit (place: the base, or the zone of a hex with no base)
    F side level id kind title where terrain zones except near names                a free set-up item
       (zones/except: comma separated; near: key,n,sea|any (internal hex key col*1000+row); names: name/repl;...)
    P side level count units reinforcement-box"""
    out = []
    for side, levels in DEPLOYMENT.items():
        for level, d in levels.items():
            for hexno, place, toks in d['rigid']:
                c, r = L.printed_hex(hexno)
                x, y = L.hex_centre(c, r)
                where = place or L.ZONES.get((c, r), 'map margin')
                for name, s, repl in units(toks, L.PIECES):
                    out.append('\t'.join(['R', side, level, str(round(x)), str(round(y)), where, name, '1' if repl else '0']))
            for carrier, toks in d['carrier']:
                disp = CARRIER[carrier]
                hexes = [h for h, n in L.DISPLAYS.items() if n == disp]
                pts = [L.hex_centre(*h) for h in hexes]
                x, y = sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts)
                for name, s, repl in units(toks, L.PIECES):
                    out.append('\t'.join(['R', side, level, str(round(x)), str(round(y)), 'the ' + disp, name, '0']))
            for i, f in enumerate(d['free']):
                near = ''
                if f['near']:
                    c, r = L.printed_hex(f['near'][0])
                    near = f'{c * 1000 + r},{f["near"][1]},{f["near"][2]}'
                names = ';'.join(f'{n}/{1 if rp else 0}' for n, s, rp in units(f['units'], L.PIECES))
                out.append('\t'.join(['F', side, level, f'{side[0]}{level[0]}{i + 1}', f['kind'], f['title'], f['where'],
                                      f['terrain'], ','.join(f['zones'] or []), ','.join(f['except_'] or []), near, names]))
            out.append('\t'.join(['P', side, level, str(d['para'][0]), d['para'][1], str(d['reinforcement'])]))
    # the French article's additions, used with the Biscay map only (last column "french")
    import json
    t = json.load(open(os.path.join(HERE, 'terrain.json')))['french']['bases']
    where = {v['name']: tuple(map(int, k.split(','))) for k, v in t.items()}
    side_of = {p['name']: p['side'] for p in L.PIECES if p.get('expansion')}
    for side, levels in FRENCH.items():
        for level, d in levels.items():
            for place, names in d['rigid']:
                x, y = L.hex_centre(*where[place])
                for n in names:
                    assert side_of.get(n) == side, n
                    out.append('\t'.join(['R', side, level, str(round(x)), str(round(y)), place, n, '0', 'french']))
            for i, f in enumerate(d['free']):
                near = ''
                if f['near']:
                    c, r = where[f['near'][0]]
                    near = f'{c * 1000 + r},{f["near"][1]},{f["near"][2]}'
                for n in f['units']:
                    assert side_of.get(n) == side, n
                out.append('\t'.join(['F', side, level, f'{side[0]}{level[0]}F{i + 1}', f['kind'], f['title'], f['where'],
                                      f['terrain'], ','.join(f['zones'] or []), ','.join(f['except_'] or []), near,
                                      ';'.join(f'{n}/0' for n in f['units']), 'french']))
    return out
