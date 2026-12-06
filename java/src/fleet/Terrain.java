package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.build.module.map.boardPicker.Board;

import java.awt.Point;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The map for movement (rule 5.0): each hex's terrain, the hexsides that are all land, the bases (5.5) and the
 * Norwegian coastal hexes (5.2), read from movement.txt in the module (made by build.py from src/terrain.json, which
 * src/mapdata/terrain.py reads off the map pictures), for the base map and for the map with the Biscay Zone; and each
 * unit's Movement Allowance as printed on its counter, front and reverse (src/movement.json).
 *
 * <p>Hexes are internal (column, row), the map's flat-topped columns with odd columns half a hex lower; a hex's
 * printed number is for the code and Mark only, never for player text (places are named by base or sea zone).
 */
public final class Terrain {
  private Terrain() { }

  static final int X0 = 64, DX = 96, DY = 109;

  /** One map's movement data. */
  static final class Data {
    final java.util.Map<Integer, String> kind = new HashMap<>();   // hex key -> sea, coast, fiord, land, pack
    final Set<Integer> drift = new HashSet<>(), walls = new HashSet<>(), norway = new HashSet<>(), detectCoast = new HashSet<>();
    final java.util.Map<Integer, String[]> bases = new HashMap<>();  // hex key -> {kind, side, name}
  }

  private static Data base, french;
  static final java.util.Map<String, int[]> MA = new HashMap<>();             // unit name -> {front, reverse (-1 none)}
  /** Unit name -> {front, back (null if none)} of {Movement Allowance, SSM, SSM range, Bombing, Anti-Air, ASW}; -1 = N (2.3). */
  static final java.util.Map<String, int[][]> COMBAT = new HashMap<>();
  /** The Soviet SN units printing the Noisy Submarine Indication (2.3, 9.2). */
  static final java.util.Set<String> NOISY = new java.util.HashSet<>();
  static final java.util.Map<String, Integer> TRACKS = new java.util.LinkedHashMap<>(); // track box name -> its hex
  static final java.util.Map<String, List<Integer>> TF_BOXES = new HashMap<>(); // "NATO 3" -> its display boxes
  /** "NATO|base" -> the Strategic Air Display's boxes: {zone, box, Rectangle} (7.1, 7.5). */
  static final java.util.Map<String, List<Object[]>> SAD_BOXES = new HashMap<>();
  /** "base" or "french" -> the zones next to each other (the Strategic Air Display's "1 Zone" boxes). */
  static final java.util.Map<String, List<String[]>> ZONE_LINKS = new HashMap<>();

  static int key(int c, int r) { return c * 1000 + r; }
  static int col(int key) { return key / 1000; }
  static int row(int key) { return key % 1000; }
  private static int wall(int a, int b) { return Math.min(a, b) * 100000 + Math.max(a, b) % 100000; }

  static synchronized void load() {
    if (base != null) return;
    base = new Data();
    french = new Data();
    try (InputStream in = GameModule.getGameModule().getDataArchive().getInputStream("movement.txt");
         BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      String line;
      Data d = base;
      while ((line = r.readLine()) != null) {
        final String[] f = line.split("\t", -1);
        switch (f[0]) {
        case "MAP": d = "french".equals(f[1]) ? french : base; break;
        case "H": {
          final int k = key(Integer.parseInt(f[1]), Integer.parseInt(f[2]));
          d.kind.put(k, f[3]);
          if (f.length > 4 && f[4].contains("d")) d.drift.add(k);
          break;
        }
        case "W":
          d.walls.add(wall(key(Integer.parseInt(f[1]), Integer.parseInt(f[2])), key(Integer.parseInt(f[3]), Integer.parseInt(f[4]))));
          break;
        case "B": d.bases.put(key(Integer.parseInt(f[1]), Integer.parseInt(f[2])), new String[] {f[3], f[4], f[5]}); break;
        case "N": d.norway.add(key(Integer.parseInt(f[1]), Integer.parseInt(f[2]))); break;
        case "D": d.detectCoast.add(key(Integer.parseInt(f[1]), Integer.parseInt(f[2]))); break;
        case "U": MA.put(f[1], new int[] {Integer.parseInt(f[2]), "-".equals(f[3]) ? -1 : Integer.parseInt(f[3])}); break;
        case "S": SAD_BOXES.computeIfAbsent(f[1] + "|" + f[2], x -> new ArrayList<>())
                    .add(new Object[] {f[3], f[4], new java.awt.Rectangle(Integer.parseInt(f[5]), Integer.parseInt(f[6]),
                                                                        Integer.parseInt(f[7]), Integer.parseInt(f[8]))});
                  break;
        case "Z": ZONE_LINKS.computeIfAbsent(f[1], x -> new ArrayList<>()).add(new String[] {f[2], f[3]}); break;
        case "T": TF_BOXES.computeIfAbsent(f[1] + " " + f[2], x -> new ArrayList<>())
                    .add(key(Integer.parseInt(f[3]), Integer.parseInt(f[4]))); break;
        case "C": {
          final int[] v = new int[f.length - 3];
          for (int i = 3; i < f.length; i++) v[i - 3] = "-".equals(f[i]) ? -1 : Integer.parseInt(f[i]);
          COMBAT.computeIfAbsent(f[1], x -> new int[2][])["front".equals(f[2]) ? 0 : 1] = v;
          break;
        }
        case "Y": NOISY.add(f[1]); break;
        case "K": TRACKS.put(f[1], key(Integer.parseInt(f[2]), Integer.parseInt(f[3]))); break;
        default: break;
        }
      }
    }
    catch (Exception e) {
      base = new Data();
      french = new Data();
    }
  }

