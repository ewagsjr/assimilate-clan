package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class ChatParserTest {
    @Test
    public void collectionLogSlot() {
        assertParsed("clog", "Torva platelegs",
            "<col=ff0000>New item added to your collection log: Torva platelegs</col>");
    }

    @Test
    public void everyPetMessage() {
        assertParsed("pet", "Pet Drop", "You have a funny feeling like you're being followed.");
        assertParsed("pet", "Pet Drop", "You feel something weird sneaking into your backpack.");
        assertParsed("pet", "Pet Drop", "You have a funny feeling like you would have been followed...");
    }

    @Test
    public void level() {
        assertParsed("level", "Magic Level Up", "Congratulations, you've just advanced a Magic level.");
    }

    @Test
    public void diary() {
        assertParsed("diary", "elite Falador Diary",
            "Congratulations! You have completed all of the elite Falador tasks.");
        assertParsed("diary", "Elite Falador Diary",
            "Congratulations! You have completed all of the Elite tasks in the Falador area.");
    }

    @Test
    public void combatTask() {
        assertParsed("ca", "Perfect Nex.", "Congratulations, you've completed an elite combat task: Perfect Nex.");
        assertParsed("ca", "Perfect Nex",
            "Congratulations, you've completed an elite combat task: @cawiki@Perfect Nex</col>");
    }

    @Test
    public void killCount() {
        assertParsed("kc", "Nex · 1,000", "Your Nex kill count is: 1,000.");
        assertParsed("kc", "Corrupted Gauntlet · 1,000",
            "Your Corrupted Gauntlet success count is: <col=ff0000>1,000</col>");
    }

    @Test
    public void everythingElseIsIgnored() {
        assertFalse(ChatParser.parse("Friend: I got a pet!").isPresent());
        assertFalse(ChatParser.parse("Your poison damage is: 5.").isPresent());
    }

    private static void assertParsed(String type, String item, String message) {
        FeedEvent event = ChatParser.parse(message).orElseThrow(() -> new AssertionError(message));
        assertEquals(type, event.type);
        assertEquals(item, event.item);
    }
}
