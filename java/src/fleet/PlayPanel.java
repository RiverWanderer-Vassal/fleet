package fleet;

import VASSAL.build.module.Map;
import VASSAL.build.module.map.Drawable;
import VASSAL.counters.GamePiece;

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
import java.util.ArrayList;
import java.util.List;

/**
 * The Sequence of Play on the map ({@link Play}): a small card in the map's top left corner with the Game Turn, the
 * phase and what is to be done, wrapped (never cut off), and the choices open to this player under it, with Back
 * (the last move, or the last step, never across a die roll), and the last move refused, with the reason. Mark dislikes prompts in a bar across the top: this stays small, and a
 * player choosing which unit type to activate can also click one of his own units and choose there ({@link #pieceMenu}).
 */
final class PlayPanel implements Drawable {
  static final Color FACE = new Color(255, 250, 235, 230), EDGE = new Color(0x8c7a52), INK = new Color(0x2a1d0a),
                     KEY = new Color(0xb0402a);
  static final int PAD = 8, BTN_H = 22, GAP = 5;

  private final FleetMap map;
  private final List<Rectangle> hits = new ArrayList<>();
  private final List<Play.Choice> shown = new ArrayList<>();
  private Rectangle backAt, card;
  private int hover = -2;

  PlayPanel(FleetMap map) { this.map = map; }

  /** The card's width: wider while the Advanced Game is set up (its lists of units). */
  static int width() { return Deploy.active() ? 560 : 400; }

  private static Font font() { return new Font(Font.SANS_SERIF, Font.PLAIN, 12); }
  private static Font bold() { return new Font(Font.SANS_SERIF, Font.BOLD, 12); }

  /** The words wrapped to the width (Wrap, never truncate). */
  static List<String> wrap(String text, FontMetrics fm, int width) {
    if (text.contains("\n")) {   // one paragraph per line: steps and checkpoints each on their own
      final List<String> out = new ArrayList<>();
      for (String para : text.split("\n")) out.addAll(wrap(para, fm, width));
      return out;
    }
    final List<String> out = new ArrayList<>();
    StringBuilder line = new StringBuilder();
    for (String w : text.split(" ")) {
      final String t = line.length() == 0 ? w : line + " " + w;
      if (fm.stringWidth(t) > width && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(w); }
      else line = new StringBuilder(t);
    }
    if (line.length() > 0) out.add(line.toString());
    return out;
  }

  /** Lays the card out (window coordinates) for this text and these choices. */
  private void layout(FontMetrics fm) {
    hits.clear();
    shown.clear();
    final Rectangle v = map.getView().getVisibleRect();
    int y = v.y + PAD + 6 + (wrap(Play.where(), fm, width() - 2 * PAD).size() + refusal(fm).size()) * fm.getHeight() + GAP;
    y += previewHeight();
    int x = v.x + 10 + PAD;
    for (Play.Choice c : Play.choices()) {
      if (!Play.may(c.side)) continue;
      final int w = fm.stringWidth(c.label) + 16;
      if (x + w > v.x + 10 + width() - PAD && x > v.x + 10 + PAD) { x = v.x + 10 + PAD; y += BTN_H + GAP; }
      hits.add(new Rectangle(x, y, w, BTN_H));
      shown.add(c);
      x += w + GAP;
    }
    backAt = null;
    if (Play.canBack()) {
      final int w = fm.stringWidth("Back") + 16;
      if (x + w > v.x + 10 + width() - PAD) { x = v.x + 10 + PAD; y += BTN_H + GAP; }
      backAt = new Rectangle(x, y, w, BTN_H);
    }
    final boolean any = !hits.isEmpty() || backAt != null;
    card = new Rectangle(v.x + 10, v.y + 10, width(), y + (any ? BTN_H : 0) + PAD - (v.y + 10));
  }

  // ------------------------------------------------------------------ counters shown on the card (set-up, 28.3)

  static final int THUMB = 40, THUMB_GAP = 4;
  private final java.util.Map<String, GamePiece> thumbs = new java.util.HashMap<>();

  /** The counters of the group or submarine picked in the Advanced Game's set-up (Deploy.preview), as on the map. */
  private List<GamePiece> preview() {
    final List<GamePiece> out = new ArrayList<>();
    for (String[] n : Deploy.preview()) {
      final GamePiece p = thumbs.computeIfAbsent(n[1] + "|" + n[0], k -> Tracks.clone(n[0], n[1]));
      if (p != null) out.add(p);
    }
    return out;
  }

  private int perRow() { return Math.max(1, (width() - 2 * PAD) / (THUMB + THUMB_GAP)); }

  private int previewHeight() {
    final int n = preview().size();
    return n == 0 ? 0 : ((n + perRow() - 1) / perRow()) * (THUMB + THUMB_GAP) + GAP;
  }

  private void drawPreview(Graphics2D g, int x0, int y0) {
    final List<GamePiece> pv = preview();
    for (int i = 0; i < pv.size(); i++) {
      final int x = x0 + (i % perRow()) * (THUMB + THUMB_GAP), y = y0 + (i / perRow()) * (THUMB + THUMB_GAP);
      final Rectangle b = pv.get(i).boundingBox();
      final double z = THUMB / (double) Math.max(1, Math.max(b.width, b.height));
      pv.get(i).draw(g, x + THUMB / 2, y + THUMB / 2, map.getView(), z);
    }
  }

  /** The last move refused, and why (Moves), under the card's text. */
  static final String NOT_ALLOWED = "Not allowed";

