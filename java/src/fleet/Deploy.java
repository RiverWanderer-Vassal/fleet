package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.counters.GamePiece;

import java.awt.Point;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * The Advanced Game's set-up (28.0, 28.3), walked through on the Sequence of Play card: the Deployment Charts of the
 * NATO and Soviet Deployment/Reinforcement Cards (deploy.txt, from src/deployment.py) at the Preparedness Level chosen,
 * each level adding to the one before.
 * <ol>
 * <li>Commando markers (one die roll each) and Parachute markers, set aside (28.3 steps 1 and 2; logged).</li>
 * <li>The rigid set-up units, set up at once at their ports, airfields and hexes, and the air units on their carriers'
 *     displays (step 3). Replenishment units (italics on the card) only with the Logistics option.</li>
 * <li>The free set-up procedure (step 4): the die decides who sets up next (even, including 0, NATO; odd, Soviet), one
 *     surface group or one submarine at a time, until one side has none left; the other then sets up the rest. The
 *     player picks any of his groups or submarines (they may be done in any order), the hexes it may go to are lit,
 *     and a click on one sets it up there. The last one set up may be moved again until the next is set up (a
 *     misplaced click; the die roll stands).</li>
 * <li>The Soviet original strategy (27.0), at any time before play; then the Reinforcement Track boxes (step 5), Task
 *     Force/Group markers (6.2, as the players wish) and Game Turn 1.</li>
 * </ol>
 * The free set-up restrictions (28.3): not in or next to any base hex; not in or next to a hex with enemy units;
 * a submarine alone in its hex and not next to friendly units; a surface group all in one hex. "Within n sea hexes"
 * counts hexes by water (sea, drift ice and coastal hexes, never across an all-land hexside); "within n hexes"
 * counts straight.
 */
final class Deploy {
  private Deploy() { }

  static final String[] LEVELS = {"Low", "Moderate", "High"};
  static final String[] STRATEGIES = {"Defensive", "Restricted", "Unrestricted", "World War 3"};

  /** A free set-up surface group or submarine. */
  static final class Item {
    String side, level, id, kind, title, where, terrain;
    boolean french;   // "Bringing in the French": only with the map with the Biscay Zone
    final List<String> zones = new ArrayList<>(), except = new ArrayList<>();
    int nearKey = -1, nearN;
    boolean nearSea;
    final List<String> names = new ArrayList<>();
    final List<Boolean> repl = new ArrayList<>();

    boolean sub() { return "sub".equals(kind); }

    /** Its counters, without replenishment units unless Logistics is used. */
    List<String> units(boolean lg) {
      final List<String> out = new ArrayList<>();
      for (int i = 0; i < names.size(); i++) if (lg || !repl.get(i)) out.add(names.get(i));
      return out;
    }

    String label() { return sub() ? names.get(0) : title; }
  }

  static final List<Item> ITEMS = new ArrayList<>();
  /** side, level, x, y, place, name, replenishment (0/1)[, french]. */
  static final List<String[]> RIGID = new ArrayList<>();
  /** side|level -> {count, units, Reinforcement Track box}. */
  static final java.util.Map<String, String[]> PARA = new HashMap<>();

  static synchronized void load() {
    if (!ITEMS.isEmpty() || GameModule.getGameModule() == null) return;
    try (InputStream in = GameModule.getGameModule().getDataArchive().getInputStream("deploy.txt");
         BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      String line;
      while ((line = r.readLine()) != null) {
        final String[] f = line.split("\t", -1);
        switch (f[0]) {
        case "R": RIGID.add(Arrays.copyOfRange(f, 1, f.length)); break;
        case "F": {
          final Item it = new Item();
          it.side = f[1]; it.level = f[2]; it.id = f[3]; it.kind = f[4]; it.title = f[5]; it.where = f[6]; it.terrain = f[7];
          if (!f[8].isEmpty()) it.zones.addAll(Arrays.asList(f[8].split(",")));
          if (!f[9].isEmpty()) it.except.addAll(Arrays.asList(f[9].split(",")));
          if (!f[10].isEmpty()) {
            final String[] n = f[10].split(",");
            it.nearKey = Integer.parseInt(n[0]); it.nearN = Integer.parseInt(n[1]); it.nearSea = "sea".equals(n[2]);
          }
          for (String u : f[11].split(";")) {
            final int slash = u.lastIndexOf('/');
            it.names.add(u.substring(0, slash));
            it.repl.add("1".equals(u.substring(slash + 1)));
          }
          it.french = f.length > 12 && "french".equals(f[12]);
          ITEMS.add(it);
          break;
        }
        case "P": PARA.put(f[1] + "|" + f[2], new String[] {f[3], f[4], f[5]}); break;
        default: break;
        }
      }
    }
    catch (Exception e) {
      ITEMS.clear();
      RIGID.clear();
      PARA.clear();
    }
  }

