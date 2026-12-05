import VASSAL.build.GameModule;
import VASSAL.build.widget.PieceSlot;
import VASSAL.counters.GamePiece;
import VASSAL.counters.PieceCloner;

import java.awt.Point;
import java.awt.event.KeyEvent;

/**
 * 2nd Fleet's headless checks (game file: edit freely). The shared helpers (find, key, loc, expect,
 * logged...) are in VassalTest.java, a core file.
 */
public class Check extends VassalTest {

  public static void main(String[] a) { VassalTest.main(a, Check::run); }

  /**
   * The centre of the hex with the rule book's number CCRR (layout.printed_hex, hex_centre): the map prints even
   * columns half a hex lower than odd ones (Kilpyavr 3806, Reykjavik 1830, Rosyth 3834).
   */
  static Point hex(int number) {
    final int c = number / 100, r = number % 100;
    return new Point(64 + c * 96, (int) Math.round(c % 2 == 1 ? r * 109 + 54.5 : (r + 1) * 109));
  }

  static GamePiece slot(GameModule gm, String name) {
    for (PieceSlot s : gm.getAllDescendantComponentsOf(PieceSlot.class)) {
      if (name.equals(s.getConfigureName())) return PieceCloner.getInstance().clonePiece(s.getPiece());
    }
    throw new RuntimeException("no palette entry " + name);
  }

  static GamePiece place(GameModule gm, String name, Point at) {
    final GamePiece p = slot(gm, name);
    map.placeOrMerge(p, map.snapTo(at));
    return p;
  }

