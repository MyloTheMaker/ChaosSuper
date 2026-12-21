package dev.chaossuper.personality;

import net.minecraft.util.Formatting;

/**
 * Personalities: each gives a small, always-on taste of a Super gimmick. Picked with the Personality Quiz book.
 * Copycat has none of its own: it scans others and borrows theirs for a while, and can't use Chaos Control.
 */
public enum Personality {
    NONE("none", Formatting.GRAY),
    SPEEDY("speedy", Formatting.BLUE),
    CLEVER("clever", Formatting.GOLD),
    TOUGH("tough", Formatting.RED),
    EDGY("edgy", Formatting.DARK_RED),
    KIND("kind", Formatting.LIGHT_PURPLE),
    FIERY("fiery", Formatting.DARK_PURPLE),
    PSYCHIC("psychic", Formatting.AQUA),
    SLY("sly", Formatting.DARK_GRAY),
    EASYGOING("easygoing", Formatting.DARK_GREEN),
    MECHANICAL("mechanical", Formatting.DARK_BLUE),
    COPYCAT("copycat", Formatting.YELLOW),
    // added in 1.9.8 (after Copycat, so the Figura numbers of the others stay the same)
    ACROBATIC("acrobatic", Formatting.GREEN),
    NOBLE("noble", Formatting.WHITE),
    RECKLESS("reckless", Formatting.RED),
    CHEERFUL("cheerful", Formatting.LIGHT_PURPLE),
    // added in 1.9.60: becomes whoever it scans (see Mimic)
    MIMIC("mimic", Formatting.DARK_PURPLE),
    // added in 1.9.75
    TREASURE("treasure", Formatting.GOLD),
    WINDY("windy", Formatting.GREEN),
    GUARDIAN("guardian", Formatting.DARK_RED);

    public final String id;
    public final Formatting color;

    Personality(String id, Formatting color) {
        this.id = id;
        this.color = color;
    }

    public String key() {
        return "personality.chaossuper." + id;
    }

    public static Personality byId(String id) {
        for (Personality p : values()) if (p.id.equalsIgnoreCase(id)) return p;
        return NONE;
    }

    /** Every real personality (not NONE). */
    public static Personality[] choosable() {
        Personality[] all = values();
        Personality[] out = new Personality[all.length - 1];
        System.arraycopy(all, 1, out, 0, out.length);
        return out;
    }
}
