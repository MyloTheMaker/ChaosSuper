package dev.chaossuper.item;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;

/** What gems (and rings) a player is carrying. Used by the server to pick a form and by the client HUD. */
public final class GemInventory {
    public final EnumSet<EmeraldColor> chaos = EnumSet.noneOf(EmeraldColor.class);
    public final Map<GemSet, EnumSet<EmeraldColor>> perSet = new EnumMap<>(GemSet.class);
    public final EnumSet<GemSet> fractured = EnumSet.noneOf(GemSet.class);
    public final EnumSet<EmeraldColor> sol = EnumSet.noneOf(EmeraldColor.class);
    public final EnumSet<EmeraldColor> time = EnumSet.noneOf(EmeraldColor.class);
    public boolean master;
    public boolean ruby;
    public int rings;
    public int trueCount;
    /** The colours of True Chaos Emeralds carried. */
    public final EnumSet<EmeraldColor> trueColors = EnumSet.noneOf(EmeraldColor.class);
    /** The most power left in any (charged) Chaos Emerald of each colour, 0..1. */
    public final Map<EmeraldColor, Float> chaosCharge = new EnumMap<>(EmeraldColor.class);

    /** Combines several players' gems (Team Super). */
    public void addAll(GemInventory o) {
        chaos.addAll(o.chaos);
        o.perSet.forEach((k, v) -> perSet.computeIfAbsent(k, x -> EnumSet.noneOf(EmeraldColor.class)).addAll(v));
        fractured.addAll(o.fractured);
        sol.addAll(o.sol);
        time.addAll(o.time);
        master |= o.master;
        ruby |= o.ruby;
        rings += o.rings;
    }

    public static GemInventory of(PlayerEntity p) {
        GemInventory g = new GemInventory();
        PlayerInventory inv = p.getInventory();
        java.util.List<ItemStack> all = new java.util.ArrayList<>();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (st.isEmpty()) continue;
            all.add(st);
            // gems in an Emerald Pouch count too
            if (st.isOf(ModItems.EMERALD_POUCH)) all.addAll(dev.chaossuper.gear.EmeraldPouchItem.contents(st));
        }
        // standing on a placed Master Emerald lends you its power for a while
        if (p instanceof net.minecraft.server.network.ServerPlayerEntity sp && dev.chaossuper.power.MasterCharge.has(sp)) g.master = true;
        long ringTotal = 0;
        for (ItemStack st : all) {
            if (st.isOf(ModItems.RING)) ringTotal += st.getCount();
            else if (st.isOf(ModItems.RING_BAG)) ringTotal += dev.chaossuper.movie.RingBagItem.stored(st);
            else if (Charge.burnedOut(st)) continue; // a burned-out gem powers nothing
            else if (st.isOf(ModItems.MASTER_EMERALD)) g.master = true;
            else if (st.getItem() instanceof GemItem gem) {
                switch (gem.kind) {
                    case CHAOS -> {
                        g.chaos.add(gem.color);
                        g.chaosCharge.merge(gem.color, Charge.left(st), Math::max);
                        g.perSet.computeIfAbsent(gem.set, k -> EnumSet.noneOf(EmeraldColor.class)).add(gem.color);
                    }
                    case TRUE -> {
                        // a True Chaos Emerald is a Chaos Emerald (of the normal set)
                        g.chaos.add(gem.color);
                        g.perSet.computeIfAbsent(GemSet.CHAOS, k -> EnumSet.noneOf(EmeraldColor.class)).add(gem.color);
                        g.trueCount++;
                        g.trueColors.add(gem.color);
                    }
                    case FRACTURED -> g.fractured.add(gem.set);
                    case SOL -> g.sol.add(gem.color);
                    case TIME -> g.time.add(gem.color);
                    case RUBY -> g.ruby = true;
                    case FAKE -> {
                        // looks like one, counts for nothing
                    }
                }
            }
        }
        g.rings = (int) Math.min(Integer.MAX_VALUE, ringTotal);
        return g;
    }

    /** Distinct Chaos Emerald colours: across all sets, or (when sets mustn't mix) the most in any one set. */
    public int chaosCount(boolean allowMixedSets) {
        if (allowMixedSets) return chaos.size();
        int best = 0;
        for (EnumSet<EmeraldColor> s : perSet.values()) best = Math.max(best, s.size());
        return best;
    }

    public boolean allTimeStones() {
        return time.size() >= 7;
    }
}
