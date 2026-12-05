package fleet;

import VASSAL.build.module.Map;
import VASSAL.build.module.map.HighlightLastMoved;

import java.awt.Graphics;

/**
 * Vassal's highlight of the last piece moved, drawn on the tilted board in the standing views (Vassal's own draws it
 * where the piece would be on the flat map).
 */
public class LastMoved extends HighlightLastMoved {
  @Override
  public void draw(Graphics g, Map map) {
    if (!(map instanceof FleetMap) || !((FleetMap) map).custom() || lastMoved == null || !enabled) {
      super.draw(g, map);
      return;
    }
    if (lastMoved.getMap() != map || lastMoved.getParent() != null && lastMoved.getParent().getMap() != map) {
      lastMoved = null;
      return;
    }
    ((FleetMap) map).highlight(g, lastMoved, highlighter);
  }
}
