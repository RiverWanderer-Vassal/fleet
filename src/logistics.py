"""Reads the Logistics Rosters (rule 20.1) from Mark's spreadsheet and writes src/logistics.json.

Usage: python3 src/logistics.py "<path>/2nd Fleet+French Exp Logistics Roster.xlsx"

The spreadsheet draws each roster box as a bordered cell (top, left or right); a unit's boxes are the bordered runs on its row, and the
section (Fuel, SSM, ASW...) is the column header above a run's first box. Marks beside a run: a star after an SSM run
(in-port replenishment only, 20.2), "N" after a run (nuclear, 21.1), "r/a" before a run (the second SSM type's or the
air SSM type's range/attack, 20.2, 20.4), "Unlimited" in the Fuel column (20.5). Each roster unit is matched to its
counter in src/pieces.json; MANUAL settles the few names the matcher cannot.
"""
import json, os, re, sys

import openpyxl

HERE = os.path.dirname(os.path.abspath(__file__))
STAR = "¨"   # the spreadsheet's Wingdings star

# roster name -> counter name, where the letters do not match by rule
MANUAL = {
    ("US", "Goldsborough"): "DD GBDOR",
    ("UK", "Gloucester"): "DD GLSTR",          # Bringing in the French: British counters without a UK prefix
    ("UK", "Brave"): "FF BRAVE",
    ("UK", "Avenger"): "FF AVNGR",
    ("UK", "Charybdis"): "FF CHARY",
    ("NE", "Evertsen"): "NE FF EVSTN",
    ("NE", "Kortenaer"): "NE FF KRNTR",
    ("NO", "PCS1"): "NO PC PCS1",
    ("NO", "PCS2"): "NO PC PCS2",
    ("NO", "PCS3"): "NO PC PCS3",
    ("UK", "Trafalgar"): "UK SN TFGLR",
    ("FR", "Casablanca"): "SN CASAB",          # the article's counters are SN; the roster says SS
    ("FR", "Saphir"): "SN SAPHR",
    ("SO", "Magnitogorskiy"): "SS MGNIT",
    ("SO", "L.A. Govorov"): "SN GVROV",
    ("SO", "M.M. Popov"): "SN POPOV",
    ("SO", "Nov. Severskiy"): "SS SEVRS",
    ("UK", "Blue Rover"): "UL TK BLRVR",       # the counter's own spelling
    ("UK", "Oina"): "UK TK OLNA",              # Olna, misspelt in the spreadsheet
    ("UK", "Illustrorious"): "UK CV ILTRS",
    ("UK", "Invincible"): "UK CV INVCL",
    ("US", "Theodore Roosevelt"): "CV RSVLT",
    ("US", "Coral Sea"): "CV CRSEA",
    ("US", "Independence"): "CV INDPN",
    ("US", "Henry Kaiser"): "TK KAISR",
    ("US", "Reuben James"): "FF JAMES",
    ("US", "Richard E. Byrd"): "DD BYRD",
    ("US", "Richard L. Page"): "FF PAGE",
    ("US", "Rodney M. Davis"): "FF DAVIS",
    ("US", "Albert David"): "FF DAVID",
    ("US", "John Rodgers"): "DD RDGRS",
    ("US", "Arleigh Burke"): "DD BURKE",
    ("US", "South Carolina"): "CG SCLNA",
    ("US", "Bunker Hill"): "CG BHILL",
    ("US", "Newport News"): "SN NPNWS",
    ("US", "La Jolla"): "SN LAJLA",
    ("SO", "Oktyabrskaya Revolutsiya"): "CL ORVDY",
    ("SO", "Krasnyy Krym"): "DD KKRYM",
    ("SO", "Komsomolets Ukrainyy"): "DD UKRNY",
    ("SO", "Admiral Nakhimov"): "CG NKHMV",
    ("SO", "Admiral Spiridonov"): "DD SPRNV",
    ("SO", "Admiral Zozulya"): "CG ZOZLY",
    ("SO", "Marshal Timoshenko"): "CG TMSHK",
    ("SO", "Marshal Vasil'yevsky"): "DD VSYLV",
    ("SO", "Anatoly Blagonravov"): "SN ABLGN",
    ("SO", "Constantin Chernenko"): "SS CCHER",
    ("SO", "Stepan Georgievich"): "SS SGRCH",
    ("SO", "Feliks Dzerzhinksky"): "SN FDZHR",
    ("SO", "Frol Kozlov"): "SN FKZLV",
    ("SO", "Ivan Konev"): "SN IKNEV",
    ("SO", "Vera Figner"): "SN VFGNR",
    ("SO", "Yuri Gagarin"): "SN YGAGR",
    ("SO", "Vasily Chuykov"): "SN VCHKV",
    ("SO", "Mikhail Kalinin"): "SN MKALN",
    ("SO", "Mikhail Tukhachevskiy"): "SS MTSKY",
    ("SO", "Pyotr Pospelov"): "SN PPSLV",
    ("SO", "Vologda"): "SN VOLGA",
    ("SO", "Cheshkaya Guba"): "CS CHLKN",
    ("SO", "Riyabakov"): "AM RYBKV",
    ("SO", "Vilyuy"): "AN VLYUY",
    ("SO", "Kolyshkin"): "ST KLKYN",
}
NAT_PREFIX = {"US": "", "SO": "", "FR": "", "UK": "UK ", "NO": "NO ", "CA": "CA ", "NE": "NE ", "WG": "WG "}


