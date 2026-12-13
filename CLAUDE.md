# Fleet Series Vassal module: notes for Claude

Generated-from-source Vassal module, made from the core template. Read first:
- `docs/core-rules.md`: the rules for every module (building, logs, player text, art, delivery, workflow).
  A core file: to change a rule, change it in the core repo and sync.
- `README.md`: layout, build and tests. `docs/handover.md`: current state and decisions (keep it up to date
  at the end of each piece of work). `docs/copyright.md`: rights.

## Core files and game files
Files listed in `core-files.txt` come from the core repo (`core` in `module.json`); `.core-version` says
which core commit they match. Don't edit them here: change them in core (the core thread), then run
`tools/sync-core.sh` in this repo, rebuild, and open a pull request. Everything else is this game's.
`tools/sync-core.sh --check` says whether this repo is behind core; run it at the start of a thread.

## This game
- One series module, 2nd Fleet first (Mark, 2026-12-04); then 3rd, 5th, 6th and 7th Fleet.
- Rules source: 2nd Fleet rule book (Victory Games, 1986), a 64-page scan with no text layer; the OCR text is in
  the project's files at 2ndfleet/rules-text. Cite the rule number in every "Rules check" line and code comment.
  The rule book beats Mark's suggestions; tell him when they differ.
- Map: the original 2nd Fleet map (Mark, 2026-12-04), as redrawn in the 2nd Fleet v2.0b module; not Serrano's
  map from the Fleets DJ module (different zones, made for 2nd Fleet II). Counters: the v2.0b set (the DJ ones carry
  5th Fleet values).
- Art: `./build.sh` fetches the publisher art from the private repo RiverWanderer-Vassal/art-victory-games
  (`2nd-fleet/art`, `"art"` in module.json; core 26114d7) into ~/.cache/vassal-module-art; `tools/get-art.sh`
  updates it. ART_DIR or a gitignored art-private/ still win when present. Without any, placeholders of the same size.
- The rule book scan goes in the .vmod only with `RULE_BOOK=1 ./build.sh`, for Mark's own iCloud copies; never in a
  release or anything a tester gets (core-rules "About, Start Screen and Privacy").
- Hexes: flat-topped columns, numbered CCRR as printed (Jan Mayen 2119, Longyearbyen 2106); hex numbers are for
  Mark and the code only. Places in player text are the eight sea zones and the display boxes
  (`src/zones.json`, `src/displays.json`, found from the map picture; see docs/handover.md).
- Enforcement (when the rules engine comes): refuse an illegal action at the earliest point the player can
  still fix it, never leave a dead end; one legality test shared by the bar, the keys, drags and menus; undo for
  the last action, the activation and the phase (coordinator, 2026-12-04, from the Waterloo 200 review).
