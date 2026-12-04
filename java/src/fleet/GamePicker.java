package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.build.module.map.BoardPicker;
import VASSAL.build.module.map.boardPicker.Board;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import java.awt.Component;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The board picker of each 2nd Fleet map. Every map has two boards: the base game's and the one for "Bringing in
 * the French" (named "... with the Biscay Zone"). One question at the start of a new game, asked by the main map's
 * picker, picks the boards of all three maps; the Strategic Air Display pickers never ask (Mark, 2026-12-04: "have
 * it as an option - base or base+french").
 */
public class GamePicker extends BoardPicker {

  static final String FRENCH = " with the Biscay Zone";

  private JRadioButton baseButton, frenchButton;

  private boolean isMain() {
    return map != null && GameModule.getGameModule().getComponentsOf(Map.class).indexOf(map) == 0;
  }

  /** Pick the base game or "Bringing in the French" for every map (also used by the tests). */
  public static void choose(boolean french) {
    for (Map m : GameModule.getGameModule().getComponentsOf(Map.class)) {
      for (GamePicker p : m.getComponentsOf(GamePicker.class)) p.pick(french);
    }
  }

  private void pick(boolean french) {
    Board chosen = null;
    for (Board b : possibleBoards) {
      if (b.getName().endsWith(FRENCH) == french) { chosen = b; break; }
    }
    if (chosen == null) return;
    setBoards(Collections.singletonList(chosen));
    currentBoards = new ArrayList<>(getBoardsFromControls());
    map.setBoards(getSelectedBoards());
  }

  @Override
  public boolean isFinished() {
    // only the main map asks; the others follow its answer
    return !isMain() || super.isFinished();
  }

  @Override
  public String getStepTitle() { return "Choose the game"; }

  @Override
  public Component getControls() {
    final JPanel p = new JPanel();
    p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
    p.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
    baseButton = new JRadioButton("<html>2nd Fleet: the base game</html>", true);
    frenchButton = new JRadioButton("<html>2nd Fleet with \"Bringing in the French\" (The General, Vol. 25 No. 1): "
      + "the Biscay Zone, the French navy and more ships</html>");
    final ButtonGroup g = new ButtonGroup();
    g.add(baseButton);
    g.add(frenchButton);
    p.add(baseButton);
    p.add(frenchButton);
    return p;
  }

  @Override
  public void finish() {
    if (baseButton == null) {           // not asked (the tests, or a picker that follows the main one)
      super.finish();
      return;
    }
    final boolean french = frenchButton.isSelected();
    baseButton = frenchButton = null;
    choose(french);
    GameModule.getGameModule().getChatter().send("* Game: 2nd Fleet" + (french ? " with \"Bringing in the French\"" : ""));
  }

  /** The boards in use, for the tests: true if this map shows the French board. */
  public boolean isFrench() {
    final List<String> names = getSelectedBoardNames();
    return !names.isEmpty() && names.get(0).endsWith(FRENCH);
  }
}
