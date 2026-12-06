package fleet;

import VASSAL.build.module.Map;
import VASSAL.build.module.map.boardPicker.board.mapgrid.Zone;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.command.RemovePiece;
import VASSAL.counters.GamePiece;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Combat Air Patrol (8.0). In the CAP Phase a player drags INT and AEW units from a friendly airfield or a carrier's
 * display into an "On CAP n" box of his CAP Display; the module puts CAP marker n on the airfield's or the carrier's hex
 * (8.1) and keeps it with the carrier. In the Action Phase an enemy air stack that moves within four hexes of a CAP
 * marker stops, and the CAP player chooses to attack it or let it pass (8.2); the Air-to-Air Combat uses the CAP row
 * of the table, the Aircraft Carrier CAP Chart for carrier missions, and the 10.7 rules. A CAP mission over a ship
 * attacked by SSMs adds to its Anti-Air (8.3, 10.4 step 5). In the CAP Landing Phase every CAP unit goes home (8.4).
 *
 * <p>Global properties: {@code Cap} = "id=side:n:source;..." (each unit on CAP: its box number and where it came from:
 * "A" + airfield hex or "C" + carrier display); {@code CapWait} = "CAP marker ids in range|stack ids" while the CAP
 * player decides; {@code CapLoss} = "side|steps|r|ids" while a side shares out its losses.
 */
final class Cap {
  private Cap() { }

  // ------------------------------------------------------------------ the CAP Display and the markers

  static String boxName(String side, int n, boolean rtb) {
    return side + " CAP Display, " + (rtb ? "Return to Base " : "On CAP ") + n;
  }

  /** "On CAP n" or "Return to Base n" of a side's CAP display: {n, 0 or 1}; null if the name is not one. */
  static int[] box(String zone, String side) {
    final String p = side + " CAP Display, ";
    if (zone == null || !zone.startsWith(p)) return null;
    final String b = zone.substring(p.length());
    try {
      if (b.startsWith("On CAP ")) return new int[] {Integer.parseInt(b.substring(7).trim()), 0};
      if (b.startsWith("Return to Base ")) return new int[] {Integer.parseInt(b.substring(15).trim()), 1};
    }
    catch (NumberFormatException e) { return null; }
    return null;
  }

  static Point zonePoint(String name) {
    final Map m = Moves.main();
    if (m == null) return null;
    for (Zone z : m.getAllDescendantComponentsOf(Zone.class)) {
      if (!name.equals(z.getName())) continue;
      final Rectangle b = z.getBounds();
      final Point p = new Point((int) b.getCenterX(), (int) b.getCenterY());
      final VASSAL.build.module.map.boardPicker.Board bd = m.getBoards().iterator().next();
      p.translate(bd.bounds().x, bd.bounds().y);
      return p;
    }
    return null;
  }

  /** The units on CAP: id -> {side, n, source}. */
  static java.util.Map<String, String[]> units() {
    final java.util.Map<String, String[]> out = new LinkedHashMap<>();
    for (String e : Play.prop("Cap").split(";")) {
      final int i = e.indexOf('=');
      if (i < 0) continue;
      final String[] v = e.substring(i + 1).split(":", 3);
      if (v.length == 3 && Detect.byId(e.substring(0, i)) != null) out.put(e.substring(0, i), v);
    }
    return out;
  }

  static Command save(java.util.Map<String, String[]> us) {
    final List<String> out = new ArrayList<>();
    for (java.util.Map.Entry<String, String[]> e : us.entrySet()) out.add(e.getKey() + "=" + String.join(":", e.getValue()));
    return Play.set("Cap", String.join(";", out));
  }

  /** A source's hex on the map: the airfield's, or its carrier's (-1 if the carrier is gone). */
  static int hexOf(String source) {
    return source.startsWith("A") ? Integer.parseInt(source.substring(1)) : Flight.carrierHex(source.substring(1));
  }

