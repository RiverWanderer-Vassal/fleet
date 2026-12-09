package fleet;

import VASSAL.build.GameModule;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.counters.GamePiece;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Logistics (optional, 20.0): the Logistics Rosters kept by the module. Each roster unit's boxes (src/logistics.json,
 * read from Mark's roster spreadsheet; logistics.txt in the module) are checked off as the rules say: an SSM, Torpedo or
 * ASW attack (20.2, 20.3), Area Anti-Air in defence (20.2), a carrier's air units bombing or firing air SSMs (20.4), and
 * the Fuel Phase (20.5). A unit with no boxes left of a kind cannot use that value; out of fuel, it moves one hex and
 * defends at one less (20.5). The Replenishment Phase (20.6) erases boxes in port and at sea, by the card; the units
 * that replenish lie upside down and are not activated in the Action Phase that follows. Out of Ammo / Out of Fuel
 * markers (20.7) are drawn on the units.
 *
 * <p>State, in global properties: {@code Logistics} "on" when the option is used; {@code Logi} the boxes checked off,
 * by unit name; {@code Repl} this Replenishment Phase; {@code OOS} and {@code Upside} what the counters show.
 */
final class Logi {
  private Logi() { }

  // ------------------------------------------------------------------ the rosters

  /** One unit's roster (20.1). */
  static final class Unit {
    String name, nat, kind, type;
    final java.util.Map<String, Integer> boxes = new HashMap<>();   // fuel (-1 unlimited), ssm, ssm2, asw, aaa, torp, bomb, ap, fp, air0, air1
    boolean ssmPort, ssm2Port;
    int ssm2Range, ssm2Attack;
    final List<String> airName = new ArrayList<>();
    final List<int[]> airValues = new ArrayList<>();   // range, attack

    int total(String k) { return boxes.getOrDefault(k, 0); }
    boolean carrier() { return "carrier".equals(kind); }
    boolean submarine() { return "submarine".equals(kind); }
    boolean replenishment() { return "replenishment".equals(kind); }
  }

  static final java.util.Map<String, Unit> DATA = new HashMap<>();
  static final String[] AMMO = {"ssm", "ssm2", "asw", "aaa", "torp", "bomb", "air0", "air1", "ap"};
  /** The words for each kind of box. */
  static final java.util.Map<String, String> WORD = new HashMap<>();
  static {
    WORD.put("fuel", "Fuel"); WORD.put("ssm", "SSM"); WORD.put("ssm2", "second SSM"); WORD.put("asw", "ASW");
    WORD.put("aaa", "AAA"); WORD.put("torp", "TORP"); WORD.put("bomb", "BOMB"); WORD.put("ap", "AP"); WORD.put("fp", "FP");
  }
  /** US and UK air units with the Special SSM Indication on their counters (2.3, 20.4: the red N box). */
  static final Set<String> SPECIAL = new LinkedHashSet<>(Arrays.asList("ATK A-6", "INT F-18", "RCN S3", "UK INT HAR"));

  static synchronized void load() {
    if (!DATA.isEmpty()) return;
    final GameModule gm = GameModule.getGameModule();
    if (gm == null) return;
    try (InputStream in = gm.getDataArchive().getInputStream("logistics.txt");
         BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      String line;
      while ((line = r.readLine()) != null) {
        final String[] f = line.split("\t", -1);
        if (f.length < 6 || !"L".equals(f[0])) continue;
        final Unit u = new Unit();
        u.name = f[1]; u.nat = f[2]; u.kind = f[3]; u.type = f[4];
        for (String kv : f[5].split(";")) {
          if (!kv.contains("=")) continue;
          final String k = kv.substring(0, kv.indexOf('=')), v = kv.substring(kv.indexOf('=') + 1);
          switch (k) {
          case "ssmPort": u.ssmPort = "1".equals(v); break;
          case "ssm2": {
            final String[] s = v.split("/");
            u.boxes.put("ssm2", Integer.parseInt(s[0]));
            u.ssm2Range = Integer.parseInt(s[1]); u.ssm2Attack = Integer.parseInt(s[2]); u.ssm2Port = "1".equals(s[3]);
            break;
          }
          case "air": {
            int i = 0;
            for (String a : v.split(",")) {
              final String[] s = a.split("/");
              u.airName.add(s[0]);
              u.boxes.put("air" + i, Integer.parseInt(s[1]));
              u.airValues.add(new int[] {Integer.parseInt(s[2]), Integer.parseInt(s[3])});
              i++;
            }
            break;
          }
          default: u.boxes.put(k, Integer.parseInt(v));
          }
        }
        DATA.put(u.name, u);
      }
    }
    catch (Exception e) {
      DATA.clear();
    }
  }

  static Unit unit(GamePiece p) { load(); return p == null ? null : DATA.get(Moves.name(p)); }

  /** The Logistics option is used in this game. */
  static boolean on() { return "on".equals(Play.prop("Logistics")); }

