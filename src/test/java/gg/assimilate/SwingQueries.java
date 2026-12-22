package gg.assimilate;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;

/** Finds what a member would see or click. */
final class SwingQueries {
    private SwingQueries() {
    }

    static <T extends Component> List<T> all(Container parent, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            }
            if (child instanceof Container) {
                found.addAll(all((Container) child, type));
            }
        }
        return found;
    }

    static JButton button(Container parent, String title) {
        return all(parent, JButton.class).stream()
            .filter(button -> title.equals(button.getText()))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException(title));
    }

    static boolean hasButton(Container parent, String title) {
        return all(parent, JButton.class).stream().anyMatch(button -> title.equals(button.getText()));
    }

    static void click(Container parent, String title) {
        button(parent, title).doClick(0);
    }

    static boolean hasLabel(Container parent, String text) {
        return all(parent, JLabel.class).stream().anyMatch(label -> text.equals(label.getText()));
    }

    static String text(Container parent) {
        return all(parent, JTextArea.class).stream().map(JTextArea::getText).collect(Collectors.joining("\n"));
    }

    static JTabbedPane tabs(Container parent) {
        return all(parent, JTabbedPane.class).get(0);
    }
}