  /** One CAP mission: a side's box n, its units, their sources. */
  static final class Mission {
    String side;
    int n;
    final List<GamePiece> on = new ArrayList<>(), rtb = new ArrayList<>();
    final Set<String> sources = new LinkedHashSet<>();

    int hex() { for (String s : sources) { final int h = hexOf(s); if (h >= 0) return h; } return -1; }
    GamePiece marker() { return Tracks.find("CAP " + n, side); }
    boolean carrier() { for (String s : sources) if (s.startsWith("C")) return true; return false; }
    boolean airfield() { for (String s : sources) if (s.startsWith("A")) return true; return false; }
    boolean aew() { for (GamePiece u : on) if ("AEW".equals(Moves.type(u))) return true; return false; }
    String label() { return side + "'s CAP " + n; }
  }

  static List<Mission> missions() {
    final java.util.Map<String, Mission> out = new LinkedHashMap<>();
    final Map main = Moves.main();
    for (java.util.Map.Entry<String, String[]> e : units().entrySet()) {
      final GamePiece u = Detect.byId(e.getKey());
      final String[] v = e.getValue();
      final Mission m = out.computeIfAbsent(v[0] + v[1], k -> new Mission());
      m.side = v[0];
      m.n = Integer.parseInt(v[1]);
      m.sources.add(v[2]);
      final int[] b = u.getMap() == main ? box(Terrain.zone(main, Terrain.hexAt(u.getPosition())), v[0]) : null;
      if (b != null && b[1] == 1) m.rtb.add(u); else m.on.add(u);
    }
    return new ArrayList<>(out.values());
  }

  static Mission mission(String side, int n) {
    for (Mission m : missions()) if (m.side.equals(side) && m.n == n) return m;
    return null;
  }

  /** The CAP markers where their missions are: on the airfield, or with the carrier (8.1); "CAP & AEW" side for a carrier mission with an AEW unit (8.2). */
  static Command sync(List<String> log) {
    final Map main = Moves.main();
    Command c = new NullCommand();
    final Set<String> keep = new LinkedHashSet<>();
    for (Mission m : missions()) {
      keep.add(m.side + m.n);
      final int h = m.hex();
      if (h < 0) continue;
      final Point at = Terrain.centre(h);
      GamePiece mk = m.marker();
      if (mk == null || !at.equals(mk.getPosition())) {
        if (mk == null) mk = Tracks.clone("CAP " + m.n, m.side);
        if (mk == null) continue;
        c = c.append(main.placeOrMerge(mk, at));
      }
      final boolean back = m.carrier() && !m.airfield() && m.aew();
      if (back != Moves.reversed(mk)) c = c.append(mk.keyEvent(Moves.FLIP));
    }
    for (GamePiece p : Moves.leaves(main)) {
      if (!"CAP".equals(p.getProperty("Group")) || !Moves.name(p).startsWith("CAP ")) continue;
      if (!keep.contains(Moves.side(p) + Moves.name(p).substring(4).trim())) {
        final Command r = new RemovePiece(p);
        r.execute();
        c = c.append(r);
      }
    }
    return c;
  }

  // ------------------------------------------------------------------ the CAP Phase (8.1)

  static boolean capPhase() {
    final Play.State s = Play.state();
    return s.phase >= 0 && "G".equals(Play.PHASES.get(s.phase).id);
  }

