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
        return enabled() && chargeable(s) && spent(s) >= MAX;
    }

    /** Adds to (positive) or recharges (negative) a gem's spent power. Returns true if this burned it out. */
    public static boolean spend(ItemStack s, int amount) {
        if (!chargeable(s) || amount == 0) return false;
        int before = spent(s);
        int after = MathHelper.clamp(before + amount, 0, MAX);
        if (after == 0) s.remove(SPENT);
        else s.set(SPENT, after);
        return before < MAX && after >= MAX;
    }

    /** Item bar colour: green when full, through yellow, to red; grey when burned out. */
    public static int barColor(ItemStack s) {
        if (spent(s) >= MAX) return 0x606060;
        return MathHelper.hsvToRgb(Math.max(0f, left(s)) / 3f, 0.9f, 1f);
    }
}
