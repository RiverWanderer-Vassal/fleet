package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.counters.GamePiece;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

/**
 * The Allocation Segment's secret assignments (Sequence of Play E.1, rule 7.1: "Both players secretly assign air units
 * to strategic missions"), sealed between computers (core-rules "Sealed choices", vbase.sealed; Mark, 2026-12-09:
 * "Sealed option for strat air. As default").
 *
 * <p>In a game between people on different computers (the "Seal secret choices" option on the 2nd Fleet tab, on by
 * default), a side's drags onto and off its Strategic Air Display in the Allocation Segment stay on its own computer:
 * nothing is sent. The side's "Seal" button on the card seals what its display holds; the other side learns only that
 * it has assigned its air units. When both have sealed, each computer opens its own, and every computer puts the units
 * in their mission boxes ({@link #opened}). Next segment waits for that. Solo, hot-seat and one player holding both
 * sides: no sealing, the displays are open as before.
 *
 * <p>Known gaps: a game saved, or a Synchronize taken, from a computer that has assigned but not yet opened shows its
 * units on the display.
 */
final class SealedAir implements vbase.sealed.Sealed.Host {
  static final String[] SIDES = {"NATO", "Soviet"};

  /** For the tests: sealing on (true) or off (false) whatever the game; null for the game's own. */
  static Boolean forTests;

  @Override public String prefsTab() { return View.TAB; }

  /** The sealed choice of this Game Turn: never a player's name (core-rules "Sealed choices"). */
  static String what() { return "Game Turn " + Play.state().turn + ": strategic air"; }

  /**
   * Whether this Allocation Segment is sealed. Sealed has no public test of its option, so ask it for a seal that is
   * never sent: a game that needs no sealing gets an opening instead.
   */
  static boolean on() {
    if (!Strat.allocation()) return false;
    if (forTests != null) return forTests;
    final long now = System.currentTimeMillis();
    if (!what().equals(askedFor) || now - askedAt > 2000) {   // the card asks often: once in two seconds is enough
      asked = vbase.sealed.Sealed.seal(what(), "test", "") instanceof vbase.sealed.Sealed.SealCommand;
      askedFor = what();
      askedAt = now;
    }
    return asked;
  }

  private static boolean asked;
  private static String askedFor = "";
  private static long askedAt;

  /** Whether this side's moves on its display stay on this computer now (assigned in secret, not sealed yet). */
  static boolean hiding(String side) { return on() && !vbase.sealed.Sealed.sealed(what(), side); }

  /** Whether this side has sealed its assignments this Game Turn (no more changes, 7.1). */
  static boolean done(String side) { return on() && vbase.sealed.Sealed.sealed(what(), side); }

  /** The card's Seal buttons: one per side not sealed yet. */
  static List<Play.Choice> choices() {
    final List<Play.Choice> out = new ArrayList<>();
    if (!on()) return out;
    for (String side : SIDES) {
      if (!vbase.sealed.Sealed.sealed(what(), side)) out.add(new Play.Choice("Seal " + side + "'s strategic air missions", side, "sealAir", side));
    }
    return out;
  }

  /** Why Next segment waits, or null. */
  static String holds() {
    if (!on()) return null;
    final List<String> unsealed = new ArrayList<>(), closed = new ArrayList<>();
    for (String side : SIDES) {
      if (!vbase.sealed.Sealed.sealed(what(), side)) unsealed.add(side);
      else if (vbase.sealed.Sealed.opened(what(), side) == null) closed.add(side);
    }
    if (!unsealed.isEmpty()) {
      return "Waiting for " + String.join(" and ", unsealed) + " to assign "
             + (unsealed.size() == 1 ? "its" : "their") + " air units to strategic missions and seal them (7.1)";
    }
    return closed.isEmpty() ? null : "Waiting for " + String.join(" and ", closed) + "'s sealed missions to open (7.1)";
  }

