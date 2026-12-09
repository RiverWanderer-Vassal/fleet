package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.counters.GamePiece;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * The Strategic Air Phase (rule 7.0) and the Strategic Air Displays: the checks on air units given missions (the
 * Allocation Segment, the Strategic Air Mission Eligibility Chart, the zone range of 7.1), on the Return to Base boxes
 * (7.5) and on their return in the Strategic Air Mission Termination Phase; the card's step-by-step guide for each
 * segment, with what the displays hold now (who fights where, who may bounce whom, who may detect what); and the
 * moves the rules make themselves: interceptors to Return to Base at the end of the Bounce Segment (7.2), and
 * reconnaissance units at the end of the Strategic Detection Segment (7.3).
 *
 * <p>Where each unit came from is kept in the global property {@code Strat}: unit id = zone ~ "airfield" or its carrier's
 * display, so that its Return to Base box and its return can be checked.
 */
public final class Strat {
  private Strat() { }

  static final String RECON = "Reconnaissance", INT = "Interception", TAC = "Tactical Coordination", MINE = "Mining";
  static final List<String> MISSIONS = Arrays.asList(RECON, INT, TAC, MINE);
  static final String RTB = "Return to Base, ";

  /**
   * The Strategic Air Mission Eligibility Chart (7.1), as the 2nd Fleet player chart card prints it: INT units fly
   * Reconnaissance (note 1: never Strategic Detection on submarines) or Interception; ATK units Reconnaissance (note 1);
   * RCN units Reconnaissance (note 2: the Soviet T16D and T95D never detect NATO submarines), Tactical Coordination or
   * Mining; AEW units Reconnaissance; EW units no strategic missions at all. Mining is an optional rule, off.
   */
  static final java.util.Map<String, List<String>> ELIGIBLE = new HashMap<>();
  static {
    ELIGIBLE.put("INT", Arrays.asList(RECON, INT));
    ELIGIBLE.put("ATK", Arrays.asList(RECON));
    ELIGIBLE.put("RCN", Arrays.asList(RECON, TAC, MINE));
    ELIGIBLE.put("EW", new ArrayList<>());
    ELIGIBLE.put("AEW", Arrays.asList(RECON));
  }

  /** The carriers' displays and their carriers (5.4, 7.1: a carrier's aircraft fly from its zone). */
  static final java.util.Map<String, String> CARRIERS = new LinkedHashMap<>();
  static {
    CARRIERS.put("Roosevelt", "RSVLT"); CARRIERS.put("Coral Sea", "CRSEA"); CARRIERS.put("Independence", "INDPN");
    CARRIERS.put("Invincible", "INVCL"); CARRIERS.put("Illustrious", "ILTRS"); CARRIERS.put("Kiev", "KIEV");
    CARRIERS.put("Baku", "BAKU"); CARRIERS.put("Kremlin", "KRML");
  }

  // ------------------------------------------------------------------ the phase

  static boolean inPhase(String id, int step) {
    final Play.State s = Play.state();
    return s.phase >= 0 && id.equals(Play.PHASES.get(s.phase).id) && (step < 0 || s.step == step);
  }

  static boolean allocation() { return inPhase("E", 0); }

  /** The side whose air units the last checked move took onto or off a display in the Allocation Segment, or null. */
  static String allocSide;

  // ------------------------------------------------------------------ zones and ranges

  /** The range in zones of an air unit with this Movement Allowance (7.1). */
  static int range(int ma) { return ma >= 71 ? 3 : ma >= 51 ? 2 : ma >= 26 ? 1 : 0; }

  /** Zones between two zones (the Strategic Air Display's "1 Zone", "2 Zones" and "3 Zones"); 99 if no way. */
  static int distance(String a, String b) {
    if (a == null || b == null) return 99;
    if (a.equals(b)) return 0;
    Terrain.load();
    final List<String[]> links = Terrain.ZONE_LINKS.getOrDefault(Terrain.isFrench() ? "french" : "base", new ArrayList<>());
    final java.util.Map<String, Integer> d = new HashMap<>();
    final Deque<String> q = new ArrayDeque<>();
    d.put(a, 0);
    q.add(a);
    while (!q.isEmpty()) {
      final String z = q.poll();
      for (String[] l : links) {
        final String n = l[0].equals(z) ? l[1] : l[1].equals(z) ? l[0] : null;
        if (n != null && !d.containsKey(n)) { d.put(n, d.get(z) + 1); q.add(n); }
      }
    }
    return d.getOrDefault(b, 99);
  }