def bordered(c):
    """A roster box: a cell with a border on its top, left or right (the header row's cells have only a bottom one)."""
    return any(getattr(c.border, s) is not None and bool(getattr(c.border, s).style) for s in ('top', 'left', 'right'))


def parse_row(ws, r, heads):
    """The unit's sections: {section: [runs]}, each run {"n": boxes, "pre": mark or None, "post": [marks]}."""
    out, cur, pending = {}, None, None
    last = None
    for i in range(heads["start"], ws.max_column + 1):
        c = ws.cell(r, i)
        if bordered(c):
            if cur is None:
                sec = max((k for k in heads["cols"] if k <= i), default=None)
                cur = {"n": 0, "pre": pending, "post": []}
                pending = None
                out.setdefault(heads["cols"][sec], []).append(cur)
            cur["n"] += 1
        else:
            if cur is not None:
                last, cur = cur, None
            v = c.value
            if v is None:
                continue
            v = str(v).strip()
            if re.fullmatch(r"\d+/\d+", v):
                pending = v
            elif v == "Unlimited":
                out["Fuel"] = "unlimited"
            elif last is not None:
                last["post"].append("star" if v == STAR else v)
    return out


def counters():
    return [p for p in json.load(open(os.path.join(HERE, "pieces.json"))) if p["group"] in ("Surface", "Submarine")]


def letters(s):
    return re.sub(r"[^A-Z]", "", s.upper())


def subseq(a, b):
    it = iter(b)
    return all(ch in it for ch in a)


def match(nat, name, typ, short, pieces):
    key = (nat, name.rstrip("*"))
    if key in MANUAL:
        return MANUAL[key]
    want = NAT_PREFIX.get(nat, "") + typ + " "
    cands = [p["name"] for p in pieces if p["name"].startswith(want) and (nat in NAT_PREFIX and NAT_PREFIX[nat] or not re.match(r"^(UK|NO|CA|NE|WG|UL) ", p["name"]))]
    if short:
        for c in cands:
            if c.endswith(" " + short):
                return c
    n = letters(name.rstrip("*"))
    hits = [c for c in cands if c.split(" ")[-1][0] == n[0] and subseq(letters(c.split(" ")[-1]), n)]
    return hits[0] if len(hits) == 1 else None


