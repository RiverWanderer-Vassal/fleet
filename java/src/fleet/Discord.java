package fleet;

import VASSAL.build.GameModule;

/**
 * What the player's Discord status shows for the Fleet series (core-rules "Discord status", vbase.discord; Mark,
 * 2026-12-09): "2nd Fleet" with its picture ("2ndfleet" in the shared Vassal Discord application, made from the box
 * cover), the scenario, and where the game stands ("Game Turn 3 (Night)"). Nothing personal.
 */
final class Discord implements vbase.discord.DiscordStatus.Host {
  @Override public String name() { return "2nd Fleet"; }   // the series game being played (2nd Fleet first)
  @Override public String asset() { return "2ndfleet"; }
  @Override public String prefsTab() { return View.TAB; }

  @Override public String details() {
    final String s = Play.prop("Scenario");
    return s == null || s.isEmpty() ? name() : name() + ": " + s;
  }

  @Override public boolean settingUp() {
    final GameModule gm = GameModule.getGameModule();
    if (gm == null || !gm.getGameState().isGameStarted()) return false;
    return !Play.prop("Deploy").isEmpty() || Play.state().phase < 0 && Play.state().turn <= 1 && !over();
  }

  @Override public boolean over() {
    final GameModule gm = GameModule.getGameModule();
    return gm != null && gm.getGameState().isGameStarted() && Play.over(Play.state());
  }

  @Override public String turnBased() { return vbase.room.TurnBased.status(); }

  @Override public String turn() {
    final GameModule gm = GameModule.getGameModule();
    if (gm == null || !gm.getGameState().isGameStarted()) return null;
    final Play.State s = Play.state();
    if (s.phase < 0) return null;
    return "Game Turn " + s.turn + " (" + Play.time(s.turn) + ")";
  }
}