  static String zones(int n) { return n == 1 ? "1 zone" : n + " zones"; }

  static String rtbBox(int d) { return RTB + (d <= 0 ? "Occupy" : d == 1 ? "1 Zone" : d + " Zones"); }

  // ------------------------------------------------------------------ the displays

  static List<Map> displays() {
    final List<Map> out = new ArrayList<>();
    final GameModule gm = GameModule.getGameModule();
    if (gm == null) return out;
    for (Map m : gm.getComponentsOf(Map.class)) if (isDisplay(m)) out.add(m);
    return out;
  }

  static boolean isDisplay(Map m) { return m != null && m.getMapName() != null && m.getMapName().endsWith("Strategic Air Display"); }

  static String displaySide(Map m) { return m.getMapName().startsWith("NATO") ? "NATO" : "Soviet"; }

  /** {zone, box} of a point on a display, or null outside the boxes. */
  static String[] box(Map m, Point p) {
    final String n = m.locationName(p);
    final int i = n == null ? -1 : n.indexOf(": ");
    return i < 0 ? null : new String[] {n.substring(0, i), n.substring(i + 2)};
  }

  /** The centre of a box of a side's display. */
  static Point centre(String side, String zone, String box) {
    Terrain.load();
    for (Object[] b : Terrain.SAD_BOXES.getOrDefault(side + "|" + (Terrain.isFrench() ? "french" : "base"), new ArrayList<>())) {
      if (zone.equals(b[0]) && box.equals(b[1])) {
        final Rectangle r = (Rectangle) b[2];
        return new Point(r.x + r.width / 2, r.y + r.height / 2);
      }
    }
    return null;
  }

  /** The air units on a display, each with {zone, box}. */
  static java.util.Map<GamePiece, String[]> onDisplay(Map m) {
    final java.util.Map<GamePiece, String[]> out = new LinkedHashMap<>();
    for (GamePiece p : Moves.leaves(m)) {
      if (!Play.AIR.equals(Moves.what(p))) continue;
      final String[] b = box(m, p.getPosition());
      out.put(p, b == null ? new String[] {"", ""} : b);
    }
    return out;
  }

  // ------------------------------------------------------------------ where each unit came from

  static java.util.Map<String, String[]> origins() {
    final java.util.Map<String, String[]> out = new LinkedHashMap<>();
    for (String e : Play.prop("Strat").split(";")) {
      final int i = e.indexOf('=');
      if (i <= 0) continue;
      final String[] v = e.substring(i + 1).split("~", -1);
      if (v.length == 2) out.put(e.substring(0, i), v);
    }
    return out;
  }

  static Command save(java.util.Map<String, String[]> o) {
    final StringBuilder b = new StringBuilder();
    for (java.util.Map.Entry<String, String[]> e : o.entrySet()) {
      if (b.length() > 0) b.append(';');
      b.append(e.getKey()).append('=').append(e.getValue()[0]).append('~').append(e.getValue()[1]);
    }
    return Play.set("Strat", b.toString());
  }

  /** The zone an air unit flies from now: its airfield's, or its carrier's (null if it is on neither). */
  static String[] base(Moves.From f) {
    final Map main = Moves.main();
    if (f.map != main) return null;
    final int h = Terrain.hexAt(f.at);
    if (Terrain.onMap(h)) {
      return Terrain.friendlyAirfield(h, Moves.side(f.piece)) ? new String[] {Terrain.zone(main, h), "airfield"} : null;
    }
    final String where = Terrain.zone(main, h);
    if (!where.endsWith("Carrier Display")) return null;
    final String z = carrierZone(where);
    return z == null ? null : new String[] {z, where};
  }

