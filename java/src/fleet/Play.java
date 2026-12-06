package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Chatter;
import VASSAL.build.module.Map;
import VASSAL.build.module.PlayerRoster;
import VASSAL.build.module.properties.MutableProperty;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.counters.GamePiece;
import VASSAL.counters.Stack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The Sequence of Play (rule 3.0) and the Action Phase's three Action Segments (rule 4.1), kept in the game's
 * properties so that every computer, a saved game and a bot read the same state:
 * <ul>
 * <li>{@code GameTurn} the Game Turn (1 is AM, 2 PM, 3 Night, and so on: the Game Turn Track);</li>
 * <li>{@code Phase} the phase now, as the rule book names it ("K. Action Phase");</li>
 * <li>{@code Play} the whole state, encoded (see {@link State}); {@code Level} Basic, Intermediate or Advanced;
 *     {@code Turns} the scenario's length (0 when none).</li>
 * </ul>
 * Every step is logged. Players make the choices the rules give them (which unit type to activate, rule 4.1);
 * the module rolls the die for the first player (rule 4.1: even, NATO; odd, the Soviet player), skips the phases the
 * game level leaves out, and offers only the unit types a player may still choose. The optional rules are off.
 */
public final class Play {
  private Play() { }

  public static final String SURFACE = "Surface", SUBMARINE = "Submarine", AIR = "Air";
  static final String[] TYPES = {SURFACE, SUBMARINE, AIR};
  static final String[] SEGMENT = {"", "1st", "2nd", "3rd"};
  static final String[] TIME = {"AM", "PM", "Night"};

  /** A phase of the Sequence of Play (rule 3.0). */
  static final class Phase {
    final String id, name, rule, cycle;   // cycle: S strategic (AM), A activity (all), T terminal (Night)
    final int minLevel;                   // 0 Basic, 1 Intermediate, 2 Advanced
    final boolean notTurn1;
    final String[] steps;                 // its segments, or one step: what the players do

    Phase(String id, String name, String rule, String cycle, int minLevel, boolean notTurn1, String... steps) {
      this.id = id; this.name = name; this.rule = rule; this.cycle = cycle; this.minLevel = minLevel;
      this.notTurn1 = notTurn1; this.steps = steps;
    }

    String title() { return id + ". " + name; }
  }

