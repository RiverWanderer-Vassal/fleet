package fleet;

import VASSAL.command.Command;
import VASSAL.command.NullCommand;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import vbase.fair.FairPlay;

/**
 * Every die the module rolls (the rule book's one ten-sided die, read 0 to 9: rule 2.1), through Fair Play (core-rules
 * "Fair Play dice", vbase.fair; Mark, 2026-12-09): in a game between people on different computers each roll comes
 * from the Fair Play service, signed and checked by the other computers; solo and hot-seat roll here. The step that
 * rolled sends the rolls' commands before its own ({@link #take}) and is a reveal for Undo (never taken back in a
 * two-player game). The tests' rigged rolls come first.
 */
final class Dice {
  private Dice() { }

  private static Command pending = new NullCommand();
  private static final List<String> notes = new ArrayList<>();

  /** A new step: no rolls yet. */
  static void begin() {
    pending = new NullCommand();
    notes.clear();
  }

  /**
   * One ten-sided die, 0 to 9 (2.1).
   *
   * @param what   what the roll is for, in the players' words (public: it goes to the service and the log)
   * @param rigged the tests' next rolls, used first
   */
  static int d10(String what, Deque<Integer> rigged) {
    if (rigged != null && !rigged.isEmpty()) return rigged.poll();
    final FairPlay.Roll r = FairPlay.roll(what + ", Game Turn " + Play.state().turn, 1, 10);
    pending = pending.append(r.command);
    if (r.note != null && !r.note.isEmpty()) notes.add(what + ": " + r.note);
    return r.faces[0] - 1;   // the service's faces are 1 to 10; the rule book's die reads 0 to 9
  }

  /** The step's rolls: their commands (send them before the step's own) and their notes added to its log. */
  static Command take(List<String> log) {
    final Command c = pending;
    if (log != null) for (String n : notes) log.add(n + ".");
    begin();
    return c;
  }
}
