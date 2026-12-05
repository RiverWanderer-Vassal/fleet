package fleet;

import VASSAL.build.module.Map;
import VASSAL.build.module.map.PieceMover;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;
import VASSAL.counters.DragBuffer;
import VASSAL.counters.GamePiece;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

/**
 * Vassal's piece mover on the main map and the Strategic Air Displays, followed by the rules for strategic missions
 * ({@link Strat}, 7.0) and for movement ({@link Moves}, rule 5.0): a move that breaks
 * a rule is put back at once, with the reason on the map's card and in the chat.
 */
public class RulesMover extends PieceMover {
  @Override
  public Command movePieces(Map map, Point p) {
    final List<GamePiece> dragged = new ArrayList<>(DragBuffer.getBuffer().asList());
    final List<Moves.From> from = Moves.before(dragged);
    final Command c = super.movePieces(map, p);
    if (c == null || c.isNull()) return c;
    final Command air = Strat.check(from, c, map);           // the Strategic Air Displays (7.1, 7.5)
    final Command checked = air == null ? null : Moves.after(from, air, map);
    if (checked != null) return checked;
    final Command undo = c.getUndoCommand();
    if (undo != null) undo.execute();
    map.repaint();
    return new NullCommand();
  }
}
