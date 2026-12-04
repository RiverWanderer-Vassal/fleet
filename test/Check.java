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

  static void run(GameModule gm) {
    expect("counters in the palette", gm.getAllDescendantComponentsOf(PieceSlot.class).size(), 324);
    expect("map is empty at the start", all().size(), 0);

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

    final boolean custom = gm.getComponentsOf(VASSAL.build.AbstractConfigurable.class).stream()
      .anyMatch(c -> c.getClass().getName().endsWith(".Welcome"));
    expect("custom code loaded from the module", custom, !"false".equals(System.getProperty("expect.custom")));
  }
}