  /** The data of the board now on the main map (the base map or the map with the Biscay Zone). */
  static Data data() {
    load();
    return isFrench() ? french : base;
  }

  /** Is this game played with "Bringing in the French" (the board with the Biscay Zone)? */
  static boolean isFrench() {
    final Map m = Moves.main();
    if (m != null) {
      for (Board b : m.getBoards()) if (b.getName() != null && b.getName().endsWith(" with the Biscay Zone")) return true;
    }
    return false;
  }

  // ------------------------------------------------------------------ hex geometry

  /** The hex key of a map point: the hex whose centre is nearest (checked in the nearest column and both beside it,
   * since near a column's edge the next column's hex can be the nearer one). */
  static int hexAt(Point p) {
    final int c0 = Math.round((p.x - X0) / (float) DX);
    int best = -1;
    double d = Double.MAX_VALUE;
    for (int c = Math.max(0, c0 - 1); c <= c0 + 1; c++) {
      final double y0 = c % 2 == 1 ? DY / 2.0 : 0;
      final int r = Math.max(0, (int) Math.round((p.y - y0) / DY));
      final double dx = X0 + c * DX - p.x, dy = r * DY + y0 - p.y, e = dx * dx + dy * dy;
      if (e < d) { d = e; best = key(c, r); }
    }
    return best;
  }

  static Point centre(int k) {
    final int c = col(k), r = row(k);
    return new Point(X0 + c * DX, (int) Math.round(r * DY + (c % 2 == 1 ? DY / 2.0 : 0)));
  }

  static int[] neighbours(int k) {
    final int c = col(k), r = row(k), odd = c % 2;
    final int[] out = new int[6];
    final int[][] d = {{0, -1}, {0, 1}, {-1, -1 + odd}, {-1, odd}, {1, -1 + odd}, {1, odd}};
    for (int i = 0; i < 6; i++) out[i] = c + d[i][0] < 0 || r + d[i][1] < 0 ? -1 : key(c + d[i][0], r + d[i][1]);
    return out;
  }

  /** Hexes between two hexes (cube distance; odd columns lower). */
  static int distance(int a, int b) {
    final int ac = col(a), ar = row(a), bc = col(b), br = row(b);
    final int az = ar - (ac - (ac & 1)) / 2, bz = br - (bc - (bc & 1)) / 2;
    final int ax = ac, ay = -ac - az, bx = bc, by = -bc - bz;
    return Math.max(Math.abs(ax - bx), Math.max(Math.abs(ay - by), Math.abs(az - bz)));
  }

  static String kind(int k) { return data().kind.get(k); }
  static boolean onMap(int k) { return data().kind.containsKey(k); }
  static boolean drift(int k) { return data().drift.contains(k); }
  static String[] base(int k) { return data().bases.get(k); }
  static boolean wallBetween(int a, int b) { return data().walls.contains(wall(a, b)); }

  /** The hexes within n of a Norwegian coastal hex (5.2: Norwegian surface units never go further than six). */
  static boolean nearNorway(int k, int n) {
    for (int h : data().norway) if (distance(h, k) <= n) return true;
    return false;
  }

  /**
   * A coastal hex of Great Britain or Norway, not one made up only of islands, nor Spitsbergen (9.2: a Soviet surface
   * unit entering one is detected).
   */
  static boolean detectCoast(int k) { return data().detectCoast.contains(k); }

