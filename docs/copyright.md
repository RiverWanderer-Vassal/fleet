# Fleet Series: rights and release checklist

| Item | Answer |
|---|---|
| Game, designer, publisher, year | 2nd Fleet, Joseph M. Balkoski, Victory Games, 1986 (credits page of the rule book) |
| In print? | No. Victory Games is defunct; its rights passed to Avalon Hill, now Hasbro |
| Publisher's Vassal policy (link) | None published: checked 2026-12-12 (web search; Hasbro / Avalon Hill have no fan or electronic-module terms for Victory Games titles). "Reusing this module" in README.md and module/LICENSE.txt therefore says to ask Hasbro (core-rules, Mark 2026-12-12) |
| Permission for a public module (who, when, link to the email) | None yet |
| Art used, and its source | Map, counters and Strategic Air Displays from the 2nd Fleet v2.0b Vassal module (2011, author not named), a redraw of the original; "Bringing in the French" map additions and Biscay Strategic Air Displays from the 2nd Fleet Upgrade + Expansion v1.6 module (author not named), its counters cut from a 2014 vector redraw of the magazine's counter sheet (author not named); the article by Joseph Balkoski, The General Vol. 25 No. 1 (Avalon Hill). All kept out of git (ART_DIR) |
| Rules PDF in the module? (only with permission) | The rule book scan is in development builds only (ART_DIR); not for a public release without permission |
| Sounds, fonts, icons: sources and licences | Toolbar icons drawn by src/art.py; no sounds |

## Before a public release
- [ ] Permission in hand (or the publisher's published policy covers it), quoted above
- [ ] `module/LICENSE.txt` and `module/CREDITS.txt` complete; "unofficial, not endorsed by" line present
- [ ] No rules PDF or scans shipped without permission
- [ ] `./build.sh` passes; played by hand in Vassal 3.8.0 and the newest 3.8.x, including online
- [ ] Game Library page text from `module/DESCRIPTION.md`
