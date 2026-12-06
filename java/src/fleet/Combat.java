package fleet;

import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.command.RemovePiece;
import VASSAL.counters.GamePiece;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Combat (rule 10.0), resolved by the module from the counters' values and the 2nd Fleet player chart card's tables.
 * So far: Air-to-Air Combat in the Strategic Air Phase (7.2, 10.7): one combat in each zone where both sides have air
 * units on Interception missions (the Interception Segment), and the Bounce, one roll per side and zone on the Bounce
 * column against all the enemy's units there on other missions (the Bounce Segment).
 *
 * <p>Steps of damage are the owning player's to share out (10.7 step 5): the card offers a "Damage" button for each of
 * his units in the combat until all are taken; with one unit, or more steps than the units have, the module takes them
 * itself. An "r" sends the units to their Return to Base boxes once the steps are taken (7.5).
 *
 * <p>Kept in the global property {@code Air}: "turn;I=zones fought;B=side@zone bounced;P=side|steps|r|zone|unit ids".
 */
final class Combat {
  private Combat() { }

  /**
   * The Air-to-Air Combat Results Table of the 2nd Fleet player chart card: by die roll (0 to 9), the eight ratio
   * columns (Interception 1-5 to 4-1; CAP 1-6 to 3-1) and the Bounce column. Left of the slash: the attacker's result.
   */
  static final String[][] A2A = {
    {"3r/0", "3r/0", "3r/0", "2r/0", "2r/0", "1r/0", "0r/0", "0r/0r", "0/0"},
    {"3r/0", "3r/0", "2r/0", "2r/0", "1r/0", "0r/0", "0r/0r", "0/1r", "0/1"},
    {"3r/0", "3r/0", "2r/0", "1r/0", "1r/0", "0r/0r", "0/0r", "0/1r", "0/0r"},
    {"3r/0", "2r/0", "1r/0", "1r/0", "0r/0", "0/0r", "0/1r", "0/1r", "0/0r"},
    {"2r/0", "2r/0", "1r/0", "0r/0", "0r/0r", "0/0r", "0/1r", "0/2r", "0/1r"},
    {"2r/0", "1r/0", "0r/0", "0r/0r", "0/0r", "0/1r", "0/1r", "0/2r", "0/1r"},
    {"1r/0", "1r/0", "0r/0r", "0/0r", "0/1r", "0/1r", "0/2r", "0/3r", "0/1r"},
    {"1r/0", "0r/0", "0/0r", "0/1r", "0/1r", "0/1r", "0/2r", "0/3r", "0/2r"},
    {"0r/0", "0/0r", "0/0r", "0/1r", "0/1r", "0/2r", "0/3r", "0/4r", "0/2r"},
    {"0/0r", "0/0r", "0/1r", "0/2r", "0/2r", "0/2r", "0/3r", "0/4r", "0/3r"},
  };
  static final int BOUNCE = 8;
  static final int[][] INTERCEPTION = {{1, 5}, {1, 4}, {1, 3}, {1, 2}, {1, 1}, {2, 1}, {3, 1}, {4, 1}};
  static final int[][] CAP = {{1, 6}, {1, 5}, {1, 4}, {1, 3}, {1, 2}, {1, 1}, {2, 1}, {3, 1}};

  /**
   * The column for these Anti-Air values (10.7 step 3): the ratio rounded down in favour of the defender; below the
   * first column, the first; above the last, the last.
   */
  static int column(int att, int def, int[][] cols) {
    int c = 0;
    for (int i = 0; i < cols.length; i++) if ((long) att * cols[i][1] >= (long) def * cols[i][0]) c = i;
    return c;
  }

  static String ratio(int[][] cols, int c) { return cols[c][0] + "-" + cols[c][1]; }

  /** One side of a result: steps of damage and whether it returns to base. */
  static int steps(String half) { return Integer.parseInt(half.replace("r", "")); }
  static boolean rtb(String half) { return half.endsWith("r"); }

  // ------------------------------------------------------------------ unit values

  /** The counter's values on the face up now: {Movement Allowance, SSM, SSM range, Bombing, Anti-Air, ASW}, -1 = N. */
  static int[] values(GamePiece p) {
    Terrain.load();
    final int[][] v = Terrain.COMBAT.get(Moves.name(p));
    if (v == null) return null;
    return Moves.reversed(p) && v[1] != null ? v[1] : v[0];
  }