  static int levelIndex(String level) { return Arrays.asList(LEVELS).indexOf(level); }

  // ------------------------------------------------------------------ the state (global property Deploy)

  /** level | Logistics 0/1 | short/long | side to set up next | its die | id@hex,... set up | strategy | commandos N,S | done 0/1 */
  static final class St {
    String level = "", len = "long", turn = "", strategy = "";
    boolean lg, done;
    int roll = -1, cmdN, cmdS;
    final LinkedHashMap<String, Integer> placed = new LinkedHashMap<>();

    static St parse(String v) {
      final St s = new St();
      if (v == null || v.isEmpty()) return s;
      final String[] f = v.split("\\|", -1);
      try {
        s.level = f[0]; s.lg = "1".equals(f[1]); s.len = f[2]; s.turn = f[3]; s.roll = Integer.parseInt(f[4]);
        if (!f[5].isEmpty()) for (String p : f[5].split(",")) { final String[] q = p.split("@"); s.placed.put(q[0], Integer.parseInt(q[1])); }
        s.strategy = f[6];
        final String[] c = f[7].split(",");
        s.cmdN = Integer.parseInt(c[0]); s.cmdS = Integer.parseInt(c[1]);
        s.done = "1".equals(f[8]);
      }
      catch (RuntimeException e) { return new St(); }
      return s;
    }

    @Override public String toString() {
      final StringBuilder p = new StringBuilder();
      for (java.util.Map.Entry<String, Integer> e : placed.entrySet()) p.append(p.length() == 0 ? "" : ",").append(e.getKey()).append('@').append(e.getValue());
      return String.join("|", level, lg ? "1" : "0", len, turn, String.valueOf(roll), p, strategy, cmdN + "," + cmdS, done ? "1" : "0");
    }

    String last() {
      String l = null;
      for (String k : placed.keySet()) l = k;
      return l;
    }
  }

  static St st() { return St.parse(Play.prop("Deploy")); }

  /** The Advanced Game's set-up is under way (the card shows it, not the Sequence of Play). */
  static boolean active() {
    final St s = st();
    return !s.level.isEmpty() && !s.done;
  }

  /** The free set-up items at the state's level (Low, plus Moderate, plus High), with counters to set up. */
  static List<Item> items(St s) {
    load();
    final List<Item> out = new ArrayList<>();
    final int lv = levelIndex(s.level);
    final boolean fr = Terrain.isFrench();
    for (Item it : ITEMS) if (levelIndex(it.level) <= lv && !it.units(s.lg).isEmpty() && (fr || !it.french)) out.add(it);
    return out;
  }

  static List<Item> left(St s, String side) {
    final List<Item> out = new ArrayList<>();
    for (Item it : items(s)) if (it.side.equals(side) && !s.placed.containsKey(it.id)) out.add(it);
    return out;
  }

  static Item item(String id) {
    load();
    for (Item it : ITEMS) if (it.id.equals(id)) return it;
    return null;
  }

  /** The item this computer's player has picked to set up (not shared: each player picks his own). */
  static String selected = null;

  // ------------------------------------------------------------------ dice

  /** For the tests: the next die rolls (0 to 9). */
  static final Deque<Integer> rigged = new ArrayDeque<>();

  static int roll() { return Dice.d10("Advanced Game set-up roll", rigged); }   // Fair Play (fleet.Dice)

