package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.build.widget.PieceSlot;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.command.RemovePiece;
import VASSAL.counters.GamePiece;
import VASSAL.counters.KeyBuffer;
import VASSAL.counters.PieceCloner;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;

/**
 * The detection status of every ship and submarine (rule 9.0), kept by the module in the global property
 * {@code Detected} ("v1;id=L;id=S": L a Local Detection marker, S a Strategic one), with the Detection markers on the
 * map kept in step with it:
 * <ul>
 * <li>a marker stays with its unit wherever it goes (9.2); surface units are detected by hex, one marker for all of a
 *     side's surface units in a hex, and a detected stack that splits stays detected in every part (9.3);</li>
 * <li>submarines are detected one by one, each with its own marker (9.3);</li>
 * <li>a unit has one marker at most; a Local marker becomes Strategic when the unit is detected strategically (9.2).</li>
 * </ul>
 * Games saved before v0.7.4 have markers and no property: the markers on the map are read as the status (adopt).
 */
final class Detect {
  private Detect() { }

  static final String LOCAL = "L", STRAT = "S", PROP = "Detected";

  // ------------------------------------------------------------------ the status

  static java.util.Map<String, String> status() {
    final String v = Play.prop(PROP);
    if (v.isEmpty()) return adopt();
    final java.util.Map<String, String> out = new LinkedHashMap<>();
    for (String e : v.split(";")) {
      final int i = e.indexOf('=');
      if (i > 0) out.put(e.substring(0, i), e.substring(i + 1));
    }
    return out;
  }

  static Command save(java.util.Map<String, String> st) {
    final StringBuilder b = new StringBuilder("v1");
    for (java.util.Map.Entry<String, String> e : st.entrySet()) b.append(';').append(e.getKey()).append('=').append(e.getValue());
    return Play.set(PROP, b.toString());
  }

  /** "", "L" or "S" for a unit. */
  static String level(GamePiece u) {
    final String l = status().get(u.getId());
    return l == null ? "" : l;
  }

  static boolean detected(GamePiece u) { return !level(u).isEmpty(); }

  static String word(String level) { return STRAT.equals(level) ? "Strategic" : "Local"; }