  /** The zone of the carrier whose display this is: its hex on the map, or its Task Force's. */
  static String carrierZone(String display) {
    final Map main = Moves.main();
    String code = null;
    for (java.util.Map.Entry<String, String> e : CARRIERS.entrySet()) if (display.startsWith(e.getKey())) code = e.getValue();
    if (code == null) return null;
    for (GamePiece p : Moves.leaves(main)) {
      if (!Moves.name(p).endsWith("CV " + code)) continue;
      final int h = Terrain.hexAt(p.getPosition());
      if (Terrain.onMap(h)) return Terrain.zone(main, h);
      for (java.util.Map.Entry<String, List<Integer>> tf : Terrain.TF_BOXES.entrySet()) {
        if (!tf.getValue().contains(h)) continue;
        final String[] k = tf.getKey().split(" ");
        for (GamePiece q : Moves.leaves(main)) {
          if (Moves.taskForce(q) && k[0].equals(Moves.side(q)) && Moves.name(q).replaceAll("\\D", "").equals(k[1])
              && Terrain.onMap(Terrain.hexAt(q.getPosition()))) {
            return Terrain.zone(main, Terrain.hexAt(q.getPosition()));
          }
        }
      }
    }
    return null;
  }

  // ------------------------------------------------------------------ the checks of a move (RulesMover)