  /** Who sets up next (28.3 free set-up procedure): a die roll while both have units left; else the one who has. */
  private static void next(St s, List<String> log) {
    final int n = left(s, "NATO").size(), v = left(s, "Soviet").size();
    if (n > 0 && v > 0) {
      s.roll = roll();
      s.turn = s.roll % 2 == 0 ? "NATO" : "Soviet";
      log.add("Free set-up: the die rolls " + s.roll + " (" + (s.roll % 2 == 0 ? "even" : "odd") + "), " + s.turn
              + " sets up one surface group or one submarine (28.3).");
    }
    else if (n > 0 || v > 0) {
      s.roll = -1;
      s.turn = n > 0 ? "NATO" : "Soviet";
      log.add(Play.other(s.turn) + " has no free set-up units left: " + s.turn + " sets up the rest, in any order (28.3).");
    }
    else {
      s.roll = -1;
      s.turn = "";
      log.add("The free set-up is complete (28.3). Task Group/Force markers may now be placed on stacks of surface units (6.2).");
    }
  }

  // ------------------------------------------------------------------ the start: steps 1 to 3

  /**
   * Starts the Advanced Game's set-up (called by the new game's step): the time of year and game length agreed, the
   * Commando and Parachute markers, the rigid set-up units placed and logged, and the first free set-up die roll.
   */
  static void start(String level, boolean lg, int timeOfYear, boolean shortGame) {
    load();
    final GameModule gm = GameModule.getGameModule();
    final Map main = Moves.main();
    final St s = new St();
    s.level = level; s.lg = lg; s.len = shortGame ? "short" : "long";
    final List<String> log = new ArrayList<>();
    Command cmd = new NullCommand();
    log.add("Advanced Game (28.0), Preparedness Level " + level + (lg ? ", with the Logistics rules (20.0)" : "")
            + ", a " + s.len + " game (28.1: " + (shortGame ? "one is added to the Armistice Table die rolls" : "no change to the "
            + "Armistice Table die rolls") + "; it ends at the Armistice or after Game Turn 36).");
    final String[] months = {"", "January to February", "March to April or November to December", "May to June or September to October", "July to August"};
    if (timeOfYear >= 1 && timeOfYear <= 4) {
      cmd = cmd.append(Tracks.put("Time of Year", "", Tracks.box("Time of Year: " + timeOfYear + " ")));
      log.add("Time of Year " + timeOfYear + " (" + months[timeOfYear] + "): the Time of Year marker is set on its track (16.0).");
    }
    // 1. Commando markers: one die roll each, whatever the level (28.3, 18.4); 2. Parachute markers (18.3)
    s.cmdN = roll();
    s.cmdS = roll();
    log.add("Commando markers (28.3, 18.4): NATO rolls " + s.cmdN + ", Soviet rolls " + s.cmdS + "; each sets that many aside.");
    int paraN = 0, paraS = 0;
    final List<String> paraUnits = new ArrayList<>();
    for (int i = 0; i <= levelIndex(level); i++) {
      final String[] pn = PARA.get("NATO|" + LEVELS[i]), ps = PARA.get("Soviet|" + LEVELS[i]);
      if (pn != null) { paraN += Integer.parseInt(pn[0]); }
      if (ps != null) { paraS += Integer.parseInt(ps[0]); }
    }
    log.add("Parachute markers (28.3, 18.3): NATO " + paraN + ", Soviet " + paraS + ", set aside.");
    // 3. the rigid set-up units
    final java.util.Map<String, List<String>> at = new LinkedHashMap<>();
    int n = 0;
    for (String[] r : RIGID) {
      if (levelIndex(r[1]) > levelIndex(level) || "1".equals(r[6]) && !lg) continue;
      if (r.length > 7 && "french".equals(r[7]) && !Terrain.isFrench()) continue;   // the French article's units
      final GamePiece p = Tracks.clone(r[5], r[0]);
      if (p == null || main == null) continue;
      cmd = cmd.append(main.placeOrMerge(p, new Point(Integer.parseInt(r[2]), Integer.parseInt(r[3]))));
      at.computeIfAbsent(r[0] + "|" + r[4], k -> new ArrayList<>()).add(r[5]);
      n++;
    }
    for (java.util.Map.Entry<String, List<String>> e : at.entrySet()) {
      final String[] k = e.getKey().split("\\|");
      final String where = k[1].startsWith("the ") ? "on " + k[1] : k[1].endsWith("Zone") ? "in the " + k[1] : "at " + k[1];
      log.add(k[0] + " sets up " + where + ": " + String.join(", ", e.getValue()) + " (rigid set-up, 28.3).");
    }
    if (Terrain.isFrench()) log.add("With \"Bringing in the French\" (The General Vol. 25 No. 1): its NATO and Soviet deployment is added.");
    log.add("Rigid set-up: " + n + " units at their places (28.3)" + (lg ? "" : "; replenishment units stay out without the Logistics rules") + ".");
    next(s, log);
    cmd = cmd.append(Play.set("Deploy", s.toString()));
    cmd = Dice.take(log).append(cmd);   // the rolls first (Fair Play)
    final Command chat = lines(log);
    chat.execute();
    gm.sendAndLog(cmd.append(chat).append(Steps.barrier()));   // the set-up: not undone (core-rules "Undo and Redo")
    selected = null;
    lastLog = String.join("\n", log);
    Play.changed();
  }

