package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.power.SuperForms;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Classic Sonic touches that nothing else in Minecraft has:
 * extra lives from rings, homing-attack combos with ranks, and Chaos Storms that rain rings.
 */
public final class Showcase {
    private Showcase() {}

    public static final AttachmentType<Integer> LIVES = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("lives"));
    /** The ring count that earns the next life. */
    public static final AttachmentType<Integer> LIFE_MARK = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("life_mark"));

    private record Combo(int count, long last) {}
    private static final Map<UUID, Combo> COMBOS = new HashMap<>();
    private static final Map<UUID, Long> STORMS = new HashMap<>(); // player -> storm end tick
    private record Rift(BlockPos at, long end, int spawned, int theme) {}
    private static final Map<UUID, Rift> RIFTS = new HashMap<>();
    /** Worlds a rift can crack open onto: name, colour, who comes through. */
    private record Shard(String name, org.joml.Vector3f color, EntityType<?>[] mobs) {}
    private static final Shard[] SHARDS = {
        new Shard("a drowned sea world", new org.joml.Vector3f(0.2f, 0.6f, 0.9f), new EntityType<?>[]{EntityType.DROWNED, EntityType.STRAY, EntityType.GUARDIAN}),
        new Shard("a robot city", new org.joml.Vector3f(0.9f, 0.2f, 0.3f), new EntityType<?>[]{EntityType.VEX, EntityType.BREEZE, EntityType.SILVERFISH}),
        new Shard("an overgrown maze", new org.joml.Vector3f(0.3f, 0.9f, 0.3f), new EntityType<?>[]{EntityType.BOGGED, EntityType.CAVE_SPIDER, EntityType.SPIDER}),
        new Shard("a burning wasteland", new org.joml.Vector3f(1f, 0.5f, 0.1f), new EntityType<?>[]{EntityType.BLAZE, EntityType.PIGLIN_BRUTE, EntityType.WITHER_SKELETON}),
        new Shard("a place where nothing is", new org.joml.Vector3f(0.5f, 0.2f, 0.8f), new EntityType<?>[]{EntityType.ENDERMAN, EntityType.ENDERMITE, EntityType.PHANTOM}),
    };
    /** Players who jumped into a rift: where to pull them back to, and when. */
    private record Away(net.minecraft.util.math.Vec3d back, long until) {}
    private static final Map<UUID, Away> AWAY = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Showcase::tick);
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity p) || !Config.sonic().extraLives || p.isCreative() || p.isSpectator()) return true;
            int lives = lives(p);
            if (lives <= 0) return true;
            p.setAttached(LIVES, lives - 1);
            p.setHealth(p.getMaxHealth() * 0.5f);
            p.extinguish();
            p.fallDistance = 0;
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100, 4));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
            p.setAttached(LIFE_MARK, (SuperForms.countRings(p) / 100 + 1) * 100);
            title(p, Text.literal("Extra life!").formatted(Formatting.AQUA), Text.literal((lives - 1) + " left").formatted(Formatting.WHITE));
            p.getServerWorld().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 60, 0.5, 0.8, 0.5, 0.4);
            p.getWorld().playSound(null, p.getBlockPos(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 0.7f, 1.5f);
            return false;
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            if (!alive) newP.setAttached(LIFE_MARK, 100);
        });
    }

    public static int lives(ServerPlayerEntity p) {
        Integer v = p.getAttached(LIVES);
        return v == null ? 0 : v;
    }

    private static void title(ServerPlayerEntity p, Text big, Text small) {
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(5, 35, 10));
        p.networkHandler.sendPacket(new TitleS2CPacket(big));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(small));
    }

    // ------------------------------------------------------------------ homing combos

    public static void comboHit(ServerPlayerEntity p) {
        if (!Config.sonic().homingCombos) return;
        long now = p.getServer().getTicks();
        Combo c = COMBOS.get(p.getUuid());
        int n = c == null ? 1 : c.count() + 1;
        COMBOS.put(p.getUuid(), new Combo(n, now));
        if (n >= 2) {
            p.sendMessage(Text.literal("Homing x" + n).formatted(Formatting.AQUA, Formatting.BOLD), true);
            p.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 0.6f, Math.min(2f, 0.9f + n * 0.1f));
        }
    }

    private static String rank(int n) {
        return n >= 12 ? "CHAOS!" : n >= 9 ? "Outstanding!" : n >= 6 ? "Awesome!" : n >= 4 ? "Great!" : "Nice!";
    }

    private static void endCombo(ServerPlayerEntity p, int n) {
        if (n < 2) return;
        int rings = Math.min(100, n * n);
        ItemStack st = new ItemStack(ModItems.RING, rings);
        if (!p.getInventory().insertStack(st)) p.dropItem(st, false);
        title(p, Text.literal(rank(n)).formatted(n >= 12 ? Formatting.LIGHT_PURPLE : n >= 6 ? Formatting.GOLD : Formatting.YELLOW),
            Text.literal(n + " hit combo  +" + rings + " rings").formatted(Formatting.WHITE));
        p.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.6f, 1.4f);
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer server) {
        long now = server.getTicks();
        if (!AWAY.isEmpty()) pullBack(server, now);
        COMBOS.entrySet().removeIf(en -> {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
            if (p == null) return true;
            Combo c = en.getValue();
            if (now - c.last() > 50 || (p.isOnGround() && now - c.last() > 6)) {
                endCombo(p, c.count());
                return true;
            }
            return false;
        });
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            try {
                if (now % 10 == 0) lifeCheck(p);
                storm(p, now);
                rift(p, now);
            } catch (Exception e) {
                ChaosSuper.LOGGER.warn("Showcase tick failed", e);
            }
        }
    }

    private static void lifeCheck(ServerPlayerEntity p) {
        if (!Config.sonic().extraLives || p.isCreative()) return;
        Integer m = p.getAttached(LIFE_MARK);
        int mark = m == null ? 100 : m;
        int rings = SuperForms.countRings(p);
        if (rings < mark) return;
        p.setAttached(LIFE_MARK, (rings / 100 + 1) * 100);
        int lives = lives(p);
        if (lives >= Config.sonic().maxLives) return;
        p.setAttached(LIVES, lives + 1);
        title(p, Text.literal("1UP").formatted(Formatting.GOLD, Formatting.BOLD), Text.literal("Lives: " + (lives + 1)).formatted(Formatting.WHITE));
        p.playSoundToPlayer(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f, 1.6f);
    }

    // ------------------------------------------------------------------ Chaos Storms

    private static void storm(ServerPlayerEntity p, long now) {
        if (!Config.sonic().chaosStorms) return;
        ServerWorld w = p.getServerWorld();
        Long end = STORMS.get(p.getUuid());
        if (end == null) {
            if (now % 20 != 0 || w.getRegistryKey() != World.OVERWORLD || !w.isSkyVisible(p.getBlockPos())) return;
            double chance = 20.0 / (Math.max(0.1, Config.sonic().stormDays) * 24000.0);
            if (w.random.nextDouble() >= chance) return;
            STORMS.put(p.getUuid(), now + 1200);
            for (ServerPlayerEntity o : w.getPlayers(o -> o.squaredDistanceTo(p) < 64 * 64))
                title(o, Text.literal("Chaos Storm").formatted(Formatting.GREEN, Formatting.BOLD), Text.literal("Rings are falling from the sky!").formatted(Formatting.WHITE));
            w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.WEATHER, 1.5f, 0.6f);
            return;
        }
        if (now >= end || p.getServerWorld().getRegistryKey() != World.OVERWORLD) {
            STORMS.remove(p.getUuid());
            p.sendMessage(Text.literal("The Chaos Storm passes.").formatted(Formatting.GRAY), true);
            return;
        }
        var r = w.random;
        if (now % 4 == 0) {
            for (int i = 0; i < 6; i++)
                w.spawnParticles(ParticleTypes.END_ROD, p.getX() + r.nextGaussian() * 14, p.getY() + 12 + r.nextDouble() * 10, p.getZ() + r.nextGaussian() * 14, 1, 0, -0.4, 0, 0.2);
        }
        if (now % 8 == 0) {
            double x = p.getX() + (r.nextDouble() - 0.5) * 32, z = p.getZ() + (r.nextDouble() - 0.5) * 32;
            int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            ItemStack drop = r.nextInt(45) == 0 ? new ItemStack(ModItems.CHAOS_SHARD) : new ItemStack(ModItems.RING, 1 + r.nextInt(3));
            ItemEntity ie = new ItemEntity(w, x, Math.max(top, p.getY()) + 18, z, drop, 0, -0.6, 0);
            ie.setPickupDelay(5);
            ie.setGlowing(drop.isOf(ModItems.CHAOS_SHARD));
            w.spawnEntity(ie);
        }
        if (now % 140 == 0) {
            LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w);
            if (bolt != null) {
                BlockPos at = p.getBlockPos().add(r.nextInt(41) - 20, 0, r.nextInt(41) - 20);
                bolt.refreshPositionAfterTeleport(at.getX() + 0.5, w.getTopY(Heightmap.Type.MOTION_BLOCKING, at.getX(), at.getZ()), at.getZ() + 0.5);
                bolt.setCosmetic(true);
                w.spawnEntity(bolt);
            }
        }
    }

    // ------------------------------------------------------------------ Shatter Rifts

    private static void rift(ServerPlayerEntity p, long now) {
        if (!Config.sonic().shatterRifts) return;
        ServerWorld w = p.getServerWorld();
        Rift r = RIFTS.get(p.getUuid());
        var rnd = w.random;
        if (r == null) {
            if (now % 20 != 0 || w.getRegistryKey() != World.OVERWORLD) return;
            if (rnd.nextDouble() >= 20.0 / (Math.max(0.1, Config.sonic().riftDays) * 24000.0)) return;
            openRift(p);
            return;
        }
        if (p.getServerWorld().getRegistryKey() != World.OVERWORLD || p.squaredDistanceTo(r.at().toCenterPos()) > 96 * 96) {
            RIFTS.remove(p.getUuid());
            return;
        }
        double cx = r.at().getX() + 0.5, cy = r.at().getY() + 3.5, cz = r.at().getZ() + 0.5;
        Shard shard = SHARDS[r.theme()];
        // step into the rift and you fall through into another world for a while
        if (Math.abs(p.getX() - cx) < 0.9 && Math.abs(p.getZ() - cz) < 0.9 && p.getY() > r.at().getY() - 1 && p.getY() < r.at().getY() + 6 && !AWAY.containsKey(p.getUuid())) {
            RIFTS.remove(p.getUuid());
            jumpThrough(p, shard);
            return;
        }
        if (now % 2 == 0) {
            for (int i = 0; i < 6; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, h = (rnd.nextDouble() - 0.5) * 5;
                w.spawnParticles(ParticleTypes.REVERSE_PORTAL, cx + Math.cos(a) * 0.6, cy + h, cz + Math.sin(a) * 0.6, 1, 0, 0, 0, 0.02);
            }
            w.spawnParticles(new net.minecraft.particle.DustParticleEffect(shard.color(), 1.6f),
                cx, cy + (rnd.nextDouble() - 0.5) * 5, cz, 2, 0.15, 0.1, 0.15, 0);
        }
        if (now >= r.end()) {
            RIFTS.remove(p.getUuid());
            for (int i = 0; i < 2 + rnd.nextInt(3); i++)
                w.spawnEntity(new ItemEntity(w, cx, cy, cz, new ItemStack(ModItems.CHAOS_SHARD), rnd.nextGaussian() * 0.2, 0.3, rnd.nextGaussian() * 0.2));
            w.spawnEntity(new ItemEntity(w, cx, cy, cz, new ItemStack(ModItems.RING, 20)));
            w.spawnParticles(ParticleTypes.FLASH, cx, cy, cz, 1, 0, 0, 0, 0);
            w.playSound(null, r.at(), SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.HOSTILE, 0.6f, 2f);
            p.sendMessage(Text.literal("The rift seals itself.").formatted(Formatting.LIGHT_PURPLE), true);
            return;
        }
        if (now % 100 == 0 && r.spawned() < 6) {
            EntityType<?> t = shard.mobs()[rnd.nextInt(shard.mobs().length)];
            var e = t.spawn(w, r.at(), net.minecraft.entity.SpawnReason.EVENT);
            if (e != null) {
                e.addCommandTag("chaossuper_rift");
                w.playSound(null, r.at(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 1f, 0.5f);
            }
            RIFTS.put(p.getUuid(), new Rift(r.at(), r.end(), r.spawned() + 1, r.theme()));
        }
    }

    private static void jumpThrough(ServerPlayerEntity p, Shard shard) {
        ServerWorld w = p.getServerWorld();
        double a = w.random.nextDouble() * Math.PI * 2, d = 1500 + w.random.nextDouble() * 1500;
        BlockPos dest = BlockPos.ofFloored(p.getX() + Math.cos(a) * d, 200, p.getZ() + Math.sin(a) * d);
        var back = p.getPos();
        boolean ok = SafeWarp.queue(p, w, dest, e -> {
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, dest.getX(), dest.getZ());
            e.teleportTo(new net.minecraft.world.TeleportTarget(w, new net.minecraft.util.math.Vec3d(dest.getX() + 0.5, y + 1, dest.getZ() + 0.5),
                net.minecraft.util.math.Vec3d.ZERO, e.getYaw(), e.getPitch(), net.minecraft.world.TeleportTarget.NO_OP));
            if (e instanceof ServerPlayerEntity sp) {
                AWAY.put(sp.getUuid(), new Away(back, sp.getServer().getTicks() + 1800L));
                title(sp, Text.literal("Another Shard").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), Text.literal("The rift pulls you back in 90 seconds").formatted(Formatting.WHITE));
                sp.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK, 1800, 1));
            }
        });
        if (!ok) p.sendMessage(Text.literal("The rift flickers shut before you get through.").formatted(Formatting.GRAY), true);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_PORTAL_TRAVEL, SoundCategory.PLAYERS, 0.4f, 1.6f);
    }

    private static void pullBack(MinecraftServer server, long now) {
        AWAY.entrySet().removeIf(en -> {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
            if (p == null) return true;
            Away a = en.getValue();
            long left = a.until() - now;
            if (left > 0) {
                if (left % 20 == 0 && left <= 200) p.sendMessage(Text.literal("The rift pulls you back in " + left / 20 + "...").formatted(Formatting.LIGHT_PURPLE), true);
                return false;
            }
            ServerWorld ow = server.getOverworld();
            SafeWarp.queue(p, ow, BlockPos.ofFloored(a.back()), e -> e.teleportTo(new net.minecraft.world.TeleportTarget(ow, a.back(),
                net.minecraft.util.math.Vec3d.ZERO, e.getYaw(), e.getPitch(), net.minecraft.world.TeleportTarget.NO_OP)));
            return true;
        });
    }

    /** Opens a Shatter Rift 10-18 blocks from the player (ops: /chaossuper rift). */
    public static void openRift(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        double a = w.random.nextDouble() * Math.PI * 2, d = 10 + w.random.nextDouble() * 8;
        int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
        BlockPos at = new BlockPos(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        int theme = w.random.nextInt(SHARDS.length);
        RIFTS.put(p.getUuid(), new Rift(at, (long) p.getServer().getTicks() + 900, 0, theme));
        for (ServerPlayerEntity o : w.getPlayers(o -> o.squaredDistanceTo(p) < 64 * 64))
            title(o, Text.literal("Shatter Rift").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), Text.literal("It opens onto " + SHARDS[theme].name() + ". Step in, if you dare").formatted(Formatting.WHITE));
        w.playSound(null, at, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.HOSTILE, 2f, 0.5f);
    }

    /** Ops: /chaossuper storm starts one now. */
    public static void startStorm(ServerPlayerEntity p) {
        STORMS.put(p.getUuid(), (long) p.getServer().getTicks() + 1200);
        title(p, Text.literal("Chaos Storm").formatted(Formatting.GREEN, Formatting.BOLD), Text.literal("Rings are falling from the sky!").formatted(Formatting.WHITE));
    }
}