  /** Turns the option on or off for a new game (the new-game step, the tests). */
  static void enable(boolean yes) {
    Command c = Play.set("Logistics", yes ? "on" : "").append(Play.set("Logi", "")).append(Play.set("Repl", ""))
                    .append(Play.set("OOS", "")).append(Play.set("Upside", ""));
    if (yes) {
      final Command line = Play.chat("* Optional rule: Logistics (20.0). The module keeps the Logistics Rosters: boxes are checked"
        + " off as units fight and in the Fuel Phase, and erased in the Replenishment Phase. The rule book meant it for the"
        + " Advanced Game.");
      c = c.append(line);
    }
    c.execute();
    GameModule.getGameModule().sendAndLog(c.append(Steps.barrier()));   // not undone
  }

  // ------------------------------------------------------------------ boxes checked off

  /** Logi: name:k=n,k=n;name:... (the boxes checked off). */
  static java.util.Map<String, java.util.Map<String, Integer>> spent() {
    final java.util.Map<String, java.util.Map<String, Integer>> out = new LinkedHashMap<>();
    for (String e : Play.prop("Logi").split(";")) {
      final int i = e.indexOf(':');
      if (i < 0) continue;
      final java.util.Map<String, Integer> m = new LinkedHashMap<>();
      for (String kv : e.substring(i + 1).split(",")) {
        final int j = kv.indexOf('=');
        if (j > 0) m.put(kv.substring(0, j), Integer.parseInt(kv.substring(j + 1)));
      }
      out.put(e.substring(0, i), m);
    }
    return out;
  }

  static Command save(java.util.Map<String, java.util.Map<String, Integer>> st) {
    final List<String> parts = new ArrayList<>();
    for (java.util.Map.Entry<String, java.util.Map<String, Integer>> e : st.entrySet()) {
      final List<String> kv = new ArrayList<>();
      for (java.util.Map.Entry<String, Integer> b : e.getValue().entrySet()) if (b.getValue() > 0) kv.add(b.getKey() + "=" + b.getValue());
      if (!kv.isEmpty()) parts.add(e.getKey() + ":" + String.join(",", kv));
    }
    final Command c = Play.set("Logi", String.join(";", parts));
    c.execute();
    final Command o = Play.set("OOS", oos(st));
    o.execute();
    return c.append(o);
  }

  /** The units out of ammunition (1), fuel (2) or both (3), for the markers (20.7). */
  static String oos(java.util.Map<String, java.util.Map<String, Integer>> st) {
    final StringBuilder b = new StringBuilder("|");
    for (java.util.Map.Entry<String, java.util.Map<String, Integer>> e : st.entrySet()) {
      final Unit u = DATA.get(e.getKey());
      if (u == null) continue;
      boolean ammo = false, fuel = false;
      for (String k : AMMO) if (u.total(k) > 0 && e.getValue().getOrDefault(k, 0) >= u.total(k)) ammo = true;
      if (u.total("fuel") > 0 && e.getValue().getOrDefault("fuel", 0) >= u.total("fuel")) fuel = true;
      if (u.total("fp") > 0 && e.getValue().getOrDefault("fp", 0) >= u.total("fp")) fuel = true;
      if (ammo || fuel) b.append(e.getKey()).append('=').append(ammo && fuel ? 3 : fuel ? 2 : 1).append('|');
    }
    return b.length() == 1 ? "" : b.toString();
  }

  /** Boxes of this kind the unit has left; a large number if the rosters do not count them (option off, air units, unlimited fuel). */
  static int left(GamePiece p, String k) {
    if (!on()) return 999;
    final Unit u = unit(p);
    if (u == null) return 999;
    final int t = u.total(k);
    if (t < 0) return 999;
    final java.util.Map<String, Integer> m = spent().get(u.name);
    return Math.max(0, t - (m == null ? 0 : m.getOrDefault(k, 0)));
  }

  static boolean tracked(GamePiece p) { return on() && unit(p) != null; }

  /** Checks off n boxes of this kind (n is cut to what is left); one log line. */
  static Command use(GamePiece p, String k, int n, String rule, List<String> log) {
    final Unit u = unit(p);
    if (!on() || u == null || u.total(k) <= 0 || n <= 0) return new NullCommand();
    final java.util.Map<String, java.util.Map<String, Integer>> st = spent();
    final java.util.Map<String, Integer> m = st.computeIfAbsent(u.name, x -> new LinkedHashMap<>());
    final int had = m.getOrDefault(k, 0), now = Math.min(u.total(k), had + n);
    m.put(k, now);
    final int lft = u.total(k) - now;
    log.add("Logistics Roster: " + Moves.name(p) + " checks off " + (now - had) + " " + word(u, k) + " box" + (now - had == 1 ? "" : "es")
            + ", " + lft + " of " + u.total(k) + " left (" + rule + ")" + (lft == 0 ? ": it is out of " + (("fuel".equals(k) || "fp".equals(k)) ? "fuel" : "that ammunition") + " (20.7)." : "."));
    return save(st);
  }

  static String word(Unit u, String k) {
    if (k.startsWith("air") && k.length() == 4) {
      final int i = k.charAt(3) - '0';
      return "AIR SSM (" + (i < u.airName.size() ? u.airName.get(i) : "?") + ")";
    }
    return WORD.getOrDefault(k, k);
  }

