package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.power.SuperForms;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.ItemEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/** Quality-of-life helpers: recipes, ring pickup, warnings, death points, help. */
public final class Comfort {
    private Comfort() {}

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> server.execute(() -> join(h.player, server)));
        ServerTickEvents.END_SERVER_TICK.register(Comfort::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (!(e instanceof ServerPlayerEntity p) || !Config.sonic().deathPoint) return;
            String where = p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
            String dim = p.getWorld().getRegistryKey().getValue().toString();
            p.sendMessage(Text.literal("You died at ").formatted(Formatting.GRAY)
                .append(Text.literal("[" + where + "]").styled(s -> s.withColor(Formatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, where))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal("Click to copy")))))
                .append(Text.literal(" in " + dim).formatted(Formatting.GRAY)), false);
        });
    }

    private static void join(ServerPlayerEntity p, MinecraftServer server) {
        // every ChaosSuper recipe shows in the recipe book from the start
        if (Config.sonic().unlockRecipes) {
            var mine = server.getRecipeManager().values().stream()
                .filter(r -> r.id().getNamespace().equals(ChaosSuper.MOD_ID)).toList();
            p.unlockRecipes(mine);
        }
        int lives = Showcase.lives(p);
        if (lives > 0) p.sendMessage(Text.literal("Extra lives: " + lives).formatted(Formatting.GOLD), true);
    }

    private static void tick(MinecraftServer server) {
        int t = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            try {
                if (t % 2 == 0 && Config.sonic().ringMagnet > 0 && !p.isSpectator()) magnet(p);
                if (t % 40 == 0 && Config.sonic().lowRingWarning) lowRings(p);
            } catch (Exception e) {
                ChaosSuper.LOGGER.warn("Comfort tick failed", e);
            }
        }
    }

    /** Loose rings (not ones still flying from a hit) drift to you from a few blocks away. */
    private static void magnet(ServerPlayerEntity p) {
        double r = Config.sonic().ringMagnet;
        for (ItemEntity ie : p.getServerWorld().getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(r),
            ie -> ie.getStack().isOf(ModItems.RING) && !ie.cannotPickup() && !RingLoss.isScattered(ie))) {
            Vec3d to = p.getPos().add(0, 0.6, 0).subtract(ie.getPos());
            if (to.lengthSquared() < 0.3) continue;
            ie.setVelocity(to.normalize().multiply(0.35));
            ie.velocityModified = true;
        }
    }

    /** While Super, a warning when your rings are about to run out. */
    private static void lowRings(ServerPlayerEntity p) {
        if (!SuperForms.isActive(p) || SuperForms.freeRings(p)) return;
        int rings = SuperForms.countRings(p);
        if (rings > 10) return;
        p.sendMessage(Text.literal(rings == 0 ? "Out of rings!" : "Rings low: " + rings).formatted(Formatting.RED, Formatting.BOLD), true);
        p.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.PLAYERS, 0.6f, 0.6f);
    }

    /** Called when a form ends: dropping out of Super in mid-air gives you a few seconds of slow falling. */
    public static void onRevert(ServerPlayerEntity p) {
        if (!Config.sonic().safeRevert || p.isOnGround() || p.isCreative() || p.isTouchingWater()) return;
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOW_FALLING, 120, 0, false, false, true));
    }

    /** /chaossuper help */
    public static void help(ServerPlayerEntity p, boolean op) {
        String[][] rows = {
            {"status", "your form, power, gems and rings"},
            {"emeralds", "which emeralds you have"},
            {"lives", "your extra lives"},
            {"zone", "where the nearest zone is"},
            {"personality", "pick or view your personality"},
            {"skin", "custom skins for your forms"},
            {"team", "team up for team Super"},
            {"timeline", "the timeline and eras"},
            {"config", "server settings"},
        };
        p.sendMessage(Text.literal("ChaosSuper commands").formatted(Formatting.GOLD, Formatting.BOLD), false);
        for (String[] r : rows)
            p.sendMessage(Text.literal("/chaossuper " + r[0]).styled(s -> s.withColor(Formatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/chaossuper " + r[0])))
                .append(Text.literal("  " + r[1]).formatted(Formatting.GRAY)), false);
        if (op) p.sendMessage(Text.literal("Ops: storm, rift, virus, unlock, charge, reload").formatted(Formatting.DARK_GRAY), false);
        p.sendMessage(Text.literal("Click a command to type it. The Sonic Guide item explains everything else.").formatted(Formatting.DARK_GRAY), false);
    }
}