  /**
   * The phases (rule 3.0). I. Replenishment (20.6) and N. Fuel (20.5) take place when the optional Logistics rules are
   * used (fleet.Logi). Left out because they are optional rules not yet in the module: D. Submarine Mode (22.0),
   * H. Minesweeping (23.3), and the Strategic Air Phase's Mine Segment (23.0).
   */
  static final List<Phase> PHASES = Arrays.asList(
    new Phase("A", "Political Events Phase", "3.0 A, 25.0", "S", 2, true,
      "Roll on the Armistice Table; the Armistice marker may advance, and the Random or Special Events Tables may "
      + "apply. If the marker advances, the Soviet player receives Victory Points for NATO bases he controls and for "
      + "sea denial (28.5)."),
    new Phase("B", "Weather Phase", "3.0 B, 17.0", "S", 2, false,
      "Roll on the Weather Table; on a squall or storm, roll again on the Zone Table for the zones affected (17.0)."),
    new Phase("C", "Reinforcement Phase", "3.0 C, 26.0", "S", 2, true,
      "Both players roll on the Reinforcement Table and deploy any reinforcements on the map (26.0)."),
    new Phase("E", "Strategic Air Phase", "3.0 E, 7.0", "S", 0, false,
      "Allocation Segment: both players secretly assign air units to strategic missions on their Strategic Air "
      + "Displays (7.1).",
      "Interception Segment: opposing air units on Interception missions in the same zone fight Air-to-Air Combat "
      + "(7.2).",
      "Bounce Segment: surviving Interception air units fight Air-to-Air Combat against enemy air units in the same "
      + "zone on other missions (7.2).",
      "Strategic Detection Segment: for each Reconnaissance air unit in a zone, its player may place a Strategic "
      + "Detection marker on an enemy surface unit or stack, or try to on an enemy submarine, in that zone (9.2)."),
    new Phase("F", "Invasion Phase", "3.0 F, 18.0", "S", 2, false,
      "Soviet Segment: the Soviet player may place Ground Force markers in eligible NATO bases (18.0).",
      "NATO Segment: the NATO player may place Ground Force markers in any NATO bases (18.0).",
      "Control Segment: where Soviet and NATO Ground Force markers share a base, the players determine who controls "
      + "it (18.5)."),
    new Phase("G", "CAP Phase", "3.0 G, 8.0", "A", 0, false,
      "Both players assign air units to Combat Air Patrol (8.0)."),
    new Phase("I", "Replenishment Phase", "3.0 I, 20.6", "A", 0, false,
      "Both players replenish units in port and at sea (20.6): select a unit, and the card offers what it can do."),
    new Phase("J", "Local Detection Phase", "3.0 J, 9.2", "A", 0, false,
      "Place Local Detection markers on enemy surface and submarine units in your Limited or Extended Detection "
      + "Zones (9.2)."),
    new Phase("K", "Action Phase", "3.0 K, 4.0", "A", 0, false),
    new Phase("L", "Local Detection Removal Phase", "3.0 L, 9.5", "A", 0, false,
      "Remove the Local Detection markers of surface and submarine units that are not in enemy Detection Zones "
      + "(9.5)."),
    new Phase("M", "CAP Landing Phase", "3.0 M, 8.4", "A", 0, false,
      "Return all CAP units to the airfield or aircraft carrier they started from (8.4)."),
    new Phase("N", "Fuel Phase", "3.0 N, 20.5", "T", 0, false,
      "One Fuel box is checked off for every surface unit with Fuel boxes on the map (20.5)."),
    new Phase("O", "Repair Phase", "3.0 O, 14.2", "T", 1, false,
      "Remove Damage 1 markers from ports and airfields; flip Damage 2 markers to their Damage 1 side (14.2)."),
    new Phase("P", "Strategic Air Mission Termination Phase", "3.0 P, 7.5", "T", 0, false,
      "Return the air units on the Strategic Air Displays to their aircraft carrier or an airfield in the zone they "
      + "started from (7.5)."),
    new Phase("Q", "Strategic Detection Removal Phase", "3.0 Q, 9.5", "T", 0, false,
      "Remove all Strategic Detection markers (9.5).")
  );

  static final String[] LEVELS = {"Basic", "Intermediate", "Advanced"};

  /**
   * The state, one string: turn|phase index (-1 before the game's first phase)|step|segment|first|roll|NATO
   * types|Soviet types|active side|active type. Steps of the Action Phase: "roll", then "declare" and "act" for
   * the first player, then for the second.
   */
  static final class State {
    int turn = 1, phase = -1, step, segment, roll;
    String first = "", active = "", type = "";
    final Set<String> nato = new LinkedHashSet<>(), soviet = new LinkedHashSet<>();

    static State parse(String s) {
      final State st = new State();
      if (s == null || s.isEmpty()) return st;
      final String[] f = s.split("\\|", -1);
      try {
        st.turn = Integer.parseInt(f[0]); st.phase = Integer.parseInt(f[1]); st.step = Integer.parseInt(f[2]);
        st.segment = Integer.parseInt(f[3]); st.first = f[4]; st.roll = Integer.parseInt(f[5]);
        for (String t : f[6].split(",")) if (!t.isEmpty()) st.nato.add(t);
        for (String t : f[7].split(",")) if (!t.isEmpty()) st.soviet.add(t);
        st.active = f[8]; st.type = f[9];
      }
      catch (RuntimeException e) { return new State(); }
      return st;
    }

    @Override public String toString() {
      return turn + "|" + phase + "|" + step + "|" + segment + "|" + first + "|" + roll + "|" + String.join(",", nato)
             + "|" + String.join(",", soviet) + "|" + active + "|" + type;
    }

    State copy() { return parse(toString()); }

    Set<String> used(String side) { return "NATO".equals(side) ? nato : soviet; }
  }

  // ------------------------------------------------------------------ properties

  static String prop(String name) {
    final GameModule gm = GameModule.getGameModule();
    final MutableProperty mp = gm == null ? null : gm.getMutableProperty(name);
    final String v = mp == null ? null : mp.getPropertyValue();
    return v == null ? "" : v;
  }

  static Command set(String name, String value) {
    final MutableProperty mp = GameModule.getGameModule().getMutableProperty(name);
    if (mp == null || value.equals(mp.getPropertyValue())) return new NullCommand();
    return mp.setPropertyValue(value);
  }

