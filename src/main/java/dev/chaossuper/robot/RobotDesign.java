package dev.chaossuper.robot;

import java.util.Arrays;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.MathHelper;

/**
 * A Comet robot's build: which pre-made part goes in each slot, the colour of every part group, and optionally a
 * Minecraft skin to wear instead of the robot body. Stored as NBT on Bot Cores and on the robot itself.
 */
public final class RobotDesign {
    public static final int HEAD = 0, ARMS = 1, LEGS = 2, BACK = 3, CORE = 4;
    public static final String[] SLOTS = {"head", "arms", "legs", "back", "core"};
    /** Part names per slot (lang keys: part.chaossuper.<slot>.<name>). */
    public static final String[][] PARTS = {
        {"dome", "crest", "horned", "hood"},
        {"claws", "heavy", "blaster"},
        {"standard", "thrusters", "springs"},
        {"none", "jetpack", "shield", "fins"},
        {"standard", "overcharged", "armored", "repair"},
    };

    /** Colour channels: every part group can be painted. */
    public static final int C_HEAD = 0, C_BODY = 1, C_ARMS = 2, C_LEGS = 3, C_BACK = 4, C_TRIM = 5, C_JOINTS = 6, C_GLOW = 7;
    public static final String[] CHANNELS = {"head", "body", "arms", "legs", "back", "trim", "joints", "glow"};

    public final int[] parts = new int[5];
    /**
     * Imported custom parts (ids like "head/my_part"), one per geometry slot: head, arms, legs, back, body. Empty =
     * the built-in part. A custom part replaces that slot's built-in pieces.
     */
    public static final String[] CUSTOM_SLOTS = {"head", "arms", "legs", "back", "body"};
    public final String[] custom = {"", "", "", "", ""};
    public final int[] colors = new int[8];
    public String skin = "";
    /** The robot's name (shown over its head), up to 32 characters. */
    public String name = "";
    public boolean useSkin;

    public RobotDesign() {
        // the factory finish: Eggman orange over gunmetal, cyan glow
        int[] def = {0xE8742A, 0x3A3F4A, 0xE8742A, 0x3A3F4A, 0x3A3F4A, 0xF2C230, 0xA8ACB4, 0x3FE6FF};
        System.arraycopy(def, 0, colors, 0, 8);
    }

    /** The Chrome Comet boss: chrome and black, red glow, crest, heavy fists, thrusters and a jetpack. */
    public static RobotDesign boss() {
        RobotDesign d = new RobotDesign();
        d.parts[HEAD] = 1;
        d.parts[ARMS] = 1;
        d.parts[LEGS] = 1;
        d.parts[BACK] = 1;
        d.parts[CORE] = 1;
        int[] c = {0xC9CED6, 0x23252B, 0xC9CED6, 0x23252B, 0x23252B, 0xE02020, 0x8D929B, 0xFF2A2A};
        System.arraycopy(c, 0, d.colors, 0, 8);
        return d;
    }

    public int part(int slot) {
        return parts[slot];
    }

    public String partName(int slot) {
        return PARTS[slot][part(slot)];
    }

    public boolean has(int slot, String name) {
        return partName(slot).equals(name);
    }

    public RobotDesign copy() {
        return fromNbt(toNbt());
    }

    public NbtCompound toNbt() {
        NbtCompound n = new NbtCompound();
        n.putIntArray("Parts", parts.clone());
        n.putIntArray("Colors", colors.clone());
        n.putString("Skin", skin);
        n.putBoolean("UseSkin", useSkin);
        n.putString("Name", name);
        net.minecraft.nbt.NbtList cl = new net.minecraft.nbt.NbtList();
        for (String s : custom) cl.add(net.minecraft.nbt.NbtString.of(s));
        n.put("Custom", cl);
        return n;
    }

    /** Reads (and cleans up) a design: unknown parts fall back to the first, colours are kept to 24 bits. */
    public static RobotDesign fromNbt(NbtCompound n) {
        RobotDesign d = new RobotDesign();
        if (n == null) return d;
        int[] p = n.getIntArray("Parts");
        for (int i = 0; i < Math.min(p.length, d.parts.length); i++) d.parts[i] = MathHelper.clamp(p[i], 0, PARTS[i].length - 1);
        int[] c = n.getIntArray("Colors");
        if (c.length == d.colors.length) for (int i = 0; i < c.length; i++) d.colors[i] = c[i] & 0xFFFFFF;
        String s = n.getString("Skin");
        d.skin = s.replaceAll("[^A-Za-z0-9_]", "");
        if (d.skin.length() > 16) d.skin = d.skin.substring(0, 16);
        d.useSkin = n.getBoolean("UseSkin") && !d.skin.isEmpty();
        String nm = n.getString("Name").replaceAll("[\\p{Cntrl}\u00a7]", "").trim();
        d.name = nm.length() > 32 ? nm.substring(0, 32) : nm;
        net.minecraft.nbt.NbtList cl = n.getList("Custom", net.minecraft.nbt.NbtElement.STRING_TYPE);
        for (int i = 0; i < Math.min(cl.size(), d.custom.length); i++) {
            String id = cl.getString(i);
            d.custom[i] = id.matches("[a-z]+/[a-z0-9_]{1,32}") ? id : "";
        }
        return d;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof RobotDesign d && Arrays.equals(parts, d.parts) && Arrays.equals(colors, d.colors) && skin.equals(d.skin)
            && useSkin == d.useSkin && Arrays.equals(custom, d.custom) && name.equals(d.name);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(parts) * 31 + Arrays.hashCode(colors);
    }
}
