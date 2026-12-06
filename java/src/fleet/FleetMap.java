package fleet;

import VASSAL.build.Buildable;
import VASSAL.build.module.Map;
import VASSAL.build.module.map.boardPicker.Board;
import VASSAL.counters.GamePiece;
import VASSAL.counters.Properties;
import VASSAL.counters.Stack;
import VASSAL.tools.imageop.Op;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import javax.swing.SwingUtilities;

/**
 * The main map, with the three views of Mark's Commands &amp; Colors UE modules and Waterloo 200 (Mark, 2026-12-05:
 * "the board rendering and controls like in CCN-ue and now waterloo 200"): Flat (the ordinary Vassal map), and the
 * board tilted away from the player, in perspective or isometric ({@link Tilt}), the counters lying on it as cardboard
 * counters lie on a table, each stack a pile. Each player chooses his own view and can change it at any time (the
 * View button on the map, or Preferences, 2nd Fleet); Alt (Option) + mouse wheel raises or lowers the camera. The views
 * change only the drawing, never the game: counters keep their map positions, and a click or a drop on the tilted
 * board is turned back into the map point under it (on a counter, the point of that counter).
 *
 * <p>The mouse wheel, in every view: the plain wheel moves the map (Shift: across); Ctrl or Cmd + wheel zooms smoothly
 * about the pointer. The map's buttons down its right edge ({@link Buttons}) zoom, fit the map and change the view.
 */
public class FleetMap extends Map {
  private final Tilt tilt = new Tilt();
  private BufferedImage boardImage;
  /** Room above the far edge and below the near edge (tilt units) for the piles standing there. */
  private static final double HEADROOM = 60, FOOTROOM = 20;
  /** A counter's thickness in map units (a 1/2 inch counter is 75 units across; card about 1.5 mm thick). */
  static final double CARD = 9;
  /** The table round the tilted board, and the counters' card edges. */
  static final Color TABLE = new Color(58, 52, 44), CARD_EDGE = new Color(226, 220, 204), INK = new Color(30, 30, 30);

  public FleetMap() {
    super();
    getView().addMouseWheelListener(wheelListener);
    // the buttons stay put in the window: Swing's quick scrolling would copy them across the map
    scroll.getViewport().setScrollMode(javax.swing.JViewport.SIMPLE_SCROLL_MODE);
    addDrawComponent(buttons);
    addDrawComponent(play);
    addDrawComponent(reachLayer);
    addDrawComponent(hexLabel);
  }

  /**
   * The hexes the units being moved may reach (Moves.reachFor): 1 within the allowance, 2 only at full speed; 3 the
   * next hex, where the step detects the unit (9.2), 4 the same only at full speed.
   */
  java.util.Map<Integer, Integer> reach = new java.util.HashMap<>();
  static final Color REACH = new Color(40, 160, 70, 70), REACH_FULL = new Color(230, 160, 30, 70),
                     REACH_DETECT = new Color(200, 40, 60, 80), REACH_EDGE = new Color(20, 110, 40, 160),
                     REACH_DETECT_EDGE = new Color(150, 20, 40, 190);

