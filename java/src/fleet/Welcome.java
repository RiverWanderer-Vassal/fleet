package fleet;

import VASSAL.build.AbstractConfigurable;
import VASSAL.build.Buildable;
import VASSAL.build.GameModule;
import VASSAL.build.module.GameComponent;
import VASSAL.build.module.documentation.HelpFile;
import VASSAL.command.Command;

/**
 * Sample custom component: says hello in the chat when a game starts.
 * build.py adds {@code <fleet.Welcome/>} to the buildFile only when this code is compiled, so the
 * module also builds and loads as plain VASSAL. Rules for custom code (see CLAUDE.md):
 * standard Java and Vassal's public API only (no sun.*, jdk.internal.*, com.sun.*), nothing Vassal marks
 * deprecated, nothing newer than the moduledata VassalVersion. build.sh checks the first two.
 */
public class Welcome extends AbstractConfigurable implements GameComponent {

  @Override public String[] getAttributeNames() { return new String[0]; }
  @Override public String[] getAttributeDescriptions() { return new String[0]; }
  @Override public Class<?>[] getAttributeTypes() { return new Class<?>[0]; }
  @Override public void setAttribute(String key, Object value) { }
  @Override public String getAttributeValueString(String key) { return null; }
  @Override public Class<?>[] getAllowableConfigureComponents() { return new Class<?>[0]; }
  @Override public HelpFile getHelpFile() { return null; }

  @Override
  public void addTo(Buildable parent) {
    // VASSAL FIX, TO BE REMOVED: one About, the Mac Dock icon and name (core-rules, "Vassal fixes"). First: when it
    // returns true this Player halts for the Dock name's restart, so nothing else is set up.
    if (vbase.vassalfix.VassalFix.install(GameAbout::show)) return;   // the standard About (core-rules, "About")
    vbase.badge.PendingBadge.start(() -> "fleet");   // the pending-moves badge (core-rules, "Pending-moves badge")
    vbase.discord.DiscordStatus.start(new Discord());   // the player's Discord status (core-rules, "Discord status")
    vbase.fair.FairPlay.start(new vbase.fair.FairPlay.Host() {   // Fair Play dice (core-rules, "Fair Play dice"; fleet.Dice)
      @Override public String serviceModule() { return "Fleet"; }
      @Override public String label() { final String s = Play.prop("Scenario"); return s.isEmpty() ? "2nd Fleet" : "2nd Fleet: " + s; }
      @Override public String prefsTab() { return View.TAB; }
    });
    vbase.room.TurnBased.start(new Room());
    vbase.sealed.Sealed.start(new SealedAir());   // the Allocation Segment's secret assignments (7.1)   // turn-based play on the server (core-rules, "Turn-based play")
    GameModule.getGameModule().getGameState().addGameComponent(this);
    GameReports.install();   // every game logged; Help > Report and the test report (core-rules, "Reporting")
  }

  @Override
  public void removeFrom(Buildable parent) {
    GameModule.getGameModule().getGameState().removeGameComponent(this);
    vbase.badge.PendingBadge.stop();
  }

  @Override
  public void setup(boolean gameStarting) {
    if (gameStarting) Steps.install();   // Undo and Redo (core-rules, "Undo and Redo"): once, when the maps are built
    Steps.clear();   // a new, loaded or closed game: nothing to undo or redo
    if (gameStarting) {
      final GameModule gm = GameModule.getGameModule();
      gm.warn("Welcome to " + gm.getGameName() + " v" + gm.getGameVersion());
    }
  }

  @Override
  public Command getRestoreCommand() { return null; }
}
