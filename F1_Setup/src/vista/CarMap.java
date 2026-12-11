package vista;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javax.accessibility.AccessibleContext;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.ToolTipManager;

import modelo.Tuning;

/** Esquema original del monoplaza con zonas seleccionables para cada ajuste. */
public final class CarMap extends JComponent {
    private static final long serialVersionUID = 1L;
    private static final int CANVAS_WIDTH = 470;
    private static final int CANVAS_HEIGHT = 340;
    private static final Color BACKGROUND = new Color(0x0C1827);
    private static final Color FRAME = new Color(0x24394C);
    private static final Color GRID = new Color(0x132337);
    private static final Color LINE = new Color(0x416078);
    private static final Color LABEL = new Color(0xC0CCDA);
    private static final Color CYAN = new Color(0x42DDD0);
    private static final Color AMBER = new Color(0xF5BD6B);
    private static final BasicStroke CENTER_LINE = new BasicStroke(1f, BasicStroke.CAP_BUTT,
            BasicStroke.JOIN_ROUND, 1f, new float[] {4f, 7f}, 0f);

    private static final Shape FRONT_WING = frontWing();
    private static final Shape REAR_WING = rounded(167, 289, 136, 28, 8);
    private static final Shape BODY = body();
    private static final Shape COCKPIT = cockpit();
    private static final Shape DIFFERENTIAL = rounded(222, 252, 26, 24, 6);
    private static final Shape[] TYRES = {
        rounded(149, 61, 31, 48, 10), rounded(290, 61, 31, 48, 10),
        rounded(142, 225, 36, 57, 10), rounded(292, 225, 36, 57, 10)
    };
    private static final Shape[] ROTORS = {
        new Ellipse2D.Double(176, 75, 19, 19), new Ellipse2D.Double(275, 75, 19, 19),
        new Ellipse2D.Double(175, 244, 19, 19), new Ellipse2D.Double(276, 244, 19, 19)
    };
    private static final Shape[] CAMBER_MARKS = {
        path(140, 66, 134, 103, 144, 103), path(330, 66, 336, 103, 326, 103),
        path(133, 230, 127, 277, 137, 277), path(337, 230, 343, 277, 333, 277)
    };
    private static final Shape TYRE_TARGET = union(TYRES);
    private static final Shape AERO_TARGET = union(FRONT_WING, REAR_WING);
    private static final Shape BRAKE_TARGET = union(ROTORS);
    private static final Shape CAMBER_TARGET = new BasicStroke(10f).createStrokedShape(unionLines(CAMBER_MARKS));

    private static final List<Callout> CALLOUTS = List.of(
        new Callout(Tuning.Area.AERO, "Alerones", "Carga aerodinámica delantera y trasera",
                20, 42, 102, path(122, 57, 137, 57, 156, 39, 176, 39), 176, 39),
        new Callout(Tuning.Area.CAMBER, "Camber", "Inclinación de las ruedas",
                20, 122, 102, path(122, 137, 132, 137, 132, 111, 136, 90), 136, 90),
        new Callout(Tuning.Area.DIFFERENTIAL, "Diferencial", "Diferencial del eje trasero",
                20, 252, 111, path(131, 267, 137, 267, 137, 285, 206, 285, 222, 267, 235, 267), 235, 267),
        new Callout(Tuning.Area.BRAKES, "Frenos", "Reparto y presión de los frenos",
                349, 80, 101, path(349, 95, 337, 95, 319, 116, 306, 116, 285, 85), 285, 85),
        new Callout(Tuning.Area.TYRES, "Llantas", "Presión de las cuatro llantas",
                349, 201, 101, path(349, 216, 336, 216, 310, 251), 310, 251)
    );

    private record Callout(Tuning.Area region, String label, String description, int x, int y,
                           int width, Shape leader, int anchorX, int anchorY) {
        boolean contains(Point2D point) {
            return point.getX() >= x && point.getX() <= x + width
                    && point.getY() >= y && point.getY() <= y + 30;
        }
    }

    @SuppressWarnings("serial")
    private final Consumer<Tuning.Area> onSelect;
    private Tuning.Area selected = Tuning.Area.AERO;
    private Tuning.Area hovered;

