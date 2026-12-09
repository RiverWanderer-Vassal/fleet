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
    if (custom) movement(gm);
    if (custom) strategic(gm);
    if (custom) detection(gm);
    if (custom) airCombat(gm);
    if (custom) attacks(gm);
    if (custom) cap(gm);
    if (custom) logistics(gm);
    if (custom) advanced(gm);
    if (custom) sealedAir(gm);
    palette(gm);
    undoButtons(gm);
    discord();
  }

  /** The Discord status's Host (the status itself never starts under test). */
  static void discord() {
    try {
      final Class<?> c = play.getClassLoader().loadClass("fleet.Discord");
      final java.lang.reflect.Constructor<?> k = c.getDeclaredConstructor();
      k.setAccessible(true);
      final Object h = k.newInstance();
      final java.util.function.Function<String, Object> call = m -> {
        try { final java.lang.reflect.Method x = c.getMethod(m); x.setAccessible(true); return x.invoke(h); }
        catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
      };
      expect("Discord: the game's name", call.apply("name"), "2nd Fleet");
      expect("Discord: its picture", call.apply("asset"), "2ndfleet");
      expect("Discord: the option on the 2nd Fleet tab", call.apply("prefsTab"), "2nd Fleet");
      expect("Discord: details name the game", String.valueOf(call.apply("details")).startsWith("2nd Fleet"), true);
      final Object t = call.apply("turn");
      expect("Discord: the turn as players see it", t == null || String.valueOf(t).matches("Game Turn \\d+ \\((AM|PM|Night)\\)"), true);
      System.out.println("Discord: " + call.apply("details") + " / " + t + " / setting up " + call.apply("settingUp") + " / over " + call.apply("over"));
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** The Undo and Redo pair on the main map's toolbar, and Vassal's own Undo button taken over (core-rules "Undo and Redo"). */
  static void undoButtons(GameModule gm) {
    try { javax.swing.SwingUtilities.invokeAndWait(() -> { }); } catch (Exception e) { throw new RuntimeException(e); }
    final java.util.List<javax.swing.AbstractButton> found = new java.util.ArrayList<>();
    collect(map.getToolBar(), found);
    String names = "";
    for (javax.swing.AbstractButton b : found) names += b.getAccessibleContext().getAccessibleName() + ",";
    expect("the main map's toolbar has Undo and Redo", names.contains("Undo,Redo,"), true);
    for (javax.swing.AbstractButton b : found) {
      if ("Undo".equals(b.getAccessibleContext().getAccessibleName())) expect("Undo's hover says why or what", b.getToolTipText() != null && b.getToolTipText().contains("Undo"), true);
    }
    final java.util.List<javax.swing.AbstractButton> vb = new java.util.ArrayList<>();
    collect(gm.getToolBar(), vb);
    boolean ours = false;
    for (javax.swing.AbstractButton b : vb) if (b.getAction() != null && b.getAction().getClass().getName().startsWith("fleet.Steps")) ours = true;
    expect("Vassal's own Undo button uses the module's Undo", ours, true);
    try {
      final javax.swing.JToolBar bar = map.getToolBar();
      final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(Math.max(1, bar.getWidth()), Math.max(1, bar.getHeight()), java.awt.image.BufferedImage.TYPE_INT_RGB);
      final java.awt.Graphics2D g = img.createGraphics(); bar.paint(g); g.dispose();
      javax.imageio.ImageIO.write(img, "png", new java.io.File("out/map-toolbar.png"));
    }
    catch (Exception e) { /* the picture is only for a look */ }
  }

  static void collect(java.awt.Container c, java.util.List<javax.swing.AbstractButton> out) {
    if (c == null) return;
    for (java.awt.Component k : c.getComponents()) {
      if (k instanceof javax.swing.AbstractButton) out.add((javax.swing.AbstractButton) k);
      if (k instanceof java.awt.Container) collect((java.awt.Container) k, out);
    }
  }

  static Class<?> play;

  static boolean act(String action, String arg) {
    try { return (Boolean) play.getMethod("act", String.class, String.class).invoke(null, action, arg); }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** The chat log's text so far. */
  static String chatText(GameModule gm) {
    try {
      javax.swing.SwingUtilities.invokeAndWait(() -> { });   // the chat is written on the event thread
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

  /** Undo as this side (null: this computer's own, solitaire in the tests). */
  static void setSide(String side) {
    try {
      final java.lang.reflect.Field f = play.getClassLoader().loadClass("fleet.Steps").getDeclaredField("meForTests");
      f.setAccessible(true);
      f.set(null, side);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** Redo (the Undo and Redo pair), as the button would; false if there is nothing to put back. */
  static boolean redo() {
    try {
      final Class<?> st = play.getClassLoader().loadClass("fleet.Steps");
      final java.lang.reflect.Field sf = st.getDeclaredField("STEPS");
      sf.setAccessible(true);
      final Object steps = sf.get(null);
      final java.lang.reflect.Method can = st.getMethod("canRedo"), go = st.getMethod("requestRedo");
      can.setAccessible(true); go.setAccessible(true);
      if (!(Boolean) can.invoke(steps)) return false;
      go.invoke(steps);
      return true;
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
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
    final int lines = chatText(gm).length();
    expect("Redo puts the choice back", redo(), true);
    expect("NATO has surface units activated again", prop(gm, "Play").endsWith("|NATO|"), false);
    expect("nothing more to redo", redo(), false);
    expect("Back again", act("back", ""), true);
    expect("an undo writes nothing to the chat", chatText(gm).length() - lines < 200 && !chatText(gm).contains("takes back"), true);
    act("declare", "Surface");
    rig(8);
    expect("NATO done", act("done", ""), true);
    expect("2nd Action Segment, NATO first (8 is even)", prop(gm, "Play").contains("|2|NATO|8|"), true);
    // Undo and Redo (core-rules): in a two-player game Back never goes back across a roll; solitaire has no limit
    setSide("NATO");
    expect("Back never goes back across a roll (two players)", act("back", ""), false);
    setSide(null);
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
    hexLabel(gm);
  }

  /** The printed hex number shown when the pointer rests on a hex, not on a counter (Mark, 2026-12-06). */
  static void hexLabel(GameModule gm) {
    try {
      final java.lang.reflect.Field lf = map.getClass().getDeclaredField("hexLabel");
      lf.setAccessible(true);
      final Object label = lf.get(map);
      final Class<?> lc = label.getClass();
      final java.lang.reflect.Method printed = lc.getDeclaredMethod("printed", int.class);
      final java.lang.reflect.Method hexAt = lc.getDeclaredMethod("hexAt", Point.class);
      final java.lang.reflect.Method place = lc.getDeclaredMethod("place", int.class, int.class);
      printed.setAccessible(true); hexAt.setAccessible(true); place.setAccessible(true);
      final java.lang.reflect.Method terrainHex = lc.getClassLoader().loadClass("fleet.Terrain").getDeclaredMethod("hexAt", Point.class);
      terrainHex.setAccessible(true);
      for (int n : new int[] {2119, 3806, 1830, 3834, 2106, 2107}) {
        final Point c = hex(n);
        final int k = (Integer) terrainHex.invoke(null, c);
        expect("hex number " + n + " at its centre", printed.invoke(null, k), String.format("%04d", n));
        // near the hex's edge (35 of the 48 to its side corner) it is still that hex
        for (int[] d : new int[][] {{35, 0}, {-35, 0}, {20, 45}, {-20, -45}}) {
          final int k2 = (Integer) terrainHex.invoke(null, new Point(c.x + d[0], c.y + d[1]));
          expect("hex number " + n + " near its edge " + d[0] + "," + d[1], printed.invoke(null, k2), String.format("%04d", n));
        }
      }
      // the pile at 2106 (views): no number on a counter; the next hex down has one, set clear of the counters
      final Point onPile = map.mapToComponent(hex(2106));
      expect("no hex number on a counter", hexAt.invoke(label, onPile), -1);
      final Point below = map.mapToComponent(hex(2107));
      final int k = (Integer) hexAt.invoke(label, below);
      expect("the hex number off the counters", k >= 0 ? printed.invoke(null, k) : "none", "2107");
      final java.lang.reflect.Method moved = lc.getDeclaredMethod("moved", Point.class);
      moved.setAccessible(true);
      moved.invoke(label, below);
      final java.awt.Rectangle r = (java.awt.Rectangle) place.invoke(label, 60, 30);
      final GamePiece top = map.findPiece(hex(2106), VASSAL.counters.PieceFinder.PIECE_IN_STACK);
      final java.awt.Rectangle b = top.boundingBox();
      b.translate(top.getPosition().x, top.getPosition().y);
      expect("the hex number covers no counter", map.mapToComponent(b).intersects(r), false);
      moved.invoke(label, (Point) null);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }
  // ------------------------------------------------------------------ movement (rule 5.0, 6.0)

  static Class<?> moves;

  /** Drags these pieces to the hex with this printed number, as a player would (fleet.Moves.drag); true if allowed. */
  static boolean drag(int printed, GamePiece... pieces) {
    try {
      final boolean ok = (Boolean) moves.getMethod("drag", java.util.List.class, int.class).invoke(null, java.util.Arrays.asList(pieces), printed);
      System.out.println("  drag to " + printed + ": " + (ok ? movesLog() : "refused: " + refusal()));
      return ok;
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static String refusal() {
    try { return (String) moves.getField("lastRefusal").get(null); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static String movesLog() {
    try { return (String) moves.getField("lastLog").get(null); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static boolean at(GamePiece p, int printed) { return p.getMap() == map && p.getPosition().equals(hex(printed)); }

  /** Refused, and why (the reason holds want). */
  static void refused(String what, boolean allowed, String want) {
    expect(what + ": refused", allowed, false);
    logged(what + ": the reason", refusal(), want);
  }

  /**
   * Movement (5.0) and stacking (6.0) in the Action Phase of Scenario 1's first Game Turn: only the active side's
   * declared type moves, units dragged along that cannot move stay, the Movement Allowance (5.1) and what is left
   * of it, all-land hexsides (the rule book's own example, 3720 to 3820), land, enemy units and bases, fiords, the
   * last move taken back, a Group's twelve-ship limit at the end, aircraft between friendly airfields, four
   * fighters at an airfield, submarines one at a time, full speed and its Strategic Detection marker, pack ice.
   */
  /** The Detection marker of this side in the hex: 0 none, 1 Local, 2 Strategic. */
  static int detectAt(int printed, String side) {
    for (GamePiece p : all()) {
      if ("Detect".equals(p.getName()) && side.equals(p.getProperty("Side")) && p.getPosition().equals(hex(printed))) {
        return "2".equals(String.valueOf(p.getProperty("Face_Level"))) ? 2 : 1;
      }
    }
    return 0;
  }

  /** The Terrain key of a printed hex number. */
  static int hexKey(int printed) {
    final int c = printed / 100, r = printed % 100 + (c % 2 == 1 ? 0 : 1);
    return c * 1000 + r;
  }

  @SuppressWarnings("unchecked")
  static void movement(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      moves = sc.getClassLoader().loadClass("fleet.Moves");
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    pick(gm, false);
    final GamePiece scott = place(gm, "DD SCOTT", hex(3020));
    final GamePiece npnws = place(gm, "SN NPNWS", hex(3020));
    final GamePiece tula = place(gm, "CG TULA", hex(3024));
    // setting up: before the first phase counters move freely
    expect("setting up: a counter moves freely", drag(3016, tula), true);
    expect("back for the set-up", drag(3024, tula), true);
    try {
      final java.lang.reflect.Field f = play.getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).clear();   // rolls left over from the sequence checks
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    act("next", "");
    for (int i = 0; i < 12 && !"K. Action Phase".equals(prop(gm, "Phase")); i++) { rig(2); act("next", ""); }
    expect("to the Action Phase", prop(gm, "Phase"), "K. Action Phase");
    expect("NATO first (2 is even)", prop(gm, "Play").contains("|NATO|2|"), true);
    refused("before choosing a type", drag(3021, scott), "Units move only when activated, in the Action Phase (4.2)");
    act("declare", "Surface");
    // the hexes SCOTT may reach, lit on the map (a picture for a look: out/reach.png)
    try {
      final java.lang.reflect.Method rf = moves.getDeclaredMethod("reachFor", java.util.Collection.class);
      rf.setAccessible(true);
      final java.util.Map<?, ?> r = (java.util.Map<?, ?>) rf.invoke(null, java.util.Arrays.asList(scott));
      expect("SCOTT may reach the hexes within 4, less the enemy's", r.size() > 40 && r.size() < 61, true);
      final java.util.Map<?, ?> rs = (java.util.Map<?, ?>) rf.invoke(null, java.util.Arrays.asList(tula));
      expect("nothing lit for a Soviet unit now", rs.size(), 0);
      final java.lang.reflect.Field lit = map.getClass().getDeclaredField("reach");
      lit.setAccessible(true);
      lit.set(map, r);
      map.centerAt(hex(3020));
      picture("out/reach.png");
      lit.set(map, new java.util.HashMap<Integer, Integer>());
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }

    // TULA's Detection Zones reach two hexes (9.1): a drag that would pass from one of their hexes to another is
    // refused, and the unit moves into them one hex at a time (9.2)
    refused("through the Soviet ship's Detection Zone in one drag", drag(3023, scott, npnws), "On the way there it would be detected (9.2)");
    // a stack dragged: the destroyer moves; the submarine stays (only surface units now)
    expect("NATO surface: SCOTT with the submarine dragged along", drag(3022, scott, npnws), true);
    expect("SCOTT moved", at(scott, 3022), true);
    expect("NPNWS stayed", at(npnws, 3020), true);
    logged("the move's log", movesLog(), "NATO moves DD SCOTT 2 hexes within the Norwegian Sea Zone (2 of 4 left; 5.1)");
    logged("the submarine's log", movesLog(), "SN NPNWS stays where it was: only NATO's surface units move now (4.1, 4.2).");
    expect("into the zone from outside: not detected", detectAt(3022, "NATO"), 0);
    try {
      final java.lang.reflect.Method rf = moves.getDeclaredMethod("reachFor", java.util.Collection.class);
      rf.setAccessible(true);
      final java.util.Map<?, ?> r = (java.util.Map<?, ?>) rf.invoke(null, java.util.Arrays.asList(scott));
      expect("the next hex in the zone is lit as a detected step", r.get(hexKey(3023)), 3);
      expect("back out of the zone: lit as an ordinary move", r.get(hexKey(3021)), 1);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    refused("past the allowance", drag(3019, scott), "it is 3 hexes away by sea; the Movement Allowance left is 2 (5.1)");
    expect("one hex, from one hex of TULA's zone to another", drag(3023, scott), true);
    logged("detected", movesLog(), "DD SCOTT moves directly from one hex of the Detection Zone of Soviet units in the Norwegian Sea Zone to another: it is detected, and a Local Detection marker goes on it (9.2).");
    expect("a Local Detection marker on SCOTT", detectAt(3023, "NATO"), 1);
    refused("onto an enemy ship", drag(3024, scott), "never end their move with enemy units (5.2, 6.0)");
    expect("SCOTT stays put after a refusal", at(scott, 3023), true);
    // Mark (2026-12-05): no "UNDO" lines; "Not allowed" in bold red with what was refused and why
    final String chat = chatText(gm);
    expect("no UNDO line in the chat", chat.contains("UNDO"), false);
    expect("the refusal in the chat says what was refused", chat.contains("Not allowed: Move DD SCOTT to the Norwegian Sea Zone. Ships and submarines never end"), true);
    expect("the chat shows the formatting, not its tags", chat.contains("<b>") || chat.contains("span"), false);
    map.centerAt(hex(3023));
    picture("out/refused.png");
    expect("Back takes back the step", act("back", ""), true);
    expect("no UNDO lines after Back", chatText(gm).contains("UNDO"), false);
    expect("and its marker", detectAt(3023, "NATO"), 0);
    expect("Back takes back the move", act("back", ""), true);
    expect("SCOTT back where it started", at(scott, 3020), true);
    refused("Soviet units wait", drag(3025, tula), "It is NATO's turn to activate units: Soviet units wait (4.1)");
    refused("a submarine on its own", drag(3021, npnws), "NATO activated surface units in this Action Segment: only those move (4.1)");
    expect("SCOTT 1 hex", drag(3021, scott), true);
    expect("SCOTT moves on with what is left", drag(3022, scott), true);
    logged("what is left", movesLog(), "(2 of 4 left; 5.1)");
    final GamePiece knox = place(gm, "FF KNOX", hex(3720));
    expect("KNOX: Orland to 3820 goes round by Trondheim (the rule book's example, 5.2)", drag(3820, knox), true);
    logged("two hexes", movesLog(), "NATO moves FF KNOX 2 hexes from Orland to the coast next to Orland");
    expect("SCOTT was activated before KNOX", drag(3021, scott), false);
    logged("already activated", refusal(), "DD SCOTT has already been activated in this Action Segment (4.2)");
    final GamePiece stein = place(gm, "FF STEIN", hex(3212));
    refused("into land", drag(3413, stein), "Not there");
    expect("into a fiord", drag(3312, stein), true);
    logged("the fiord stops it", movesLog(), "Entering a fiord ends the move (5.2, 5.3).");
    refused("no further after a fiord", drag(3212, stein), "Movement Allowance left is 0");
    final GamePiece page = place(gm, "FF PAGE", hex(3505));
    refused("into an enemy base", drag(3605, page), "never end their move there (5.5)");
    // twelve surface combat units at most at the end of the segment (6.0)
    final String[] ffs = {"FF CARR", "FF ELROD", "FF FORD", "FF DAVIS", "FF SIDES", "FF CLARK", "FF DAVID", "FF GARY",
                          "FF HAWES", "FF TRIPE", "FF JAMES", "FF BGLEY", "DD BYRD"};
    GamePiece last = null;
    for (String f : ffs) last = place(gm, f, hex(3017));
    expect("13 in a hex: not done", act("done", "") && !refusal().isEmpty(), true);
    logged("why", refusal(), "13 surface combat units in the Norwegian Sea Zone: at most 12 may end the surface Action Segment in a hex (6.0)");
    expect("one moves on", drag(3016, last), true);
    rig(2);
    expect("then done", act("done", ""), true);
    expect("Soviet's turn", prop(gm, "Play").endsWith("|Soviet|"), true);
    // a Soviet ship entering a coastal hex of Norway or Great Britain is detected (Strategic, 9.2)
    act("declare", "Surface");
    final GamePiece kirov = place(gm, "CG TULA", hex(3826));
    refused("two hexes to the Norwegian coast", drag(3725, kirov), "On the way there it would be detected (9.2)");
    expect("one hex into a Norwegian coastal hex", drag(3825, kirov), true);
    logged("Strategic", movesLog(), "CG TULA enters a coastal hex of Norway: it is detected, and a Strategic Detection marker goes on it (9.2).");
    expect("a Strategic Detection marker on it", detectAt(3825, "Soviet"), 2);
    act("done", "");
    expect("2nd Action Segment, NATO first", prop(gm, "Play").contains("|2|NATO|2|"), true);

    // aircraft: from a friendly airfield to a friendly airfield within range; four fighters at most (5.4, 6.0)
    final GamePiece f16 = place(gm, "NO INT F-16", hex(3516));
    expect("NATO activates air units", act("declare", "Air"), true);
    refused("too far to get back", drag(1520, f16), "could not get back to a friendly airfield");
    expect("out over the sea, able to get home (5.4)", drag(3020, f16), true);
    expect("on to Orland", drag(3720, f16), true);
    final GamePiece[] four = {place(gm, "INT F-14", hex(3516)), place(gm, "INT F-15", hex(3516)),
                              place(gm, "UK INT PHN", hex(3516)), place(gm, "UK INT TOR", hex(3516))};
    refused("five fighters at Orland", drag(3720, four), "At most four INT and ATK units at an airfield at any time (6.0)");
    rig(4);
    act("done", "");
    act("pass", "Submarine");
    // submarines: one at a time; full speed adds a hex and a Strategic Detection marker; pack ice (5.3)
    act("declare", "Submarine");
    final GamePiece otus = place(gm, "UK SS OTUS", hex(1606));
    final GamePiece phenx = place(gm, "SN PHENX", hex(3020));
    refused("two submarines together", drag(3021, npnws, phenx), "Submarines are activated one at a time (4.3)");
    refused("a diesel submarine never enters pack ice", drag(1605, otus), "diesel submarines (SS) never enter pack ice (5.3)");
    expect("NPNWS at full speed: 4 hexes", drag(3016, npnws), true);
    logged("full speed", movesLog(), "moves at full speed, one hex more than its Movement Allowance: a Strategic Detection marker goes on it (5.3).");
    boolean marker = false;
    for (GamePiece p : all()) if ("Detect".equals(p.getName()) && p.getPosition().equals(npnws.getPosition())) marker = "2".equals(String.valueOf(p.getProperty("Face_Level")));
    expect("a Strategic Detection marker on NPNWS", marker, true);
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }


  // ------------------------------------------------------------------ the Strategic Air Phase (7.0)

  static Class<?> strat;

  @SuppressWarnings("unchecked")
  static void rigCombat(int... rolls) {
    try {
      final java.lang.reflect.Field f = play.getClassLoader().loadClass("fleet.Combat").getDeclaredField("rigged");
      f.setAccessible(true);
      final java.util.Deque<Integer> d = (java.util.Deque<Integer>) f.get(null);
      d.clear();
      for (int r : rolls) d.add(r);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static String face(GamePiece p) { return String.valueOf(p.getProperty("Face_Level")); }

  /**
   * Air-to-Air Combat in the Strategic Air Phase (7.2, 10.7), from the counters' Anti-Air values and the chart card's
   * Air-to-Air Combat Results Table: the Interception column, losses shared out by clicking, the "r" to base, the Bounce
   * column against units on other missions; EW units fly no missions (eligibility chart).
   */
  static void airCombat(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    final GamePiece f16a = place(gm, "NO INT F-16", hex(3313)), f16b = place(gm, "NO INT F-16", hex(3313));
    final GamePiece m31 = place(gm, "INT M31", hex(3805)), m25 = place(gm, "INT M25", hex(3805));
    final GamePiece t16 = place(gm, "RCN T16-D", hex(3805)), t16e = place(gm, "EW T16-E", hex(3805));
    final String NS = "Norwegian Sea Zone";
    act("next", "");
    refused("EW units fly no missions", toBox(gm, "Soviet", NS, "Interception", t16e),
            "An EW unit flies no strategic missions (7.1, Strategic Air Mission Eligibility Chart)");
    expect("F-16s intercept", toBox(gm, "NATO", NS, "Interception", f16a, f16b), true);
    expect("M31 and M25 intercept", toBox(gm, "Soviet", NS, "Interception", m31, m25), true);
    expect("T16-D reconnoitres", toBox(gm, "Soviet", NS, "Reconnaissance", t16), true);
    act("next", "");
    rigCombat(1, 0);   // Soviet attacks; 20 to 16 is 1-1; 0: 2r/0
    expect("the combat", act("a2a", NS), true);
    expect("the result", lastLog().contains("Soviet's Anti-Air 20 (INT M31 11, INT M25 9) against NATO's 16 (NO INT F-16 8, NO INT F-16 8): 20 to 16, the Interception column 1-1. Soviet rolls 0: 2r/0."), true);
    expect("the losses are the player's", lastLog().contains("Soviet's player shares them out by clicking"), true);
    expect("no Next segment while losses are to be taken", act("next", ""), false);
    logged("the card", card(), "2 steps of damage to share out");
    map.centerAt(hex(3313));
    picture("out/air-combat.png");
    expect("one step on M31", act("airLoss", m31.getId()), true);
    expect("M31 flipped", face(m31), "2");
    expect("the second step on M31", act("airLoss", m31.getId()), true);
    expect("M31 destroyed", m31.getMap() == null, true);
    expect("M25 untouched", face(m25), "1");
    expect("M25 returns to base", where(m25), NS + ": Return to Base, 1 Zone");
    expect("the F-16s stay", where(f16a), NS + ": Interception");
    act("next", "");
    logged("the bounce", card(), "NATO's interceptors in the Norwegian Sea Zone may bounce the Soviet 1 unit");
    rigCombat(9);      // Bounce column 9: 0/3r
    expect("NATO bounces", act("bounce", "NATO@" + NS), true);
    expect("the bounce's result", lastLog().contains("NATO rolls 9 on the Bounce column: 0/3r"), true);
    expect("T16-D destroyed (3 steps, it has 2)", t16.getMap() == null, true);
    expect("one bounce only", act("bounce", "NATO@" + NS), false);
    act("next", "");
    expect("F-16s back to base", where(f16a), NS + ": Return to Base, Occupy");
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  /**
   * The Allocation Segment sealed (7.1, core-rules "Sealed choices"; Mark, 2026-12-09: on by default between computers):
   * a side's assignments stay on its computer (nothing sent) until it seals; no changes after; Next segment waits for
   * both; the opened missions stand. Sealing is forced on here (one computer: vbase.sealed opens at once).
   */
  static void sealedAir(GameModule gm) {
    final Class<?> sa;
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      sa = sc.getClassLoader().loadClass("fleet.SealedAir");
      final java.lang.reflect.Field f = sa.getDeclaredField("forTests");
      f.setAccessible(true);
      f.set(null, Boolean.TRUE);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    try {
      final GamePiece f16 = place(gm, "NO INT F-16", hex(3313));
      final GamePiece m31 = place(gm, "INT M31", hex(3805));
      act("next", "");
      final String NS = "Norwegian Sea Zone";
      logged("the card says it is sealed", card(), "your moves stay on your computer until you click Seal");
      final int sent = sentCount(gm);
      expect("F-16 intercepts, in secret", toBox(gm, "NATO", NS, "Interception", f16), true);
      expect("nothing sent for a secret assignment", sentCount(gm), sent);
      expect("Next segment waits for both", act("next", "") && !refusal().isEmpty(), true);
      logged("why", refusal(), "Waiting for NATO and Soviet to assign their air units to strategic missions and seal them (7.1)");
      expect("NATO seals", act("sealAir", "NATO"), true);
      logged("logged", lastLog(), "NATO has assigned its air units to strategic missions, sealed until both sides have (7.1).");
      refused("no changes once sealed", dragTo(map, hex(3313), f16), "NATO has sealed its strategic air missions for this Game Turn (7.1)");
      expect("sealed once only", act("sealAir", "NATO"), false);
      expect("M31 intercepts, in secret", toBox(gm, "Soviet", NS, "Interception", m31), true);
      expect("Soviet seals", act("sealAir", "Soviet"), true);
      expect("the F-16's mission stands", where(f16), NS + ": Interception");
      expect("the M31's mission stands", where(m31), NS + ": Interception");
      expect("then Next segment", act("next", ""), true);
      logged("and Air-to-Air Combat follows", card(), "the Norwegian Sea Zone (NATO 1, Soviet 1)");
    }
    finally {
      try { final java.lang.reflect.Field f = sa.getDeclaredField("forTests"); f.setAccessible(true); f.set(null, null); }
      catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  static VASSAL.build.module.Map display(GameModule gm, String side) {
    for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) {
      if (m.getMapName().equals(side + " Strategic Air Display")) return m;
    }
    throw new RuntimeException("no display " + side);
  }

  static Point boxCentre(String side, String zone, String box) {
    try {
      final java.lang.reflect.Method m = strat.getDeclaredMethod("centre", String.class, String.class, String.class);
      m.setAccessible(true);
      return (Point) m.invoke(null, side, zone, box);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** Drags whose move was sent to the other computers (a secret assignment's is not). */
  static int dragsSent;

  static int sentCount(GameModule gm) { return dragsSent; }

  /** Drags pieces to a point of a map, as a player would (that map's mover: fleet.RulesMover); true if allowed. */
  static boolean dragTo(VASSAL.build.module.Map m, Point p, GamePiece... pieces) {
    VASSAL.counters.DragBuffer.getBuffer().clear();
    for (GamePiece g : pieces) VASSAL.counters.DragBuffer.getBuffer().add(g);
    try { moves.getField("lastRefusal").set(null, ""); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    for (VASSAL.build.module.map.PieceMover pm : m.getComponentsOf(VASSAL.build.module.map.PieceMover.class)) {
      final VASSAL.command.Command c = pm.movePieces(m, p);
      if (c != null && !c.isNull()) { GameModule.getGameModule().sendAndLog(c); dragsSent++; }
      break;
    }
    VASSAL.counters.DragBuffer.getBuffer().clear();
    final boolean ok = refusal().isEmpty();
    System.out.println("  drag to " + m.getMapName() + " " + m.locationName(p) + ": " + (ok ? movesLog() : "refused: " + refusal()));
    return ok;
  }

  static boolean toBox(GameModule gm, String side, String zone, String box, GamePiece... pieces) {
    return dragTo(display(gm, side), boxCentre(side, zone, box), pieces);
  }

  static String where(GamePiece p) { return p.getMap() == null ? "" : p.getMap().locationName(p.getPosition()); }

  static String card() {
    try { return (String) play.getMethod("where").invoke(null); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** Acts on until this phase (passing in the Action Phases). */
  static void until(GameModule gm, String phase) {
    for (int i = 0; i < 200 && !prop(gm, "Phase").startsWith(phase); i++) {
      if (!act("next", "") && !act("pass", "Surface") && !act("pass", "Submarine") && !act("pass", "Air")) act("done", "");
    }
    if (!prop(gm, "Phase").startsWith(phase)) System.out.println("  stuck at: " + prop(gm, "Phase") + " / " + prop(gm, "Play") + " / " + cardText() + " / " + refusal());
    expect("on to " + phase, prop(gm, "Phase").startsWith(phase), true);
  }

  /**
   * The Strategic Air Phase on Scenario 1's first AM Game Turn (Basic Game): missions only in the Allocation Segment,
   * the eligibility chart and the zone range (7.1); the card's guide in each segment (Air-to-Air Combat, bounces,
   * reconnaissance and its targets); the interceptors and reconnaissance units to their Return to Base boxes (7.2,
   * 7.3); the units staying out until the Night's Termination Phase, landing in their own zone, and its checkpoint (7.5).
   */
  static void strategic(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      strat = sc.getClassLoader().loadClass("fleet.Strat");
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    final GamePiece f16 = place(gm, "NO INT F-16", hex(3313));     // Andoya, Norwegian Sea Zone
    final GamePiece p3 = place(gm, "NO RCN P-3", hex(3313));
    final GamePiece m31 = place(gm, "INT M31", hex(3805));         // Murmansk, Barents Sea Zone
    final GamePiece t95 = place(gm, "RCN T95-D", hex(3805));
    place(gm, "DD SCOTT", hex(3020));                               // a NATO ship in the Norwegian Sea Zone
    act("next", "");
    expect("Game Turn 1 begins with the Strategic Air Phase (Basic Game)", prop(gm, "Phase"), "E. Strategic Air Phase");
    logged("the card's allocation guide", card(), "Allocation Segment (7.1)");
    map.centerAt(hex(3313));
    picture("out/strat-card.png");
    final String NS = "Norwegian Sea Zone";
    refused("an F-16 (20) flies only in its own zone", toBox(gm, "NATO", "Iceland Zone", "Interception", f16),
            "flies missions only in the zone of its base (Movement Allowance 20, 7.1): the Iceland Zone is 1 zone from the Norwegian Sea Zone");
    refused("an INT unit never coordinates", toBox(gm, "NATO", NS, "Tactical Coordination", f16),
            "An INT unit never flies Tactical Coordination missions (7.1, Strategic Air Mission Eligibility Chart): Reconnaissance or Interception");
    refused("on the Soviet display", toBox(gm, "Soviet", NS, "Interception", f16), "NATO air units go on the NATO Strategic Air Display (7.1)");
    refused("mining is off", toBox(gm, "NATO", NS, "Mining", p3), "Mining missions are an optional rule");
    expect("F-16 intercepts in its zone", toBox(gm, "NATO", NS, "Interception", f16), true);
    logged("logged", movesLog(), "NATO puts NO INT F-16 on an Interception mission in the Norwegian Sea Zone, its own zone (7.1).");
    expect("P-3 (70) one zone away", toBox(gm, "NATO", "Barents Sea Zone", "Tactical Coordination", p3), true);
    expect("M31 (32) one zone away", toBox(gm, "Soviet", NS, "Interception", m31), true);
    expect("T95-D reconnoitres", toBox(gm, "Soviet", NS, "Reconnaissance", t95), true);
    expect("taken back in the Allocation Segment", dragTo(map, hex(3313), p3), true);
    expect("and given its mission again", toBox(gm, "NATO", "Barents Sea Zone", "Tactical Coordination", p3), true);
    act("next", "");
    refused("not yet home", dragTo(map, hex(3313), f16), "Air units on strategic missions stay on the display");
    logged("one Air-to-Air Combat", card(), "the Norwegian Sea Zone (NATO 1, Soviet 1)");
    refused("missions only in the Allocation Segment", toBox(gm, "NATO", NS, "Reconnaissance", f16), "only in the Allocation Segment");
    expect("the combat is compulsory", act("next", "") && !refusal().isEmpty(), true);
    logged("why", refusal(), "Air-to-Air Combat must take place in the Norwegian Sea Zone");
    rigCombat(0, 6);   // NATO attacks; F-16 8 to M31 11 is 1-2; 6: 0/0r
    expect("Air-to-Air Combat by clicking", act("a2a", NS), true);
    expect("the column", lastLog().contains("NATO's Anti-Air 8 (NO INT F-16 8) against Soviet's 11 (INT M31 11): 8 to 11, the Interception column 1-2. NATO rolls 6: 0/0r."), true);
    expect("M31 back to base, one zone", where(m31), NS + ": Return to Base, 1 Zone");
    expect("fought once only", act("a2a", NS), false);
    act("next", "");
    logged("NATO may bounce the reconnaissance unit", card(), "NATO's interceptors in the Norwegian Sea Zone may bounce the Soviet 1 unit on other missions there");
    act("next", "");
    expect("F-16 back to base, its own zone", where(f16), NS + ": Return to Base, Occupy");
    picture("out/strat-detect.png");
    logged("the card lists the reconnaissance", card(), "Soviet: 1 unit in the Norwegian Sea Zone (NATO there: 1 surface stack, 0 submarines)");
    act("next", "");
    expect("T95-D back to base", where(t95), NS + ": Return to Base, 1 Zone");
    expect("the P-3 stays on its mission", where(p3), "Barents Sea Zone: Tactical Coordination");
    until(gm, "P.");
    expect("not done while units are out", act("next", "") && !refusal().isEmpty(), true);
    logged("checkpoint", refusal(), "still on the Strategic Air Displays");
    refused("home to its own zone", dragTo(map, hex(1831), f16), "returns to an airfield in the Norwegian Sea Zone, the zone it started from (7.5)");
    expect("F-16 lands at Andoya", dragTo(map, hex(3313), f16), true);
    expect("P-3 lands at Andoya", dragTo(map, hex(3313), p3), true);
    expect("M31 lands at Murmansk", dragTo(map, hex(3805), m31), true);
    expect("T95-D lands at Murmansk", dragTo(map, hex(3805), t95), true);
    expect("then the Night goes on", act("next", ""), true);
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  // ------------------------------------------------------------------ attacks in the Action Phase (10.0, 11.0)

  @SuppressWarnings("unchecked")
  static void rigAttack(int... rolls) {
    try {
      final java.lang.reflect.Field f = play.getClassLoader().loadClass("fleet.Attack").getDeclaredField("rigged");
      f.setAccessible(true);
      final java.util.Deque<Integer> d = (java.util.Deque<Integer>) f.get(null);
      d.clear();
      for (int r : rolls) d.add(r);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** The middle of a named zone of the main map (a display's box). */
  static Point displayPoint(String name) {
    for (VASSAL.build.module.map.boardPicker.board.mapgrid.Zone z
         : map.getAllDescendantComponentsOf(VASSAL.build.module.map.boardPicker.board.mapgrid.Zone.class)) {
      if (!name.equals(z.getName())) continue;
      final java.awt.Rectangle b = z.getBounds();
      final Point p = new Point((int) b.getCenterX(), (int) b.getCenterY());
      final VASSAL.build.module.map.boardPicker.Board bd = map.getBoards().iterator().next();
      p.translate(bd.bounds().x, bd.bounds().y);
      expect(name + " found", map.locationName(p), name);
      return p;
    }
    throw new RuntimeException("no zone " + name);
  }

  static boolean clickTarget(GamePiece p) {
    try {
      final java.lang.reflect.Method m = play.getClassLoader().loadClass("fleet.Attack").getDeclaredMethod("clickTarget", GamePiece.class);
      m.setAccessible(true);
      return (Boolean) m.invoke(null, p);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /** Detects these units (a Local marker), as the Detection rules would (9.2). */
  static void detect(GamePiece... ps) {
    try {
      final java.lang.reflect.Method m = play.getClassLoader().loadClass("fleet.Detect")
        .getDeclaredMethod("mark", java.util.Collection.class, String.class);
      m.setAccessible(true);
      m.invoke(null, java.util.Arrays.asList(ps), "L");
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static String cardText() {
    try { return (String) play.getMethod("where").invoke(null); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /**
   * The Action Phase attacks on the 2nd Fleet Combat Results Table, with the rule book's own numbers: SSM (10.4) from
   * two hexes, the points shared out by the attacker, the Defense roll's -1 and the -2 for no adjacent surface unit;
   * Torpedo (10.3) into a fiord hex (-3) against the targets' summed ASW; ASW (10.6) with no Defense roll; Bombing
   * (10.5) whose Defense modifier damages an attacking air unit first; and the damage (11.1): flipped or sunk.
   */
  static void attacks(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      final java.lang.reflect.Field f = play.getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).clear();
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    final GamePiece byrd = place(gm, "DD BYRD", hex(3020)), scott = place(gm, "DD SCOTT", hex(3020)), luce = place(gm, "DD LUCE", hex(3020));
    final GamePiece frnze = place(gm, "CG FRNZE", hex(3022)), obrsv = place(gm, "DD OBRSV", hex(3022));
    final GamePiece rsvlt = place(gm, "CV RSVLT", hex(1027)), knox = place(gm, "FF KNOX", hex(1027)), rdgrs = place(gm, "DD RDGRS", hex(1027));
    final GamePiece vfgnr = place(gm, "SN VFGNR", hex(1028));
    final GamePiece npnws = place(gm, "SN NPNWS", hex(3017)), mgnit = place(gm, "SS MGNIT", hex(3016));
    final GamePiece tula = place(gm, "CG TULA", hex(3026)), kiev = place(gm, "CV KIEV", hex(3026));
    act("next", "");
    rig(2);
    until(gm, "K.");
    expect("NATO first", prop(gm, "Play").contains("|NATO|2|"), true);
    act("declare", "Surface");

    // SSM (10.4): three destroyers, SSM 8 and range 2 each, on FRNZE and OBRSV two hexes away
    detect(frnze);
    select(byrd, scott, luce);
    expect("nothing to attack without a target", act("atk", "SSM"), false);
    // the player's way: his ships selected, a click on each enemy target adds it (Mark's v0.8.1 report)
    expect("a click on TULA makes it the target", clickTarget(tula), true);
    expect("why not, on the card", cardText().contains("SSM attack not possible: "), true);
    expect("click FRNZE: TULA let go", clickTarget(frnze), true);
    expect("click OBRSV too", clickTarget(obrsv), true);
    expect("the attackers and both targets selected", VASSAL.counters.KeyBuffer.getBuffer().asList().size(), 5);
    expect("a click on one's own unit is not a target", clickTarget(byrd), false);
    expect("no Torpedo attack for surface units", act("atk", "Torpedo"), false);
    expect("SSM attack", act("atk", "SSM"), true);
    expect("declared", lastLog().contains("NATO declares an SSM attack by DD BYRD, DD SCOTT, DD LUCE (24 points) on Soviet's CG FRNZE, DD OBRSV"), true);
    logged("the card while it waits", cardText(), "SSM attack, 24 points: CG FRNZE 12, DD OBRSV 12.");
    expect("+5 on FRNZE", act("atkMore", "0:5"), true);
    for (int i = 0; i < 4; i++) act("atkMore", "0:1");
    logged("shared out", cardText(), "CG FRNZE 21, DD OBRSV 3");
    expect("no Done while an attack waits", act("done", ""), false);
    rigAttack(3, 9, 1);
    expect("Fire", act("atkFire", ""), true);
    logged("the Defense", lastLog(), "Soviet's Defense: Area Anti-Air 10, the targets' Close Anti-Air 9; total 19, column 15-20. Die 3 (-1, no target in a Task Group or Force): Defense modifier 2 (10.4).");
    logged("FRNZE damaged", lastLog(), "CG FRNZE (Defense 7) attacked with 21 points: die 9 -2 Defense modifier, -2 no NATO surface unit next to the target = 5, column 21-27: result 4: damaged (11.1).");
    logged("OBRSV unharmed", lastLog(), "DD OBRSV (Defense 3) attacked with 3 points: die 1 -2 Defense modifier, -2 no NATO surface unit next to the target = -3, column 3-5: result 0: no effect (11.1).");
    expect("FRNZE flipped", face(frnze), "2");
    expect("OBRSV not", face(obrsv).equals("2"), false);
    select(byrd, scott, luce, frnze, obrsv);
    expect("one SSM attack per activation (4.3)", act("atk", "SSM"), false);
    rig(2);
    act("done", "");

    // Torpedo (10.3): VFGNR on RSVLT and KNOX in a fiord hex; their ASW and RDGRS's is the Defense value
    act("declare", "Submarine");
    detect(rsvlt);
    select(vfgnr, rsvlt, knox);
    expect("Torpedo attack", act("atk", "Torpedo"), true);
    rigAttack(4, 9, 7);
    expect("Fire", act("atkFire", ""), true);
    logged("the Defense by ASW", lastLog(), "total 17, column 15-20. Die 4 (-1, no target in a Task Group or Force): Defense modifier 3 (10.3).");
    logged("RSVLT unharmed", lastLog(), "CV RSVLT (Defense 9) attacked with 11 points: die 9 -3 Defense modifier, -3 fiord hex = 3, column 9-14: result 2: no effect (11.1).");
    logged("KNOX damaged", lastLog(), "FF KNOX (Defense 2) attacked with 11 points: die 7 -3 Defense modifier, -3 fiord hex = 1, column 9-14: result 1: damaged (11.1).");
    expect("KNOX flipped", face(knox), "2");
    rig(2);
    act("done", "");

    // ASW (10.6): NPNWS on MGNIT next to it; no Defense roll, one target: fired at once
    expect("NATO first again", prop(gm, "Play").contains("|NATO|2|"), true);
    act("declare", "Submarine");
    detect(mgnit);
    select(npnws, mgnit);
    rigAttack(9);
    expect("ASW attack", act("atk", "ASW"), true);
    logged("MGNIT damaged", lastLog(), "SS MGNIT (Defense 6) attacked with 9 points: die 9, column 9-14: result 5: damaged (11.1).");
    expect("MGNIT flipped", face(mgnit), "2");
    select(npnws, mgnit);
    expect("a submarine makes one attack (4.3)", act("atk", "ASW"), false);
    rig(2);
    act("done", "");
    act("pass", "Air");

    // Air units fly out from their airfield or carrier and back (5.4): a carrier's A-6 takes off and lands again
    rig(2);
    final GamePiece crsea = place(gm, "CV CRSEA", hex(3019));
    final Point coral = displayPoint("Coral Sea (US) Carrier Display"), roos = displayPoint("Roosevelt (US) Carrier Display");
    final GamePiece a6 = slot(gm, "ATK A-6"), f14 = slot(gm, "INT F-14");
    map.placeOrMerge(a6, coral);
    map.placeOrMerge(f14, roos);
    final GamePiece f16a = place(gm, "NO INT F-16", hex(3720)), f16b = place(gm, "NO INT F-16", hex(3720));
    act("declare", "Air");
    refused("RSVLT is in a fiord hex", drag(1028, f14), "Carrier-based air units cannot be activated in a fiord hex");
    expect("the A-6 takes off from CRSEA", drag(3021, a6), true);
    logged("from the carrier's hex", movesLog(), "2 hexes");
    act("done", "");
    expect("no Done while it is out", refusal().contains("ATK A-6 must first end its flight on its carrier"), true);
    refused("another activation first", drag(3026, f16a, f16b), "ATK A-6 must first end its flight on its carrier");
    refused("too far to get home", drag(1825, a6), "could not get back to its carrier");
    expect("the A-6 lands on its carrier", dragTo(map, coral, a6), true);
    logged("landed", movesLog(), "lands ATK A-6 on its carrier");
    // Bombing (10.5): two Norwegian F-16s from Orland, flying as attack units (10.2), over KIEV and TULA; Defense
    // modifier 6 damages one of them first
    select(f16a, f16b);
    expect("they fly as attack units", act("role", "ATK"), true);
    expect("to KIEV and TULA", drag(3026, f16a, f16b), true);
    detect(kiev);
    select(f16a, f16b, kiev, tula);
    expect("Bombing attack", act("atk", "Bombing"), true);
    rigAttack(9, 9, 0);
    expect("Fire", act("atkFire", ""), true);
    logged("the Defense", lastLog(), "Soviet's Defense: Area Anti-Air 10, the targets' Close Anti-Air 13; total 23, column 21-27. Die 9 (-1, no target in a Task Group or Force): Defense modifier 6 (10.5).");
    logged("a hit on the attackers", lastLog(), "1 air unit of the attacking stack must be damaged (10.5 step 6)");
    expect("the player picks it", act("atkHit", f16a.getId()), true);
    expect("F-16 flipped", face(f16a), "2");
    logged("re-shared", cardText(), "Bombing attack, 60 points: CV KIEV 30, CG TULA 30.");
    expect("resolve", act("atkFire", ""), true);
    logged("KIEV damaged", lastLog(), "CV KIEV (Defense 6) attacked with 30 points: die 9 -6 Defense modifier = 3, column 28-35: result 3: damaged (11.1).");
    logged("TULA unharmed", lastLog(), "CG TULA (Defense 5) attacked with 30 points: die 0 -6 Defense modifier = -6, column 28-35: result 0: no effect (11.1).");
    expect("KIEV flipped", face(kiev), "2");
    act("done", "");
    expect("no Done while the F-16s are out", refusal().contains("must first end their flight at a friendly airfield"), true);
    expect("back to Orland", drag(3720, f16a, f16b), true);
    expect("Done", act("done", ""), true);
    select();
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  static Object call(String cls, String method, Class<?>[] types, Object... args) {
    try {
      final java.lang.reflect.Method m = play.getClassLoader().loadClass(cls).getDeclaredMethod(method, types);
      m.setAccessible(true);
      return m.invoke(null, args);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static int distance(int a, int b) { return (Integer) call("fleet.Terrain", "distance", new Class<?>[] {int.class, int.class}, a, b); }

  /** The nearest hex to `from` that is exactly four hexes from `cap`, reached on a line that comes no nearer before it. */
  @SuppressWarnings("unchecked")
  static int edgeOfCap(int from, int cap) {
    int best = -1, bd = 999;
    for (int c = 1; c < 50; c++) {
      for (int r = 1; r < 60; r++) {
        final int h = c * 1000 + r;
        if (distance(cap, h) != 4 || distance(from, h) >= bd) continue;
        final java.util.List<Integer> line = (java.util.List<Integer>) call("fleet.Attack", "line", new Class<?>[] {int.class, int.class}, from, h);
        boolean clear = true;
        for (int i = 1; i < line.size() - 1; i++) if (distance(cap, line.get(i)) <= 4) clear = false;
        if (clear) { best = h; bd = distance(from, h); }
      }
    }
    return best;
  }

  static boolean moveKey(int key, GamePiece... ps) {
    final boolean ok = (Boolean) call("fleet.Moves", "moveTo", new Class<?>[] {java.util.List.class, int.class}, java.util.Arrays.asList(ps), key);
    System.out.println("  move: " + (ok ? movesLog() : "refused: " + refusal()));
    return ok;
  }

  /**
   * Combat Air Patrol (8.0): NATO's F-14s and E2 from Coral Sea on CAP over their carrier (the marker's "CAP & AEW"
   * side), a Soviet strike stopped four hexes away, the Aircraft Carrier CAP Chart (19 x 1/4 = 5, the rule book's own
   * example), the CAP row of the Air-to-Air table, the defender's losses shared out, the "r" sending the strike home
   * (8.4), and the CAP Landing Phase.
   */
  @SuppressWarnings("unchecked")
  static void cap(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      final java.lang.reflect.Field f = play.getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).clear();
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    final GamePiece crsea = place(gm, "CV CRSEA", hex(3020));
    final Point coral = displayPoint("Coral Sea (US) Carrier Display");
    final GamePiece f14a = slot(gm, "INT F-14"), f14b = slot(gm, "INT F-14"), e2 = slot(gm, "AEW E2"), a6 = slot(gm, "ATK A-6");
    for (GamePiece u : new GamePiece[] {f14a, f14b, e2, a6}) map.placeOrMerge(u, coral);
    final GamePiece t16 = place(gm, "ATK T16-C", hex(3806)), m31 = place(gm, "INT M31", hex(3806));
    act("next", "");
    until(gm, "G.");
    final Point on1 = displayPoint("NATO CAP Display, On CAP 1");
    refused("an ATK unit flies no CAP", dragTo(map, on1, a6), "is not an INT or AEW unit");
    expect("F-14s and E2 on CAP", dragTo(map, on1, f14a, f14b, e2), true);
    final GamePiece mk = named("CAP 1", "NATO");
    expect("CAP 1 over Coral Sea", mk != null && at(mk, 3020), true);
    expect("its CAP & AEW side", face(mk), "2");
    rig(1);
    until(gm, "K.");
    expect("Soviet first", prop(gm, "Play").contains("|Soviet|1|"), true);
    act("declare", "Air");
    final int edge = edgeOfCap(hexKey(3806), hexKey(3020));
    expect("a hex four from the CAP", edge > 0, true);
    expect("the strike flies in", moveKey(edge, t16, m31), true);
    expect("stopped by the CAP", movesLog().contains("within range of NATO's CAP 1: NATO may attack them now, or let them pass (8.2)"), true);
    expect("no move while NATO decides", moveKey(hexKey(3806), t16, m31), false);
    try {
      final java.lang.reflect.Field f = play.getClassLoader().loadClass("fleet.Cap").getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).add(9);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    expect("CAP 1 attacks", act("capAtk", mk.getId()), true);
    expect("the CAP chart", lastLog().contains("5 (19 x 1/4 at 4 hexes with an AEW unit, rounded up: Aircraft Carrier CAP Chart) to 12, the CAP column 1-3. NATO rolls 9: 0/2r (10.7)."), true);
    expect("Soviet shares out its losses", act("capLoss", m31.getId()), true);
    expect("both on M31", act("capLoss", m31.getId()), true);
    expect("M31 destroyed", m31.getMap() == null, true);
    expect("the strike went home (half its allowance or less)", at(t16, 3806), true);
    rig(1);
    expect("Done", act("done", ""), true);
    until(gm, "M.");
    expect("the F-14s land on Coral Sea", where(f14a), "Coral Sea (US) Carrier Display");
    expect("CAP 1 comes off", named("CAP 1", "NATO") == null, true);
    select();
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }


  // ------------------------------------------------------------------ logistics (20.0)

  /** One counter drawn alone, three times its size, to a picture (for a look at its markers). */
  static void drawPiece(GamePiece p, String file) {
    final java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(300, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB);
    final java.awt.Graphics2D g = im.createGraphics();
    g.setColor(java.awt.Color.WHITE);
    g.fillRect(0, 0, 300, 300);
    p.draw(g, 150, 150, null, 3.0);
    g.dispose();
    try { javax.imageio.ImageIO.write(im, "png", new java.io.File(file)); } catch (java.io.IOException e) { throw new RuntimeException(e); }
  }

  static int left(GamePiece p, String k) {
    return (Integer) call("fleet.Logi", "left", new Class<?>[] {GamePiece.class, String.class}, p, k);
  }

  /**
   * The Advanced Game's set-up (28.3) at Preparedness Level Low, without Logistics: the rigid set-up units at their
   * bases (no replenishment units), the free set-up turns by die roll, the lit hexes and the restrictions (zones, bases,
   * enemy units, submarines alone), a misplaced group moved again, the strategy, and on to Game Turn 1.
   */
  @SuppressWarnings("unchecked")
  static void advanced(GameModule gm) {
    for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) for (GamePiece p : m.getPieces()) m.removePiece(p);
    call("fleet.Logi", "enable", new Class<?>[] {boolean.class}, false);
    final Class<?> dc;
    try { dc = play.getClassLoader().loadClass("fleet.Deploy"); }
    catch (ClassNotFoundException e) { throw new RuntimeException(e); }
    final java.util.Deque<Integer> dice;
    try {
      final java.lang.reflect.Field f = dc.getDeclaredField("rigged");
      f.setAccessible(true);
      dice = (java.util.Deque<Integer>) f.get(null);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    dice.clear();
    dice.add(3); dice.add(5); dice.add(4);   // Commando markers NATO 3, Soviet 5; the first free set-up roll even: NATO
    call("fleet.Play", "reset", new Class<?>[] {String.class, int.class}, "Advanced", 36);
    call("fleet.Deploy", "start", new Class<?>[] {String.class, boolean.class, int.class, boolean.class}, "Low", false, 2, false);
    final String start = (String) staticField(dc, "lastLog");
    // the set-up log names aircraft (INT Y36, RCN B12): counter names, not grid squares, so contains() only here
    expect("logged: " + "Commando markers", start.contains("NATO rolls 3, Soviet rolls 5"), true);
    expect("logged: " + "Parachute markers", start.contains("NATO 3, Soviet 9"), true);
    expect("logged: " + "Murmansk's rigid set-up", start.contains("Soviet sets up at Murmansk: CV BAKU, CG KURSK"), true);
    expect("logged: " + "Y36 on the Kiev's display", start.contains("on the Kiev Carrier Display: INT Y36"), true);
    expect("logged: " + "first free set-up roll", start.contains("the die rolls 4 (even), NATO sets up one surface group or one submarine"), true);
    expect("no replenishment units without Logistics", named("ST KLKYN", "Soviet") == null, true);
    expect("Baku at Murmansk", named("CV BAKU", "Soviet") != null && at(named("CV BAKU", "Soviet"), 3805), true);
    expect("the card shows the set-up", Play_where().contains("NATO still to set up"), true);
    expect("Soviet may not pick now", act("dpSel", "SL1"), false);
    expect("NATO picks Surface Group 1", act("dpSel", "NL1"), true);
    expect("Surface Group 1 on the card", Play_where().contains("Surface Group 1: CA DD IROQS, WG DD MLDR, FF BGLEY, UK FF ACTVE, NE FF KRNTR. Any sea or drift ice hex except in the Barents Sea Zone"), true);
    final java.util.Map<Integer, Integer> lit = (java.util.Map<Integer, Integer>) call("fleet.Deploy", "lit", new Class<?>[0]);
    expect("hexes are lit", lit.size() > 100, true);
    snapCard("out/advanced-setup.png", hex(2920));
    expect("no Barents Sea hex lit", lit.containsKey(hexKey(3102)), false);
    expect("not next to Tromso", lit.containsKey(hexKey(3310)), false);
    refused("a Barents Sea hex", act("dpPlace", "NL1:" + hexKey(3102)), "Barents Sea Zone");
    dice.add(1);   // the next roll odd: Soviet
    expect("Surface Group 1 in the Norwegian Sea", act("dpPlace", "NL1:" + hexKey(2920)), true);
    final String placed = (String) staticField(dc, "lastLog");
    logged("logged by zone", placed, "NATO sets up Surface Group 1 (CA DD IROQS, WG DD MLDR, FF BGLEY, UK FF ACTVE, NE FF KRNTR)");
    logged("the next roll", placed, "the die rolls 1 (odd), Soviet sets up");
    expect("Iroquois there", at(named("CA DD IROQS", "NATO"), 2920), true);
    expect("Soviet picks Surface Group 1", act("dpSel", "SL1"), true);
    refused("next to NATO units", act("dpPlace", "SL1:" + hexKey(2921)), "next to a hex with enemy units");
    dice.add(0);
    expect("Soviet Surface Group 1 in the Barents Sea", act("dpPlace", "SL1:" + hexKey(3102)), true);
    expect("the Soviet player moves it again", act("dpSel", "SL1"), true);
    expect("moved one hex", act("dpPlace", "SL1:" + hexKey(3002)), true);
    expect("Kiev moved", at(named("CV KIEV", "Soviet"), 3002), true);
    logged("logged as a move", (String) staticField(dc, "lastLog"), "moves Surface Group 1");
    // the rest, each to the first hex it may go to, the die alternating
    int guard = 0;
    while (guard++ < 80) {
      final Object st = call("fleet.Deploy", "st", new Class<?>[0]);
      final String turn = (String) field(st, "turn");
      if (turn.isEmpty()) break;
      final java.util.List<?> left = (java.util.List<?>) call("fleet.Deploy", "left", new Class<?>[] {st.getClass(), String.class}, st, turn);
      final Object it = left.get(0);
      final java.util.List<Integer> where = (java.util.List<Integer>) call("fleet.Deploy", "eligible", new Class<?>[] {it.getClass(), st.getClass()}, it, st);
      dice.add(guard % 2);
      if (!act("dpPlace", field(it, "id") + ":" + where.get(where.size() / 2))) { expect("set up " + field(it, "id"), refusal(), ""); break; }
    }
    expect("the free set-up is complete", Play_where().contains("Free set-up complete"), true);
    expect("submarines are alone", subsAlone(), true);
    refused("no strategy yet", act("dpEnd", ""), "chooses his original strategy");
    expect("the Soviet strategy", act("dpStrat", "Restricted"), true);
    expect("the Original Strategy marker", named("OSS", null) != null, true);
    expect("on to Game Turn 1", act("dpEnd", ""), true);
    expect("the set-up is over", Play_where().contains("ready to begin"), true);
    // High, with Logistics and "Bringing in the French": the replenishment units and the article's deployment
    pick(gm, true);
    for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) for (GamePiece p : m.getPieces()) m.removePiece(p);
    dice.clear();
    dice.add(2); dice.add(2); dice.add(0);
    call("fleet.Play", "reset", new Class<?>[] {String.class, int.class}, "Advanced", 36);
    call("fleet.Logi", "enable", new Class<?>[] {boolean.class}, true);
    call("fleet.Deploy", "start", new Class<?>[] {String.class, boolean.class, int.class, boolean.class}, "High", true, 3, true);
    final String fr = (String) staticField(dc, "lastLog");
    expect("logged: the French deployment", fr.contains("Bringing in the French"), true);
    expect("logged: Cherbourg", fr.contains("NATO sets up at Cherbourg: DD VIENE, DD DGRSE, FF DCING, FF BOUAN, CG JDARC"), true);
    expect("logged: Pechenga's replenishment units", fr.contains("ST KLKYN"), true);
    expect("the French surface group on the card", Play_where().contains("Surface Group 3 (French)"), true);
    expect("NATO picks the French group", act("dpSel", "NLF1"), true);
    expect("its units and where", Play_where().contains("Surface Group 3 (French): CG CLBRT, DD JBART, DD DUQNE, DD PQUET, FF DORVS, FF INVLE. Any sea hex within six hexes of Brest"), true);
    final java.util.Map<Integer, Integer> nearBrest = (java.util.Map<Integer, Integer>) call("fleet.Deploy", "lit", new Class<?>[0]);
    boolean within = !nearBrest.isEmpty();
    for (int h : nearBrest.keySet()) within &= (Integer) call("fleet.Terrain", "distance", new Class<?>[] {int.class, int.class}, h, 45044) <= 6;
    expect("lit hexes all within six of Brest", within, true);
    snapCard("out/advanced-french.png", hex(4544));
    dice.add(1);
    expect("set up near Brest", act("dpPlace", "NLF1:" + nearBrest.keySet().iterator().next()), true);
    call("fleet.Logi", "enable", new Class<?>[] {boolean.class}, false);
    call("fleet.Play", "reset", new Class<?>[] {String.class, int.class}, "Advanced", 0);
    pick(gm, false);
  }

  static boolean subsAlone() {
    for (GamePiece p : all()) {
      if (!"Submarine".equals(p.getProperty("Group")) || p.getMap() != map) continue;
      final int h = (Integer) call("fleet.Terrain", "hexAt", new Class<?>[] {Point.class}, p.getPosition());
      if (call("fleet.Terrain", "base", new Class<?>[] {int.class}, h) != null) continue;   // rigid set-up in port
      for (GamePiece q : all()) {
        if (q == p || q.getMap() != map || q.getProperty("Group") == null || !p.getProperty("Side").equals(q.getProperty("Side"))) continue;
        if (q.getProperty("Group").toString().equals("Air")) continue;
        final int k = (Integer) call("fleet.Terrain", "hexAt", new Class<?>[] {Point.class}, q.getPosition());
        if ((Integer) call("fleet.Terrain", "distance", new Class<?>[] {int.class, int.class}, h, k) <= 1
            && (Boolean) call("fleet.Terrain", "onMap", new Class<?>[] {int.class}, k)) {
          System.out.println("  not alone: " + p.getName() + " and " + q.getName());
          return false;
        }
      }
    }
    return true;
  }

  /** The map's window round a point, with the card in its corner, to a picture (for checking by eye). */
  static void snapCard(String file, Point centre) {
    try {
      map.centerAt(centre);
      final java.awt.Rectangle v = map.getView().getVisibleRect();
      final int w = Math.max(900, v.width), h = Math.max(1000, v.height);
      final java.awt.Rectangle r = new java.awt.Rectangle(v.x, v.y, w, h);
      final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
      final java.awt.Graphics2D g = img.createGraphics();
      g.translate(-r.x, -r.y);
      for (int i = 0; i < 3; i++) { map.paintRegion(g, r, map.getView()); Thread.sleep(300); }
      g.dispose();
      javax.imageio.ImageIO.write(img, "png", new java.io.File(file));
    }
    catch (Exception e) { throw new RuntimeException(e); }
  }

  static String Play_where() { return (String) call("fleet.Play", "where", new Class<?>[0]); }

  static Object staticField(Class<?> c, String name) {
    try { final java.lang.reflect.Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(null); }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  static Object field(Object o, String name) {
    try { final java.lang.reflect.Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o); }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
  }

  /**
   * The optional Logistics rules (20.0), on the rosters read from Mark's spreadsheet: an intensive SSM attack checks
   * off two SSM boxes and multiplies the value by 1 1/2 (20.2), the defender's Area Anti-Air an AAA box each (20.2),
   * the Out of Ammo marker (20.7) on the counter; the Fuel Phase (20.5); the Replenishment Phase at sea (an AP to
   * rearm, an FP to refuel) and in port, the replenishing unit upside down and not activated (20.6).
   */
  @SuppressWarnings("unchecked")
  static void logistics(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      final java.lang.reflect.Field f = play.getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).clear();
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    for (VASSAL.build.module.Map m : gm.getComponentsOf(VASSAL.build.module.Map.class)) for (GamePiece p : m.getPieces()) m.removePiece(p);
    call("fleet.Logi", "enable", new Class<?>[] {boolean.class}, true);
    expect("the option is on", prop(gm, "Logistics"), "on");
    final GamePiece byrd = place(gm, "DD BYRD", hex(3020));
    final GamePiece frnze = place(gm, "CG FRNZE", hex(3022));
    final GamePiece ottuk = place(gm, "DD OTTUK", hex(3805));
    expect("Byrd's roster: 2 SSM boxes", left(byrd, "ssm"), 2);
    expect("Byrd's roster: 3 Fuel boxes", left(byrd, "fuel"), 3);
    expect("Frunze: unlimited fuel", left(frnze, "fuel") > 100, true);
    act("next", "");
    rig(2);
    until(gm, "K.");
    act("declare", "Surface");
    detect(frnze);
    select(byrd, frnze);
    logged("the roster on the card", cardText(), "DD BYRD: Fuel 3/3, SSM 2/2, ASW 4/4, AAA 3/3.");
    expect("SSM attack", act("atk", "SSM"), true);
    expect("not fired at once: a choice to make", prop(gm, "Attack").isEmpty(), false);
    expect("intensive offered", act("atkMode", "0:1i"), true);
    logged("intensive", lastLog(), "DD BYRD will make an intensive attack, value 12 (20.2, 20.3).");
    rigAttack(3, 9);
    expect("Fire", act("atkFire", ""), true);
    logged("two SSM boxes", lastLog(), "Logistics Roster: DD BYRD checks off 2 SSM boxes, 0 of 2 left (20.2): it is out of that ammunition (20.7).");
    logged("Frunze's AAA", lastLog(), "Logistics Roster: CG FRNZE checks off 1 AAA box, 9 of 10 left (20.2).");
    expect("Out of Ammo marker", prop(gm, "OOS"), "|DD BYRD=1|");
    expect("drawn on Byrd", String.valueOf(byrd.getProperty("SupplyLevel")), "2");
    expect("not on Frunze", String.valueOf(frnze.getProperty("SupplyLevel")), "1");
    drawPiece(byrd, "out/logistics-ooa.png");
    rig(2);
    act("done", "");
    until(gm, "N.");
    logged("the Fuel Phase", lastLog(), "Fuel Phase: one Fuel box checked off for each surface unit with Fuel boxes, moved or not (20.5)");
    expect("Byrd 2 of 3", left(byrd, "fuel"), 2);
    expect("Ottuk 4 of 5", left(ottuk, "fuel"), 4);
    expect("Frunze unlimited", lastLog().contains("CG FRNZE"), false);
    until(gm, "I.");
    final GamePiece cmden = place(gm, "CS CMDEN", hex(3020));
    select(byrd);
    logged("the card in the Replenishment Phase", cardText(), "Replenishment Phase: select a unit to see how it can replenish (20.6).");
    expect("Camden rearms Byrd", act("lgSea", cmden.getId() + ":" + byrd.getId() + ":ammo"), true);
    logged("rearmed", lastLog(), "at sea: SSM boxes erased; CS CMDEN checks off one AP box, 25 of 26 left, 1 of 4 this phase");
    expect("Byrd's SSMs back", left(byrd, "ssm"), 2);
    expect("Out of Ammo marker off", prop(gm, "OOS"), "");
    expect("Camden refuels Byrd", act("lgSea", cmden.getId() + ":" + byrd.getId() + ":fuel"), true);
    expect("Byrd's fuel back", left(byrd, "fuel"), 3);
    expect("Byrd upside down", String.valueOf(byrd.getProperty("UpsideLevel")), "2");
    drawPiece(byrd, "out/logistics-upside.png");
    select(ottuk);
    expect("Ottuk replenishes in port at Murmansk", act("lgPort", ottuk.getId()), true);
    logged("in port", lastLog(), "Soviet replenishes DD OTTUK in port at Murmansk: Fuel boxes erased");
    expect("Ottuk's fuel back", left(ottuk, "fuel"), 5);
    expect("only once in port", act("lgPort", ottuk.getId()), false);
    rig(2);
    until(gm, "K.");
    act("declare", "Surface");
    refused("Byrd replenished", drag(3021, byrd), "DD BYRD replenished in the Replenishment Phase: it is not activated in this Action Phase (20.6)");
    rig(2);
    act("done", "");
    until(gm, "L.");
    expect("turned back after the Action Phase", String.valueOf(byrd.getProperty("UpsideLevel")), "1");
    call("fleet.Logi", "enable", new Class<?>[] {boolean.class}, false);
    select();
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  // ------------------------------------------------------------------ detection (9.0) and the tracks

  static void select(GamePiece... ps) {
    VASSAL.counters.KeyBuffer.getBuffer().clear();
    for (GamePiece p : ps) VASSAL.counters.KeyBuffer.getBuffer().add(p);
  }

  static int markers(String side) {
    int n = 0;
    for (GamePiece p : all()) if ("Detect".equals(p.getName()) && side.equals(p.getProperty("Side"))) n++;
    return n;
  }

  static GamePiece named(String name, String side) {
    for (GamePiece p : all()) if (name.equals(p.getName()) && (side == null || side.equals(p.getProperty("Side")))) return p;
    return null;
  }

  @SuppressWarnings("unchecked")
  static void detection(GameModule gm) {
    try {
      final Class<?> sc = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
        .filter(c -> c.getClass().getName().equals("fleet.Scenarios")).findFirst().orElseThrow().getClass();
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      sc.getMethod("setUp", int.class).invoke(null, 1);
      for (GamePiece p : map.getPieces()) map.removePiece(p);
      final java.lang.reflect.Field f = sc.getClassLoader().loadClass("fleet.Detect").getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).add(3);
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    final GamePiece scott = place(gm, "DD SCOTT", hex(3020));
    final GamePiece knox = place(gm, "FF KNOX", hex(3020));
    final GamePiece stein = place(gm, "FF STEIN", hex(3017));
    final GamePiece tula = place(gm, "CG TULA", hex(3022));
    final GamePiece ukrna = place(gm, "SB UKRNA", hex(3015));
    final GamePiece p3 = place(gm, "NO RCN P-3", hex(3313));
    final GamePiece t95 = place(gm, "RCN T95-F", hex(3805));
    final String NS = "Norwegian Sea Zone";
    act("next", "");
    expect("the Game Turn marker on the Game Turn Track", where(named("Game Turn", null)), "Game Turn 1 (AM)");
    expect("T95-F reconnoitres", toBox(gm, "Soviet", NS, "Reconnaissance", t95), true);
    expect("P-3 reconnoitres", toBox(gm, "NATO", NS, "Reconnaissance", p3), true);
    act("next", ""); act("next", ""); act("next", "");
    logged("the Strategic Detection Segment", card(), "Click to detect");
    // click to detect: the Soviet player selects the NATO stack, then its button
    select(scott);
    expect("Strategic Detection by clicking", act("sdetect", ""), true);
    expect("the stack's Strategic Detection marker", detectAt(3020, "NATO"), 2);
    expect("one marker for the stack", markers("NATO"), 1);
    expect("T95-F to base", where(t95), NS + ": Return to Base, 1 Zone");
    expect("logged", lastLog().contains("detects NATO's DD SCOTT, FF KNOX"), true);
    select(ukrna);
    expect("NATO tries for the submarine", act("stry", ""), true);
    logged("the roll", lastLog(), "the die rolls 3 on the Submarine Detection Table, column Soviet SB (9.2)");
    logged("the table read by the module", lastLog(), "D: SB UKRNA is detected");
    map.centerAt(hex(3018));
    picture("out/detect-card.png");
    expect("the submarine's Strategic marker", detectAt(3015, "Soviet"), 2);
    expect("P-3 to base", where(p3), NS + ": Return to Base, Occupy");
    select();
    act("next", "");
    until(gm, "J.");
    expect("Local Detection Phase: TULA in SCOTT's zones", detectAt(3022, "Soviet"), 1);
    try {
      final java.lang.reflect.Field f = play.getDeclaredField("rigged");
      f.setAccessible(true);
      ((java.util.Deque<Integer>) f.get(null)).clear();
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    rig(2);
    until(gm, "K.");
    // the Action Phase: NATO first; a detected stack splits (both parts stay detected, 9.3)
    expect("NATO first", prop(gm, "Play").contains("|1|NATO|2|"), true);
    act("declare", "Surface");
    expect("KNOX leaves SCOTT", drag(3019, knox), true);
    expect("SCOTT keeps its marker", detectAt(3020, "NATO"), 2);
    expect("KNOX takes one with it", detectAt(3019, "NATO"), 2);
    expect("STEIN joins KNOX", drag(3019, stein), true);
    expect("one marker in the hex", markers("NATO"), 2);
    rig(2);
    act("done", "");
    expect("NATO's Action Segment marker on the track", where(named("Surf Phase", "NATO")), "Actions: 1");
    act("pass", "Air");
    expect("the Soviet pass marker on the track", where(named("Air Phase", "Soviet")), "Actions: 2");
    logged("STEIN ended the segment with detected units (9.3)", lastLog(), "FF STEIN ended the Action Segment with detected surface units");
    until(gm, "L.");
    expect("the Action Segment markers come off", named("Surf Phase", "NATO") == null && named("Air Phase", "Soviet") == null, true);
    expect("TULA keeps its Local marker: still in NATO's zones", detectAt(3022, "Soviet"), 1);
    // the NATO ships leave the map: TULA's Local marker comes off at the next Local Detection Removal Phase
    act("next", "");
    for (GamePiece p : new GamePiece[] {scott, knox, stein}) new VASSAL.command.RemovePiece(p).execute();
    until(gm, "L.");
    expect("TULA's Local marker off (9.5)", detectAt(3022, "Soviet"), 0);
    expect("the markers of the units gone come off too", markers("NATO"), 0);
    expect("Game Turn 2 on the track", where(named("Game Turn", null)), "Game Turn 2 (PM)");
    until(gm, "P.");
    dragTo(map, hex(3805), t95);
    dragTo(map, hex(3313), p3);
    until(gm, "Q.");
    expect("Strategic markers off in the Night (9.5)", detectAt(3015, "Soviet"), 0);
    // a game saved before v0.7.4: markers with no status are read as the status
    GamePiece m = null;
    for (PieceSlot ps : gm.getAllDescendantComponentsOf(PieceSlot.class)) {
      if ("Detect".equals(ps.getConfigureName()) && "Soviet".equals(ps.getPiece().getProperty("Side"))) m = PieceCloner.getInstance().clonePiece(ps.getPiece());
    }
    map.placeOrMerge(m, ukrna.getPosition());
    gm.getMutableProperty("Detected").setPropertyValue("");
    select(ukrna);
    try {
      final Class<?> d = play.getClassLoader().loadClass("fleet.Detect");
      final java.lang.reflect.Method lv = d.getDeclaredMethod("level", GamePiece.class);
      lv.setAccessible(true);
      expect("an old save's marker is the submarine's", lv.invoke(null, ukrna), "L");
    }
    catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    select();
    for (GamePiece p : map.getPieces()) map.removePiece(p);
  }

  // ------------------------------------------------------------------ the Counters window

  /** Lays out a component tree that is not on screen (headless): each container, then its children. */
  static void lay(java.awt.Component c) {
    if (!(c instanceof java.awt.Container)) return;
    final java.awt.Container k = (java.awt.Container) c;
    k.doLayout();
    for (java.awt.Component d : k.getComponents()) if (d.isVisible()) lay(d);
  }

  static <T extends java.awt.Component> java.util.List<T> find(java.awt.Component c, Class<T> k, java.util.List<T> out) {
    if (k.isInstance(c)) out.add(k.cast(c));
    if (c instanceof java.awt.Container) for (java.awt.Component d : ((java.awt.Container) c).getComponents()) find(d, k, out);
    return out;
  }

  /**
   * The Counters window (Mark, 2026-12-05: easy to read and navigate): tabs by side, kind, nation and type, each
   * page a grid. Pictures of two pages for a look: out/palette-nato.png and out/palette-soviet.png.
   */
  static void palette(GameModule gm) {
    final VASSAL.build.module.PieceWindow pw = gm.getComponentsOf(VASSAL.build.module.PieceWindow.class).get(0);
    final javax.swing.JPanel holder = new javax.swing.JPanel(new java.awt.BorderLayout());
    holder.add(pw.getComponent());
    pw.getComponent().setVisible(true);
    holder.setSize(480, 560);
    final String[][] shots = {{"NATO", "Surface ships", "United Kingdom", "Destroyers", "out/palette-nato.png"},
                              {"Soviet", "Submarines", "Nuclear (SN)", "", "out/palette-soviet.png"}};
    for (String[] shot : shots) {
      javax.swing.JTabbedPane tp = find(holder, javax.swing.JTabbedPane.class, new java.util.ArrayList<>()).get(0);
      for (int k = 0; k < 4 && !shot[k].isEmpty(); k++) {
        expect("a tab " + shot[k], tp.indexOfTab(shot[k]) >= 0, true);
        tp.setSelectedIndex(Math.max(0, tp.indexOfTab(shot[k])));
        if (k < 3 && !shot[k + 1].isEmpty()) tp = find(tp.getSelectedComponent(), javax.swing.JTabbedPane.class, new java.util.ArrayList<>()).get(0);
      }
      lay(holder);
      lay(holder);
      final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(480, 560, java.awt.image.BufferedImage.TYPE_INT_RGB);
      final java.awt.Graphics2D g = img.createGraphics();
      holder.printAll(g);
      g.dispose();
      try { javax.imageio.ImageIO.write(img, "png", new java.io.File(shot[4])); } catch (java.io.IOException e) { throw new RuntimeException(e); }
    }
  }
}