  /**
   * Units dragged into a CAP box (or out of one) in the CAP Phase: checked, recorded and the marker placed. Returns the
   * command, or null after a refusal (Moves.refuse).
   */
  static Command assign(List<Moves.From> from, String zone, Command moved) {
    final Map main = Moves.main();
    final GamePiece first = from.get(0).piece;
    final String side = Moves.side(first);
    final int[] b = box(zone, side);
    if (b == null) return Moves.refuse("That is the other side's CAP Display");
    if (!capPhase()) return Moves.refuse("Air units go on CAP in the CAP Phase (3.0 G, 8.1)");
    if (b[1] == 1) return Moves.refuse("Units go to a Return to Base box only by the combat rules (8.2)");
    final java.util.Map<String, String[]> us = units();
    final Mission was = mission(side, b[0]);
    final List<GamePiece> go = new ArrayList<>();
    final List<String> log = new ArrayList<>();
    for (Moves.From f : from) {
      final GamePiece u = f.piece;
      if (!Play.AIR.equals(Moves.what(u))) return Moves.refuse("Only air units fly CAP (8.1)");
      if (!side.equals(Moves.side(u))) return Moves.refuse("Each side uses its own CAP Display (8.1)");
      final String t = Moves.type(u);
      if (!"INT".equals(t) && !"AEW".equals(t)) return Moves.refuse(Moves.name(u) + " is not an INT or AEW unit: only those fly CAP (8.1)");
      final int h = Terrain.hexAt(f.at);
      final String fz = Terrain.zone(main, h);
      String source;
      if (us.containsKey(u.getId())) source = us.get(u.getId())[2];       // moved from one CAP box to another
      else if (Terrain.onMap(h)) {
        if (!Terrain.friendlyAirfield(h, side)) return Moves.refuse(Moves.name(u) + " goes on CAP from a friendly airfield or its carrier (8.1)");
        source = "A" + h;
      }
      else if (fz.endsWith("Carrier Display")) {
        if (Flight.carrierHex(fz) < 0) return Moves.refuse("The carrier of the " + fz + " is not on the map");
        source = "C" + fz;
      }
      else return Moves.refuse(Moves.name(u) + " goes on CAP from a friendly airfield or its carrier, not from a mission (8.1)");
      us.put(u.getId(), new String[] {side, String.valueOf(b[0]), source});
      go.add(u);
    }
    // one CAP marker in a hex: the units of carriers in one hex, or of a carrier at an airfield, fly one mission (8.1)
    final java.util.Map<String, String[]> trial = us;
    final java.util.Map<Integer, Set<Integer>> boxesAt = new LinkedHashMap<>();
    final java.util.Map<String, Integer> fromSource = new LinkedHashMap<>();
    for (java.util.Map.Entry<String, String[]> e : trial.entrySet()) {
      if (!side.equals(e.getValue()[0])) continue;
      final int h = hexOf(e.getValue()[2]);
      boxesAt.computeIfAbsent(h, k -> new LinkedHashSet<>()).add(Integer.parseInt(e.getValue()[1]));
      fromSource.merge(e.getValue()[1] + "|" + e.getValue()[2], 1, Integer::sum);
    }
    for (java.util.Map.Entry<Integer, Set<Integer>> e : boxesAt.entrySet()) {
      if (e.getValue().size() > 1) {
        return Moves.refuse("All CAP units from one hex fly one CAP mission, in one box (8.1): put them in the box of the"
                            + " mission already there");
      }
    }
    final Set<Integer> hexes = new LinkedHashSet<>();
    for (java.util.Map.Entry<String, String[]> e : trial.entrySet()) {
      if (side.equals(e.getValue()[0]) && Integer.parseInt(e.getValue()[1]) == b[0]) hexes.add(hexOf(e.getValue()[2]));
    }
    if (hexes.size() > 1) return Moves.refuse("CAP " + b[0] + " already flies over another hex: use a free box (8.1)");
    for (java.util.Map.Entry<String, Integer> e : fromSource.entrySet()) {
      if (e.getValue() > 3) return Moves.refuse("Each airfield or carrier puts at most three units on a CAP mission (8.1)");
    }
    final int h = hexes.iterator().next();
    log.add(side + " puts " + Moves.names(go) + " on CAP " + b[0] + " over " + Terrain.place(main, h) + " (8.1).");
    Command c = save(us);
    c = c.append(sync(log));
    return finish(moved, c, log);
  }