  /** Lights the hexes in reach, under the counters, in every view. */
  private final VASSAL.build.module.map.Drawable reachLayer = new VASSAL.build.module.map.Drawable() {
    @Override public boolean drawAboveCounters() { return false; }
    @Override public void draw(Graphics g0, Map m) {
      final java.util.Map<Integer, Integer> lit = reach.isEmpty() ? Deploy.lit() : reach;   // or the set-up's hexes (28.3)
      if (lit.isEmpty()) return;
      final Graphics2D g = (Graphics2D) g0.create();
      try {
        final double os = g.getDeviceConfiguration().getDefaultTransform().getScaleX();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke((float) Math.max(1, 1.5 * getZoom() * os)));
        for (java.util.Map.Entry<Integer, Integer> e : lit.entrySet()) {
          final Point c = Terrain.centre(e.getKey());
          final Path2D.Double hex = new Path2D.Double();
          final double s = Terrain.DX * 2 / 3.0 - 3, h = Terrain.DY / 2.0 - 3;
          final double[][] pts = {{s, 0}, {s / 2, -h}, {-s / 2, -h}, {-s, 0}, {-s / 2, h}, {s / 2, h}};
          for (int i = 0; i < 6; i++) {
            final Point d = mapToDrawing(new Point((int) Math.round(c.x + pts[i][0]), (int) Math.round(c.y + pts[i][1])), os);
            if (i == 0) hex.moveTo(d.x, d.y); else hex.lineTo(d.x, d.y);
          }
          hex.closePath();
          final int v = e.getValue();
          g.setColor(v == 2 || v == 4 ? REACH_FULL : REACH);
          if (v >= 3) g.setColor(REACH_DETECT);
          g.fill(hex);
          g.setColor(v >= 3 ? REACH_DETECT_EDGE : REACH_EDGE);
          if (v == 4) { g.setColor(REACH_FULL.darker()); }
          g.draw(hex);
        }
      }
      finally { g.dispose(); }
    }
  };

  /** The Sequence of Play card in the top left corner (Play). */
  final PlayPanel play = new PlayPanel(this);
  private Point pressAt;

  @Override
  public void addTo(Buildable b) {
    super.addTo(b);
    fleet.View.install();
  }

  @Override
  public void setup(boolean show) {
    super.setup(show);
    ownWheel();
    if (show) SwingUtilities.invokeLater(() -> viewChanged(null));
  }

  /** The map's buttons down its right edge (zoom, whole map, view, picture, comment). */
  final Buttons buttons = new Buttons(this);
  /** The printed hex number shown when the pointer rests on a hex (HexLabel). */
  final HexLabel hexLabel = new HexLabel(this);
  /** The last press was on one of the map's buttons (its release is theirs too). */
  private boolean buttonPress;

  @Override
  public void mouseMoved(java.awt.event.MouseEvent e) {
    buttons.hover(e.getPoint());
    play.hover(e.getPoint());
    hexLabel.moved(e.getPoint());
    super.mouseMoved(e);
  }

  @Override
  public void mouseExited(java.awt.event.MouseEvent e) {
    buttons.hover(null);
    play.hover(null);
    hexLabel.moved(null);
    super.mouseExited(e);
  }

  @Override
  public void mousePressed(java.awt.event.MouseEvent e) {
    hexLabel.moved(null);
    if (e.getButton() == java.awt.event.MouseEvent.BUTTON1 && (buttons.press(e.getPoint()) || play.press(e.getPoint()))) {
      e.consume(); buttonPress = true; return;
    }
    // the Advanced Game's set-up: with a group or submarine picked on the card, a click on a hex sets it up there (28.3)
    if (e.getButton() == java.awt.event.MouseEvent.BUTTON1 && Deploy.selected != null && Deploy.active()) {
      final int h = Terrain.hexAt(componentToMap(e.getPoint()));
      if (Terrain.onMap(h)) {
        Deploy.act("dpPlace", Deploy.selected + ":" + h);
        e.consume();
        buttonPress = true;
        repaint();
        return;
      }
    }
    // a click on an enemy unit with one's own units selected in the Action Phase: it becomes their target, and the
    // attacks open (or why none is) are shown by it (10.0)
    if (e.getButton() == java.awt.event.MouseEvent.BUTTON1 && !e.isShiftDown() && !e.isAltDown()) {
      final GamePiece under = findPiece(componentToMap(e.getPoint()), VASSAL.counters.PieceFinder.PIECE_IN_STACK);
      if (Attack.clickTarget(under)) {
        reach = new java.util.HashMap<>();
        repaint();
        e.consume();
        buttonPress = true;
        final Point at = e.getPoint();
        javax.swing.SwingUtilities.invokeLater(() -> play.attackMenu(at));
        return;
      }
    }
    // click to move: with units selected, a click on a lit hex moves them there (one hex at a time where the step is
    // detected, 9.2); a click on another unit that may move selects it instead
    if (e.getButton() == java.awt.event.MouseEvent.BUTTON1 && !reach.isEmpty() && !e.isShiftDown() && !e.isControlDown()
        && !e.isMetaDown() && !e.isAltDown()) {
      final Point mp = componentToMap(e.getPoint());
      final int h = Terrain.hexAt(mp);
      final GamePiece under = findPiece(mp, VASSAL.counters.PieceFinder.PIECE_IN_STACK);
      if (reach.containsKey(h) && !Moves.movable(under)) {
        final java.util.List<GamePiece> sel = new java.util.ArrayList<>(VASSAL.counters.KeyBuffer.getBuffer().asList());
        Moves.moveTo(sel, h);
        reach = Moves.reachFor(VASSAL.counters.KeyBuffer.getBuffer().asList());
        repaint();
        e.consume();
        buttonPress = true;   // its release is this click's too
        return;
      }
    }
    pressAt = e.getPoint();
    super.mousePressed(e);
    // the hexes the units pressed on may reach, lit while they are dragged (5.0)
    if (e.getButton() == java.awt.event.MouseEvent.BUTTON1) {
      reach = Moves.reachFor(VASSAL.counters.KeyBuffer.getBuffer().asList());
      repaint();
    }
  }

  @Override
  public void mouseReleased(java.awt.event.MouseEvent e) {
    if (buttonPress) { buttonPress = false; e.consume(); return; }
    super.mouseReleased(e);
    if (pressAt != null && pressAt.distance(e.getPoint()) >= 5 && !reach.isEmpty()) { reach = new java.util.HashMap<>(); repaint(); }
    // a click (not a drag) on one's own unit while choosing which unit type to activate: the choices there (4.1)
    if (e.getButton() == java.awt.event.MouseEvent.BUTTON1 && pressAt != null && pressAt.distance(e.getPoint()) < 5) {
      GamePiece p = findPiece(componentToMap(e.getPoint()), VASSAL.counters.PieceFinder.PIECE_IN_STACK);
      if (p instanceof Stack) p = ((Stack) p).topPiece();
      if (play.pieceMenu(p, e.getPoint())) e.consume();
    }
  }

  @Override
  public synchronized void setBoards(Collection<Board> c) {
    boardImage = null;   // the base game's or the French map: loaded again when next drawn tilted
    super.setBoards(c);
  }

  /** The view now chosen: 0 Flat, 1 Standing, perspective, 2 Standing, isometric. */
  public int mode() { return fleet.View.mode(); }
  public boolean tilted() { return mode() != 0; }
  /** Drawn by this class's camera (the standing views); the Flat view is Vassal's own. */
  public boolean custom() { return tilted(); }

  /** Sets the camera for the board and the current view and camera height; the tilt is ready to use. */
  private Tilt camera() {
    final Dimension d = mapSize();
    tilt.setup(d.width, d.height, HEADROOM, FOOTROOM, fleet.View.elevation(), mode() == 1);
    return tilt;
  }

  /** The view or the camera height changed: resize the map, keeping the same place in the middle of the window. */
  void viewChanged(Point centre) {
    if (tilted()) camera();
    scroll.getViewport().setBackground(tilted() ? TABLE : bgColor);
    theMap.revalidate();
    theMap.repaint();
    if (centre != null) SwingUtilities.invokeLater(() -> centerAt(centre));
  }

  /** The map point in the middle of the window (for keeping it there when the view changes). */
  Point centre() {
    final Rectangle r = theMap.getVisibleRect();
    return boardPoint(new Point(r.x + r.width / 2, r.y + r.height / 2));
  }

  // ------------------------------------------------------------------ the mouse wheel

  /** Alt (Option) + wheel: the camera up or down (the UE modules' gesture); Ctrl or Cmd: zoom; otherwise the map moves. */
  private void wheel(MouseWheelEvent e) {
    if (e.isControlDown() || e.isMetaDown()) { zoomAt(e); return; }
    if (e.isAltDown() && tilted()) {
      fleet.View.setElevation(fleet.View.elevation() - e.getWheelRotation() * 2);
      e.consume();
      return;
    }
    pan(e);
  }

  /** Pixels the map moves for one notch of the wheel (as CCN UE's BoardCanvas). */
  static final double PAN_STEP = 36;

  /** The plain wheel or a two-finger scroll moves the map (Shift, or a sideways swipe: across). */
  private void pan(MouseWheelEvent e) {
    e.consume();
    final double d = e.getPreciseWheelRotation() * PAN_STEP;
    if (d == 0) return;
    final javax.swing.JViewport vp = scroll.getViewport();
    final Point p = vp.getViewPosition();
    final Dimension ext = vp.getExtentSize();
    final int maxX = Math.max(0, theMap.getWidth() - ext.width), maxY = Math.max(0, theMap.getHeight() - ext.height);
    if (e.isShiftDown()) p.x = (int) Math.round(Math.max(0, Math.min(maxX, p.x + d)));
    else p.y = (int) Math.round(Math.max(0, Math.min(maxY, p.y + d)));
    vp.setViewPosition(p);
  }

  /** The zoom range (the Zoomer's own levels run 0.2 to 1.4). */
  static final double MIN_ZOOM = 0.1, MAX_ZOOM = 1.4;

  /** Ctrl or Cmd + wheel, or + two-finger scroll: zooms smoothly about the pointer, as in the UE modules. */
  private void zoomAt(MouseWheelEvent e) {
    e.consume();
    final double rot = e.getPreciseWheelRotation();
    if (rot == 0) return;
    zoomTo(getZoom() * Math.pow(1.12, -rot), e.getPoint());
  }

  /** Zooms to z (kept in range), the board point under the window point mouse staying under it. */
  void zoomTo(double target, Point mouse) {
    final List<VASSAL.build.module.map.Zoomer> zs = getComponentsOf(VASSAL.build.module.map.Zoomer.class);
    if (zs.isEmpty()) return;
    final double z0 = getZoom(), z = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, target));
    if (Math.abs(z - z0) < 1e-6) return;
    final Point at = boardPoint(mouse);
    final Point onScreen = SwingUtilities.convertPoint(theMap, mouse, scroll.getViewport());
    zs.get(0).setZoomFactor(z);
    theMap.revalidate();
    scroll.validate();
    final Point now = mapToComponent(at);
    final javax.swing.JViewport vp = scroll.getViewport();
    final int maxX = Math.max(0, theMap.getWidth() - vp.getExtentSize().width);
    final int maxY = Math.max(0, theMap.getHeight() - vp.getExtentSize().height);
    vp.setViewPosition(new Point(Math.max(0, Math.min(maxX, now.x - onScreen.x)), Math.max(0, Math.min(maxY, now.y - onScreen.y))));
  }

  /** The map's buttons: zoom in or out about the middle of the window, or the whole map in the window. */
  void zoomStep(int dir) {
    final Rectangle r = theMap.getVisibleRect();
    zoomTo(getZoom() * (dir > 0 ? 1.25 : 0.8), new Point(r.x + r.width / 2, r.y + r.height / 2));
  }

  void zoomFit() {
    final javax.swing.JViewport vp = scroll.getViewport();
    final Dimension ext = vp.getExtentSize();
    final double z0 = getZoom();
    final double w = theMap.getWidth() / z0, h = theMap.getHeight() / z0;
    if (w <= 0 || h <= 0) return;
    final Rectangle r = theMap.getVisibleRect();
    zoomTo(Math.min(ext.width / w, ext.height / h), new Point(r.x + r.width / 2, r.y + r.height / 2));
  }

  /** Only this map's wheel handling: Vassal's Zoomer and Map add their own, which would zoom in steps and scroll as well. */
  void ownWheel() {
    for (java.awt.event.MouseWheelListener l : theMap.getMouseWheelListeners()) {
      if (l != wheelListener) theMap.removeMouseWheelListener(l);
    }
  }

  private final java.awt.event.MouseWheelListener wheelListener = this::wheel;

  // ------------------------------------------------------------------ coordinates

  /** How much bigger a counter at this map point is drawn than on the flat map (1 when flat). */
  public double scaleAt(Point p) { return tilted() ? camera().scaleAt(p.x, p.y) : 1; }
  public static double scaleAt(Map m, Point p) { return m instanceof FleetMap ? ((FleetMap) m).scaleAt(p) : 1; }

  private Point toTilt(Point p, double z) {
    final Point2D.Double t = camera().toTilt(p.x, p.y);
    return new Point((int) Math.round(t.x * z), (int) Math.round(t.y * z));
  }

  private Point fromTilt(Point p, double z) {
    final Point2D.Double m = camera().toMap(p.x / z, p.y / z);
    return new Point((int) Math.round(m.x), (int) Math.round(m.y));
  }

  /** The box round the four corners of r, each carried by f (lines stay lines, so the corners are enough). */
  private static Rectangle box(Rectangle r, java.util.function.Function<Point, Point> f) {
    final Rectangle out = new Rectangle(f.apply(new Point(r.x, r.y)));
    out.add(f.apply(new Point(r.x + r.width, r.y)));
    out.add(f.apply(new Point(r.x, r.y + r.height)));
    out.add(f.apply(new Point(r.x + r.width, r.y + r.height)));
    return out;
  }

  @Override public Point mapToDrawing(Point p, double os) { return custom() ? toTilt(p, getZoom() * os) : super.mapToDrawing(p, os); }
  @Override public Rectangle mapToDrawing(Rectangle r, double os) { return custom() ? box(r, p -> mapToDrawing(p, os)) : super.mapToDrawing(r, os); }
  @Override public Point mapToComponent(Point p) { return custom() ? toTilt(p, getZoom()) : super.mapToComponent(p); }
  @Override public Rectangle mapToComponent(Rectangle r) { return custom() ? box(r, this::mapToComponent) : super.mapToComponent(r); }
  @Override public Point drawingToMap(Point p, double os) { return custom() ? fromTilt(p, getZoom() * os) : super.drawingToMap(p, os); }
  @Override public Rectangle drawingToMap(Rectangle r, double os) { return custom() ? box(r, p -> drawingToMap(p, os)) : super.drawingToMap(r, os); }
  @Override public Rectangle componentToMap(Rectangle r) { return custom() ? box(r, this::boardPoint) : super.componentToMap(r); }

  /** The map point of the board under this window point (ignoring the thickness of the counters on it). */
  public Point boardPoint(Point c) { return custom() ? fromTilt(c, getZoom()) : super.componentToMap(c); }

  /**
   * The map point under this window point. On the tilted board a pile of counters rises above the board, so a point on
   * a counter is that counter's own point (so that clicks, menus, the mouse-over viewer and drops find it), and
   * anywhere else the board's point.
   */
  @Override
  public Point componentToMap(Point c) {
    if (!custom()) return super.componentToMap(c);
    final double z = getZoom();
    final List<GamePiece> order = depthOrder();
    for (int i = order.size() - 1; i >= 0; i--) {
      final Point m = hitOn(order.get(i), c.x, c.y, z);
      if (m != null) return m;
    }
    return fromTilt(c, z);
  }

  /** The map point on the counter of this piece (or pile) drawn under window point (x, y), or null. */
  private Point hitOn(GamePiece p, double x, double y, double z) {
    final Point pos = p.getPosition();
    if (p instanceof Stack) {
      final Stack s = (Stack) p;
      final Point[] rel = new Point[s.getPieceCount()];
      getStackMetrics().getContents(s, rel, null, null, 0, 0);
      Point found = null;
      int level = 0;
      for (int i = 0; i < s.getPieceCount(); i++) {   // the top counter last: it wins
        final GamePiece q = s.getPieceAt(i);
        if (rel[i] == null || !visible(q)) continue;
        final Point m = hitCounter(q, pos.x + rel[i].x, pos.y + rel[i].y, x, y, z, level++);
        if (m != null) found = m;
      }
      return found;
    }
    return visible(p) ? hitCounter(p, pos.x, pos.y, x, y, z, 0) : null;
  }

  private Point hitCounter(GamePiece p, double mx, double my, double x, double y, double z, int level) {
    final AffineTransform on = onBoard(mx, my, z);
    final double lift = lift(mx, my, z);
    try {
      final Point2D local = on.inverseTransform(new Point2D.Double(x, y + (level + 1) * lift), null);
      if (p.getShape().contains(local)) return new Point((int) Math.round(mx + local.getX()), (int) Math.round(my + local.getY()));
    }
    catch (NoninvertibleTransformException ignored) { }
    return null;
  }

  private static boolean visible(GamePiece p) { return !Boolean.TRUE.equals(p.getProperty(Properties.INVISIBLE_TO_ME)); }

  /** The map's pieces, far to near (the board's far side first), keeping Vassal's layer order between equals. */
  private List<GamePiece> depthOrder() {
    final List<GamePiece> l = new ArrayList<>(Arrays.asList(pieces.getPieces()));
    l.sort((a, b) -> Integer.compare(a.getPosition().y, b.getPosition().y));   // stable: layers kept
    return l;
  }

  @Override
  public Dimension getPreferredSize() {
    if (!tilted()) return super.getPreferredSize();
    final Tilt t = camera();
    return new Dimension((int) Math.ceil(t.width() * getZoom()), (int) Math.ceil(t.height() * getZoom()));
  }

  @Override
  public void repaint(Rectangle r) {
    if (custom()) theMap.repaint(); else super.repaint(r);
  }

  // ------------------------------------------------------------------ drawing

  @Override
  public void paintRegion(Graphics g, Rectangle visibleRect, Component c) {
    if (!custom()) { super.paintRegion(g, visibleRect, c); return; }
    setAnyMouseoverDrawn(false);
    final Graphics2D g2 = (Graphics2D) g;
    final double os = g2.getDeviceConfiguration().getDefaultTransform().getScaleX();
    final double dz = getZoom() * os;
    g2.setColor(TABLE);
    g2.fill(visibleRect);
    camera().paintBoard(g2, board(), dz, new Rectangle2D.Double(visibleRect.x, visibleRect.y, visibleRect.width, visibleRect.height));
    drawDrawable(g, false);
    drawPiecesInRegion(g, visibleRect, c);
    drawDrawable(g, true);
  }

  /** The board picture, flat, one pixel to a map unit (the board's own image). */
  private BufferedImage board() {
    if (boardImage == null && !boards.isEmpty()) {
      try {
        boardImage = Op.load(boards.get(0).getAttributeValueString(Board.IMAGE)).getImage();
      }
      catch (RuntimeException e) {
        boardImage = null;
      }
    }
    return boardImage;
  }

  @Override
  public void drawPiecesInRegion(Graphics g, Rectangle visibleRect, Component c) {
    if (!custom()) { super.drawPiecesInRegion(g, visibleRect, c); return; }
    if (hideCounters) return;
    final Graphics2D g2 = (Graphics2D) g;
    final double os = g2.getDeviceConfiguration().getDefaultTransform().getScaleX();
    final double dz = getZoom() * os;
    final Composite old = g2.getComposite();
    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, pieceOpacity));
    for (GamePiece p : depthOrder()) {
      final Point pos = p.getPosition();
      if (p instanceof Stack) {
        final Stack s = (Stack) p;
        final Point[] rel = new Point[s.getPieceCount()];
        getStackMetrics().getContents(s, rel, null, null, 0, 0);
        // a pile: each counter lies on the one under it, offset as on the flat map, so each shows its edge
        int level = 0;
        for (int i = 0; i < s.getPieceCount(); i++) {
          final GamePiece q = s.getPieceAt(i);
          if (rel[i] != null && visible(q)) counter(g2, q, pos.x + rel[i].x, pos.y + rel[i].y, c, dz, level++);
        }
      }
      else if (visible(p)) counter(g2, p, pos.x, pos.y, c, dz, 0);
    }
    g2.setComposite(old);
  }

  /** The board's drawing at map point (mx, my): one map unit across and down, as carried by the tilt there, at zoom z. */
  private AffineTransform onBoard(double mx, double my, double z) {
    final Tilt t = camera();
    final double u = 50;
    final Point2D.Double a = t.toTilt(mx, my), bx = t.toTilt(mx + u, my), by = t.toTilt(mx, my + u);
    return new AffineTransform((bx.x - a.x) / u * z, (bx.y - a.y) / u * z, (by.x - a.x) / u * z, (by.y - a.y) / u * z,
                               a.x * z, a.y * z);
  }

  /** A counter's thickness on the screen, at map point (mx, my) and zoom z. */
  private double lift(double mx, double my, double z) {
    return CARD * z * camera().scaleAt(mx, my) * Math.cos(Math.toRadians(fleet.View.elevation()));
  }

  /**
   * A counter lying on the tilted board at map point (mx, my), its face up, its near edge showing the card's thickness;
   * level: how many counters lie under it in its pile.
   */
  private void counter(Graphics2D g, GamePiece p, double mx, double my, Component c, double dz, int level) {
    final AffineTransform on = onBoard(mx, my, dz);
    final double lift = lift(mx, my, dz);
    final AffineTransform was = g.getTransform();
    final Object hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
    final Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.translate(0, -level * lift);   // on the counters under it
    final Rectangle f = p.getShape().getBounds();
    final Point2D tl = on.transform(new Point2D.Double(f.x, f.y), null);
    final Point2D tr = on.transform(new Point2D.Double(f.x + f.width, f.y), null);
    final Point2D bl = on.transform(new Point2D.Double(f.x, f.y + f.height), null);
    final Point2D br = on.transform(new Point2D.Double(f.x + f.width, f.y + f.height), null);
    g.setStroke(new BasicStroke((float) Math.max(0.8, dz * 0.8)));
    // the card's edges: the two sides, then the near edge
    for (Point2D[] e : new Point2D[][] {{bl, tl}, {br, tr}, {bl, br}}) {
      final Path2D.Double side = new Path2D.Double();
      side.moveTo(e[0].getX(), e[0].getY()); side.lineTo(e[1].getX(), e[1].getY());
      side.lineTo(e[1].getX(), e[1].getY() - lift); side.lineTo(e[0].getX(), e[0].getY() - lift); side.closePath();
      g.setColor(e[0] == bl && e[1] == br ? CARD_EDGE : shade(CARD_EDGE, 0.8));
      g.fill(side);
      g.setColor(INK);
      g.draw(side);
    }
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    g.translate(0, -lift);
    g.transform(on);
    p.draw(g, 0, 0, c, 1.0);
    if (Boolean.TRUE.equals(p.getProperty(Properties.SELECTED))) highlighter.draw(p, g, 0, 0, c, 1.0);
    g.setTransform(was);
    if (hint != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);
    if (aa != null) g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
  }

  /** A highlighter drawn round a piece lying on the tilted board (the last piece moved: LastMoved). */
  void highlight(Graphics g, GamePiece p, VASSAL.counters.Highlighter h) {
    final Graphics2D g2 = (Graphics2D) g.create();
    try {
      final double os = g2.getDeviceConfiguration().getDefaultTransform().getScaleX();
      final Point pos = p.getPosition();
      final double dz = getZoom() * os;
      final int level = p.getParent() == null ? 0 : Math.max(0, p.getParent().indexOf(p));
      g2.translate(0, -(level + 1) * lift(pos.x, pos.y, dz));
      g2.transform(onBoard(pos.x, pos.y, dz));
      h.draw(p, g2, 0, 0, getView(), 1.0);
    }
    finally { g2.dispose(); }
  }

  static Color shade(Color c, double k) {
    return new Color((int) (c.getRed() * k), (int) (c.getGreen() * k), (int) (c.getBlue() * k), c.getAlpha());
  }

  /** For the tests: how many times the board has been warped. */
  public int warps() { return tilt.warps; }
}