  /** Erases these kinds of box (all of them, or one box if one is true); returns the kinds that had checks. */
  static List<String> erase(java.util.Map<String, java.util.Map<String, Integer>> st, Unit u, List<String> kinds, boolean one) {
    final List<String> out = new ArrayList<>();
    final java.util.Map<String, Integer> m = st.get(u.name);
    if (m == null) return out;
    for (String k : kinds) {
      final int had = m.getOrDefault(k, 0);
      if (had <= 0) continue;
      m.put(k, one ? had - 1 : 0);
      out.add(word(u, k));
    }
    return out;
  }

  // ------------------------------------------------------------------ effects on play

  static boolean outOfFuel(GamePiece p) {
    final Unit u = unit(p);
    return on() && u != null && u.total("fuel") > 0 && left(p, "fuel") == 0;
  }

  /** The Movement Allowance with the rosters: one when out of fuel (20.5). */
  static int allowance(GamePiece p, int printed) { return outOfFuel(p) ? Math.min(1, printed) : printed; }

  /** The Defense value with the rosters: one less out of fuel (20.5), one less replenishing (20.6); never below one. */
  static int defense(GamePiece p, int printed, List<String> why) {
    if (!on() || printed <= 1) return printed;
    int d = printed;
    if (outOfFuel(p)) { d--; if (why != null) why.add("out of fuel, -1 (20.5)"); }
    if (replenishing(p)) { d--; if (why != null) why.add("replenishing, -1 (20.6)"); }
    return Math.max(1, d);
  }

  /** The carrier an air unit flies from (its activation's origin, or the display it is on), or null. */
  static GamePiece carrierOf(GamePiece air) {
    final String o = Flight.State.get().origin.get(air.getId());
    if (o != null) return Flight.carrierBased(o) ? Flight.carrier(o.substring(1)) : null;
    final int h = Detect.hex(air);
    if (Terrain.onMap(h)) return null;
    final String z = Terrain.zone(Moves.main(), h);
    return z != null && z.endsWith("Carrier Display") ? Flight.carrier(z) : null;
  }

  // ------------------------------------------------------------------ attacks (20.2 to 20.4)

  /**
   * The SSM types a unit may fire at this distance (-1: any distance): {type, range, attack}. Type 1 is the value on
   * the counter, 2 the roster's second SSM (20.2), 10 and 11 a carrier's air SSMs (20.4).
   */
  static List<int[]> ssmTypes(GamePiece u, int d) {
    final List<int[]> out = new ArrayList<>();
    final int printed = Attack.pos(Attack.ssm(u)), range = Attack.pos(Attack.range(u));
    if (Attack.air(u)) {
      final GamePiece cv = carrierOf(u);
      final Unit cu = unit(cv);
      if (cv == null || cu == null) { if (printed > 0 && (d < 0 || d <= range)) out.add(new int[] {1, range, printed}); return out; }
      if (printed > 0 && cu.airName.isEmpty() && (d < 0 || d <= range)) out.add(new int[] {1, range, printed});
      if (on() && SPECIAL.contains(Moves.name(u))) {
        for (int i = 0; i < cu.airValues.size(); i++) {
          final int[] v = cu.airValues.get(i);
          if (left(cv, "air" + i) > 0 && (d < 0 || d <= v[0])) out.add(new int[] {10 + i, v[0], v[1]});
        }
      }
      return out;
    }
    if (printed > 0 && left(u, "ssm") > 0 && (d < 0 || d <= range)) out.add(new int[] {1, range, printed});
    final Unit x = unit(u);
    if (on() && x != null && x.total("ssm2") > 0 && left(u, "ssm2") > 0 && (d < 0 || d <= x.ssm2Range)) {
      out.add(new int[] {2, x.ssm2Range, x.ssm2Attack});
    }
    return out;
  }

  /** The value a unit attacks with, with the rosters (its best SSM type at any range for SSM). */
  static int value(String kind, GamePiece u, int printed) {
    if (!on()) return printed;
    switch (kind) {
    case Attack.SSM: {
      int best = 0;
      for (int[] t : ssmTypes(u, -1)) best = Math.max(best, t[2]);
      return best;
    }
    case Attack.TORPEDO: return left(u, "torp") > 0 ? printed : 0;
    case Attack.BOMBING: {
      final GamePiece cv = Attack.air(u) ? carrierOf(u) : null;
      return cv != null && left(cv, "bomb") <= 0 ? 0 : printed;
    }
    default:   // ASW: a surface unit's ASW boxes, a submarine's TORP boxes (20.2, 20.3); air units never expend
      if (Attack.air(u)) return printed;
      return left(u, Attack.sub(u) ? "torp" : "asw") > 0 ? printed : 0;
    }
  }

  /** May this unit use its ASW value in defence against a Torpedo attack (20.2, 20.3: not with no boxes left)? */
  static boolean aswDefends(GamePiece u) { return left(u, Attack.sub(u) ? "torp" : "asw") > 0; }