  /** Units taken off CAP in the CAP Phase: back to their airfield or carrier, as they came. */
  static Command takeBack(List<Moves.From> from, Command moved) {
    if (!capPhase()) return Moves.refuse("Units on CAP stay there until the CAP Landing Phase (8.4)");
    final java.util.Map<String, String[]> us = units();
    final Map main = Moves.main();
    final List<String> log = new ArrayList<>();
    for (Moves.From f : from) {
      final String[] v = us.get(f.piece.getId());
      if (v == null) continue;
      final int h = Terrain.hexAt(f.piece.getPosition());
      final boolean ok = v[2].startsWith("A") ? h == hexOf(v[2]) : !Terrain.onMap(h) && v[2].substring(1).equals(Terrain.zone(main, h));
      if (!ok) return Moves.refuse(Moves.name(f.piece) + " goes back to " + (v[2].startsWith("A") ? Terrain.place(main, hexOf(v[2]))
                                                                                                   : "the " + v[2].substring(1)) + ", where it came from");
      us.remove(f.piece.getId());
      log.add(Moves.side(f.piece) + " takes " + Moves.name(f.piece) + " off CAP (8.1).");
    }
    Command c = save(us);
    c = c.append(sync(log));
    return finish(moved, c, log);
  }

  static Command finish(Command moved, Command c, List<String> log) {
    for (String l : log) {
      final Command chat = Play.chat("* " + l);
      chat.execute();
      c = c.append(chat);
    }
    Moves.lastLog = String.join("\n", log);
    Play.changed();
    return moved == null ? c : moved.append(c);
  }

  // ------------------------------------------------------------------ the CAP Landing Phase (8.4)

  /** Every CAP unit back to its airfield or carrier, the markers off (8.4); units whose carrier is sunk are lost (5.4). */
  static Command landAll(List<String> log) {
    final Map main = Moves.main();
    Command c = new NullCommand();
    for (java.util.Map.Entry<String, String[]> e : units().entrySet()) {
      final GamePiece u = Detect.byId(e.getKey());
      final String src = e.getValue()[2];
      Point to = null;
      if (src.startsWith("A")) to = Terrain.centre(Integer.parseInt(src.substring(1)));
      else if (Flight.carrier(src.substring(1)) != null) to = zonePoint(src.substring(1));
      if (to == null) {
        log.add(Moves.name(u) + "'s carrier was sunk: it is lost (5.4).");
        final Command r = new RemovePiece(u);
        r.execute();
        c = c.append(r);
        continue;
      }
      c = c.append(main.placeOrMerge(u, to));
    }
    if (!units().isEmpty()) log.add("The CAP units land at the airfields and on the carriers they flew from (8.4).");
    c = c.append(Play.set("Cap", ""));
    return c.append(sync(log));
  }

  // ------------------------------------------------------------------ interrupting a flight (8.2)

  /** The enemy CAP missions able to attack this stack in this hex: within four hexes, not over it, not yet tried. */
  static List<Mission> inRange(String enemy, int hex, Set<String> tried) {
    final List<Mission> out = new ArrayList<>();
    for (Mission m : missions()) {
      if (!m.side.equals(enemy) || m.on.isEmpty()) continue;
      final GamePiece mk = m.marker();
      if (mk == null || tried.contains(mk.getId())) continue;
      final int d = Terrain.distance(m.hex(), hex);
      if (d >= 1 && d <= 4) out.add(m);
    }
    return out;
  }

  /** Why an air move along this line is refused: it would pass through a hex within reach of an enemy CAP (8.2). */
  static String passes(int start, int to, String side, Set<String> tried) {
    final List<Integer> path = Attack.line(start, to);
    for (int i = 1; i < path.size() - 1; i++) {
      if (!inRange(Play.other(side), path.get(i), tried).isEmpty()) {
        return "On the way it would fly within range of an enemy CAP mission, which may attack it there (8.2): within"
               + " four hexes of an enemy CAP marker move one hex at a time";
      }
    }
    return null;
  }

