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
    final String[] before = Steps.snapshot();
    final Command c = super.movePieces(map, p);
    if (c == null || c.isNull()) return c;
    final Command air = Strat.check(from, c, map);           // the Strategic Air Displays (7.1, 7.5)
    final Command checked = air == null ? null : Moves.after(from, air, map);
    if (checked != null && Strat.allocSide != null && SealedAir.hiding(Strat.allocSide)) {
      // assigned in secret (7.1): the move stays on this computer until the side seals (fleet.SealedAir)
      Steps.clear();
      Play.changed();
      return new NullCommand();
    }
    if (checked != null) {   // a step for Undo and Redo (core-rules "Undo and Redo")
      final Command step = checked.append(Steps.mark());
      Steps.record(step, before, false, Moves.lastLog);
      return step;
    }
    final Command undo = quietUndo(c);   // no "UNDO:" line in the chat for the move's report (Mark, 2026-12-05)
    if (undo != null) undo.execute();
    map.repaint();
    return new NullCommand();
  }

  /**
   * The command's undo without its chat lines (their undo would print "UNDO: ..." in the chat): each part's own undo,
   * last part first, leaving the command itself as it is (it may be in the game's log).
   */
  static Command quietUndo(Command c) {
    final List<Command> parts = new ArrayList<>();
    flatten(c, parts);
    Command u = new NullCommand();
    for (int i = parts.size() - 1; i >= 0; i--) {
      final Command one = own(parts.get(i));
      if (one != null) u = u.append(one);
    }
    return u;
  }

  private static void flatten(Command c, List<Command> out) {
    out.add(c);
    for (Command s : c.getSubCommands()) flatten(s, out);
  }

  /** A part's own undo, without its sub-commands' (Command.myUndoCommand); none for a chat line. */
  private static Command own(Command c) {
    if (c instanceof VASSAL.build.module.Chatter.DisplayText || c.isNull()) return null;
    try {
      final java.lang.reflect.Method m = Command.class.getDeclaredMethod("myUndoCommand");
      m.setAccessible(true);
      return (Command) m.invoke(c);
    }
    catch (ReflectiveOperationException e) { return null; }
  }
}
