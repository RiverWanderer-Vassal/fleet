package fleet;

import VASSAL.build.Buildable;
import VASSAL.build.module.Map;
import VASSAL.build.module.map.Zoomer;

/**
 * Vassal's Zoomer without its toolbar buttons (Mark, 2026-12-04: no toolbar zoom buttons): the map's own buttons down
 * its right edge zoom in, out and to the whole map (Buttons), and the zoom keys and levels stay as the Zoomer sets them.
 * On the main map the mouse wheel is the map's own (FleetMap): Ctrl or Cmd + wheel zooms smoothly about the pointer.
 */
public class ZoomKeys extends Zoomer {
  @Override
  public void addTo(Buildable b) {
    super.addTo(b);
    if (!(b instanceof Map)) return;
    final javax.swing.JComponent bar = ((Map) b).getToolBar();
    for (javax.swing.JComponent c : new javax.swing.JComponent[] {zoomInButton, zoomOutButton, zoomPickButton}) {
      if (c != null) bar.remove(c);
    }
    bar.revalidate();
    if (b instanceof FleetMap) ((FleetMap) b).ownWheel();
  }
}