  /**
   * Checks air units moved onto, within or off a Strategic Air Display. Returns the move's command (with the log and
   * the record of where each unit came from), or null if refused (the caller undoes the move).
   */
  static Command check(List<Moves.From> from, Command moved, Map to) {
    allocSide = null;
    final List<Moves.From> air = new ArrayList<>();
    for (Moves.From f : from) {
      if (Play.AIR.equals(Moves.what(f.piece)) && (isDisplay(to) || isDisplay(f.map))) air.add(f);
    }
    if (air.isEmpty() || Play.prop("Play").isEmpty() || Moves.settingUp()) return moved;
    Moves.lastRefusal = "";
    Terrain.load();
    final java.util.Map<String, String[]> o = origins();
    final List<String> log = new ArrayList<>();
    for (Moves.From f : air) {
      final GamePiece u = f.piece;
      final String side = Moves.side(u), name = Moves.name(u);
      if (allocation() && SealedAir.done(side)) {   // sealed: no more changes this Game Turn (7.1, fleet.SealedAir)
        Moves.attempt = "Change " + side + "'s strategic air missions";
        return Moves.refuse(side + " has sealed its strategic air missions for this Game Turn (7.1)");
      }
      if (allocation()) allocSide = side;
      if (isDisplay(to)) {
        final String[] b = box(to, u.getPosition());
        Moves.attempt = b == null ? "Put " + name + " on the " + to.getMapName()
                                  : (MISSIONS.contains(b[1]) ? "Give " + name + " " + (INT.equals(b[1]) ? "an " : "a ") + b[1]
                                                               + " mission in the " + b[0]
                                                             : "Put " + name + " in the " + b[0] + "'s \"" + b[1] + "\" box");
        if (b == null) return Moves.refuse("Put an air unit in one of the boxes of the Strategic Air Display (7.1, 7.5)");
        if (!side.equals(displaySide(to))) return Moves.refuse(side + " air units go on the " + side + " Strategic Air Display (7.1)");
        if (MISSIONS.contains(b[1])) {
          if (!allocation()) {
            return Moves.refuse("Air units are given strategic missions only in the Allocation Segment of the Strategic Air"
                                + " Phase, on AM Game Turns (7.1)");
          }
          if (MINE.equals(b[1])) return Moves.refuse("Mining missions are an optional rule of the Advanced Game (23.0), which is off");
          final String type = Moves.type(u);
          if (!ELIGIBLE.getOrDefault(type, new ArrayList<>()).contains(b[1])) {
            final List<String> can = new ArrayList<>(ELIGIBLE.getOrDefault(type, new ArrayList<>()));
            can.remove(MINE);
            return Moves.refuse(can.isEmpty()
                                ? "An " + type + " unit flies no strategic missions (7.1, Strategic Air Mission Eligibility Chart)"
                                : "An " + type + " unit never flies " + b[1] + " missions (7.1, Strategic Air Mission"
                                  + " Eligibility Chart): " + String.join(" or ", can));
          }
          final String[] home = isDisplay(f.map) ? o.get(u.getId()) : base(f);
          if (home == null) {
            return Moves.refuse("An air unit goes on a mission from a friendly airfield or its aircraft carrier (7.1)");
          }
          if ("Soviet".equals(side) && "Biscay Zone".equals(b[0]) && "airfield".equals(home[1])) {
            return Moves.refuse("Soviet land-based air units never fly strategic missions in the Biscay Zone"
                                + " (Bringing in the French, rule 4)");
          }
          final int ma = Moves.allowance(u), r = range(ma), d = distance(home[0], b[0]);
          if (d > r) {
            return Moves.refuse(name + " flies missions " + (r == 0 ? "only in the zone of its base" : "up to " + zones(r)
                                + " from the zone of its base") + " (Movement Allowance " + ma + ", 7.1): the " + b[0]
                                + " is " + zones(d) + " from the " + home[0]);
          }
          o.put(u.getId(), home);
          log.add(side + " puts " + name + " on " + (INT.equals(b[1]) ? "an " : "a ") + b[1] + " mission in the " + b[0] + ", "
                  + (d == 0 ? "its own zone" : zones(d) + " from the " + home[0]) + " (7.1).");
        }
        else {
          final String[] home = o.get(u.getId());
          final String[] was = isDisplay(f.map) ? box(f.map, f.at) : null;
          if (home == null || was == null || !MISSIONS.contains(was[1])) {
            if (was != null && was[1].startsWith(RTB)) continue;   // tidying within Return to Base
            return Moves.refuse("Only air units on strategic missions go in the Return to Base boxes (7.5)");
          }
          final String want = rtbBox(distance(home[0], was[0]));
          if (!was[0].equals(b[0]) || !want.equals(b[1])) {
            return Moves.refuse(name + " returns to base in the " + was[0] + "'s \"" + want.substring(RTB.length())
                                + "\" box: it flew " + zones(distance(home[0], was[0])) + " from the " + home[0] + " (7.5)");
          }
          log.add(side + "'s " + name + " leaves its " + was[1] + " mission in the " + was[0] + " and returns to base (7.5).");
        }
      }
      else {
        // off a display: in the Allocation Segment, back to where it came from; in the Night, home (7.5)
        final boolean home = inPhase("P", -1);
        final int dest = Terrain.hexAt(u.getPosition());
        Moves.attempt = "Land " + name + " at " + (Terrain.onMap(dest) ? Terrain.place(to, dest) : to.locationName(u.getPosition()));
        if (!allocation() && !home) {
          return Moves.refuse("Air units on strategic missions stay on the display until the Strategic Air Mission"
                              + " Termination Phase of the next Night Game Turn (7.1, 7.5); one destroyed in combat is deleted");
        }
        final String[] h = o.get(u.getId());
        final String why = landing(u, h, to);
        if (why != null) return Moves.refuse(why);
        o.remove(u.getId());
        final int hex = Terrain.hexAt(u.getPosition());
        final String at = Terrain.onMap(hex) ? Terrain.place(to, hex) : to.locationName(u.getPosition());
        log.add(home ? side + "'s " + name + " ends its strategic mission and lands at " + at + " (7.5)."
                     : side + " takes " + name + " off its strategic mission, back to " + at + " (7.1).");
      }
    }
    Command c = moved.append(save(o));
    for (String l : log) {
      final Command chat = Play.chat("* " + l);
      chat.execute();
      c = c.append(chat);
    }
    Moves.lastLog = String.join("\n", log);
    Play.changed();
    return c;
  }

