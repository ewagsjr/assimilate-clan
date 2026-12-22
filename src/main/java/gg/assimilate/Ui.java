package gg.assimilate;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.components.PluginErrorPanel;

/** The Swing building blocks shared by every tab. */
final class Ui {
    private static final int ROW_GAP = 3;
    private static final int CARD_GAP = 6;
    private static final int FALLBACK_TEXT_WIDTH = 200;
    static final int TEXT_PADDING = 2;

    private Ui() {
    }

    static JPanel column() {
        JPanel column = new JPanel(new GridBagLayout());
        column.setBackground(ColorScheme.DARK_GRAY_COLOR);
        return column;
    }

    static void addRow(JPanel column, Component child) {
        addRow(column, child, ROW_GAP);
    }

    private static void addRow(JPanel column, Component child, int gap) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = column.getComponentCount();
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.NORTHWEST;
        constraints.insets = new Insets(0, 0, gap, 0);
        column.add(child, constraints);
    }

    /** Takes the remaining height, which keeps the rows above it at the top. */
    static void addFiller(JPanel column) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = column.getComponentCount();
        constraints.weightx = 1;
        constraints.weighty = 1;
        column.add(Box.createGlue(), constraints);
    }

    static JPanel card(JPanel column) {
        JPanel card = column();
        card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        card.setBorder(new EmptyBorder(8, 8, 8, 8));
        addRow(column, card, CARD_GAP);
        return card;
    }

    static void heading(JPanel column, String value) {
        heading(column, value, ColorScheme.TEXT_COLOR);
    }

    static void heading(JPanel column, String value, Color color) {
        JTextArea heading = new WrappingText(value);
        heading.setFont(FontManager.getRunescapeBoldFont());
        heading.setForeground(color);
        addRow(column, heading);
    }

    static void text(JPanel column, String value) {
        text(column, value, ColorScheme.LIGHT_GRAY_COLOR);
    }

    static void text(JPanel column, String value, Color color) {
        JTextArea text = new WrappingText(value);
        text.setFont(FontManager.getRunescapeSmallFont());
        text.setForeground(color);
        addRow(column, text);
    }

    static JLabel smallLabel(String value) {
        JLabel label = new JLabel();
        label.putClientProperty("html.disable", Boolean.TRUE); // text from the site must never be read as HTML
        label.setText(value);
        label.setFont(FontManager.getRunescapeSmallFont());
        label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
        return label;
    }

    static void tag(JPanel column, String value, Color color) {
        JLabel label = smallLabel(value);
        label.setForeground(color);
        label.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(color), new EmptyBorder(2, 5, 2, 5)));
        JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        line.setOpaque(false);
        line.add(label);
        addRow(column, line);
    }

    static JPanel buttonRow(JPanel column) {
        JPanel row = new JPanel(new GridLayout(1, 0, 3, 0));
        row.setOpaque(false);
        addRow(column, row);
        return row;
    }

    static JButton button(JPanel row, String title, Runnable onClick) {
        JButton button = new JButton(title);
        button.setFont(FontManager.getRunescapeSmallFont());
        button.setMargin(new Insets(4, 1, 4, 1));
        button.setBackground(ColorScheme.MEDIUM_GRAY_COLOR);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> onClick.run());
        row.add(button);
        return button;
    }

    /** Marks the member's current choice. */
    static void highlight(JButton button, Color color) {
        button.setBackground(color);
        button.setForeground(ColorScheme.DARKER_GRAY_COLOR);
        button.setBorder(BorderFactory.createLineBorder(color, 2));
    }

    static void emptyState(JPanel column, String title, String detail) {
        PluginErrorPanel message = new PluginErrorPanel();
        message.setContent(title, "");
        addRow(column, message);
        text(column, detail);
    }

    static void disableButtons(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton) {
                child.setEnabled(false);
            } else if (child instanceof Container) {
                disableButtons((Container) child);
            }
        }
    }

    static void refresh(Component component) {
        component.revalidate();
        component.repaint();
    }

    /** Plain text that wraps to its parent's width and reports the height it then needs. */
    static class WrappingText extends JTextArea {
        WrappingText(String value) {
            super(value);
            setEditable(false);
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(false);
            // The default also pads the sides, which pushes text out of line with tags and buttons.
            setBorder(new EmptyBorder(TEXT_PADDING, 0, TEXT_PADDING, 0));
        }

        @Override
        public Dimension getPreferredSize() {
            setSize(Math.max(1, availableWidth()), Short.MAX_VALUE);
            return super.getPreferredSize();
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(0, getPreferredSize().height);
        }

        private int availableWidth() {
            Container parent = getParent();
            if (parent == null || parent.getWidth() <= 0) {
                return FALLBACK_TEXT_WIDTH;
            }
            Insets insets = parent.getInsets();
            return parent.getWidth() - insets.left - insets.right;
        }
    }
}
