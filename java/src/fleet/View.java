package fleet;

import VASSAL.build.GameModule;
import VASSAL.build.module.Map;
import VASSAL.configure.Configurer;
import VASSAL.configure.DoubleConfigurer;
import VASSAL.configure.StringEnumConfigurer;
import VASSAL.preferences.Prefs;

import java.awt.Point;

/**
 * Each player's own view of the main map (Preferences, tab "2nd Fleet", and the View button on the map): the three
 * views of Mark's Commands &amp; Colors UE modules and Waterloo 200 (Mark, 2026-12-05: "the board rendering and
 * controls like in CCN-ue and now waterloo 200"), Flat, Standing (perspective) and Standing (isometric), and the camera
 * height of the standing views. They can be changed at any time in a game and change only the drawing.
 */
public final class View {
  private View() { }

  public static final String TAB = "2nd Fleet";
  public static final String PVIEW = "Fleet_View", PELEV = "Fleet_Elevation";
  public static final String[] VIEWS = {"Flat", "Standing, perspective", "Standing, isometric"};

  static void install() {
    final GameModule gm = GameModule.getGameModule();
    if (gm == null || gm.getPrefs() == null) return;
    final Prefs prefs = gm.getPrefs();
    if (prefs.getOption(PVIEW) != null) return;
    add(prefs, new StringEnumConfigurer(PVIEW, "View of the map", VIEWS));
    add(prefs, new DoubleConfigurer(PELEV, "Camera height in the standing views (degrees, 22 to 80; Alt + mouse wheel)",
                                    Tilt.DEFAULT_ELEVATION));
    if (prefs.getValue(PVIEW) == null || "".equals(prefs.getValue(PVIEW))) prefs.setValue(PVIEW, VIEWS[0]);
  }

  private static void add(Prefs prefs, Configurer c) {
    prefs.addOption(TAB, c);
    c.addPropertyChangeListener(e -> changed());
  }

  /** The view changed: each main map is resized and redrawn, the same place kept in the middle of its window. */
  static void changed() {
    for (Map m : Map.getMapList()) {
      if (m instanceof FleetMap) ((FleetMap) m).viewChanged(centres.get(m));
      else m.repaint();
    }
    centres.clear();
  }

  private static final java.util.Map<Map, Point> centres = new java.util.HashMap<>();

  static Object pref(String key) {
    final GameModule gm = GameModule.getGameModule();
    return gm == null || gm.getPrefs() == null ? null : gm.getPrefs().getValue(key);
  }

  public static void set(String key, Object value) {
    centres.clear();
    for (Map m : Map.getMapList()) if (m instanceof FleetMap && m.getView().isShowing()) centres.put(m, ((FleetMap) m).centre());
    GameModule.getGameModule().getPrefs().setValue(key, value);
    changed();
  }

  /** 0 Flat, 1 Standing (perspective), 2 Standing (isometric). */
  public static int mode() {
    final Object o = pref(PVIEW);
    for (int i = 1; i < VIEWS.length; i++) if (VIEWS[i].equals(o)) return i;
    return 0;
  }

  /** The next view, in turn (the View button on the map). */
  static void next() {
    set(PVIEW, VIEWS[(mode() + 1) % VIEWS.length]);
  }

  public static double elevation() {
    final Object o = pref(PELEV);
    double e = Tilt.DEFAULT_ELEVATION;
    if (o instanceof Number) e = ((Number) o).doubleValue();
    else if (o != null) try { e = Double.parseDouble(o.toString()); } catch (NumberFormatException ignored) { }
    return Math.max(Tilt.MIN_ELEVATION, Math.min(Tilt.MAX_ELEVATION, e));
  }

  static void setElevation(double deg) {
    final double e = Math.max(Tilt.MIN_ELEVATION, Math.min(Tilt.MAX_ELEVATION, deg));
    if (e != elevation()) set(PELEV, e);
  }
}
