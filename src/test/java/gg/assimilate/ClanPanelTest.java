package gg.assimilate;

import static gg.assimilate.SwingQueries.all;
import static gg.assimilate.SwingQueries.button;
import static gg.assimilate.SwingQueries.click;
import static gg.assimilate.SwingQueries.hasButton;
import static gg.assimilate.SwingQueries.hasLabel;
import static gg.assimilate.SwingQueries.tabs;
import static gg.assimilate.SwingQueries.text;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Container;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.Test;

public class ClanPanelTest {
    private final RecordingActions actions = new RecordingActions();

    @Test
    public void openingTheLinkFormSendsNothing() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            assertTrue(all(panel, JTextField.class).isEmpty());
            click(panel, "Use Link Code");
            assertEquals(1, all(panel, JTextField.class).size());
            assertTrue(text(panel).contains(AssimilateConfig.THIRD_PARTY_WARNING));
            assertTrue(actions.calls.isEmpty());
        });
    }

    @Test
    public void onlyAValidCodeIsSubmittedAndOnlyOnce() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            click(panel, "Use Link Code");
            JTextField code = codeField(panel);
            for (String invalid : List.of("A123", "AIO234")) {
                code.setText(invalid);
                click(panel, "Link RuneLite");
                assertTrue(invalid, actions.calls.isEmpty());
            }
            code.setText(" abc234 ");
            assertTrue(actions.calls.isEmpty());
            click(panel, "Link RuneLite");
            assertEquals(List.of("link ABC234"), actions.calls);
            assertEquals("", code.getText());
            click(panel, "Link RuneLite");
            assertEquals(1, actions.calls.size());
        });
    }

    @Test
    public void resultOfACanceledLinkDoesNotTouchTheNextForm() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            click(panel, "Use Link Code");
            JTextField first = codeField(panel);
            first.setText("ABC234");
            click(panel, "Link RuneLite");
            panel.cancelLinking();
            click(panel, "Use Link Code");
            JTextField second = codeField(panel);
            second.setText("DEF567");
            click(panel, "Link RuneLite");

            actions.linkResults.get(0).accept("Stale failure");
            assertFalse(second.isEnabled());
            assertEquals("", first.getText());
            actions.linkResults.get(1).accept("Current failure");
            assertTrue(second.isEnabled());
            assertTrue(hasLabel(panel, "Current failure"));
        });
    }

    @Test
    public void devToolsNeedBothTheLocalLauncherAndDeveloperMode() throws Exception {
        assertFalse(DevTools.enabled(true)); // the tests never use the launcher
        assertFalse(DevTools.enabled(false, false));
        assertFalse(DevTools.enabled(true, false));
        assertFalse(DevTools.enabled(false, true));
        assertTrue(DevTools.enabled(true, true));
        onSwing(() -> assertEquals(-1, tabs(panel()).indexOfTab("Dev Tools")));
    }

    @Test
    public void samplesNeverReplaceOrChangeLiveCards() throws Exception {
        onSwing(() -> {
            ClanPanel panel = new ClanPanel(actions, defaults(), true);
            JsonObject live = state(false);
            JsonObject before = live.deepCopy();
            panel.showLinked(live);
            JButton liveSplit = button(panel, "Split");
            Container devTools = (Container) tabs(panel).getComponentAt(tabs(panel).indexOfTab("Dev Tools"));
            click(devTools, "Add Sample Event");
            click(devTools, "Add Sample Event");
            click(devTools, "Add Sample LFG");
            assertEquals(2, sampleCount(panel));
            assertTrue(text(panel).contains("Nex"));

            for (String title : List.of("Join", "Join as Learner", "End Event")) {
                assertFalse(title, button(panel, title).isEnabled());
                click(panel, title);
            }
            JButton sampleSplit = all(panel, JButton.class).stream()
                .filter(button -> "Split".equals(button.getText()) && button != liveSplit)
                .findFirst()
                .orElseThrow();
            assertFalse(sampleSplit.isEnabled());
            sampleSplit.doClick(0);
            assertTrue(actions.calls.isEmpty());
            liveSplit.doClick(0);
            assertEquals("nex", Json.string(actions.bodies.get(0), "id"));
            assertEquals(before, live);

            firstEvent(live).addProperty("title", "Live update");
            panel.showLinked(live);
            assertTrue(text(panel).contains("Live update"));
            assertEquals(2, sampleCount(panel));
            click(devTools, "Clear Samples");
            assertEquals(0, sampleCount(panel));
            assertTrue(text(panel).contains("Live update"));
        });
    }

    @Test
    public void loginScreenShowsAPlaceholderOrAReadOnlyAccount() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            panel.showWaitingForLogin();
            assertTrue(text(panel).contains("Your clan panel will load"));
            assertTrue(all(panel, JButton.class).isEmpty());

            JsonObject state = state(false);
            state.getAsJsonObject("me").addProperty("rsn", "Spec Iron");
            panel.showLoginPreview(state);
            assertTrue(hasLabel(panel, "Spec Iron · Log in to interact"));
            assertFalse(all(panel, JButton.class).isEmpty());
            for (JButton button : all(panel, JButton.class)) {
                assertFalse(button.getText(), button.isEnabled());
            }

            panel.showWaitingForLogin();
            assertTrue(all(panel, JButton.class).isEmpty());
            assertFalse(hasLabel(panel, "Spec Iron · Log in to interact"));
            assertTrue(actions.calls.isEmpty());
        });
    }

    @Test
    public void loadingNeverLooksUnlinked() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            panel.showLoading();
            assertTrue(all(panel, JButton.class).isEmpty());
            assertFalse(text(panel).contains("Link RuneLite"));
        });
    }

    @Test
    public void openingThePanelChecksTheAccount() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            assertFalse(panel.isOpen());
            panel.onActivate();
            assertTrue(panel.isOpen());
            assertEquals(List.of("panelOpened"), actions.calls);
            panel.onDeactivate();
            assertFalse(panel.isOpen());
        });
    }

    @Test
    public void replySendsTheEventStatusAndPick() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            panel.showLinked(state(false));
            click(panel, "Split");
            assertEquals(List.of("/api/plugin/rsvp"), actions.calls);
            assertEquals("{\"id\":\"nex\",\"status\":\"going\",\"pick\":\"split\"}", actions.bodies.get(0).toString());
        });
    }

    @Test
    public void lockedPickDisablesEveryReply() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            panel.showLinked(state(true));
            for (String title : List.of("Split", "FFA", "Maybe", "Can't")) {
                assertFalse(title, button(panel, title).isEnabled());
                click(panel, title);
            }
            assertTrue(actions.calls.isEmpty());
        });
    }

    @Test
    public void groupButtonsSendTheGroupAndKind() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            JsonObject group = parse("{'id':'7','title':'ToA','size':3,'status':'open','learnerCap':1,'seats':[]}");
            state.getAsJsonObject("lfg").getAsJsonArray("groups").add(group);
            panel.showLinked(state);
            click(panel, "Join as Learner");
            group.getAsJsonArray("seats").add(parse("{'name':'Spec Iron','me':true}"));
            panel.showLinked(state);
            assertFalse(hasButton(panel, "Join"));
            click(panel, "Leave");
            assertEquals(List.of("/api/plugin/lfg/join", "/api/plugin/lfg/leave"), actions.calls);
            assertEquals("{\"id\":\"7\",\"kind\":\"learner\"}", actions.bodies.get(0).toString());
            assertEquals("{\"id\":\"7\",\"kind\":\"\"}", actions.bodies.get(1).toString());
        });
    }

    @Test
    public void hostAlertsAppearOnlyWhenTurnedOn() throws Exception {
        onSwing(() -> {
            boolean[] on = {false};
            ClanPanel panel = new ClanPanel(actions, new AssimilateConfig() {
                @Override
                public boolean hostAlerts() {
                    return on[0];
                }
            }, false);
            JsonObject state = state(false);
            state.add("hostAlerts", new JsonParser().parse("[{\"id\":\"nex\",\"title\":\"Nex\",\"start\":50}]"));
            panel.showLinked(state);
            assertFalse(hasButton(panel, "Start Event"));
            on[0] = true;
            panel.configChanged();
            click(panel, "Start Event");
            click(panel, "Snooze 2 Min");
            assertEquals(List.of("/api/plugin/events/nex/start", "/api/plugin/events/nex/snooze"), actions.calls);
            assertEquals("{\"occurrence\":50}", actions.bodies.get(0).toString());
        });
    }

    @Test
    public void eventsAndGroupsCannotBeCreatedHere() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            state.addProperty("canCreateEvents", true);
            panel.showLinked(state);
            assertFalse(hasButton(panel, "Create Event"));
            assertFalse(hasButton(panel, "Post a Group"));
        });
    }

    @Test
    public void accountTabFollowsTheSharingSettings() throws Exception {
        onSwing(() -> {
            boolean[] on = {false};
            ClanPanel panel = new ClanPanel(actions, new AssimilateConfig() {
                @Override
                public boolean drops() {
                    return on[0];
                }

                @Override
                public int minimumValue() {
                    return on[0] ? 1_234_567 : 1_000_000;
                }
            }, false);
            panel.showLinked(state(false));
            assertTrue(hasLabel(panel, "Drops: Off"));
            assertTrue(hasLabel(panel, "Minimum Drop Value: 1M"));
            assertFalse(button(panel, "Turn Off All Sharing").isEnabled());
            assertTrue("Sharing is only changed in settings", all(panel, JCheckBox.class).isEmpty());

            on[0] = true;
            panel.configChanged();
            assertTrue(hasLabel(panel, "Drops: On"));
            assertTrue(hasLabel(panel, "Minimum Drop Value: 1.234567M"));
            click(panel, "Turn Off All Sharing");
            click(panel, "Open Plugin Settings");
            assertEquals(List.of("turnOffSharing", "openSettings"), actions.calls);
        });
    }

    @Test
    public void collectionLogPreviewNeedsALinkedCharacter() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            assertFalse(hasButton(panel, "Preview Collection Log"));
            panel.showLinked(state(false));
            assertTrue(text(panel).contains("Open your in-game Collection Log"));
            assertTrue(text(panel).contains("Nothing is uploaded until you choose Save Collection Log"));
            click(panel, "Preview Collection Log");
            assertEquals(List.of("previewCollectionLog"), actions.calls);
        });
    }

    @Test
    public void standingsShowOnlyWhileTheCompetitionRuns() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            long now = Instant.now().getEpochSecond();
            JsonObject competition = parse("{'kind':'boss','title':'BOTW: Nex','ownPlace':8,"
                + "'leaders':[{'name':'First','place':1,'gained':90}]}");
            competition.addProperty("end", now + 86_400);
            state.add("weeklyCompetitions", new JsonParser().parse("[]"));
            state.getAsJsonArray("weeklyCompetitions").add(competition);
            panel.showLinked(state);
            for (String expected : List.of("Boss of the Week", "Wise Old Man", "1. First · 90 KC", "Your place: #8")) {
                assertTrue(expected, text(panel).contains(expected));
            }
            competition.addProperty("end", now - 1);
            panel.showLinked(state);
            assertFalse(text(panel).contains("Wise Old Man"));
        });
    }

    @Test
    public void groupRefreshCannotRepeatWhilePending() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            panel.showLinked(state(false));
            JButton refresh = all(panel, JButton.class).stream()
                .filter(button -> "Refresh LFG".equals(button.getToolTipText()))
                .findFirst()
                .orElseThrow();
            assertEquals("Refresh LFG", refresh.getAccessibleContext().getAccessibleName());
            refresh.doClick(0);
            panel.showLinked(state(false));
            assertFalse(refresh.isEnabled());
            refresh.doClick(0);
            assertEquals(List.of("refreshGroups"), actions.calls);
            panel.showGroupsStatus("Groups refreshed.");
            assertTrue(refresh.isEnabled());
            assertTrue(hasLabel(panel, "Groups refreshed."));
        });
    }

    @Test
    public void dialogTextLeavesRoomForItsWrappedLines() throws Exception {
        onSwing(() -> {
            String message = Dialogs.turnOffMessage(Arrays.asList(SharingOption.values()));
            JTextArea text = Dialogs.wrapped(message, 34);
            int lineHeight = text.getFontMetrics(text.getFont()).getHeight();
            assertTrue(text.getPreferredSize().height >= lineHeight * 6); // five lines, one of which wraps
        });
    }

    private ClanPanel panel() {
        return new ClanPanel(actions, defaults(), false);
    }

    private static AssimilateConfig defaults() {
        return new AssimilateConfig() {
        };
    }

    private static JsonObject state(boolean locked) {
        long now = Instant.now().getEpochSecond();
        JsonObject state = parse("{'me':{},'lfg':{'groups':[]},'events':[{'id':'nex','title':'Nex','minutes':90,"
            + "'fields':{'loot':'vote'},'mine':'going','minePick':'split'}]}");
        firstEvent(state).addProperty("start", locked ? now - 600 : now + 600);
        firstEvent(state).addProperty("startedAt", locked ? now - 300 : 0);
        return state;
    }

    private static JsonObject firstEvent(JsonObject state) {
        return state.getAsJsonArray("events").get(0).getAsJsonObject();
    }

    private static JsonObject parse(String json) {
        return new JsonParser().parse(json.replace('\'', '"')).getAsJsonObject();
    }

    private static JTextField codeField(ClanPanel panel) {
        return all(panel, JTextField.class).get(0);
    }

    private static long sampleCount(ClanPanel panel) {
        return text(panel).lines().filter(DevTools.SAMPLE_LABEL::equals).count();
    }

    private static void onSwing(Runnable test) throws Exception {
        SwingUtilities.invokeAndWait(test);
    }
}