  /** May this unit use its Area Anti-Air value (20.2)? */
  static boolean areaAA(GamePiece u) { return left(u, "aaa") > 0; }

  /** The default way a unit fires (the mode: type code, then n normal, i intensive, m maximum). */
  static String defaultMode(String kind, GamePiece u, int d) {
    if (!Attack.SSM.equals(kind)) return "0n";
    final List<int[]> ts = ssmTypes(u, d);
    return (ts.isEmpty() ? 1 : ts.get(0)[0]) + "n";
  }

  static int type(String mode) { try { return Integer.parseInt(mode.substring(0, mode.length() - 1)); } catch (RuntimeException e) { return 1; } }
  static char how(String mode) { return mode.isEmpty() ? 'n' : mode.charAt(mode.length() - 1); }

  /** The unit's attack value in this mode (intensive x1.5, rounded down; maximum x2; 20.2, 20.3). */
  static int modeValue(String kind, GamePiece u, String mode, int d) {
    int v = Attack.value(kind, u);
    if (on() && Attack.SSM.equals(kind)) {
      v = 0;
      for (int[] t : ssmTypes(u, d)) if (t[0] == type(mode)) v = t[2];
      if (Flight.INT.equals(Flight.role(u))) v = 0;
    }
    switch (how(mode)) {
    case 'i': return v * 3 / 2;
    case 'm': return v * 2;
    default: return v;
    }
  }

  /** The box kind an attack in this mode checks off, and how many (20.2 to 20.4); null if none. */
  static Object[] cost(String kind, GamePiece u, String mode) {
    final int n = how(mode) == 'i' ? 2 : how(mode) == 'm' ? 3 : 1;
    switch (kind) {
    case Attack.SSM:
      if (Attack.air(u)) {
        final int t = type(mode);
        return t >= 10 ? new Object[] {carrierOf(u), "air" + (t - 10), 1} : null;
      }
      return new Object[] {u, type(mode) == 2 ? "ssm2" : "ssm", n};
    case Attack.TORPEDO: return new Object[] {u, "torp", n};
    case Attack.BOMBING: { final GamePiece cv = carrierOf(u); return cv == null ? null : new Object[] {cv, "bomb", 1}; }
    default:
      if (Attack.air(u)) return null;
      return new Object[] {u, Attack.sub(u) ? "torp" : "asw", 1};
    }
  }

  /** The choices for the attack waiting for Fire: each unit's SSM type and intensive or maximum attacks (20.2, 20.3). */
  static List<Play.Choice> modeChoices(String kind, List<GamePiece> fire, List<String> modes, int d, String side) {
    final List<Play.Choice> out = new ArrayList<>();
    if (!on()) return out;
    for (int i = 0; i < fire.size() && i < modes.size(); i++) {
      final GamePiece u = fire.get(i);
      final String m = modes.get(i);
      if (Attack.SSM.equals(kind)) {
        final List<int[]> ts = ssmTypes(u, d);
        if (ts.size() > 1) {
          for (int[] t : ts) {
            if (t[0] == type(m)) continue;
            out.add(new Play.Choice(Moves.name(u) + ": fire " + typeName(u, t[0]) + " (range " + t[1] + ", attack " + t[2] + ")",
                                    side, "atkMode", i + ":" + t[0] + "n"));
          }
        }
      }
      if (Attack.air(u) || !(Attack.SSM.equals(kind) || Attack.TORPEDO.equals(kind))) continue;
      final String box = Attack.TORPEDO.equals(kind) ? "torp" : type(m) == 2 ? "ssm2" : "ssm";
      final int lft = left(u, box);
      final String t = String.valueOf(type(m));
      if (how(m) != 'n') out.add(new Play.Choice(Moves.name(u) + ": normal attack (1 box)", side, "atkMode", i + ":" + t + "n"));
      if (how(m) != 'i' && lft >= 2) out.add(new Play.Choice(Moves.name(u) + ": intensive attack (x1½, 2 boxes)", side, "atkMode", i + ":" + t + "i"));
      if (how(m) != 'm' && lft >= 3) out.add(new Play.Choice(Moves.name(u) + ": maximum attack (x2, 3 boxes)", side, "atkMode", i + ":" + t + "m"));
    }
    return out;
  }

  static String typeName(GamePiece u, int t) {
    if (t >= 10) {
      final Unit cu = unit(carrierOf(u));
      return cu == null || t - 10 >= cu.airName.size() ? "air SSM" : cu.airName.get(t - 10);
    }
    return t == 2 ? "its second SSM" : "its counter's SSM";
  }

  static String modeWord(GamePiece u, String mode, String kind) {
    final List<String> w = new ArrayList<>();
    if (Attack.SSM.equals(kind) && (type(mode) != 1 || ssmTypes(u, -1).size() > 1)) w.add(typeName(u, type(mode)));
    if (how(mode) == 'i') w.add("intensive");
    if (how(mode) == 'm') w.add("maximum");
    return w.isEmpty() ? "" : " (" + String.join(", ", w) + ")";
  }

