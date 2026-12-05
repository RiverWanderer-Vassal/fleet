package fleet;

import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.command.RemovePiece;
import VASSAL.counters.GamePiece;

import java.awt.Point;

/**
 * The map's tracks kept up to date by the module: the Game Turn marker on the Game Turn Track (3.0, Game Turn
 * Indication; 28.3 step 7), the Armistice marker in the Start box of the Armistice Track at the start of an Advanced
 * Game (28.3), and each side's Action Segment markers on the Actions track (4.5): a player's marker for the unit type
 * he activated or passed with goes on the track when he finishes, and all come off at the end of the Action Phase.
 * The Actions track has six boxes: the 1st Action Segment's first and second player in boxes 1 and 2, the 2nd's in
 * 3 and 4, the 3rd's in 5 and 6.
 */
final class Tracks {
  private Tracks() { }

  /** The centre of a track box, by the start of its name ("Game Turn 4 (", "Actions: 3"), or null. */
  static Point box(String prefix) {
    Terrain.load();
    for (java.util.Map.Entry<String, Integer> e : Terrain.TRACKS.entrySet()) {
      if (e.getKey().startsWith(prefix)) return Terrain.centre(e.getValue());
    }
    return null;
  }

  static GamePiece clone(String name, String side) { return Detect.cloneOf(Detect.slot(name, side)); }

  /** A marker on the main map by name (and side), or null. */
  static GamePiece find(String name, String side) {
    for (GamePiece p : Moves.leaves(Moves.main())) {
      if (name.equals(Moves.name(p)) && (side == null || side.equals(Moves.side(p)))) return p;
    }
    return null;
  }

  /** The marker to this box: moved if it is on the map, new from the palette if not. */
  static Command put(String name, String side, Point to) {
    final Map main = Moves.main();
    if (main == null || to == null) return new NullCommand();
    GamePiece m = find(name, side);
    if (m != null && to.equals(m.getPosition())) return new NullCommand();
    if (m == null) m = clone(name, side);
    return m == null ? new NullCommand() : main.placeOrMerge(m, to);
  }

  static Command gameTurn(int turn, java.util.List<String> log) {
    final Command c = put("Game Turn", "", box("Game Turn " + turn + " ("));
    if (!c.isNull()) log.add("The Game Turn marker goes to Game Turn " + turn + " on the Game Turn Track.");
    return c;
  }

  static Command armistice(java.util.List<String> log) {
    if (Play.level() < 2 || find("Armistice", null) != null) return new NullCommand();
    final Command c = put("Armistice", "", box("Armistice Track: Start"));
    if (!c.isNull()) log.add("The Armistice marker goes in the Start box of the Armistice Track (28.3).");
    return c;
  }

  static String marker(String type) {
    return Play.SURFACE.equals(type) ? "Surf Phase" : Play.SUBMARINE.equals(type) ? "Sub Phase" : "Air Phase";
  }

  /** A side's Action Segment marker for this type on the Actions track (4.5). */
  static Command action(String side, String type, int segment, boolean first, java.util.List<String> log) {
    final int n = 2 * (segment - 1) + (first ? 1 : 2);
    final Command c = put(marker(type), side, box("Actions: " + n));
    if (!c.isNull()) log.add(side + "'s " + Play.typeWord(type) + " Action Segment marker goes in box " + n + " of the Actions track (4.5).");
    return c;
  }

  /** The end of the Action Phase: the Action Segment markers come off the track (4.5). */
  static Command clearActions(java.util.List<String> log) {
    Command c = new NullCommand();
    boolean any = false;
    for (GamePiece p : Moves.leaves(Moves.main())) {
      final String n = Moves.name(p);
      if (!"Surf Phase".equals(n) && !"Sub Phase".equals(n) && !"Air Phase".equals(n)) continue;
      final Command r = new RemovePiece(p);
      r.execute();
      c = c.append(r);
      any = true;
    }
    if (any) log.add("The Action Segment markers come off the Actions track (4.5).");
    return c;
  }
}
