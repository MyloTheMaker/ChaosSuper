package dev.chaossuper.item;

/** The emerald sets: the Chaos Emeralds and the Dark Chaos Emeralds, seven colours each. */
public enum GemSet {
    /** The Chaos Emeralds (ids "green_chaos_emerald"...). */
    CHAOS("chaos", true),
    /** The Dark Chaos Emeralds (ids "dark_green_chaos_emerald"...). */
    DARK("dark", false),
    /** The Inverted Emeralds (ids "inverted_green_chaos_emerald"...): Chaos Emeralds in negative. Mirror Super. */
    INVERTED("inverted", false),
    /** Cyber Emeralds: digital copies, all scanlines and circuit green. Cyber Super. */
    CYBER("cyber", false),
    /** Chaos Shards: cracked, broken-off pieces of the emeralds. Shard Super. */
    SHARD("shard", false),
    /** Paradox Prisms: rainbow-split crystals from a broken timeline. Paradox Super. */
    PARADOX("paradox", false),
    /** Void Emeralds: emeralds swallowed by the dark between worlds. Void Super. */
    VOID("void", false),
    /** World Rings (Secret Rings): seven rings of emotion, gold-rimmed. Darkspine Super. */
    WORLD("world", false),
    /** Wisp Cores (Colors): bottled alien energy. Wisp Super. */
    WISP("wisp", false),
    /** Chaos Crystals (Boom): rough-cut crystal clusters. Crystal Super. */
    CRYSTAL("crystal", false);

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
