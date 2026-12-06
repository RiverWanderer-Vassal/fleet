package fleet;

import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.counters.GamePiece;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The air units of the current activation in the Action Phase (4.2, 5.4): where each began (a friendly airfield, or its
 * carrier's display), the role an INT or ATK unit flies in (10.2), and the hexes the stack has flown through (10.5
 * step 5D). Air units begin and end their active status on a friendly airfield or on their own carrier (5.4), and may
 * stop on the way to attack: every move is accepted only if they can still get home with the Movement Allowance left.
 *
 * <p>Kept in the global property {@code Flight}: "segment key | id=origin;... | role | path hexes | CAP ids that
 * attacked it | r". An origin is "A" + the airfield's hex, or "C" + the carrier's display.
 */
final class Flight {
  private Flight() { }

  static final String INT = "INT", ATK = "ATK";

  static final class State {
    String seg = "";
    final java.util.Map<String, String> origin = new LinkedHashMap<>();
    String role = "";
    final List<Integer> path = new ArrayList<>();
    final Set<String> caps = new LinkedHashSet<>();
    boolean rtb;

    static State get() {
      final State s = new State();
      final String[] f = Play.prop("Flight").split("\\|", -1);
      if (f.length < 6 || !f[0].equals(Moves.segKey())) return s;
      s.seg = f[0];
      for (String e : f[1].split(";")) if (e.contains("=")) s.origin.put(e.substring(0, e.indexOf('=')), e.substring(e.indexOf('=') + 1));
      s.role = f[2];
      for (String h : f[3].split(",")) if (!h.isEmpty()) s.path.add(Integer.parseInt(h));
      for (String c : f[4].split(",")) if (!c.isEmpty()) s.caps.add(c);
      s.rtb = "r".equals(f[5]);
      return s;
    }

    /** This state belongs to the activation of these units. */
    boolean of(Collection<String> ids) { return !origin.isEmpty() && origin.keySet().containsAll(ids); }

    Command save() {
      final List<String> o = new ArrayList<>();
      for (java.util.Map.Entry<String, String> e : origin.entrySet()) o.add(e.getKey() + "=" + e.getValue());
      final List<String> p = new ArrayList<>();
      for (int h : path) p.add(String.valueOf(h));
      return Play.set("Flight", Moves.segKey() + "|" + String.join(";", o) + "|" + role + "|" + String.join(",", p) + "|"
                                + String.join(",", caps) + "|" + (rtb ? "r" : ""));
    }
  }

  // ------------------------------------------------------------------ carriers (5.4, 12.1)

  /** The carrier whose display this is (Strat.CARRIERS), or null if it is not on the map. */
  static GamePiece carrier(String display) {
    String code = null;
    for (java.util.Map.Entry<String, String> e : Strat.CARRIERS.entrySet()) if (display.startsWith(e.getKey())) code = e.getValue();
    if (code == null) return null;
    for (GamePiece p : Moves.leaves(Moves.main())) if (Moves.name(p).endsWith("CV " + code)) return p;
    return null;
  }

  /** The carrier's display, from its counter. */
  static String display(GamePiece cv) {
    for (java.util.Map.Entry<String, String> e : Strat.CARRIERS.entrySet()) {
      if (Moves.name(cv).endsWith("CV " + e.getValue())) {
        for (String d : displays()) if (d.startsWith(e.getKey())) return d;
      }
    }
    return null;
  }

  static List<String> displays() {
    final List<String> out = new ArrayList<>();
    final Map m = Moves.main();
    if (m == null) return out;
    for (VASSAL.build.module.map.boardPicker.board.mapgrid.Zone z
         : m.getAllDescendantComponentsOf(VASSAL.build.module.map.boardPicker.board.mapgrid.Zone.class)) {
      if (z.getName().endsWith("Carrier Display") && !out.contains(z.getName())) out.add(z.getName());
    }
    return out;
  }

  /** The map hex of a carrier's display: its carrier's, or its Group marker's (6.2); -1 if it is gone. */
  static int carrierHex(String display) {
    final GamePiece cv = carrier(display);
    return cv == null ? -1 : Attack.loc(cv);
  }

  /**
   * A carrier sunk (5.4): the air units on its display are removed now; those on CAP or strategic missions fly on and
   * are removed when they come to land (CAP Landing, Strategic Mission Termination).
   */
  static Command carrierLost(String display, List<String> log) {
    final Map main = Moves.main();
    Command c = new VASSAL.command.NullCommand();
    final List<GamePiece> gone = new ArrayList<>();
    for (GamePiece p : Moves.leaves(main)) {
      if (!Play.AIR.equals(Moves.what(p))) continue;
      final int h = Terrain.hexAt(p.getPosition());
      if (!Terrain.onMap(h) && display.equals(Terrain.zone(main, h))) gone.add(p);
    }
    for (GamePiece p : gone) {
      final Command r = new VASSAL.command.RemovePiece(p);
      r.execute();
      c = c.append(r);
    }
    if (!gone.isEmpty()) log.add(Moves.names(gone) + " on the " + display + " " + (gone.size() == 1 ? "is" : "are") + " lost with the carrier (5.4).");
    return c;
  }

