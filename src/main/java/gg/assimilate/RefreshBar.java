package gg.assimilate;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Insets;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.FontManager;

/** A tab's title with a refresh button and a short status. Kept between redraws, so a pending refresh stays visible. */
final class RefreshBar {
    /** A blank status keeps its line, so the bar does not change height. */
    private static final String NO_STATUS = " ";

    final JPanel view = new JPanel(new BorderLayout(6, 0));
    private final JLabel status = Ui.smallLabel(NO_STATUS);
    private final JButton button = new JButton("\u21bb");

    RefreshBar(String title, String tooltip, Runnable onRefresh) {
        button.setToolTipText(tooltip);
        button.getAccessibleContext().setAccessibleName(tooltip);
        button.setFont(new Font(Font.DIALOG, Font.BOLD, 16)); // the RuneScape fonts have no arrow
        button.setMargin(new Insets(1, 7, 1, 7));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> {
            button.setEnabled(false);
            status.setText("Refreshing…");
            onRefresh.run();
        });

        JLabel heading = new JLabel(title);
        heading.setFont(FontManager.getRunescapeBoldFont());
        view.setOpaque(false);
        view.add(heading, BorderLayout.WEST);
        view.add(status, BorderLayout.CENTER);
        view.add(button, BorderLayout.EAST);
    }

    void finish(String message) {
        button.setEnabled(true);
        status.setText(message.isEmpty() ? NO_STATUS : message);
    }
}