  static Command lines(List<String> log) {
    Command c = new NullCommand();
    for (String l : log) c = c.append(Play.chat("* " + l));
    return c;
  }

  /** What the last step wrote to the chat (for the tests). */
  static String lastLog = "";

  // ------------------------------------------------------------------ where an item may go (28.3)

  private static String litFor = null;
  private static java.util.Map<Integer, Integer> lit = new HashMap<>();

  /** The hexes the selected item may be set up in, lit on the map (1 each). */
  static java.util.Map<Integer, Integer> lit() {
    if (selected == null || !active()) return java.util.Collections.emptyMap();
    final String key = selected + "#" + Play.prop("Deploy") + "#" + Moves.leaves(Moves.main()).size();
    if (!key.equals(litFor)) {
      lit = new HashMap<>();
      final Item it = item(selected);
      if (it != null) for (int h : eligible(it, st())) lit.put(h, 1);
      litFor = key;
    }
    return lit;
  }

  /** Every hex of the map the item may be set up in now. */
  static List<Integer> eligible(Item it, St s) {
    final List<Integer> out = new ArrayList<>();
    final java.util.Map<Integer, Integer> water = it.nearSea ? waterDistance(it.nearKey, it.nearN) : null;
    final Item moving = s.placed.containsKey(it.id) ? it : null;   // moved again: its own counters do not count
    for (int c = 0; c < 60; c++) {
      for (int r = 0; r < 60; r++) {
        final int h = Terrain.key(c, r);
        if (why(it, h, water, moving) == null) out.add(h);
      }
    }
    return out;
  }

  /** Why the item may not be set up in this hex (28.3), or null if it may. moving: the item itself is there now. */
  static String why(Item it, int h, java.util.Map<Integer, Integer> water, Item moving) {
    if (!Terrain.onMap(h)) return "that is not a hex of the map";
    final String k = Terrain.kind(h);
    final boolean drift = Terrain.drift(h), sea = "sea".equals(k) && !drift;
    final boolean coast = "coast".equals(k) || "fiord".equals(k);
    final boolean ok = "sea".equals(it.terrain) ? sea
                       : "sea+drift".equals(it.terrain) ? sea || drift && !"land".equals(k) && !"pack".equals(k)
                       : sea || drift && !"land".equals(k) && !"pack".equals(k) || coast;
    if (!ok) return "it must be " + terrainWords(it.terrain);
    final String zone = Terrain.zone(Moves.main(), h);
    if (!it.zones.isEmpty() && !it.zones.contains(zone)) return "that hex is in the " + zone + ", not " + zonesWords(it.zones);
    if (it.except.contains(zone)) return "it may not be set up in the " + zone;
    if (it.nearKey >= 0) {
      if (it.nearSea) {
        final Integer d = (water != null ? water : waterDistance(it.nearKey, it.nearN)).get(h);
        if (d == null) return "that is more than " + it.nearN + " sea hexes from " + baseName(it.nearKey);
      }
      else if (Terrain.distance(h, it.nearKey) > it.nearN) return "that is more than " + it.nearN + " hexes from " + baseName(it.nearKey);
    }
    final List<Integer> around = new ArrayList<>();
    around.add(h);
    for (int n : Terrain.neighbours(h)) if (n >= 0) around.add(n);
    for (int a : around) if (Terrain.base(a) != null) return "a free set-up unit may not be in or next to a base hex (" + Terrain.base(a)[2] + ")";
    final String enemy = Play.other(it.side);
    for (int a : around) {
      for (GamePiece p : Moves.unitsIn(a)) {
        if (moving != null && it.names.contains(p.getName())) continue;
        if (enemy.equals(Moves.side(p))) return "it may not be in or next to a hex with enemy units";
        if (it.sub() && it.side.equals(Moves.side(p))) return "a submarine sets up alone, not in or next to a hex with friendly units";
      }
    }
    return null;
  }

