package dev.minigames.panel;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.util.ArrayDeque;

/** Last five minutes of one value. */
final class Chart extends JComponent {
    private final ArrayDeque<Double> data = new ArrayDeque<>();
    private final double min;
    private final Color color;
    private double max;
    Chart(double min, double max, Color c) { this.min = min; this.max = max; color = c; setPreferredSize(new Dimension(200, 120)); }
    void add(double v) { data.addLast(v); if (data.size() > 300) data.removeFirst(); repaint(); }
    void max(double m) { max = m; }
    void clear() { data.clear(); repaint(); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 40, h = getHeight() - 12;
        g.setFont(getFont().deriveFont(11f));
        for (int i = 0; i <= 2; i++) {
            int y = 6 + h * i / 2;
            g.setColor(new Color(0x2f333d));
            g.drawLine(34, y, 34 + w, y);
            g.setColor(Ui.DIM);
            g.drawString(String.valueOf(Math.round(max - (max - min) * i / 2)), 2, y + 4);
        }
        if (data.size() > 1) {
            Path2D p = new Path2D.Double();
            int i = 300 - data.size();
            boolean first = true;
            for (double v : data) {
                double x = 34 + w * (i++ / 299.0), y = 6 + h * (1 - Math.clamp((v - min) / (max - min), 0, 1));
                if (first) p.moveTo(x, y); else p.lineTo(x, y);
                first = false;
            }
            g.setColor(color);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(p);
        }
        g.dispose();
    }
}