  /** After an air move: the CAP missions in range wait for their player's choice. */
  static Command interrupt(List<GamePiece> go, int to, Flight.State fl, List<String> log) {
    final String enemy = Play.other(Play.state().active);
    final List<Mission> ms = inRange(enemy, to, fl.caps);
    if (ms.isEmpty()) return new NullCommand();
    final List<String> ids = new ArrayList<>(), labels = new ArrayList<>();
    for (Mission m : ms) { ids.add(m.marker().getId()); labels.add("CAP " + m.n); }
    log.add(Moves.names(go) + (go.size() == 1 ? " stops" : " stop") + " within range of " + enemy + "'s " + String.join(" and ", labels)
            + ": " + enemy + " may attack " + (go.size() == 1 ? "it" : "them") + " now, or let " + (go.size() == 1 ? "it" : "them")
            + " pass (8.2).");
    return Play.set("CapWait", String.join(",", ids) + "|" + String.join(",", Attack.ids(go)));
  }

  static String[] waiting() {
    final String v = Play.prop("CapWait");
    if (v.isEmpty()) return null;
    final String[] f = v.split("\\|", -1);
    return f.length == 2 ? f : null;
  }

  /** The first side still to share out its losses: {side, steps, 0, ids}; others queue after it (";"). */
  static String[] loss() {
    final String v = Play.prop("CapLoss");
    if (v.isEmpty()) return null;
    final String[] f = v.split(";")[0].split("\\|", -1);
    return f.length >= 4 ? f : null;
  }

  static String queued() {
    final String v = Play.prop("CapLoss");
    final int i = v.indexOf(';');
    return i < 0 ? "" : v.substring(i + 1);
  }

  static boolean pending() { return waiting() != null || loss() != null; }

  /** What holds the active player while CAP is being resolved, or null. */
  static String holds() {
    if (loss() != null) return loss()[0] + " first shares out the steps of damage from the CAP combat (10.7)";
    if (waiting() != null) return Play.other(Play.state().active) + " first decides whether to attack with CAP (8.2)";
    return null;
  }

  static List<Play.Choice> choices() {
    final List<Play.Choice> out = new ArrayList<>();
    final String[] l = loss();
    if (l != null) {
      for (String id : l[3].split(",")) {
        final GamePiece u = Detect.byId(id);
        if (u != null) out.add(new Play.Choice("Damage " + Moves.name(u) + (Combat.life(u) == 1 ? " (destroyed)" : ""), l[0], "capLoss", id));
      }
      return out;
    }
    final String[] w = waiting();
    if (w == null) return out;
    final String side = Play.other(Play.state().active);
    for (String id : w[0].split(",")) {
      final GamePiece mk = Detect.byId(id);
      if (mk != null) out.add(new Play.Choice(Moves.name(mk) + " attacks", side, "capAtk", id));
    }
    out.add(new Play.Choice("Let them pass", side, "capPass", ""));
    return out;
  }

  // ------------------------------------------------------------------ the combat (8.2, 10.7)

  private static final Random DIE = new Random();
  static final java.util.Deque<Integer> rigged = new java.util.ArrayDeque<>();
  static int roll() { return rigged.isEmpty() ? DIE.nextInt(10) : rigged.poll(); }

  static Command run(String action, String arg, List<String> log) {
    switch (action) {
    case "capPass": {
      log.add(Play.other(Play.state().active) + "'s CAP lets them pass (8.2).");
      return Play.set("CapWait", "");   // the CAP may still attack when they enter its next hex in range (8.2)
    }
    case "capAtk": return attack(arg, log);
    case "capLoss": return lose(arg, log);
    default: return new NullCommand();
    }
  }

  /** The Aircraft Carrier CAP Chart's multiplier for this range (8.2): {numerator, denominator}. */
  static int[] chart(int range, boolean aew, boolean skgOrHelix) {
    if (range <= 1) return new int[] {1, 1};
    if (aew) return range == 2 ? new int[] {1, 1} : range == 3 ? new int[] {1, 2} : skgOrHelix ? new int[] {1, 2} : new int[] {1, 4};
    return range == 2 ? new int[] {1, 2} : range == 3 ? new int[] {1, 4} : new int[] {1, 8};
  }

  /** The Anti-Air value of a unit in an active stack: 1 if it flies as an attack unit (10.2). */
  static int stackAA(GamePiece u) { return Flight.ATK.equals(Flight.role(u)) ? 1 : Combat.antiAir(u); }