  /** The hexes within n hexes of a base counted through water (sea, drift ice, coastal), never across all-land hexsides. */
  static java.util.Map<Integer, Integer> waterDistance(int from, int n) {
    final java.util.Map<Integer, Integer> d = new HashMap<>();
    final Deque<Integer> q = new ArrayDeque<>();
    d.put(from, 0);
    q.add(from);
    while (!q.isEmpty()) {
      final int h = q.poll();
      if (d.get(h) >= n) continue;
      for (int m : Terrain.neighbours(h)) {
        if (m < 0 || d.containsKey(m) || !Terrain.onMap(m)) continue;
        final String k = Terrain.kind(m);
        if ("land".equals(k) || "pack".equals(k) || Terrain.wallBetween(h, m)) continue;
        d.put(m, d.get(h) + 1);
        q.add(m);
      }
    }
    return d;
  }

  static String baseName(int key) {
    final String[] b = Terrain.base(key);
    return b == null ? "its hex" : b[2];
  }

  static String terrainWords(String t) {
    return "sea".equals(t) ? "in a sea hex" : "sea+drift".equals(t) ? "in a sea or drift ice hex" : "in a sea, drift ice or coastal hex";
  }

  static String zonesWords(List<String> zones) {
    if (zones.size() == 1) return "the " + zones.get(0);
    return "the " + String.join(", ", zones.subList(0, zones.size() - 1)) + " or " + zones.get(zones.size() - 1);
  }

  // ------------------------------------------------------------------ the card

  /** The choices on the card: the side setting up picks a group or submarine; the strategy; going on to play. */
  static List<Play.Choice> choices() {
    final St s = st();
    final List<Play.Choice> out = new ArrayList<>();
    if (!s.turn.isEmpty()) {
      // the surface groups first, then the submarines (their counters' names)
      for (int pass = 0; pass < 2; pass++) {
        for (Item it : left(s, s.turn)) {
          if (it.sub() == (pass == 1)) out.add(new Play.Choice((it.id.equals(selected) ? "\u25B6 " : "") + it.label(), s.turn, "dpSel", it.id));
        }
      }
    }
    final String last = s.last();
    if (last != null && item(last) != null) {
      final Item it = item(last);
      out.add(new Play.Choice((last.equals(selected) ? "\u25B6 " : "") + "Move " + it.label() + " again", it.side, "dpSel", last));
    }
    if (s.strategy.isEmpty()) for (String g : STRATEGIES) out.add(new Play.Choice("Strategy: " + g, "Soviet", "dpStrat", g));
    if (s.turn.isEmpty()) out.add(new Play.Choice("Set-up done: on to Game Turn 1", "", "dpEnd", ""));
    return out;
  }