def main(path):
    wb = openpyxl.load_workbook(path)
    pieces = counters()
    units, missing = {}, []
    for ws in wb:
        if "Air" in ws.title:
            continue
        cols, tcol = {}, None
        for i in range(1, ws.max_column + 1):
            v = ws.cell(3, i).value
            if v == "Type":
                tcol = i
            elif v and v not in ("Name", "Shortname"):
                cols[i] = {"SSM2": "SSM"}.get(v, v)
        heads = {"start": tcol + 1, "cols": cols}
        kind = ws.title.split(" ", 1)[1].lower()   # surface, submarine, carriers, replenishment
        for r in range(4, ws.max_row + 1):
            nat, name = ws.cell(r, 1).value, ws.cell(r, 2).value
            if not name or nat in ("*", STAR):
                continue
            typ = ws.cell(r, tcol).value
            short = ws.cell(r, 3).value if ws.cell(3, 3).value == "Shortname" else None
            secs = parse_row(ws, r, heads)
            u = {"roster": name.rstrip("*"), "nat": nat, "kind": {"carriers": "carrier"}.get(kind, kind.rstrip("s") if kind != "replenishment" else "replenishment"),
                 "type": typ}
            if name.endswith("*"):
                u["french"] = True
            fuel = secs.get("Fuel")
            if fuel == "unlimited":
                u["fuel"] = -1
            elif fuel:
                u["fuel"] = sum(x["n"] for x in fuel)
            for sec, key in (("ASW", "asw"), ("AAA", "aaa"), ("TORP", "torp"), ("BOMB", "bomb"), ("AP", "ap"), ("FP", "fp")):
                if secs.get(sec):
                    u[key] = sum(x["n"] for x in secs[sec])
                    if any("N" in x["post"] for x in secs[sec]):
                        u.setdefault("nuclear", []).append(key)
            if secs.get("SSM"):
                runs = secs["SSM"]
                first = [x for x in runs if x["pre"] is None]
                second = [x for x in runs if x["pre"] is not None]
                if first:
                    u["ssm"] = sum(x["n"] for x in first)
                    if any("star" in x["post"] for x in first):
                        u["ssmPort"] = True
                for x in second:
                    rng, att = x["pre"].split("/")
                    u["ssm2"] = {"n": x["n"], "range": int(rng), "attack": int(att), "port": "star" in x["post"]}
                if any("N" in x["post"] for x in runs):
                    u.setdefault("nuclear", []).append("ssm")
            if secs.get("AIR SSM"):
                kinds = []
                for x in secs["AIR SSM"]:
                    rng, att = (x["pre"] or "0/0").split("/")
                    kinds.append({"n": x["n"], "range": int(rng), "attack": int(att)})
                u["airssm"] = kinds
            c = match(nat, name, typ, short, pieces)
            if c is None:
                missing.append(f"{nat} {typ} {name}")
                continue
            if c in units:
                missing.append(f"{nat} {typ} {name} (again {c})")
                continue
            units[c] = u
    # air SSM types: Harpoon and Maverick on US carriers, Sea Eagle on British ones (20.4), by their values
    for c, u in units.items():
        for k in u.get("airssm", []):
            k["name"] = ("Sea Eagle" if u["nat"] == "UK" else "Harpoon") if k["range"] == 2 else "Maverick"
    out = {"_source": "Logistics Rosters (20.1), read by src/logistics.py from Mark's spreadsheet "
                      "\"2nd Fleet+French Exp Logistics Roster.xlsx\" (base game and Bringing in the French)",
           "_fields": "fuel boxes (-1 unlimited, absent none), ssm (ssmPort: in-port replenishment only), ssm2 (second SSM "
                      "type: boxes, range, attack, port), asw, aaa, torp, bomb, airssm (carriers' air SSM types), ap, fp "
                      "(replenishment units), nuclear (box types marked N)",
           "units": units}
    json.dump(out, open(os.path.join(HERE, "logistics.json"), "w"), indent=1, ensure_ascii=False)
    print(len(units), "units")
    for m in missing:
        print("NOT MATCHED:", m)
    named = set(units)
    for p in counters():
        if p["name"] not in named and not re.match(r"^(UK |NO |CA |NE |WG |UL )?(AA|CR|SB) ", p["name"]):
            print("NO ROSTER:", p["name"])


if __name__ == "__main__":
    main(sys.argv[1])
