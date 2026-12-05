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
    return reversed(p) && a[1] >= 0 ? a[1] : a[0];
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
    if (map != main() || from.isEmpty()) return moved;
    Terrain.load();
    final List<From> units = new ArrayList<>();
    for (From f : from) if (what(f.piece) != null && f.map == map) units.add(f);
    if (units.isEmpty()) return moved;                    // markers, and counters new from the palette, move freely
    if (settingUp() || Play.prop("Play").isEmpty()) return moved;

    final int to = Terrain.hexAt(units.get(0).piece.getPosition());
    final boolean toMap = Terrain.onMap(to);
    final List<From> mapMoves = new ArrayList<>();
    for (From f : units) {
      final int h = Terrain.hexAt(f.at);
      final String fromZone = Terrain.zone(map, h);
      if (!Terrain.onMap(h)) {
        // from a display: a carrier's aircraft fly from their carrier and come back to it (5.4)
        if (acting() && Play.AIR.equals(what(f.piece)) && fromZone.endsWith("Carrier Display") && toMap) {
          return refuse("Aircraft on a carrier take off and land on their carrier in one activation (5.4): they leave its"
                        + " display only to attack, which comes with the combat rules");
        }
        continue;
      }
      if (!toMap) {
        if (acting() && Play.AIR.equals(what(f.piece)) && Terrain.zone(map, to).endsWith("Carrier Display")) {
          return refuse("Air units not assigned to a carrier at the start of the game never land on one (5.4)");
        }
        continue;                                          // to a display (Task Forces, CAP): the player's own step
      }
      mapMoves.add(f);
    }
    if (mapMoves.isEmpty()) return moved;
    if (!acting()) return refuse("Units move only when activated, in the Action Phase (4.2)");

    final Play.State ps = Play.state();
    final int start = Terrain.hexAt(mapMoves.get(0).at);
    for (From f : mapMoves) {
      if (Terrain.hexAt(f.at) != start) return refuse("Units in different hexes are activated separately (4.3)");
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
    final String before = st.toString();
    final Set<String> ids = new LinkedHashSet<>();
    for (GamePiece p : go) ids.add(p.getId());
    for (GamePiece p : go) {
      if (st.done.contains(p.getId())) return refuse(name(p) + " has already been activated in this Action Segment (4.2)");
    }
    int ma = Integer.MAX_VALUE;
    for (GamePiece p : go) ma = Math.min(ma, allowance(p));
    final String startKind = Terrain.kind(start);
    boolean fresh = !ids.equals(st.current);
    if (fresh) {
      for (String id : ids) {
        if (st.current.contains(id)) return refuse("Units activated together move and stop together (5.1): move the whole stack");
      }
      if (taskForce(go.get(0)) && ma == 0) return refuse(name(go.get(0)) + " has no ships in its boxes on the Task Force Display (6.2)");
      st.done.addAll(st.current);
      st.current.clear();
      st.current.addAll(ids);
      st.full = false;
      int left = ma;
      if (!Play.AIR.equals(what) && "fiord".equals(startKind)) left = (ma + 1) / 2;             // 5.2, 5.3
      if (Play.SUBMARINE.equals(what) && "pack".equals(startKind)) left = Math.min(ma, 1);       // 5.3
      st.left = left;
    }
    final Terrain.Mover mover = mover(go);
    final boolean mayFull = Play.SUBMARINE.equals(what) && !st.full && !"pack".equals(startKind);
    final java.util.Map<Integer, Integer> reach = Terrain.reach(start, st.left + (mayFull ? 1 : 0), mover);
    final Integer d = reach.get(to);
    if (d == null) return refuse("Not there: " + Terrain.whyNot(start, to, st.left, mover));
    boolean fullNow = false;
    if (d > st.left) { fullNow = true; st.full = true; st.left += 1; }
    // where the move ends
    final String side = ps.active;
    if (Play.AIR.equals(what)) {
      if (!Terrain.friendlyAirfield(to, side)) {
        return refuse("Air units end their activation on a friendly airfield (5.4); attacks on the way come with the combat rules");
      }
      int fighters = 0;
      for (GamePiece q : unitsIn(to)) if (side.equals(side(q)) && ("INT".equals(type(q)) || "ATK".equals(type(q)))) fighters++;
      if (fighters > 4) return refuse("At most four INT and ATK units at an airfield at any time (6.0)");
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
    if (fullNow) {
      log.add(names + " moves at full speed, one hex more than its Movement Allowance: a Strategic Detection marker goes on it (5.3).");
      tail.append(detect(go.get(0)));
    }
    if (!stayed.isEmpty()) {
      log.add(String.join(", ", stayed) + " stay" + (stayed.size() == 1 ? "s" : "") + " where "
              + (stayed.size() == 1 ? "it was" : "they were") + ": only " + side + "'s " + Play.typeWord(what)
              + " units move now (4.1, 4.2).");
    }
    tail.append(Play.set("Moves", st.toString()));
    for (String l : log) {
      final Command chat = Play.chat("* " + l);
      chat.execute();
      tail.append(chat);
    }
    final Command c = moved == null ? tail : moved.append(tail);
    back.push(new Object[] {c, before, segKey()});
    lastLog = String.join("\n", log);
    Play.changed();
    return c;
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

  /** A Strategic Detection marker on the submarine (5.3): its side's Detection marker, Strategic face up (9.2). */
  static Command detect(GamePiece sub) {
    final Map map = main();
    final KeyStroke flip = KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK);
    for (GamePiece q : leaves(map)) {
      if ("Detect".equals(name(q)) && q.getPosition().equals(sub.getPosition())) {
        return reversed(q) ? new NullCommand() : q.keyEvent(flip);   // already Strategic: no further effect (5.3)
      }
    }
    for (PieceSlot s : GameModule.getGameModule().getAllDescendantComponentsOf(PieceSlot.class)) {
      if ("Detect".equals(s.getConfigureName()) && side(sub).equals(String.valueOf(s.getPiece().getProperty("Side")))) {
        final GamePiece m = PieceCloner.getInstance().clonePiece(s.getPiece());
        final Command c = map.placeOrMerge(m, sub.getPosition());
        return c.append(m.keyEvent(flip));
      }
    }
    return new NullCommand();
  }

  /** A refused move: the reason on the card and in this player's chat (the caller undoes the move). */
  static Command refuse(String why) {
    lastRefusal = why + ".";
    lastLog = "Not allowed: " + lastRefusal;
    GameModule.getGameModule().getChatter().show("* " + lastLog);
    Play.changed();
    return null;
  }

  /** Back: takes back the last move of this player's turn in the segment. */
  static void undo() {
    if (!canBack()) return;
    final Object[] b = back.pop();
    final Command was = (Command) b[0];
    Command u = was.getUndoCommand();
    if (u == null) u = new NullCommand();
    u = u.append(Play.set("Moves", (String) b[1]));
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
    final int start = Terrain.hexAt(go.get(0).getPosition());
    if (!Terrain.onMap(start)) return none;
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
    final java.util.Map<Integer, Integer> r = Terrain.reach(start, left + (mayFull ? 1 : 0), mover(go));
    final java.util.Map<Integer, Integer> out = new HashMap<>();
    for (java.util.Map.Entry<Integer, Integer> e : r.entrySet()) {
      final int h = e.getKey();
      if (h == start) continue;
      if (Play.AIR.equals(ps.type)) { if (Terrain.friendlyAirfield(h, ps.active)) out.put(h, e.getValue() > left ? 2 : 1); continue; }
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
    final Map m = main();
    VASSAL.counters.DragBuffer.getBuffer().clear();
    for (GamePiece p : pieces) VASSAL.counters.DragBuffer.getBuffer().add(p);
    lastRefusal = "";
    for (VASSAL.build.module.map.PieceMover pm : m.getComponentsOf(VASSAL.build.module.map.PieceMover.class)) {
      final Command cmd = pm.movePieces(m, Terrain.centre(Terrain.key(c, r)));
      if (cmd != null && !cmd.isNull()) GameModule.getGameModule().sendAndLog(cmd);
      break;
    }
    VASSAL.counters.DragBuffer.getBuffer().clear();
    return lastRefusal.isEmpty();
  }
}
