package dev.chaossuper.item;

/** The emerald sets: each is the same seven Chaos Emeralds in a different cut. */
public enum GemSet {
    MANIA("mania", true),
    CLASSIC("classic", false),
    MEGA("mega", false),
    ADVANCE("advance", false),
    ADVENTURE("adventure", false),
    GRAND("grand", false);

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