  /** A friendly airfield for this side (5.4, 5.5: NATO air units may use any NATO airfield; never a landing strip). */
  static boolean friendlyAirfield(int k, String side) {
    final String[] b = base(k);
    return b != null && "airfield".equals(b[0]) && side.equals(b[1]);
  }

  /** An enemy base of any kind (5.2, 5.5: units pass through but never end there). */
  static boolean enemyBase(int k, String side) {
    final String[] b = base(k);
    return b != null && !side.equals(b[1]);
  }

  // ------------------------------------------------------------------ paths

  /** How a unit type moves: the terrain it may enter, and where it must stop. */
  static final class Mover {
    String what = Play.SURFACE;   // Surface, Submarine or Air
    boolean packIce;              // SN and SB (5.3)
    boolean norwegian;            // Norwegian surface units (5.2)

    /** May enter hex b from hex a (terrain, the map's edge and all-land hexsides; air units go anywhere on the map). */
    String barrier(int a, int b) {
      final String k = kind(b);
      if (k == null) return "no unit can leave the map (5.0)";
      if (Play.AIR.equals(what)) return null;
      if ("land".equals(k)) return "ships and submarines never enter land hexes (5.2)";
      if ("pack".equals(k) && !(Play.SUBMARINE.equals(what) && packIce)) {
        return Play.SUBMARINE.equals(what) ? "diesel submarines (SS) never enter pack ice (5.3)"
                                           : "surface units never enter pack ice (5.2)";
      }
      if (wallBetween(a, b)) return "no ship or submarine crosses a hexside that is all land (5.2)";
      if (norwegian && !nearNorway(b, 6)) return "Norwegian surface units never go more than six hexes from Norway's coast (5.2)";
      return null;
    }

    /** Must stop on entering hex b (fiords, 5.2 and 5.3; pack ice for submarines, 5.3). */
    boolean stops(int b) {
      if (Play.AIR.equals(what)) return false;
      final String k = kind(b);
      return "fiord".equals(k) || "pack".equals(k);
    }
  }

  /** The hexes reachable from hex `from` in at most `ma` hexes, each with its distance (breadth first). */
  static java.util.Map<Integer, Integer> reach(int from, int ma, Mover m) { return reach(from, ma, m, null); }

  /** As {@link #reach(int, int, Mover)}, never taking a step from a hex to the next that `blocked` refuses. */
  static java.util.Map<Integer, Integer> reach(int from, int ma, Mover m, java.util.function.BiPredicate<Integer, Integer> blocked) {
    final java.util.Map<Integer, Integer> d = new HashMap<>();
    d.put(from, 0);
    final Deque<Integer> q = new ArrayDeque<>();
    q.add(from);
    while (!q.isEmpty()) {
      final int h = q.poll();
      final int dh = d.get(h);
      if (dh >= ma || (h != from && m.stops(h))) continue;
      for (int n : neighbours(h)) {
        if (n < 0 || d.containsKey(n) || m.barrier(h, n) != null || (blocked != null && blocked.test(h, n))) continue;
        d.put(n, dh + 1);
        q.add(n);
      }
    }
    return d;
  }

  /** Why hex `to` is out of reach (the first barrier met next to it, or the distance), for the refusal. */
  static String whyNot(int from, int to, int ma, Mover m) {
    final java.util.Map<Integer, Integer> any = reach(from, 999, m);
    if (!any.containsKey(to)) {
      for (int n : neighbours(to)) {
        if (n >= 0 && any.containsKey(n)) { final String b = m.barrier(n, to); if (b != null) return b; }
      }
      final String b = m.barrier(from, to);
      return b != null ? b : "there is no way there by sea (5.2)";
    }
    final int d = any.get(to);
    return "it is " + d + (d == 1 ? " hex" : " hexes") + " away by sea; the Movement Allowance left is " + ma + " (5.1)";
  }

  // ------------------------------------------------------------------ names of places, for the players

  /** A place by name: a base, the sea next to a base, or the sea zone (no hex numbers in player text). */
  static String place(Map m, int k) {
    final String[] b = base(k);
    if (b != null) return b[2];
    for (int n : neighbours(k)) {
      final String[] nb = n < 0 ? null : base(n);
      if (nb != null) return ("sea".equals(kind(k)) ? "the sea" : "the coast") + " next to " + nb[2];
    }
    return "the " + zone(m, k);
  }

  static String zone(Map m, int k) {
    final String z = m == null ? null : m.locationName(centre(k));
    return z == null || z.isEmpty() ? "open sea" : z;
  }
}