  private static List<String> refusal(FontMetrics fm) {
    final List<String> out = new ArrayList<>(wrap(Play.waitingFor(), fm, width() - 2 * PAD));
    if (!Moves.lastRefusal.isEmpty()) {
      // Mark (2026-12-05): "Not allowed" in bold red, then what was refused and why, as a short list
      out.add(NOT_ALLOWED);
      if (!Moves.attempt.isEmpty()) out.addAll(wrap("\u2022 " + Moves.attempt + ".", fm, width() - 2 * PAD));
      out.addAll(wrap("\u2022 Why: " + Moves.lastRefusal, fm, width() - 2 * PAD));
    }
    return out;
  }

  @Override public boolean drawAboveCounters() { return true; }

  @Override
  public void draw(Graphics g0, Map m) {
    if (Boolean.getBoolean("vmcore.film")) return;
    final Graphics2D g = (Graphics2D) g0.create();
    try {
      final double os = g.getDeviceConfiguration().getDefaultTransform().getScaleX();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      final AffineTransform t = g.getTransform();
      t.scale(os, os);
      g.setTransform(t);
      g.setFont(font());
      final FontMetrics fm = g.getFontMetrics();
      layout(fm);
      g.setColor(FACE); g.fillRoundRect(card.x, card.y, card.width, card.height, 10, 10);
      g.setColor(EDGE); g.setStroke(new BasicStroke(1.5f)); g.drawRoundRect(card.x, card.y, card.width, card.height, 10, 10);
      g.setColor(INK);
      int y = card.y + PAD + fm.getAscent();
      for (String line : wrap(Play.where(), fm, width() - 2 * PAD)) { g.drawString(line, card.x + PAD, y); y += fm.getHeight(); }
      g.setColor(KEY);
      for (String line : refusal(fm)) {
        g.setFont(line == NOT_ALLOWED ? bold() : font());
        g.drawString(line, card.x + PAD, y);
        y += fm.getHeight();
      }
      g.setFont(font());
      drawPreview(g, card.x + PAD, y - fm.getAscent() + 4);
      for (int i = 0; i < hits.size(); i++) button(g, fm, hits.get(i), shown.get(i).label, hover == i);
      if (backAt != null) button(g, fm, backAt, "Back", hover == -1);
    }
    finally { g.dispose(); }
  }

  private static void button(Graphics2D g, FontMetrics fm, Rectangle r, String text, boolean hot) {
    g.setColor(Color.WHITE); g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
    g.setColor(hot ? KEY : EDGE); g.setStroke(new BasicStroke(hot ? 2f : 1.2f)); g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
    g.setColor(INK); g.drawString(text, r.x + 8, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
  }

  int hit(Point c) {
    if (card == null) return -3;
    for (int i = 0; i < hits.size(); i++) if (hits.get(i).contains(c)) return i;
    if (backAt != null && backAt.contains(c)) return -1;
    return card.contains(c) ? -2 : -3;
  }

  void hover(Point c) {
    final int h = c == null ? -2 : hit(c);
    if (h != hover) { hover = h; map.getView().repaint(); }
  }

  /** A press on the card: true if it was on the card (a button runs). */
  boolean press(Point c) {
    final int i = hit(c);
    if (i == -3) return false;
    if (i >= 0 && i < shown.size()) Play.act(shown.get(i).action, shown.get(i).arg);
    else if (i == -1) Play.act("back", "");
    return true;
  }

  /**
   * A player's own unit clicked while he chooses a unit type (4.1): the choices in a menu at the unit, that unit's
   * type first. Returns true if a menu opened.
   */
  /** After a click on an enemy target: the attacks open, or why none is, in a menu by the target (10.0). */
  boolean attackMenu(Point at) {
    final List<Play.Choice> cs = new ArrayList<>();
    for (Play.Choice c : Play.choices()) if ("atk".equals(c.action) && Play.may(c.side)) cs.add(c);
    final String why = Attack.whyNone(Attack.selection());
    if (cs.isEmpty() && why == null) return false;
    final javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
    for (Play.Choice c : cs) {
      final javax.swing.JMenuItem it = new javax.swing.JMenuItem(c.label);
      it.addActionListener(e -> Play.act(c.action, c.arg));
      menu.add(it);
    }
    if (cs.isEmpty()) {
      final javax.swing.JLabel l = new javax.swing.JLabel("<html><div style='width:280px'><b style='color:#b0402a'>Not allowed</b><br>"
                                                          + esc(why) + ".</div></html>");
      l.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 8, 4, 8));
      menu.add(l);
    }
    menu.show(map.getView(), at.x, at.y);
    return true;
  }

  static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

  boolean pieceMenu(GamePiece p, Point at) {
    if (p == null) return false;
    final Object side = p.getProperty("Side");
    final List<Play.Choice> cs = new ArrayList<>();
    for (Play.Choice c : Play.choices()) {
      if (("declare".equals(c.action) || "pass".equals(c.action)) && c.side.equals(side) && Play.may(c.side)) cs.add(c);
    }
    if (cs.isEmpty()) return false;
    final javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
    for (Play.Choice c : cs) {
      final javax.swing.JMenuItem it = new javax.swing.JMenuItem(c.label + " (" + Play.SEGMENT[Play.state().segment] + " Action Segment)");
      it.addActionListener(e -> Play.act(c.action, c.arg));
      menu.add(it);
    }
    menu.show(map.getView(), at.x, at.y);
    return true;
  }
}
