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
