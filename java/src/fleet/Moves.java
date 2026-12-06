package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.build.widget.PieceSlot;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.counters.GamePiece;
import VASSAL.counters.PieceCloner;
import VASSAL.counters.Stack;

import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.swing.KeyStroke;

/**
 * Movement (rule 5.0) and the activation of units (4.2 to 4.4), checked on every move on the main map
 * ({@link RulesMover}). In the Action Phase the active player moves units of the type he declared: each unit or stack
 * is activated once in the segment and may move up to its Movement Allowance (the lowest in a stack, 5.1), by sea for
 * ships and submarines (5.2, 5.3: no land, pack ice for SN and SB only, fiords stop them and halve a start there,
 * never across an all-land hexside, Norwegian ships within six hexes of Norway's coast) and anywhere for aircraft,
 * which begin and end on a friendly airfield (5.4). No ship or submarine ends with enemy units or in an enemy base
 * (5.2, 5.5); at most four INT and ATK units at an airfield (6.0); at most 12 surface combat units in a hex when the
 * player is done (6.0).
 *
 * <p>A move that breaks a rule is put back at once, with the reason on the map's card and in the chat (the Fleet
 * series rule: refuse an illegal action at the earliest point the player can still fix it); units dragged along that
 * cannot move now (another side's, another type's) are left where they were, and the log says so. Back takes back the
 * last move. Before the game's first phase, counters move freely (setting up).
 */
public final class Moves {
  private Moves() { }

  static final Set<String> COMBAT = new LinkedHashSet<>(Arrays.asList("CV", "CG", "CL", "DD", "FF", "BB", "PC"));
  static final Set<String> TYPES = new LinkedHashSet<>(Arrays.asList(
    "CV", "CG", "CL", "DD", "FF", "BB", "PC", "AA", "TK", "AM", "ST", "CS", "CR", "AN",
    "SN", "SS", "SB", "INT", "ATK", "RCN", "EW", "AEW"));

  /** The last refusal, for the map's card (empty when the last move was fine). */
  public static String lastRefusal = "";
  /** What the last move wrote to the chat (for the tests and a bot). */
  public static String lastLog = "";

  static Map main() {
    final GameModule gm = GameModule.getGameModule();
    if (gm == null) return null;
    final List<Map> maps = gm.getComponentsOf(Map.class);
    return maps.isEmpty() ? null : maps.get(0);
  }

  // ------------------------------------------------------------------ the units

  /** Surface, Submarine or Air for a unit; null for a marker (rule 2.3). Task Force markers are surface units (6.2). */
  static String what(GamePiece p) {
    final Object g = p.getProperty("Group");
    if (Play.SURFACE.equals(g) || "Task Forces".equals(g)) return Play.SURFACE;
    if (Play.SUBMARINE.equals(g)) return Play.SUBMARINE;
    if (Play.AIR.equals(g)) return Play.AIR;
    return null;
  }

  static String side(GamePiece p) { final Object s = p.getProperty("Side"); return s == null ? "" : s.toString(); }

  static String name(GamePiece p) { return p.getName(); }

  /** The unit's type from its name (CV, DD, SN, INT ...; 2.4). */
  static String type(GamePiece p) {
    for (String w : name(p).split(" ")) if (TYPES.contains(w)) return w;
    return "";
  }

  static boolean taskForce(GamePiece p) { return "Task Forces".equals(p.getProperty("Group")); }
  static boolean reversed(GamePiece p) { return "2".equals(String.valueOf(p.getProperty("Face_Level"))); }

  /** The Movement Allowance printed on the counter's face now up (5.1); a Group's is its slowest ship's (6.2). */
  static int allowance(GamePiece p) {
    if (taskForce(p)) {
      int min = Integer.MAX_VALUE;
      for (GamePiece q : inGroup(p)) min = Math.min(min, allowance(q));
      return min == Integer.MAX_VALUE ? 0 : min;
    }
    final int[] a = Terrain.MA.get(name(p));
    if (a == null) return 0;
    return Logi.allowance(p, reversed(p) && a[1] >= 0 ? a[1] : a[0]);   // out of fuel: one hex (20.5)
  }

