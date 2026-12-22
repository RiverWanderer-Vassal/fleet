# Fleet Series: handover

Status on 2026-12-08:
- **Version:** v0.10.23 (not delivered yet: core 22c974d, vassal-base v0.22.0, Tools > Anyone up for a game? (vbase.room.AskForGame, uses fleet.Room's label "2nd Fleet: <Scenario>" and sides NATO/Soviet), Privacy date 22 December 2026; delivered v0.10.22 on 2026-12-20, which had core 296c247 (own gpid per PieceSlot: `x.slot_gpid()` in build.py's page_of; test-report logs refusal reported); v0.10.21: core 5bf8feb, vassal-base v0.15.0, the standard About (`fleet.GameAbout`, picture `about-window.png` from src/art.py, Hasbro notice with no policy link, no Find a copy, Privacy with all five features), rule book scan only with RULE_BOOK=1; core b8e0ae8, vassal-base v0.14.0, Fair Play needs Discord sign-in (Fleet starts no service games outside FairPlay, TurnBased and Sealed, so nothing of its own to handle); module/LICENSE.txt code line says LGPL 2.1; "Reusing this module" in README.md and module/LICENSE.txt; vassal-base v0.12.0, pending-moves badge (`PendingBadge.start(() -> "fleet")` in Welcome.addTo, stop in removeFrom), Discord options in the Tools menu, sealed Strategic Air allocation; delivered v0.10.13 on 2026-12-09) (`module.json`). Latest .vmod: `dist/` after `./build.sh` (art from the private repo art-victory-games, 2nd-fleet/art; checked identical to the old art-private set, 843 files, 2026-12-09); delivered copy:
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
- 2026-12-04: "Bringing in the French" (The General Vol. 25 No. 1, Joseph Balkoski) as a start-of-game option, base
  or base + French (Mark). Its map: map.gif with the expansion's new hexes and Biscay Zone pasted in (the
  expansion map of the 2nd Fleet Upgrade + Expansion v1.6 module is a cruder redraw; map.gif's detail kept).
  No base-game hex changes zone. Counters (v0.3.1): the article's own, cut by `src/countersheet/french.py` from the
  vector "_2fleetGeneral counters.pdf" (project files 2ndfleet/art-original/2nd Fleet/Rules and documents): 29
  palette entries (ATL x3 and NIM x2 on the sheet are one entry each), front and damaged side, 75 px (and the 281 px
  cuts kept in art-private). v0.3.0's flag-style " B.png" set from the v1.6 module was a later upgrade's, not the
  article's (other names: ADI, CBUN, CDUC...), and is gone.
- 2026-12-04: Mark on the counters: "horrible ... zero art, no soul", sure he had a set with ship graphics. Searched
  every gathered module (v2.0b, Upgrade + Expansion, v1.6, 2nd Fleet II, Fleets DJ, 6th Fleet II, Sixth Fleet 062)
  and FleetCountersSample.jpg: that sample (14 high-res counters with ship pictures, flags, star and hammer-and-sickle
  backgrounds) matches no module or file found; the base 2nd Fleet counters with ship silhouettes are only v2.0b's.
