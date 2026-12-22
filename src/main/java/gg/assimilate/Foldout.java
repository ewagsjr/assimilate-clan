package gg.assimilate;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** One line with an arrow that shows or hides the details below it. A real button, so the keyboard works too. */
final class Foldout extends JButton {
    private static final int INDENT = 12;

    private boolean open;

    /** Adds the line and its details to a column. */
    static void add(JPanel column, String title, String details, Color color, boolean open,
                    Consumer<Boolean> onToggle) {
        JPanel body = indented(details, color);
        body.setVisible(open);

        Foldout line = new Foldout(title, color, open);
        line.addActionListener(e -> {
            line.open = !line.open;
            body.setVisible(line.open);
            onToggle.accept(line.open);
            Ui.refresh(column);
        });
        Ui.addRow(column, line);
        Ui.addRow(column, body);
    }

    /** A line with nothing to open, lined up with the ones that have an arrow. */
    static void addPlain(JPanel column, String title, Color color) {
        Ui.addRow(column, indented(title, color));
    }

    private static JPanel indented(String value, Color color) {
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(0, INDENT, 0, 0));
        body.add(smallText(new Ui.WrappingText(value), color), BorderLayout.CENTER);
        return body;
    }

    private static Ui.WrappingText smallText(Ui.WrappingText text, Color color) {
        text.setFont(FontManager.getRunescapeSmallFont());
        text.setForeground(color);
        return text;
    }

    private Foldout(String title, Color color, boolean open) {
        this.open = open;
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(0, INDENT, 0, 0));
        setContentAreaFilled(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(title);
        Ui.WrappingText text = new Ui.WrappingText(title) {
            @Override
            public boolean contains(int x, int y) {
                return false; // lets clicks and the hand cursor reach the button
            }
        };
        text.setFocusable(false);
        add(smallText(text, color), BorderLayout.CENTER);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    /** Painted, because the RuneScape fonts have no arrows. Orange marks keyboard focus. */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D arrow = (Graphics2D) graphics.create();
        arrow.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        arrow.setColor(isFocusOwner() ? ColorScheme.BRAND_ORANGE : ColorScheme.LIGHT_GRAY_COLOR);
        int lineHeight = getFontMetrics(FontManager.getRunescapeSmallFont()).getHeight();
        int middle = Ui.TEXT_PADDING + lineHeight / 2;
        if (open) {
            arrow.fillPolygon(new int[]{0, 8, 4}, new int[]{middle - 2, middle - 2, middle + 3}, 3);
        } else {
            arrow.fillPolygon(new int[]{1, 1, 6}, new int[]{middle - 4, middle + 4, middle}, 3);
        }
        arrow.dispose();
    }
}
