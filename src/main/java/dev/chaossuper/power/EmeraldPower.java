package dev.chaossuper.power;

import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.Charge;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemInventory;
import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.GemSet;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.Fertilizable;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/**
 * Emerald power: draining the gems that keep you transformed, recharging them when you rest, and the Hyper abilities
 * each Chaos Emerald colour gives.
 */
public final class EmeraldPower {
    private EmeraldPower() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(EmeraldPower::tick);
        // Red in Hyper: your hits burn
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!world.isClient && player instanceof ServerPlayerEntity p && entity instanceof LivingEntity && has(p, EmeraldColor.RED)) {
                entity.setOnFireFor(3);
            }
            return ActionResult.PASS;
        });
    }

    // ------------------------------------------------------------------ gems in your inventory (and pouches)

    /**
     * Runs an action on every chargeable gem you carry, pouches included (a pouch is rewritten if anything inside
     * changed). The action returns true when it changed the stack.
     */
    private static void eachGem(ServerPlayerEntity p, Predicate<ItemStack> action) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (st.isEmpty()) continue;
            if (st.isOf(ModItems.EMERALD_POUCH) && p.currentScreenHandler instanceof dev.chaossuper.gear.PouchScreenHandler h && h.isFor(st)) {
                // it's open: work on the live slots (they're saved back into the pouch)
                boolean changed = false;
                for (int k = 0; k < h.pouchInv.size(); k++) {
                    ItemStack g = h.pouchInv.getStack(k);
                    if (Charge.chargeable(g)) changed |= action.test(g);
                }
                if (changed) h.pouchInv.markDirty();
            } else if (st.isOf(ModItems.EMERALD_POUCH)) {
                List<ItemStack> in = new ArrayList<>(dev.chaossuper.gear.EmeraldPouchItem.contents(st));
                boolean changed = false;
                for (ItemStack g : in) if (Charge.chargeable(g)) changed |= action.test(g);
                if (changed) st.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(in));
            } else if (Charge.chargeable(st)) {
                action.test(st);
            }
        }
    }

    /** Which gems a form spends: the kind and, for Chaos Emeralds, the set (null = any set). */
    private record Use(GemItem.Kind kind, GemSet set) {}

    private static List<Use> uses(SuperForms.State s) {
        List<Use> out = new ArrayList<>();
        for (int f : new int[]{s.form, s.form2}) {
            switch (f) {
                case SuperForms.SUPER, SuperForms.HYPER -> out.add(new Use(GemItem.Kind.CHAOS, null));
                case SuperForms.DARK -> out.add(new Use(GemItem.Kind.CHAOS, GemSet.DARK));
                case SuperForms.FLEETWAY -> {
                    out.add(new Use(GemItem.Kind.CHAOS, GemSet.CHAOS));
                    out.add(new Use(GemItem.Kind.CHAOS, GemSet.DARK));
                }
                case SuperForms.MIRROR -> out.add(new Use(GemItem.Kind.CHAOS, GemSet.INVERTED));
                case SuperForms.CYBER, SuperForms.SHARD, SuperForms.PARADOX, SuperForms.VOID, SuperForms.DARKSPINE, SuperForms.WISP, SuperForms.CRYSTAL -> out.add(new Use(GemItem.Kind.CHAOS, SuperForms.setOf(f)));
                case SuperForms.BURNING -> out.add(new Use(GemItem.Kind.SOL, null));
                case SuperForms.OMEGA -> out.add(new Use(GemItem.Kind.FRACTURED, null));
                case SuperForms.TRUE_SUPER -> {
                    out.add(new Use(GemItem.Kind.CHAOS, null));
                    out.add(new Use(GemItem.Kind.SOL, null));
                    out.add(new Use(GemItem.Kind.FRACTURED, null));
                }
                default -> {
                    // Master (the Master Emerald never runs dry) and Neo (no emeralds) spend nothing
                }
            }
        }
        return out;
    }

    private static boolean matches(GemItem g, List<Use> uses) {
        for (Use u : uses) if (g.kind == u.kind() && (u.set() == null || g.set == u.set())) return true;
        return false;
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % 20 != 0) return;
        Config.Forms f = Config.forms();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            SuperForms.State s = SuperForms.get(p);
            boolean active = s != null && s.active();
            if (f.emeraldCharge) {
                if (active && !s.forced && !p.isCreative() && !MasterCharge.has(p)) drain(p, s, f);
                else if (!active) recharge(p, f);
            }
            if (active && f.hyperColorAbilities && s.has(SuperForms.HYPER)) abilities(p);
        }
    }

    /** One second of transformation: each gem the form uses (one per kind and colour; spares wait their turn) spends a little. */
    private static void drain(ServerPlayerEntity p, SuperForms.State s, Config.Forms f) {
        List<Use> uses = uses(s);
        if (uses.isEmpty()) return;
        int per = Math.max(1, (int) Math.round(Charge.MAX / Math.max(0.05, f.emeraldPowerMinutes * 60)));
        if (s.has(SuperForms.TRUE_SUPER)) per *= 2;
        int amount = per;
        Set<String> done = new HashSet<>();
        List<ItemStack> burned = new ArrayList<>();
        eachGem(p, g -> {
            GemItem gem = (GemItem) g.getItem();
            if (!matches(gem, uses) || Charge.isBurned(g)) return false;
            String key = gem.kind + ":" + gem.set + ":" + gem.color;
            if (!done.add(key)) return false;
            if (Charge.spend(g, amount)) burned.add(g.copy());
            return true;
        });
        for (ItemStack b : burned) {
            p.sendMessage(Text.translatable("message.chaossuper.burned_out", b.getName()).formatted(Formatting.RED), false);
            p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1f, 0.7f);
            p.getServerWorld().spawnParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 15, 0.3, 0.5, 0.3, 0.02);
        }
    }

    /** One second of rest: gems in your inventory slowly recover (faster next to a placed Master Emerald). */
    private static void recharge(ServerPlayerEntity p, Config.Forms f) {
        boolean master = nearMaster(p.getServerWorld(), p.getBlockPos(), 4);
        double minutes = master ? f.pedestalRechargeMinutes / Math.max(1, f.masterRechargeMultiplier) : f.emeraldRechargeMinutes;
        int amount = Math.max(1, (int) Math.round(Charge.MAX / Math.max(0.05, minutes * 60)));
        boolean[] any = {false};
        eachGem(p, g -> {
            if (Charge.spent(g) == 0) return false;
            boolean wasOut = Charge.isBurned(g);
            Charge.spend(g, -amount);
            if (wasOut && !Charge.isBurned(g)) any[0] = true;
            return true;
        });
        if (master && p.age % 40 == 0) {
            p.getServerWorld().spawnParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 4, 0.4, 0.6, 0.4, 0);
        }
        if (any[0]) p.sendMessage(Text.translatable("message.chaossuper.recharged").formatted(Formatting.GREEN), true);
    }

    /** A pedestal's gem recovers (called once a second by the pedestal). */
    public static void rechargePedestal(ServerWorld w, BlockPos pos, ItemStack gem) {
        Config.Forms f = Config.forms();
        if (!f.emeraldCharge || !Charge.chargeable(gem) || Charge.spent(gem) == 0 && !Charge.isBurned(gem)) return;
        boolean master = nearMaster(w, pos, 8);
        double minutes = f.pedestalRechargeMinutes / (master ? Math.max(1, f.masterRechargeMultiplier) : 1);
        Charge.spend(gem, -Math.max(1, (int) Math.round(Charge.MAX / Math.max(0.05, minutes * 60))));
        w.spawnParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, master ? 3 : 1, 0.15, 0.2, 0.15, 0.01);
    }

    private static boolean nearMaster(ServerWorld w, BlockPos at, int r) {
        for (BlockPos b : BlockPos.iterate(at.add(-r, -2, -r), at.add(r, 2, r))) {
            if (w.getBlockState(b).isOf(ModBlocks.MASTER_EMERALD)) return true;
        }
        return false;
    }

    /** Sets the power of every gem a player carries (for /chaossuper charge). */
    public static void setAll(ServerPlayerEntity p, int percent) {
        int spent = Math.round(Charge.MAX * (100 - percent) / 100f);
        eachGem(p, g -> {
            Charge.spend(g, spent - Charge.spent(g));
            if (percent > 0) g.remove(Charge.BURNED);
            return true;
        });
    }

    // ------------------------------------------------------------------ Hyper abilities, one per colour

    /** The colours of charged Chaos Emeralds you carry (any set). */
    private static EnumSet<EmeraldColor> colours(ServerPlayerEntity p) {
        return GemInventory.of(p).chaos;
    }

    private static boolean has(ServerPlayerEntity p, EmeraldColor c) {
        SuperForms.State s = SuperForms.get(p);
        return s != null && s.active() && s.has(SuperForms.HYPER) && Config.forms().hyperColorAbilities && colours(p).contains(c);
    }

    private static void effect(ServerPlayerEntity p, RegistryEntry<StatusEffect> e, int amp) {
        p.addStatusEffect(new StatusEffectInstance(e, 60, amp, true, false, true));
    }

    private static void abilities(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        for (EmeraldColor c : colours(p)) {
            switch (c) {
                case GREEN -> {
                    // life: you heal, and plants around you grow
                    effect(p, StatusEffects.REGENERATION, 0);
                    BlockPos b = p.getBlockPos().add(p.getRandom().nextInt(9) - 4, p.getRandom().nextInt(3) - 1, p.getRandom().nextInt(9) - 4);
                    if (!w.getBlockState(b).isOf(net.minecraft.block.Blocks.GRASS_BLOCK) && w.getBlockState(b).getBlock() instanceof Fertilizable fz && fz.isFertilizable(w, b, w.getBlockState(b))
                        && fz.canGrow(w, w.random, b, w.getBlockState(b))) {
                        fz.grow(w, w.random, b, w.getBlockState(b));
                        w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, b.getX() + 0.5, b.getY() + 0.8, b.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
                    }
                }
                case RED -> effect(p, StatusEffects.STRENGTH, 0); // and your hits set things on fire
                case BLUE -> {
                    effect(p, StatusEffects.WATER_BREATHING, 0);
                    effect(p, StatusEffects.DOLPHINS_GRACE, 0);
                    effect(p, StatusEffects.CONDUIT_POWER, 0);
                }
                case YELLOW -> {
                    effect(p, StatusEffects.SPEED, 1);
                    effect(p, StatusEffects.HASTE, 1);
                }
                case CYAN -> effect(p, StatusEffects.JUMP_BOOST, 2);
                case PURPLE -> {
                    // chaos sense: see in the dark, and hostile things nearby glow
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 260, 0, true, false, true));
                    for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(20), e -> e instanceof Monster)) {
                        e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 40, 0, true, false));
                    }
                }
                case WHITE -> {
                    effect(p, StatusEffects.RESISTANCE, 1);
                    effect(p, StatusEffects.FIRE_RESISTANCE, 0);
                }
            }
        }
    }
}