- 2026-12-04: Mark asked for the standard map buttons, no toolbar zoom buttons, then (same day) "my CCN UE standard
  map features, including the on map buttons". v0.3.0 has Vassal's own: Overview, Range (LOS thread, hexes),
  Hide counters, Save image, Inventory, Alt+click pointing (Flare), zoom on keys and wheel (Zoomer with blank
  buttons, which Vassal hides). The CCN UE on-map button column (as Waterloo 200's `Buttons`) is asked of the core
  thread as a shared component; use it once core has it.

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
- **Base or French**: every map has two boards, the base one and "... with the Biscay Zone" (map-french.png,
  SA-NATO-Biscay.gif, SA-SOV-Biscay.gif; zones `src/zones_french.json`, 9 zones). `fleet.GamePicker` (a BoardPicker)
  asks once on the main map at a new game and sets all three maps (`GamePicker.choose`); the others report
  finished. Plain Vassal (--plain) asks for each map. How the French map and zones were made: `src/mapdata/README.md`.
- **Counters** (palette "Counters", Alt+C): 352 entries; the 28 of the expansion in its own tab (`"expansion": "French"`
  in `src/pieces.json`). The base 339 entries (324 until v0.5.0, which added the 15 the first extraction missed) from 2nd Fleet v2.0b (`src/pieces.json`): NATO and Soviet
  Surface, Submarine, Air, CAP, Task Forces and Markers; Game markers (turn, time of year, damage...).
  Ctrl+F flips (two faces) or steps (Marines, Damage); Ctrl+D removes (a trigger: report, then delete). All
  logged; moves logged by the map as zone or box names.
- **Toolbar**: Turn (Game Turn and the phases A-Q of rule 3.0), d10 (Alt+D), Strategic Air buttons, Notes,
  Inventory (Alt+I). Map buttons (`furniture` in build.py): Overview (Alt+O, main map), Range (Alt+R, main map),
  Hide counters (Alt+H), Save image; Alt+click points (Flare); no zoom buttons.
- Every toolbar button has an icon (art.py draws them, `L.ICONS`): on Mark's Mac the text-only map buttons lost their
  first letter (v0.3.0; Linux/Metal draws them right, so the cause is the Mac look and feel). Keep icons on new buttons.
- `vmod.XML.leaf` takes `text` as the element's content: for a component whose attribute is `text` (Inventory),
  use `x.open(...)` and `x.close()` (the d10 read "2d6" in v0.3.0 because of it).
- **Vassal fix (core, to be removed)**: `Welcome.addTo` calls `vbase.vassalfix.VassalFix.install(null)` (vassal-base v0.1.0 via core c226b4b): one About
  where the system puts it (Mac app menu, else last in Help) and the module's own Mac Dock icon (v0.10.1, core aa41b4e; v0.10.2, core c546033; v0.10.5, core cf1b0b2: "Vassal fix:" lines in the errorLog;
  the Dock name by a self-restart through a named link, so `Welcome` is the first custom component in the buildFile
  and `if (VassalFix.install(null)) return;` is the first line of its addTo).
  About picture (and so the Dock icon): the 2nd Fleet box cover square (`art.box_about`, the Discord crop at the
  cover's own 792 px; the cover jpg in ART_DIR, publisher art, not in git), else the plain title card (v0.10.3).
  Remove the line with the core code once Vassal has Mark's PRs 15381 and 15385 (core-rules, "Vassal fixes").
- **Help**: How to use this module; the rule book scan (only when ART_DIR has it).

- **Undo and Redo** (core-rules "Undo and Redo", vbase.undo; Mark, 2026-12-09, v0.10.9): `fleet.Steps` records every
  rules step (Play.run's choices, RulesMover's checked moves and placements) with the KEPT properties before and after,
  the side that made it and whether it rolled. Undo = `quietUndo` + KEPT before (no chat line); Redo re-executes the
  step + KEPT after. Limit by `Undo.limit`: own steps, never past a roll, in a two-player game (`Play.heldBy` the other
  side); none in solitaire or one player holding both. Each computer keeps its own record, so `StepNo` (global
  property, bumped by every step, restored by its undo) tells whether anything happened since; unrecorded steps (the
  Advanced Game set-up in `Deploy`, the Logistics option) append `Steps.barrier()`. Buttons: `UndoRedo.pair()` on the
  main map's toolbar and its keys, installed at the first game start (`Welcome.setup`; at addTo the maps don't exist
  yet); Vassal's own toolbar Undo is taken over and its undo stack blocked. No Reset button yet. Hand moves on maps
  without RulesMover are not steps. Fleet makes no Swing buttons of its own (the card's are drawn), so ReadableButton
  is only in the pair.
- **Discord status** (core-rules "Discord status", vbase.discord; v0.10.10): `fleet.Discord` is the Host, started in
  `Welcome.addTo` after VassalFix: name "2nd Fleet", asset "2ndfleet" (the Discord pictures, PR 21; Mark uploads them to
  the shared Vassal app), details "2nd Fleet: Scenario N: title" or "Advanced Game" (global property `Scenario`, set by
  `Scenarios`), settingUp during the Advanced set-up or before the first phase, over after the last Game Turn, turn
  "Game Turn N (AM/PM/Night)". The option is on the "2nd Fleet" preferences tab (`View.TAB`). `Play.changed()` calls
  `DiscordStatus.changed()`. No bot in Fleet yet.
- **Fair Play dice** (core-rules "Fair Play dice", vbase.fair; v0.10.11): every die goes through `fleet.Dice.d10(what,
  rigged)` (Play's first-player roll, Detect, Combat, Cap, Attack, Deploy): the tests' rigged rolls first, else
  `FairPlay.roll(what + ", Game Turn N", 1, 10)` with faces 1-10 read as 0-9 (2.1). `Dice.take(log)` gives the step's
  roll commands (sent before the step's own, in Play.run and Deploy) and adds each roll's note to its log as a line of
  its own. `FairPlay.start` in `Welcome.addTo`: serviceModule "Fleet", label "2nd Fleet: <Scenario>", option on the 2nd
  Fleet tab. A rolling step is a reveal for Undo.
- **Turn-based play** (core-rules "Turn-based play", vbase.room; v0.10.12): `fleet.Room` is the TurnBased Host, started in
  `Welcome.addTo`: serviceModule "Fleet", sides NATO and Soviet, label "2nd Fleet: <Scenario>", turn "Game Turn N",
  awaiting = the side of the card's first one-sided choice, else the Action Phase's active player, else NATO (shared
  steps such as "Go on" in the other phases: either may press them on the card, but the room lets NATO's seat move
  then; revisit if it gets in the way). Discord's `turnBased()` returns `TurnBased.status()`. Fleet doesn't wrap
  `logOutput`.
- **Hidden hands** (core-rules "Hidden hands", vbase.hands; checked 2026-12-09): **none.** The 2nd Fleet rule book has
  no cards, chits held in hand or hidden draws; the Soviet strategy is placed openly on the Soviet Strategy Track
  (27.1).
- **Sealed Strategic Air allocation** (core-rules "Sealed choices", vbase.sealed; Mark, 2026-12-09: "Sealed option for
  strat air. As default"; v0.10.14): the Allocation Segment's secret assignments (Sequence of Play E.1, 7.1).
  `fleet.SealedAir` is the Sealed Host (started in `Welcome.addTo`, option on the 2nd Fleet tab). While a side hasn't
  sealed, `RulesMover` keeps its display drags on its own computer (returns a NullCommand; `Strat.allocSide` names the
  side; Steps cleared). The card's "Seal <side>'s strategic air missions" (action `sealAir`) seals
  id~zone~box~homeZone~homeWhere per unit; the last to seal opens its own in the same command, the other computer
  opens its own when the seal arrives (`Host.sealed`, invokeLater). `Host.opened` places the units in their boxes on
  every computer (not sent), merges their origins into `Strat` and logs them; a reveal (Steps cleared). Next segment
  waits (`SealedAir.holds`); `Room.awaiting` gives the side still to open. Sealing is on when `Sealed.wanted()` (vassal-base v0.8.1). Known gap: a save or Synchronize from a
  computer that has assigned but not opened shows its units (the real pieces move locally). The clean fix (multiplayer
  thread, 2026-12-09): hold the pending assignment in SealedAir's own state, not in getRestoreCommand, shown as ghosts
  on that side's display, and move the real pieces only in Host.opened. Not done yet; the two-computer flow is tested only in vbase (CheckSealed),
  Fleet's test forces sealing on one computer (`SealedAir.forTests`).

## Tests
- `Check`: 352 palette entries; picks the base boards (as the question does), the map buttons (zoom buttons
  hidden), the French boards (Biscay Zone, a new hex, a base zone, a French counter flipped), and the question
  itself on `GamePicker`; the grid snaps hex centres in odd and even columns; 13 places named right (each
  zone, display boxes, the margin); flip and flip back, a Marine step, removal, each logged with its place.

- 2026-12-07: Discord pictures (Mark: "do me some discord pngs for the fleet series", covers "from BGG").
  `src/discord_icon.py` makes 1024 x 1024 PNGs, keys `fleet` (the five covers) and `2ndfleet`, `3rdfleet`, `5thfleet`,
  `6thfleet`, `7thfleet` (title and ship from each box cover), only cropped and resized. Covers: BGG's main box-front
  image of each game (Sixth Fleet only 437 px wide there, so its PNG is upscaled). Out of git: project files
  `2ndfleet/discord/` (covers in `covers-bgg/`), iCloud `2nd Fleet/Discord/`. Mark uploads them to the shared "Vassal"
  Discord app. The module has no Discord status code yet (Waterloo 200's `DiscordStatus` is the model).

## Open items
- Hidden information: Task Forces are open (the v2.0b module hid pieces by side; the rule book has no hidden Task Forces). The Strategic Air Displays are sealed in the Allocation Segment between computers (v0.10.14).
- Strategic Air Display boxes (per zone: Recon, Int, Tac Co-ord, Mine, Return to Base...) as named regions.
- Scenarios: the 10 v2.0b saves (and PL Low/Moderate/High) are set-ups to rebuild as predefined setups.
- Counter mix: the boxed game has 2 x 192 counters and 260 markers; v2.0b has 339 palette entries. Check against
  the counter manifest in the rule book.
- The rules engine (sequence of play, detection, combat), designed to the enforcement decision above.
- The CCN UE on-map buttons from core (asked of the core thread, 2026-12-04).
- French rules not yet in code (all for the rules engine): Biscay on the Zone Table on 2, 5, 9; Command Failure
  and squalls/storms in Biscay; French and Dutch leave on a NATO Break-up on a later 6-9; Biscay bases invaded only
  at World War 3; no Soviet land-based strategic air missions in Biscay; the expansion's set-ups.
- "Compleat 2nd Fleet" (read 2026-12-06): a variant playing 2nd Fleet on the 3rd Fleet rules and tables, with
  special rules and variant rules; Mark asked for it as a rules variant.
- Then 3rd, 5th, 6th and 7th Fleet.
- Who made the v2.0b module art: not named in the module; credit them if found.

- 2026-12-05 (v0.4.0): Mark: "I'm still not seeing the board rendering and contorls like in CCN-ue and now waterloo
  200. fix that too." Core has no shared button column yet, so Waterloo 200's classes were ported (game code, not
  core): `FleetMap` (the main map, a Vassal Map: Flat, Standing perspective, Standing isometric; pref `Fleet_View`,
  camera `Fleet_Elevation`, tab "2nd Fleet"; `View`), `Tilt` (W200's camera, unchanged but the package), `Buttons`
  (zoom in/out, whole map, view in turn, Save Image, #comment line), `ZoomKeys` (no toolbar zoom buttons; the
  map's own wheel: plain pans, Shift across, Ctrl/Cmd zooms about the pointer, Alt raises the camera) and
  `LastMoved`. Our reading for a counter game: in the standing views counters lie flat on the tilted board with a
  card edge (`FleetMap.CARD` 9 map units), each stack a pile offset as in the flat view; a click on a counter maps
  to that counter's own point (`hitCounter`). The Strategic Air Displays stay plain Vassal maps. Checks: `views`
  in Check.java (each view: a board point returns, the top of a pile of three is found where drawn, the map
  draws; pictures out/view-N.png). If core later ships a shared button column, move to it.
- 2026-12-05 (v0.5.0): scenarios 1-9 (13.1-13.5, 15.1-15.4) as a new-game step (`fleet.Scenarios`, a
  GameSetupStep after the game question). Source: the rule book scan, pages 25-36 (read from the page pictures;
  the OCR drops lines). Data: `src/scenarios.py` (groups by deployment rule: `at` a printed hex or a carrier
  display, or `near`/`zones` + `how` together/any/spread + `clear`); `python3 src/scenarios.py
  art-private/map.gif` chooses the hexes (open sea from the map's colours, nearest the anchor) and writes
  `src/scenario_setups.json` (committed, so builds without art place the same); build.py writes `scenarios.txt`
  into the module with each group's place by name (`PLACES`) or zone. The v2.0b module's saved set-ups were only a
  cross-check: they break "not stacked" rules (13.2, 13.4) and put carrier aircraft on the Strategic Air
  Displays. Rule book misprint: 15.2 "3605: MURMANSK" (3605 is Pechenga): set at Murmansk 3805. Spellings that
  differ from the counters: `scenarios.SPELLING`. Choices made where the rule allows several: "airfields in
  Norway" = Bodo (F-16s, Nimrod) and Andoya (P-3s); "3720 or 3516" = Orland; "split as desired" = all at the
  first place named. "Dance of the Vampires" (the v2.0b module's scenario 10) is not in the rule book: left out.
  The Advanced Game's Preparedness Level set-ups (28.2) are not done yet.
- Found on the way (v0.5.0): even columns' printed hex numbers are one less than the row here (`layout.hex_number`,
  `printed_hex`; Check.hex): Kilpyavr 3806, Reykjavik 1830, Rosyth 3834 confirmed on the map picture. Geometry and
  zones were right; only the numbers for Mark and the code changed. And 15 v2.0b counters (the first PieceSlot of
  each list) were missing from `src/pieces.json`; added, with their pictures in art-private (and the project's copy).
- 2026-12-05 (v0.6.0): Mark: "Facilitating the sequence of play, movement and combat rules?" Step 1, the Sequence
  of Play: `fleet.Play` (state in global properties `Play` (encoded, see Play.State), `GameTurn`, `Phase`,
  `Level`, `Turns`; the custom build drops the TurnTracker) and `fleet.PlayPanel` (a card at the map's top left;
  Mark dislikes prompts in a top bar, so it is small, and a click on one's own unit offers the unit-type choice
  there). Phases by level from rule 3.0 (A, B, C, F Advanced; O Intermediate+; D, H, I, N and the Mine Segment are
  optional rules, off). Our readings: Introductory scenarios use the Basic Game, Intermediate scenarios the
  Intermediate rules (13.0, 15.0); "all Game Turns are day" there changes darkness only, so the AM strategic
  cycle and Night terminal cycle still run; a pass uses up a unit type (4.5 example). The module rolls the
  first-player die (the scan of Mark's rule book has "GM rolls all dice" pencilled in; the printed rule has the
  NATO player roll). Back is Undo (`fleet.Steps`, below). Tests: `sequence` in
  Check.java (Play.rigged sets the die; Play.lastLog holds the last step's log).
- 2026-12-05 (v0.7.0): movement (4.2 to 6.0). `fleet.RulesMover` (the main map's PieceMover) runs `fleet.Moves.after`
  on every drag; a refused move is undone, the reason goes on the card (`Moves.lastRefusal`) and in this player's chat.
  Activation state in global property `Moves` (segment key | units done | current activation | hexes left | full
  speed). Moves are steps for Undo (`fleet.Steps`). The
  card's "Done" refuses while a hex has more than 12 surface combat units (6.0). `Moves.reachFor` lights the reachable
  hexes on press (`FleetMap.reach`, drawn in every view). Tests: `movement` in Check.java (`Moves.drag(pieces,
  printed hex)` drags as a player).
  - Data: `src/movement.json`, each unit's Movement Allowance front/reverse, read from the counter pictures (the
    top-left number; 176 by a small OCR, 133 by eye) and checked against the project's data sheets (FLEET Orig
    Values.xlsx): 5 differ. The French FF INVLE, BOUAN and MLHER print 3 (sheet 4): the counters win. UK AM FGRGE
    and FAUST: the v2.0b counters print 2/2. The rule book's own picture of the FGRGE counter (page 4) prints 3/2,
    so FGRGE is 3/2; FAUST is not pictured, so it keeps its counter's 2/2 (v0.7.1; Mark, 2026-12-05: "Respect the
    counter values", unless the 2nd Fleet rule book itself says otherwise). `src/terrain.json` from `src/mapdata/terrain.py` (run on
    map.gif and map-french.png): each hex sea/coast/fiord (the map's purple)/land/pack (white beyond the limit of
    permanent ice), drift ice and ridges marked; all-land hexsides (the rule book's example 3720 to 3820 is one);
    the 39 bases (+7 on the French map) listed by hand from the symbols (flag = landing strip, plane = airfield,
    anchor = port; no port/airfield symbols on this redrawn map); the Norwegian coastal hexes (mainland coast and
    its islands, North Cape to south of Bergen; Svalbard, Jan Mayen and Pechenga left out: our reading of 5.2).
  - Readings: an air unit's drag must end on a friendly airfield (no attacks yet); carrier aircraft cannot leave
    their display until combat comes; a drag is a move that ends there (no ending on enemy units or bases, even
    with allowance left); full speed is taken when a submarine is dragged one hex beyond its allowance (logged);
    a Local Detection marker already on it is turned to Strategic. Drift ice counts as sea and ridges are ignored
    (Basic and Intermediate, 5.0 note); the Advanced Game's drift ice (16.2) is not checked yet. Outside the Action
    Phase, units cannot move hex to hex; moves to and from displays are free (Task Forces, CAP, reinforcements).
- 2026-12-05 (v0.7.2): Mark was stuck in scenario 1 with only Back on the card: his computer held the Soviet side,
  so `Play.may` hid NATO's choices. Now a side no other player holds (`Play.heldBy`, from the PlayerRoster) can be
  played from any computer, and the card says who it waits for (`Play.waitingFor`). Mark asked for click to move,
  one hex at a time when the route passes within detection range of the enemy: `FleetMap.mousePressed` moves the
  selected units to a clicked lit hex (`Moves.moveTo`); `Moves.Detection` holds the enemy's zones (9.1: 2 hexes round
  enemy surface units for a surface mover, 1 round enemy submarines, and only Limited zones for a submarine mover).
  A move of more than one hex must have a route with no detecting step (a step between two hexes of the same enemy
  hex's zone, or a Soviet surface unit entering `Terrain.detectCoast`); a one-hex step is always allowed and checked:
  Local marker on a surface unit; for a submarine a log line asks the players to check ASW 6 (ASW values not read
  yet: comes with combat). `Moves.carryMarkers` moves the side's Detection marker with a unit leaving its hex
  (surface: a copy if surface units stay, 9.3; submarine: only if no unit of its side stays, else a log line).
  Reach lighting: 3/4 = the next hexes where a step detects (red). Coasts for 9.2 in `src/terrain.json`
  `detect_coast` (terrain.py `mainland_coast`: flood fill of land joined to Scotland/England/Norway; Lewis joined
  only by its label, left out by hand; Northern Ireland is not Great Britain; island-only hexes 3314, 3315, 3927
  left out). Fixed: terrain.py read the French map's sea (173,243,255) as land; `picture()` now snaps colours
  within 8 steps to the map's own, and the French dataset has 91 land hexsides (was 67, the base map's).
- 2026-12-06 (v0.8.0): combat, step 1 (coordinator, from Mark's "crack on": combat next, air-to-air and bounce
  first, rule book first). Tables from the genuine 2nd Fleet player chart card ("Series (all games)/Rules and
  documents/Charts and Tables.pdf", 3 scanned pages): `fleet.Combat.A2A` (Air-to-Air CRT, Interception and CAP ratio
  rows, Bounce column); checked against the 10.7 example (5 to 18 is 1-4, die 5: 1r/0; Bounce 9: 0/3r). Air units'
  values in `src/combat.json` (MA, SSM, SSM range, Bombing, Anti-Air, ASW; front and damaged side), read by eye from
  the counters at 4x; they agree with the rule book's examples (F14 AA 9, Y36 AA 5). On surface counters the bottom
  right pair is Close AA then Area AA (rule book p5 diagram; 10.4 example FRNZE Area 8 Close 7). The data sheet (FLEET
  Orig Values.xlsx) has a later edition's values in places: the counters win. Noisy Soviet SN (black box round the ASW
  value): AMUR, LENA, DNEPR, DESNA, OKA. build.py writes `C` and `Y` lines to movement.txt (`Terrain.COMBAT`,
  `NOISY`). Global property `Air` = "turn;I=zones fought;B=side@zone bounced;P=side|steps|r|zone|ids", cleared on
  entering phase E. Interception combat is compulsory (Next segment refused); losses: card buttons "Damage <unit>"
  (`airLoss`), automatic with one unit or steps >= what the units have. No Back across a combat roll; Back works
  for a Damage click. Eligibility now the chart card's (EW: no strategic missions; notes 1 and 2 were already in).
  Submarine Detection Table read by the module (`Detect.column`, `detectsUpTo`); Advanced Game, Soviet sub: the card
  asks "in a SOSUS hex?" (-2, 19.2), as SOSUS hexes are not in our data. Deep mode (22.0) is optional, off.
  Tests: `airCombat` and the updated `strategic`/`detection` in Check.java; picture out/air-combat.png.
- 2026-12-06 (v0.8.1): combat, step 2: the Action Phase attacks (`fleet.Attack`). Values for every surface unit
  ([Def, SSM, Rng, ASW, Close AA, Area AA]) and submarine ([Def, SSM, Rng, Torpedo, ASW]) in `src/combat.json`, both
  sides, read by eye from the counters; CR backs are "Unloaded", not damage (back null: damage sinks them); UK FF
  SHFLD's back picture was missed from art-private: added in v0.8.2 (NATOSurf46a.GIF.gif, from v2.0b). CRT in `Attack.CRT` (rows -7..12; a Defense roll d reads row d+1,
  clamped -3..11), checked against every example in 10.3-10.6. Selection = KeyBuffer: own units (a TF marker = its
  ships) and enemy targets; the one legality test `Attack.why(kind, selection)`, buttons only for legal attacks.
  An attack starts the activation of the selected pieces (as a move does). Pending attack in global property
  `Attack` (kind|side|firing|targets|points|tc|def|hits|hitIds); the card shows only its buttons. `Attacks` =
  segKey|activation ids|kinds made (4.3); `AswHit` = segKey|subs hit by ASW (10.6; not kept in the sub segment). One
  target and no TC available: fired at once. No Back across a roll. Our readings: a ship in a Group is at its
  marker's hex; "the only surface unit in the hex" (-3) counts the hex's ships with its Groups'; 10.4 C counts the
  ship directly beneath each target in its stack; SSM line of fire by cube-coordinate interpolation (ties nudged
  one way). Tests: `attacks` in Check.java (SSM, Torpedo into a fiord, ASW, Bombing with a hit on the attackers).
- 2026-12-06 (v0.8.2): Mark: "attack not working. I select an attacker and a detected enmety." Cause: with own
  units selected, a plain click on an enemy in a lit hex went to click-to-move (refused) and the enemy never got
  selected; elsewhere it replaced the selection. Now `FleetMap.mousePressed` first calls `Attack.clickTarget`: with
  the active player's units of the active type selected, a click on an enemy unit adds it (and drops enemy units
  selected in another hex), then `PlayPanel.attackMenu` shows the legal attacks by it, or `Attack.whyNone` (also on
  the card). SHFLD's damaged side: `NATOSurf46a.GIF.gif` from the v2.0b module (copied to art-private here and in the
  project's files); values 3/4/1/3/4/0, MA 3.
- Found while reading for CAP: air units cannot yet leave their airfield to attack (moves must end on a friendly
  airfield), INT/ATK roles (10.2: INT role has Bombing/SSM 0, ATK role AA 1) are not chosen, and Fiord hexes stop
  carrier air activation (chart card). These come with the flights work before CAP.
- 2026-12-06 (v0.8.3): flights, carrier strikes, CAP, core reports (coordinator: "CAP and carrier attacks as
  planned"; core thread: adopt vmcore reports, core a7eb976). `fleet.Flight`: global `Flight` = segKey|id=origin;..|
  role|path|CAP ids that attacked|r (origin "A"+airfield hex or "C"+carrier display). `Moves.after`: air may stop
  anywhere if `Flight.toHome(to) <= left - d`; from a carrier display onto the map = take-off from `carrierHex`
  (refused in a fiord, chart card); map -> own carrier display = `Moves.land`; `Flight.stillOut` holds a new
  activation, Done and attacks. Roles (10.2): card buttons `role` ATK/INT for the selected stack before it flies
  (makes it the current activation); INT role zeroes Bombing/SSM; ATK role AA 1 in CAP combat. Norwegian airfields =
  NATO airfields in `Terrain.data().norway` (Andoya, Banak, Bardufoss, Bodo, Orland); `NorStrike` counts per Action
  Phase. Our reading: an air stack's route is the straight line of each drag (10.5 D and CAP range). `fleet.Cap`:
  `Cap` = id=side:n:source; markers placed by `Cap.sync` (carrier missions follow the carrier; flipped for carrier +
  AEW without an airfield); moves into/out of CAP boxes in phase G via `Moves.after`; `CapWait` while the CAP player
  chooses (moves and attacks held; drags through range refused: one hex at a time); `CapLoss` queue of losses to
  share. CAP chart multipliers in `Cap.chart` (SKNG/HELIX at 4 hexes 1/2), combined value rounded up, minimum 1.
  "r" on the stack: back to origin if used <= half MA, else `Flight.rtb` (flies only towards home, no attack). Not
  done: breaking up a combined mission when its carriers separate (8.1); Soviet-first order of CAP placing is not
  enforced. Phase M lands all (`Cap.landAll`); phase P removes strategic units of sunk carriers. Reports:
  `fleet.GameReports` (module id Fleet), logs folder "Fleet Series", prefix FLT, prefs tab "2nd Fleet". Tests:
  `attacks` (carrier take-off/landing, roles, bombing from Orland and back) and `cap` (the rule book's 19 x 1/4 = 5).
- 2026-12-06 (v0.9.0): Mark: "Add logistics." Optional rule 20.0 (`fleet.Logi`), ticked in the scenario step
  (`Scenarios`, `Logi.enable`). Rosters: `src/logistics.py` reads Mark's "2nd Fleet+French Exp Logistics Roster.xlsx"
  (project files 2nd Fleet/Data; each roster box is a cell with a top, left or right border, since a few boxes have
  only side borders; marks: star after an SSM run = in-port
  only, "r/a" before a run = second SSM or air SSM values, "N" = nuclear, "Unlimited" fuel) into `src/logistics.json`
  (committed; 223 units matched to counters, `MANUAL` for the odd names; the roster calls the French SNs SAPHR and
  CASAB "SS"; the spreadsheet spells Olna "Oina"). build.py writes logistics.txt. State: `Logistics` (on), `Logi`
  (boxes checked off by unit name), `Repl` (this Replenishment Phase), `OOS` and `Upside`, which the counters read
  through Calculated Properties (SupplyLevel, UpsideLevel) and follow-Layers: an Out of Ammo/Fuel badge (the OOA
  marker art at half size, top right) and the counter turned 180 degrees (rot-*.png, made losslessly by build.py).
  Attacks: `Attack.value` goes through `Logi.value` (no boxes, no value); `Pending` has a mode per firing unit (SSM
  type 1 counter, 2 roster second SSM, 10/11 carrier air SSM types; n/i/m), card buttons `atkMode`; boxes checked off
  at Fire (`Logi.expend`); Torpedo defence ASW only with boxes; Area AA only with AAA boxes, one each (hooks);
  Defense -1 out of fuel / replenishing (`Logi.defense`); allowance 1 out of fuel. Phases I and N exist only with
  the option (`Play.happens`); `Logi.endAction` turns units back when the Action Phase ends. Readings: carrier air
  SSM types by value (2/40 Harpoon on US carriers, Sea Eagle on UK; 1/30 Maverick); Special SSM Indication units
  (red N box on the counter): A-6, F-18, S3, UK HAR; ports for in-port replenishment are the map's ports plus
  Murmansk and Polyarnyy (port/airfield combinations, 5.5: the redrawn map shows no combination symbol; the rule
  book's scenarios set Soviet ships and submarines there), a Damage marker in the port hex = damaged; a carrier in
  port also refuels (20.6 lists no Fuel for carriers in port, our reading: "regain full ammunition and fuel");
  the replenishment unit that gives points is not itself "replenishing". Not done: weather (no replenishment in
  squall/storm zones), the optional slash fuel record (20.5), nuclear weapons (21.0). Test: `logistics`.
  Roster gaps (spreadsheet has no boxes, so the value can never be used; asked Mark to check his printed roster):
  CG JDARC ASW 5; SN DNEPR, DESNA, DON SSM. Replenishment units, AA and CR, have no roster (untracked).
- 2026-12-06 (v0.9.1): Mark: "hex numbers per the original maps. mouse over for 500ms not on a piece, displays the
  number zoomed to readable level (not obscuring pieces." `fleet.HexLabel` (a Drawable on FleetMap): a 500 ms Swing
  timer restarted on each mouse move; shows `HexLabel.printed` (CCRR, even columns one row less, as
  layout.hex_number) for a map hex (Terrain.onMap) with no counter under the pointer and no card or button; 20 pt
  bold in window pixels, placed above right / above left / below right / below left of the pointer, the first clear
  of counters. Map only, never logged. `Terrain.hexAt` now picks the nearest centre over three columns (it rounded
  the column first, wrong near corners). Test: `hexLabel` (in views).
- 2026-12-06 (v0.10.0): Mark: "walkthrough variable setups - during this phase, display the eligible hexes - including
  Task Force or Group setup - and present the pieces that need to be placed, in a structure way. Give an overview and
  allow flexible moving between elements of the setup that may happen in parellel." The Advanced Game (28.0): the
  genuine NATO and Soviet Deployment/Reinforcement Cards were found as scans in the "2nd Fleet II" module
  (images/NATO_Deployment_Card.jpg, Soviet_Deployment_Card.jpg, and the Reinforcement charts; copies in the project
  files 2nd Fleet/Images and art-private). Transcribed into `src/deployment.py` (rigid, carrier, free, parachutes,
  reinforcement box; "~" = italics = replenishment unit, only with Logistics) plus the French article's deployment
  (`FRENCH`, places by base name since the article numbers its own add-on map; its reinforcements, incl. a second
  "Add to Box 11" that looks like a misprint, wait for 26.0). build.py writes deploy.txt. `fleet.Deploy`: state in
  property `Deploy` (level|lg|length|turn|roll|id@hex,...|strategy|commandos|done); `start` from the scenario step
  (Scenarios: "Advanced Game" radio, PL, length, time of year; Play.reset("Advanced", 36)); Play.choices/where/act
  hand over to Deploy while active; the card (PlayPanel) is 560 wide then and shows the picked item's counters;
  FleetMap lights `Deploy.lit()` and a click on a hex places the picked item. Free set-up restrictions (28.3) in
  `Deploy.why`; "within n sea hexes" = BFS through non-land hexes not across walls (my reading); "sea hex" excludes
  drift ice (Advanced Game), "coastal" includes fiord (5.x). Readings to confirm with Mark: the last item placed may
  be moved again until the next placement (a misclick; the die roll stands); Gnvny is "DD" on the card but its
  counter is FF GNVNY; Reinforcement markers are only named (the track is on the cards, not the map); Pechenga added
  to Logi's port/airfield combinations. Tests: `advanced` (Low; High + Logistics + French); pictures
  out/advanced-setup.png, out/advanced-french.png.
- Mark's queue after v0.10.0 (2026-12-06): the Reinforcement rules (26.0) with the French reinforcements and the
  transit tracks to the 6th Fleet map (General Vol 25 No 1, p. 33); the Werbaneth
  variants (General Vol 27 No 2, "Variants for the Advanced Game of 2nd FLEET"); "Dance of the Vampires" (v2.0b
  scenario 10; source not found in either General, Mark has a copy); 6th Fleet; "Compleat 2nd Fleet" (3rd Fleet
  rules: asked Mark when).
- Next: breaking up combined CAP missions; submarine detection with ASW 6+ on entering a zone (9.2, now that ASW
  values are read); the Intermediate/Advanced rules (bases attacked, 14.0).
- Earlier plan (v0.8.3 on): CAP (8.0) with the Carrier CAP chart, and its AA bonus in SSM/Bombing defence (F14 +2, other
  INT +1); bombers' pass-through AA (10.5 D); carrier aircraft attacks; Norwegian airfield restriction; a carrier's
  loss destroying its aircraft; submarine detection on entering a zone with ASW 6+ (9.2) now that ASW values are read.
- Earlier plan (v0.8.1 on): the Action Phase attacks (SSM 10.4, torpedo 10.3, bombing 10.5, ASW 10.6), the CRT and its
  modifiers (transcribed in this thread's notes: rows -7 to 12, columns 1-2 to 90+), CAP (8.0) with the Carrier CAP
  chart, and the surface and submarine values from the counters.
- 2026-12-05 (v0.7.5): Mark: "the counter pages are a mess - make them much each to read and navigate please". The
  old PanelWidgets had fixed='false', which Vassal lays out as one BoxLayout row per kind (121 NATO ships in a row).
  build.py now nests TabWidgets: side, kind, then nation (NATO surface ships and submarines) and type pages
  (`TYPE_PAGES`, when a group has more than `PAGE_SIZE` 16 counters); pages are fixed grids of `COLUMNS` 5. A
  ListWidget was tried first: Vassal puts its list on the right and squeezes the pages, poor in the docked window.
  "UL TK BLRVR" (RFA Blue Rover) is filed under the United Kingdom. Test `palette` checks the tabs and draws
  out/palette-nato.png and out/palette-soviet.png.
- 2026-12-05 (v0.7.4): Mark: "don't bother with the "UNDO" text - better - not allowed in bold red. and a comment
  list". Refused moves are undone with `RulesMover.quietUndo` (the undo of every part except `Chatter.DisplayText`, so
  no "* UNDO:" line); Back uses it too. `Moves.attempt` names what was tried (set by `Moves.after`, `Strat.check` and
  the card's buttons); the card shows "Not allowed" (bold red) then "• attempt." and "• Why: reason". Chat HTML is
  on (chatterHTMLSupport 'Always'), so player names in reports are now "($PlayerName$)" without angle brackets.
  Also in v0.7.4, Mark: "keep tracks up to date - track the detection status of units as the move, separate and
  merge. offer click to detect select piece(s) during strat air dection phase. automate removal of markers".
  `fleet.Detect`: status per unit id in global property `Detected` ("v1;id=L;id=S"); `sync()` makes the Detect markers
  match (one per side per hex for surface units, the highest level, Task Force ships counted with their marker; one
  per detected submarine), moving, flipping, adding and removing them. Status of units off the map and off the Task
  Force Display is dropped. Empty property = a pre-0.7.4 save: `adopt()` reads the markers (to the hex's surface units
  first, then its submarines). Hooks in `Play`: phase J places Local markers on surface units (subs: card button
  "Detect it", ASW not read), L removes Local ones unless the unit is in an enemy zone (subs in a zone keep theirs,
  button "Remove its marker"), Q removes all Strategic ones (Advanced: Soviet subs listed in `Sosus`, button "Keep its
  Strategic marker": SOSUS hexes are not in our data). End of each Action Segment: 9.3 merge. Strategic Detection
  Segment: select enemy units, buttons "Detect them (Strategic)" / "Try to detect it"; a sub roll waits in `SubTry`
  for the player's D or - (no 2nd Fleet Submarine Detection Table in our files: the series Master Charts' and the
  Composite table in 2ndFleetExpV1-6 are later games' tables, so the module does not read the table). Detect markers
  have no Flip menu or flip report now. `fleet.Tracks`: Game Turn marker at each new turn; Armistice to Start at an
  Advanced game's start; Action Segment markers on the "Actions" track (my reading of its six boxes: segment n's first
  and second player in boxes 2n-1 and 2n; the rule book has one three-box track per player, 4.5), removed at the end
  of the Action Phase. Back for Sequence of Play steps now undoes the step's pieces too (`Play.back` holds the command
  and the properties in `KEPT`). Track boxes come from movement.txt `K` lines.
- 2026-12-05 (v0.7.3): Mark: "Give more step by step help and checkpoints for stratgic air phase." `fleet.Strat`:
  the card's text for phase E's four segments and phase P (`Strat.guide`, used by `Play.where`; lines split on "\n",
  `PlayPanel.wrap` handles them; card 400 wide). Checks in `Strat.check` (called by `RulesMover` before `Moves.after`;
  the displays now use `fleet.RulesMover` too): missions only in the Allocation Segment, own side's display,
  eligibility (`Strat.ELIGIBLE`, from the series Master Charts and Tables: the 2nd Fleet map's chart is not in our
  files; it agrees with the rule book's 7.1 examples), range by Movement Allowance (7.1) from the zone of the
  airfield or carrier (`CARRIERS`: display name -> CV code; a carrier in a Task Force box takes its TF marker's
  zone), Soviet land-based air never in the Biscay Zone (French rule 4), the Return to Base box by distance (7.5),
  and landing in phase P (or taking back in Allocation) at a friendly airfield of the origin zone or the carrier's
  display. Origins in global property `Strat` (id=zone~airfield|display). Each display box is a Vassal Zone
  "<zone>: <box>" (`layout.SAD_BLOCKS`, measured on the four pictures; `sad_boxes`); zone distances from
  `layout.ZONE_LINKS` (each block's "1 Zone" initials: Iceland is next to North Atlantic though no line is drawn).
  Automatic: interceptors to RTB at the end of Bounce, recon at the end of Strategic Detection (`Strat.toBase`;
  Back is cleared there). Phase P's Next phase refuses while units are on the displays. Not yet: secrecy, the
  combat and Bounce rolls, the Submarine Detection Table. Tests: `strategic` in Check.java.
- Next: combat (v0.8.0), with air units attacking on the way and carrier aircraft flying from their
  carriers, and the ASW values (also for detecting submarines, 9.2).
