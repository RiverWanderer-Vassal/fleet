package fleet;

/**
 * Turn-based play through the Fair Play service's rooms (core-rules "Turn-based play", vbase.room; Mark, 2026-12-09):
 * whose decision comes next, so the service lets only that seat move. The card's choices say whose they are; a step
 * either side may take (the shared phases' "Go on") is the Action Phase's active player, else NATO's.
 */
final class Room implements vbase.room.TurnBased.Host {
  @Override public String serviceModule() { return "Fleet"; }

  @Override public String awaiting() {
    final Play.State s = Play.state();
    if (Play.over(s)) return null;
    final String open = SealedAir.awaiting();   // both sealed: the side whose missions are still to open (7.1)
    if (open != null) return open;
    for (Play.Choice c : Play.choices()) if ("NATO".equals(c.side) || "Soviet".equals(c.side)) return c.side;
    if (!s.active.isEmpty()) return s.active;
    return "NATO";
  }

  @Override public String label() {
    final String s = Play.prop("Scenario");
    return s.isEmpty() ? "2nd Fleet" : "2nd Fleet: " + s;
  }

  @Override public java.util.List<String> sides() { return java.util.Arrays.asList("NATO", "Soviet"); }

  @Override public String turn() { return "Game Turn " + Play.state().turn; }
}
