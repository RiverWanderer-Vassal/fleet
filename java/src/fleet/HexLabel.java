package fleet;

import VASSAL.build.module.Map;
import VASSAL.build.module.map.Drawable;
import VASSAL.counters.GamePiece;
import VASSAL.counters.PieceFinder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;

/**
 * The hex number as printed on the original 2nd Fleet map, shown when the pointer rests half a second on a hex and
 * not on a counter (Mark, 2026-12-06: "hex numbers per the original maps. mouse over for 500ms not on a piece,
 * displays the number zoomed to readable level (not obscuring pieces)"). It is drawn at a fixed size in window pixels
 * whatever the zoom, beside the pointer on the side where it covers no counter, and goes as soon as the pointer moves.
 * The numbers are CCRR, with even columns printed half a hex lower (layout.printed_hex); they are on the map only,
 * never in the chat log (core rule: no coordinates in player text).
 */
final class HexLabel implements Drawable {
  static final int DELAY_MS = 500;
  private static final Color FACE = new Color(255, 252, 240), EDGE = new Color(60, 60, 60), INK = new Color(20, 20, 20);
  private static final Font FONT = new Font(Font.SANS_SERIF, Font.BOLD, 20);

  private final FleetMap map;
  private final javax.swing.Timer timer;
  private Point rest;        // where the pointer rests, window coordinates
  private int hex = -1;      // the hex shown, or -1

  HexLabel(FleetMap map) {
    this.map = map;
    timer = new javax.swing.Timer(DELAY_MS, e -> show());
    timer.setRepeats(false);
  }

  /** The printed number of an internal hex key: even columns print one row less (layout.hex_number). */
  static String printed(int key) {
    final int c = Terrain.col(key), r = Terrain.row(key) - (c % 2 == 1 ? 0 : 1);
    return String.format("%02d%02d", c, r);
  }

  /** The pointer moved (or left, c == null): hide the number and start the half second again. */
  void moved(Point c) {
    rest = c;
    if (hex >= 0) { hex = -1; map.getView().repaint(); }
    if (c == null) timer.stop(); else timer.restart();
  }

  /** The hex under the resting pointer, if it is a map hex with no counter under the pointer and no card or button. */
  int hexAt(Point c) {
    if (c == null || map.buttons.hit(c) >= 0 || map.play.hit(c) != -3) return -1;
    final Point mp = map.componentToMap(c);
    if (mp == null || map.findPiece(mp, PieceFinder.PIECE_IN_STACK) != null) return -1;
    final int h = Terrain.hexAt(mp);
    return Terrain.onMap(h) ? h : -1;
  }

  private void show() {
    final int h = hexAt(rest);
    if (h != hex) { hex = h; map.getView().repaint(); }
  }

  int shown() { return hex; }

  @Override public boolean drawAboveCounters() { return true; }

  @Override
  public void draw(Graphics g0, Map m) {
    if (hex < 0 || rest == null || Boolean.getBoolean("vmcore.film")) return;
    final Graphics2D g = (Graphics2D) g0.create();
    try {
      final double os = g.getDeviceConfiguration().getDefaultTransform().getScaleX();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      final AffineTransform t = g.getTransform();   // drawn in window pixels: the drawing's scale undone
      t.scale(os, os);
      g.setTransform(t);
      g.setFont(FONT);
      final FontMetrics fm = g.getFontMetrics();
      final String s = printed(hex);
      final Rectangle r = place(fm.stringWidth(s) + 16, fm.getHeight() + 6);
      g.setColor(FACE); g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
      g.setColor(EDGE); g.setStroke(new BasicStroke(1.5f)); g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
      g.setColor(INK);
      g.drawString(s, r.x + (r.width - fm.stringWidth(s)) / 2, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
    }
    finally { g.dispose(); }
  }

  /** Beside the pointer, trying above right, above left, below right and below left for a place clear of counters. */
  Rectangle place(int w, int h) {
    final int gap = 14;
    final Rectangle vis = map.getView().getVisibleRect();
    final Rectangle[] tries = {
      new Rectangle(rest.x + gap, rest.y - gap - h, w, h), new Rectangle(rest.x - gap - w, rest.y - gap - h, w, h),
      new Rectangle(rest.x + gap, rest.y + gap, w, h), new Rectangle(rest.x - gap - w, rest.y + gap, w, h)};
    Rectangle fallback = null;
    for (Rectangle r : tries) {
      if (!vis.contains(r)) continue;
      if (fallback == null) fallback = r;
      if (clear(r)) return r;
    }
    return fallback != null ? fallback : tries[0];
  }

  /** No counter on the map under this window rectangle. */
  private boolean clear(Rectangle r) {
    for (GamePiece p : map.getPieces()) {
      final Rectangle b = p.boundingBox();
      final Point at = p.getPosition();
      b.translate(at.x, at.y);
      if (map.mapToComponent(b).intersects(r)) return false;
    }
    return true;
  }
}
