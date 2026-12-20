package dev.chaossuper.robot;

import java.util.Arrays;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.MathHelper;

/**
 * A Comet robot's build: which pre-made part goes in each slot, the colour of every part group, and optionally a
 * Minecraft skin to wear instead of the robot body. Stored as NBT on Bot Cores and on the robot itself.
 */
public final class RobotDesign {
    /** Part slots. ARMS and LEGS are the right arm and leg; each side is built (and wears down) on its own. */
    public static final int HEAD = 0, ARMS = 1, LEGS = 2, BACK = 3, CORE = 4, LEFT_ARM = 5, LEFT_LEG = 6;
    public static final int SLOT_COUNT = 7;
    /** Slot names (lang keys: slot.chaossuper.<slot>). */
    public static final String[] SLOTS = {"head", "arms", "legs", "back", "core", "left_arm", "left_leg"};
    /** Which kind of part goes in each slot (an index into PARTS): both arms take arm parts, both legs leg parts. */
    public static final int[] KIND = {HEAD, ARMS, LEGS, BACK, CORE, ARMS, LEGS};
    /** Part names per kind (lang keys: part.chaossuper.<kind>.<name>). */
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

    public final int[] parts = new int[SLOT_COUNT];
    /**
     * Imported custom parts (ids like "head/my_part"), one per geometry slot: head, arms, legs, back, body. Empty =
     * the built-in part. A custom part replaces that slot's built-in pieces.
     */
    public static final String[] CUSTOM_SLOTS = {"head", "arms", "legs", "back", "body"};
    /**
     * The design's custom-part slots: head, right arm, right leg, back, body, left arm, left leg. CUSTOM_KIND maps each
     * to its kind in CUSTOM_SLOTS (arm parts fit either arm, leg parts either leg).
     */
    public static final int[] CUSTOM_KIND = {0, 1, 2, 3, 4, 1, 2};
    public final String[] custom = {"", "", "", "", "", "", ""};
    public final int[] colors = new int[8];
    public String skin = "";
    /** The robot's name (shown over its head), up to 32 characters. */
    public String name = "";
    /** The power source: "battery" (default) or an engine (see BotPower.ENGINES). */
    public String engine = "battery";
    public boolean useSkin;
    /**
     * Damage to each part (head, arms, legs, back, core): 0 = like new, 100 = broken. A broken part stops working
     * until it's replaced at a Robot Workshop. Not part of the design's identity (see {@link #equals}).
     */
    public final int[] wear = new int[SLOT_COUNT];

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
        d.parts[LEFT_ARM] = 1;
        d.parts[LEFT_LEG] = 1;
        int[] c = {0xC9CED6, 0x23252B, 0xC9CED6, 0x23252B, 0x23252B, 0xE02020, 0x8D929B, 0xFF2A2A};
        System.arraycopy(c, 0, d.colors, 0, 8);
        return d;
    }

    public int part(int slot) {
        return parts[slot];
    }

    public String partName(int slot) {
        return options(slot)[part(slot)];
    }

    /** The parts that fit a slot. */
    public static String[] options(int slot) {
        return PARTS[KIND[slot]];
    }

    /** The lang key of the part in a slot (part.chaossuper.arms.heavy for either arm). */
    public String partKey(int slot) {
        return "part.chaossuper." + SLOTS[KIND[slot]] + "." + partName(slot);
    }

    /** Both slots of a pair (arms or legs), or just the one slot. */
    public static int[] sides(int kind) {
        return kind == ARMS ? new int[]{ARMS, LEFT_ARM} : kind == LEGS ? new int[]{LEGS, LEFT_LEG} : new int[]{kind};
    }

    /** How many sides (0-2) carry this part, broken or not. */
    public int count(int kind, String name) {
        int n = 0;
        for (int s : sides(kind)) if (partName(s).equals(name)) n++;
        return n;
    }

    /** How many sides (0-2) carry this part and still work. */
    public int working(int kind, String name) {
        int n = 0;
        for (int s : sides(kind)) if (partName(s).equals(name) && !broken(s)) n++;
        return n;
    }

    /** How many of a pair (or the single slot) are broken. */
    public int brokenCount(int kind) {
        int n = 0;
        for (int s : sides(kind)) if (broken(s)) n++;
        return n;
    }

    public boolean has(int slot, String name) {
        return partName(slot).equals(name);
    }

    public boolean broken(int slot) {
        return wear[slot] >= 100;
    }

    public boolean anyBroken() {
        for (int w : wear) if (w >= 100) return true;
        return false;
    }

    public int totalWear() {
        int t = 0;
        for (int w : wear) t += w;
        return t;
    }

    /** Iron ingots to replace the damaged parts: one per 50 points of damage. */
    public int repairIron() {
        return (totalWear() + 49) / 50;
    }

    /** Redstone to replace the damaged parts: one per broken part. */
    public int repairRedstone() {
        int n = 0;
        for (int w : wear) if (w >= 100) n++;
        return n;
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
        n.putIntArray("Wear", wear.clone());
        n.putString("Engine", engine);
        return n;
    }

    /** Reads (and cleans up) a design: unknown parts fall back to the first, colours are kept to 24 bits. */
    public static RobotDesign fromNbt(NbtCompound n) {
        RobotDesign d = new RobotDesign();
        if (n == null) return d;
        int[] p = n.getIntArray("Parts");
        for (int i = 0; i < Math.min(p.length, d.parts.length); i++) d.parts[i] = MathHelper.clamp(p[i], 0, options(i).length - 1);
        if (p.length == 5) {
            // a design from before arms and legs were separate: the left side matches the right
            d.parts[LEFT_ARM] = d.parts[ARMS];
            d.parts[LEFT_LEG] = d.parts[LEGS];
        }
        int[] c = n.getIntArray("Colors");
        if (c.length == d.colors.length) for (int i = 0; i < c.length; i++) d.colors[i] = c[i] & 0xFFFFFF;
        String s = n.getString("Skin");
        d.skin = s.replaceAll("[^A-Za-z0-9_]", "");
        if (d.skin.length() > 16) d.skin = d.skin.substring(0, 16);
        d.useSkin = n.getBoolean("UseSkin") && !d.skin.isEmpty();
        String nm = n.getString("Name").replaceAll("[\\p{Cntrl}\u00a7]", "").trim();
        d.name = nm.length() > 32 ? nm.substring(0, 32) : nm;
        String en = n.getString("Engine");
        d.engine = BotPower.engine(en) == null ? "battery" : en;
        net.minecraft.nbt.NbtList cl = n.getList("Custom", net.minecraft.nbt.NbtElement.STRING_TYPE);
        for (int i = 0; i < Math.min(cl.size(), d.custom.length); i++) {
            String id = cl.getString(i);
            d.custom[i] = id.matches("[a-z]+/[a-z0-9_]{1,32}") ? id : "";
        }
        if (cl.size() == 5) {
            d.custom[5] = d.custom[1];
            d.custom[6] = d.custom[2];
        }
        int[] w = n.getIntArray("Wear");
        for (int i = 0; i < Math.min(w.length, d.wear.length); i++) d.wear[i] = MathHelper.clamp(w[i], 0, 100);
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
