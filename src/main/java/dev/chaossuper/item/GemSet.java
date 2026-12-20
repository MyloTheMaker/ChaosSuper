package dev.chaossuper.item;

/** The emerald sets: the Chaos Emeralds and the Dark Chaos Emeralds, seven colours each. */
public enum GemSet {
    /** The Chaos Emeralds (ids "green_chaos_emerald"...). */
    CHAOS("chaos", true),
    /** The Dark Chaos Emeralds (ids "dark_green_chaos_emerald"...). */
    DARK("dark", false),
    /** The Inverted Emeralds (ids "inverted_green_chaos_emerald"...): Chaos Emeralds in negative. Mirror Super. */
    INVERTED("inverted", false);

    public final String id;
    /** The original set keeps the item ids it shipped with ("green_chaos_emerald"). */
    public final boolean legacyIds;

    GemSet(String id, boolean legacyIds) {
        this.id = id;
        this.legacyIds = legacyIds;
    }

    public String emeraldId(EmeraldColor c) {
        return legacyIds ? c.name + "_chaos_emerald" : id + "_" + c.name + "_chaos_emerald";
    }

    public String fracturedId() {
        return id + "_fractured_emerald";
    }
}
