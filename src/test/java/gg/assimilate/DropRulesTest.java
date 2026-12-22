package gg.assimilate;

import static org.junit.Assert.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.assimilate.DropRules.Match;
import org.junit.Test;

public class DropRulesTest {
    private static final int COWHIDE = 1739;
    private final ClanLink link = new ClanLink("https://assimilate.gg", "Spec Iron", "token");

    @Test
    public void onlyListedDropsMatch() {
        DropRules rules = parse("[{'source':'Cow','itemIds':[1739],'proof':true},{'source':'Nex','itemIds':[26382]}]");
        assertEquals(Match.NEEDS_SCREENSHOT, rules.match(link, "cow", COWHIDE, 100));
        assertEquals(Match.COUNTS, rules.match(link, "Nex", 26382, 100));
        assertEquals(Match.NONE, rules.match(link, "Nex", COWHIDE, 100));
        assertEquals(Match.NONE, rules.match(link, "Cow", 1, 100));
    }

    @Test
    public void screenshotIsNeededIfAnyRuleAsks() {
        DropRules rules = parse("[{'source':'Cow','itemIds':[1739],'proof':true},{'source':'COW','itemIds':[1739]}]");
        assertEquals(Match.NEEDS_SCREENSHOT, rules.match(link, "Cow", COWHIDE, 100));
    }

    @Test
    public void rulesNeverApplyToAnotherLinkOrAfterTheyExpire() {
        DropRules rules = parse("[{'source':'Cow','itemIds':[1739]}]");
        ClanLink relinked = new ClanLink(link.site, link.character, "token");
        assertEquals(Match.NONE, rules.match(relinked, "Cow", COWHIDE, 100));
        assertEquals(Match.COUNTS, rules.match(link, "Cow", COWHIDE, 700));
        assertEquals(Match.NONE, rules.match(link, "Cow", COWHIDE, 701));
    }

    @Test
    public void missingRulesMatchNothing() {
        assertEquals(Match.NONE, DropRules.parse(new JsonObject(), link, 100).match(link, "Cow", COWHIDE, 100));
        assertEquals(Match.NONE, DropRules.NONE.match(ClanLink.NONE, "Cow", COWHIDE, 0));
    }

    private DropRules parse(String rules) {
        JsonObject state = new JsonObject();
        state.add("dropRules", new JsonParser().parse(rules.replace('\'', '"')));
        return DropRules.parse(state, link, 100);
    }
}
