package fleet;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import VASSAL.build.GameModule;
import vbase.about.About;
import vbase.about.Privacy;

/**
 * 2nd Fleet's About (core-rules, "About"; vassal-base docs/about.md): picture, heading, the publisher's notice with
 * its policy linked, Credits, Find a copy, Licence and Privacy. Fill in the game's own names and links below; a box
 * cover per game box (base game and expansions) in {@link #spec}.
 */
final class GameAbout {
  private GameAbout() { }

  /** The designer, as the rule book credits them ("Ed Beach"); empty: none. */
  static final String DESIGNER = "Joseph M. Balkoski";   // the rule book's credits page
  /** The game as the heading and notice name it (the module is the Fleet Series; 2nd Fleet is its first game). */
  static final String GAME = "2nd Fleet";
  /**
   * The rights holder as its notices name it: Victory Games' rights passed to Avalon Hill, now Hasbro. Hasbro has
   * published no fan or electronic-module terms for Victory Games titles (checked 2026-12-12, docs/copyright.md), so
   * POLICY_URL is null and the notice says only whose the content is.
   */
  static final String PUBLISHER = "Hasbro";
  /** The publisher's fan or electronic-module policy, and its page; null when it has published none. */
  static final String POLICY_NAME = "Fan Creation Policy";
  static final String POLICY_URL = null;
  /** The publisher's page for the game (About > Find a copy): none, 2nd Fleet has been out of print since the 1980s. */
  static final String FIND_COPY = null;
  /** Who makes and runs the modules, for the Privacy page. */
  static final String MAKER = "RiverWanderer-Vassal";
  /** The Privacy page's date: change it with its text. */
  static final String PRIVACY_UPDATED = "22 December 2026";

  /** Opens the About (Help > About; the Mac application menu's About). */
  static void show() { About.show(null, spec()); }

  static About.Spec spec() {
    final GameModule gm = GameModule.getGameModule();
    final String game = GAME;
    final About.Spec s = new About.Spec()
      .name(gm.getLocalizedGameName())
      .picture(About.image("about-window.png"))   // box art, title and version only (src/art.py about_window)
      .heading(About.heading(DESIGNER, game))
      .credits(text("CREDITS.txt"))
      .findCopy(FIND_COPY)
      .licence(raw("LICENSE.txt"))
      // Fleet has every one: Fair Play dice (fleet.Dice), Help > Report an issue and test reports (fleet.GameReports),
      // turn-based play (fleet.Room) and the Discord status (fleet.Discord)
      .privacy(Privacy.html(MAKER, Privacy.all(), PRIVACY_UPDATED));
    if (!PUBLISHER.isEmpty()) s.notice(About.notice(PUBLISHER, POLICY_NAME, POLICY_URL, game, DESIGNER));
    // no box areas: one box, and no publisher page to open (out of print)
    return s;
  }

  /** A text file of the module, or null. */
  static String raw(String file) {
    try (InputStream in = GameModule.getGameModule().getDataArchive().getInputStream(file)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    catch (Exception e) {
      return null;
    }
  }

  /** A text file of the module as HTML paragraphs, or null. */
  static String text(String file) {
    final String t = raw(file);
    if (t == null) return null;
    final StringBuilder b = new StringBuilder();
    for (final String p : t.replace("\r", "").trim().split("\n\\s*\n")) {
      b.append("<p>").append(p.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>")).append("</p>");
    }
    return b.toString();
  }
}