  /** The card's text: the overview of the set-up and what is left to set up, side by side. */
  static String where() {
    final St s = st();
    final StringBuilder b = new StringBuilder();
    b.append("Advanced Game set-up (28.3): Preparedness Level ").append(s.level).append(s.lg ? ", Logistics" : "")
     .append(", ").append(s.len).append(" game.\n");
    b.append("\u2713 Commando and Parachute markers set aside; rigid set-up units at their places (steps 1 to 3).\n");
    b.append(s.strategy.isEmpty() ? "\u2022 The Soviet player chooses his original strategy (27.0), at any time before play.\n"
                                  : "\u2713 Soviet original strategy: " + s.strategy + ".\n");
    final int allN = count(s, "NATO"), allS = count(s, "Soviet");
    final int leftN = left(s, "NATO").size(), leftS = left(s, "Soviet").size();
    b.append(s.turn.isEmpty() ? "\u2713 Free set-up complete" : "\u2022 Free set-up (step 4)").append(": NATO ")
     .append(allN - leftN).append(" of ").append(allN).append(", Soviet ").append(allS - leftS).append(" of ").append(allS)
     .append(" set up.\n");
    if (!s.turn.isEmpty()) {
      b.append(s.roll >= 0 ? "Die " + s.roll + " (" + (s.roll % 2 == 0 ? "even" : "odd") + "): " + s.turn
                             + " sets up one surface group or one submarine.\n"
                           : s.turn + " sets up the rest, in any order.\n");
      b.append(s.turn).append(" still to set up: ").append(summary(left(s, s.turn))).append(" (the buttons below).\n");
      final Item sel = selected == null ? null : item(selected);
      if (sel != null) {
        b.append("\u25B6 ").append(sel.sub() ? "Submarine " + sel.names.get(0) : sel.title + ": " + String.join(", ", sel.units(s.lg)))
         .append(". ").append(sel.where).append(". Click a lit hex.\n");
      }
      final String other = Play.other(s.turn);
      final List<Item> ol = left(s, other);
      if (!ol.isEmpty()) b.append(other).append(" still to set up: ").append(summary(ol)).append(".\n");
      b.append("A free set-up unit may not be in or next to a base or enemy units; a submarine sets up alone, not next to "
               + "friendly units; a surface group sets up in one hex.\n");
    }
    else {
      b.append("\u2022 Task Group/Force markers: place them on stacks of surface units as you wish (6.2).\n");
    }
    b.append("\u2022 Reinforcement markers (step 5): NATO in box ").append(box(s, "NATO")).append(", Soviet in box ")
     .append(box(s, "Soviet")).append(" of their Reinforcement Tracks (26.0).");
    return b.toString();
  }

  static String lower(String t) { return t.isEmpty() ? t : t.substring(0, 1).toLowerCase() + t.substring(1); }

  static int count(St s, String side) {
    int n = 0;
    for (Item it : items(s)) if (it.side.equals(side)) n++;
    return n;
  }

  static String summary(List<Item> items) {
    int subs = 0;
    final List<String> groups = new ArrayList<>();
    for (Item it : items) if (it.sub()) subs++; else groups.add(it.title);
    final List<String> parts = new ArrayList<>(groups);
    if (subs > 0) parts.add(subs + (subs == 1 ? " submarine" : " submarines"));
    return String.join(", ", parts);
  }

  static String box(St s, String side) {
    load();
    final String[] p = PARA.get(side + "|" + s.level);
    return p == null ? "0" : p[2];
  }

  /** The counters of the selected item, shown on the card. */
  static List<String[]> preview() {
    final List<String[]> out = new ArrayList<>();
    if (selected == null || !active()) return out;
    final Item it = item(selected);
    if (it == null) return out;
    for (String n : it.units(st().lg)) out.add(new String[] {n, it.side});
    return out;
  }

  // ------------------------------------------------------------------ acting

  /** An item for the log: "the submarine SN NPNWS", or "Surface Group 1 (its units)". */
  static String what(Item it, List<String> names) {
    return it.sub() ? "the submarine " + names.get(0) : it.title + " (" + String.join(", ", names) + ")";
  }