  static Command attack(String markerId, List<String> log) {
    final String[] w = waiting();
    final GamePiece mk = Detect.byId(markerId);
    final Mission m = mk == null ? null : mission(Moves.side(mk), Integer.parseInt(Moves.name(mk).substring(4).trim()));
    if (w == null || m == null) return new NullCommand();
    final List<GamePiece> stack = new ArrayList<>();
    for (String id : w[1].split(",")) { final GamePiece u = Detect.byId(id); if (u != null && u.getMap() != null) stack.add(u); }
    final int hex = Attack.loc(stack.get(0)), range = Terrain.distance(m.hex(), hex);
    int raw = 0;
    for (GamePiece u : m.on) raw += Combat.antiAir(u);
    int att = raw;
    String how = "";
    if (m.carrier() && !m.airfield()) {
      boolean special = false;
      for (GamePiece u : m.on) if (Moves.name(u).endsWith("SKNG") || Moves.name(u).endsWith("HELIX")) special = true;
      final int[] f = chart(range, m.aew(), special);
      att = Math.max(1, (raw * f[0] + f[1] - 1) / f[1]);
      if (f[0] != f[1]) how = " (" + raw + " x " + f[0] + "/" + f[1] + " at " + range + (range == 1 ? " hex" : " hexes")
                              + (m.aew() ? " with" : " without") + " an AEW unit, rounded up: Aircraft Carrier CAP Chart)";
    }
    int def = 0;
    boolean interceptor = false;
    final List<String> parts = new ArrayList<>();
    for (GamePiece u : stack) {
      def += stackAA(u);
      parts.add(Moves.name(u) + " " + stackAA(u));
      if (Flight.INT.equals(Flight.role(u))) interceptor = true;
    }
    final int col = Combat.column(att, def, Combat.CAP), die = roll();
    final String r = Combat.A2A[die][col];
    final String[] h = r.split("/");
    final String side = m.side, enemy = Play.state().active;
    log.add(m.label() + " (" + Combat.list(m.on) + ") attacks " + enemy + "'s " + String.join(", ", parts) + " at " + range
            + (range == 1 ? " hex" : " hexes") + " (8.2): " + att + how + " to " + def + ", the CAP column "
            + Combat.ratio(Combat.CAP, col) + ". " + side + " rolls " + die + ": " + r + " (10.7).");
    final Flight.State fl = Flight.State.get();
    fl.caps.add(markerId);
    Command c = Play.set("CapWait", rest(w, markerId));
    // the CAP side: no losses nor "r" if the stack has no interceptor (10.7 step 6)
    String capHalf = h[0];
    if (!interceptor && !"0".equals(capHalf)) {
      log.add("No unit of the stack flies as an interceptor: " + m.label() + " ignores its result (10.7).");
      capHalf = "0";
    }
    final List<String[]> queue = new ArrayList<>();
    if (Combat.rtb(capHalf)) {
      log.add(m.label() + " returns to base: its units go to its Return to Base box (10.7).");
      final Point to = zonePoint(boxName(side, m.n, true));
      for (GamePiece u : m.on) c = c.append(Moves.main().placeOrMerge(u, to));
    }
    c = c.append(take(side, m.on, Combat.steps(capHalf), log));
    // the stack
    final int n = Combat.steps(h[1]);
    c = c.append(take(enemy, stack, n, log));
    if (Combat.rtb(h[1])) c = c.append(home(stack, fl, log));
    c = c.append(fl.save());
    return c.append(sync(log));
  }

  static String rest(String[] w, String used) {
    final List<String> ids = new ArrayList<>(Arrays.asList(w[0].split(",")));
    ids.remove(used);
    return ids.isEmpty() ? "" : String.join(",", ids) + "|" + w[1];
  }