  static State state() { return State.parse(prop("Play")); }

  public static int level() {
    final int i = Arrays.asList(LEVELS).indexOf(prop("Level"));
    return i < 0 ? 2 : i;
  }

  static int turns() {
    try { return Integer.parseInt(prop("Turns")); } catch (NumberFormatException e) { return 0; }
  }

  public static String time(int turn) { return TIME[(turn - 1) % 3]; }

  /** Does this phase take place on this Game Turn, at this level? */
  static boolean happens(Phase p, int turn) {
    if (("I".equals(p.id) || "N".equals(p.id)) && !Logi.on()) return false;   // the optional Logistics rules (20.0)
    if (p.minLevel > level()) return false;
    if (p.notTurn1 && turn == 1) return false;
    if ("S".equals(p.cycle)) return "AM".equals(time(turn));
    if ("T".equals(p.cycle)) return "Night".equals(time(turn));
    return true;
  }

  // ------------------------------------------------------------------ the side of this computer

  /** The side this player plays: NATO, Soviet, Solitaire, an observer's, or "" before a side is taken. */
  static String mySide() {
    final String s = PlayerRoster.getMySide();
    return s == null ? "" : s;
  }

  /**
   * May this computer make the choice that is up to this side? Its own side, and a side no other player holds (one
   * player taking a side and playing both, as Mark found when the card hid NATO's choices from the Soviet player
   * alone at his computer); Solitaire or no side taken: both sides; observers: none.
   */
  static boolean may(String side) {
    final String me = mySide();
    if ("Solitaire".equals(me) || me.isEmpty()) return true;          // solitaire, or no side taken: both sides
    if (!"NATO".equals(me) && !"Soviet".equals(me)) return false;    // an observer
    return side.isEmpty() || side.equals(me) || heldBy(side) == null;
  }

  /** The name of another player who holds this side, or null if none does. */
  static String heldBy(String side) {
    final GameModule gm = GameModule.getGameModule();
    if (gm == null) return null;
    final String id = GameModule.getUserId();
    for (PlayerRoster r : gm.getComponentsOf(PlayerRoster.class)) {
      for (PlayerRoster.PlayerInfo p : r.getPlayers()) {
        if (side.equals(p.getSide()) && (id == null || !id.equals(p.playerId))) return p.playerName;
      }
    }
    return null;
  }

  /** Who the card waits for, when this computer may not make the choice now; empty otherwise. */
  static String waitingFor() {
    final List<Choice> cs = choices();
    if (cs.isEmpty()) return "";
    for (Choice c : cs) if (may(c.side)) return "";
    final String side = cs.get(0).side;
    final String who = heldBy(side);
    return "Waiting for " + side + (who == null ? "" : " (" + who + ")") + ".";
  }

  static String cap(String t) { return t.isEmpty() ? t : t.substring(0, 1).toUpperCase() + t.substring(1); }

  static String other(String side) { return "NATO".equals(side) ? "Soviet" : "NATO"; }

  // ------------------------------------------------------------------ what the players can do now

  /** The unit types a side has on the main map (rule 4.1: a type it does not have, it must pass with). */
  static Set<String> has(String side) {
    final Set<String> out = new LinkedHashSet<>();
    final Map m = GameModule.getGameModule().getComponentsOf(Map.class).get(0);
    for (GamePiece p : m.getPieces()) {
      for (GamePiece q : p instanceof Stack ? ((Stack) p).asList() : java.util.Collections.singletonList(p)) {
        if (!side.equals(q.getProperty("Side"))) continue;
        final Object g = q.getProperty("Group");
        if (SURFACE.equals(g) || "Task Forces".equals(g)) out.add(SURFACE);
        else if (SUBMARINE.equals(g)) out.add(SUBMARINE);
        else if (AIR.equals(g) || "CAP".equals(g)) out.add(AIR);
      }
    }
    return out;
  }

  /** A choice open now: its label, who may take it ("" anyone), and the action it runs. */
  public static final class Choice {
    public final String label, side, action, arg;
    Choice(String label, String side, String action, String arg) {
      this.label = label; this.side = side; this.action = action; this.arg = arg;
    }
  }