  /** Why a unit may not land there off the display (7.5), or null: its carrier's display, or an airfield of its zone. */
  static String landing(GamePiece u, String[] home, Map to) {
    final Map main = Moves.main();
    if (to != main) return "Air units land on the map or on their carrier's display (7.5)";
    final int hex = Terrain.hexAt(u.getPosition());
    final String where = Terrain.zone(main, hex);
    if (home != null && !"airfield".equals(home[1])) {
      return where.equals(home[1]) ? null : Moves.name(u) + " flew from the " + home[1] + " and returns to it (7.5)";
    }
    if (!Terrain.onMap(hex) || !Terrain.friendlyAirfield(hex, Moves.side(u))) {
      return "Air units return to a friendly airfield (7.5); with none in the zone they started from, they are destroyed";
    }
    if (home != null && !where.equals(home[0])) {
      return Moves.name(u) + " returns to an airfield in the " + home[0] + ", the zone it started from (7.5)";
    }
    int fighters = 0;
    for (GamePiece q : Moves.unitsIn(hex)) {
      if (Moves.side(u).equals(Moves.side(q)) && ("INT".equals(Moves.type(q)) || "ATK".equals(Moves.type(q)))) fighters++;
    }
    if (fighters > 4) return "At most four INT and ATK units at an airfield at any time (6.0)";
    return null;
  }

  // ------------------------------------------------------------------ the moves the rules make

  /**
   * Every unit on this mission to its Return to Base box (7.2: interceptors at the end of the Bounce Segment; 7.3:
   * reconnaissance units at the end of the Strategic Detection Segment). Done here; returns the command to send.
   */
  static Command toBase(String mission, List<String> log) {
    final java.util.Map<String, String[]> o = origins();
    Command c = new NullCommand();
    for (Map m : displays()) {
      final String side = displaySide(m);
      final List<String> names = new ArrayList<>();
      for (java.util.Map.Entry<GamePiece, String[]> e : onDisplay(m).entrySet()) {
        if (!mission.equals(e.getValue()[1])) continue;
        final String zone = e.getValue()[0];
        final String[] home = o.get(e.getKey().getId());
        final Point at = centre(side, zone, rtbBox(home == null ? 0 : distance(home[0], zone)));
        if (at == null) continue;
        c = c.append(m.placeOrMerge(e.getKey(), at));
        names.add(Moves.name(e.getKey()) + " (" + zone + ")");
      }
      if (!names.isEmpty()) {
        log.add(side + "'s units on " + mission + " missions return to base: " + String.join(", ", names)
                + (INT.equals(mission) ? " (7.2)." : " (7.3)."));
      }
    }
    return c;
  }

  /** One air unit on a Reconnaissance mission that detected (or tried to) goes to its Return to Base box (9.2, 7.5). */
  static Command home(GamePiece a, List<String> log) { return home(a, log, "9.2, 7.5"); }

  /** An air unit on the displays to its Return to Base box (7.5), the rules cited in the log. */
  static Command home(GamePiece a, List<String> log, String rules) {
    final Map m = a.getMap();
    if (!isDisplay(m)) return new NullCommand();
    final String[] b = box(m, a.getPosition());
    if (b == null) return new NullCommand();
    final String[] from = origins().get(a.getId());
    final String rtb = rtbBox(from == null ? 0 : distance(from[0], b[0]));
    final Point at = centre(displaySide(m), b[0], rtb);
    if (at == null) return new NullCommand();
    log.add(Moves.name(a) + " goes to the \"" + rtb + "\" box of the " + b[0] + " (" + rules + ").");
    return m.placeOrMerge(a, at);
  }

  /** What still holds the Night's Next phase: units on the displays (7.5), or null. */
  static String stillOut() {
    final List<String> out = new ArrayList<>();
    for (Map m : displays()) {
      final int n = onDisplay(m).size();
      if (n > 0) out.add(n + " " + displaySide(m) + (n == 1 ? " air unit" : " air units"));
    }
    return out.isEmpty() ? null : String.join(" and ", out) + " still on the Strategic Air Displays: land "
           + (out.size() == 1 && out.get(0).startsWith("1 ") ? "it" : "them") + " at an airfield of the zone they started"
           + " from or on their carrier, or delete those with no friendly airfield there (7.5)";
  }

