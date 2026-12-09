package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.command.Command;
import VASSAL.command.NullCommand;

import java.awt.Dialog;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import javax.swing.JToolBar;
import javax.swing.SwingUtilities;

import vbase.undo.Texts;
import vbase.undo.Undo;
import vbase.undo.UndoRedo;
import vbase.undo.VassalSteps;

/**
 * Undo and Redo, the standard of every module (core-rules "Undo and Redo"; vassal-base docs/undo.md; Mark,
 * 2026-12-09: "undo and redo follow the core rules established by ccue, including buttons"). The card's Back is Undo.
 * <p>
 * Every step the rules make (a choice on the card, a move or a placement on a map) is recorded here after it is made:
 * its command, the game's properties before and after it ({@link Play#KEPT}), whose step it was and whether it rolled a
 * die. Undo takes back this player's own steps, one at a time, never past a step that rolled a die or was the other
 * side's ({@link Undo#limit}); solitaire and one player holding both sides: no limit. An undo writes nothing to the chat.
 * Redo puts back the undone steps exactly as they were played, until a new step. Vassal's own Undo button uses this
 * Undo, and Vassal's undo key is blocked.
 * <p>
 * Every computer keeps its own record, so a shared step number ({@code StepNo}, set by every step and put back by its
 * undo) says whether anything happened since this player's last step: another player's step, or a step the module
 * does not record (the Advanced Game's set-up, the Logistics option), which ends what can be undone ({@link #barrier}).
 */
final class Steps implements UndoRedo.Host {
  private Steps() { }

  static final Steps STEPS = new Steps();
  static final String NO = "StepNo";

  private static final class Step {
    final Command done; final String[] before, after; final String side; final boolean rolled; final String label; final int no;
    Step(Command done, String[] before, String[] after, String side, boolean rolled, String label, int no) {
      this.done = done; this.before = before; this.after = after; this.side = side; this.rolled = rolled; this.label = label; this.no = no;
    }
  }

  private final List<Step> steps = new ArrayList<>();
  private final Deque<Step> undone = new ArrayDeque<>();
  private UndoRedo buttons;
  /** For the tests: the side to undo as ("" solitaire), or null for this computer's own. */
  static String meForTests;

  // ------------------------------------------------------------------ recording

  /** The game's properties now, to record before a step. */
  static String[] snapshot() {
    final String[] v = new String[Play.KEPT.length];
    for (int i = 0; i < v.length; i++) v[i] = Play.prop(Play.KEPT[i]);
    return v;
  }

  /** The next step number, set now: append it to the step's command before it is sent. */
  static Command mark() {
    return Play.set(NO, String.valueOf(number() + 1));
  }

  /** A step that isn't recorded: nothing before it can be undone (append it to that step's command). */
  static Command barrier() {
    STEPS.steps.clear();
    STEPS.undone.clear();
    final Command c = mark();
    STEPS.changed();
    return c;
  }

  /**
   * A step just made, with {@link #mark()} in its command (made and sent, or about to be sent by Vassal's mover).
   *
   * @param before the properties before it ({@link #snapshot()})
   * @param rolled it rolled a die (or otherwise showed what was hidden): no Undo goes past it in a two-player game
   * @param label  what it did, as the log says it (Undo's hover)
   */
  static void record(Command done, String[] before, boolean rolled, String label) {
    if (done == null || done.isNull()) return;
    final String side = meForTests != null ? meForTests : Play.mySide();
    STEPS.steps.add(new Step(done, before, snapshot(), "NATO".equals(side) || "Soviet".equals(side) ? side : null, rolled,
                             label == null ? "" : label.split("\n")[0], number()));
    STEPS.undone.clear();
    blockVassalUndo();
    STEPS.changed();
  }

  /** A new or loaded game: nothing to undo or redo. */
  static void clear() {
    STEPS.steps.clear();
    STEPS.undone.clear();
    STEPS.changed();
  }

  static int number() {
    try { return Integer.parseInt(Play.prop(NO)); } catch (NumberFormatException e) { return 0; }
  }

  // ------------------------------------------------------------------ the rules

  /** The side this player undoes as, or null when there is no limit (solitaire, one player holding both sides). */
  static String me() {
    final String s = meForTests != null ? meForTests : Play.mySide();
    if (!"NATO".equals(s) && !"Soviet".equals(s)) return null;
    return Play.heldBy("NATO".equals(s) ? "Soviet" : "NATO") == null && meForTests == null ? null : s;
  }

  static boolean watching() {
    final String s = meForTests != null ? meForTests : Play.mySide();
    return !s.isEmpty() && !"Solitaire".equals(s) && !"NATO".equals(s) && !"Soviet".equals(s);
  }

  /** Nothing has happened since this player's last recorded step. */
  private boolean current() {
    return !steps.isEmpty() && steps.get(steps.size() - 1).no == number();
  }

  private int size() { return steps.size() + 1; }   // Undo counts the start as step 0
  private boolean rolled(int i) { return i >= 1 && steps.get(i - 1).rolled; }
  private String sideOf(int i) { return i >= 1 ? steps.get(i - 1).side : null; }

  @Override public boolean canUndo() {
    if (watching() || !current()) return false;
    final String me = me();
    return Undo.canUndo(size(), this::rolled, i -> me == null ? null : sideOf(i), me);
  }

  @Override public String undoWhyNot() {
    if (watching()) return Texts.EN.t("ui.undo.watching");
    if (steps.isEmpty()) return null;
    if (!current()) return Texts.EN.t("ui.undo.ownOnly");
    final String me = me();
    final String k = Undo.refusal(false, false, false, false, size(), this::rolled, i -> me == null ? null : sideOf(i), me);
    return k == null || k.isEmpty() ? null : Texts.EN.t(k);
  }