  /** The ships and submarines on the map's hexes. */
  static List<GamePiece> units() {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : Moves.leaves(Moves.main())) {
      final String w = Moves.what(p);
      if ((Play.SURFACE.equals(w) || Play.SUBMARINE.equals(w)) && Terrain.onMap(hex(p))) out.add(p);
    }
    return out;
  }

  static int hex(GamePiece p) { return p.getPosition() == null ? -1 : Terrain.hexAt(p.getPosition()); }

  static boolean surface(GamePiece p) { return Play.SURFACE.equals(Moves.what(p)); }

  /** The surface units of a side in a hex, with the ships of its Groups (on the Task Force Display; 6.2, 9.3). */
  static List<GamePiece> surfaceIn(int hex, String side) {
    final List<GamePiece> out = new ArrayList<>();
    for (GamePiece p : units()) {
      if (hex(p) != hex || !side.equals(Moves.side(p)) || !surface(p)) continue;
      out.add(p);
      if (Moves.taskForce(p)) out.addAll(Moves.inGroup(p));
    }
    return out;
  }

  /** A game saved before v0.7.4: each side's markers in a hex go to its surface units there, the rest to its submarines. */
  static java.util.Map<String, String> adopt() {
    final java.util.Map<String, String> out = new LinkedHashMap<>();
    final Map main = Moves.main();
    if (main == null) return out;
    final java.util.Map<String, List<GamePiece>> marks = new LinkedHashMap<>();
    for (GamePiece q : Moves.leaves(main)) {
      if ("Detect".equals(Moves.name(q)) && Terrain.onMap(hex(q))) marks.computeIfAbsent(Moves.side(q) + "|" + hex(q), k -> new ArrayList<>()).add(q);
    }
    for (java.util.Map.Entry<String, List<GamePiece>> e : marks.entrySet()) {
      final String side = e.getKey().split("\\|")[0];
      final int h = Integer.parseInt(e.getKey().split("\\|")[1]);
      final List<GamePiece> ms = new ArrayList<>(e.getValue());
      ms.sort((a, b) -> Boolean.compare(Moves.reversed(b), Moves.reversed(a)));   // Strategic ones first
      final List<GamePiece> ships = surfaceIn(h, side);
      if (!ships.isEmpty()) {
        final String l = Moves.reversed(ms.remove(0)) ? STRAT : LOCAL;
        for (GamePiece s : ships) out.put(s.getId(), l);
      }
      for (GamePiece p : units()) {
        if (ms.isEmpty()) break;
        if (hex(p) == h && side.equals(Moves.side(p)) && Play.SUBMARINE.equals(Moves.what(p))) {
          out.put(p.getId(), Moves.reversed(ms.remove(0)) ? STRAT : LOCAL);
        }
      }
    }
    return out;
  }

  // ------------------------------------------------------------------ changes

  /**
   * Detects the units at this level, never lowering a unit's status (9.2). A surface unit's detection is its hex's:
   * all the side's surface units there are detected with it (9.3). Returns the command (done as it is made).
   */
  static Command mark(Collection<GamePiece> units, String level) {
    final java.util.Map<String, String> st = status();
    for (GamePiece u : units) {
      final List<GamePiece> all = surface(u) && Terrain.onMap(hex(u)) ? surfaceIn(hex(u), Moves.side(u)) : Collections.singletonList(u);
      for (GamePiece t : all) {
        final String cur = st.get(t.getId());
        if (cur == null || (STRAT.equals(level) && LOCAL.equals(cur))) st.put(t.getId(), level);
      }
    }
    return save(st).append(sync(st));
  }

  /** Takes the detection off the units (the whole hex for surface units), only at this level if one is given. */
  static Command clear(Collection<GamePiece> units, String only) {
    final java.util.Map<String, String> st = status();
    for (GamePiece u : units) {
      final List<GamePiece> all = surface(u) && Terrain.onMap(hex(u)) ? surfaceIn(hex(u), Moves.side(u)) : Collections.singletonList(u);
      for (GamePiece t : all) if (only == null || only.equals(st.get(t.getId()))) st.remove(t.getId());
    }
    return save(st).append(sync(st));
  }

  static Command sync() {
    final java.util.Map<String, String> st = status();
    final Command c = save(st);
    return c.append(sync(st));
  }

  /**
   * The Detection markers on the map made to match the status: for each side and hex, one marker for its surface
   * units (the highest level among them) and one for each detected submarine. Markers are moved, flipped, added or
   * removed as needed; each change is done as it is made.
   */
  static Command sync(java.util.Map<String, String> st) {
    Command c = new NullCommand();
    final Map main = Moves.main();
    if (main == null) return c;
    Terrain.load();
    // units that left the map (and the Task Force Display) lose their status
    final java.util.Set<String> here = new java.util.HashSet<>();
    final java.util.Set<Integer> tfBoxes = new java.util.HashSet<>();
    for (List<Integer> b : Terrain.TF_BOXES.values()) tfBoxes.addAll(b);
    for (GamePiece p : Moves.leaves(main)) {
      if (Moves.what(p) != null && (Terrain.onMap(hex(p)) || tfBoxes.contains(hex(p)))) here.add(p.getId());
    }
    if (st.keySet().retainAll(here)) c = c.append(save(st));
    // what is wanted: side|hex -> levels (S first), with the point of a unit there
    final java.util.Map<String, List<String>> want = new LinkedHashMap<>();
    final java.util.Map<String, Point> at = new LinkedHashMap<>();
    final java.util.Map<String, String> surf = new LinkedHashMap<>();
    for (GamePiece p : units()) {
      final String key = Moves.side(p) + "|" + hex(p);
      if (surface(p)) {
        String l = st.getOrDefault(p.getId(), "");
        if (Moves.taskForce(p)) for (GamePiece q : Moves.inGroup(p)) l = max(l, st.getOrDefault(q.getId(), ""));
        if (!l.isEmpty()) { surf.merge(key, l, Detect::max); at.putIfAbsent(key, p.getPosition()); }
      }
      else if (st.containsKey(p.getId())) {
        want.computeIfAbsent(key, k -> new ArrayList<>()).add(st.get(p.getId()));
        at.putIfAbsent(key, p.getPosition());
      }
    }
    for (java.util.Map.Entry<String, String> e : surf.entrySet()) want.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue());
    for (List<String> l : want.values()) l.sort((a, b) -> b.compareTo(a));   // S before L
    // what is there
    final java.util.Map<String, List<GamePiece>> have = new LinkedHashMap<>();
    for (GamePiece q : Moves.leaves(main)) {
      if ("Detect".equals(Moves.name(q)) && Terrain.onMap(hex(q))) have.computeIfAbsent(Moves.side(q) + "|" + hex(q), k -> new ArrayList<>()).add(q);
    }
    final java.util.Map<String, List<GamePiece>> spare = new LinkedHashMap<>();   // side -> markers not needed where they are
    final java.util.Map<String, Integer> short_ = new LinkedHashMap<>();
    for (String key : union(want.keySet(), have.keySet())) {
      final List<String> w = want.getOrDefault(key, Collections.emptyList());
      final List<GamePiece> h = new ArrayList<>(have.getOrDefault(key, Collections.emptyList()));
      h.sort((a, b) -> Boolean.compare(Moves.reversed(b), Moves.reversed(a)));
      final int keep = Math.min(w.size(), h.size());
      for (int i = 0; i < keep; i++) c = c.append(face(h.get(i), w.get(i)));
      for (int i = keep; i < h.size(); i++) spare.computeIfAbsent(key.split("\\|")[0], k -> new ArrayList<>()).add(h.get(i));
      if (w.size() > keep) short_.put(key, keep);
    }
    for (java.util.Map.Entry<String, Integer> e : short_.entrySet()) {
      final String key = e.getKey(), side = key.split("\\|")[0];
      final List<String> w = want.get(key);
      for (int i = e.getValue(); i < w.size(); i++) {
        final List<GamePiece> sp = spare.getOrDefault(side, new ArrayList<>());
        final GamePiece m = sp.isEmpty() ? newMarker(side) : sp.remove(0);
        if (m == null) continue;
        c = c.append(main.placeOrMerge(m, at.get(key)));
        c = c.append(face(m, w.get(i)));
      }
    }
    for (List<GamePiece> sp : spare.values()) {
      for (GamePiece m : sp) {
        final Command r = new RemovePiece(m);
        r.execute();
        c = c.append(r);
      }
    }
    return c;
  }

  private static java.util.Set<String> union(java.util.Set<String> a, java.util.Set<String> b) {
    final java.util.Set<String> u = new java.util.LinkedHashSet<>(a);
    u.addAll(b);
    return u;
  }

  static String max(String a, String b) { return STRAT.equals(a) || STRAT.equals(b) ? STRAT : LOCAL.equals(a) || LOCAL.equals(b) ? LOCAL : ""; }

  private static Command face(GamePiece m, String level) {
    return Moves.reversed(m) == STRAT.equals(level) ? new NullCommand() : m.keyEvent(Moves.FLIP);
  }

  static GamePiece newMarker(String side) { return Tracks.clone("Detect", side); }

  // ------------------------------------------------------------------ the rules' own times

  /** The enemy units whose Detection Zone holds this unit's hex (9.1), as the hex of one of them, or -1. */
  static int watchedFrom(GamePiece u) {
    return new Moves.Detection(Moves.side(u), Moves.what(u)).by(hex(u), hex(u));
  }

  /**
   * The end of an Action Segment (9.3): a side's undetected surface units that end it in a hex with its detected
   * surface units are detected, and a Local marker there becomes Strategic with a Strategic one.
   */
  static Command segmentEnd(List<String> log) {
    final java.util.Map<String, String> st = status();
    final java.util.Map<String, List<GamePiece>> hexes = new LinkedHashMap<>();
    for (GamePiece p : units()) if (surface(p)) hexes.computeIfAbsent(Moves.side(p) + "|" + hex(p), k -> new ArrayList<>()).add(p);
    boolean changed = false;
    for (List<GamePiece> ps : hexes.values()) {
      final List<GamePiece> all = surfaceIn(hex(ps.get(0)), Moves.side(ps.get(0)));
      String top = "";
      for (GamePiece p : all) top = max(top, st.getOrDefault(p.getId(), ""));
      if (top.isEmpty()) continue;
      final List<String> now = new ArrayList<>();
      for (GamePiece p : all) {
        if (top.equals(st.get(p.getId()))) continue;
        st.put(p.getId(), top);
        if (ps.contains(p)) now.add(Moves.name(p));
        changed = true;
      }
      if (!now.isEmpty()) {
        log.add(String.join(", ", now) + " ended the Action Segment with detected surface units in "
                + Terrain.place(Moves.main(), hex(ps.get(0))) + ": " + (now.size() == 1 ? "it is" : "they are") + " detected too, "
                + word(top) + " (9.3).");
      }
    }
    return changed ? save(st).append(sync(st)) : new NullCommand();
  }

  /** The Local Detection Phase (9.2): Local markers on enemy surface units in friendly Detection Zones. */
  static Command localPhase(List<String> log) {
    final java.util.Map<String, String> st = status();
    final Map main = Moves.main();
    boolean changed = false;
    final java.util.Set<Integer> done = new java.util.HashSet<>();
    final List<String> subs = new ArrayList<>();
    for (GamePiece p : units()) {
      if (st.containsKey(p.getId())) continue;
      final int by = watchedFrom(p);
      if (by < 0) continue;
      if (surface(p)) {
        if (!done.add(hex(p) * 2 + ("NATO".equals(Moves.side(p)) ? 0 : 1))) continue;
        final List<String> names = new ArrayList<>();
        for (GamePiece q : surfaceIn(hex(p), Moves.side(p))) {
          if (!st.containsKey(q.getId())) { st.put(q.getId(), LOCAL); if (Terrain.onMap(hex(q))) names.add(Moves.name(q)); }
        }
        changed = true;
        log.add(Moves.side(p) + "'s " + String.join(", ", names) + " in " + Terrain.place(main, hex(p)) + " is in the Detection"
                + " Zone of " + Play.other(Moves.side(p)) + " units in " + Terrain.place(main, by)
                + ": a Local Detection marker (9.2).");
      }
      else subs.add(Moves.side(p) + "'s " + Moves.name(p) + " (in " + Terrain.place(main, hex(p)) + ")");
    }
    if (!subs.isEmpty()) {
      log.add("Submarines in enemy Limited Detection Zones: " + String.join(", ", subs) + ". Each is detected if the"
              + " units exerting those zones have a combined ASW value of 6 or more: select it and click \"Detect it\" on"
              + " the card (9.2).");
    }
    if (!changed && subs.isEmpty()) log.add("No unit is in an enemy Detection Zone without a Detection marker (9.2).");
    return changed ? save(st).append(sync(st)) : new NullCommand();
  }

  /** The Local Detection Removal Phase (9.5): Local markers off, except on units still in enemy Detection Zones. */
  static Command localRemoval(List<String> log) {
    final java.util.Map<String, String> st = status();
    final Map main = Moves.main();
    final List<String> off = new ArrayList<>(), kept = new ArrayList<>(), subs = new ArrayList<>();
    for (GamePiece p : units()) {
      if (!LOCAL.equals(st.get(p.getId()))) continue;
      final boolean watched = watchedFrom(p) >= 0;
      if (surface(p)) {
        if (watched) { kept.add(Moves.name(p)); continue; }
        st.remove(p.getId());
        if (Moves.taskForce(p)) for (GamePiece q : Moves.inGroup(p)) st.remove(q.getId());
        off.add(Moves.name(p));
      }
      else if (watched) subs.add(Moves.name(p) + " (in " + Terrain.place(main, hex(p)) + ")");
      else { st.remove(p.getId()); off.add(Moves.name(p)); }
    }
    log.add(off.isEmpty() ? "No Local Detection marker comes off (9.5)."
            : (off.size() == 1 ? "The Local Detection marker comes off " : "The Local Detection markers come off ")
              + String.join(", ", off) + " (9.5).");
    if (!kept.isEmpty()) log.add(String.join(", ", kept) + " keep" + (kept.size() == 1 ? "s" : "") + " a Local Detection marker: in an"
                                 + " enemy Detection Zone (9.5).");
    if (!subs.isEmpty()) {
      log.add("Submarines in enemy Limited Detection Zones keep their Local markers if the units exerting them have a"
              + " combined ASW value of 6 or more: " + String.join(", ", subs) + ". If not, select it and click \"Remove its"
              + " marker\" on the card (9.5).");
    }
    return off.isEmpty() ? new NullCommand() : save(st).append(sync(st));
  }

  /** The Strategic Detection Removal Phase (9.5): every Strategic marker comes off. */
  static Command strategicRemoval(List<String> log) {
    final java.util.Map<String, String> st = status();
    final List<String> off = new ArrayList<>(), sosus = new ArrayList<>();
    for (GamePiece p : units()) {
      if (!STRAT.equals(st.get(p.getId()))) continue;
      st.remove(p.getId());
      if (Moves.taskForce(p)) for (GamePiece q : Moves.inGroup(p)) st.remove(q.getId());
      off.add(Moves.name(p));
      if (Play.level() == 2 && "Soviet".equals(Moves.side(p)) && Play.SUBMARINE.equals(Moves.what(p))) sosus.add(p.getId());
    }
    st.entrySet().removeIf(e -> STRAT.equals(e.getValue()));   // ships in Groups
    log.add(off.isEmpty() ? "No Strategic Detection marker is on the map (9.5)."
            : "All Strategic Detection markers come off: " + String.join(", ", off) + " (9.5).");
    if (!sosus.isEmpty()) {
      log.add("Advanced Game: a Soviet submarine in or within 3 hexes of a SOSUS hex keeps its Strategic marker (9.5,"
              + " 19.2). For each that does, select it and click \"Keep its Strategic marker\" on the card.");
    }
    return save(st).append(Play.set("Sosus", String.join(",", sosus))).append(sync(st));
  }

  // ------------------------------------------------------------------ the card: detection by clicking units

  /** The units selected on the main map: ships and submarines of one side in one hex, or an empty list. */
  static List<GamePiece> selected() {
    final List<GamePiece> out = new ArrayList<>();
    final KeyBuffer kb = KeyBuffer.getBuffer();
    if (kb == null) return out;
    for (GamePiece p : kb.asList()) {
      for (GamePiece q : p instanceof VASSAL.counters.Stack ? ((VASSAL.counters.Stack) p).asList() : Collections.singletonList(p)) {
        final String w = Moves.what(q);
        if (q.getMap() == Moves.main() && (Play.SURFACE.equals(w) || Play.SUBMARINE.equals(w)) && Terrain.onMap(hex(q))) out.add(q);
      }
    }
    if (out.isEmpty()) return out;
    for (GamePiece q : out) {
      if (hex(q) != hex(out.get(0)) || !Moves.side(q).equals(Moves.side(out.get(0)))) return new ArrayList<>();
    }
    return out;
  }

  private static GamePiece onlySub(List<GamePiece> sel) {
    GamePiece sub = null;
    for (GamePiece p : sel) if (Play.SUBMARINE.equals(Moves.what(p))) { if (sub != null) return null; sub = p; }
    return sub;
  }

  private static boolean anySurface(List<GamePiece> sel) {
    for (GamePiece p : sel) if (surface(p)) return true;
    return false;
  }

  /** A submarine detection roll waiting for its result: {submarine id, air unit id, die}, or null. */
  static String[] pending() {
    final String v = Play.prop("SubTry");
    final String[] f = v.split("\\|", -1);
    return f.length == 3 ? f : null;
  }

  static GamePiece byId(String id) {
    for (Map m : GameModule.getGameModule().getComponentsOf(Map.class)) {
      for (GamePiece p : Moves.leaves(m)) if (id.equals(p.getId())) return p;
    }
    return null;
  }

  /** The detection choices for the units selected now (and a submarine roll's result), by phase. */
  static List<Play.Choice> choices() {
    final List<Play.Choice> out = new ArrayList<>();
    final Play.State s = Play.state();
    if (s.phase < 0) return out;
    final String id = Play.PHASES.get(s.phase).id;
    final String[] p = pending();
    if (p != null && "E".equals(id) && s.step == 3) {
      final GamePiece air = byId(p[1]);
      final String side = air == null ? "" : Moves.side(air);
      out.add(new Play.Choice("It is in a SOSUS hex", side, "subD", ""));
      out.add(new Play.Choice("It is not in a SOSUS hex", side, "subMiss", ""));
      return out;
    }
    final List<GamePiece> sel = selected();
    if (sel.isEmpty()) return out;
    final String enemy = Moves.side(sel.get(0)), friend = Play.other(enemy);
    final GamePiece sub = onlySub(sel);
    if ("E".equals(id) && s.step == 3) {
      if (anySurface(sel)) {
        boolean all = true;
        for (GamePiece q : surfaceIn(hex(sel.get(0)), enemy)) if (!STRAT.equals(level(q))) all = false;
        if (!all && recon(friend, hex(sel.get(0)), false) != null) out.add(new Play.Choice("Detect them (Strategic)", friend, "sdetect", ""));
      }
      else if (sub != null && !STRAT.equals(level(sub)) && !"pack".equals(Terrain.kind(hex(sub)))
               && recon(friend, hex(sub), true) != null) {
        out.add(new Play.Choice("Try to detect it", friend, "stry", ""));
      }
    }
    if (sub != null && ("J".equals(id) || "K".equals(id)) && !detected(sub) && watchedFrom(sub) >= 0) {
      out.add(new Play.Choice("Detect it (ASW 6 or more)", friend, "asw", ""));
    }
    if (sub != null && "L".equals(id) && LOCAL.equals(level(sub)) && watchedFrom(sub) >= 0) {
      out.add(new Play.Choice("Remove its marker (ASW 5 or less)", friend, "aswOff", ""));
    }
    if (sub != null && "Q".equals(id) && java.util.Arrays.asList(Play.prop("Sosus").split(",")).contains(sub.getId()) && !detected(sub)) {
      out.add(new Play.Choice("Keep its Strategic marker (SOSUS)", friend, "sosus", ""));
    }
    return out;
  }

  /** A friendly air unit on a Reconnaissance mission in the zone of this hex that may detect (9.2), or null. */
  static GamePiece recon(String side, int hex, boolean sub) {
    final String zone = Terrain.zone(Moves.main(), hex);
    for (Map m : Strat.displays()) {
      if (!side.equals(Strat.displaySide(m))) continue;
      for (java.util.Map.Entry<GamePiece, String[]> e : Strat.onDisplay(m).entrySet()) {
        if (!zone.equals(e.getValue()[0]) || !Strat.RECON.equals(e.getValue()[1])) continue;
        final GamePiece a = e.getKey();
        if (sub && !mayTrySub(a)) continue;
        return a;
      }
    }
    return null;
  }

  /** 9.2: INT and ATK units on Reconnaissance missions, and the Soviet Tu-16D and Tu-95D, never try for submarines. */
  static boolean mayTrySub(GamePiece a) {
    final String t = Moves.type(a), n = Moves.name(a);
    return !"INT".equals(t) && !"ATK".equals(t) && !n.endsWith("T16-D") && !n.endsWith("T95-D");
  }

  private static final Random DIE = new Random();
  /** For the tests: the next detection rolls. */
  static final java.util.Deque<Integer> rigged = new java.util.ArrayDeque<>();

  /** Runs a detection choice; returns the command (done as made), with the log lines added. */
  static Command run(String action, List<String> log) {
    final Map main = Moves.main();
    final List<GamePiece> sel = selected();
    switch (action) {
    case "sdetect": {
      final String enemy = Moves.side(sel.get(0)), friend = Play.other(enemy);
      final int h = hex(sel.get(0));
      final GamePiece air = recon(friend, h, false);
      final List<String> names = new ArrayList<>();
      for (GamePiece q : surfaceIn(h, enemy)) if (Terrain.onMap(hex(q))) names.add(Moves.name(q));
      log.add(friend + "'s " + Moves.name(air) + " on Reconnaissance in the " + Terrain.zone(main, h) + " detects " + enemy
              + "'s " + String.join(", ", names) + " in " + Terrain.place(main, h) + ": a Strategic Detection marker (9.2).");
      return mark(sel, STRAT).append(Strat.home(air, log));
    }
    case "stry": {
      final GamePiece sub = onlySub(sel);
      final String friend = Play.other(Moves.side(sub));
      final GamePiece air = recon(friend, hex(sub), true);
      final int roll = rigged.isEmpty() ? DIE.nextInt(10) : rigged.poll();
      log.add(friend + "'s " + Moves.name(air) + " on Reconnaissance in the " + Terrain.zone(main, hex(sub)) + " tries to detect "
              + Moves.side(sub) + "'s " + Moves.name(sub) + " in " + Terrain.place(main, hex(sub))
              + ": the die rolls " + roll + " on the Submarine Detection Table, column " + column(sub) + " (9.2).");
      if (sosusMatters(sub)) return Play.set("SubTry", sub.getId() + "|" + air.getId() + "|" + roll);
      return result(sub, air, roll, log);
    }
    case "subD":
    case "subMiss": {
      final String[] p = pending();
      final GamePiece sub = byId(p[0]), air = byId(p[1]);
      Command c = Play.set("SubTry", "");
      if (sub == null) return air == null ? c : c.append(Strat.home(air, log));
      final int roll = Integer.parseInt(p[2]) - ("subD".equals(action) ? 2 : 0);
      if ("subD".equals(action)) log.add(Moves.name(sub) + " is in a SOSUS hex: 2 off the roll, " + roll + " (19.2).");
      else log.add(Moves.name(sub) + " is not in a SOSUS hex: the roll stays " + roll + ".");
      return c.append(result(sub, air, roll, log));
    }
    case "asw": {
      final GamePiece sub = onlySub(sel);
      log.add(Moves.name(sub) + " in " + Terrain.place(main, hex(sub)) + " is in the Limited Detection Zone of "
              + Play.other(Moves.side(sub)) + " units with a combined ASW value of 6 or more: a Local Detection marker (9.2).");
      return mark(Collections.singletonList(sub), LOCAL);
    }
    case "aswOff": {
      final GamePiece sub = onlySub(sel);
      log.add("The " + Play.other(Moves.side(sub)) + " units round " + Moves.name(sub) + " have a combined ASW value of 5 or"
              + " less: its Local Detection marker comes off (9.5).");
      return clear(Collections.singletonList(sub), LOCAL);
    }
    case "sosus": {
      final GamePiece sub = onlySub(sel);
      log.add(Moves.name(sub) + " is in or within 3 hexes of a SOSUS hex: it keeps its Strategic Detection marker (9.5, 19.2).");
      return mark(Collections.singletonList(sub), STRAT);
    }
    default:
      return new NullCommand();
    }
  }

  /**
   * The Submarine Detection Table of the 2nd Fleet player chart card (9.2): the highest roll that detects, by column
   * (NATO SS 2, NATO SN 4, Soviet SS 3, Soviet SN 5, Noisy Soviet SN 7, Soviet SB 6); a higher roll is "-".
   */
  static String column(GamePiece sub) {
    final String t = Moves.type(sub);
    if (!"Soviet".equals(Moves.side(sub))) return "NATO " + t;
    Terrain.load();
    return "SN".equals(t) && Terrain.NOISY.contains(Moves.name(sub)) ? "Noisy Soviet SN" : "Soviet " + t;
  }

  static int detectsUpTo(String column) {
    switch (column) {
    case "NATO SS": return 2;
    case "NATO SN": return 4;
    case "Soviet SS": return 3;
    case "Soviet SN": return 5;
    case "Noisy Soviet SN": return 7;
    case "Soviet SB": return 6;
    default: return 4;
    }
  }

  /** In the Advanced Game a Soviet submarine in a SOSUS hex has 2 off the roll (19.2): the player says if it is in one. */
  static boolean sosusMatters(GamePiece sub) { return Play.level() >= 2 && "Soviet".equals(Moves.side(sub)); }

  /** The table's result for this (modified) roll: a Strategic marker on D; the air unit goes home either way (9.2). */
  static Command result(GamePiece sub, GamePiece air, int roll, List<String> log) {
    Command c = new NullCommand();
    if (roll <= detectsUpTo(column(sub))) {
      log.add("D: " + Moves.name(sub) + " is detected, a Strategic Detection marker (9.2).");
      c = mark(Collections.singletonList(sub), STRAT);
    }
    else log.add("-: " + Moves.name(sub) + " is not detected; another Reconnaissance unit may try (9.2).");
    return air == null ? c : c.append(Strat.home(air, log));
  }

  /** A line for the card about the selection in the Strategic Detection Segment, or null. */
  static String hint() {
    final String[] p = pending();
    if (p != null) {
      final GamePiece sub = byId(p[0]);
      return "Submarine Detection Table: " + (sub == null ? "the submarine" : Moves.name(sub) + ", column " + column(sub))
             + ", die " + p[2] + ". A Soviet submarine in a SOSUS hex has 2 off the roll (19.2): is it in one?";
    }
    return null;
  }

  static PieceSlot slot(String name, String side) {
    for (PieceSlot s : GameModule.getGameModule().getAllDescendantComponentsOf(PieceSlot.class)) {
      if (name.equals(s.getConfigureName()) && (side == null || side.isEmpty() || side.equals(String.valueOf(s.getPiece().getProperty("Side"))))) return s;
    }
    return null;
  }

  static GamePiece cloneOf(PieceSlot s) { return s == null ? null : PieceCloner.getInstance().clonePiece(s.getPiece()); }
}
