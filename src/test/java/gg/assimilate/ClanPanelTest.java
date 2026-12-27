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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Container;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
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
    public void siteTextIsNeverReadAsHtml() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            state.getAsJsonObject("me").addProperty("rsn", "<html><b>Spec Iron</b>");
            panel.showLinked(state);
            JLabel status = all(panel, JLabel.class).stream()
                .filter(label -> label.getText().startsWith("<html>"))
                .findFirst()
                .orElseThrow();
            assertNull(status.getClientProperty(BasicHTML.propertyKey));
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
            });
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
            });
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
    public void rankProfileSaysWhatTheWebsiteDoesNotHave() throws Exception {
        FakeGame game = new FakeGame();
        game.loadThresholds();
        game.varbits.put(VarbitID.CA_POINTS, 1_100);
        game.completeTask(VarPlayerID.CA_TASK_COMPLETED_15, 19);
        RankProof proof = new RankProof(CombatProgress.read(game.client), Set.of(GearProof.RADIANT));
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            state.add("rankProof", parse("{'combat':{'tier':'hard','awakened':{'whisperer':true}}}"));
            panel.showLinked(state);
            assertFalse(hasButton(panel, "Update Website"));
            panel.showRankProof(proof);
            assertTrue(text(panel).contains("Combat Achievements: Elite\nAwakened Bosses: 1/4\n"
                + "Blorva: Not Seen\nRadiant: Found"));
            assertTrue(text(panel).contains("The website doesn't have your latest data yet."));
            assertEquals("Me (!)", tabs(panel).getTitleAt(3));
            assertTrue("Only a click sends it", actions.calls.isEmpty());
            click(panel, "Update Website");
            assertEquals(List.of("/api/plugin/rank-proof"), actions.calls);
            assertEquals(proof.toJson(), actions.bodies.get(0));

            state.add("rankProof", proof.toJson());
            panel.showLinked(state);
            assertFalse(hasButton(panel, "Update Website"));
            assertTrue(text(panel).contains("The website has all of this."));
            assertEquals("Me", tabs(panel).getTitleAt(3));

            state.add("rankProof", new JsonObject());
            panel.showLinked(state);
            assertTrue(text(panel).contains("The website doesn't have this data yet."));
        });
    }

    @Test
    public void collectionLogSaysWhatTheWebsiteDoesNotHave() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            panel.showLinked(state);
            panel.showUnlockedSlots(812);
            assertFalse("The site doesn't say what it has", text(panel).contains("The website"));
            for (String noCount : List.of("null", "{}", "{'slots':null}")) {
                state.add("collectionLog", parse("{'log':" + noCount + "}").get("log"));
                panel.showLinked(state);
                assertFalse(noCount, text(panel).contains("The website"));
                assertEquals("Me", tabs(panel).getTitleAt(3));
            }

            state.add("collectionLog", parse("{'slots':0}"));
            panel.showLinked(state);
            assertTrue(text(panel).contains("The website doesn't have your collection log yet."));
            assertEquals("Me (!)", tabs(panel).getTitleAt(3));
            state.add("collectionLog", parse("{'slots':800}"));
            panel.showLinked(state);
            assertTrue(text(panel).contains("The website is missing 12 slots."));
            panel.showUnlockedSlots(801);
            assertTrue(text(panel).contains("The website is missing 1 slot."));
            panel.showUnlockedSlots(800);
            assertTrue(text(panel).contains("The website has all of your slots."));
            assertEquals("Me", tabs(panel).getTitleAt(3));
            panel.showUnlockedSlots(0);
            assertFalse("Not loaded yet", text(panel).contains("The website"));
            assertTrue(actions.calls.isEmpty());
        });
    }

    @Test
    public void unseenGearIsNotMissingFromTheWebsite() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            state.add("rankProof", parse("{'radiant':true,'blorva':true}"));
            panel.showLinked(state);
            panel.showRankProof(new RankProof(null, Set.of()));
            assertFalse(hasButton(panel, "Update Website"));
        });
    }

    @Test
    public void rankProfileStillShowsOnASiteThatDoesNotKeepIt() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            panel.showLinked(state(false));
            panel.showRankProof(new RankProof(null, Set.of(GearProof.BLORVA)));
            assertTrue(text(panel).contains("Blorva: Found"));
            assertTrue(text(panel).contains("Radiant in your costume room? Take a piece out"));
            panel.showRankProof(new RankProof(null, Set.of(GearProof.RADIANT)));
            assertFalse(text(panel).contains("costume room"));
            assertFalse(hasButton(panel, "Update Website"));
            assertFalse(text(panel).contains("The website"));
            assertEquals("Me", tabs(panel).getTitleAt(3));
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
    public void dropsTabShowsEligibilityAndWhatStillCounts() throws Exception {
        onSwing(() -> {
            boolean[] on = {false};
            ClanPanel panel = new ClanPanel(actions, new AssimilateConfig() {
                @Override
                public boolean eventDrops() {
                    return on[0];
                }
            });
            long now = Instant.now().getEpochSecond();
            JsonObject state = state(false);
            String events = "[{'title':'Summer Bingo','starts':1,'ends':" + (now + 7_200)
                + ",'proof':true,'eligible':true,'team':'Red','drops':["
                + "{'source':'Zulrah','items':['Tanzanite fang','Magic fang'],'points':5,'done':false},"
                + "{'source':'Nex','items':['Nihil horn'],'points':1,'starts':" + (now + 3_600) + "},"
                + "{'source':'Cow','items':['Cowhide'],'points':1,'done':true}]},"
                + "{'title':'Closed Bingo','starts':1,'ends':" + (now + 7_200)
                + ",'eligible':false,'reason':'Not on the player list.','drops':[]},"
                + "{'title':'Finished Bingo','starts':1,'ends':" + (now - 1) + ",'eligible':true}]";
            state.add("dropEvents", new JsonParser().parse(events.replace('\'', '"')));
            panel.showLinked(state);
            Container drops = (Container) tabs(panel).getComponentAt(tabs(panel).indexOfTab("Drops"));
            String text = text(drops);
            for (String expected : List.of("Summer Bingo", "Team: Red", "2h 0m left",
                "Zulrah · Tanzanite fang, Magic fang · 5 points", "Done · 1 of 3", "Cow · Cowhide",
                "Nex · Nihil horn · starts ", "Not on the player list.")) {
                assertTrue(expected, text.contains(expected));
            }
            assertTrue(text.indexOf("Tanzanite fang") < text.indexOf("Cowhide"));
            assertFalse(text.contains("Finished Bingo"));
            assertTrue(hasLabel(drops, "Eligible"));
            assertTrue(hasLabel(drops, "Not Eligible"));

            JTextArea notice = all(drops, JTextArea.class).stream()
                .filter(area -> area.getText().equals("Submit Event Drops is off"))
                .findFirst()
                .orElseThrow();
            Container noticePanel = notice.getParent().getParent();
            assertTrue(noticePanel.isVisible());
            on[0] = true;
            panel.configChanged();
            assertFalse(noticePanel.isVisible());
        });
    }

    @Test
    public void longDropListsFoldAndStayOpenThroughARefresh() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            JsonObject state = state(false);
            JsonObject event = parse("{'id':'bingo','title':'Summer Bingo','eligible':true,'drops':["
                + "{'source':'Cow','items':['Cowhide'],'points':1},"
                + "{'source':'Barrows','points':5,'items':" + items("Barrows item", 25) + "},"
                + "{'source':'Barrows','points':1,'items':" + items("Other item", 5) + "}]}");
            event.addProperty("ends", Instant.now().getEpochSecond() + 7_200);
            state.add("dropEvents", new JsonParser().parse("[]"));
            state.getAsJsonArray("dropEvents").add(event);
            panel.showLinked(state);
            assertTrue(text(panel).contains("Cow · Cowhide"));
            assertEquals(2, all(panel, Foldout.class).size());
            assertFalse(isShown(panel, "Barrows item 25"));

            Foldout first = all(panel, Foldout.class).get(0);
            assertEquals("Barrows · 25 drops · 5 points", first.getAccessibleContext().getAccessibleName());
            first.doClick(0);
            assertTrue(isShown(panel, "Barrows item 25"));
            panel.showLinked(state);
            assertTrue("Still open after a refresh", isShown(panel, "Barrows item 25"));
            assertFalse("The other Barrows row stays folded", isShown(panel, "Other item 5"));

            all(panel, Foldout.class).get(0).doClick(0);
            panel.showLinked(state);
            assertFalse(isShown(panel, "Barrows item 25"));
        });
    }

    @Test
    public void dropsTabRefreshesOnceAndHandlesNoEvents() throws Exception {
        onSwing(() -> {
            ClanPanel panel = panel();
            panel.showLinked(state(false));
            assertTrue(text(panel).contains("Events that track drops"));
            JButton refresh = all(panel, JButton.class).stream()
                .filter(button -> "Refresh Event Drops".equals(button.getToolTipText()))
                .findFirst()
                .orElseThrow();
            refresh.doClick(0);
            panel.showLinked(state(false));
            assertFalse(refresh.isEnabled());
            assertEquals(List.of("refreshDrops"), actions.calls);
            panel.showDropsStatus("Updated.");
            assertTrue(refresh.isEnabled());
            assertTrue(hasLabel(panel, "Updated."));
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
        return new ClanPanel(actions, defaults());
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

    private static String items(String name, int count) {
        return IntStream.rangeClosed(1, count)
            .mapToObj(number -> "'" + name + " " + number + "'")
            .collect(Collectors.joining(",", "[", "]"));
    }

    private static boolean isShown(ClanPanel panel, String lastItem) {
        return all(panel, JTextArea.class).stream()
            .anyMatch(area -> area.getText().endsWith(lastItem) && area.getParent().isVisible());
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

    private static void onSwing(Runnable test) throws Exception {
        SwingUtilities.invokeAndWait(test);
    }
}