  /** The choices open now (rule 3.0, 4.1). */
  public static List<Choice> choices() {
    if (Deploy.active()) return Deploy.choices();   // the Advanced Game's set-up (28.3)
    final State s = state();
    final List<Choice> out = new ArrayList<>();
    if (over(s)) return out;
    if (s.phase < 0) { out.add(new Choice("Begin Game Turn " + s.turn, "", "next", "")); return out; }
    final Phase p = PHASES.get(s.phase);
    final List<Choice> detect = Detect.choices();   // detection by clicking units (9.2, 9.5)
    if (Detect.pending() != null && "E".equals(p.id)) return detect;
    if (Combat.pending() && "E".equals(p.id)) return Combat.choices();   // losses to take first (10.7)
    if (Cap.pending()) return Cap.choices();   // CAP interrupting a flight, or its losses (8.2, 10.7)
    if (Attack.pending()) return Attack.choices();   // an attack under way: share its points, fire (10.0)
    if (!"K".equals(p.id)) {
      out.addAll(Combat.choices());   // Air-to-Air Combat and Bounces (7.2, 10.7)
      out.addAll(Logi.choices());     // replenishment of the selected unit (20.6)
      out.addAll(detect);
      out.add(new Choice(p.steps.length > 1 && s.step < p.steps.length - 1 ? "Next segment" : "Next phase", "", "next", ""));
      return out;
    }
    if (s.step == 1 || s.step == 3) {   // declare
      final Set<String> left = new LinkedHashSet<>(Arrays.asList(TYPES));
      left.removeAll(s.used(s.active));
      final Set<String> have = has(s.active);
      for (String t : left) if (have.contains(t)) out.add(new Choice("Activate " + typeWord(t) + " units", s.active, "declare", t));
      for (String t : left) out.add(new Choice("Pass (" + typeWord(t) + ")", s.active, "pass", t));
    }
    else if (s.step == 2 || s.step == 4) {
      out.addAll(Flight.choices());   // the role of INT and ATK units, chosen before they fly (10.2)
      out.addAll(Attack.choices());   // the attacks open to the selected units and targets (10.3 to 10.6)
      out.add(new Choice("Done with " + typeWord(s.type) + " units", s.active, "done", ""));
    }
    out.addAll(detect);
    return out;
  }

  static String typeWord(String t) { return SURFACE.equals(t) ? "surface" : SUBMARINE.equals(t) ? "submarine" : "air"; }

  static boolean over(State s) { return turns() > 0 && s.turn > turns(); }

  /** One line for the map: the Game Turn, the phase and what is to be done. */
  public static String where() {
    if (Deploy.active()) return Deploy.where();   // the Advanced Game's set-up (28.3)
    final State s = state();
    final int n = turns();
    final String turn = "Game Turn " + Math.min(s.turn, n > 0 ? n : s.turn) + " (" + time(Math.min(s.turn, n > 0 ? n : s.turn)) + ")"
                        + (n > 0 ? " of " + n : "");
    if (over(s)) return "The game is over after " + n + " Game Turns: score the scenario's victory conditions.";
    if (s.phase < 0) return turn + ": ready to begin.";
    final Phase p = PHASES.get(s.phase);
    if (!"K".equals(p.id)) {
      final String guide = Strat.guide();   // the Strategic Air Phase and the Termination Phase, step by step (7.0)
      final String lg = Logi.hint();
      return turn + ", " + p.title() + " (rule " + p.rule + "): " + (guide != null ? guide : p.steps[s.step]) + (lg == null ? "" : " " + lg);
    }
    final String seg = SEGMENT[s.segment] + " Action Segment, " + s.first + " first (die " + s.roll + ")";
    final String what = s.step == 1 || s.step == 3 ? s.active + " chooses a unit type to activate, or passes (4.1)."
                        : s.active + " activates " + typeWord(s.type) + " units: move and attack with each unit or stack "
                          + "in turn (4.2 to 4.4).";
    final String atk = s.step == 2 || s.step == 4 ? Attack.hint() : null;
    final String lg = Logi.hint();
    return turn + ", K. Action Phase, " + seg + ": " + what + (atk == null ? "" : " " + atk) + (lg == null ? "" : " " + lg);
  }

  // ------------------------------------------------------------------ acting

