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

  /** The centre of the hex with the rule book's number CCRR (layout.hex_centre). */
  static Point hex(int number) {
    final int c = number / 100, r = number % 100;
    return new Point(64 + c * 96, (int) Math.round(r * 109 + (c % 2 == 1 ? 54.5 : 0)));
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
    expect("counters in the palette", gm.getAllDescendantComponentsOf(PieceSlot.class).size(), 352);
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
    for (int h : new int[] {2106, 2119, 3313, 1050}) {
      expect("hex " + h + " snaps to its centre", map.snapTo(hex(h)).distance(hex(h)) <= 1, true);
    }

    // places are named by sea zone and display box, never by hex number
    final String[][] places = {
      {"2106", "Svalbard Zone"}, {"3605", "Barents Sea Zone"}, {"2119", "Greenland Sea Zone"},
      {"3313", "Norwegian Sea Zone"}, {"2020", "Iceland Zone"}, {"3030", "British Isles Zone"},
      {"1040", "Labrador Sea Zone"}, {"2040", "North Atlantic Zone"},
      {"0507", "NATO Task Force Display, TF3 box 5"}, {"4228", "Kiev Carrier Display"},
      {"4328", "Kiev Carrier Display"}, {"1050", "Game Turn 12 (Night)"}, {"0000", "the map margin"},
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
    final GamePiece fr = place(gm, "FR DD JBART", hex(4046));
    expect("FR DD JBART placed in", loc(fr), "Biscay Zone");
    logged("French flip", key(fr, KeyEvent.VK_F), "flips FR DD JBART in Biscay Zone (now reverse side)");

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
  }
}
