# How zones.json and displays.json were made (2026-12-04)

Run once from a folder holding the 2nd Fleet v2.0b module unpacked as `m_2ndFleetv20b/` (needs numpy, scipy,
Pillow); not part of the build. In order:
1. `zones.py`: the hex centres, and hex edges drawn as a thick black zone border (`zones_raw.json`).
2. `zones3.py`: the map picture split into regions by its thick black lines (zone borders and coasts; the red
   line is taken as black where it crosses a border), land and grey left out (`comp.json`).
3. `zones4.py`: hexes joined into zones where neither 1 nor 2 separates them; the display areas dropped (`comp2.json`).
4. `zones5.py`: the eight zones named from a seed point each; land hexes take the zone of most of their
   neighbours (`zones_final.json`, copied to `src/zones.json`).
5. `disp.py`: the display boxes, from an origin hex and steps for each display (`src/displays.json`).
Each step drew a check picture; the results were checked by eye against the map.

## "Bringing in the French" (`src/zones_french.json`, `map-french.png`)
From the 2nd Fleet Upgrade + Expansion v1.6 module's `Expansion Map.png` (same size and hex grid as map.gif):
6. `french_zones.py "<Expansion Map.png>" 3`: the Biscay Zone, a flood from a seed in the Bay of Biscay over hexes
   not divided by a thick black line (`biscay_sea.json`), the hex colours (`cols.json`) and the zone borders south
   of the displays (`edges.json`).
7. `french_map.py map.gif "<Expansion Map.png>" map-french.png zones_french.json`: the base zones kept, the Biscay
   hexes, the new hexes by the zone of their neighbours (not across a border line); the picture is map.gif with the
   Biscay and new hexes (and the two French place names that run onto the margin) pasted from the expansion map,
   saved as lossless PNG. Checked by eye (`check.png`).