  private static final Random DIE = new Random();
  /** For the tests: the next first-player rolls (0 to 9), used before the real die. */
  static final java.util.Deque<Integer> rigged = new java.util.ArrayDeque<>();
  /** The states before each step since the last die roll (Back: rule-neutral, and never across a roll). */
  static final java.util.Deque<Object[]> back = new java.util.ArrayDeque<>();
  /** The properties a step may change besides the pieces, restored by Back. */
  static final String[] KEPT = {"Play", "GameTurn", "Phase", "Detected", "SubTry", "Sosus", "Moves", "Air", "Attack", "Attacks", "AswHit", "Flight", "NorStrike", "Cap", "CapWait", "CapLoss", "Logi", "Repl", "OOS", "Upside"};
  /** The pieces changed by the rules during a step (tracks, Detection markers), done as they are made. */
  static Command hooks = new NullCommand();

  /** Run a choice (from the map panel, a counter's menu, or the tests). Returns false if it is not open now. */
  public static boolean act(String action, String arg) {
    if (action.startsWith("dp")) return Deploy.act(action, arg == null ? "" : arg);   // the Advanced Game's set-up (28.3)
    for (Choice c : choices()) {
      if (c.action.equals(action) && c.arg.equals(arg == null ? "" : arg) && may(c.side)) { run(c); return true; }
    }
    if ("back".equals(action) && Moves.canBack()) { Moves.undo(); return true; }   // the last move first (5.0)
    if ("back".equals(action) && !back.isEmpty()) { undo(); return true; }
    return false;
  }

  static boolean canBack() { return Moves.canBack() || !back.isEmpty(); }

  /** What the last step wrote to the chat (for the tests and a bot). */
  public static String lastLog = "";

  private static void run(Choice c) {
    Moves.lastRefusal = "";
    Moves.attempt = "";
    final State s = state();
    final String[] kept = new String[KEPT.length];
    for (int i = 0; i < KEPT.length; i++) kept[i] = prop(KEPT[i]);
    final List<String> log = new ArrayList<>();
    boolean rolled = false;
    Command auto = new NullCommand();
    hooks = new NullCommand();
    switch (c.action) {
    case "sdetect": case "stry": case "subD": case "subMiss": case "asw": case "aswOff": case "sosus":
      auto = Detect.run(c.action, log);
      if ("stry".equals(c.action) || "sdetect".equals(c.action) || "subD".equals(c.action) || "subMiss".equals(c.action)) {
        rolled = true;   // a die was rolled, or an air unit went to base: no Back across it
      }
      break;
    case "a2a": case "bounce": case "airLoss":
      auto = Combat.run(c.action, c.arg, log);
      rolled = !"airLoss".equals(c.action);   // no Back across a combat roll
      break;
    case "capAtk": case "capPass": case "capLoss":
      auto = Cap.run(c.action, c.arg, log);
      rolled = "capAtk".equals(c.action);
      break;
    case "role":
      auto = Flight.setRole(c.arg, log);
      break;
    case "lgPort": case "lgSea":
      auto = Logi.run(c.action, c.arg, log);
      break;
    case "atk": case "atkMore": case "atkTc": case "atkOff": case "atkHit": case "atkFire": case "atkMode":
      auto = Attack.run(c.action, c.arg, log);
      // a die rolled (Fire, or a declaration with nothing to choose), or damage taken: no Back across it
      rolled = "atkFire".equals(c.action) || "atkHit".equals(c.action) || "atk".equals(c.action) && !Attack.pending();
      break;
    case "next":
      if (Combat.holds() != null) {
        Moves.attempt = "Go on";
        Moves.refuse(Combat.holds());
        return;
      }
      if (Detect.pending() != null) {
        Moves.attempt = "Go on";
        Moves.refuse("First say whether the submarine is in a SOSUS hex, for its detection roll (9.2, 19.2)");
        return;
      }
      if (s.phase >= 0 && "P".equals(PHASES.get(s.phase).id) && Strat.stillOut() != null) {
        Moves.attempt = "Go on to the next phase";
        Moves.refuse(cap(Strat.stillOut()));   // checkpoint: the displays are empty before the Night goes on (7.5)
        return;
      }
      if (s.phase >= 0 && "E".equals(PHASES.get(s.phase).id) && (s.step == 2 || s.step == 3)) {
        // the rules' own moves: interceptors (7.2), then reconnaissance units (7.3), to Return to Base
        auto = Strat.toBase(s.step == 2 ? Strat.INT : Strat.RECON, log);
        if (!auto.isNull()) rolled = true;   // Back does not go back across them
      }
      if (s.phase >= 0 && s.step < PHASES.get(s.phase).steps.length - 1) {
        s.step++;
        log.add(PHASES.get(s.phase).steps[s.step]);
      }
      else rolled = advance(s, log);
      break;
    case "declare":
    case "pass":
      s.used(s.active).add(c.arg);
      if ("declare".equals(c.action)) {
        s.type = c.arg;
        s.step++;
        log.add(s.active + " activates " + typeWord(c.arg) + " units in the " + SEGMENT[s.segment] + " Action Segment (4.1).");
      }
      else {
        log.add(s.active + " passes in the " + SEGMENT[s.segment] + " Action Segment, giving up " + typeWord(c.arg)
                + " units for this Action Phase (4.1, 4.5).");
        hooks = hooks.append(Tracks.action(s.active, c.arg, s.segment, s.active.equals(s.first), log));
        rolled = afterPlayer(s, log);
      }
      break;
    case "done": {
      if (Flight.stillOut() != null) {   // air units end their activation at home (5.4)
        Moves.attempt = "Finish with " + typeWord(s.type) + " units";
        Moves.refuse(Flight.stillOut().substring(0, 1).toUpperCase() + Flight.stillOut().substring(1));
        return;
      }
      // at most 12 surface combat units in a hex at the end of the surface Action Segment (6.0)
      final String why = SURFACE.equals(s.type) ? Moves.stacking(s.active) : null;
      if (why != null) { Moves.attempt = "Finish with " + typeWord(s.type) + " units"; Moves.refuse(why.substring(0, 1).toUpperCase() + why.substring(1)); return; }
      Moves.lastRefusal = "";
      log.add(s.active + " has finished with " + typeWord(s.type) + " units (4.1).");
      hooks = hooks.append(Tracks.action(s.active, s.type, s.segment, s.active.equals(s.first), log));
      rolled = afterPlayer(s, log);
      break;
    }
    default:
      return;
    }
    Command cmd = set("Play", s.toString());
    cmd = cmd.append(set("GameTurn", String.valueOf(s.turn)));
    cmd = cmd.append(set("Phase", s.phase < 0 ? "" : PHASES.get(s.phase).title()));
    for (String line : log) cmd = cmd.append(chat("* " + line));
    cmd.execute();
    cmd = auto.append(hooks).append(cmd);   // the pieces' moves were made as they were built
    hooks = new NullCommand();
    GameModule.getGameModule().sendAndLog(cmd);
    if (rolled) back.clear(); else back.push(new Object[] {kept, cmd});
    Moves.lastRefusal = "";
    lastLog = String.join("\n", log);
    changed();
  }