  /** The Strategic Mission Termination Phase: units of a sunk carrier on strategic missions are lost (5.4). */
  static Command strategicOrphans(List<String> log) {
    Command c = new VASSAL.command.NullCommand();
    final java.util.Map<String, String[]> o = Strat.origins();
    for (Map m : Strat.displays()) {
      for (GamePiece p : new ArrayList<>(Strat.onDisplay(m).keySet())) {
        final String[] f = o.get(p.getId());
        if (f == null || f.length < 2 || !f[1].endsWith("Carrier Display") || carrier(f[1]) != null) continue;
        log.add(Moves.name(p) + "'s carrier was sunk: it is lost (5.4).");
        final Command r = new VASSAL.command.RemovePiece(p);
        r.execute();
        c = c.append(r);
      }
    }
    return c;
  }

  // ------------------------------------------------------------------ where the units are

  static boolean carrierBased(String origin) { return origin != null && origin.startsWith("C"); }

  /** Home for this unit now: back on its carrier's display, or on a friendly airfield (land-based units; 5.4). */
  static boolean home(GamePiece u, String origin, String side) {
    final int h = Terrain.hexAt(u.getPosition());
    if (carrierBased(origin)) return !Terrain.onMap(h) && origin.substring(1).equals(Terrain.zone(Moves.main(), h));
    return Terrain.friendlyAirfield(h, side);
  }

  /** The hexes from this hex to the nearest place this unit may end its activation (5.4); a large number if none. */
  static int toHome(int hex, String origin, String side) {
    if (carrierBased(origin)) {
      final int c = carrierHex(origin.substring(1));
      return c < 0 ? 999 : Terrain.distance(hex, c);
    }
    int best = 999;
    for (int k : Terrain.data().bases.keySet()) if (Terrain.friendlyAirfield(k, side)) best = Math.min(best, Terrain.distance(hex, k));
    return best;
  }

  /** The air units of the current activation still away from home: they must land before another activation (5.4). */
  static String stillOut() {
    if (!Moves.acting() || !Play.AIR.equals(Play.state().type)) return null;
    final Moves.State st = Moves.State.now();
    final State fl = State.get();
    final List<GamePiece> out = new ArrayList<>();
    for (String id : st.current) {
      final GamePiece u = Detect.byId(id);
      if (u == null || u.getMap() == null || !Play.AIR.equals(Moves.what(u))) continue;
      if (!home(u, fl.origin.get(id), Moves.side(u))) out.add(u);
    }
    if (out.isEmpty()) return null;
    final String o = fl.origin.get(out.get(0).getId());
    return Moves.names(out) + " must first end " + (out.size() == 1 ? "its" : "their") + " flight "
           + (carrierBased(o) ? "on " + (out.size() == 1 ? "its" : "their") + " carrier (drag "
              + (out.size() == 1 ? "it" : "them") + " to the " + o.substring(1) + ")" : "at a friendly airfield") + " (5.4)";
  }

  // ------------------------------------------------------------------ roles (10.2)

  static boolean twoRoles(GamePiece u) { final String t = Moves.type(u); return INT.equals(t) || ATK.equals(t); }

  /** The role an INT or ATK unit flies in now: chosen for its activation, else its printed type; null for others. */
  static String role(GamePiece u) {
    if (!twoRoles(u)) return null;
    final State fl = State.get();
    if (fl.origin.containsKey(u.getId()) && !fl.role.isEmpty()) return fl.role;
    return Moves.type(u);
  }

  /** The choices for the selected air units: the role to activate them in, before they have flown (10.2). */
  static List<Play.Choice> choices() {
    final List<Play.Choice> out = new ArrayList<>();
    if (!Moves.acting() || !Play.AIR.equals(Play.state().type) || Attack.pending()) return out;
    final String side = Play.state().active;
    final List<GamePiece> sel = new ArrayList<>();
    for (GamePiece p : Attack.selection()) if (side.equals(Moves.side(p)) && Play.AIR.equals(Moves.what(p))) sel.add(p);
    boolean two = false;
    for (GamePiece p : sel) if (twoRoles(p)) two = true;
    if (!two || sel.size() > 4) return out;
    if (why(sel) != null) return out;
    final State fl = State.get();
    final boolean mine = fl.of(Attack.ids(sel));
    final String now = mine && !fl.role.isEmpty() ? fl.role : null;
    if (!ATK.equals(now)) out.add(new Play.Choice("Activate as attack units (ATK)", side, "role", ATK));
    if (!INT.equals(now)) out.add(new Play.Choice("Activate as interceptors (INT)", side, "role", INT));
    return out;
  }