  static int antiAir(GamePiece p) { final int[] v = values(p); return v == null || v[4] < 0 ? 0 : v[4]; }

  /** Steps the unit can still take: two on an undamaged counter with a damaged side, else one (10.7 step 5, 11.0). */
  static int life(GamePiece p) {
    Terrain.load();
    final int[][] v = Terrain.COMBAT.get(Moves.name(p));
    return v != null && v[1] != null && !Moves.reversed(p) ? 2 : 1;
  }

  // ------------------------------------------------------------------ the state

  static final class State {
    int turn;
    final Set<String> fought = new LinkedHashSet<>(), bounced = new LinkedHashSet<>();
    String[] pending;   // side, steps, r (1/0), zone, ids

    static State get() {
      final State s = new State();
      final String[] f = Play.prop("Air").split(";", -1);
      final int now = Play.state().turn;
      s.turn = now;
      try { if (f.length < 4 || Integer.parseInt(f[0]) != now) return s; } catch (NumberFormatException e) { return s; }
      for (String z : f[1].substring(2).split(",")) if (!z.isEmpty()) s.fought.add(z);
      for (String z : f[2].substring(2).split(",")) if (!z.isEmpty()) s.bounced.add(z);
      final String p = f[3].substring(2);
      if (!p.isEmpty()) s.pending = p.split("\\|", -1);
      return s;
    }

    Command save() {
      return Play.set("Air", turn + ";I=" + String.join(",", fought) + ";B=" + String.join(",", bounced) + ";P="
                             + (pending == null ? "" : String.join("|", pending)));
    }
  }

  static boolean pending() { return State.get().pending != null; }

  // ------------------------------------------------------------------ the units

  /** A side's air units in a zone of its Strategic Air Display: on this mission, or (null) on any other mission. */
  static List<GamePiece> units(String side, String zone, String mission) {
    final List<GamePiece> out = new ArrayList<>();
    for (Map m : Strat.displays()) {
      if (!side.equals(Strat.displaySide(m))) continue;
      for (java.util.Map.Entry<GamePiece, String[]> e : Strat.onDisplay(m).entrySet()) {
        final String[] b = e.getValue();
        if (!zone.equals(b[0]) || !Strat.MISSIONS.contains(b[1])) continue;
        if (mission == null ? !Strat.INT.equals(b[1]) : mission.equals(b[1])) out.add(e.getKey());
      }
    }
    return out;
  }

  /** The zones where both sides have interceptors (7.2). */
  static List<String> interceptionZones() {
    final Set<String> out = new LinkedHashSet<>();
    for (String z : Strat.missions().keySet()) {
      if (!units("NATO", z, Strat.INT).isEmpty() && !units("Soviet", z, Strat.INT).isEmpty()) out.add(z);
    }
    return new ArrayList<>(out);
  }

  static String list(List<GamePiece> us) {
    final List<String> out = new ArrayList<>();
    for (GamePiece u : us) out.add(Moves.name(u) + (Moves.reversed(u) ? " (damaged)" : "") + " " + antiAir(u));
    return String.join(", ", out);
  }

  static int sum(List<GamePiece> us) { int n = 0; for (GamePiece u : us) n += antiAir(u); return n; }

  // ------------------------------------------------------------------ the card's choices

  static List<Play.Choice> choices() {
    final List<Play.Choice> out = new ArrayList<>();
    if (!Strat.inPhase("E", 1) && !Strat.inPhase("E", 2)) return out;
    final State st = State.get();
    if (st.pending != null) {
      for (String id : st.pending[4].split(",")) {
        final GamePiece u = Detect.byId(id);
        if (u != null) out.add(new Play.Choice("Damage " + Moves.name(u) + (Moves.reversed(u) ? " (destroyed)" : ""),
                                               st.pending[0], "airLoss", id));
      }
      return out;
    }
    if (Strat.inPhase("E", 1)) {
      for (String z : interceptionZones()) {
        if (!st.fought.contains(z)) out.add(new Play.Choice("Air-to-Air Combat in the " + z, "", "a2a", z));
      }
    }
    else {
      for (String z : Strat.missions().keySet()) {
        for (String side : new String[] {"NATO", "Soviet"}) {
          if (st.bounced.contains(side + "@" + z)) continue;
          if (!units(side, z, Strat.INT).isEmpty() && !units(Play.other(side), z, null).isEmpty()) {
            out.add(new Play.Choice(side + " bounces in the " + z, side, "bounce", side + "@" + z));
          }
        }
      }
    }
    return out;
  }