  /** The boxes an attack checks off, when it is fired (20.2 to 20.4). */
  static Command expend(String kind, List<GamePiece> fire, List<String> modes, List<String> log) {
    Command c = new NullCommand();
    if (!on()) return c;
    final String rule = Attack.SSM.equals(kind) ? (fire.isEmpty() || !Attack.air(fire.get(0)) ? "20.2" : "20.4")
                        : Attack.TORPEDO.equals(kind) ? "20.3" : Attack.BOMBING.equals(kind) ? "20.4" : Attack.sub(fire.isEmpty() ? null : fire.get(0)) ? "20.3" : "20.2";
    for (int i = 0; i < fire.size(); i++) {
      final Object[] k = cost(kind, fire.get(i), i < modes.size() ? modes.get(i) : "0n");
      if (k == null || k[0] == null) continue;
      c = c.append(use((GamePiece) k[0], (String) k[1], (Integer) k[2], rule, log));
    }
    return c;
  }

  /** Why these air units of one carrier may not all bomb: fewer BOMB boxes than units (20.4), or null. */
  static String bombs(List<GamePiece> fire) {
    if (!on()) return null;
    final java.util.Map<GamePiece, Integer> n = new LinkedHashMap<>();
    for (GamePiece u : fire) { final GamePiece cv = carrierOf(u); if (cv != null && unit(cv) != null) n.merge(cv, 1, Integer::sum); }
    for (java.util.Map.Entry<GamePiece, Integer> e : n.entrySet()) {
      final int lft = left(e.getKey(), "bomb");
      if (e.getValue() > lft) {
        return Moves.name(e.getKey()) + " has " + lft + " BOMB box" + (lft == 1 ? "" : "es") + " left: at most " + lft
               + " of its air units bomb (20.4)";
      }
    }
    return null;
  }

  /** Why these units cannot be activated now (replenishing, 20.6), or null. */
  static String whyNot(List<GamePiece> units) {
    if (!on()) return null;
    for (GamePiece p : units) {
      if (replenishing(p)) return Moves.name(p) + " replenished in the Replenishment Phase: it is not activated in this Action Phase (20.6)";
      if (Moves.taskForce(p)) for (GamePiece s : Moves.inGroup(p)) {
        if (replenishing(s)) return Moves.name(s) + " in " + Moves.name(p) + " replenished: it is not activated in this Action Phase (20.6)";
      }
      if (Attack.air(p)) {
        final GamePiece cv = carrierOf(p);
        if (cv != null && replenishing(cv)) {
          return Moves.name(p) + "'s carrier " + Moves.name(cv) + " is replenishing: its air units are not activated in this Action"
                 + " Phase, though they may fly CAP and strategic missions (20.6)";
        }
      }
    }
    return null;
  }

  // ------------------------------------------------------------------ the Fuel Phase (20.5)