  // ------------------------------------------------------------------ the card's guide

  /** Per zone, the units on each mission: zone -> side -> mission -> count. */
  static java.util.Map<String, java.util.Map<String, java.util.Map<String, Integer>>> missions() {
    final java.util.Map<String, java.util.Map<String, java.util.Map<String, Integer>>> out = new LinkedHashMap<>();
    for (Map m : displays()) {
      for (String[] b : onDisplay(m).values()) {
        if (!MISSIONS.contains(b[1])) continue;
        out.computeIfAbsent(b[0], z -> new HashMap<>()).computeIfAbsent(displaySide(m), s -> new HashMap<>())
           .merge(b[1], 1, Integer::sum);
      }
    }
    return out;
  }

  static int count(java.util.Map<String, java.util.Map<String, java.util.Map<String, Integer>>> ms, String zone, String side,
                   String mission) {
    final java.util.Map<String, Integer> m = ms.getOrDefault(zone, new HashMap<>()).get(side);
    if (m == null) return 0;
    if (mission != null) return m.getOrDefault(mission, 0);
    int n = 0;
    for (java.util.Map.Entry<String, Integer> e : m.entrySet()) if (!INT.equals(e.getKey())) n += e.getValue();
    return n;
  }

  static String units(int n) { return n + (n == 1 ? " unit" : " units"); }

