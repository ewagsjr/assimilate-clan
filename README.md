# Assimilate Clan

Clan events, LFG groups and opt-in activity sharing for members of the Assimilate clan in Old School RuneScape.

**This plugin is only useful to Assimilate members.** It needs a one-time code from an account on [assimilate.gg](https://assimilate.gg). Until you link a character, it does not contact any server.

![The Events, LFG, Drops and Me tabs, shown with sample data](docs/panel.png)

## Features

- **Events:** see upcoming clan events and RSVP.
- **LFG:** see open groups, and join or leave them.
- **Host alerts (optional):** get a notification when an event you control is due to start.
- **Activity sharing (optional):** post drops, pets, collection log slots, levels, diaries, combat achievements and kill counts to the clan feed.
- **Drops on event cards (optional):** with drop reports on, drops you get during a running event you RSVP'd to also show on that event's card, with each person's share if it's a split.
- **Event submissions (optional):** in events that track drops, such as a bingo, submit the drops that count automatically, with a screenshot if the event asks for one.
- **Drops tab:** see which drop events your character is eligible for, which drops count, and which ones you've finished. It updates about once a minute while the panel is open, or when you click refresh.
- **Collection log import (optional):** save your unlocked slots to your clan account.
- **Rank profile:** the **Me** tab shows your combat achievement tier, awakened boss kills, and whether the plugin has seen your radiant oathplate or sanguine Torva. It also tells you when the clan site doesn't have this, or is missing collection log slots. Nothing is sent unless you click **Update Website** or turn on **Submit Rank Proof**.

Events and groups are created on the website, not in the plugin.

## Linking a character

1. Sign in with Discord on assimilate.gg. Open **Settings → RuneLite**, then click **Get Link Code**.
2. Log in to the matching character in game.
3. In the Assimilate panel, open **Me → Use Link Code**, enter the code and click **Link RuneLite**.

Each character has its own link, and the plugin uses the right one when you log in. The character must be in the clan and on your clan account.

## Submitting event drops

1. Link your character. The **Drops** tab shows whether it's eligible and which drops count.
2. Turn on **Submit Event Drops** in the plugin settings.
3. Play as normal. When you get a drop that counts for an event you're in, the plugin submits it and tells you in game chat, such as "Event drop: Tanzanite fang (Summer Bingo)".

If the event needs a screenshot, the plugin takes one for you. **Anyone can see it on the clan site**, including your chat and private messages. Some events have staff check drops before they count, and the chat message says so.

## What gets sent, and when

Everything goes over HTTPS to assimilate.gg, a third-party server that is not controlled or verified by RuneLite developers. As with any website, each request includes your IP address.

- **When you submit a link code:** the code and your character name.
- **While a character is linked:** that character's link token, to load your clan name, events and groups. This happens at login, about once a minute while the panel is open or host alerts or event drops are on, and at the login screen if the Jagex Launcher has selected a linked character.
- **When you click RSVP, join, leave or a host control:** that choice.
- **When a report you turned on is triggered:** the activity type, item or activity name, item ID, quantity, GP value, source (such as the boss) and time.
- **When you get a drop that counts for an event, with Submit Event Drops on:** the item ID, quantity, source and time, plus a screenshot of the game if the event needs one. Other drops are never captured or sent this way.
- **When you confirm a collection log import:** the item IDs and names of your unlocked slots.
- **When you click Update Website, or while Submit Rank Proof is on (once each time RuneLite starts and again when it changes):** your combat achievement tier (such as "elite"), whether you have killed each of the four awakened Desert Treasure II bosses, "radiant" if you own a piece of radiant oathplate or the finished purifying sigil, and "blorva" if you own a piece of sanguine Torva or the ancient blood ornament kit. The plugin looks for those eight items in your inventory and equipment, and in your bank when you open it. It never sends which of them you have, what else you own or what it's worth.
- **When you click Unlink:** a request to remove that character's link.

**Reports are public.** They appear on the clan site under your character name, and unlinking does not remove earlier posts. Every report is a separate setting and is off by default. Drops are only reported at or above your **Minimum Drop Value** (1M GP by default).

**Event screenshots are public.** Anyone can view them on the event's page, even without signing in. They are taken about a second after the drop, so the loot has time to appear, with a label above giving your character name, the item, its source and the time. They show your game window at that moment, including your chatbox, private messages, inventory, any open side panel or window, and nearby players and what they say overhead. Nothing on screen is hidden.

**Collection log imports** are saved to your clan account and are not posted to the feed. You can view or remove them on the website under **Settings → RuneLite → Collection Log Showcase**.

Apart from what an event screenshot shows and the rank proof above, the plugin does not send your chat messages, bank, inventory, equipment or location, or information about other players. It never sends your login details.

### Stopping

- **Me → Turn Off All Sharing** turns off every report, event drops, rank proof and host alerts.
- **Me → Unlink** removes the current character's link. You can also remove linked computers from **Settings → RuneLite** on the website.

### Stored on your computer

Link tokens are kept in this plugin's RuneLite data folder and are not synced. For your rank profile, the plugin remembers for each character that it has seen radiant oathplate or sanguine Torva, even if you aren't sharing it. That is saved with your RuneLite profile, so it syncs if you have RuneLite's profile sync on. Reports waiting to be sent are held in memory only, and are cleared when you log out, switch characters or change this plugin's settings. Event drops waiting to be sent are also held in memory only. They keep trying for up to an hour while RuneLite is open, even after you log out.

## Collection log import

Log in to your linked character on a standard world, open your own Collection Log, then click **Me → Preview Collection Log**. The plugin opens the log's Search once to read your unlocked slots, then shows you the list. Nothing is sent unless you choose **Save Collection Log**. Saving again replaces that character's earlier import.

<p><img src="docs/collection-log-import.png" alt="The import preview, shown with sample data" width="412"></p>

## Good to know

- Reports are self-reported by the client. They are not verified game records.
- Boss and monster drops work on their own. Other loot, such as pickpocketing, needs RuneLite's Loot Tracker plugin to be on.
- Reports read from game messages support English only.

Licensed under the BSD 2-Clause License.
