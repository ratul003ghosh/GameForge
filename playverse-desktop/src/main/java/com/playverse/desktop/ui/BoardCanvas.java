package com.playverse.desktop.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Draws every game from the server's STATE snapshots and turns clicks and drags into moves.
 * The server is the referee: this class only shows what it is told and sends what you click.
 */
class BoardCanvas extends JComponent {

    interface FlickSender {
        void flick(double vx, double vy);
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final double FULL_POWER_DRAG = 42;
    private static final int[][] BINGO_LINES = bingoLines();

    private final Consumer<ObjectNode> onMove;
    private final FlickSender onFlick;
    private JsonNode state;
    private final Map<String, double[]> bodies = new HashMap<>(); // id -> {x, y, out}
    private final Map<String, String> owners = new HashMap<>();

    // layout of the last paint, used for hit-testing
    private double ox;
    private double oy;
    private double size;
    private double scale;
    private int hoverCell = -1;
    private String[] hoverLine;
    private double[] aim; // world coords of the pointer while dragging

    BoardCanvas(Consumer<ObjectNode> onMove, FlickSender onFlick) {
        this.onMove = onMove;
        this.onFlick = onFlick;
        setPreferredSize(new Dimension(560, 560));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hover(e.getX(), e.getY());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverCell = -1;
                hoverLine = null;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                startAim(e.getX(), e.getY());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (aim != null) {
                    aim = toWorld(e.getX(), e.getY());
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (aim != null) {
                    releaseAim(e.getX(), e.getY());
                } else {
                    click(e.getX(), e.getY());
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    void setState(JsonNode st) {
        boolean newRound = state == null || state.path("round").asInt() != st.path("round").asInt()
                || !state.path("game").asText().equals(st.path("game").asText());
        state = st;
        JsonNode b = st.path("board");
        if (b.has("bodies")) {
            if (newRound || !b.path("moving").asBoolean()) {
                bodies.clear();
            }
            readBodies(b.path("bodies"));
        }
        if (!isMyTurn()) {
            aim = null;
        }
        repaint();
    }

    void setFrame(JsonNode frame) {
        bodies.clear();
        readBodies(frame);
        repaint();
    }

    private void readBodies(JsonNode list) {
        for (JsonNode body : list) {
            bodies.put(body.path("id").asText(), new double[]{body.path("x").asDouble(), body.path("y").asDouble(),
                    body.path("out").asBoolean() ? 1 : 0, body.path("a").asDouble()});
            owners.put(body.path("id").asText(), body.path("owner").asText());
        }
    }

    // ------------------------------------------------------------------ helpers

    private String game() {
        return state == null ? "" : state.path("game").asText();
    }

    private String me() {
        return state.path("you").asText();
    }

    private boolean isMyTurn() {
        return state != null && "PLAYING".equals(state.path("phase").asText())
                && me().equals(state.path("turnPlayerId").asText());
    }

    private Color colorOf(String playerId) {
        for (JsonNode p : state.path("players")) {
            if (p.path("id").asText().equals(playerId)) return Theme.color(p.path("color").asText());
        }
        return Theme.TEXT_3;
    }

    private String nameOf(String playerId) {
        for (JsonNode p : state.path("players")) {
            if (p.path("id").asText().equals(playerId)) {
                return p.path("name").asText();
            }
        }
        return "";
    }

    private String initialOf(String playerId) {
        for (JsonNode p : state.path("players")) {
            if (p.path("id").asText().equals(playerId)) {
                String n = p.path("name").asText("?").trim();
                return n.isEmpty() ? "?" : n.substring(0, 1).toUpperCase();
            }
        }
        return "?";
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Theme.CARD);
        g.fillRect(0, 0, getWidth(), getHeight());
        if (state == null) {
            g.dispose();
            return;
        }
        boolean paper = switch (game()) {
            case "TIC_TAC_TOE", "DOTS_AND_BOXES", "BINGO" -> true;
            default -> false;
        };
        if (paper) paintDesk(g, 6, 6, getWidth() - 12, getHeight() - 12); // the sheet lies on the desk
        switch (game()) {
            case "TIC_TAC_TOE" -> paintTicTacToe(g);
            case "DOTS_AND_BOXES" -> paintDots(g);
            case "BINGO" -> paintBingo(g);
            case "BULLSEYE", "DESK_DUEL" -> paintMat(g);
            default -> {
            }
        }
        g.dispose();
    }

    private void fitSquare(double aspect) {
        // paper games leave a strip of desk around the sheet
        double inset = game().equals("BULLSEYE") || game().equals("DESK_DUEL") ? 16 : 64;
        double w = getWidth() - inset;
        double h = getHeight() - inset;
        double bw = Math.min(w, h * aspect);
        double bh = bw / aspect;
        size = bw;
        ox = (getWidth() - bw) / 2;
        oy = (getHeight() - bh) / 2;
    }

    // ---- the wooden desk (painted once per size, then reused)

    private BufferedImage wood;

    private void paintDesk(Graphics2D g, double x, double y, double w, double h) {
        int iw = Math.max(1, (int) Math.round(w));
        int ih = Math.max(1, (int) Math.round(h));
        if (wood == null || wood.getWidth() != iw || wood.getHeight() != ih) {
            wood = paintWood(iw, ih);
        }
        Graphics2D d = (Graphics2D) g.create();
        RoundRectangle2D shape = new RoundRectangle2D.Double(x, y, w, h, 28, 28);
        d.setColor(new Color(0x5E3517)); // the front lip of the desk
        d.fill(new RoundRectangle2D.Double(x, y + 6, w, h, 28, 28));
        d.clip(shape);
        d.drawImage(wood, (int) Math.round(x), (int) Math.round(y), null);
        d.dispose();
    }

    private static BufferedImage paintWood(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        java.util.Random rand = new java.util.Random(11);
        boolean vertical = h > w * 1.15; // planks run along the long side
        if (vertical) {
            g.translate(w, 0);
            g.rotate(Math.PI / 2);
        }
        int len = vertical ? h : w;
        int across = vertical ? w : h;
        g.setColor(Theme.WOOD);
        g.fillRect(0, 0, len, across);
        int rows = Math.max(3, Math.round(across / 125f));
        double rowH = across / (double) rows;
        for (int r = 0; r < rows; r++) {
            double y0 = r * rowH;
            double x = -rand.nextDouble() * len * 0.45;
            while (x < len) {
                double plank = len * (0.42 + rand.nextDouble() * 0.5);
                double x0 = Math.max(0, x);
                double x1 = Math.min(len, x + plank);
                double tone = (rand.nextDouble() - 0.5) * 0.18;
                g.setColor(tone > 0 ? new Color(255, 214, 160, (int) (tone * 255)) : new Color(70, 30, 5, (int) (-tone * 255)));
                g.fill(new Rectangle2D.Double(x0, y0, x1 - x0, rowH));
                int lines = (int) Math.round(rowH / 4.5);
                for (int i = 0; i < lines; i++) {
                    double gy = y0 + (i + rand.nextDouble()) * rowH / lines;
                    double amp = 0.8 + rand.nextDouble() * 2.6;
                    double freq = 0.004 + rand.nextDouble() * 0.009;
                    double phase = rand.nextDouble() * 6.3;
                    java.awt.geom.Path2D.Double grain = new java.awt.geom.Path2D.Double();
                    for (double gx = x0; gx <= x1; gx += 8) {
                        double yy = gy + Math.sin(gx * freq + phase) * amp;
                        if (gx == x0) grain.moveTo(gx, yy);
                        else grain.lineTo(gx, yy);
                    }
                    g.setColor(new Color(82, 38, 10, 18 + rand.nextInt(38)));
                    g.setStroke(new BasicStroke((float) (0.6 + rand.nextDouble() * 1.2)));
                    g.draw(grain);
                }
                if (x1 < len) {
                    g.setColor(new Color(58, 26, 6, 140));
                    g.fill(new Rectangle2D.Double(x1 - 1, y0, 2, rowH));
                }
                x += plank;
            }
            if (r > 0) {
                g.setColor(new Color(58, 26, 6, 158));
                g.fill(new Rectangle2D.Double(0, y0 - 1, len, 2));
            }
        }
        g.dispose();
        return img;
    }

    private void paintGraphPaper(Graphics2D g, double x, double y, double w, double h, double step) {
        // a sheet of cream paper with a soft shadow on the desk
        g.setColor(new Color(40, 15, 0, 70));
        g.fill(new Rectangle2D.Double(x + 3, y + 6, w, h));
        g.setColor(Theme.CREAM);
        g.fill(new Rectangle2D.Double(x, y, w, h));
        g.setColor(Theme.PAPER_LINE);
        g.setStroke(new BasicStroke(1f));
        for (double gx = x + step; gx < x + w; gx += step) g.draw(new Line2D.Double(gx, y, gx, y + h));
        for (double gy = y + step; gy < y + h; gy += step) g.draw(new Line2D.Double(x, gy, x + w, gy));
    }

    private static void highlighter(Graphics2D g, double x1, double y1, double x2, double y2, double width) {
        g.setColor(Theme.alpha(Theme.SUN, 200));
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    private static void pen(Graphics2D g, Color color, double width) {
        g.setColor(color);
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    // ---- Tic-Tac-Toe

    private void paintTicTacToe(Graphics2D g) {
        fitSquare(1);
        paintGraphPaper(g, ox, oy, size, size, size / 18);
        double m = size * 0.1;
        double cell = (size - 2 * m) / 3;
        JsonNode b = state.path("board");
        if (b.has("winLine")) {
            int a = b.path("winLine").get(0).asInt();
            int c = b.path("winLine").get(2).asInt();
            double[] p1 = tttCenter(a, m, cell);
            double[] p2 = tttCenter(c, m, cell);
            double dx = (p2[0] - p1[0]) * 0.12;
            double dy = (p2[1] - p1[1]) * 0.12;
            highlighter(g, p1[0] - dx, p1[1] - dy, p2[0] + dx, p2[1] + dy, cell * 0.42);
        }
        pen(g, Theme.BOARD_INK, Math.max(2, size * 0.009));
        for (int i = 1; i <= 2; i++) {
            g.draw(new Line2D.Double(ox + m + cell * i, oy + m * 0.8, ox + m + cell * i, oy + size - m * 0.8));
            g.draw(new Line2D.Double(ox + m * 0.8, oy + m + cell * i, ox + size - m * 0.8, oy + m + cell * i));
        }
        String x = b.path("x").asText();
        for (int i = 0; i < 9; i++) {
            JsonNode owner = b.path("board").get(i);
            if (owner != null && !owner.isNull()) {
                drawMark(g, i, owner.asText().equals(x), colorOf(owner.asText()), m, cell);
            }
        }
        if (isMyTurn() && hoverCell >= 0 && b.path("board").get(hoverCell).isNull()) {
            g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.3f));
            drawMark(g, hoverCell, me().equals(x), colorOf(me()), m, cell);
            g.setComposite(java.awt.AlphaComposite.SrcOver);
        }
    }

    private double[] tttCenter(int i, double m, double cell) {
        return new double[]{ox + m + (i % 3) * cell + cell / 2, oy + m + (i / 3) * cell + cell / 2};
    }

    private void drawMark(Graphics2D g, int i, boolean isX, Color color, double m, double cell) {
        double[] c = tttCenter(i, m, cell);
        double r = cell * 0.3;
        pen(g, color, Math.max(3, cell * 0.075));
        if (isX) {
            g.draw(new Line2D.Double(c[0] - r, c[1] - r, c[0] + r, c[1] + r));
            g.draw(new Line2D.Double(c[0] + r, c[1] - r, c[0] - r, c[1] + r));
        } else {
            g.draw(new Ellipse2D.Double(c[0] - r, c[1] - r, r * 2, r * 2));
        }
    }

    // ---- Dots & Boxes

    private void paintDots(Graphics2D g) {
        fitSquare(1);
        JsonNode b = state.path("board");
        int n = b.path("size").asInt();
        paintGraphPaper(g, ox, oy, size, size, size / (n * 4.0));
        double m = size * 0.09;
        double gap = (size - 2 * m) / n;

        JsonNode boxes = b.path("boxes");
        Font letter = Theme.font(Font.BOLD, (float) (gap * 0.45));
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i).isNull()) continue;
            String owner = boxes.get(i).asText();
            double x = ox + m + (i % n) * gap;
            double y = oy + m + (i / n) * gap;
            g.setColor(Theme.alpha(colorOf(owner), 45));
            g.fill(new Rectangle2D.Double(x + 3, y + 3, gap - 6, gap - 6));
            g.setColor(colorOf(owner));
            centerText(g, initialOf(owner), letter, x + gap / 2, y + gap / 2);
        }
        if (b.has("last")) {
            double[] s = dotsSegment(b.path("last").path("orient").asText(), b.path("last").path("index").asInt(), n, m, gap);
            highlighter(g, s[0], s[1], s[2], s[3], gap * 0.28);
        }
        double lw = Math.max(3, gap * 0.075);
        for (String orient : new String[]{"H", "V"}) {
            JsonNode lines = b.path(orient.equals("H") ? "h" : "v");
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).isNull()) continue;
                double[] s = dotsSegment(orient, i, n, m, gap);
                pen(g, colorOf(lines.get(i).asText()), lw);
                g.draw(new Line2D.Double(s[0], s[1], s[2], s[3]));
            }
        }
        if (hoverLine != null && isMyTurn()) {
            double[] s = dotsSegment(hoverLine[0], Integer.parseInt(hoverLine[1]), n, m, gap);
            g.setColor(Theme.alpha(colorOf(me()), 140));
            g.setStroke(new BasicStroke((float) lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                    new float[]{(float) lw * 1.2f, (float) lw * 1.4f}, 0f));
            g.draw(new Line2D.Double(s[0], s[1], s[2], s[3]));
        }
        g.setColor(Theme.BOARD_INK);
        double dot = Math.max(3.5, gap * 0.06);
        for (int r = 0; r <= n; r++) {
            for (int c = 0; c <= n; c++) {
                g.fill(new Ellipse2D.Double(ox + m + c * gap - dot, oy + m + r * gap - dot, dot * 2, dot * 2));
            }
        }
    }

    private double[] dotsSegment(String orient, int index, int n, double m, double gap) {
        if (orient.equals("H")) {
            int r = index / n;
            int c = index % n;
            return new double[]{ox + m + c * gap, oy + m + r * gap, ox + m + (c + 1) * gap, oy + m + r * gap};
        }
        int r = index / (n + 1);
        int c = index % (n + 1);
        return new double[]{ox + m + c * gap, oy + m + r * gap, ox + m + c * gap, oy + m + (r + 1) * gap};
    }

    private String[] dotsLineAt(int px, int py) {
        JsonNode b = state.path("board");
        int n = b.path("size").asInt();
        double m = size * 0.09;
        double gap = (size - 2 * m) / n;
        String[] best = null;
        double bestDist = gap * 0.32;
        for (String orient : new String[]{"H", "V"}) {
            JsonNode lines = b.path(orient.equals("H") ? "h" : "v");
            for (int i = 0; i < lines.size(); i++) {
                if (!lines.get(i).isNull()) continue;
                double[] s = dotsSegment(orient, i, n, m, gap);
                double d = Line2D.ptSegDist(s[0], s[1], s[2], s[3], px, py);
                if (d < bestDist) {
                    bestDist = d;
                    best = new String[]{orient, String.valueOf(i)};
                }
            }
        }
        return best;
    }

    // ---- Bingo

    private void paintBingo(Graphics2D g) {
        fitSquare(1 / 1.14);
        double w = size;
        double h = size * 1.14;
        paintGraphPaper(g, ox, oy, w, h, w / 20);
        JsonNode b = state.path("board");
        if (!b.has("card")) return;
        double m = w * 0.08;
        double cell = (w - 2 * m) / 5;
        double top = oy + m + cell * 0.95;
        Map<Integer, String> calledBy = new HashMap<>();
        for (int i = 0; i < b.path("called").size(); i++) {
            calledBy.put(b.path("called").get(i).asInt(), b.path("callers").get(i).asText());
        }
        int lines = b.path("myLines").size();

        Font header = Theme.font(Font.BOLD, (float) (cell * 0.55));
        String word = "BINGO";
        for (int i = 0; i < 5; i++) {
            double x = ox + m + i * cell + cell / 2;
            double y = oy + m + cell * 0.45;
            g.setColor(Theme.BOARD_INK);
            centerText(g, String.valueOf(word.charAt(i)), header, x, y);
            if (i < lines) {
                pen(g, Theme.PEN_RED, Math.max(2.5, cell * 0.06));
                g.draw(new Line2D.Double(x - cell * 0.28, y + cell * 0.2, x + cell * 0.28, y - cell * 0.2));
            }
        }
        for (JsonNode li : b.path("myLines")) {
            int[] cells = BINGO_LINES[li.asInt()];
            double[] a = bingoCenter(cells[0], m, top, cell);
            double[] z = bingoCenter(cells[4], m, top, cell);
            double ex = (z[0] - a[0]) * 0.1;
            double ey = (z[1] - a[1]) * 0.1;
            highlighter(g, a[0] - ex, a[1] - ey, z[0] + ex, z[1] + ey, cell * 0.5);
        }
        if (isMyTurn() && hoverCell >= 0 && !calledBy.containsKey(b.path("card").get(hoverCell).asInt())) {
            g.setColor(new Color(31, 79, 209, 26));
            g.fill(new Rectangle2D.Double(ox + m + (hoverCell % 5) * cell + 2, top + (hoverCell / 5) * cell + 2, cell - 4, cell - 4));
        }
        pen(g, Theme.BOARD_INK, Math.max(1.5, cell * 0.025));
        for (int i = 0; i <= 5; i++) {
            g.draw(new Line2D.Double(ox + m + i * cell, top, ox + m + i * cell, top + 5 * cell));
            g.draw(new Line2D.Double(ox + m, top + i * cell, ox + m + 5 * cell, top + i * cell));
        }
        Font number = Theme.font(Font.BOLD, (float) (cell * 0.4));
        for (int i = 0; i < 25; i++) {
            int value = b.path("card").get(i).asInt();
            double[] c = bingoCenter(i, m, top, cell);
            String caller = calledBy.get(value);
            g.setColor(caller != null ? Theme.alpha(Theme.BOARD_INK, 120) : Theme.BOARD_INK);
            centerText(g, String.valueOf(value), number, c[0], c[1]);
            if (caller != null) {
                pen(g, colorOf(caller), Math.max(2.5, cell * 0.055));
                g.draw(new Line2D.Double(c[0] - cell * 0.3, c[1] + cell * 0.26, c[0] + cell * 0.3, c[1] - cell * 0.26));
            }
        }
    }

    private double[] bingoCenter(int i, double m, double top, double cell) {
        return new double[]{ox + m + (i % 5) * cell + cell / 2, top + (i / 5) * cell + cell / 2};
    }

    private int bingoCellAt(int px, int py) {
        double m = size * 0.08;
        double cell = (size - 2 * m) / 5;
        double top = oy + m + cell * 0.95;
        int c = (int) Math.floor((px - ox - m) / cell);
        int r = (int) Math.floor((py - top) / cell);
        return c >= 0 && c < 5 && r >= 0 && r < 5 ? r * 5 + c : -1;
    }

    private static int[][] bingoLines() {
        int[][] lines = new int[12][5];
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 5; j++) {
                lines[i][j] = i * 5 + j;
                lines[5 + i][j] = j * 5 + i;
            }
            lines[10][i] = i * 5 + i;
            lines[11][i] = i * 5 + (4 - i);
        }
        return lines;
    }

    // ---- Bullseye (a round table) and Desk Duel (a wide desk): pens that slide and spin

    private void paintMat(Graphics2D g) {
        JsonNode b = state.path("board");
        double worldW = b.path("width").asDouble();
        double worldH = b.path("height").asDouble();
        boolean bullseye = game().equals("BULLSEYE");
        fitSquare(worldW / worldH);
        scale = size / worldW;
        double w = size;
        double h = worldH * scale;

        if (bullseye) {
            paintRoundTable(g, ox, oy, w);
            JsonNode t = b.path("target");
            Color[] fills = {new Color(86, 152, 218, 184), new Color(226, 233, 246, 200), new Color(238, 128, 150, 225), new Color(0xF2A65A)};
            JsonNode rings = t.path("rings");
            double cx = ox + t.path("x").asDouble() * scale;
            double cy = oy + t.path("y").asDouble() * scale;
            for (int i = rings.size() - 1, k = 0; i >= 0; i--, k++) {
                double rr = rings.get(i).path("r").asDouble() * scale;
                g.setColor(fills[k]);
                g.fill(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
                g.setColor(new Color(255, 255, 255, 180));
                g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
            }
            g.setColor(Theme.BOARD_INK);
            for (int i = 0; i < rings.size(); i++) {
                double inner = i == 0 ? 0 : rings.get(i - 1).path("r").asDouble();
                double outer = rings.get(i).path("r").asDouble();
                double ty = i == 0 ? cy : cy - (inner + outer) / 2 * scale;
                centerText(g, rings.get(i).path("points").asText(), Theme.font(Font.BOLD, 11), cx, ty);
            }
            // the dashed line a pen must cross
            double lx = b.path("lineX").asDouble();
            double dx = lx - worldW / 2;
            double half = Math.sqrt(Math.max(0, worldW * worldW / 4 - dx * dx)) - 3;
            g.setColor(new Color(255, 255, 255, 190));
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[]{7f, 6f}, 0f));
            g.draw(new Line2D.Double(ox + lx * scale, oy + (worldH / 2 - half) * scale, ox + lx * scale, oy + (worldH / 2 + half) * scale));
        } else {
            paintDesk(g, ox, oy, w, h);
        }

        double len = (b.path("penHalf").asDouble(12.5) + b.path("penRadius").asDouble(1.5)) * 2 * scale;
        String turnId = "PLAYING".equals(state.path("phase").asText()) ? state.path("turnPlayerId").asText(null) : null;
        boolean moving = b.path("moving").asBoolean();
        for (Map.Entry<String, double[]> e : bodies.entrySet()) {
            double[] p = e.getValue();
            if (p[2] > 0) continue; // fell off
            String owner = owners.get(e.getKey());
            boolean turn = !bullseye && e.getKey().equals(turnId) && !moving;
            drawPen(g, ox + p[0] * scale, oy + p[1] * scale, len, p[3], colorOf(owner), turn);
            nameTag(g, ox + p[0] * scale, oy + p[1] * scale - Math.abs(Math.sin(p[3])) * len / 2 - 16, nameOf(owner), turn ? Theme.SUN : colorOf(owner));
        }
        double[] v = null;
        double[] pen = penPos();
        if (aim != null && isMyTurn() && pen != null) {
            v = launch(pen, aim);
        }
        if (bullseye && turnId != null && !moving) {
            double a = v == null ? 0 : Math.atan2(v[1], v[0]);
            double sx = ox + b.path("startX").asDouble() * scale;
            double sy = oy + b.path("startY").asDouble() * scale;
            drawPen(g, sx, sy, len, a, colorOf(turnId), true);
            nameTag(g, sx, sy - Math.abs(Math.sin(a)) * len / 2 - 18, nameOf(turnId), Theme.SUN);
        }
        if (v != null) {
            double cx = ox + pen[0] * scale;
            double cy = oy + pen[1] * scale;
            g.setColor(new Color(255, 255, 255, 210));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Line2D.Double(cx, cy, ox + aim[0] * scale, oy + aim[1] * scale));
            double speed = Math.hypot(v[0], v[1]);
            double dist = speed * speed / (2 * b.path("friction").asDouble(55));
            g.setColor(Theme.SUN);
            int steps = Math.max(4, (int) Math.round(dist * scale / 13));
            for (int i = 1; i <= steps; i++) {
                double t = i / (double) steps;
                double px = cx + v[0] / speed * dist * scale * t;
                double py = cy + v[1] / speed * dist * scale * t;
                g.fill(new Ellipse2D.Double(px - 2.6, py - 2.6, 5.2, 5.2));
            }
            int pct = (int) Math.round(speed / b.path("maxSpeed").asDouble(150) * 100);
            g.setColor(Theme.SUN);
            centerText(g, pct + "%", Theme.font(Font.BOLD, 14), cx, cy - len * 0.5 - 40);
        }
    }

    /** The round Bullseye table: wood cut into a circle, with its edge showing underneath. */
    private void paintRoundTable(Graphics2D g, double x, double y, double d) {
        Graphics2D t = (Graphics2D) g.create();
        t.setColor(new Color(0x4A2A12));
        t.fill(new Ellipse2D.Double(x, y + 7, d, d));
        int size = Math.max(1, (int) Math.round(d));
        if (wood == null || wood.getWidth() != size || wood.getHeight() != size) {
            wood = paintWood(size, size);
        }
        t.clip(new Ellipse2D.Double(x, y, d, d));
        t.drawImage(wood, (int) Math.round(x), (int) Math.round(y), null);
        t.setPaint(new java.awt.RadialGradientPaint((float) (x + d / 2), (float) (y + d / 2), (float) (d / 2),
                new float[]{0.82f, 1f}, new Color[]{new Color(30, 10, 0, 0), new Color(30, 10, 0, 90)}));
        t.fill(new Ellipse2D.Double(x, y, d, d));
        t.dispose();
        g.setColor(new Color(255, 228, 190, 110));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Ellipse2D.Double(x + 1, y + 1, d - 2, d - 2));
    }

    /** A ballpoint pen lying on the desk, centred on (x, y), pointing its tip along angle. */
    private void drawPen(Graphics2D g, double x, double y, double len, double angle, Color color, boolean highlight) {
        Graphics2D p = (Graphics2D) g.create();
        p.translate(x, y);
        p.rotate(angle);
        double w = Math.max(4.5, len * 0.068);
        double half = len / 2;
        if (highlight) {
            double wide = Math.max(14, len * 0.15);
            p.setColor(new Color(255, 210, 63, 36));
            RoundRectangle2D halo = new RoundRectangle2D.Double(-half - wide * 0.35, -wide / 2, len + wide * 0.7, wide, wide, wide);
            p.fill(halo);
            p.setColor(Theme.SUN);
            p.setStroke(new BasicStroke(2.2f));
            p.draw(halo);
        }
        p.setColor(new Color(30, 10, 0, 90)); // shadow on the wood
        p.fill(new RoundRectangle2D.Double(-half + w * 0.5, -w / 2 + w * 0.6, len * 0.88, w, w, w));
        double gripStart = half - len * 0.3;
        double coneStart = half - len * 0.11;
        p.setPaint(new java.awt.GradientPaint(0, (float) (-w / 2), Theme.lighter(color, 0.4), 0, (float) (w / 2), Theme.darker(color, 0.4)));
        p.fill(new RoundRectangle2D.Double(-half, -w / 2, gripStart + half + 2, w, w, w));
        p.setColor(new Color(0xE3E7EF)); // clip
        p.fill(new RoundRectangle2D.Double(-half + len * 0.05, -w * 0.78, len * 0.3, w * 0.32, w * 0.3, w * 0.3));
        p.setColor(new Color(255, 255, 255, 90)); // shine
        p.fill(new Rectangle2D.Double(-half + len * 0.08, -w * 0.22, gripStart + half - len * 0.1, w * 0.14));
        p.setColor(new Color(0x2A2635)); // rubber grip
        p.fill(new Rectangle2D.Double(gripStart, -w * 0.47, coneStart - gripStart, w * 0.94));
        java.awt.geom.Path2D.Double cone = new java.awt.geom.Path2D.Double();
        cone.moveTo(coneStart, -w * 0.44);
        cone.lineTo(coneStart, w * 0.44);
        cone.lineTo(half - 1, w * 0.1);
        cone.lineTo(half - 1, -w * 0.1);
        cone.closePath();
        p.setColor(new Color(0xC4CAD6));
        p.fill(cone);
        p.setColor(color);
        double tip = Math.max(1.2, w * 0.13);
        p.fill(new Ellipse2D.Double(half - tip, -tip, tip * 2, tip * 2));
        p.dispose();
    }

    private void nameTag(Graphics2D g, double x, double y, String text, Color rim) {
        if (text == null || text.isEmpty()) return;
        Font font = Theme.font(Font.BOLD, 12);
        FontMetrics fm = g.getFontMetrics(font);
        double pw = fm.stringWidth(text) + 18;
        double ph = 22;
        double left = Math.max(ox + 2, Math.min(ox + size - pw - 2, x - pw / 2));
        RoundRectangle2D pill = new RoundRectangle2D.Double(left, y - ph / 2, pw, ph, ph, ph);
        g.setColor(new Color(30, 22, 58, 240));
        g.fill(pill);
        g.setColor(rim);
        g.setStroke(new BasicStroke(2f));
        g.draw(pill);
        g.setColor(Color.WHITE);
        centerText(g, text, font, left + pw / 2, y);
    }

    private double[] penPos() {
        JsonNode b = state.path("board");
        if (game().equals("BULLSEYE")) {
            return new double[]{b.path("startX").asDouble(), b.path("startY").asDouble(), 0};
        }
        double[] mine = bodies.get(me());
        return mine == null ? null : new double[]{mine[0], mine[1], mine[3]};
    }

    private double[] launch(double[] pen, double[] pointer) {
        double dx = pen[0] - pointer[0];
        double dy = pen[1] - pointer[1];
        double len = Math.hypot(dx, dy);
        if (len < 0.5) return null;
        double max = state.path("board").path("maxSpeed").asDouble(150);
        double speed = Math.min(max, len / FULL_POWER_DRAG * max);
        return new double[]{dx / len * speed, dy / len * speed};
    }

    private double[] toWorld(int px, int py) {
        return new double[]{(px - ox) / scale, (py - oy) / scale};
    }

    // ------------------------------------------------------------------ input

    private void hover(int x, int y) {
        switch (game()) {
            case "TIC_TAC_TOE" -> {
                double m = size * 0.1;
                double cell = (size - 2 * m) / 3;
                int c = (int) Math.floor((x - ox - m) / cell);
                int r = (int) Math.floor((y - oy - m) / cell);
                hoverCell = c >= 0 && c < 3 && r >= 0 && r < 3 ? r * 3 + c : -1;
            }
            case "DOTS_AND_BOXES" -> hoverLine = dotsLineAt(x, y);
            case "BINGO" -> hoverCell = bingoCellAt(x, y);
            default -> {
                return;
            }
        }
        repaint();
    }

    private void click(int x, int y) {
        if (!isMyTurn()) return;
        JsonNode b = state.path("board");
        ObjectNode move = MAPPER.createObjectNode();
        switch (game()) {
            case "TIC_TAC_TOE" -> {
                hover(x, y);
                if (hoverCell < 0 || !b.path("board").get(hoverCell).isNull()) return;
                move.put("cell", hoverCell);
            }
            case "DOTS_AND_BOXES" -> {
                String[] line = dotsLineAt(x, y);
                if (line == null) return;
                move.put("orient", line[0]);
                move.put("index", Integer.parseInt(line[1]));
                hoverLine = null;
            }
            case "BINGO" -> {
                int cell = bingoCellAt(x, y);
                if (cell < 0) return;
                int number = b.path("card").get(cell).asInt();
                for (JsonNode n : b.path("called")) {
                    if (n.asInt() == number) return;
                }
                move.put("number", number);
            }
            default -> {
                return;
            }
        }
        onMove.accept(move);
    }

    private void startAim(int x, int y) {
        if (!(game().equals("BULLSEYE") || game().equals("DESK_DUEL")) || !isMyTurn()) return;
        double[] pen = penPos();
        if (pen == null || state.path("board").path("moving").asBoolean()) return;
        double[] p = toWorld(x, y);
        // grab anywhere along the pen (and a little around it)
        JsonNode b = state.path("board");
        double half = game().equals("BULLSEYE") ? 0 : b.path("penHalf").asDouble(12.5);
        double ux = Math.cos(pen[2]);
        double uy = Math.sin(pen[2]);
        double t = Math.max(-half, Math.min(half, (p[0] - pen[0]) * ux + (p[1] - pen[1]) * uy));
        double dist = Math.hypot(p[0] - (pen[0] + ux * t), p[1] - (pen[1] + uy * t));
        if (dist <= b.path("penRadius").asDouble(1.5) + 7) {
            aim = p;
            repaint();
        }
    }

    private void releaseAim(int x, int y) {
        double[] pen = penPos();
        double[] v = pen == null ? null : launch(pen, toWorld(x, y));
        aim = null;
        repaint();
        if (v != null && Math.hypot(v[0], v[1]) >= 8 && isMyTurn()) {
            onFlick.flick(v[0], v[1]);
        }
    }

    private static void centerText(Graphics2D g, String text, Font font, double cx, double cy) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        float x = (float) (cx - fm.stringWidth(text) / 2.0);
        float y = (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0);
        g.drawString(text, x, y);
    }
}
