# Fleet Series: handover

Status on 2026-12-04:
- **Version:** v0.2.1 (`module.json`). Latest .vmod: `dist/` after `ART_DIR=art-private ./build.sh`; delivered copy:
  iCloud Drive/Claude Vassal Development/2nd Fleet/Fleet Series.vmod with its stub; no release copy yet.
- **Source art:** the 2nd Fleet v2.0b module's pictures (map.gif, SA-NATO.gif, SA-SOV.gif, 637 counter GIFs) and
  the rule book scan, byte for byte, in the project's files at `2ndfleet/art-private` (copy it to `art-private/`
  in the clone). All gathered Fleet assets: iCloud "Claude Vassal Development/2nd Fleet/Fleet series assets"
  (INVENTORY.md, MANIFEST.tsv); the 2nd Fleet subset in the project's files at `2ndfleet/art-original`.
- **Rule book text:** OCR of the 64-page scan in the project's files at `2ndfleet/rules-text` (tesseract; check
  the scan for anything that matters).

## Decisions and rulings
- 2026-12-04: one series module, 2nd Fleet first (Mark, decision card).
- 2026-12-04: the original 2nd Fleet map (Mark, decision card), not Serrano's redraw in the Fleets DJ module,
  whose zones and coast differ (made for 2nd Fleet II). Counters from 2nd Fleet v2.0b: the DJ ones carry 5th Fleet
  values, and the "Upgraded" ones in 2nd Fleet Upgrade + Expansion are not the boxed game's.
- 2026-12-04: when the rules engine comes, refuse illegal actions at the earliest point they can still be fixed,
  never leave a dead end; one legality test for bar, keys, drags and menus; three undos (last action,
  activation, phase). From the Waterloo 200 review (coordinator).
- Rule 2.1: the die is a d10 read 0 to 9; 0 is even.

## Module
- **Map "2nd Fleet"** (map.gif, 5120 x 5940 px). Hex grid: flat-topped columns, dx 96, dy 109, hex 0000 centred
  at (64, 0), odd columns half a hex lower; hex numbers CCRR as printed in the rule book (hidden). A Zoned Grid
  names every place: 282 display boxes (NATO and Soviet Task Force Displays TF1-TF8 boxes 1-12, CAP Displays
  On CAP / Return to Base, eight Carrier Displays, Game Turn 1-36 with AM/PM/Night, Time of Year, Soviet
  Strategy Track, Armistice Track, Actions), then the eight sea zones of rule 7.0 (Svalbard, Barents Sea,
  Greenland Sea, Norwegian Sea, Iceland, British Isles, Labrador Sea, North Atlantic; land hexes belong to the
  zone of most of their neighbours), then "the map margin". Zones are outlines of their hexes
  (`layout.outline`); the hex lists are `src/zones.json` and `src/displays.json` (how they were found:
  `src/mapdata/README.md`).
- **NATO and Soviet Strategic Air Displays**: one window each, named as one place (no boxes yet).
- **Counters** (palette "Counters", Alt+C): 324 entries from 2nd Fleet v2.0b (`src/pieces.json`): NATO and Soviet
  Surface, Submarine, Air, CAP, Task Forces and Markers; Game markers (turn, time of year, damage...).
  Ctrl+F flips (two faces) or steps (Marines, Damage); Ctrl+D removes (a trigger: report, then delete). All
  logged; moves logged by the map as zone or box names.
- **Toolbar**: Turn (Game Turn and the phases A-Q of rule 3.0), d10 (Alt+D), Strategic Air buttons, Notes.
- **Help**: How to use this module; the rule book scan (only when ART_DIR has it).

## Tests
- `Check`: 324 palette entries; the grid snaps hex centres in odd and even columns; 13 places named right (each
  zone, display boxes, the margin); flip and flip back, a Marine step, removal, each logged with its place.

## Open items
- Hidden information: Task Forces and the Strategic Air Displays are open (the v2.0b module hid pieces by side).
- Strategic Air Display boxes (per zone: Recon, Int, Tac Co-ord, Mine, Return to Base...) as named regions.
- Scenarios: the 10 v2.0b saves (and PL Low/Moderate/High) are set-ups to rebuild as predefined setups.
- Counter mix: the boxed game has 2 x 192 counters and 260 markers; v2.0b has 324 palette entries. Check against
  the counter manifest in the rule book.
- The rules engine (sequence of play, detection, combat), designed to the enforcement decision above.
- "Bringing in the French" expansion; then 3rd, 5th, 6th and 7th Fleet.
- Who made the v2.0b module art: not named in the module; credit them if found.
