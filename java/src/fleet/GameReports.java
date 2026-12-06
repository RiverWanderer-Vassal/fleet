package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.PlayerRoster;

import java.util.List;

/**
 * The Fleet Series' side of the logs and reports (game file: edit freely). The shared code is vmcore (core files):
 * GameLogs logs every game to Documents/Vassal Module Logs/Fleet Series; Reports gives Help > Report an issue or request
 * and, when a game that saw play is closed or crashes, the test-report prompt (summary, optional email; one issue per
 * game on the public vassal-module-issues, no GitHub account needed). docs/core-rules.md, "Reporting problems".
 */
final class GameReports extends vmcore.Reports.Host {
  @Override public String module() { return "Fleet"; }
  @Override public String name() { return "Fleet Series"; }
  @Override public String prefix() { return "fleet"; }

  /** Where the game stands: "Game Turn 3 (PM), K. Action Phase, 2nd Action Segment". */
  @Override public String whereNow() {
    if (GameModule.getGameModule() == null || !GameModule.getGameModule().getGameState().isGameStarted()) return "No game open";
    final Play.State s = Play.state();
    if (s.phase < 0) return "Game Turn " + s.turn + ", before its first phase";
    final Play.Phase p = Play.PHASES.get(s.phase);
    return "Game Turn " + s.turn + " (" + Play.time(s.turn) + "), " + p.title()
           + ("K".equals(p.id) && s.segment > 0 ? ", " + Play.SEGMENT[s.segment] + " Action Segment" : "");
  }

  @Override public List<String> categories() {
    return List.of("rules", "combat", "movement", "detection", "air", "counters", "map", "screen", "install", "other", "request");
  }

  static String player(String side) {
    final GameModule gm = GameModule.getGameModule();
    if (gm == null) return null;
    for (PlayerRoster r : gm.getComponentsOf(PlayerRoster.class)) {
      for (PlayerRoster.PlayerInfo p : r.getPlayers()) if (side.equals(p.getSide())) return p.playerName;
    }
    return null;
  }

  /** Installs the logs, then the reports (they need the logs); called once from Welcome.addTo. */
  static void install() {
    vmcore.GameLogs.install(new vmcore.GameLogs.Setup("Fleet Series", "FLT", "2nd Fleet", () -> {
      final Play.State s = Play.state();
      return Play.prop("Play").isEmpty() ? null : "t" + s.turn + "." + (s.phase + 1) + "." + s.segment;
    }, () -> new String[] {player("NATO"), player("Soviet")}));
    vmcore.Reports.install(new GameReports());
  }
}