  /** The surface units in play on the main map: in a sea hex, or in a Group's box. */
  static List<GamePiece> inPlay() {
    Terrain.load();
    final Set<Integer> boxes = new java.util.HashSet<>();
    for (List<Integer> b : Terrain.TF_BOXES.values()) boxes.addAll(b);
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : Moves.leaves(Moves.main())) {
      if (Moves.what(p) == null || Attack.air(p) || Moves.taskForce(p)) continue;
      final int h = Detect.hex(p);
      if (Terrain.onMap(h) || boxes.contains(h)) out.add(p);
    }
    return out;
  }

  static Command fuelPhase(List<String> log) {
    Command c = new NullCommand();
    if (!on()) return c;
    final List<String> names = new ArrayList<>();
    final java.util.Map<String, java.util.Map<String, Integer>> st = spent();
    final List<String> out = new ArrayList<>();
    for (GamePiece p : inPlay()) {
      final Unit u = unit(p);
      if (u == null || u.total("fuel") <= 0 || Attack.sub(p)) continue;
      final java.util.Map<String, Integer> m = st.computeIfAbsent(u.name, x -> new LinkedHashMap<>());
      final int had = m.getOrDefault("fuel", 0);
      if (had >= u.total("fuel")) continue;
      m.put("fuel", had + 1);
      names.add(Moves.name(p) + " " + (u.total("fuel") - had - 1) + "/" + u.total("fuel"));
      if (had + 1 >= u.total("fuel")) out.add(Moves.name(p));
    }
    if (names.isEmpty()) { log.add("No surface unit in play has Fuel boxes to check off (20.5)."); return c; }
    log.add("Fuel Phase: one Fuel box checked off for each surface unit with Fuel boxes, moved or not (20.5); left: "
            + String.join(", ", names) + ".");
    if (!out.isEmpty()) {
      log.add(String.join(", ", out) + (out.size() == 1 ? " is" : " are") + " out of fuel: Movement Allowance 1, Defense value one"
              + " less (20.5); an Out of Fuel marker (20.7).");
    }
    return save(st);
  }

  // ------------------------------------------------------------------ the Replenishment Phase (20.6)

  /** Repl: turn | units replenishing | replenishment unit=points used;... | port hex=units/special;... */
  static final class Repl {
    int turn;
    final Set<String> units = new LinkedHashSet<>();
    final java.util.Map<String, Integer> used = new LinkedHashMap<>();
    final java.util.Map<Integer, int[]> ports = new LinkedHashMap<>();
    final Set<String> inPort = new LinkedHashSet<>();

    static Repl get() {
      final Repl r = new Repl();
      final String[] f = Play.prop("Repl").split("\\|", -1);
      if (f.length < 5) return r;
      try {
        r.turn = Integer.parseInt(f[0]);
        for (String s : f[1].split(",")) if (!s.isEmpty()) r.units.add(s);
        for (String s : f[2].split(";")) if (s.contains("=")) r.used.put(s.substring(0, s.indexOf('=')), Integer.parseInt(s.substring(s.indexOf('=') + 1)));
        for (String s : f[3].split(";")) {
          if (!s.contains("=")) continue;
          final String[] v = s.substring(s.indexOf('=') + 1).split("/");
          r.ports.put(Integer.parseInt(s.substring(0, s.indexOf('='))), new int[] {Integer.parseInt(v[0]), Integer.parseInt(v[1])});
        }
        for (String s : f[4].split(",")) if (!s.isEmpty()) r.inPort.add(s);
      }
      catch (RuntimeException e) { return new Repl(); }
      return r;
    }

    Command save() {
      final List<String> u = new ArrayList<>(), p = new ArrayList<>();
      for (java.util.Map.Entry<String, Integer> e : used.entrySet()) u.add(e.getKey() + "=" + e.getValue());
      for (java.util.Map.Entry<Integer, int[]> e : ports.entrySet()) p.add(e.getKey() + "=" + e.getValue()[0] + "/" + e.getValue()[1]);
      final Command c = Play.set("Repl", turn + "|" + String.join(",", units) + "|" + String.join(";", u) + "|" + String.join(";", p)
                                         + "|" + String.join(",", inPort));
      c.execute();
      final StringBuilder b = new StringBuilder("|");
      for (String n : units) b.append(n).append('|');
      final Command d = Play.set("Upside", units.isEmpty() ? "" : b.toString());
      d.execute();
      return c.append(d);
    }
  }

  static boolean replenishing(GamePiece p) { return on() && Play.prop("Upside").contains("|" + Moves.name(p) + "|"); }

  /** The start of a Replenishment Phase: no unit has replenished yet. */
  static Command startPhase(List<String> log) {
    final Repl r = new Repl();
    r.turn = Play.state().turn;
    log.add("Select a unit to replenish it: in a friendly port, or from a friendly replenishment unit in its hex (20.6). A unit"
            + " that replenishes is not activated in the coming Action Phase.");
    return r.save();
  }

  /** The end of the Action Phase: replenishing units are turned back (20.6). */
  static Command endAction(List<String> log) {
    if (!on() || Play.prop("Upside").isEmpty()) return new NullCommand();
    final Repl r = Repl.get();
    log.add("End of the Action Phase: the units that replenished are turned back to their normal alignment (20.6).");
    r.units.clear();
    return r.save();
  }

  static boolean inPhase() {
    final Play.State s = Play.state();
    return on() && s.phase >= 0 && "I".equals(Play.PHASES.get(s.phase).id);
  }

  /**
   * Port/airfield combinations: ports for replenishment (5.5). The rule book's scenarios put ships at Murmansk and
   * Polyarnyy, and the Soviet Deployment Chart (28.3) sets up ships, replenishment units among them, at Pechenga.
   */
  static final Set<Integer> PORT_AIRFIELDS = new LinkedHashSet<>(Arrays.asList(Terrain.key(38, 6), Terrain.key(37, 5),
                                                                                Terrain.key(36, 6)));

  /** A friendly port in this hex, with no Damage marker (20.6), or null. */
  static String port(int hex, String side) {
    final String[] b = Terrain.base(hex);
    if (b == null || !side.equals(b[1])) return null;
    if (!"port".equals(b[0]) && !PORT_AIRFIELDS.contains(hex)) return null;
    return b[2];
  }

  static boolean damaged(int hex) {
    for (GamePiece q : Moves.leaves(Moves.main())) if ("Damage".equals(Moves.name(q)) && Detect.hex(q) == hex) return true;
    return false;
  }

  static boolean norwegianPort(int hex) { return Terrain.data().norway.contains(hex); }

  static boolean special(Unit u) { return u.replenishment() || u.carrier(); }

  /** The kinds of box in-port replenishment erases for this unit (20.6). */
  static List<String> inPortKinds(Unit u, int hex) {
    final boolean norway = norwegianPort(hex);
    if ("NATO".equals(side(u)) && !"NO".equals(u.nat) && norway) return Collections.singletonList("fuel");
    if (u.replenishment()) return Arrays.asList("ap", "fp");
    if (u.submarine()) return Arrays.asList("torp", "ssm", "ssm2");
    if (u.carrier()) return Arrays.asList("ssm", "asw", "aaa", "bomb", "air0", "air1", "fuel");
    return Arrays.asList("ssm", "ssm2", "asw", "aaa", "fuel");
  }

  static String side(Unit u) { return "SO".equals(u.nat) ? "Soviet" : "NATO"; }

  static boolean hasChecks(Unit u, List<String> kinds) {
    final java.util.Map<String, Integer> m = spent().get(u.name);
    if (m == null) return false;
    for (String k : kinds) if (m.getOrDefault(k, 0) > 0) return true;
    return false;
  }

  /** May this replenishment unit's AP replenish that unit (NATO nationality rule, 20.6)? */
  static boolean sameNation(Unit r, Unit t) {
    if (r.nat.equals(t.nat)) return true;
    if (("CA".equals(t.nat) || "NE".equals(t.nat)) && "UK".equals(r.nat)) return true;
    return "WG".equals(t.nat) && "US".equals(r.nat);
  }

  static List<Play.Choice> choices() {
    final List<Play.Choice> out = new ArrayList<>();
    if (!inPhase()) return out;
    final List<GamePiece> sel = Attack.selection();
    if (sel.size() != 1) return out;
    final GamePiece t = sel.get(0);
    final Unit tu = unit(t);
    if (tu == null) return out;
    final String side = Moves.side(t);
    final Repl r = Repl.get();
    final int hex = Attack.loc(t);
    if (!Terrain.onMap(hex)) return out;
    // in port
    final String port = port(hex, side);
    if (port != null && !r.inPort.contains(tu.name) && whyNotPort(t, tu, hex, r) == null && hasChecks(tu, inPortKinds(tu, hex))) {
      out.add(new Play.Choice("Replenish " + Moves.name(t) + " in port at " + port, side, "lgPort", t.getId()));
    }
    // at sea, from each friendly replenishment unit in the hex
    for (GamePiece q : Attack.ships(hex, side)) {
      final Unit ru = unit(q);
      if (q == t || ru == null || !ru.replenishment() || r.used.getOrDefault(ru.name, 0) >= 4) continue;
      for (String what : seaOptions(q, ru, t, tu)) {
        out.add(new Play.Choice(Moves.name(q) + " " + seaLabel(what, t, tu), side, "lgSea", q.getId() + ":" + t.getId() + ":" + what));
      }
    }
    return out;
  }

  /** Why this unit cannot replenish in port now, or null. */
  static String whyNotPort(GamePiece t, Unit tu, int hex, Repl r) {
    if (damaged(hex)) return "a damaged or destroyed port cannot be used for in-port replenishment (20.6)";
    if ("NO".equals(tu.nat) && !norwegianPort(hex)) return "Norwegian units replenish only in Norwegian ports (20.6)";
    final int[] n = r.ports.getOrDefault(hex, new int[2]);
    if (n[0] >= 4) return "no more than four units replenish in a port in a Replenishment Phase (20.6)";
    if (special(tu) && n[1] >= 1) return "only one replenishment unit or aircraft carrier replenishes in a port in a Replenishment Phase (20.6)";
    return null;
  }

  /** What a replenishment unit may do at sea for this unit now (20.6): ammo, bomb, ap (Ammunition Points); fuel, fp (Fuel Points). */
  static List<String> seaOptions(GamePiece q, Unit ru, GamePiece t, Unit tu) {
    final List<String> out = new ArrayList<>();
    final boolean st = "ST".equals(ru.type);
    final boolean nato = "NATO".equals(side(ru));
    if (left(q, "ap") > 0 && (!nato || sameNation(ru, tu))) {
      if (tu.submarine()) { if (st && hasChecks(tu, Arrays.asList("ssm", "ssm2", "torp"))) out.add("ammo"); }
      else if (!st && tu.carrier()) {
        if (hasChecks(tu, Arrays.asList("ssm", "asw", "aaa", "air0", "air1"))) out.add("ammo");
        if (hasChecks(tu, Collections.singletonList("bomb"))) out.add("bomb");
      }
      else if (!st && tu.replenishment()) { if (!"ST".equals(tu.type) && hasChecks(tu, Collections.singletonList("ap"))) out.add("ap"); }
      else if (!st && seaAmmo(tu).size() > 0 && hasChecks(tu, seaAmmo(tu))) out.add("ammo");
    }
    if (!st && left(q, "fp") > 0 && !tu.submarine()) {
      if (tu.replenishment()) { if (!"ST".equals(tu.type) && hasChecks(tu, Collections.singletonList("fp"))) out.add("fp"); }
      else if (hasChecks(tu, Collections.singletonList("fuel"))) out.add("fuel");
    }
    return out;
  }

  /** A non-carrier surface unit's ammunition replenished at sea: not SSMs marked with a star (20.2, 20.6). */
  static List<String> seaAmmo(Unit tu) {
    final List<String> k = new ArrayList<>();
    if (!tu.ssmPort) k.add("ssm");
    if (!tu.ssm2Port) k.add("ssm2");
    k.add("asw");
    k.add("aaa");
    return k;
  }

  static String seaLabel(String what, GamePiece t, Unit tu) {
    switch (what) {
    case "ammo": return "rearms " + Moves.name(t) + " (1 AP: " + (tu.submarine() ? "SSM and TORP" : tu.carrier() ? "SSM, ASW, AAA and AIR SSM" : "SSM, ASW and AAA") + ")";
    case "bomb": return "gives " + Moves.name(t) + " one BOMB box (1 AP)";
    case "ap": return "gives " + Moves.name(t) + " one AP box (1 AP)";
    case "fp": return "gives " + Moves.name(t) + " one FP box (1 FP)";
    default: return "refuels " + Moves.name(t) + " (1 FP)";
    }
  }

  static Command run(String action, String arg, List<String> log) {
    final Repl r = Repl.get();
    final java.util.Map<String, java.util.Map<String, Integer>> st = spent();
    if ("lgPort".equals(action)) {
      final GamePiece t = Detect.byId(arg);
      final Unit tu = unit(t);
      if (t == null || tu == null) return new NullCommand();
      final int hex = Attack.loc(t);
      final List<String> kinds = inPortKinds(tu, hex);
      final List<String> done = erase(st, tu, kinds, false);
      r.units.add(tu.name);
      r.inPort.add(tu.name);
      final int[] n = r.ports.computeIfAbsent(hex, x -> new int[2]);
      n[0]++;
      if (special(tu)) n[1]++;
      final boolean fuelOnly = kinds.size() == 1;
      log.add(Moves.side(t) + " replenishes " + Moves.name(t) + " in port at " + port(hex, Moves.side(t)) + ": "
              + String.join(", ", done) + " boxes erased" + (fuelOnly ? " (a non-Norwegian unit in a Norwegian port: fuel only)" : "")
              + "; it is not activated in the coming Action Phase (20.6). " + n[0] + " of 4 units have replenished in this port.");
      return save(st).append(r.save());
    }
    final String[] f = arg.split(":");
    final GamePiece q = Detect.byId(f[0]), t = Detect.byId(f[1]);
    final Unit ru = unit(q), tu = unit(t);
    if (q == null || t == null || ru == null || tu == null) return new NullCommand();
    final String what = f[2];
    final boolean ap = !"fuel".equals(what) && !"fp".equals(what);
    final List<String> kinds;
    boolean one = false;
    switch (what) {
    case "ammo": kinds = tu.submarine() ? Arrays.asList("ssm", "ssm2", "torp") : tu.carrier() ? Arrays.asList("ssm", "asw", "aaa", "air0", "air1") : seaAmmo(tu); break;
    case "bomb": kinds = Collections.singletonList("bomb"); one = true; break;
    case "ap": kinds = Collections.singletonList("ap"); one = true; break;
    case "fp": kinds = Collections.singletonList("fp"); one = true; break;
    default: kinds = Collections.singletonList("fuel");
    }
    final List<String> done = erase(st, tu, kinds, one);
    final java.util.Map<String, Integer> m = st.computeIfAbsent(ru.name, x -> new LinkedHashMap<>());
    final String box = ap ? "ap" : "fp";
    m.put(box, m.getOrDefault(box, 0) + 1);
    r.used.merge(ru.name, 1, Integer::sum);
    r.units.add(tu.name);
    final int lft = ru.total(box) - m.get(box);
    log.add(Moves.side(t) + ": " + Moves.name(q) + " " + seaLabel(what, t, tu) + " at sea: " + (one ? "one " : "") + String.join(", ", done)
            + (one ? " box" : " boxes") + " erased; " + Moves.name(q) + " checks off one " + (ap ? "AP" : "FP") + " box, " + lft + " of "
            + ru.total(box) + " left, " + r.used.get(ru.name) + " of 4 this phase. " + Moves.name(t) + " is not activated in the coming"
            + " Action Phase (20.6).");
    return save(st).append(r.save());
  }

  // ------------------------------------------------------------------ the card

  /** The roster of a unit, one line: each kind of box, left of total. */
  static String line(GamePiece p) {
    final Unit u = unit(p);
    if (u == null) return null;
    final List<String> parts = new ArrayList<>();
    for (String k : new String[] {"fuel", "ssm", "ssm2", "asw", "aaa", "torp", "bomb", "air0", "air1", "ap", "fp"}) {
      final int t = u.total(k);
      if (t < 0) parts.add("Fuel unlimited");
      else if (t > 0) parts.add(word(u, k) + " " + left(p, k) + "/" + t);
    }
    if (replenishing(p)) parts.add("replenishing");
    return Moves.name(p) + ": " + (parts.isEmpty() ? "no roster boxes" : String.join(", ", parts));
  }

  /** The card's lines about logistics: the selected units' rosters, and what to do in the Replenishment Phase. */
  static String hint() {
    if (!on()) return null;
    final List<String> out = new ArrayList<>();
    if (inPhase()) out.add("Replenishment Phase: select a unit to see how it can replenish (20.6).");
    final List<GamePiece> sel = Attack.selection();
    int n = 0;
    for (GamePiece p : sel) {
      final String l = line(p);
      if (l != null && n++ < 4) out.add(l + ".");
    }
    return out.isEmpty() ? null : String.join(" ", out);
  }
}