  /** After a player's turn in an Action Segment: the second player, or the next segment, or the next phase. */
  private static boolean afterPlayer(State s, List<String> log) {
    s.type = "";
    if (s.step <= 2) { s.step = 3; s.active = other(s.first); return false; }
    hooks = hooks.append(Detect.segmentEnd(log));   // the end of an Action Segment (9.3)
    if (s.segment < 3) return segment(s, s.segment + 1, log);
    return advance(s, log);
  }

  /** Starts Action Segment n: the die decides the first player (4.1: even, including 0, NATO; odd, Soviet). */
  private static boolean segment(State s, int n, List<String> log) {
    s.segment = n;
    s.roll = rigged.isEmpty() ? DIE.nextInt(10) : rigged.poll();
    s.first = s.roll % 2 == 0 ? "NATO" : "Soviet";
    s.active = s.first;
    s.step = 1;
    s.type = "";
    log.add(SEGMENT[n] + " Action Segment: the die rolls " + s.roll + " (" + (s.roll % 2 == 0 ? "even" : "odd") + "), "
            + s.first + " goes first (4.1).");
    return true;
  }

  /** On to the next phase that happens (and the next Game Turn after the last). Returns true if a die was rolled. */
  private static boolean advance(State s, List<String> log) {
    boolean newTurn = s.phase < 0;
    if (s.phase >= 0 && "K".equals(PHASES.get(s.phase).id)) hooks = hooks.append(Tracks.clearActions(log));   // 4.5
    if (s.phase >= 0 && "K".equals(PHASES.get(s.phase).id)) hooks = hooks.append(Logi.endAction(log));   // 20.6
    if (s.phase < 0 && s.turn == 1) hooks = hooks.append(Tracks.armistice(log));
    int i = s.phase;
    while (true) {
      i++;
      if (i >= PHASES.size()) {
        s.turn++;
        newTurn = true;
        i = -1;
        if (turns() > 0 && s.turn > turns()) {
          s.phase = -1;
          s.step = s.segment = s.roll = 0;
          s.first = s.active = s.type = "";
          log.add("The game is over after " + turns() + " Game Turns: score the scenario's victory conditions.");
          return false;
        }
        continue;
      }
      if (happens(PHASES.get(i), s.turn)) break;
    }
    if (newTurn) {
      log.add("Game Turn " + s.turn + " (" + time(s.turn) + ") begins (3.0, Game Turn Indication).");
      hooks = hooks.append(Tracks.gameTurn(s.turn, log));
    }
    s.phase = i;
    s.step = s.segment = s.roll = 0;
    s.first = s.active = s.type = "";
    final Phase p = PHASES.get(i);
    if ("K".equals(p.id)) {
      s.nato.clear(); s.soviet.clear();
      log.add(p.title() + " (rule " + p.rule + ").");
      return segment(s, 1, log);
    }
    log.add(p.title() + " (rule " + p.rule + "): " + p.steps[0]);
    // the detection rules' own times (9.2, 9.5); Back does not go back across them
    if ("J".equals(p.id)) hooks = hooks.append(Detect.localPhase(log));
    if ("L".equals(p.id)) hooks = hooks.append(Detect.localRemoval(log));
    if ("Q".equals(p.id)) hooks = hooks.append(Detect.strategicRemoval(log));
    if (!"Q".equals(p.id)) hooks = hooks.append(set("Sosus", ""));
    if ("E".equals(p.id)) hooks = hooks.append(set("Air", ""));
    if ("M".equals(p.id)) hooks = hooks.append(Cap.landAll(log));   // the CAP Landing Phase (8.4)
    if ("I".equals(p.id)) hooks = hooks.append(Logi.startPhase(log));   // the Replenishment Phase (20.6)
    if ("N".equals(p.id)) hooks = hooks.append(Logi.fuelPhase(log));    // the Fuel Phase (20.5)
    if ("P".equals(p.id)) hooks = hooks.append(Flight.strategicOrphans(log));   // a sunk carrier's units (5.4)   // a new Strategic Air Phase: no combat fought yet
    return false;
  }

