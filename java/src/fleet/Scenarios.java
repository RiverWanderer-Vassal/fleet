package fleet;

import VASSAL.build.AbstractConfigurable;
import VASSAL.build.Buildable;
import VASSAL.build.GameModule;
import VASSAL.build.module.GameComponent;
import VASSAL.build.module.GameSetupStep;
import VASSAL.build.module.Map;
import VASSAL.build.module.documentation.HelpFile;
import VASSAL.build.widget.PieceSlot;
import VASSAL.command.Command;
import VASSAL.counters.GamePiece;
import VASSAL.counters.PieceCloner;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import java.awt.Component;
import java.awt.Point;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The rule book's scenarios as ready set-ups (Mark, 2026-12-05: "Pre-set scenarios as a minimum"): Introductory
 * Scenarios 1 to 5 (13.1 to 13.5) and Intermediate Scenarios 6 to 9 (15.1 to 15.4). A step of the new game asks which
 * one, or none; the counters are taken fresh from the palette and placed as src/scenarios.py chose by each group's
 * rule (scenarios.txt in the module), and the chat logs every group, its rule, and where it was set.
 */
public class Scenarios extends AbstractConfigurable implements GameComponent, GameSetupStep {

  /** One group of units set up by one deployment rule. */
  static final class Group {
    String side, rule, where;
    boolean choice;
    final List<String> names = new ArrayList<>();
    final List<Point> at = new ArrayList<>();
  }

  /** One scenario. */
  /** The game being played, for the Discord status (global property Scenario). */
  static void scenario(String what) {
    final Command c = Play.set("Scenario", what);
    GameModule.getGameModule().sendAndLog(c);
    vbase.discord.DiscordStatus.changed();
  }

  static final class Scenario {
    int n, turns;
    String title, rule, maps;
    final List<Group> groups = new ArrayList<>();

    String label() {
      final String m = "north".equals(maps) ? ", north map only" : "south".equals(maps) ? ", south map only" : ", both maps";
      return "Scenario " + n + ": " + title + " (rule " + rule + ": " + turns + " Game Turns" + m + ")";
    }
  }

  static final List<Scenario> ALL = new ArrayList<>();
  private boolean done;
  private JRadioButton[] buttons;
  private javax.swing.JCheckBox logistics;
  private JRadioButton advanced;
  private javax.swing.JComboBox<String> level, length, year;

  @Override public String[] getAttributeNames() { return new String[0]; }
  @Override public String[] getAttributeDescriptions() { return new String[0]; }
  @Override public Class<?>[] getAttributeTypes() { return new Class<?>[0]; }
  @Override public void setAttribute(String key, Object value) { }
  @Override public String getAttributeValueString(String key) { return null; }
  @Override public Class<?>[] getAllowableConfigureComponents() { return new Class<?>[0]; }
  @Override public HelpFile getHelpFile() { return null; }

  @Override
  public void addTo(Buildable parent) {
    load();
    GameModule.getGameModule().getGameState().addGameComponent(this);
    GameModule.getGameModule().getGameState().addGameSetupStep(this);
  }

  @Override
  public void removeFrom(Buildable parent) {
    GameModule.getGameModule().getGameState().removeGameComponent(this);
    GameModule.getGameModule().getGameState().removeGameSetupStep(this);
  }

  /** Reads scenarios.txt from the module. */
  static void load() {
    ALL.clear();
    try (InputStream in = GameModule.getGameModule().getDataArchive().getInputStream("scenarios.txt");
         BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      String line;
      Scenario s = null;
      Group g = null;
      while ((line = r.readLine()) != null) {
        final String[] f = line.split("\t", -1);
        switch (f[0]) {
        case "S":
          s = new Scenario();
          s.n = Integer.parseInt(f[1]); s.title = f[2]; s.rule = f[3]; s.maps = f[4]; s.turns = Integer.parseInt(f[5]);
          ALL.add(s);
          break;
        case "G":
          g = new Group();
          g.side = f[1]; g.rule = f[2]; g.where = f[3]; g.choice = f.length > 4 && "choice".equals(f[4]);
          if (s != null) s.groups.add(g);
          break;
        case "U":
          if (g != null) { g.names.add(f[1]); g.at.add(new Point(Integer.parseInt(f[2]), Integer.parseInt(f[3]))); }
          break;
        default:
          break;
        }
      }
    }
    catch (Exception e) {
      ALL.clear();
    }
  }

  // ------------------------------------------------------------------ the new game's step

  @Override public String getStepTitle() { return "Choose the scenario"; }

  @Override public boolean isFinished() { return done || ALL.isEmpty(); }