  @Override public void requestUndo() {
    if (!canUndo()) return;
    final Step s = steps.remove(steps.size() - 1);
    // the step's own undo without its chat lines: an undo is never logged (Mark, 2026-12-05 and 2026-12-09)
    Command u = VassalSteps.quietUndo(s.done);
    u.execute();
    for (int i = 0; i < Play.KEPT.length; i++) u = u.append(Play.set(Play.KEPT[i], s.before[i]));
    GameModule.getGameModule().sendAndLog(u);
    undone.push(s);
    after("");
  }

  @Override public boolean canRedo() {
    return !undone.isEmpty() && !watching() && number() == undone.peek().no - 1;
  }

  @Override public int redoSteps() { return canRedo() ? undone.size() : 0; }

  @Override public void requestRedo() {
    if (!canRedo()) return;
    final Step s = undone.pop();
    s.done.execute();   // exactly as it was played, with its results
    Command c = s.done;
    for (int i = 0; i < Play.KEPT.length; i++) c = c.append(Play.set(Play.KEPT[i], s.after[i]));
    GameModule.getGameModule().sendAndLog(c);
    steps.add(s);
    after(s.label);
  }

  private void after(String log) {
    Moves.lastRefusal = "";
    Play.lastLog = log;
    Play.changed();
    changed();
  }

  /** Back on the card: Undo. */
  static boolean back() {
    if (!STEPS.canUndo()) return false;
    STEPS.requestUndo();
    return true;
  }

  static boolean canBack() { return STEPS.canUndo(); }

  // ------------------------------------------------------------------ the buttons and keys

  private void changed() {
    if (vassalUndo != null) vassalUndo.setEnabled(canUndo());
    if (buttons == null) return;
    final Runnable r = () -> buttons.refresh(size(), steps.isEmpty() ? null : steps.get(steps.size() - 1).label);
    if (SwingUtilities.isEventDispatchThread()) r.run(); else SwingUtilities.invokeLater(r);
  }

  /**
   * The Undo and Redo pair on the main map's toolbar, their keys, and Vassal's own Undo button: once, when the first
   * game starts (the maps and toolbars are built by then; Welcome.setup).
   */
  static void install() {
    if (STEPS.buttons != null) return;
    final Map main = Moves.main();
    if (main == null || main.getToolBar() == null) return;
    STEPS.buttons = new UndoRedo(STEPS, Texts.EN);
    main.getToolBar().add(STEPS.buttons.pair());
    main.getToolBar().revalidate();
    claimVassalUndo();
    final KeyEventDispatcher keys = STEPS.buttons.keys(main.getView(), () -> !GameModule.getGameModule().getGameState().isGameStarted(),
                                                       w -> !(w instanceof Dialog && ((Dialog) w).isModal()), null);
    KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keys);
    STEPS.changed();
  }

  // ------------------------------------------------------------------ Vassal's own Undo (as vbase VassalSteps does it)

  /** Vassal's own Undo button takes this Undo, under its limit; Vassal's own undo stack is blocked. */
  private static void claimVassalUndo() {
    blockVassalUndo();
    final GameModule gm = GameModule.getGameModule();
    final javax.swing.Action vassal = vassalUndoAction();
    if (gm == null || vassal == null) return;
    final javax.swing.Action ours = new javax.swing.AbstractAction() {
      private static final long serialVersionUID = 1L;
      @Override public void actionPerformed(java.awt.event.ActionEvent e) { STEPS.requestUndo(); }
    };
    for (String k : new String[] {javax.swing.Action.SMALL_ICON, javax.swing.Action.SHORT_DESCRIPTION, javax.swing.Action.NAME}) {
      ours.putValue(k, vassal.getValue(k));
    }
    replace(gm.getToolBar(), vassal, ours);
    STEPS.vassalUndo = ours;
    ours.setEnabled(STEPS.canUndo());
  }

  private javax.swing.Action vassalUndo;

  private static void replace(java.awt.Container c, javax.swing.Action from, javax.swing.Action to) {
    if (c == null) return;
    for (java.awt.Component k : c.getComponents()) {
      if (k instanceof javax.swing.AbstractButton && ((javax.swing.AbstractButton) k).getAction() == from) ((javax.swing.AbstractButton) k).setAction(to);
      if (k instanceof java.awt.Container) replace((java.awt.Container) k, from, to);
    }
  }

  /** Vassal's logger never undoes on its own (its key and menu). */
  static void blockVassalUndo() {
    try {
      final GameModule gm = GameModule.getGameModule();
      final VASSAL.build.module.BasicLogger bl = gm == null ? null : gm.getBasicLogger();
      if (bl != null) bl.blockUndo(Integer.MAX_VALUE / 2);
    }
    catch (RuntimeException ignored) { /* no logger yet */ }
  }

  static javax.swing.Action vassalUndoAction() {
    try {
      final GameModule gm = GameModule.getGameModule();
      final VASSAL.build.module.BasicLogger bl = gm == null ? null : gm.getBasicLogger();
      if (bl == null) return null;
      final java.lang.reflect.Field f = VASSAL.build.module.BasicLogger.class.getDeclaredField("undoAction");
      f.setAccessible(true);
      return (javax.swing.Action) f.get(bl);
    }
    catch (ReflectiveOperationException | RuntimeException e) { return null; }
  }
}