  /** Why the segment cannot end yet, or null (7.2: the combat in each zone is compulsory; losses first). */
  static String holds() {
    if (!Strat.inPhase("E", 1) && !Strat.inPhase("E", 2)) return null;
    final State st = State.get();
    if (st.pending != null) {
      return st.pending[0] + " still has " + steps(st.pending[1]) + (steps(st.pending[1]) == 1 ? " step" : " steps")
             + " of damage to take: click the units to damage on the card (10.7)";
    }
    if (Strat.inPhase("E", 1)) {
      final List<String> left = new ArrayList<>();
      for (String z : interceptionZones()) if (!st.fought.contains(z)) left.add("the " + z);
      if (!left.isEmpty()) {
        return "Air-to-Air Combat must take place in " + String.join(" and ", left) + ", where both sides have air units"
               + " on Interception missions (7.2)";
      }
    }
    return null;
  }

  // ------------------------------------------------------------------ running them

  private static final Random DIE = new Random();
  /** For the tests: the next combat rolls. */
  static final java.util.Deque<Integer> rigged = new java.util.ArrayDeque<>();
  static int roll() { return rigged.isEmpty() ? DIE.nextInt(10) : rigged.poll(); }

  static Command run(String action, String arg, List<String> log) {
    final State st = State.get();
    switch (action) {
    case "a2a": return intercept(st, arg, log);
    case "bounce": return bounce(st, arg, log);
    case "airLoss": return loss(st, arg, log);
    default: return new NullCommand();
    }
  }

  /** The Interception Segment's Air-to-Air Combat in one zone (7.2, 10.7). */
  static Command intercept(State st, String zone, List<String> log) {
    final int who = roll();
    final String att = who % 2 == 0 ? "NATO" : "Soviet", def = Play.other(att);
    final List<GamePiece> a = units(att, zone, Strat.INT), d = units(def, zone, Strat.INT);
    final int sa = sum(a), sd = sum(d), c = column(sa, sd, INTERCEPTION), die = roll();
    final String r = A2A[die][c];
    final String[] h = r.split("/");
    log.add("Air-to-Air Combat in the " + zone + " (7.2, 10.7): the die rolls " + who + ", " + (who % 2 == 0 ? "even" : "odd")
            + ", so " + att + " attacks.");
    log.add(att + "'s Anti-Air " + sa + " (" + list(a) + ") against " + def + "'s " + sd + " (" + list(d) + "): " + sa + " to "
            + sd + ", the Interception column " + ratio(INTERCEPTION, c) + ". " + att + " rolls " + die + ": " + r + ".");
    st.fought.add(zone);
    return result(st, zone, att, a, h[0], log).append(result(st, zone, def, d, h[1], log)).append(st.save());
  }

  /** The Bounce Segment: one roll on the Bounce column against all the enemy's units on other missions (7.2, 10.7). */
  static Command bounce(State st, String arg, List<String> log) {
    final String side = arg.substring(0, arg.indexOf('@')), zone = arg.substring(arg.indexOf('@') + 1), enemy = Play.other(side);
    final List<GamePiece> i = units(side, zone, Strat.INT), t = units(enemy, zone, null);
    final int die = roll();
    final String r = A2A[die][BOUNCE], half = r.split("/")[1];
    log.add(side + "'s interceptors in the " + zone + " (" + Moves.names(i) + ") bounce " + enemy + "'s " + Moves.names(t)
            + " (7.2, 10.7). " + side + " rolls " + die + " on the Bounce column: " + r
            + "; the interceptors never suffer from a bounce.");
    st.bounced.add(side + "@" + zone);
    return result(st, zone, enemy, t, half, log).append(st.save());
  }

