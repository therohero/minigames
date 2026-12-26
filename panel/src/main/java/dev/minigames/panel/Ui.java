package dev.minigames.panel;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;

/** Shared look of the panel. */
final class Ui {
    static final Color BG = new Color(0x17191f), SIDE = new Color(0x111318), CARD = new Color(0x20232b), TEXT = new Color(0xe8e6e3), DIM = new Color(0x979ba6),
            ACCENT = new Color(0xff8a4c), GOOD = new Color(0x5fcf80), WARN = new Color(0xf2c14e), BAD = new Color(0xef5b5b);

    static JLabel label(String s, float size, boolean bold, Color c) {
        JLabel l = new JLabel(s);
        l.setFont(l.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, size));
        l.setForeground(c);
        return l;
    }
    static JButton button(String s, Runnable r) {
        JButton b = new JButton(s);
        b.addActionListener(e -> r.run());
        b.setMargin(new Insets(6, 14, 6, 14));
        return b;
    }
    static JButton primary(String s, Runnable r) {
        JButton b = button(s, r);
        b.putClientProperty(FlatClientProperties.STYLE, "background: #ff8a4c; foreground: #1b1206; hoverBackground: #ffa06c; borderWidth: 0; font: bold");
        return b;
    }
    static JPanel card(LayoutManager l) {
        JPanel p = new JPanel(l);
        p.setBackground(CARD);
        p.setBorder(new EmptyBorder(14, 16, 14, 16));
        p.putClientProperty(FlatClientProperties.STYLE, "arc: 14");
        return p;
    }
    static JPanel clear(LayoutManager l) { JPanel p = new JPanel(l); p.setOpaque(false); return p; }
    static JPanel row(int gap, Component... c) {
        JPanel p = clear(null);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        for (Component x : c) {
            if (p.getComponentCount() > 0) p.add(Box.createHorizontalStrut(gap));
            if (x instanceof JComboBox<?>) x.setMaximumSize(x.getPreferredSize());
            p.add(x);
        }
        return p;
    }
    static JPanel page(String title) {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(BG);
        p.setBorder(new EmptyBorder(8, 24, 24, 24));
        p.add(label(title, 22, true, TEXT), BorderLayout.NORTH);
        return p;
    }
    static JScrollPane scroll(Component c) {
        JScrollPane s = new JScrollPane(c);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.getVerticalScrollBar().setUnitIncrement(18);
        s.getViewport().setBackground(c.getBackground());
        return s;
    }
    static void copy(String s) { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(s), null); }
}