  /** Steps of damage to a side's units: automatic for one unit or more steps than they have, else shared out on the card. */
  static Command take(String side, List<GamePiece> us, int n, List<String> log) {
    if (n == 0 || us.isEmpty()) return new NullCommand();
    int life = 0;
    for (GamePiece u : us) life += Combat.life(u);
    if (us.size() == 1 || n >= life) {
      Command c = new NullCommand();
      int left = n;
      for (GamePiece u : us) {
        final int k = Math.min(left, Combat.life(u));
        for (int j = 0; j < k; j++) {
          final boolean gone = Combat.life(u) == 1;
          c = c.append(Combat.damage(u, log));
          left--;
          if (gone) break;
        }
      }
      return c;
    }
    log.add(side + " takes " + n + " steps of damage: " + side + "'s player shares them out by clicking the units to damage on the card (10.7).");
    final String entry = side + "|" + n + "|0|" + String.join(",", Attack.ids(us));
    final String was = Play.prop("CapLoss");
    return Play.set("CapLoss", was.isEmpty() ? entry : was + ";" + entry);   // one side at a time
  }

  static Command lose(String id, List<String> log) {
    final String[] l = loss();
    final GamePiece u = Detect.byId(id);
    if (l == null || u == null) return new NullCommand();
    final boolean gone = Combat.life(u) == 1;
    Command c = Combat.damage(u, log);
    final int left = Integer.parseInt(l[1]) - 1;
    final List<String> ids = new ArrayList<>(Arrays.asList(l[3].split(",")));
    if (gone) ids.remove(id);
    final String q = queued();
    if (left > 0 && !ids.isEmpty()) {
      return c.append(Play.set("CapLoss", l[0] + "|" + left + "|0|" + String.join(",", ids) + (q.isEmpty() ? "" : ";" + q)));
    }
    return c.append(Play.set("CapLoss", q)).append(sync(log));
  }

  /**
   * An active stack with an "r" from CAP: back where it began if it has used half its Movement Allowance or less (8.4,
   * 10.7); otherwise it flies home now and makes no attack.
   */
  static Command home(List<GamePiece> stack, Flight.State fl, List<String> log) {
    final Moves.State st = Moves.State.now();
    int ma = Integer.MAX_VALUE;
    for (GamePiece u : stack) ma = Math.min(ma, Moves.allowance(u));
    final int used = ma - st.left;
    Command c = new NullCommand();
    if (2 * used <= ma) {
      for (GamePiece u : stack) {
        if (u.getMap() == null) continue;
        final String o = fl.origin.get(u.getId());
        Point to = null;
        if (o == null || o.startsWith("A")) to = o == null ? null : Terrain.centre(Integer.parseInt(o.substring(1)));
        else to = zonePoint(o.substring(1));
        if (to != null) c = c.append(Moves.main().placeOrMerge(u, to));
      }
      log.add(Moves.names(stack) + " return" + (stack.size() == 1 ? "s" : "") + " to where " + (stack.size() == 1 ? "it" : "they")
              + " began, having used " + used + " of " + ma + " hexes of Movement Allowance (8.4).");
      st.left = 0;
      return c.append(Play.set("Moves", st.toString()));
    }
    fl.rtb = true;
    log.add(Moves.names(stack) + " must return to base: " + (stack.size() == 1 ? "it has" : "they have") + " used more than half"
            + " the Movement Allowance, so " + (stack.size() == 1 ? "it flies" : "they fly") + " home now and make no attack (8.4).");
    return c;
  }

  // ------------------------------------------------------------------ CAP over ships attacked by SSMs (8.3, 10.4 step 5)

  /** The Anti-Air a CAP mission over this hex adds against an SSM attack: 2 per US F14, 1 per other INT unit. */
  static int ssmDefense(String side, int hex, List<String> parts) {
    int n = 0;
    for (Mission m : missions()) {
      if (!m.side.equals(side) || m.hex() != hex) continue;
      for (GamePiece u : m.on) {
        if (Moves.name(u).equals("INT F-14")) n += 2;
        else if ("INT".equals(Moves.type(u))) n += 1;
      }
    }
    if (n > 0) parts.add("CAP " + n);
    return n;
  }
}