  /** One side's result: steps of damage (taken now, or left to its player) and the return to base. */
  static Command result(State st, String zone, String side, List<GamePiece> us, String half, List<String> log) {
    final int n = steps(half);
    final boolean r = rtb(half);
    if (n == 0) {
      if (!r) { log.add(side + ": no effect; its units go on with their missions (10.7 step 6)."); return new NullCommand(); }
      log.add(side + ": no losses, but its units return to base (10.7 step 6).");
      return home(us, log);
    }
    int life = 0;
    for (GamePiece u : us) life += life(u);
    if (n >= life || us.size() == 1) {
      log.add(side + " takes " + n + (n == 1 ? " step" : " steps") + " of damage" + (r ? " and returns to base" : "")
              + (n >= life ? ": more than its units have, so all are destroyed (10.7 step 5)." : " (10.7 step 5)."));
      Command c = new NullCommand();
      int left = n;
      final List<GamePiece> alive = new ArrayList<>();
      for (GamePiece u : us) {
        int k = Math.min(left, life(u));
        left -= k;
        boolean gone = false;
        for (; k > 0; k--) {
          gone = life(u) == 1;
          c = c.append(damage(u, log));
          if (gone) break;
        }
        if (!gone) alive.add(u);
      }
      return r ? c.append(home(alive, log)) : c;
    }
    log.add(side + " takes " + n + " steps of damage" + (r ? " and returns to base" : "") + ": " + side
            + "'s player shares them out by clicking the units to damage on the card (10.7 step 5).");
    final List<String> ids = new ArrayList<>();
    for (GamePiece u : us) ids.add(u.getId());
    st.pending = new String[] {side, String.valueOf(n), r ? "1" : "0", zone, String.join(",", ids)};
    return new NullCommand();
  }

  /** A click on the card: one step of damage on this unit; the last one ends the losses (and sends the rest home). */
  static Command loss(State st, String id, List<String> log) {
    final GamePiece u = Detect.byId(id);
    if (st.pending == null || u == null) return new NullCommand();
    final boolean gone = life(u) == 1;
    Command c = damage(u, log);
    final int left = steps(st.pending[1]) - 1;
    final List<String> ids = new ArrayList<>(Arrays.asList(st.pending[4].split(",")));
    if (gone) ids.remove(id);
    if (left > 0 && !ids.isEmpty()) {
      st.pending[1] = String.valueOf(left);
      st.pending[4] = String.join(",", ids);
      log.add(st.pending[0] + " has " + left + (left == 1 ? " step" : " steps") + " of damage left to take.");
      return c.append(st.save());
    }
    final boolean r = "1".equals(st.pending[2]);
    st.pending = null;
    if (r) {
      final List<GamePiece> alive = new ArrayList<>();
      for (String i : ids) { final GamePiece q = Detect.byId(i); if (q != null) alive.add(q); }
      c = c.append(home(alive, log));
    }
    return c.append(st.save());
  }

  /** One step of damage: an undamaged unit with a damaged side is flipped; any other is destroyed (10.7 step 5, 11.0). */
  static Command damage(GamePiece u, List<String> log) {
    if (life(u) == 2) {
      log.add(Moves.name(u) + " is damaged (flipped to its damaged side).");
      return u.keyEvent(Moves.FLIP);
    }
    log.add(Moves.name(u) + " is destroyed.");
    final Command c = new RemovePiece(u);
    c.execute();
    return c;
  }

  static Command home(List<GamePiece> us, List<String> log) {
    Command c = new NullCommand();
    for (GamePiece u : us) c = c.append(Strat.home(u, log, "7.5, 10.7"));
    return c;
  }

  /** The card's lines for the Air-to-Air Combat still to fight or losses to take, or null. */
  static String hint() {
    final State st = State.get();
    if (st.pending != null) {
      final int n = steps(st.pending[1]);
      return st.pending[0] + ": " + n + (n == 1 ? " step" : " steps") + " of damage to share out among your units in the "
             + st.pending[3] + ". Click a unit's Damage button once for each step: an undamaged unit is flipped, a damaged"
             + " one (or one with no damaged side) is destroyed." + ("1".equals(st.pending[2]) ? " Then they return to base." : "");
    }
    return null;
  }
}
