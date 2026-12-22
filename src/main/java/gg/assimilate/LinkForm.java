package gg.assimilate;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;

/** One-time code entry. Opening it sends nothing; only Link RuneLite submits the code. */
final class LinkForm {
    /** The site leaves I, O, 0 and 1 out of its codes. */
    private static final Pattern CODE = Pattern.compile("[A-HJ-NP-Za-hj-np-z2-9]{6}");

    private final ClanActions actions;
    private final Consumer<String> status;
    private final JTextField input = new JTextField(6);
    private final JButton submit;
    private final JButton cancel;
    private boolean closed;

    LinkForm(JPanel column, ClanActions actions, Consumer<String> status, Runnable onCancel) {
        this.actions = actions;
        this.status = status;
        JPanel card = Ui.card(column);
        Ui.heading(card, "Link your account");
        Ui.text(card, "Enter the six-character code from Settings → RuneLite on the clan site. "
            + "Linking sends the code and your current RuneScape name to the configured site.");
        Ui.text(card, AssimilateConfig.THIRD_PARTY_WARNING);
        input.getAccessibleContext().setAccessibleName("One-time link code");
        Ui.addRow(card, input);
        JPanel buttons = Ui.buttonRow(card);
        submit = Ui.button(buttons, "Link RuneLite", this::submit);
        cancel = Ui.button(buttons, "Cancel", onCancel);
    }

    /** The normalized code, or empty if it cannot be valid. */
    static String parseCode(String text) {
        String code = text.trim();
        return CODE.matcher(code).matches() ? code.toUpperCase(Locale.ROOT) : "";
    }

    void focus() {
        input.requestFocusInWindow();
    }

    /** Clears the code and ignores any result still on its way. */
    void close() {
        closed = true;
        input.setText("");
    }

    private void submit() {
        if (closed || !input.isEnabled()) {
            return;
        }
        String code = parseCode(input.getText());
        if (code.isEmpty()) {
            status.accept("Enter a valid six-character link code.");
            return;
        }
        input.setText("");
        setEnabled(false);
        status.accept("Linking RuneLite…");
        actions.link(code, this::showResult);
    }

    private void showResult(String error) {
        if (closed) {
            return;
        }
        setEnabled(true);
        status.accept(error.isEmpty() ? ClanPanel.NOT_LINKED : error);
    }

    private void setEnabled(boolean enabled) {
        input.setEnabled(enabled);
        submit.setEnabled(enabled);
        cancel.setEnabled(enabled);
    }
}
