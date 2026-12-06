package fleet;

import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.command.RemovePiece;
import VASSAL.counters.GamePiece;
import VASSAL.counters.KeyBuffer;
import VASSAL.counters.Stack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Attacks in the Action Phase (10.0), resolved by the module on the 2nd Fleet Combat Results Table: Torpedo (10.3),
 * SSM (10.4), Bombing (10.5) and ASW (10.6), and the damage they do (11.0).
 *
 * <p>The player selects his attacking unit or stack and the enemy targets on the map (Ctrl-click), and the card offers
 * the attacks open to them, by the one legality test {@link #why}. An attack waits in the global property
 * {@code Attack} while the attacker shares out his points among the targets and adds Tactical Coordination; Fire
 * rolls the defender's die and then each attack. The attacks made in an activation are kept in {@code Attacks}
 * (4.3: a surface stack one SSM and one ASW attack, a submarine or air stack one attack), the submarines hit by ASW in
 * this segment in {@code AswHit} (10.6 step 6).
 */
final class Attack {
  private Attack() { }

  static final String SSM = "SSM", TORPEDO = "Torpedo", BOMBING = "Bombing", ASW = "ASW";
  static final List<String> KINDS = Arrays.asList(SSM, TORPEDO, BOMBING, ASW);

  // ------------------------------------------------------------------ the Combat Results Table

  /** The lowest Combat Value of each column: 1-2, 3-5, 6-8, 9-14, 15-20, 21-27, 28-35, 36-45, 46-57, 58-71, 72-89, 90+. */
  static final int[] COLUMNS = {1, 3, 6, 9, 15, 21, 28, 36, 46, 58, 72, 90};
  static final String[] COLUMN_NAMES = {"1-2", "3-5", "6-8", "9-14", "15-20", "21-27", "28-35", "36-45", "46-57", "58-71", "72-89", "90+"};
  /** The table's Attack rows, -7 to 12 (the Defense column reads one row up: Defense d is Attack d+1). */
  static final int[][] CRT = {
    {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1},
    {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1},
    {0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 2},
    {0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 2, 2},
    {0, 0, 0, 0, 0, 0, 0, 1, 1, 2, 2, 3},
    {0, 0, 0, 0, 0, 0, 1, 1, 2, 2, 3, 3},
    {0, 0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4},
    {0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4},
    {0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5},
    {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5},
    {0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6},
    {1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6},
    {1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7},
    {2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7},
    {2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8},
    {3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8},
    {3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9},
    {4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9},
    {4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10},
    {5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 11},
  };

  static int column(int value) {
    int c = 0;
    for (int i = 0; i < COLUMNS.length; i++) if (value >= COLUMNS[i]) c = i;
    return c;
  }

  static int attackRow(int roll) { return Math.max(-7, Math.min(12, roll)); }

  static int crt(int row, int value) { return CRT[attackRow(row) + 7][column(value)]; }

  /** The Defense modifier for this modified Defense roll and combined value (none for a value of 0). */
  static int defense(int roll, int value) { return value <= 0 ? 0 : crt(Math.max(-3, Math.min(11, roll)) + 1, value); }

  // ------------------------------------------------------------------ the counters' values (src/combat.json)

  static int[] vals(GamePiece p) {
    Terrain.load();
    final int[][] v = Terrain.COMBAT.get(Moves.name(p));
    if (v == null) return null;
    return Moves.reversed(p) && v[1] != null ? v[1] : v[0];
  }

  private static int at(GamePiece p, int i) { final int[] v = vals(p); return v == null || i >= v.length ? -1 : v[i]; }
  static int pos(int x) { return Math.max(0, x); }

  static boolean air(GamePiece p) { return Play.AIR.equals(Moves.what(p)); }
  static boolean sub(GamePiece p) { return Play.SUBMARINE.equals(Moves.what(p)); }
  static boolean ship(GamePiece p) { return Play.SURFACE.equals(Moves.what(p)) && !Moves.taskForce(p); }

  static int defenseValue(GamePiece p) { return at(p, 0); }
  static int ssm(GamePiece p) { return at(p, air(p) ? 1 : 1); }
  static int range(GamePiece p) { return at(p, 2); }
  static int asw(GamePiece p) { return at(p, air(p) ? 5 : sub(p) ? 4 : 3); }
  static int torpedo(GamePiece p) { return sub(p) ? at(p, 3) : -1; }
  static int bombing(GamePiece p) { return air(p) ? at(p, 3) : -1; }
  static int closeAA(GamePiece p) { return ship(p) ? at(p, 4) : -1; }
  static int areaAA(GamePiece p) { return ship(p) ? at(p, 5) : -1; }

  static int value(String kind, GamePiece p) {
    // an INT or ATK unit flying as an interceptor has Bombing and SSM values of 0 (10.2)
    if ((SSM.equals(kind) || BOMBING.equals(kind)) && air(p) && Flight.INT.equals(Flight.role(p))) return 0;
    final int printed;
    switch (kind) {
    case SSM: printed = pos(ssm(p)); break;
    case TORPEDO: printed = pos(torpedo(p)); break;
    case BOMBING: printed = pos(bombing(p)); break;
    default: printed = pos(asw(p));
    }
    return Logi.value(kind, p, printed);   // the Logistics Rosters: no boxes left, no value (20.2 to 20.4)
  }

  // ------------------------------------------------------------------ where units are: hexes and Groups (6.0)

  static int hex(GamePiece p) { return Detect.hex(p); }

  /** The Group marker a ship belongs to (its boxes on the Task Force Display), or null. */
  static GamePiece group(GamePiece ship) {
    for (GamePiece p : Moves.leaves(Moves.main())) {
      if (Moves.taskForce(p) && Moves.side(p).equals(Moves.side(ship)) && Moves.inGroup(p).contains(ship)) return p;
    }
    return null;
  }

  /** The map hex a unit is in: a ship of a Group is where its Group marker is. */
  static int loc(GamePiece p) {
    if (ship(p)) {
      final GamePiece g = group(p);
      if (g != null) return hex(g);
    }
    return hex(p);
  }

  /** A Task Force: a Group of four or more combat units (6.1); fewer is a Task Group. */
  static boolean taskForce(GamePiece g) {
    if (g == null) return false;
    int n = 0;
    for (GamePiece s : Moves.inGroup(g)) if (Moves.COMBAT.contains(Moves.type(s))) n++;
    return n >= 4;
  }

  /** A side's ships in a hex, those of its Groups there included. */
  static List<GamePiece> ships(int hex, String side) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : Detect.surfaceIn(hex, side)) if (ship(p) && !out.contains(p)) out.add(p);
    return out;
  }

  static List<GamePiece> subsIn(int hex, String side) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : Moves.unitsIn(hex)) if (sub(p) && side.equals(Moves.side(p))) out.add(p);
    return out;
  }

  static boolean detected(GamePiece t) {
    if (Detect.detected(t)) return true;
    final GamePiece g = ship(t) ? group(t) : null;
    return g != null && Detect.detected(g);
  }

  /** The hexes on the straight line from a to b, both ends included (cube coordinates; odd columns lower). */
  static List<Integer> line(int a, int b) {
    final int n = Terrain.distance(a, b);
    final double[] ca = cube(a), cb = cube(b);
    final List<Integer> out = new ArrayList<>();
    for (int i = 0; i <= n; i++) {
      final double t = n == 0 ? 0 : (double) i / n;
      final double x = ca[0] + (cb[0] - ca[0]) * t + 1e-6, y = ca[1] + (cb[1] - ca[1]) * t + 2e-6, z = -x - y;
      long rx = Math.round(x), ry = Math.round(y), rz = Math.round(z);
      final double dx = Math.abs(rx - x), dy = Math.abs(ry - y), dz = Math.abs(rz - z);
      if (dx > dy && dx > dz) rx = -ry - rz; else if (dy > dz) ry = -rx - rz; else rz = -rx - ry;
      final int c = (int) rx, r = (int) (rz + (rx - (rx & 1)) / 2);
      final int k = Terrain.key(c, r);
      if (out.isEmpty() || out.get(out.size() - 1) != k) out.add(k);
    }
    return out;
  }

  private static double[] cube(int k) {
    final int c = Terrain.col(k), r = Terrain.row(k);
    final double z = r - (c - (c & 1)) / 2.0;
    return new double[] {c, -c - z};   // x, y
  }

  /** Why a surface unit or submarine cannot fire along this line (10.4 condition 4), or null. */
  static String blocked(List<Integer> path) {
    if ("fiord".equals(Terrain.kind(path.get(0)))) return "surface units and submarines never attack from a fiord hex (10.4)";
    for (int i = 1; i < path.size(); i++) {
      if (Terrain.wallBetween(path.get(i - 1), path.get(i))) return "the line to the target crosses a full land hexside (10.4)";
      if (i < path.size() - 1 && "fiord".equals(Terrain.kind(path.get(i)))) return "the line to the target passes through a fiord hex (10.4)";
    }
    return null;
  }

  // ------------------------------------------------------------------ the selection

  /** The units selected on the main map (stacks opened up). */
  static List<GamePiece> selection() {
    final List<GamePiece> out = new ArrayList<>();
    final KeyBuffer kb = KeyBuffer.getBuffer();
    if (kb == null) return out;
    for (GamePiece p : kb.asList()) {
      for (GamePiece q : p instanceof Stack ? ((Stack) p).asList() : Collections.singletonList(p)) {
        if (q.getMap() == Moves.main() && Moves.what(q) != null && !out.contains(q)) out.add(q);
      }
    }
    return out;
  }

  /** The active player's attacking units in a selection: the ships of a Group marker in their place. */
  static List<GamePiece> attackers(List<GamePiece> sel, String side) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : sel) {
      if (!side.equals(Moves.side(p))) continue;
      if (Moves.taskForce(p)) { for (GamePiece s : Moves.inGroup(p)) if (!out.contains(s)) out.add(s); }
      else if (!out.contains(p)) out.add(p);
    }
    return out;
  }

  /** The enemy targets in a selection: a Group marker stands for all its ships. */
  static List<GamePiece> targets(List<GamePiece> sel, String enemy) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : sel) {
      if (!enemy.equals(Moves.side(p))) continue;
      if (Moves.taskForce(p)) { for (GamePiece s : Moves.inGroup(p)) if (!out.contains(s)) out.add(s); }
      else if (!out.contains(p)) out.add(p);
    }
    return out;
  }

  /** The pieces that activate for this attack (a Group's marker for its ships): what the Moves state records. */
  static List<GamePiece> activating(List<GamePiece> sel, String side) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : sel) if (side.equals(Moves.side(p)) && !out.contains(p)) out.add(p);
    return out;
  }

  // ------------------------------------------------------------------ the legality test (one for the card and the run)

  /** The units of the attacking force that take part in this kind of attack against this hex (10.3 to 10.6). */
  static List<GamePiece> firing(String kind, List<GamePiece> force, int target) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece u : force) {
      if (value(kind, u) <= 0) continue;
      final int from = loc(u), d = Terrain.distance(from, target);
      switch (kind) {
      case SSM:
        if (Logi.on() ? Logi.ssmTypes(u, d).isEmpty() : d > pos(range(u))) continue;   // in range of an SSM it has (20.2)
        if (d == 0 && !air(u)) continue;
        if (!air(u) && blocked(line(from, target)) != null) continue;
        break;
      case TORPEDO:
        if (d != 1 || Terrain.wallBetween(from, target) || "fiord".equals(Terrain.kind(from))) continue;
        break;
      case BOMBING:
        if (d != 0) continue;
        break;
      default:   // ASW
        if (air(u) ? d != 0 : d != 1 || Terrain.wallBetween(from, target) || "fiord".equals(Terrain.kind(from))) continue;
      }
      out.add(u);
    }
    // ASW: at most five surface units, four air units or one submarine, the strongest (10.6 step 1)
    if (ASW.equals(kind) && !out.isEmpty()) {
      out.sort((a, b) -> asw(b) - asw(a));
      final int max = air(out.get(0)) ? 4 : sub(out.get(0)) ? 1 : 5;
      while (out.size() > max) out.remove(out.size() - 1);
    }
    return out;
  }

  /** Why this attack is not open with these units selected, or null if it is (the one legality test). */
  static String why(String kind, List<GamePiece> sel) {
    if (!Moves.acting()) return "attacks are made by activated units in the Action Phase (10.1)";
    if (Cap.holds() != null) return Cap.holds();
    final Play.State ps = Play.state();
    final String side = ps.active, enemy = Play.other(side);
    final List<GamePiece> act = activating(sel, side), force = attackers(sel, side), tg = targets(sel, enemy);
    if (force.isEmpty()) return "select your attacking unit or stack";
    if (tg.isEmpty()) return "select the enemy target";
    for (GamePiece p : force) {
      if (!ps.type.equals(Moves.what(p))) return "only your " + Play.typeWord(ps.type) + " units are active in this segment (4.1)";
    }
    final int from = loc(force.get(0));
    for (GamePiece p : force) if (loc(p) != from) return "units in different hexes attack separately (4.3)";
    if (Play.SUBMARINE.equals(ps.type) && act.size() > 1) return "submarines attack one at a time (10.1)";
    final String repl = Logi.whyNot(act);
    if (repl != null) return repl;
    final Moves.State st = Moves.State.now();
    final Set<String> ids = ids(act);
    if (!ids.equals(st.current)) {
      for (String id : ids) if (st.done.contains(id)) return "it has already been activated in this Action Segment (4.2)";
      for (String id : ids) if (st.current.contains(id)) return "units activated together attack together";
      if (Flight.stillOut() != null) return Flight.stillOut();
    }
    if (air(force.get(0)) && Flight.State.get().of(ids) && Flight.State.get().rtb) {
      return "returning to base after the CAP combat, they make no attack (8.4)";
    }
    for (GamePiece p : force) {
      if (air(p) && !Terrain.onMap(hex(p))) return "a carrier's air units attack once they have taken off: drag them onto the map first (5.4)";
    }
    final String used = used(ids);
    if (Play.SURFACE.equals(ps.type) ? used.contains(kind) : !used.isEmpty()) {
      return Play.SURFACE.equals(ps.type) ? "a surface unit never makes two " + kind + " attacks in one activation (4.3)"
                                          : "a submarine or air stack makes one attack in its activation (4.3)";
    }
    final int to = loc(tg.get(0));
    for (GamePiece t : tg) if (loc(t) != to) return "the targets of one attack are in one hex (10.3 to 10.6)";
    for (GamePiece t : tg) if (!detected(t)) return Moves.name(t) + " is not detected: only detected units are attacked (10.1)";
    final boolean subTarget = sub(tg.get(0));
    for (GamePiece t : tg) if (sub(t) != subTarget) return "submarines and surface units are attacked by different kinds of combat";
    switch (kind) {
    case ASW:
      if (!subTarget) return "ASW Combat attacks a submarine (10.6)";
      if (tg.size() > 1) return "ASW Combat attacks one submarine at a time (10.6 step 2)";
      if (aswHit().contains(tg.get(0).getId())) return Moves.name(tg.get(0)) + " has already been attacked by ASW Combat in this segment (10.6)";
      if ("pack".equals(Terrain.kind(to))) {
        if (force.size() != 1 || !sub(force.get(0)) || !"pack".equals(Terrain.kind(from))) {
          return "a submarine in pack ice is attacked only by an SN or SB in pack ice (10.1)";
        }
      }
      break;
    case TORPEDO:
      if (subTarget) return "Torpedo Combat attacks surface units (10.3)";
      if (!sub(force.get(0))) return "Torpedo Combat is made by a submarine (10.3)";
      if (tg.size() > 2) return "a Torpedo attack has one or two targets (10.3 step 2)";
      if (Terrain.base(to) != null) return "surface units in a base hex are never attacked by Torpedo Combat (10.1)";
      break;
    case BOMBING:
      if (subTarget) return "Bombing Combat attacks surface units (10.5)";
      for (GamePiece p : force) if (!air(p)) return "Bombing Combat is made by air units (10.5)";
      break;
    default:
      if (subTarget) return "SSM Combat attacks surface units (10.4)";
    }
    if (!ASW.equals(kind) && "pack".equals(Terrain.kind(from)) && sub(force.get(0))) {
      return "a submarine in pack ice makes only ASW attacks (10.1)";
    }
    final List<GamePiece> fire = firing(kind, force, to);
    if (fire.isEmpty()) {
      for (GamePiece u : force) {
        if (air(u) && (SSM.equals(kind) || BOMBING.equals(kind)) && Flight.INT.equals(Flight.role(u)) && pos(SSM.equals(kind) ? ssm(u) : bombing(u)) > 0) {
          return Moves.name(u) + " flies as an interceptor (INT), with Bombing and SSM values of 0: select it before it flies and"
                 + " click \"Activate as attack units (ATK)\" (10.2)";
        }
      }
      return reach(kind, force, to);
    }
    if (BOMBING.equals(kind) && Logi.bombs(fire) != null) return Logi.bombs(fire);
    final int nor = Flight.norwegianStrikers(fire, kind).size();
    if (nor > 0 && nor > Flight.norwegianLeft()) {
      return "at most two non-Norwegian INT or ATK units flying from Norwegian airfields make Bombing or SSM attacks in an"
             + " Action Phase (10.2); " + Flight.norwegianLeft() + " more may";
    }
    return null;
  }

  private static String reach(String kind, List<GamePiece> force, int to) {
    int best = 0;
    for (GamePiece u : force) best = Math.max(best, value(kind, u));
    if (best == 0) return "no selected unit has a " + kind + (ASW.equals(kind) || SSM.equals(kind) ? " value" : " value") + " (2.3)";
    final int d = Terrain.distance(loc(force.get(0)), to);
    switch (kind) {
    case SSM: {
      final String b = air(force.get(0)) ? null : blocked(line(loc(force.get(0)), to));
      return b != null ? b : "the target is " + d + " hexes away, beyond SSM range (10.4)";
    }
    case TORPEDO: return "the submarine must be next to the target, not in a fiord hex nor across a full land hexside (10.3)";
    case BOMBING: return "the air units must be in the target's hex (10.5)";
    default: return "ASW: surface units and submarines next to the target (not from a fiord, nor across land), air units in its hex (10.6)";
    }
  }

  static Set<String> ids(List<GamePiece> ps) {
    final Set<String> out = new LinkedHashSet<>();
    for (GamePiece p : ps) out.add(p.getId());
    return out;
  }

  /** The kinds of attack this activation has made (Attacks = segment key | activation ids | kinds). */
  static String used(Set<String> ids) {
    final String[] f = Play.prop("Attacks").split("\\|", -1);
    if (f.length < 3 || !f[0].equals(Moves.segKey()) || !f[1].equals(String.join(",", ids))) return "";
    return f[2];
  }

  static Set<String> aswHit() {
    final String[] f = Play.prop("AswHit").split("\\|", -1);
    final Set<String> out = new LinkedHashSet<>();
    if (f.length == 2 && f[0].equals(Moves.segKey())) out.addAll(Arrays.asList(f[1].split(",")));
    out.remove("");
    return out;
  }

  // ------------------------------------------------------------------ an attack waiting for Fire

  /**
   * The global property Attack: kind | side | firing ids | target ids | points | TC | Defense modifier (or -) | hits |
   * hit ids | each firing unit's mode (the Logistics Rosters' SSM type and intensive or maximum attacks, fleet.Logi).
   */
  static final class Pending {
    String kind, side;
    List<String> firing = new ArrayList<>(), targets = new ArrayList<>(), hitIds = new ArrayList<>(), modes = new ArrayList<>();
    List<Integer> points = new ArrayList<>();
    int tc, hits;
    Integer def;

    static Pending get() {
      final String v = Play.prop("Attack");
      if (v.isEmpty()) return null;
      final String[] f = v.split("\\|", -1);
      if (f.length < 9) return null;
      final Pending p = new Pending();
      p.kind = f[0]; p.side = f[1];
      p.firing = split(f[2]); p.targets = split(f[3]);
      for (String s : split(f[4])) p.points.add(Integer.parseInt(s));
      p.tc = Integer.parseInt(f[5]);
      p.def = "-".equals(f[6]) ? null : Integer.valueOf(f[6]);
      p.hits = Integer.parseInt(f[7]);
      p.hitIds = split(f[8]);
      if (f.length > 9) p.modes = split(f[9]);
      while (p.modes.size() < p.firing.size()) p.modes.add("0n");
      return p;
    }

    static List<String> split(String s) {
      final List<String> out = new ArrayList<>();
      for (String x : s.split(",")) if (!x.isEmpty()) out.add(x);
      return out;
    }

    Command save() {
      final List<String> ps = new ArrayList<>();
      for (int x : points) ps.add(String.valueOf(x));
      return Play.set("Attack", kind + "|" + side + "|" + String.join(",", firing) + "|" + String.join(",", targets) + "|"
                                + String.join(",", ps) + "|" + tc + "|" + (def == null ? "-" : def) + "|" + hits + "|"
                                + String.join(",", hitIds) + "|" + String.join(",", modes));
    }

    List<GamePiece> pieces(List<String> ids) {
      final List<GamePiece> out = new ArrayList<>();
      for (String id : ids) { final GamePiece p = Detect.byId(id); if (p != null) out.add(p); }
      return out;
    }

    int total() {
      int n = 0;
      final int d = distance();
      for (int i = 0; i < firing.size(); i++) {
        final GamePiece u = Detect.byId(firing.get(i));
        if (u != null) n += Logi.on() ? Logi.modeValue(kind, u, i < modes.size() ? modes.get(i) : "0n", d) : value(kind, u);
      }
      return n;
    }

    /** From the attackers to the targets, in hexes. */
    int distance() {
      final List<GamePiece> f = pieces(firing), t = pieces(targets);
      return f.isEmpty() || t.isEmpty() ? 0 : Terrain.distance(loc(f.get(0)), loc(t.get(0)));
    }

    /** The firing units with their modes (the units still there). */
    List<String> modesOf(List<GamePiece> fire) {
      final List<String> out = new ArrayList<>();
      for (GamePiece u : fire) { final int i = firing.indexOf(u.getId()); out.add(i >= 0 && i < modes.size() ? modes.get(i) : "0n"); }
      return out;
    }
  }

  static boolean pending() { return Pending.get() != null; }

  /** The Tactical Coordination air units of a side on missions in this zone (7.4). */
  static List<GamePiece> coordination(String side, String zone) {
    return Combat.units(side, zone, Strat.TAC);
  }

  // ------------------------------------------------------------------ the card

  static List<Play.Choice> choices() {
    final List<Play.Choice> out = new ArrayList<>();
    final Pending p = Pending.get();
    if (p != null) {
      final String s = p.side;
      if (p.hits > 0) {
        for (GamePiece u : p.pieces(p.firing)) {
          if (!p.hitIds.contains(u.getId())) out.add(new Play.Choice("Damage " + Moves.name(u), s, "atkHit", u.getId()));
        }
        return out;
      }
      final List<GamePiece> tg = p.pieces(p.targets);
      if (tg.size() > 1) {
        final int total = sum(p.points);
        for (int i = 0; i < tg.size(); i++) {
          if (most(p.points, i) < 0) continue;
          out.add(new Play.Choice("+1 on " + Moves.name(tg.get(i)) + " (" + p.points.get(i) + ")", s, "atkMore", i + ":1"));
          if (total >= 10 && p.points.get(most(p.points, i)) > 5) {
            out.add(new Play.Choice("+5 on " + Moves.name(tg.get(i)), s, "atkMore", i + ":5"));
          }
        }
      }
      if (p.def == null) {
        out.addAll(Logi.modeChoices(p.kind, p.pieces(p.firing), p.modes, p.distance(), s));   // 20.2, 20.3
        final int avail = Math.min(3, coordination(s, zoneOf(p)).size());
        if (p.tc < avail) out.add(new Play.Choice("Tactical Coordination +1 (" + p.tc + " of " + avail + ")", s, "atkTc", ""));
        out.add(new Play.Choice("Fire", s, "atkFire", ""));
        out.add(new Play.Choice("Call off the attack", s, "atkOff", ""));
      }
      else out.add(new Play.Choice("Resolve the attacks", s, "atkFire", ""));
      return out;
    }
    if (!Moves.acting()) return out;
    final List<GamePiece> sel = selection();
    if (sel.isEmpty()) return out;
    final String side = Play.state().active;
    for (String k : KINDS) if (why(k, sel) == null) out.add(new Play.Choice(k + " attack", side, "atk", k));
    return out;
  }

  /** The kinds of attack worth explaining for this attacker and target (the one the player most likely wants first). */
  static List<String> likely(List<GamePiece> sel) {
    final String side = Play.state().active;
    final List<GamePiece> force = attackers(sel, side), tg = targets(sel, Play.other(side));
    final boolean subTarget = !tg.isEmpty() && sub(tg.get(0));
    final List<String> out = new ArrayList<>();
    if (force.isEmpty()) return out;
    final GamePiece a = force.get(0);
    if (subTarget) out.add(ASW);
    else if (air(a)) { out.add(BOMBING); out.add(SSM); }
    else if (sub(a)) { out.add(TORPEDO); out.add(SSM); }
    else out.add(SSM);
    return out;
  }

  /**
   * Why no attack is open with this selection of the active player's units and enemy units, or null if one is (or
   * the selection is not an attacker and a target): the card and the menu by the target say it (Mark, v0.8.1 report).
   */
  static String whyNone(List<GamePiece> sel) {
    if (!Moves.acting() || pending()) return null;
    final String side = Play.state().active;
    if (attackers(sel, side).isEmpty() || targets(sel, Play.other(side)).isEmpty()) return null;
    for (String k : KINDS) if (why(k, sel) == null) return null;
    final List<String> ks = likely(sel);
    if (ks.isEmpty()) return null;
    final String w = why(ks.get(0), sel);
    return w == null ? null : ks.get(0) + " attack not possible: " + w;
  }

  /**
   * A plain click on an enemy unit while the active player has his units selected in the Action Phase: the unit is
   * added to the selection as the target (the attackers stay selected). Returns true if it was.
   */
  static boolean clickTarget(GamePiece clicked) {
    if (clicked == null || !Moves.acting() || pending()) return false;
    final Play.State ps = Play.state();
    if (!Play.may(ps.active)) return false;
    final String enemy = Play.other(ps.active);
    final List<GamePiece> sel = selection();
    boolean mine = false;
    for (GamePiece a : attackers(sel, ps.active)) if (ps.type.equals(Moves.what(a))) mine = true;
    if (!mine) return false;
    final List<GamePiece> hit = new ArrayList<>();
    for (GamePiece q : clicked instanceof Stack ? ((Stack) clicked).asList() : Collections.singletonList(clicked)) {
      if (enemy.equals(Moves.side(q)) && Moves.what(q) != null) hit.add(q);
    }
    if (hit.isEmpty()) return false;
    final KeyBuffer kb = KeyBuffer.getBuffer();
    for (GamePiece q : new ArrayList<>(kb.asList())) {
      for (GamePiece r : q instanceof Stack ? ((Stack) q).asList() : Collections.singletonList(q)) {
        // one target hex at a time: units clicked in another hex before are let go
        if (enemy.equals(Moves.side(r)) && loc(r) != loc(hit.get(0))) kb.remove(r);
      }
    }
    for (GamePiece q : hit) kb.add(q);
    return true;
  }

  static int sum(List<Integer> xs) { int n = 0; for (int x : xs) n += x; return n; }

  /** The target (other than i) with the most points, if it can give one (it keeps at least 1), or -1. */
  static int most(List<Integer> pts, int i) {
    int best = -1;
    for (int j = 0; j < pts.size(); j++) if (j != i && pts.get(j) > 1 && (best < 0 || pts.get(j) > pts.get(best))) best = j;
    return best;
  }

  static String zoneOf(Pending p) {
    final List<GamePiece> tg = p.pieces(p.targets);
    return tg.isEmpty() ? "" : Terrain.zone(Moves.main(), loc(tg.get(0)));
  }

  /** The card's lines about attacking, or null. */
  static String hint() {
    final Pending p = Pending.get();
    if (p == null) {
      final String none = Moves.acting() ? whyNone(selection()) : null;
      if (none != null) return none + ".";
      return Moves.acting() ? "To attack: select your attacking unit or stack, then click the detected enemy target: the attacks"
                              + " open to them are offered by the target and on this card." : null;
    }
    final List<GamePiece> tg = p.pieces(p.targets);
    final List<String> lines = new ArrayList<>();
    for (int i = 0; i < tg.size(); i++) lines.add(Moves.name(tg.get(i)) + " " + p.points.get(i));
    if (p.hits > 0) {
      return p.kind + " attack: the defender's Anti-Air damages " + p.hits + (p.hits == 1 ? " air unit" : " air units")
             + " of the attacking stack (10.5 step 6): click the one" + (p.hits == 1 ? "" : "s") + " to damage.";
    }
    return p.kind + " attack, " + p.total() + " points: " + String.join(", ", lines) + "."
           + (tg.size() > 1 ? " Share them out with the + buttons." : "")
           + (p.tc > 0 ? " Tactical Coordination +" + p.tc + "." : "")
           + (p.def == null ? " Then Fire." : " Defense modifier " + p.def + ": re-share the points if you wish, then resolve the attacks.");
  }

  // ------------------------------------------------------------------ running it

  private static final Random DIE = new Random();
  /** For the tests: the next rolls. */
  static final java.util.Deque<Integer> rigged = new java.util.ArrayDeque<>();
  static int roll() { return rigged.isEmpty() ? DIE.nextInt(10) : rigged.poll(); }

  static Command run(String action, String arg, List<String> log) {
    switch (action) {
    case "atk": return declare(arg, log);
    case "atkMore": return more(arg);
    case "atkTc": { final Pending p = Pending.get(); p.tc++; return p.save(); }
    case "atkMode": return mode(arg, log);
    case "atkOff": log.add(Pending.get().side + " calls off the attack before any die is rolled."); return Play.set("Attack", "");
    case "atkHit": return hit(arg, log);
    case "atkFire": return fire(log);
    default: return new NullCommand();
    }
  }

  static Command declare(String kind, List<String> log) {
    final List<GamePiece> sel = selection();
    final Play.State ps = Play.state();
    final String side = ps.active, enemy = Play.other(side);
    final List<GamePiece> act = activating(sel, side), tg = targets(sel, enemy);
    final int to = loc(tg.get(0));
    final List<GamePiece> fire = firing(kind, attackers(sel, side), to);
    // the activation: these units now, if they were not the current one (4.2)
    Command c = new NullCommand();
    final Moves.State st = Moves.State.now();
    final Set<String> ids = ids(act);
    if (!ids.equals(st.current)) {
      st.done.addAll(st.current);
      st.current.clear();
      st.current.addAll(ids);
      st.full = false;
      int ma = Integer.MAX_VALUE;
      for (GamePiece p : act) ma = Math.min(ma, Moves.allowance(p));
      st.left = ma == Integer.MAX_VALUE ? 0 : ma;
      c = c.append(Play.set("Moves", st.toString()));
    }
    final Pending p = new Pending();
    p.kind = kind; p.side = side;
    final int dist = Terrain.distance(loc(attackers(sel, side).get(0)), to);
    for (GamePiece u : fire) { p.firing.add(u.getId()); p.modes.add(Logi.defaultMode(kind, u, dist)); }
    for (GamePiece t : tg) p.targets.add(t.getId());
    final int total = p.total();
    for (int i = 0; i < tg.size(); i++) p.points.add(total / tg.size() + (i < total % tg.size() ? 1 : 0));
    log.add(side + " declares " + (ASW.equals(kind) || SSM.equals(kind) ? "an" : "a") + " " + kind + " attack by " + Moves.names(fire) + " (" + total
            + " points) on " + enemy + "'s " + Moves.names(tg) + " in " + Terrain.place(Moves.main(), to) + " (" + rule(kind) + ").");
    c = c.append(p.save());
    // nothing to choose: one target and no Tactical Coordination to add
    if (tg.size() == 1 && coordination(side, Terrain.zone(Moves.main(), to)).isEmpty()
        && Logi.modeChoices(kind, fire, p.modes, dist, side).isEmpty()) c = c.append(fire(log));
    return c;
  }

  /** A firing unit's SSM type or intensive/maximum attack changed (20.2, 20.3): "index:mode". */
  static Command mode(String arg, List<String> log) {
    final Pending p = Pending.get();
    final int i = Integer.parseInt(arg.substring(0, arg.indexOf(':')));
    final String m = arg.substring(arg.indexOf(':') + 1);
    if (i < 0 || i >= p.modes.size()) return new NullCommand();
    p.modes.set(i, m);
    final GamePiece u = Detect.byId(p.firing.get(i));
    log.add(p.side + ": " + (u == null ? "a unit" : Moves.name(u)) + " will make " + (Logi.how(m) == 'i' ? "an intensive" : Logi.how(m) == 'm' ? "a maximum" : "a normal")
            + " attack" + (u == null || Logi.type(m) == 1 || Logi.type(m) == 0 ? "" : " with " + Logi.typeName(u, Logi.type(m))) + ", value "
            + (u == null ? 0 : Logi.modeValue(p.kind, u, m, p.distance())) + " (20.2, 20.3).");
    final int total = p.total(), n = p.points.size();
    for (int k = 0; k < n; k++) p.points.set(k, total / n + (k < total % n ? 1 : 0));
    return p.save();
  }

  static String rule(String kind) {
    return SSM.equals(kind) ? "10.4" : TORPEDO.equals(kind) ? "10.3" : BOMBING.equals(kind) ? "10.5" : "10.6";
  }

  static Command more(String arg) {
    final Pending p = Pending.get();
    final int i = Integer.parseInt(arg.substring(0, arg.indexOf(':'))), n = Integer.parseInt(arg.substring(arg.indexOf(':') + 1));
    for (int k = 0; k < n; k++) {
      final int j = most(p.points, i);
      if (j < 0) break;
      p.points.set(j, p.points.get(j) - 1);
      p.points.set(i, p.points.get(i) + 1);
    }
    return p.save();
  }

  /** The defender's die (Torpedo, SSM, Bombing), then each attack; Bombing may first damage the attacking stack. */
  static Command fire(List<String> log) {
    final Pending p = Pending.get();
    final List<GamePiece> tg = p.pieces(p.targets), fire = p.pieces(p.firing);
    final String enemy = Play.other(p.side);
    final int to = loc(tg.get(0));
    final Map main = Moves.main();
    Command c = new NullCommand();
    if (p.def == null) {
      c = c.append(Logi.expend(p.kind, fire, p.modesOf(fire), log));   // the roster boxes the attack uses (20.2 to 20.4)
      if (p.tc > 0) {
        final List<GamePiece> tcs = coordination(p.side, Terrain.zone(main, to)).subList(0, p.tc);
        log.add(p.side + " adds Tactical Coordination +" + p.tc + " (" + Moves.names(tcs) + "; 7.4).");
        for (GamePiece a : tcs) c = c.append(Strat.home(a, log, "7.4"));
      }
      p.def = ASW.equals(p.kind) ? 0 : defend(p, tg, fire, to, log);
      if (BOMBING.equals(p.kind)) {
        final int hits = p.def >= 9 ? 2 : p.def >= 5 ? 1 : 0;
        if (hits > 0) {
          if (fire.size() == 1 && hits == 2) {
            log.add("Defense modifier " + p.def + ": the only attacking air unit, " + Moves.name(fire.get(0)) + ", is destroyed (10.5 step 6).");
            c = c.append(destroy(fire.get(0)));
            return c.append(Play.set("Attack", "")).append(done(p, log));
          }
          if (fire.size() <= hits) {
            log.add("Defense modifier " + p.def + ": " + hits + (hits == 1 ? " air unit" : " air units") + " of the attacking stack damaged (10.5 step 6).");
            for (GamePiece u : fire) c = c.append(damage(u, log));
            return c.append(reshare(p, log));
          }
          p.hits = hits;
          log.add("Defense modifier " + p.def + ": " + hits + (hits == 1 ? " air unit" : " air units") + " of the attacking stack must be"
                  + " damaged (10.5 step 6): " + p.side + " chooses which on the card.");
          return c.append(p.save());
        }
      }
    }
    return c.append(resolve(p, tg, fire, to, log));
  }

  /** After damage to the attacking air units: the points left, re-shared over the same targets (10.5 step 7). */
  static Command reshare(Pending p, List<String> log) {
    final int total = p.total();
    int have = sum(p.points);
    while (have > total) {
      int j = 0;
      for (int k = 1; k < p.points.size(); k++) if (p.points.get(k) > p.points.get(j)) j = k;
      if (p.points.get(j) <= 1) break;
      p.points.set(j, p.points.get(j) - 1);
      have--;
    }
    if (p.pieces(p.firing).isEmpty() || total == 0) {
      log.add("No attacking air units are left: the attack is over.");
      return Play.set("Attack", "").append(done(p, log));
    }
    log.add("The Bombing value is now " + total + ": the points are re-shared over the same targets; change them with the"
            + " + buttons, then resolve the attacks (10.5 step 7).");
    return p.save();
  }

  /** One attacking air unit chosen for the Defense modifier's damage (10.5 step 6). */
  static Command hit(String id, List<String> log) {
    final Pending p = Pending.get();
    final GamePiece u = Detect.byId(id);
    if (u == null) return new NullCommand();
    p.hitIds.add(id);
    p.hits--;
    final boolean gone = Combat.life(u) == 1;
    Command c = damage(u, log);
    if (gone) p.firing.remove(id);
    if (p.hits > 0) return c.append(p.save());
    p.hitIds.clear();
    return c.append(reshare(p, log));
  }

  /** The defender's combined value and die roll (10.3 steps 4-5, 10.4 and 10.5 steps 5-6); returns the Defense modifier. */
  static int defend(Pending p, List<GamePiece> tg, List<GamePiece> fire, int to, List<String> log) {
    final String enemy = Play.other(p.side);
    final List<GamePiece> all = ships(to, enemy);
    final List<String> parts = new ArrayList<>();
    final List<GamePiece> aaa = new ArrayList<>();   // the ships whose Area Anti-Air is used: an AAA box each (20.2)
    int value = 0;
    if (TORPEDO.equals(p.kind)) {
      final List<GamePiece> asw = new ArrayList<>(all);
      asw.addAll(subsIn(to, enemy));
      asw.removeIf(u -> asw(u) <= 0 || !Logi.aswDefends(u));   // no ASW boxes left: no ASW in defence (20.2, 20.3)
      asw.sort((a, b) -> asw(b) - asw(a));
      while (asw.size() > 5) asw.remove(asw.size() - 1);
      for (GamePiece u : asw) value += asw(u);
      parts.add("ASW " + value + (asw.isEmpty() ? "" : " (" + Moves.names(asw) + ")"));
    }
    else {
      int area = 0, close = 0, under = 0, passed = 0;
      if (!"fiord".equals(Terrain.kind(to))) for (GamePiece u : all) if (Logi.areaAA(u) && areaAA(u) > 0) { area += areaAA(u); aaa.add(u); }
      final Set<GamePiece> counted = new LinkedHashSet<>(tg);
      for (GamePiece t : tg) close += pos(closeAA(t));
      for (GamePiece t : tg) {
        final GamePiece b = beneath(t);
        if (b != null && counted.add(b)) under += pos(closeAA(b));
      }
      if (SSM.equals(p.kind) && !fire.isEmpty() && Terrain.distance(loc(fire.get(0)), to) > 1) {
        final List<Integer> path = line(loc(fire.get(0)), to);
        for (int i = 1; i < path.size() - 1; i++) {
          for (GamePiece u : ships(path.get(i), enemy)) if (Logi.areaAA(u) && areaAA(u) > 0) { passed += areaAA(u); aaa.add(u); }
        }
      }
      if (BOMBING.equals(p.kind)) {
        // D: the ships in the hexes the air units flew through on their way (10.5 step 5D), each hex once
        final Set<Integer> seen = new LinkedHashSet<>();
        final List<Integer> path = Flight.State.get().path;
        for (int i = 1; i < path.size(); i++) {
          final int h = path.get(i);
          if (h != to && seen.add(h)) for (GamePiece u : ships(h, enemy)) if (Logi.areaAA(u) && areaAA(u) > 0) { passed += areaAA(u); aaa.add(u); }
        }
      }
      int cap = 0;
      if (SSM.equals(p.kind)) {
        final List<String> cp = new ArrayList<>();
        cap = Cap.ssmDefense(enemy, to, cp);   // 8.3, 10.4 step 5
      }
      value = area + close + under + passed + cap;
      if (cap > 0) parts.add("the CAP mission over them " + cap);
      parts.add("Area Anti-Air " + area + ("fiord".equals(Terrain.kind(to)) ? " (none in a fiord hex)" : ""));
      parts.add("the targets' Close Anti-Air " + close);
      if (under > 0) parts.add("Close Anti-Air of the units beneath them " + under);
      if (passed > 0) parts.add("Area Anti-Air of ships the " + (BOMBING.equals(p.kind) ? "air units flew over " : "missiles passed ") + passed);
    }
    if (value <= 0) {
      log.add(enemy + " has no " + (TORPEDO.equals(p.kind) ? "ASW" : "Anti-Air") + " value there: no Defense roll, Defense modifier 0.");
      return 0;
    }
    for (GamePiece u : aaa) Play.hooks = Play.hooks.append(Logi.use(u, "aaa", 1, "20.2", log));
    final int roll = roll();
    int mod = 0;
    final List<String> why = new ArrayList<>();
    boolean anyTF = false, anyGroup = false;
    for (GamePiece t : tg) { final GamePiece g = group(t); if (g != null) anyGroup = true; if (taskForce(g)) anyTF = true; }
    if (anyTF) { mod += 2; why.add("+2, a target in a Task Force"); }
    else if (tg.size() == 1 && all.size() == 1) { mod -= 3; why.add("-3, the only surface unit in the hex"); }
    else if (!anyGroup) { mod -= 1; why.add("-1, no target in a Task Group or Force"); }
    final int d = defense(roll + mod, value);
    log.add(enemy + "'s Defense: " + String.join(", ", parts) + "; total " + value + ", column " + COLUMN_NAMES[column(value)]
            + ". Die " + roll + (why.isEmpty() ? "" : " (" + String.join("; ", why) + ")") + ": Defense modifier " + d + " ("
            + rule(p.kind) + ").");
    return d;
  }

  /** The unit directly beneath a target in its stack (10.4 step 5C), or null. */
  static GamePiece beneath(GamePiece t) {
    final Stack s = t.getParent();
    if (s == null) return null;
    final List<GamePiece> l = s.asList();
    for (int i = l.indexOf(t) - 1; i >= 0; i--) if (ship(l.get(i)) && Moves.side(l.get(i)).equals(Moves.side(t))) return l.get(i);
    return null;
  }

  /** Each attack on its target, in turn (10.3 steps 6-7, 10.4 steps 7-9, 10.5 steps 7-8, 10.6 steps 3-4). */
  static Command resolve(Pending p, List<GamePiece> tg, List<GamePiece> fire, int to, List<String> log) {
    Command c = new NullCommand();
    boolean adjacent = false;
    if (SSM.equals(p.kind)) {
      for (int n : Terrain.neighbours(to)) if (n >= 0 && !ships(n, p.side).isEmpty()) adjacent = true;
    }
    for (int i = 0; i < tg.size(); i++) {
      final GamePiece t = tg.get(i);
      if (t.getMap() == null) continue;
      final int pts = p.points.get(i);
      final int roll = roll();
      int r = roll + p.tc - p.def;
      final List<String> why = new ArrayList<>();
      if (p.tc > 0) why.add("+" + p.tc + " Tactical Coordination");
      if (p.def != 0) why.add("-" + p.def + " Defense modifier");
      if ((SSM.equals(p.kind) || TORPEDO.equals(p.kind)) && "fiord".equals(Terrain.kind(to))) { r -= 3; why.add("-3 fiord hex"); }
      if (SSM.equals(p.kind) && !adjacent) { r -= 2; why.add("-2 no " + p.side + " surface unit next to the target"); }
      final List<String> dw = new ArrayList<>();
      final int res = crt(r, pts), def = Logi.defense(t, defenseValue(t), dw);   // out of fuel, replenishing (20.5, 20.6)
      final String head = Moves.name(t) + " (Defense " + def + (dw.isEmpty() ? "" : ": " + String.join(", ", dw)) + ") attacked with " + pts + " points: die " + roll
                          + (why.isEmpty() ? "" : " " + String.join(", ", why) + " = " + r) + ", column " + COLUMN_NAMES[column(pts)]
                          + ": result " + res;
      if (res >= def || 2 * res >= def && (Moves.reversed(t) || Combat.life(t) == 1)) {
        log.add(head + ": " + (air(t) ? "destroyed" : "sunk") + " (11.1).");
        final String disp = "CV".equals(Moves.type(t)) ? Flight.display(t) : null;
        c = c.append(destroy(t));
        if (disp != null) c = c.append(Flight.carrierLost(disp, log));
      }
      else if (2 * res >= def) {
        log.add(head + ": damaged (11.1).");
        c = c.append(t.keyEvent(Moves.FLIP));
      }
      else log.add(head + ": no effect (11.1).");
    }
    return c.append(Play.set("Attack", "")).append(done(p, log));
  }

  /** After the attack: its record for the activation's limit, ASW's once a segment, the attacker's detection (9.2). */
  static Command done(Pending p, List<String> log) {
    final Moves.State st = Moves.State.now();
    final String key = Moves.segKey(), act = String.join(",", st.current);
    final String[] f = Play.prop("Attacks").split("\\|", -1);
    final String before = f.length >= 3 && f[0].equals(key) && f[1].equals(act) ? f[2] : "";
    Command c = Play.set("Attacks", key + "|" + act + "|" + before + (before.isEmpty() ? "" : ",") + p.kind);
    final int nor = Flight.norwegianStrikers(p.pieces(p.firing), p.kind).size();
    if (nor > 0) {
      c = c.append(Flight.countNorwegian(nor));
      log.add(nor + " non-Norwegian air " + (nor == 1 ? "unit" : "units") + " from a Norwegian airfield attacked: "
              + Math.max(0, Flight.norwegianLeft()) + " more may this Action Phase (10.2).");
    }
    if (ASW.equals(p.kind)) {
      final String type = Play.state().type;
      if (!Play.SUBMARINE.equals(type)) {
        final Set<String> hit = aswHit();
        hit.addAll(p.targets);
        c = c.append(Play.set("AswHit", key + "|" + String.join(",", hit)));
      }
    }
    // 9.2 Action Phase 1: a surface unit or submarine that attacked, in an enemy Limited Detection Zone, is detected
    final List<GamePiece> seen = new ArrayList<>();
    for (GamePiece u : p.pieces(p.firing)) {
      if (air(u) || u.getMap() == null || BOMBING.equals(p.kind)) continue;
      if (Detect.detected(u)) continue;
      final GamePiece g = ship(u) ? group(u) : null;
      final GamePiece where = g != null ? g : u;
      if (Detect.watchedFrom(where) >= 0 && !seen.contains(where)) seen.add(where);
    }
    if (!seen.isEmpty()) {
      log.add(Moves.names(seen) + (seen.size() == 1 ? " is" : " are") + " in an enemy Limited Detection Zone after attacking:"
              + " a Local Detection marker (9.2).");
      c = c.append(Detect.mark(seen, Detect.LOCAL));
    }
    return c.append(Detect.sync());
  }

  static Command damage(GamePiece u, List<String> log) { return Combat.damage(u, log); }

  static Command destroy(GamePiece u) {
    final Command c = new RemovePiece(u);
    c.execute();
    return c;
  }

}