    public CarMap(Consumer<Tuning.Area> onSelect) {
        this.onSelect = Objects.requireNonNull(onSelect);
        setPreferredSize(new Dimension(CANVAS_WIDTH, CANVAS_HEIGHT));
        setMinimumSize(new Dimension(280, 202));
        setFocusable(true);
        getAccessibleContext().setAccessibleName("Mapa del monoplaza");
        updateAccessibleDescription();
        ToolTipManager.sharedInstance().registerComponent(this);

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent event) {
                setHovered(regionAt(event.getPoint()));
            }

            @Override
            public void mouseExited(MouseEvent event) {
                setHovered(null);
            }

            @Override
            public void mousePressed(MouseEvent event) {
                if (event.getButton() == MouseEvent.BUTTON1) {
                    Tuning.Area region = regionAt(event.getPoint());
                    if (region != null) {
                        requestFocusInWindow();
                        choose(region);
                    }
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent event) {
                repaint();
            }
        });

        bindArrow(KeyEvent.VK_RIGHT, "siguiente", 1);
        bindArrow(KeyEvent.VK_DOWN, "siguiente", 1);
        bindArrow(KeyEvent.VK_LEFT, "anterior", -1);
        bindArrow(KeyEvent.VK_UP, "anterior", -1);
    }

    public Tuning.Area getRegion() {
        return selected;
    }

    public void setRegion(Tuning.Area region) {
        selected = Objects.requireNonNull(region);
        updateAccessibleDescription();
        repaint();
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                private static final long serialVersionUID = 1L;
            };
        }
        return accessibleContext;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        Tuning.Area region = regionAt(event.getPoint());
        return region == null ? null : callout(region).description();
    }

    private void bindArrow(int key, String action, int direction) {
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key, 0), action);
        getActionMap().put(action, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                int current = CALLOUTS.indexOf(callout(selected));
                int next = Math.floorMod(current + direction, CALLOUTS.size());
                choose(CALLOUTS.get(next).region());
            }
        });
    }

    private void choose(Tuning.Area region) {
        setRegion(region);
        onSelect.accept(region);
    }

    private void setHovered(Tuning.Area region) {
        if (hovered != region) {
            hovered = region;
            int cursor = region == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR;
            setCursor(Cursor.getPredefinedCursor(cursor));
            repaint();
        }
    }

    private void updateAccessibleDescription() {
        getAccessibleContext().setAccessibleDescription(callout(selected).description()
                + ". Usa las flechas del teclado para explorar los ajustes.");
    }

    private static Callout callout(Tuning.Area region) {
        return CALLOUTS.stream().filter(item -> item.region() == region).findFirst().orElseThrow();
    }

    private double scale() {
        return Math.min(getWidth() / (double) CANVAS_WIDTH, getHeight() / (double) CANVAS_HEIGHT);
    }

    private Tuning.Area regionAt(Point point) {
        double scale = scale();
        if (scale <= 0) {
            return null;
        }
        double x = (point.x - (getWidth() - CANVAS_WIDTH * scale) / 2) / scale;
        double y = (point.y - (getHeight() - CANVAS_HEIGHT * scale) / 2) / scale;
        Point2D position = new Point2D.Double(x, y);
        for (Callout callout : CALLOUTS) {
            if (callout.contains(position)) {
                return callout.region();
            }
        }
        if (CAMBER_TARGET.contains(position)) {
            return Tuning.Area.CAMBER;
        }
        if (BRAKE_TARGET.contains(position)) {
            return Tuning.Area.BRAKES;
        }
        if (DIFFERENTIAL.contains(position)) {
            return Tuning.Area.DIFFERENTIAL;
        }
        if (AERO_TARGET.contains(position)) {
            return Tuning.Area.AERO;
        }
        if (TYRE_TARGET.contains(position)) {
            return Tuning.Area.TYRES;
        }
        return null;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        double scale = scale();
        g.translate((getWidth() - CANVAS_WIDTH * scale) / 2, (getHeight() - CANVAS_HEIGHT * scale) / 2);
        g.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        paintGrid(g);
        paintCar(g);
        paintHighlight(g, selected, CYAN, true);
        if (hovered != null && hovered != selected) {
            paintHighlight(g, hovered, AMBER, false);
        }
        paintCallouts(g);
        g.dispose();
    }

    private void paintGrid(Graphics2D g) {
        Shape panel = rounded(0.5, 0.5, CANVAS_WIDTH - 1, CANVAS_HEIGHT - 1, 23);
        g.setColor(BACKGROUND);
        g.fill(panel);
        Shape oldClip = g.getClip();
        g.clip(panel);
        g.setColor(GRID);
        g.setStroke(new BasicStroke(1f));
        for (int x = 15; x < CANVAS_WIDTH; x += 20) {
            g.drawLine(x, 0, x, CANVAS_HEIGHT);
        }
        for (int y = 10; y < CANVAS_HEIGHT; y += 20) {
            g.drawLine(0, y, CANVAS_WIDTH, y);
        }
        g.setColor(FRAME);
        g.setStroke(CENTER_LINE);
        g.drawLine(235, 9, 235, 331);
        g.drawLine(109, 85, 361, 85);
        g.drawLine(109, 253, 361, 253);
        g.setClip(oldClip);
        draw(g, panel, hasFocus() ? new Color(0x57948F) : FRAME, 1.1f);
    }

    private static void paintCar(Graphics2D g) {
        fill(g, new Ellipse2D.Double(139, 28, 192, 285), new Color(0, 0, 0, 41));

        draw(g, path(171, 81, 235, 95, 299, 81), new Color(0x21384B), 8f);
        draw(g, path(171, 95, 235, 81, 299, 95), new Color(0x345067), 4.5f);
        draw(g, path(166, 248, 235, 270, 304, 248), new Color(0x21384B), 9f);
        draw(g, path(166, 266, 235, 252, 304, 266), new Color(0x345067), 4.5f);

        fill(g, rounded(194, 263, 82, 39, 8), new Color(0x14283A));
        draw(g, rounded(194, 263, 82, 39, 8), new Color(0x345267), 1.2f);
        for (int x = 204; x <= 266; x += 10) {
            draw(g, new Line2D.Double(x, 276, x, 296), new Color(0x2E475A), 1.2f);
        }

        for (Shape tyre : TYRES) {
            paintTyre(g, tyre);
        }
        paintWings(g);

        g.setPaint(new LinearGradientPaint(174f, 0f, 296f, 0f,
                new float[] {0f, 0.48f, 0.73f, 1f}, new Color[] {
                    new Color(0x1E3D53), new Color(0x33536A), new Color(0x28465B), new Color(0x162D41)
                }));
        g.fill(BODY);
        draw(g, BODY, new Color(0x52718A), 1.3f);

        Path2D sidepod = new Path2D.Double();
        sidepod.moveTo(215, 129);
        sidepod.curveTo(195, 141, 186, 145, 183, 168);
        sidepod.curveTo(180, 187, 187, 216, 205, 232);
        sidepod.curveTo(195, 212, 197, 190, 201, 168);
        sidepod.curveTo(205, 152, 212, 142, 215, 129);
        sidepod.closePath();
        Shape rightSidepod = new AffineTransform(-1, 0, 0, 1, 470, 0).createTransformedShape(sidepod);
        fill(g, sidepod, new Color(0x183247));
        fill(g, rightSidepod, new Color(0x183247));
        draw(g, sidepod, new Color(0x3D6176), 1f);
        draw(g, rightSidepod, new Color(0x3D6176), 1f);
        draw(g, path(229, 51, 225, 111, 219, 137), new Color(0x4E7C8C), 1.5f);
        draw(g, path(241, 51, 245, 111, 251, 137), new Color(0x4E7C8C), 1.5f);

        fill(g, COCKPIT, new Color(0x0A1220));
        draw(g, COCKPIT, new Color(0x627D91), 1.4f);
        draw(g, path(219, 147, 226, 140, 244, 140, 251, 147), new Color(0x668498), 3f);
        draw(g, new Line2D.Double(235, 128, 235, 142), new Color(0x668498), 2.3f);
        fill(g, new Ellipse2D.Double(228, 154, 14, 14), new Color(0x57748B));
        fill(g, rounded(227, 156, 16, 6, 4), new Color(0x243F53));
        draw(g, path(213, 206, 228, 226, 235, 242, 242, 226, 257, 206), new Color(0x4F7F91), 1.4f);
        fill(g, rounded(232, 197, 6, 33, 5), new Color(0x5B8594));

        fill(g, DIFFERENTIAL, new Color(0x13263A));
        draw(g, DIFFERENTIAL, LINE, 1.4f);
        draw(g, new Ellipse2D.Double(230, 259, 10, 10), new Color(0x66869A), 1.4f);
        for (Shape rotor : ROTORS) {
            fill(g, rotor, new Color(0x273844));
            draw(g, rotor, new Color(0x8C7762), 1.25f);
            Point2D center = new Point2D.Double(rotor.getBounds2D().getCenterX(), rotor.getBounds2D().getCenterY());
            fill(g, new Ellipse2D.Double(center.getX() - 3, center.getY() - 3, 6, 6), new Color(0x796955));
        }
        for (Shape camber : CAMBER_MARKS) {
            draw(g, camber, new Color(0x496479), 1.3f);
        }
    }

    private static void paintTyre(Graphics2D g, Shape tyre) {
        double x = tyre.getBounds2D().getX();
        double y = tyre.getBounds2D().getY();
        double width = tyre.getBounds2D().getWidth();
        double height = tyre.getBounds2D().getHeight();
        g.setPaint(new LinearGradientPaint((float) x, 0f, (float) (x + width), 0f,
                new float[] {0f, 0.3f, 0.8f, 1f}, new Color[] {
                    new Color(0x0B1119), new Color(0x253647), new Color(0x192737), new Color(0x0B1119)
                }));
        g.fill(tyre);
        draw(g, tyre, LINE, 1.2f);
        draw(g, new Line2D.Double(x + 5, y + 12, x + 5, y + height - 12), new Color(0x2B4254), 1f);
        draw(g, new Line2D.Double(x + width - 5, y + 12, x + width - 5, y + height - 12),
                new Color(0x2B4254), 1f);
    }

    private static void paintWings(Graphics2D g) {
        fill(g, FRONT_WING, new Color(0x294357));
        draw(g, FRONT_WING, new Color(0x57748B), 1.3f);
        draw(g, path(153, 37, 180, 36, 213, 44, 257, 44, 290, 36, 317, 37), new Color(0x657F92), 1.1f);
        fill(g, rounded(149, 26, 8, 31, 4), new Color(0x41617B));
        fill(g, rounded(313, 26, 8, 31, 4), new Color(0x41617B));

        fill(g, REAR_WING, new Color(0x294357));
        draw(g, REAR_WING, new Color(0x57748B), 1.3f);
        draw(g, new Line2D.Double(176, 298, 294, 298), new Color(0x678298), 1.3f);
        draw(g, new Line2D.Double(176, 308, 294, 308), new Color(0x456076), 1.1f);
        fill(g, rounded(166, 286, 9, 34, 4), new Color(0x41617B));
        fill(g, rounded(295, 286, 9, 34, 4), new Color(0x41617B));
    }

    private static void paintHighlight(Graphics2D g, Tuning.Area region, Color color, boolean active) {
        Shape[] shapes = switch (region) {
            case AERO -> new Shape[] {FRONT_WING, REAR_WING};
            case CAMBER -> CAMBER_MARKS;
            case DIFFERENTIAL -> new Shape[] {DIFFERENTIAL};
            case BRAKES -> ROTORS;
            case TYRES -> TYRES;
        };
        for (Shape shape : shapes) {
            if (active) {
                draw(g, shape, translucent(color, 30), 8f);
                draw(g, shape, translucent(color, 56), 4.8f);
            }
            if (region != Tuning.Area.CAMBER) {
                fill(g, shape, translucent(color, active ? 55 : 27));
            }
            draw(g, shape, active ? color : translucent(color, 185), active ? 2f : 1.4f);
        }
    }

    private void paintCallouts(Graphics2D g) {
        Font font = getFont() == null ? new Font(Font.SANS_SERIF, Font.BOLD, 13) : getFont();
        g.setFont(font.deriveFont(Font.BOLD, 13f));
        for (Callout callout : CALLOUTS) {
            boolean active = callout.region() == selected;
            boolean preview = callout.region() == hovered && !active;
            Color accent = active ? CYAN : preview ? AMBER : LINE;
            draw(g, callout.leader(), accent, active ? 1.6f : 1.1f);
            double radius = active ? 4 : 2.5;
            Shape anchor = new Ellipse2D.Double(callout.anchorX() - radius, callout.anchorY() - radius,
                    radius * 2, radius * 2);
            fill(g, anchor, BACKGROUND);
            draw(g, anchor, accent, active ? 1.6f : 1.1f);

            Shape pill = rounded(callout.x(), callout.y(), callout.width(), 30, 10);
            fill(g, pill, active ? new Color(0x143638) : new Color(0x112033));
            draw(g, pill, active || preview ? accent : FRAME, active ? 1.45f : 1.1f);
            fill(g, new Ellipse2D.Double(callout.x() + 10, callout.y() + 12, 6, 6), accent);
            g.setColor(active ? new Color(0xD4FFF8) : LABEL);
            g.drawString(callout.label(), callout.x() + 23, callout.y() + 19.6f);
        }
    }

    private static Shape frontWing() {
        Path2D path = new Path2D.Double();
        path.moveTo(151, 28);
        path.curveTo(175, 25, 196, 29, 214, 37);
        path.lineTo(256, 37);
        path.curveTo(274, 29, 295, 25, 319, 28);
        path.lineTo(319, 52);
        path.curveTo(292, 57, 272, 54, 253, 51);
        path.lineTo(217, 51);
        path.curveTo(198, 54, 178, 57, 151, 52);
        path.closePath();
        return path;
    }

    private static Shape body() {
        Path2D path = new Path2D.Double();
        path.moveTo(235, 32);
        path.curveTo(242, 32, 245, 41, 246, 51);
        path.curveTo(250, 79, 249, 103, 257, 123);
        path.curveTo(273, 130, 288, 143, 292, 164);
        path.curveTo(299, 191, 280, 224, 266, 240);
        path.curveTo(252, 256, 251, 281, 248, 293);
        path.lineTo(222, 293);
        path.curveTo(219, 281, 218, 256, 204, 240);
        path.curveTo(190, 224, 171, 191, 178, 164);
        path.curveTo(182, 143, 197, 130, 213, 123);
        path.curveTo(221, 103, 220, 79, 224, 51);
        path.curveTo(225, 41, 228, 32, 235, 32);
        path.closePath();
        return path;
    }

    private static Shape cockpit() {
        Path2D path = new Path2D.Double();
        path.moveTo(235, 135);
        path.curveTo(254, 132, 255, 151, 252, 169);
        path.curveTo(250, 184, 242, 190, 235, 189);
        path.curveTo(228, 190, 220, 184, 218, 169);
        path.curveTo(215, 151, 216, 132, 235, 135);
        path.closePath();
        return path;
    }

    private static Shape rounded(double x, double y, double width, double height, double arc) {
        return new RoundRectangle2D.Double(x, y, width, height, arc, arc);
    }

    private static Shape path(double x, double y, double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(x, y);
        for (int index = 0; index < points.length; index += 2) {
            path.lineTo(points[index], points[index + 1]);
        }
        return path;
    }

    private static Shape union(Shape... shapes) {
        Area area = new Area();
        for (Shape shape : shapes) {
            area.add(new Area(shape));
        }
        return area;
    }

    private static Shape unionLines(Shape... shapes) {
        Path2D path = new Path2D.Double();
        for (Shape shape : shapes) {
            path.append(shape, false);
        }
        return path;
    }

    private static Color translucent(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    private static void fill(Graphics2D g, Shape shape, Color color) {
        g.setColor(color);
        g.fill(shape);
    }

    private static void draw(Graphics2D g, Shape shape, Color color, float width) {
        g.setColor(color);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
    }
}