  /** The ships of a Group: those in its boxes on the Task Force Display (6.2). */
  static List<GamePiece> inGroup(GamePiece tf) {
    Terrain.load();
    final String n = name(tf).replaceAll("\\D", "");
    final List<Integer> boxes = Terrain.TF_BOXES.getOrDefault(side(tf) + " " + n, Collections.emptyList());
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : leaves(main())) {
      if (p.getMap() != null && boxes.contains(Terrain.hexAt(p.getPosition())) && Play.SURFACE.equals(what(p)) && !taskForce(p)) out.add(p);
    }
    return out;
  }

  static List<GamePiece> leaves(Map m) {
    final List<GamePiece> out = new ArrayList<>();
    if (m == null) return out;
    for (GamePiece p : m.getPieces()) {
      if (p instanceof Stack) out.addAll(((Stack) p).asList()); else out.add(p);
    }
    return out;
  }

  /** The units (not markers) in a hex of the main map. */
  static List<GamePiece> unitsIn(int hex) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : leaves(main())) if (what(p) != null && Terrain.hexAt(p.getPosition()) == hex) out.add(p);
    return out;
  }

  // ------------------------------------------------------------------ the activations of this Action Segment

  /** Global property Moves: segment key | units done | the units of the current activation | hexes left | full speed. */
  static final class State {
    String seg = "";
    final Set<String> done = new LinkedHashSet<>(), current = new LinkedHashSet<>();
    int left;
    boolean full;

    static State now() {
      final State st = new State();
      final String key = segKey();
      final String[] f = Play.prop("Moves").split("\\|", -1);
      if (f.length >= 5 && f[0].equals(key)) {
        for (String s : f[1].split(",")) if (!s.isEmpty()) st.done.add(s);
        for (String s : f[2].split(",")) if (!s.isEmpty()) st.current.add(s);
        try { st.left = Integer.parseInt(f[3]); } catch (NumberFormatException ignored) { }
        st.full = "1".equals(f[4]);
      }
      st.seg = key;
      return st;
    }

    @Override public String toString() {
      return seg + "|" + String.join(",", done) + "|" + String.join(",", current) + "|" + left + "|" + (full ? "1" : "0");
    }
  }

  /** The current player's turn in the Action Phase: Game Turn, segment, side and type. */
  static String segKey() {
    final Play.State s = Play.state();
    return s.turn + "-" + s.phase + "-" + s.segment + "-" + s.active + "-" + s.type;
  }

  /** Is the active player moving units now (the Action Phase, after he declared a unit type)? */
  static boolean acting() {
    final Play.State s = Play.state();
    return s.phase >= 0 && "K".equals(Play.PHASES.get(s.phase).id) && (s.step == 2 || s.step == 4) && !s.type.isEmpty();
  }

  /** Before the first phase of the game: the counters are being set up and move freely. */
  static boolean settingUp() {
    final Play.State s = Play.state();
    return s.phase < 0 && s.turn <= 1;
  }

  // ------------------------------------------------------------------ the check of one move

  /** One piece dragged: where it was. */
  static final class From {
    final GamePiece piece;
    final Map map;
    final Point at;
    From(GamePiece piece) { this.piece = piece; this.map = piece.getMap(); this.at = piece.getPosition(); }
  }

  /** The pieces of a drag, before they move (RulesMover). */
  static List<From> before(Collection<GamePiece> dragged) {
    final List<From> out = new ArrayList<>();
    for (GamePiece g : dragged) {
      for (GamePiece q : g instanceof Stack ? ((Stack) g).asList() : Collections.singletonList(g)) out.add(new From(q));
    }
    return out;
  }

  /** Back: the moves taken this player's turn in the segment (the move's command, the Moves state before it). */
  static final java.util.Deque<Object[]> back = new java.util.ArrayDeque<>();

  static boolean canBack() { return !back.isEmpty() && segKey().equals(back.peek()[2]); }

  /**
   * After Vassal moved the pieces (RulesMover): checks the move by the rules. Returns the command to send (the move,
   * with any units put back and the log), or null if the move is refused (the caller undoes it).
   */
  static Command after(List<From> from, Command moved, Map map) {
    lastRefusal = "";
    attempt = "";
    if (map != main() || from.isEmpty()) return moved;
    Terrain.load();
    final List<From> units = new ArrayList<>();
    for (From f : from) if (what(f.piece) != null && f.map == map) units.add(f);
    if (units.isEmpty()) return moved;                    // markers, and counters new from the palette, move freely
    if (settingUp() || Play.prop("Play").isEmpty()) return moved;

    final int to = Terrain.hexAt(units.get(0).piece.getPosition());
    final boolean toMap = Terrain.onMap(to);
    final List<GamePiece> tried = new ArrayList<>();
    for (From f : units) tried.add(f.piece);
    attempt = "Move " + names(tried) + " to " + (toMap ? Terrain.place(map, to) : Terrain.zone(map, to));
    final List<From> mapMoves = new ArrayList<>();
    String launch = null;                                  // the carrier display the air units take off from (5.4)
    for (From f : units) {
      final int h = Terrain.hexAt(f.at);
      final String fromZone = Terrain.zone(map, h);
      if (!Terrain.onMap(h) && Cap.box(fromZone, side(f.piece)) != null && !Terrain.zone(map, to).contains("CAP Display")) {
        return Cap.takeBack(units, moved);                 // taken off CAP in the CAP Phase (8.1)
      }
      if (!Terrain.onMap(h)) {
        // from a display: a carrier's aircraft take off from their carrier's hex (4.2, 5.4)
        if (!toMap && Terrain.zone(map, to).contains(" CAP Display, ")) return Cap.assign(units, Terrain.zone(map, to), moved);
        if (acting() && Play.AIR.equals(what(f.piece)) && fromZone.endsWith("Carrier Display") && toMap) {
          final int c = Flight.carrierHex(fromZone);
          if (c < 0) return refuse("The carrier of the " + fromZone + " is not on the map");
          if (launch != null && Flight.carrierHex(launch) != c) return refuse("Air units of carriers in different hexes are activated separately (4.3)");
          if ("fiord".equals(Terrain.kind(c))) return refuse("Carrier-based air units cannot be activated in a fiord hex (Terrain Chart)");
          launch = fromZone;
          mapMoves.add(f);
        }
        continue;
      }
      if (!toMap) {
        if (Terrain.zone(map, to).contains(" CAP Display, ")) return Cap.assign(units, Terrain.zone(map, to), moved);   // 8.1
        if (acting() && Play.AIR.equals(what(f.piece)) && Terrain.zone(map, to).endsWith("Carrier Display")) {
          return land(units, Terrain.zone(map, to), moved);
        }
        continue;                                          // to a display (Task Forces, CAP): the player's own step
      }
      mapMoves.add(f);
    }
    if (mapMoves.isEmpty()) return moved;
    if (!acting()) return refuse("Units move only when activated, in the Action Phase (4.2)");
    if (Cap.holds() != null) return refuse(Cap.holds());

    final Play.State ps = Play.state();
    final int start = launch != null ? Flight.carrierHex(launch) : Terrain.hexAt(mapMoves.get(0).at);
    for (From f : mapMoves) {
      if (launch == null && Terrain.hexAt(f.at) != start) return refuse("Units in different hexes are activated separately (4.3)");
      if (launch != null && Terrain.onMap(Terrain.hexAt(f.at))) return refuse("Units in different places are activated separately (4.3)");
    }
    // the units that may move now: the active side's, of the declared type; the rest go back where they were
    final List<GamePiece> go = new ArrayList<>();
    final List<From> stay = new ArrayList<>();
    for (From f : mapMoves) {
      if (ps.active.equals(side(f.piece)) && ps.type.equals(what(f.piece))) go.add(f.piece); else stay.add(f);
    }
    if (go.isEmpty()) {
      final GamePiece p = mapMoves.get(0).piece;
      return refuse(!ps.active.equals(side(p))
                    ? "It is " + ps.active + "'s turn to activate units: " + side(p) + " units wait (4.1)"
                    : ps.active + " activated " + Play.typeWord(ps.type) + " units in this Action Segment: only those move (4.1)");
    }
    final String what = ps.type;
    if (Play.SUBMARINE.equals(what) && go.size() > 1) return refuse("Submarines are activated one at a time (4.3): move one");
    if (Play.AIR.equals(what) && go.size() > 4) return refuse("At most four air units are activated together (4.3)");
    if (Play.SURFACE.equals(what) && go.size() > 1) {
      for (GamePiece p : go) if (taskForce(p)) return refuse("A Task Group or Task Force is activated on its own (6.1)");
    }

    // the activation: a new one, or the units of the current one moving on
    final State st = State.now();
    final String before = st.toString(), flightBefore = Play.prop("Flight");
    final Set<String> ids = new LinkedHashSet<>();
    for (GamePiece p : go) ids.add(p.getId());
    for (GamePiece p : go) {
      if (st.done.contains(p.getId())) return refuse(name(p) + " has already been activated in this Action Segment (4.2)");
    }
    int ma = Integer.MAX_VALUE;
    for (GamePiece p : go) ma = Math.min(ma, allowance(p));
    final String startKind = Terrain.kind(start);
    boolean fresh = !ids.equals(st.current);
    final Flight.State flBefore = Flight.State.get();
    Flight.State fl = flBefore;
    if (fresh) {
      for (String id : ids) {
        if (st.current.contains(id)) return refuse("Units activated together move and stop together (5.1): move the whole stack");
      }
      if (Flight.stillOut() != null) return refuse(Flight.stillOut());
      if (Logi.whyNot(go) != null) return refuse(Logi.whyNot(go));   // replenished this turn (20.6)
      if (taskForce(go.get(0)) && ma == 0) return refuse(name(go.get(0)) + " has no ships in its boxes on the Task Force Display (6.2)");
      st.done.addAll(st.current);
      st.current.clear();
      st.current.addAll(ids);
      st.full = false;
      int left = ma;
      if (!Play.AIR.equals(what) && "fiord".equals(startKind)) left = (ma + 1) / 2;             // 5.2, 5.3
      if (Play.SUBMARINE.equals(what) && "pack".equals(startKind)) left = Math.min(ma, 1);       // 5.3
      st.left = left;
      if (Play.AIR.equals(what)) fl = startAt(mapMoves, go, start);
    }
    else if (Play.AIR.equals(what) && launch != null) {
      // the units of this activation took off before and landed: their flight is over (5.4)
      return refuse(names(go) + " already flew in this activation and landed (5.4)");
    }
    final Terrain.Mover mover = mover(go);
    final boolean mayFull = Play.SUBMARINE.equals(what) && !st.full && !"pack".equals(startKind);
    final java.util.Map<Integer, Integer> reach = Terrain.reach(start, st.left + (mayFull ? 1 : 0), mover);
    final Integer any = reach.get(to);
    if (any == null) return refuse("Not there: " + Terrain.whyNot(start, to, st.left, mover));
    int d = any;
    // within the enemy's Detection Zones the unit moves one hex at a time, so that each step is checked (9.2; Mark)
    final Detection watch = Play.AIR.equals(what) ? null : new Detection(ps.active, what);
    if (watch != null && d > 1) {
      final Integer clear = Terrain.reach(start, st.left + (mayFull ? 1 : 0), mover, watch::detects).get(to);
      if (clear == null) {
        return refuse("On the way there it would be detected (9.2): within enemy Detection Zones move it one hex at a"
                      + " time, clicking each hex in turn, so that every step is checked");
      }
      d = clear;
    }
    boolean fullNow = false;
    if (d > st.left) { fullNow = true; st.full = true; st.left += 1; }
    // where the move ends
    final String side = ps.active;
    if (Play.AIR.equals(what)) {
      // they may stop anywhere on the way, as long as they can still get home: a friendly airfield, or their own
      // carrier for carrier-based units (5.4)
      int far = 0;
      String farOrigin = null;
      for (GamePiece p : go) {
        final String o = fl.origin.get(p.getId());
        final int k = Flight.toHome(to, o, side);
        if (k > far) { far = k; farOrigin = o; }
      }
      if (far > st.left - d) {
        return refuse("From there " + names(go) + " could not get back to " + (Flight.carrierBased(farOrigin) ? (go.size() == 1 ? "its carrier" : "their carrier")
                      : "a friendly airfield") + " with the " + (st.left - d) + (st.left - d == 1 ? " hex" : " hexes")
                      + " of Movement Allowance left (5.4)");
      }
      if (Terrain.friendlyAirfield(to, side)) {
        int fighters = 0;
        for (GamePiece q : unitsIn(to)) if (side.equals(side(q)) && ("INT".equals(type(q)) || "ATK".equals(type(q)))) fighters++;
        if (fighters > 4) return refuse("At most four INT and ATK units at an airfield at any time (6.0)");
      }
      final String capWay = Cap.passes(start, to, side, fl.caps);
      if (capWay != null) return refuse(capWay);
      if (fl.rtb && Flight.toHome(to, fl.origin.get(go.get(0).getId()), side) >= Flight.toHome(start, fl.origin.get(go.get(0).getId()), side)) {
        return refuse(names(go) + " returns to base after the CAP combat: it flies only towards home (8.4)");
      }
      for (int h : Attack.line(start, to)) if (h != start) fl.path.add(h);
    }
    else {
      for (GamePiece q : unitsIn(to)) {
        if (!side.equals(side(q))) return refuse("Ships and submarines never end their move with enemy units (5.2, 6.0)");
      }
      if (Terrain.enemyBase(to, side)) return refuse("Units pass through an enemy base but never end their move there (5.5)");
    }
    st.left -= d;

    // accepted: the units left behind, the log, a full-speed submarine's Strategic Detection marker (each of these is
    // done here as it is made; Vassal already did the move itself)
    final Command tail = new NullCommand();
    final List<String> stayed = new ArrayList<>();
    for (From f : stay) {
      tail.append(map.placeOrMerge(f.piece, f.at));
      stayed.add(name(f.piece));
    }
    final StringBuilder names = new StringBuilder();
    for (GamePiece p : go) names.append(names.length() > 0 ? ", " : "").append(name(p));
    final List<String> log = new ArrayList<>();
    final String a = Terrain.place(map, start), b = Terrain.place(map, to);
    log.add(side + " moves " + names + " " + d + (d == 1 ? " hex" : " hexes") + (a.equals(b) ? " within " + a : " from " + a
            + " to " + b) + " (" + st.left + " of " + (ma + (st.full ? 1 : 0)) + " left; 5.1)");
    if ("fiord".equals(startKind) && fresh && !Play.AIR.equals(what)) log.add("Starting in a fiord halves the Movement Allowance (5.2).");
    if (mover.stops(to) && !Play.AIR.equals(what)) {
      log.add(("fiord".equals(Terrain.kind(to)) ? "Entering a fiord" : "Entering pack ice") + " ends the move (5.2, 5.3).");
      st.left = 0;
    }
    // Detection markers go with their units (9.2; Detect keeps them in step), and a step within the enemy's
    // Detection Zones may detect them
    if (fullNow) {
      log.add(names + " moves at full speed, one hex more than its Movement Allowance: a Strategic Detection marker goes on it (5.3).");
      tail.append(Detect.mark(go, Detect.STRAT));
    }
    if (watch != null && d == 1) {
      if (Play.SURFACE.equals(what) && Terrain.detectCoast(to) && "Soviet".equals(side)) {
        final boolean had = Detect.STRAT.equals(Detect.level(go.get(0)));
        log.add(names + " enters a coastal hex of " + (Terrain.data().norway.contains(to) ? "Norway" : "Great Britain")
                + (had ? " (it already has a Strategic Detection marker; 9.2)."
                       : ": it is detected, and a Strategic Detection marker goes on it (9.2)."));
        tail.append(Detect.mark(go, Detect.STRAT));
      }
      final int by = watch.by(start, to);
      if (by >= 0 && Play.SURFACE.equals(what)) {
        final boolean had = Detect.detected(go.get(0));
        log.add(names + " moves directly from one hex of the Detection Zone of " + other(side) + " units in "
                + Terrain.place(map, by) + " to another" + (had ? " (it already has a Detection marker; 9.2)."
                                                               : ": it is detected, and a Local Detection marker goes on it (9.2)."));
        tail.append(Detect.mark(go, Detect.LOCAL));
      }
      else if (by >= 0) {
        log.add(names + " moves directly from one hex of the Limited Detection Zone of " + other(side) + " units in "
                + Terrain.place(map, by) + " to another: if those units have a combined ASW value of 6 or more, it is"
                + " detected and a Local Detection marker goes on it (9.2): if so, select it and click \"Detect it\" on the"
                + " card (the module does not read ASW values yet).");
      }
    }
    if (!stayed.isEmpty()) {
      log.add(String.join(", ", stayed) + " stay" + (stayed.size() == 1 ? "s" : "") + " where "
              + (stayed.size() == 1 ? "it was" : "they were") + ": only " + side + "'s " + Play.typeWord(what)
              + " units move now (4.1, 4.2).");
    }
    tail.append(Detect.sync());   // the markers of the units that moved, and of those left behind (9.2, 9.3)
    tail.append(Play.set("Moves", st.toString()));
    if (Play.AIR.equals(what)) tail.append(fl.save());
    if (Play.AIR.equals(what)) tail.append(Cap.interrupt(go, to, fl, log));
    if (Play.SURFACE.equals(what)) tail.append(Cap.sync(log));   // CAP markers go with their carriers (8.1)
    for (String l : log) {
      final Command chat = Play.chat("* " + l);
      chat.execute();
      tail.append(chat);
    }
    final Command c = moved == null ? tail : moved.append(tail);
    back.push(new Object[] {c, before, segKey(), flightBefore});
    lastLog = String.join("\n", log);
    Play.changed();
    return c;
  }

  /** A new flight for the air units taking off now: each one's airfield hex or carrier display, before the move (5.4). */
  static Flight.State startAt(List<From> from, List<GamePiece> go, int start) {
    final Flight.State fl = new Flight.State();
    final Map main = main();
    for (From f : from) {
      if (!go.contains(f.piece)) continue;
      final int h = Terrain.hexAt(f.at);
      fl.origin.put(f.piece.getId(), Terrain.onMap(h) ? "A" + h : "C" + Terrain.zone(main, h));
    }
    final Flight.State was = Flight.State.get();
    if (was.of(fl.origin.keySet())) fl.role = was.role;   // the role chosen before taking off (10.2)
    fl.path.add(start);
    return fl;
  }

  /** Air units of the current activation landing on their carrier's display (5.4): within reach of its hex. */
  static Command land(List<From> units, String display, Command moved) {
    if (!acting() || !Play.AIR.equals(Play.state().type)) return refuse("Air units land on carriers only at the end of their flight (5.4)");
    final State st = State.now();
    final Flight.State fl = Flight.State.get();
    final List<GamePiece> go = new ArrayList<>();
    int from = -1;
    for (From f : units) {
      if (!st.current.contains(f.piece.getId())) return refuse(name(f.piece) + " is not flying in the current activation (4.2)");
      final String o = fl.origin.get(f.piece.getId());
      if (!Flight.carrierBased(o)) return refuse("Air units not assigned to a carrier at the start of the game never land on one (5.4)");
      if (!o.substring(1).equals(display)) return refuse(name(f.piece) + " belongs to the " + o.substring(1) + " and lands only there (5.4)");
      from = Terrain.hexAt(f.at);
      go.add(f.piece);
    }
    final int c = Flight.carrierHex(display);
    if (c < 0) return refuse("Its carrier is no longer on the map");
    final int d = Terrain.distance(from, c);
    if (d > st.left) return refuse("The carrier is " + d + " hexes away; the Movement Allowance left is " + st.left + " (5.1, 5.4)");
    final String before = st.toString(), flightBefore = Play.prop("Flight");
    st.left -= d;
    for (int h : Attack.line(from, c)) if (h != from) fl.path.add(h);
    final Command tail = new NullCommand();
    tail.append(Play.set("Moves", st.toString()));
    tail.append(fl.save());
    final String l = Play.state().active + " lands " + names(go) + " on " + (go.size() == 1 ? "its" : "their") + " carrier ("
                     + display + ") after " + d + (d == 1 ? " hex" : " hexes") + " (5.4).";
    final Command chat = Play.chat("* " + l);
    chat.execute();
    tail.append(chat);
    final Command c2 = moved == null ? tail : moved.append(tail);
    back.push(new Object[] {c2, before, segKey(), flightBefore});
    lastLog = l;
    Play.changed();
    return c2;
  }

  static Terrain.Mover mover(List<GamePiece> go) {
    final Terrain.Mover m = new Terrain.Mover();
    m.what = what(go.get(0));
    m.packIce = Play.SUBMARINE.equals(m.what) && !"SS".equals(type(go.get(0)));
    for (GamePiece p : go) {
      if (taskForce(p)) { for (GamePiece q : inGroup(p)) if (name(q).startsWith("NO ")) m.norwegian = true; }
      else if (Play.SURFACE.equals(m.what) && name(p).startsWith("NO ")) m.norwegian = true;
    }
    return m;
  }

  static final KeyStroke FLIP = KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK);

  static String other(String side) { return Play.other(side); }

  /**
   * The enemy's Detection Zones for a unit of this side and kind (9.1): Limited, the hex and the six round it, for
   * every enemy surface unit and submarine; Extended, the next twelve, for enemy surface units only. A surface unit is
   * detected by either kind of zone; a submarine only by Limited Detection Zones (and the ASW value of 6, which is
   * checked by the players for now).
   */
  static final class Detection {
    final java.util.Map<Integer, Integer> zones = new HashMap<>();   // enemy hex -> the reach of its zone
    final boolean sovietSurface;

    Detection(String side, String what) {
      sovietSurface = "Soviet".equals(side) && Play.SURFACE.equals(what);
      for (GamePiece q : leaves(main())) {
        final String w = what(q);
        if (side.equals(side(q)) || w == null || Play.AIR.equals(w)) continue;
        final int h = Terrain.hexAt(q.getPosition());
        if (!Terrain.onMap(h)) continue;
        final int r = Play.SURFACE.equals(w) && Play.SURFACE.equals(what) ? 2 : 1;
        zones.merge(h, r, Math::max);
      }
    }

    /** The hex of enemy units whose zone holds both hexes (a step from one to the other detects), or -1. */
    int by(int a, int b) {
      for (java.util.Map.Entry<Integer, Integer> e : zones.entrySet()) {
        if (Terrain.distance(e.getKey(), a) <= e.getValue() && Terrain.distance(e.getKey(), b) <= e.getValue()) return e.getKey();
      }
      return -1;
    }

    /** A step from a to b that detects the unit (a zone, or for a Soviet surface unit the British or Norwegian coast). */
    boolean detects(int a, int b) { return by(a, b) >= 0 || (sovietSurface && Terrain.detectCoast(b)); }
  }

  /** A refused move: the reason on the card and in this player's chat (the caller undoes the move). */
  static Command refuse(String why) {
    lastRefusal = why + ".";
    lastLog = "Not allowed: " + (attempt.isEmpty() ? "" : attempt + ". ") + lastRefusal;
    // Mark (2026-12-05): "Not allowed" in bold red, then what was refused and why; and no "UNDO" lines (RulesMover)
    GameModule.getGameModule().getChatter().show("* <b><span style=\"color:#c0281e\">Not allowed</span></b>: "
                                                 + html(attempt.isEmpty() ? "" : attempt + ". ") + html(lastRefusal));
    Play.changed();
    return null;
  }

  /** What the player tried that was refused, for the card and the chat ("Move DD SCOTT to Orland"). */
  public static String attempt = "";

  static String html(String t) { return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

  static String names(List<GamePiece> ps) {
    final StringBuilder b = new StringBuilder();
    for (GamePiece p : ps) b.append(b.length() > 0 ? ", " : "").append(name(p));
    return b.toString();
  }

  /** Back: takes back the last move of this player's turn in the segment. */
  static void undo() {
    if (!canBack()) return;
    final Object[] b = back.pop();
    final Command was = (Command) b[0];
    // undone without its chat lines, whose undo would print "UNDO: ..." (Mark, 2026-12-05)
    Command u = RulesMover.quietUndo(was);
    if (u == null) u = new NullCommand();
    u = u.append(Play.set("Moves", (String) b[1]));
    if (b.length > 3) u = u.append(Play.set("Flight", (String) b[3]));
    u = u.append(Play.set("CapWait", ""));
    final Command chat = Play.chat("* " + Play.who() + " takes back the last move.");
    u.execute();
    chat.execute();
    GameModule.getGameModule().sendAndLog(u.append(chat));
    lastRefusal = "";
    lastLog = "takes back the last move";
    Play.changed();
  }

  // ------------------------------------------------------------------ for the map: where a unit may go

  /** The hexes the selected units may move to now (lit on the map while they are dragged); empty if none. */
  static java.util.Map<Integer, Integer> reachFor(Collection<GamePiece> selected) {
    final java.util.Map<Integer, Integer> none = new HashMap<>();
    if (!acting() || selected.isEmpty()) return none;
    Terrain.load();
    final Play.State ps = Play.state();
    final List<GamePiece> go = new ArrayList<>();
    for (GamePiece g : selected) {
      for (GamePiece q : g instanceof Stack ? ((Stack) g).asList() : Collections.singletonList(g)) {
        if (q.getMap() == main() && ps.active.equals(side(q)) && ps.type.equals(what(q)) && Play.may(ps.active)) go.add(q);
      }
    }
    if (go.isEmpty()) return none;
    int start = Terrain.hexAt(go.get(0).getPosition());
    if (!Terrain.onMap(start)) {
      // a carrier's aircraft take off from its hex (5.4)
      final String z = Terrain.zone(main(), start);
      if (!Play.AIR.equals(ps.type) || !z.endsWith("Carrier Display")) return none;
      start = Flight.carrierHex(z);
      if (start < 0 || "fiord".equals(Terrain.kind(start))) return none;
    }
    final State st = State.now();
    final Set<String> ids = new LinkedHashSet<>();
    for (GamePiece p : go) { ids.add(p.getId()); if (st.done.contains(p.getId())) return none; }
    int left, ma = Integer.MAX_VALUE;
    for (GamePiece p : go) ma = Math.min(ma, allowance(p));
    final String startKind = Terrain.kind(start);
    boolean full = st.full;
    if (ids.equals(st.current)) left = st.left;
    else {
      full = false;
      left = ma;
      if (!Play.AIR.equals(ps.type) && "fiord".equals(startKind)) left = (ma + 1) / 2;
      if (Play.SUBMARINE.equals(ps.type) && "pack".equals(startKind)) left = Math.min(ma, 1);
    }
    final boolean mayFull = Play.SUBMARINE.equals(ps.type) && !full && !"pack".equals(startKind);
    final Terrain.Mover mover = mover(go);
    final Detection watch = Play.AIR.equals(ps.type) ? null : new Detection(ps.active, ps.type);
    final java.util.Map<Integer, Integer> r = Terrain.reach(start, left + (mayFull ? 1 : 0), mover,
                                                            watch == null ? null : watch::detects);
    // the next hexes where a step detects the unit: lit in their own colour, one hex at a time (9.2)
    if (watch != null && left + (mayFull ? 1 : 0) > 0) {
      for (int n : Terrain.neighbours(start)) {
        if (n >= 0 && !r.containsKey(n) && mover.barrier(start, n) == null) r.put(n, -1);
      }
    }
    final java.util.Map<Integer, Integer> out = new HashMap<>();
    for (java.util.Map.Entry<Integer, Integer> e : r.entrySet()) {
      final int h = e.getKey();
      if (h == start) continue;
      if (e.getValue() < 0) {
        boolean enemy = Terrain.enemyBase(h, ps.active);
        for (GamePiece q : unitsIn(h)) if (!ps.active.equals(side(q))) enemy = true;
        if (!enemy) out.put(h, left >= 1 ? 3 : 4);   // 3: one hex, detected there; 4: the same, only at full speed
        continue;
      }
      if (Play.AIR.equals(ps.type)) {
        // anywhere they can still get home from: a friendly airfield, or their carrier (5.4)
        final Flight.State fl = Flight.State.get();
        int far = 0;
        for (GamePiece p : go) {
          String o = fl.origin.get(p.getId());
          if (o == null) {
            final int ph = Terrain.hexAt(p.getPosition());
            o = Terrain.onMap(ph) ? "A" + ph : "C" + Terrain.zone(main(), ph);
          }
          far = Math.max(far, Flight.toHome(h, o, ps.active));
        }
        if (far <= left - e.getValue()) out.put(h, 1);
        continue;
      }
      boolean enemy = Terrain.enemyBase(h, ps.active);
      for (GamePiece q : unitsIn(h)) if (!ps.active.equals(side(q))) enemy = true;
      if (!enemy) out.put(h, e.getValue() > left ? 2 : 1);   // 2: only at full speed
    }
    return out;
  }

  // ------------------------------------------------------------------ the end of the player's surface activations

  /** More than 12 surface combat units in a hex of this side (6.0), or null. */
  static String stacking(String side) {
    final java.util.Map<Integer, Integer> n = new HashMap<>();
    for (GamePiece p : leaves(main())) {
      if (!side.equals(side(p)) || !Play.SURFACE.equals(what(p))) continue;
      final int h = Terrain.hexAt(p.getPosition());
      if (!Terrain.onMap(h)) continue;
      final int k = taskForce(p) ? (int) inGroup(p).stream().filter(q -> COMBAT.contains(type(q))).count()
                                 : COMBAT.contains(type(p)) ? 1 : 0;
      n.merge(h, k, Integer::sum);
    }
    for (java.util.Map.Entry<Integer, Integer> e : n.entrySet()) {
      if (e.getValue() > 12) {
        return e.getValue() + " surface combat units in " + Terrain.place(main(), e.getKey()) + ": at most 12 may end the"
               + " surface Action Segment in a hex (6.0); move some on first";
      }
    }
    return null;
  }

  /** For the tests and a bot: drags these pieces to the centre of the hex with this printed number (as a player). */
  public static boolean drag(List<GamePiece> pieces, int printed) {
    final int c = printed / 100, r = printed % 100 + (printed / 100 % 2 == 1 ? 0 : 1);
    return moveTo(pieces, Terrain.key(c, r));
  }

  /** May this unit be moved now by this computer (the active side's, of the declared type, not yet activated)? */
  static boolean movable(GamePiece p) {
    if (p == null || !acting()) return false;
    if (p instanceof Stack) p = ((Stack) p).topPiece();
    if (p == null) return false;
    final Play.State ps = Play.state();
    return ps.active.equals(side(p)) && ps.type.equals(what(p)) && Play.may(ps.active) && !State.now().done.contains(p.getId());
  }

  /** Moves these pieces to the centre of this hex (key), as a drag would: the clicked move (FleetMap), the tests, a bot. */
  static boolean moveTo(List<GamePiece> pieces, int hex) {
    final Map m = main();
    VASSAL.counters.DragBuffer.getBuffer().clear();
    for (GamePiece p : pieces) VASSAL.counters.DragBuffer.getBuffer().add(p);
    lastRefusal = "";
    for (VASSAL.build.module.map.PieceMover pm : m.getComponentsOf(VASSAL.build.module.map.PieceMover.class)) {
      final Command cmd = pm.movePieces(m, Terrain.centre(hex));
      if (cmd != null && !cmd.isNull()) GameModule.getGameModule().sendAndLog(cmd);
      break;
    }
    VASSAL.counters.DragBuffer.getBuffer().clear();
    return lastRefusal.isEmpty();
  }
}