  static int firstPhase(int turn) {
    for (int i = 0; i < PHASES.size(); i++) if (happens(PHASES.get(i), turn)) return i;
    return 0;
  }

  private static void undo() {
    final Object[] b = back.pop();
    final String[] kept = (String[]) b[0];
    // the step's pieces put back (track markers, Detection markers), without "UNDO" lines (Mark, 2026-12-05)
    Command cmd = RulesMover.quietUndo((Command) b[1]);
    cmd.execute();
    for (int i = 0; i < KEPT.length; i++) cmd = cmd.append(set(KEPT[i], kept[i]));
    final Command line = chat("* " + who() + " takes back the last step of the Sequence of Play: now " + where().replace(": ready", " ready").replace("\n", " "));
    line.execute();
    GameModule.getGameModule().sendAndLog(cmd.append(line));
    changed();
  }

  static String who() {
    final String s = mySide();
    return s.isEmpty() ? "A player" : s;
  }

  static Command chat(String text) {
    return new Chatter.DisplayText(GameModule.getGameModule().getChatter(), text);
  }

  /** A new game: Game Turn 1, before the first phase; the level and length are set by the scenario (or Advanced). */
  static void reset(String level, int turns) {
    back.clear();
    Moves.back.clear();
    Moves.lastRefusal = "";
    Command cmd = set("Play", new State().toString());
    cmd = cmd.append(set("GameTurn", "1")).append(set("Phase", "")).append(set("Level", level))
             .append(set("Turns", String.valueOf(turns))).append(set("Moves", ""))
             .append(set("Deploy", ""));   // no Advanced Game set-up under way (Deploy.start sets it after this)
    cmd.execute();
    GameModule.getGameModule().sendAndLog(cmd);
    changed();
  }

  /** The map redraws its panel. */
  static void changed() {
    final GameModule gm = GameModule.getGameModule();
    if (gm == null) return;
    for (Map m : gm.getComponentsOf(Map.class)) m.repaint();
  }
}