  /** For turn-based play: once both have sealed, the side whose missions are still to open (its computer opens them). */
  static String awaiting() {
    if (!on()) return null;
    for (String side : SIDES) if (!vbase.sealed.Sealed.sealed(what(), side)) return null;
    for (String side : SIDES) if (vbase.sealed.Sealed.opened(what(), side) == null) return side;
    return null;
  }

  /**
   * The Seal button: seals what the side's display holds and, if the other side has sealed already, opens it at once.
   * Done here; returns the command to send.
   */
  static Command seal(String side, List<String> log) {
    final StringBuilder b = new StringBuilder();
    final java.util.Map<String, String[]> o = Strat.origins();
    for (Map m : Strat.displays()) {
      if (!side.equals(Strat.displaySide(m))) continue;
      for (java.util.Map.Entry<GamePiece, String[]> e : Strat.onDisplay(m).entrySet()) {
        if (!Strat.MISSIONS.contains(e.getValue()[1])) continue;
        final String[] home = o.get(e.getKey().getId());
        if (home == null) continue;
        if (b.length() > 0) b.append(';');
        b.append(e.getKey().getId()).append('~').append(e.getValue()[0]).append('~').append(e.getValue()[1])
         .append('~').append(home[0]).append('~').append(home[1]);
      }
    }
    final String what = what();
    Command c = vbase.sealed.Sealed.seal(what, side, b.toString());
    c.execute();
    log.add(side + " has assigned its air units to strategic missions, sealed until both sides have (7.1).");
    if (vbase.sealed.Sealed.allSealed(what, SIDES)) c = c.append(openMine(what));
    return c;
  }

  /** This computer's sealed missions, opened (when both sides have sealed); done here. */
  static Command openMine(String what) {
    Command c = new VASSAL.command.NullCommand();
    for (String side : SIDES) {
      if (vbase.sealed.Sealed.opened(what, side) != null) continue;
      final Command o = vbase.sealed.Sealed.open(what, side);
      if (o == null) continue;
      o.execute();
      c = c.append(o);
    }
    return c;
  }

  /** On every computer, when a side has sealed: if both have, this computer opens its own (after the command). */
  @Override public void sealed(String what, String side) {
    javax.swing.SwingUtilities.invokeLater(() -> {
      if (!vbase.sealed.Sealed.allSealed(what, SIDES)) return;
      final Command c = openMine(what);
      if (!c.isNull()) GameModule.getGameModule().sendAndLog(c);
    });
  }

  /**
   * On every computer, when a side's missions open: each unit to its mission box (where it is not already), where it
   * flew from, and the log. Not sent: every computer does the same. A reveal: no Undo before it.
   */
  @Override public void opened(String what, String side, String text, boolean ok) {
    if (!what.equals(what())) return;
    final java.util.Map<String, String[]> o = Strat.origins();
    final List<String> lines = new ArrayList<>();
    for (String e : text.split(";")) {
      final String[] f = e.split("~", -1);
      if (f.length != 5) continue;
      final GamePiece u = Detect.byId(f[0]);
      if (u == null) continue;
      Map display = null;
      for (Map m : Strat.displays()) if (side.equals(Strat.displaySide(m))) display = m;
      if (display == null) continue;
      final String[] now = u.getMap() == display ? Strat.box(display, u.getPosition()) : null;
      if (now == null || !now[0].equals(f[1]) || !now[1].equals(f[2])) {
        final Point at = Strat.centre(side, f[1], f[2]);
        if (at == null) continue;
        display.placeOrMerge(u, at);
      }
      o.put(u.getId(), new String[] {f[3], f[4]});
      lines.add(Moves.name(u) + " " + f[2] + " in the " + f[1]);
    }
    Strat.save(o).execute();
    Play.chat("* " + side + "'s sealed strategic air missions open" + (ok ? "" : " (not as sealed)") + ": "
              + (lines.isEmpty() ? "none" : String.join(", ", lines)) + " (7.1).").execute();
    Steps.clear();
    Play.changed();
  }
}