  /** Why these air units cannot choose their role now, or null. */
  static String why(List<GamePiece> sel) {
    final Moves.State st = Moves.State.now();
    final Set<String> ids = Attack.ids(sel);
    for (String id : ids) if (st.done.contains(id)) return "already activated in this Action Segment (4.2)";
    final State fl = State.get();
    if (ids.equals(st.current)) {
      if (fl.path.size() > 1 || !Attack.used(ids).isEmpty()) return "the role is chosen before the units fly (10.2)";
      return null;
    }
    for (String id : ids) if (st.current.contains(id)) return "units activated together fly together";
    if (stillOut() != null) return stillOut();
    final int h = Terrain.hexAt(sel.get(0).getPosition());
    for (GamePiece p : sel) if (Terrain.hexAt(p.getPosition()) != h && Terrain.onMap(h)) return "units in different hexes are activated separately (4.3)";
    return null;
  }

  /** The role chosen: the selected units become the current activation, not yet moved (4.2, 10.2). */
  static Command setRole(String role, List<String> log) {
    final List<GamePiece> sel = new ArrayList<>();
    final String side = Play.state().active;
    for (GamePiece p : Attack.selection()) if (side.equals(Moves.side(p)) && Play.AIR.equals(Moves.what(p))) sel.add(p);
    final Moves.State st = Moves.State.now();
    final Set<String> ids = Attack.ids(sel);
    Command c = new VASSAL.command.NullCommand();
    State fl = State.get();
    if (!ids.equals(st.current)) {
      st.done.addAll(st.current);
      st.current.clear();
      st.current.addAll(ids);
      st.full = false;
      int ma = Integer.MAX_VALUE;
      for (GamePiece p : sel) ma = Math.min(ma, Moves.allowance(p));
      st.left = ma;
      c = c.append(Play.set("Moves", st.toString()));
      fl = start(sel);
    }
    fl.role = role;
    log.add(side + " activates " + Moves.names(sel) + " as " + (ATK.equals(role) ? "attack units (ATK): their printed Bombing and"
            + " SSM values, Anti-Air 1" : "interceptors (INT): their printed Anti-Air value, Bombing and SSM 0") + " (10.2).");
    return c.append(fl.save());
  }

  /** A new flight for these units, from where they are now (an airfield hex, or a carrier's display). */
  static State start(List<GamePiece> units) {
    final State fl = new State();
    final Map main = Moves.main();
    int at = -1;
    for (GamePiece u : units) {
      final int h = Terrain.hexAt(u.getPosition());
      if (Terrain.onMap(h)) { fl.origin.put(u.getId(), "A" + h); at = h; }
      else {
        final String z = Terrain.zone(main, h);
        fl.origin.put(u.getId(), "C" + z);
        at = carrierHex(z);
      }
    }
    if (at >= 0) fl.path.add(at);
    return fl;
  }

  // ------------------------------------------------------------------ Norwegian airfields (10.2, chart card)

  static boolean norwegianAirfield(int k) { return Terrain.friendlyAirfield(k, "NATO") && Terrain.data().norway.contains(k); }

  /** Non-Norwegian INT and ATK units flown from a Norwegian airfield that may still attack this Action Phase (10.2). */
  static int norwegianLeft() {
    final String[] f = Play.prop("NorStrike").split("\\|", -1);
    final String key = Play.state().turn + "-" + Play.state().phase;
    return f.length == 2 && f[0].equals(key) ? 2 - Integer.parseInt(f[1]) : 2;
  }

  /** The units of this attack that count against the Norwegian airfield limit (10.2). */
  static List<GamePiece> norwegianStrikers(List<GamePiece> fire, String kind) {
    final List<GamePiece> out = new ArrayList<>();
    if (!Attack.SSM.equals(kind) && !Attack.BOMBING.equals(kind)) return out;
    final State fl = State.get();
    for (GamePiece u : fire) {
      if (!Attack.air(u) || !twoRoles(u) || Moves.name(u).startsWith("NO ")) continue;
      final String o = fl.origin.get(u.getId());
      if (o != null && o.startsWith("A") && norwegianAirfield(Integer.parseInt(o.substring(1)))) out.add(u);
    }
    return out;
  }

  static Command countNorwegian(int n) {
    final String key = Play.state().turn + "-" + Play.state().phase;
    return Play.set("NorStrike", key + "|" + (2 - norwegianLeft() + n));
  }
}
