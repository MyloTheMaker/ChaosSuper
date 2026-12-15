package dev.chaossuper.item;

import com.mojang.serialization.Codec;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import net.minecraft.component.ComponentType;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.math.MathHelper;

/**
 * Emerald power. Chaos Emeralds, Sol Emeralds and Fractured Emeralds spend their power while they keep you transformed;
 * a gem with none left is burned out and can't power anything until it's recharged (slowly in your inventory, faster
 * on an Emerald Pedestal, fastest near a placed Master Emerald). Stored as how much is spent: no component = full.
 */
public final class Charge {
    private Charge() {}

    public static final int MAX = 1000;

    public static final ComponentType<Integer> SPENT = Registry.register(Registries.DATA_COMPONENT_TYPE, ChaosSuper.id("spent"),
        ComponentType.<Integer>builder().codec(Codec.intRange(0, MAX)).packetCodec(PacketCodecs.VAR_INT).build());

    /** Set when a gem burns out; it stays out until it has recovered a quarter of its power. */
    public static final ComponentType<Boolean> BURNED = Registry.register(Registries.DATA_COMPONENT_TYPE, ChaosSuper.id("burned_out"),
        ComponentType.<Boolean>builder().codec(Codec.BOOL).packetCodec(PacketCodecs.BOOL).build());

    /** How much a burned-out gem must recover before it works again. */
    public static final int RELIGHT = MAX * 3 / 4;

    public static void init() {}

    public static boolean enabled() {
        return Config.forms().emeraldCharge;
    }

    /** Gems that hold a charge: Chaos (every set), Sol and Fractured Emeralds. */
    public static boolean chargeable(ItemStack s) {
        return s.getItem() instanceof GemItem g && (g.kind == GemItem.Kind.CHAOS || g.kind == GemItem.Kind.SOL || g.kind == GemItem.Kind.FRACTURED);
    }

    public static int spent(ItemStack s) {
        return s.getOrDefault(SPENT, 0);
    }

    /** 0..1 power left. */
    public static float left(ItemStack s) {
        return 1f - spent(s) / (float) MAX;
    }

    public static boolean burnedOut(ItemStack s) {
        return enabled() && chargeable(s) && isBurned(s);
    }

    /** Burned out (whether or not the feature is on). */
    public static boolean isBurned(ItemStack s) {
        return s.getOrDefault(BURNED, false);
    }

    /**
     * Adds to (positive) or recharges (negative) a gem's spent power. Returns true if this burned it out (or, when
     * recharging, brought it back).
     */
    public static boolean spend(ItemStack s, int amount) {
        if (!chargeable(s) || amount == 0) return false;
        int before = spent(s);
        int after = MathHelper.clamp(before + amount, 0, MAX);
        if (after == 0) s.remove(SPENT);
        else s.set(SPENT, after);
        if (after >= MAX && !isBurned(s)) {
            s.set(BURNED, true);
            return true;
        }
        if (isBurned(s) && after <= RELIGHT) {
            s.remove(BURNED);
            return true;
        }
        return false;
    }

    /** Item bar colour: green when full, through yellow, to red; grey when burned out. */
    public static int barColor(ItemStack s) {
        if (isBurned(s)) return 0x707070;
        return MathHelper.hsvToRgb(Math.max(0f, left(s)) / 3f, 0.9f, 1f);
    }
}