  /** Runs a set-up step (the card's buttons, a click on a lit hex, the tests). Returns false if refused. */
  static boolean act(String action, String arg) {
    Dice.begin();
    final St s = st();
    Moves.lastRefusal = "";
    Moves.attempt = "";
    final List<String> log = new ArrayList<>();
    Command cmd = new NullCommand();
    if (!active()) return false;
    final Item mine = action.equals("dpPlace") ? item(arg.split(":")[0]) : item(arg);
    final String side = "dpStrat".equals(action) ? "Soviet" : mine != null ? mine.side : "";
    if (!Play.may(side)) {
      Moves.attempt = "Set up for " + side;
      Moves.refuse("Only " + side + " sets up " + side + " units");
      return false;
    }
    switch (action) {
    case "dpSel": {
      final Item it = item(arg);
      if (it == null) return false;
      final boolean again = arg.equals(s.last());
      if (!again && (!it.side.equals(s.turn) || s.placed.containsKey(arg))) {
        Moves.attempt = "Pick " + it.label();
        Moves.refuse(s.turn.isEmpty() ? "The free set-up is complete" : "It is " + s.turn + "'s turn to set up (28.3)");
        return false;
      }
      selected = arg.equals(selected) ? null : arg;
      Play.changed();
      return true;
    }
    case "dpPlace": {
      final String[] a = arg.split(":");
      final Item it = item(a[0]);
      final int h = Integer.parseInt(a[1]);
      if (it == null) return false;
      final boolean again = a[0].equals(s.last());
      Moves.attempt = "Set up " + it.label() + " in " + Terrain.place(Moves.main(), h);
      if (!again && (!it.side.equals(s.turn) || s.placed.containsKey(it.id))) {
        Moves.refuse(s.turn.isEmpty() ? "The free set-up is complete" : "It is " + s.turn + "'s turn to set up (28.3)");
        return false;
      }
      final String why = why(it, h, null, again ? it : null);
      if (why != null) { Moves.refuse(Play.cap(why) + " (28.3)"); return false; }
      final Map main = Moves.main();
      final Point to = Terrain.centre(h);
      final List<String> names = it.units(s.lg);
      if (again) {
        final int was = s.placed.get(it.id);
        for (GamePiece p : Moves.unitsIn(was)) if (names.contains(p.getName())) cmd = cmd.append(main.placeOrMerge(p, to));
        s.placed.put(it.id, h);
        log.add(it.side + " moves " + what(it, names) + " to " + Terrain.place(main, h)
                + " instead (free set-up, 28.3).");
      }
      else {
        for (String n : names) {
          final GamePiece p = Tracks.clone(n, it.side);
          if (p != null) cmd = cmd.append(main.placeOrMerge(p, to));
        }
        s.placed.put(it.id, h);
        log.add(it.side + " sets up " + what(it, names) + " in " + Terrain.place(main, h)
                + " (free set-up, 28.3).");
        next(s, log);
      }
      selected = null;
      break;
    }
    case "dpStrat": {
      if (!s.strategy.isEmpty() || !Arrays.asList(STRATEGIES).contains(arg)) return false;
      s.strategy = arg;
      final Point box = Tracks.box("Soviet Strategy Track: " + arg);
      cmd = cmd.append(Tracks.put("OSS", null, box)).append(Tracks.put("CSS", null, box));
      log.add("The Soviet player chooses the " + arg + " strategy: the Original and Current Strategy markers go in its box "
              + "on the Soviet Strategy Track (27.0).");
      break;
    }
    case "dpEnd": {
      if (!s.turn.isEmpty()) return false;
      if (s.strategy.isEmpty()) {
        Moves.attempt = "Go on to Game Turn 1";
        Moves.refuse("The Soviet player first chooses his original strategy (27.0)");
        return false;
      }
      s.done = true;
      log.add("Set-up done. Reinforcement markers: NATO in box " + box(s, "NATO") + ", Soviet in box " + box(s, "Soviet")
              + " of their Reinforcement Tracks (28.3, 26.0). In Game Turn 1 NATO may not attack until the Soviet player "
              + "has attacked, except Air-to-Air Combat in the Strategic Air Phase (28.4).");
      break;
    }
    default:
      return false;
    }
    cmd = cmd.append(Play.set("Deploy", s.toString()));
    cmd = Dice.take(log).append(cmd);   // the rolls first (Fair Play)
    final Command chat = lines(log);
    chat.execute();
    GameModule.getGameModule().sendAndLog(cmd.append(chat).append(Steps.barrier()));   // the set-up: not undone
    lastLog = String.join("\n", log);
    Moves.lastRefusal = "";
    Play.changed();
    return true;
  }
}