  /** The card's text for the Strategic Air Phase's segments and the Termination Phase, or null for other phases. */
  public static String guide() {
    final Play.State s = Play.state();
    if (s.phase < 0) return null;
    final String id = Play.PHASES.get(s.phase).id;
    if ("P".equals(id)) {
      final String still = stillOut();
      return "Land every air unit on the Strategic Air Displays (7.5): drag it to a friendly airfield in the zone it"
             + " started from (at most four INT and ATK units at an airfield), or to its carrier's display. With no"
             + " friendly airfield there, it is destroyed."
             + "\nCheckpoint: " + (still == null ? "the displays are empty. Click Next phase." : still + ".");
    }
    if (!"E".equals(id)) return null;
    final java.util.Map<String, java.util.Map<String, java.util.Map<String, Integer>>> ms = missions();
    final List<String> lines = new ArrayList<>();
    switch (s.step) {
    case 0: {
      int nato = 0, soviet = 0;
      for (String z : ms.keySet()) {
        nato += count(ms, z, "NATO", INT) + count(ms, z, "NATO", null);
        soviet += count(ms, z, "Soviet", INT) + count(ms, z, "Soviet", null);
      }
      return "Allocation Segment (7.1): each player may give air units strategic missions (in secret if you wish)."
             + "\n1. Choose the mission. Interception: INT. Reconnaissance: INT, ATK, RCN, AEW. Tactical"
             + " Coordination: RCN. EW units fly no strategic missions."
             + "\n2. Choose the zone, within range of the zone of the unit's airfield or carrier. Movement Allowance 25"
             + " or less: its own zone; 26 to 50: 1 zone; 51 to 70: 2; 71 or more: 3."
             + "\n3. Drag it from its airfield or carrier to the mission box on your Strategic Air Display (toolbar:"
             + " NATO or Soviet Strategic Air). The module checks the mission and the range."
             + "\nUnits on missions are not activated in the next three Action Phases."
             + (SealedAir.on()
                ? "\nSealed (7.1: in secret): your moves stay on your computer until you click Seal; the other side sees"
                  + " them when both have sealed.\nCheckpoint: " + (SealedAir.holds() == null ? "both sides' missions are open. Click Next segment." : SealedAir.holds() + ".")
                : "\nCheckpoint: on missions now, NATO " + units(nato) + ", Soviet " + units(soviet) + ". Then click Next segment.");
    }
    case 1:
      if (Combat.hint() != null) return "Interception Segment (7.2), Air-to-Air Combat (10.7).\n" + Combat.hint();
      for (String z : ms.keySet()) {
        final int n = count(ms, z, "NATO", INT), v = count(ms, z, "Soviet", INT);
        if (n > 0 && v > 0) lines.add("the " + z + " (NATO " + n + ", Soviet " + v + ")");
      }
      return "Interception Segment (7.2)." + (lines.isEmpty()
             ? "\nCheckpoint: no Air-to-Air Combat, as no zone has interceptors of both sides. Click Next segment."
             : "\nAir-to-Air Combat (10.7) must take place in " + String.join("; ", lines) + ": one combat in each zone,"
               + " with all of each side's interceptors there. Click its button on this card: the module rolls who attacks"
               + " (even NATO, odd Soviet), adds up each side's Anti-Air values, finds the Interception column and rolls"
               + " the result. A side with steps of damage shares them out by clicking its units' Damage buttons; units"
               + " with an \"r\" go to their Return to Base boxes."
               + "\nCheckpoint: " + (Combat.holds() == null ? "all fought. Click Next segment." : Combat.holds() + "."));
    case 2:
      if (Combat.hint() != null) return "Bounce Segment (7.2, 10.7).\n" + Combat.hint();
      for (String z : ms.keySet()) {
        for (String side : new String[] {"NATO", "Soviet"}) {
          final int i = count(ms, z, side, INT), t = count(ms, z, Play.other(side), null);
          if (i > 0 && t > 0 && !Combat.State.get().bounced.contains(side + "@" + z)) {
            lines.add(side + "'s interceptors in the " + z + " may bounce the " + Play.other(side) + " "
                      + units(t) + " on other missions there");
          }
        }
      }
      return "Bounce Segment (7.2)." + (lines.isEmpty()
             ? "\nCheckpoint: no bounces, as no zone has interceptors and enemy units on other missions."
             : "\nYou may bounce: " + String.join("; ", lines) + ". Click the bounce button on this card: one roll on the"
               + " Bounce column of the Air-to-Air Combat Results Table for all of them; the interceptors suffer nothing.")
             + "\nNext segment puts every interceptor still on its mission in its Return to Base box (7.2).";
    case 3:
      for (String side : new String[] {"Soviet", "NATO"}) {
        for (String z : ms.keySet()) {
          final int r = count(ms, z, side, RECON);
          if (r > 0) lines.add(side + ": " + units(r) + " in the " + z + " (" + targets(Play.other(side), z) + ")");
        }
      }
      return "Strategic Detection Segment (9.2), the Soviet player first."
             + "\nEach Reconnaissance unit may put a Strategic Detection marker on one enemy surface unit or stack in"
             + " its zone, or try for one enemy submarine there (Submarine Detection Table; never in pack ice; not by"
             + " INT or ATK units, nor by the Soviet Tu-16D and Tu-95D)."
             + "\nClick to detect: select an enemy stack or submarine on the map in a zone where you have"
             + " Reconnaissance units, then click its button on this card. The unit that detected goes to its Return to"
             + " Base box."
             + (Detect.hint() != null ? "\n" + Detect.hint() : "")
             + "\nCheckpoint: " + (lines.isEmpty() ? "no Reconnaissance units on the displays." : String.join("; ", lines) + ".")
             + "\nNext phase puts every Reconnaissance unit in its Return to Base box (7.3).";
    default:
      return null;
    }
  }

  /** The enemy units a reconnaissance unit in this zone could detect (9.2). */
  static String targets(String enemy, String zone) {
    final Map main = Moves.main();
    final java.util.Set<Integer> stacks = new java.util.HashSet<>();
    int subs = 0;
    for (GamePiece p : Moves.leaves(main)) {
      if (!enemy.equals(Moves.side(p))) continue;
      final int h = Terrain.hexAt(p.getPosition());
      if (!Terrain.onMap(h) || !zone.equals(Terrain.zone(main, h))) continue;
      if (Play.SURFACE.equals(Moves.what(p))) stacks.add(h);
      else if (Play.SUBMARINE.equals(Moves.what(p)) && !"pack".equals(Terrain.kind(h))) subs++;
    }
    return enemy + " there: " + stacks.size() + (stacks.size() == 1 ? " surface stack, " : " surface stacks, ") + subs
           + (subs == 1 ? " submarine" : " submarines");
  }
}