  /** Pick the base game or "Bringing in the French" on every map, as the start-of-game question does. */
  static void pick(GameModule gm, boolean french) {
    for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) {
      for (VASSAL.build.module.map.BoardPicker p : m.getComponentsOf(VASSAL.build.module.map.BoardPicker.class)) {
        for (String n : p.getAllowableBoardNames()) {
          if (n.endsWith(" with the Biscay Zone") == french) {
            p.setBoards(java.util.Collections.singletonList(p.getBoard(n)));
            p.finish();
          }
        }
      }
      expect(m.getMapName() + " has one board", m.getBoards().size(), 1);
      expect(m.getMapName() + " board", m.getBoards().iterator().next().getName().endsWith(" with the Biscay Zone"), french);
    }
  }

  static void run(GameModule gm) {
    expect("counters in the palette", gm.getAllDescendantComponentsOf(PieceSlot.class).size(), 368);
    // the printed hex numbers: an even column's hexes lie half a hex below an odd column's (Kilpyavr's airfield)
    expect("hex 3806 (Kilpyavr) is where the map prints it", hex(3806), new Point(3712, 763));
    pick(gm, false);
    expect("map is empty at the start", all().size(), 0);

    // the standard map buttons (Mark, 2026-12-04), and no zoom buttons on the toolbar
    for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) {
      for (VASSAL.build.module.map.Zoomer z : m.getComponentsOf(VASSAL.build.module.map.Zoomer.class)) {
        for (String f : new String[] {"zoomInButton", "zoomOutButton", "zoomPickButton"}) {
          try {
            final java.lang.reflect.Field fl = VASSAL.build.module.map.Zoomer.class.getDeclaredField(f);
            fl.setAccessible(true);
            expect(m.getMapName() + " " + f + " hidden", ((java.awt.Component) fl.get(z)).isVisible(), false);
          }
          catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
        }
      }
      expect(m.getMapName() + " has Save image", m.getComponentsOf(VASSAL.build.module.map.ImageSaver.class).size(), 1);
      expect(m.getMapName() + " has Hide counters", m.getComponentsOf(VASSAL.build.module.map.HidePiecesButton.class).size(), 1);
    }
    expect("main map has Overview", map.getComponentsOf(VASSAL.build.module.map.GlobalMap.class).size(), 1);
    expect("main map has Range", map.getComponentsOf(VASSAL.build.module.map.LOS_Thread.class).size(), 1);
    expect("Inventory", gm.getAllDescendantComponentsOf(VASSAL.build.module.Inventory.class).size(), 1);
    expect("base map: the Bay of Biscay is margin", map.locationName(hex(4046)), "the map margin");

    // the grid matches the printed hexes: a hex centre snaps to itself, in an even and an odd column
    for (int h : new int[] {2106, 2119, 3313, 1049, 3806}) {
      expect("hex " + h + " snaps to its centre", map.snapTo(hex(h)).distance(hex(h)) <= 1, true);
    }

    // places are named by sea zone and display box, never by hex number
    final String[][] places = {
      {"2106", "Svalbard Zone"}, {"3605", "Barents Sea Zone"}, {"2119", "Greenland Sea Zone"},
      {"3313", "Norwegian Sea Zone"}, {"2020", "Iceland Zone"}, {"3030", "British Isles Zone"},
      {"1040", "Labrador Sea Zone"}, {"2040", "North Atlantic Zone"},
      {"0507", "NATO Task Force Display, TF3 box 5"}, {"4228", "Kiev Carrier Display"},
      {"4328", "Kiev Carrier Display"}, {"1049", "Game Turn 12 (Night)"}, {"0000", "the map margin"},
    };
    for (String[] pl : places) {
      expect("hex " + pl[0] + " is in", map.locationName(hex(Integer.parseInt(pl[0]))), pl[1]);
    }

    final GamePiece sub = place(gm, "SN DNEPR", hex(3313));
    expect("SN DNEPR placed in", loc(sub), "Norwegian Sea Zone");
    logged("flip", key(sub, KeyEvent.VK_F), "flips SN DNEPR in Norwegian Sea Zone (now reverse side)");
    logged("flip back", key(sub, KeyEvent.VK_F), "(now front)");

    final GamePiece marine = place(gm, "Marine", hex(2020));
    logged("Marine step", key(marine, KeyEvent.VK_F), "changes Marine in Iceland Zone to step 2 of");

    final GamePiece cv = place(gm, "CV KRML", hex(4228));
    expect("CV KRML placed in", loc(cv), "Kiev Carrier Display");
    final String rm = key(cv, KeyEvent.VK_D);
    System.out.println("removal log: " + rm);
    logged("removal", rm, "removes CV KRML from Kiev Carrier Display");
    expect("removed from the map", cv.getMap() == null, true);

    // "Bringing in the French": the Biscay Zone, the new hexes, the base zones unchanged, the expansion counters
    pick(gm, true);
    expect("French map: hex 4046 is in", map.locationName(hex(4046)), "Biscay Zone");
    expect("French map: hex 2444 is in", map.locationName(hex(2444)), "North Atlantic Zone");
    expect("French map: hex 3313 is in", map.locationName(hex(3313)), "Norwegian Sea Zone");
    expect("French map: hex 0507 is in", map.locationName(hex(507)), "NATO Task Force Display, TF3 box 5");
    final GamePiece fr = place(gm, "DD JBART", hex(4046));
    expect("DD JBART placed in", loc(fr), "Biscay Zone");
    logged("French flip", key(fr, KeyEvent.VK_F), "flips DD JBART in Biscay Zone (now reverse side)");

    // the start-of-game question (custom code): answer it on the main map's picker; all three maps follow
    for (VASSAL.build.module.map.BoardPicker p : map.getComponentsOf(VASSAL.build.module.map.BoardPicker.class)) {
      if (!p.getClass().getName().endsWith("GamePicker")) continue;
      final java.awt.Container q = (java.awt.Container) p.getControls();
      ((javax.swing.JRadioButton) q.getComponent(0)).setSelected(true);           // the base game
      p.finish();
      for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) {
        expect("question answered base: " + m.getMapName(),
               m.getBoards().iterator().next().getName().endsWith(" with the Biscay Zone"), false);
      }
      final java.awt.Container q2 = (java.awt.Container) p.getControls();
      ((javax.swing.JRadioButton) q2.getComponent(1)).setSelected(true);          // with the French
      p.finish();
      for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) {
        expect("question answered French: " + m.getMapName(),
               m.getBoards().iterator().next().getName().endsWith(" with the Biscay Zone"), true);
      }
      expect("only the main map asks", gm.getComponentsOf(VASSAL.build.module.Map.class).stream()
        .flatMap(m -> m.getComponentsOf(VASSAL.build.module.map.BoardPicker.class).stream())
        .filter(b -> !b.isFinished()).count() <= 1, true);
    }

    final boolean custom = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
      .anyMatch(c -> c.getClass().getName().endsWith(".Welcome"));
    expect("custom code loaded from the module", custom, !"false".equals(System.getProperty("expect.custom")));
    if (custom) views(gm);
    if (custom) scenarios(gm);
    if (custom) sequence(gm);
  }

  static Class<?> play;

  static boolean act(String action, String arg) {
    try { return (Boolean) play.getMethod("act", String.class, String.class).invoke(null, action, arg); }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** The chat log's text so far. */
  static String chatText(GameModule gm) {
    try {
      final java.lang.reflect.Field f = VASSAL.build.module.Chatter.class.getDeclaredField("doc");
      f.setAccessible(true);
      final javax.swing.text.Document d = (javax.swing.text.Document) f.get(gm.getChatter());
      return d.getText(0, d.getLength());
    }
    catch (Exception e) { throw new RuntimeException(e); }
  }

  /** The top left of the main map, with the Sequence of Play card, to a picture. */
  static void picture(String file) {
    try {
      final int w = 900, h = 500;
      final java.awt.Rectangle v = map.getView().getVisibleRect();
      final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
      final java.awt.Graphics2D g = img.createGraphics();
      g.translate(-v.x, -v.y);
      for (int i = 0; i < 3; i++) { map.paintRegion(g, new java.awt.Rectangle(v.x, v.y, w, h), map.getView()); Thread.sleep(300); }
      g.dispose();
      javax.imageio.ImageIO.write(img, "png", new java.io.File(file));
    }
    catch (Exception e) { throw new RuntimeException(e); }
  }

  static String lastLog() {
    try { return (String) play.getField("lastLog").get(null); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static String prop(GameModule gm, String name) { return gm.getMutableProperty(name).getPropertyValue(); }

  static void rig(int roll) {
    try {
      final java.lang.reflect.Field f = play.getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).add(roll);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /**
   * The Sequence of Play (rule 3.0) and the Action Segments (4.1), on Scenario 1 (Basic Game, 6 Game Turns): the
   * phases of an AM turn, the die for the first player, unit types offered only while unused and present, passing,
   * Back (never across a roll), the Night turn's phases, and the game's end.
   */
  @SuppressWarnings("unchecked")
  static void sequence(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      play = sc.getClassLoader().loadClass("fleet.Play");
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    expect("scenario 1 is the Basic Game", prop(gm, "Level"), "Basic");
    expect("scenario 1 lasts", prop(gm, "Turns"), "6");
    expect("begin", act("next", ""), true);
    expect("Game Turn 1 (AM) starts with", prop(gm, "Phase"), "E. Strategic Air Phase");   // A, B, C: Advanced only
    logged("phase", lastLog(), "E. Strategic Air Phase (rule 3.0 E, 7.0): Allocation Segment");
    for (int i = 0; i < 3; i++) act("next", "");
    expect("after the Strategic Detection Segment", prop(gm, "Phase"), "E. Strategic Air Phase");
    act("next", "");
    expect("then", prop(gm, "Phase"), "G. CAP Phase");
    act("next", "");
    expect("then", prop(gm, "Phase"), "J. Local Detection Phase");
    rig(3);
    act("next", "");
    expect("then", prop(gm, "Phase"), "K. Action Phase");
    expect("an odd roll: the Soviet player first", prop(gm, "Play").contains("|Soviet|3|"), true);
    logged("first player", lastLog(), "1st Action Segment: the die rolls 3 (odd), Soviet goes first (4.1).");
    expect("Soviet has no submarines: may not activate them", act("declare", "Submarine"), false);
    expect("but may pass with them", act("pass", "Submarine"), true);
    expect("NATO now chooses", prop(gm, "Play").endsWith("|NATO|"), true);
    picture("out/play-card.png");
    expect("NATO activates surface units", act("declare", "Surface"), true);
    expect("Back undoes the choice", act("back", ""), true);
    expect("NATO chooses again", prop(gm, "Play").endsWith("|NATO|"), true);
    act("declare", "Surface");
    rig(8);
    expect("NATO done", act("done", ""), true);
    expect("2nd Action Segment, NATO first (8 is even)", prop(gm, "Play").contains("|2|NATO|8|"), true);
    expect("Back never goes back across a roll", act("back", ""), false);
    expect("NATO may not choose surface twice", act("declare", "Surface"), false);
    act("declare", "Air");
    act("done", "");
    expect("Soviet may not choose submarines (passed)", act("declare", "Submarine"), false);
    act("declare", "Surface");
    rig(0);
    act("done", "");
    expect("3rd Action Segment: 0 is even, NATO first", prop(gm, "Play").contains("|3|NATO|0|"), true);
    expect("NATO's last type is submarines; it has none", act("declare", "Submarine"), false);
    act("pass", "Submarine");
    expect("Soviet's last type is air", act("declare", "Surface"), false);
    act("declare", "Air");
    act("done", "");
    expect("after the Action Phase", prop(gm, "Phase"), "L. Local Detection Removal Phase");
    act("next", "");
    expect("then", prop(gm, "Phase"), "M. CAP Landing Phase");
    act("next", "");
    expect("Game Turn 2 (PM)", prop(gm, "GameTurn"), "2");
    expect("a PM turn starts with", prop(gm, "Phase"), "G. CAP Phase");
    // to the Night turn: G, J, K (three segments, both pass all), L, M
    for (int t = 2; t <= 3; t++) {
      act("next", ""); rig(1); act("next", "");
      for (int seg = 0; seg < 3; seg++) {
        for (int side = 0; side < 2; side++) {
          for (String ty : new String[] {"Surface", "Submarine", "Air"}) { if (act("pass", ty)) break; }
        }
        rig(1);
      }
      act("next", ""); act("next", "");
      if (t == 2) expect("Game Turn 3 (Night)", prop(gm, "GameTurn"), "3");
    }
    expect("a Night turn ends with", prop(gm, "Phase"), "P. Strategic Air Mission Termination Phase");   // O: not Basic
    act("next", "");
    expect("then", prop(gm, "Phase"), "Q. Strategic Detection Removal Phase");
    act("next", "");
    expect("Game Turn 4 (AM)", prop(gm, "GameTurn"), "4");
    expect("an AM turn starts with", prop(gm, "Phase"), "E. Strategic Air Phase");
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  /**
   * The rule book's scenarios (13.1 to 13.5, 15.1 to 15.4): each sets up its counters, all from the palette, and
   * logs; a sample of places checked against the rule book.
   */
  static void scenarios(GameModule gm) {
    final int[] want = {13, 11, 29, 34, 32, 47, 53, 101, 81};   // counters per scenario, by the rule book's lists
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      for (int n = 1; n <= 9; n++) {
        for (GamePiece p : map.getPieces()) map.removePiece(p);
        final int placed = (Integer) sc.getMethod("setUp", int.class).invoke(null, n);
        expect("scenario " + n + " counters placed", placed, want[n - 1]);
        expect("scenario " + n + " counters on the map", count(), want[n - 1]);
      }
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  static int count() { return all().size(); }

  /**
   * The three views of the main map (Mark, 2026-12-05: "the board rendering and controls like in CCN-ue and now
   * waterloo 200"): in each, a counter is found where it is drawn, a board point maps back to itself, and the map
   * draws. Pictures of each view go to out/view-N.png for a look.
   */
  static void views(GameModule gm) {
    expect("main map is the custom map", map.getClass().getName(), "fleet.FleetMap");
    expect("the view preference", gm.getPrefs().getOption("Fleet_View") != null, true);
    place(gm, "CG TALLN", hex(2106));
    place(gm, "CG FRNZE", hex(2106));
    final GamePiece p = place(gm, "CG NKLYV", hex(2106));   // the top of a pile of three
    expect("a pile of three", p.getParent() != null && p.getParent().getPieceCount() == 3, true);
    final String[] views = {"Flat", "Standing, perspective", "Standing, isometric"};
    for (int v = 0; v < views.length; v++) {
      gm.getPrefs().setValue("Fleet_View", views[v]);
      final Point at = map.mapToComponent(hex(2106));
      final Point back = map.componentToMap(new Point(at.x + 40, at.y + 40));   // off the counter: the board
      final Point want = new Point(hex(2106).x + (int) Math.round(40 / map.getZoom()),
                                   hex(2106).y + (int) Math.round(40 / map.getZoom()));
      expect(views[v] + ": a board point comes back", v == 0 ? back.distance(want) <= 2 : back.distance(hex(2106)) < 400, true);
      final GamePiece under = map.findPiece(map.componentToMap(new Point(at.x, at.y - 4)), VASSAL.counters.PieceFinder.PIECE_IN_STACK);
      expect(views[v] + ": the top counter is found where it is drawn", under == p, true);
      final java.awt.Dimension d = map.getView().getPreferredSize();
      expect(views[v] + ": the map has a size", d.width > 100 && d.height > 100, true);
      try {
        final int w = 900, h = 700;
        final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
        final java.awt.Graphics2D g = img.createGraphics();
        final java.awt.Rectangle r = new java.awt.Rectangle(Math.max(0, at.x - w / 2), Math.max(0, at.y - h / 2), w, h);
        g.translate(-r.x, -r.y);
        for (int i = 0; i < 3; i++) { map.paintRegion(g, r, map.getView()); Thread.sleep(300); }
        g.dispose();
        javax.imageio.ImageIO.write(img, "png", new java.io.File("out/view-" + v + ".png"));
      }
      catch (Exception e) { throw new RuntimeException(e); }
    }
    gm.getPrefs().setValue("Fleet_View", views[0]);
  }
}