  @Override
  public Component getControls() {
    final JPanel p = new JPanel();
    p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
    p.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
    final ButtonGroup bg = new ButtonGroup();
    buttons = new JRadioButton[ALL.size() + 1];
    buttons[0] = new JRadioButton("<html>No scenario: I set up the counters myself</html>", true);
    for (int i = 0; i < ALL.size(); i++) buttons[i + 1] = new JRadioButton("<html>" + ALL.get(i).label() + "</html>");
    for (JRadioButton b : buttons) { bg.add(b); p.add(b); }
    // the Advanced Game (28.0): its Preparedness Level, length and time of year, agreed before the set-up (28.3)
    advanced = new JRadioButton("<html>Advanced Game (28.0): the Deployment Charts of both sides' cards, with a set-up "
      + "walkthrough on the map (28.3)</html>");
    bg.add(advanced);
    p.add(advanced);
    final JPanel adv = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 2));
    adv.setAlignmentX(Component.LEFT_ALIGNMENT);
    level = new javax.swing.JComboBox<>(new String[] {"Preparedness Level Low", "Preparedness Level Moderate", "Preparedness Level High"});
    length = new javax.swing.JComboBox<>(new String[] {"Long game", "Short game"});
    year = new javax.swing.JComboBox<>(new String[] {"Time of Year 1 (Jan-Feb)", "Time of Year 2 (Mar-Apr, Nov-Dec)",
                                                     "Time of Year 3 (May-Jun, Sep-Oct)", "Time of Year 4 (Jul-Aug)"});
    adv.add(javax.swing.Box.createHorizontalStrut(18));
    adv.add(level);
    adv.add(length);
    adv.add(year);
    p.add(adv);
    p.add(javax.swing.Box.createVerticalStrut(10));
    logistics = new javax.swing.JCheckBox("<html>Optional rule: Logistics (20.0). The module keeps the Logistics Rosters (ammunition"
      + " and fuel) and adds the Replenishment and Fuel Phases. The rule book meant it for the Advanced Game.</html>");
    p.add(logistics);
    return new JScrollPane(p);
  }

  @Override
  public void finish() {
    done = true;
    int pick = 0;
    if (buttons != null) for (int i = 0; i < buttons.length; i++) if (buttons[i].isSelected()) pick = i;
    final boolean lg = logistics != null && logistics.isSelected();
    final boolean adv = advanced != null && advanced.isSelected();
    final String lv = adv ? Deploy.LEVELS[level.getSelectedIndex()] : "";
    final boolean shortGame = adv && length.getSelectedIndex() == 1;
    final int toy = adv ? year.getSelectedIndex() + 1 : 0;
    buttons = null;
    logistics = null;
    advanced = null;
    if (adv) {
      Play.reset("Advanced", 36);   // the Advanced Game: until the Armistice or the end of Game Turn 36 (28.1)
      scenario("Advanced Game");
      Logi.enable(lg);
      Deploy.start(lv, lg, toy, shortGame);
      return;
    }
    if (pick > 0) setUp(ALL.get(pick - 1).n);
    else { Play.reset("Advanced", 0); scenario(""); }   // no scenario: the full Sequence of Play (rule 3.0, Advanced Game)
    Logi.enable(lg);
  }

  /**
   * Sets up scenario n on the main map (also used by the tests): each group's counters from the palette, at their
   * places, and a log line for the scenario and for each group. Returns the number of counters placed.
   */
  public static int setUp(int n) {
    if (ALL.isEmpty()) load();
    final GameModule gm = GameModule.getGameModule();
    final Map map = gm.getComponentsOf(Map.class).get(0);
    Scenario s = null;
    for (Scenario x : ALL) if (x.n == n) s = x;
    if (s == null) return 0;
    final java.util.Map<String, PieceSlot> slots = new java.util.HashMap<>();
    for (PieceSlot p : gm.getAllDescendantComponentsOf(PieceSlot.class)) slots.putIfAbsent(p.getConfigureName(), p);
    // Introductory Scenarios use the Basic Game rules, Intermediate Scenarios the Intermediate (13.0, 15.0)
    Play.reset(s.n <= 5 ? "Basic" : "Intermediate", s.turns);
    scenario("Scenario " + s.n + ": " + s.title);
    gm.getChatter().send("* " + s.label() + ". Set-up as the rule book's deployment; NATO and Soviet groups below.");
    int count = 0;
    for (Group g : s.groups) {
      final StringBuilder names = new StringBuilder();
      for (int i = 0; i < g.names.size(); i++) {
        final PieceSlot slot = slots.get(g.names.get(i));
        if (slot == null) continue;
        final GamePiece piece = PieceCloner.getInstance().clonePiece(slot.getPiece());
        final Command c = map.placeOrMerge(piece, g.at.get(i));
        if (c != null) gm.getServer().sendToOthers(c);
        count++;
        if (names.length() > 0) names.append(", ");
        names.append(g.names.get(i));
      }
      final String why = g.rule.isEmpty() || g.rule.equals(g.where) ? ""
        : g.choice ? " (the rule: " + g.rule + "; you may move them within it before play)" : " (" + g.rule + ")";
      gm.getChatter().send("* " + g.side + ": " + names + " " + g.where + why);
    }
    return count;
  }

  // ------------------------------------------------------------------ GameComponent

  @Override
  public void setup(boolean gameStarting) {
    if (!gameStarting) done = false;   // a new game asks again
  }

  @Override public Command getRestoreCommand() { return null; }
}
