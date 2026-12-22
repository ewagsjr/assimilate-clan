package gg.assimilate;

/** One character's link to one clan site. Compared by identity: linking again makes a different link. */
final class ClanLink {
    static final ClanLink NONE = new ClanLink("", "", "");

    final String site;
    final String character;
    private final String token;

    ClanLink(String site, String character, String token) {
        this.site = site;
        this.character = character;
        this.token = token;
    }

    boolean isLinked() {
        return !token.isEmpty() && !character.isEmpty();
    }

    boolean isFor(String site, String character) {
        return this.site.equals(site) && this.character.equalsIgnoreCase(character);
    }

    String token() {
        return token;
    }

    ClanLink withoutToken() {
        return new ClanLink(site, character, "");
    }
}
