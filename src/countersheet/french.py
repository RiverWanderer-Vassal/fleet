#!/usr/bin/env python3
"""The "Bringing in the French" counters, cut from the vector redraw of The General's counter sheet.

Usage: french.py "<_2fleetGeneral counters.pdf>" <out dir>
The PDF (Adobe Illustrator, 2014; in the project's files at 2ndfleet/art-original/2nd Fleet/Rules and documents)
holds the article's 32 counters, fronts and damaged backs, as vector art. It is drawn at 150 dpi (each counter
281 px), cut out, kept at that size as <name>-281.png, and resampled once (Lanczos) to the module's 75 px
counter size as <name>.png / <name> Dam.png. Not part of the build: the PNGs go in ART_DIR.
"""
import os
import subprocess
import sys
import tempfile

from PIL import Image

Image.MAX_IMAGE_PIXELS = None
PITCH, INSET, SIZE, TOP, LEFT = 375, 47, 281, 525, 863   # the sheet's grid at 150 dpi
# the sheet, row by row (8 counters a row): fronts in rows 0-3, backs in rows 4-7 (mirrored for printing)
ROWS = [
    'FR CLBRT', 'FR JDARC', 'FR JBART', 'FR VIENE', 'FR PRMGT', 'FR PQUET', 'FR DGRSE', 'FR DUQNE',
    'FR DORVS', 'FR INVLE', 'FR DCING', 'FR BOUAN', 'FR MLHER', 'FR PSYCH', 'FR LPRYA', 'FR SAPHR',
    'FR CASAB', 'FR ATL', 'FR ATL', 'FR ATL', 'UK GLSTR', 'UK BRAVE', 'UK AVNGR', 'UK CHARY',
    'UK NIM', 'UK NIM', 'SO GVROV', 'SO POPOV', 'SO LIVNY', 'SO SEVRS', 'SO ULVSK', 'SO YLETS',
    'FR DUQNE', 'FR DGRSE', 'FR PQUET', 'FR PRMGT', 'FR VIENE', 'FR JBART', 'FR JDARC', 'FR CLBRT',
    'FR SAPHR', 'FR LPRYA', 'FR PSYCH', 'FR MLHER', 'FR BOUAN', 'FR DCING', 'FR INVLE', 'FR DORVS',
    'UK CHARY', 'UK AVNGR', 'UK BRAVE', 'UK GLSTR', 'FR ATL', 'FR ATL', 'FR ATL', 'FR CASAB',
    'SO YLETS', 'SO ULVSK', 'SO SEVRS', 'SO LIVNY', 'SO POPOV', 'SO GVROV', 'UK NIM', 'UK NIM',
]


def main(pdf, out):
    os.makedirs(out, exist_ok=True)
    with tempfile.TemporaryDirectory() as t:
        subprocess.run(['pdftoppm', '-r', '150', '-png', pdf, os.path.join(t, 's')], check=True)
        sheet = Image.open(os.path.join(t, 's-1.png')).convert('RGB')
    seen = set()
    for i, name in enumerate(ROWS):
        back = i >= 32
        key = name + (' Dam' if back else '')
        if key in seen:
            continue
        seen.add(key)
        r, c = divmod(i, 8)
        x, y = LEFT + c * PITCH + INSET, TOP + r * PITCH + INSET
        img = sheet.crop((x, y, x + SIZE, y + SIZE))
        img.save(os.path.join(out, f'{key}-281.png'))
        img.resize((75, 75), Image.LANCZOS).save(os.path.join(out, f'{key}.png'))
    print(f'{len(seen)} pictures in {out}')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
