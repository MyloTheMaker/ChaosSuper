package dev.chaossuper.power;

import dev.chaossuper.config.Config;
import dev.chaossuper.item.GemInventory;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** Chaos Control (time stop, warp), Chaos Blast and the homing attack. */
public final class Abilities {
    private Abilities() {}

    public static final int TIME_STOP = 0, WARP = 1, BLAST = 2, TIME_WARP = 3, PHANTOM = 4;

    /** Where a player was, for Time Warp. */
    private record Snapshot(net.minecraft.registry.RegistryKey<World> world, Vec3d pos, float yaw, float pitch, float health) {}
    private static final Map<UUID, java.util.ArrayDeque<Snapshot>> HISTORY = new HashMap<>();

    private record Homing(int targetId, int ticksLeft) {}

    private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Homing> HOMING = new HashMap<>();
    private static long now;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Abilities::tick);
    }

    public static void forget(UUID id) {
        COOLDOWNS.remove(id);
        HOMING.remove(id);
        HISTORY.remove(id);
    }

    private static boolean ready(ServerPlayerEntity p, int slot) {
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUuid(), u -> new long[6]);
        if (cd[slot] > now) {
            p.sendMessage(Text.translatable("message.chaossuper.ability_cooldown", (cd[slot] - now + 19) / 20).formatted(Formatting.GRAY), true);
            return false;
        }
        return true;
    }

    private static void cooldown(ServerPlayerEntity p, int slot, int ticks, int hudSlot) {
        if (slot != 3 && dev.chaossuper.personality.Personalities.is(p, dev.chaossuper.personality.Personality.EDGY)) {
            ticks = (int) Math.round(ticks * Config.get().personality.edgyCooldownMultiplier);
        }
        COOLDOWNS.computeIfAbsent(p.getUuid(), u -> new long[6])[slot] = now + Math.max(0, ticks);
        Net.sendCooldown(p, hudSlot, Math.max(0, ticks));
    }

    private static boolean holdingEmerald(ServerPlayerEntity p) {
        return ModItems.isGem(p.getMainHandStack()) || ModItems.isGem(p.getOffHandStack());
    }

    // ------------------------------------------------------------------ Chaos Control

    public static void chaosControl(ServerPlayerEntity p, int mode) {
        if (p.isSpectator()) return;
        if (dev.chaossuper.personality.Mimic.isMimic(p)) {
            // Mimics can't use Chaos Control either: the key becomes whoever you look at (or drops the disguise)
            dev.chaossuper.personality.Mimic.use(p);
            return;
        }
        if (dev.chaossuper.personality.Personalities.isCopycat(p)) {
            // Copycats can't use Chaos Control: the key scans biodata instead
            dev.chaossuper.personality.Personalities.scan(p);
            return;
        }
        boolean active = SuperForms.isActive(p);
        float power = active ? SuperForms.power(p) : 0f;
        if (mode == BLAST) {
            Config.ChaosBlast b = Config.blast();
            if (!b.enabled) return;
            if (!active) { deny(p, "message.chaossuper.blast_needs_super"); return; }
            if (!ready(p, 2)) return;
            if (!SuperForms.takeRings(p, b.ringCost)) { deny(p, "message.chaossuper.ring_cost", b.ringCost); return; }
            Net.sendAction(p, Net.ACTION_BLAST, 24);
            blast(p, power);
            cooldown(p, 2, b.cooldown, 1);
            return;
        }
        Config.ChaosControl c = Config.chaosControl();
        GemInventory gems = GemInventory.of(p);
        if (mode == PHANTOM) {
            if (!c.phantomEnabled) { deny(p, "message.chaossuper.cc_off"); return; }
            if (!gems.ruby) { deny(p, "message.chaossuper.needs_ruby"); return; }
            if (!ready(p, 5)) return;
            phantom(p);
            cooldown(p, 5, c.phantomCooldown, 0);
            return;
        }
        if (!c.enabled) return;
        boolean edgy = dev.chaossuper.personality.Personalities.is(p, dev.chaossuper.personality.Personality.EDGY);
        if (!active && !(c.worksWithHeldEmerald && holdingEmerald(p))) {
            if (edgy && mode == WARP && c.warpEnabled) {
                // Edgy: a short Chaos Warp with no emerald at all
                if (!ready(p, 1)) return;
                if (warp(p, Config.get().personality.edgyWarpRange)) {
                    shout(p);
                    Net.sendAction(p, Net.ACTION_WARP, 12);
                    cooldown(p, 1, (int) (c.warpCooldown * 2 * Config.get().personality.edgyCooldownMultiplier), 0);
                }
                return;
            }
            deny(p, "message.chaossuper.cc_needs_emerald");
            return;
        }
        boolean stones = gems.allTimeStones();
        if (mode == TIME_WARP) {
            if (!c.timeWarpEnabled) { deny(p, "message.chaossuper.cc_off"); return; }
            if (!stones && !SuperForms.omegaLevel(p)) { deny(p, "message.chaossuper.needs_time_stones"); return; }
            if (!ready(p, 4)) return;
            if (timeWarp(p)) {
                shout(p);
                cooldown(p, 4, c.timeWarpCooldown, 0);
            }
            return;
        }
        if (mode == TIME_STOP) {
            if (!c.timeStopEnabled) { deny(p, "message.chaossuper.cc_off"); return; }
            if (!ready(p, 0)) return;
            if (active && !SuperForms.takeRings(p, c.timeStopRingCost)) { deny(p, "message.chaossuper.ring_cost", c.timeStopRingCost); return; }
            int ticks = active ? Math.round(c.timeStopTicksSuper * Math.max(0.35f, Math.min(power, 2f))) : c.timeStopTicksHeld;
            double radius = active ? c.timeStopRadius * (0.5 + 0.5 * Math.min(power, 2f)) : c.timeStopRadius * 0.5;
            int cd = c.timeStopCooldown;
            if (stones) {
                ticks = (int) Math.round(ticks * c.timeStonesDurationMultiplier);
                cd = (int) Math.round(cd * c.timeStonesCooldownMultiplier);
            }
            shout(p);
            Net.sendAction(p, Net.ACTION_CHAOS_CONTROL, 24);
            TimeStop.start(p, ticks, radius);
            cooldown(p, 0, cd, 0);
        } else if (mode == WARP) {
            if (!c.warpEnabled) { deny(p, "message.chaossuper.cc_off"); return; }
            if (!ready(p, 1)) return;
            if (active && !SuperForms.takeRings(p, c.warpRingCost)) { deny(p, "message.chaossuper.ring_cost", c.warpRingCost); return; }
            if (warp(p, active ? c.warpRange : c.warpRange * 0.5)) {
                shout(p);
                Net.sendAction(p, Net.ACTION_WARP, 12);
                cooldown(p, 1, c.warpCooldown, 0);
            }
        }
    }

    private static void deny(ServerPlayerEntity p, String key, Object... args) {
        p.sendMessage(Text.translatable(key, args).formatted(Formatting.RED), true);
    }

    private static void shout(ServerPlayerEntity p) {
        p.sendMessage(Text.translatable("message.chaossuper.chaos_control").formatted(Formatting.AQUA, Formatting.BOLD, Formatting.ITALIC), true);
    }

    private static boolean warp(ServerPlayerEntity p, double range) {
        ServerWorld w = p.getServerWorld();
        HitResult hit = p.raycast(range, 1f, false);
        Vec3d look = dev.chaossuper.compat.Vivecraft.aim(p);
        Vec3d dest = hit.getType() == HitResult.Type.MISS ? p.getEyePos().add(look.multiply(range)) : hit.getPos().subtract(look.multiply(0.9));
        dest = dest.subtract(0, p.getStandingEyeHeight() * 0.5, 0);
        // back off along the look line until the player fits
        Vec3d start = p.getPos();
        Vec3d step = look.multiply(-0.5);
        for (int i = 0; i < 40; i++) {
            Box box = p.getBoundingBox().offset(dest.subtract(start));
            if (w.isSpaceEmpty(p, box)) break;
            dest = dest.add(step);
            if (i == 39) { deny(p, "message.chaossuper.warp_blocked"); return false; }
        }
        burst(w, start.add(0, 1, 0));
        p.requestTeleport(dest.x, dest.y, dest.z);
        p.fallDistance = 0;
        burst(w, dest.add(0, 1, 0));
        w.playSound(null, start.x, start.y, start.z, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.PLAYERS, 1f, 1.2f);
        w.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.PLAYERS, 1f, 0.9f);
        return true;
    }

    private static void burst(ServerWorld w, Vec3d at) {
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 40, 0.3, 0.6, 0.3, 0.3);
        w.spawnParticles(new DustParticleEffect(new Vector3f(0.3f, 1f, 1f), 1.5f), at.x, at.y, at.z, 30, 0.5, 0.8, 0.5, 0);
    }

    private static void blast(ServerPlayerEntity p, float power) {
        Config.ChaosBlast b = Config.blast();
        ServerWorld w = p.getServerWorld();
        double r = b.radius * (0.5 + 0.5 * power);
        float dmg = (float) (b.damage * Math.max(0.2, power));
        Vec3d c = p.getPos().add(0, 1, 0);
        p.sendMessage(Text.translatable("message.chaossuper.chaos_blast").formatted(Formatting.RED, Formatting.BOLD, Formatting.ITALIC), true);
        w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 2, 0.5, 0.5, 0.5, 0);
        w.spawnParticles(new DustParticleEffect(new Vector3f(1f, 0.2f, 0.2f), 2.5f), c.x, c.y, c.z, 200, r * 0.4, r * 0.3, r * 0.4, 0);
        w.spawnParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        w.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_DRAGON_FIREBALL_EXPLODE, SoundCategory.PLAYERS, 3f, 0.7f);
        w.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 2f, 0.8f);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(r), e -> e != p && e.isAlive() && !e.isSpectator()
            && !(e instanceof TameableEntity t && p.getUuid().equals(t.getOwnerUuid())))) {
            double d = e.getPos().distanceTo(c);
            if (d > r) continue;
            e.damage(p.getDamageSources().playerAttack(p), (float) (dmg * (1 - 0.5 * d / r)));
            Vec3d away = e.getPos().subtract(c).normalize().multiply(2.0 * (1 - d / r) + 0.4);
            e.addVelocity(away.x, 0.5 + away.y * 0.3, away.z);
            e.velocityModified = true;
        }
        if (b.breaksBlocks) w.createExplosion(p, c.x, c.y, c.z, (float) Math.min(12, r * 0.6), World.ExplosionSourceType.TNT);
    }

    // ------------------------------------------------------------------ homing attack

    public static void homing(ServerPlayerEntity p) {
        Config.Homing h = Config.homing();
        if (!h.enabled || p.isSpectator()) return;
        boolean active = SuperForms.isActive(p);
        if (!active && !h.withoutSuper) return;
        if (!ready(p, 3)) return;
        double range = h.range * (active ? 1.0 : 0.6);
        Vec3d eye = p.getEyePos(), look = dev.chaossuper.compat.Vivecraft.aim(p);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : p.getWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(range), e -> e != p && e.isAlive()
            && !e.isSpectator() && (!h.hostileOnly || e instanceof Monster) && !(e instanceof TameableEntity t && p.getUuid().equals(t.getOwnerUuid())))) {
            Vec3d to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > range || dist < 0.5) continue;
            double dot = to.normalize().dotProduct(look);
            if (dot < 0.55 || !p.canSee(e)) continue;
            double score = dist * (2 - dot);
            if (score < bestScore) { bestScore = score; best = e; }
        }
        ServerWorld w = p.getServerWorld();
        if (best == null) {
            // no target: Sonic's air dash, straight ahead
            Vec3d v = look.multiply(active ? 2.0 : 1.4);
            p.setVelocity(v.x, Math.max(v.y, 0.1), v.z);
            p.velocityModified = true;
            Net.sendAction(p, Net.ACTION_HOMING, 10);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PHANTOM_FLAP, SoundCategory.PLAYERS, 1f, 1.6f);
            cooldown(p, 3, h.cooldown, 2);
            return;
        }
        HOMING.put(p.getUuid(), new Homing(best.getId(), 20));
        Net.sendAction(p, Net.ACTION_HOMING, 20);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_BREEZE_SHOOT, SoundCategory.PLAYERS, 1f, 1.4f);
        cooldown(p, 3, h.cooldown, 2);
    }

    // ------------------------------------------------------------------ Time Warp

    private static boolean timeWarp(ServerPlayerEntity p) {
        java.util.ArrayDeque<Snapshot> h = HISTORY.get(p.getUuid());
        if (h == null || h.isEmpty()) { deny(p, "message.chaossuper.warp_blocked"); return false; }
        Snapshot target = h.peekFirst(); // the oldest kept = timeWarpTicks ago
        if (!target.world().equals(p.getWorld().getRegistryKey())) { deny(p, "message.chaossuper.warp_blocked"); return false; }
        ServerWorld w = p.getServerWorld();
        burst(w, p.getPos().add(0, 1, 0));
        p.requestTeleport(target.pos().x, target.pos().y, target.pos().z);
        p.setYaw(target.yaw());
        p.setPitch(target.pitch());
        if (target.health() > p.getHealth()) p.setHealth(target.health());
        p.fallDistance = 0;
        p.setFireTicks(0);
        h.clear();
        burst(w, target.pos().add(0, 1, 0));
        w.playSound(null, target.pos().x, target.pos().y, target.pos().z, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1.5f, 1.8f);
        w.playSound(null, target.pos().x, target.pos().y, target.pos().z, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.PLAYERS, 1f, 0.6f);
        Net.sendAction(p, Net.ACTION_TIME_WARP, 16);
        return true;
    }

    private static void record(MinecraftServer server) {
        int keep = Math.max(1, Config.chaosControl().timeWarpTicks);
        if (now % 2 != 0) return; // one snapshot every 2 ticks is plenty
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!Config.chaosControl().timeWarpEnabled) { HISTORY.clear(); return; }
            boolean eligible = SuperForms.omegaLevel(p) || (p.age % 20 == 0 ? GemInventory.of(p).allTimeStones() : HISTORY.containsKey(p.getUuid()));
            if (!eligible) { HISTORY.remove(p.getUuid()); continue; }
            java.util.ArrayDeque<Snapshot> h = HISTORY.computeIfAbsent(p.getUuid(), u -> new java.util.ArrayDeque<>());
            h.addLast(new Snapshot(p.getWorld().getRegistryKey(), p.getPos(), p.getYaw(), p.getPitch(), p.getHealth()));
            while (h.size() > keep / 2) h.removeFirst();
        }
    }

    // ------------------------------------------------------------------ Phantom Ruby

    private static void phantom(ServerPlayerEntity p) {
        Config.ChaosControl c = Config.chaosControl();
        ServerWorld w = p.getServerWorld();
        double r = c.phantomRadius;
        java.util.List<net.minecraft.entity.mob.MobEntity> mobs = w.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class,
            p.getBoundingBox().expand(r), m -> m.isAlive() && m instanceof Monster);
        java.util.Random rng = new java.util.Random();
        for (net.minecraft.entity.mob.MobEntity m : mobs) {
            if (mobs.size() > 1) {
                net.minecraft.entity.mob.MobEntity other = mobs.get(rng.nextInt(mobs.size()));
                if (other == m) other = mobs.get((mobs.indexOf(m) + 1) % mobs.size());
                m.setTarget(other);
            } else if (m.getTarget() == p) {
                m.setTarget(null);
            }
            m.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.GLOWING, c.phantomTicks, 0));
            w.spawnParticles(new DustParticleEffect(new Vector3f(0.9f, 0.1f, 0.45f), 1.4f), m.getX(), m.getBodyY(0.6), m.getZ(), 12, 0.3, 0.5, 0.3, 0);
        }
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.INVISIBILITY, c.phantomTicks, 0, false, false, true));
        w.spawnParticles(new DustParticleEffect(new Vector3f(0.9f, 0.1f, 0.45f), 2.0f), p.getX(), p.getY() + 1, p.getZ(), 120, r * 0.25, 1.5, r * 0.25, 0);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 80, 0.6, 1.0, 0.6, 0.2);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, SoundCategory.PLAYERS, 1.5f, 0.7f);
        p.sendMessage(Text.translatable("message.chaossuper.phantom").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD, Formatting.ITALIC), true);
        Net.sendAction(p, Net.ACTION_PHANTOM, 24);
        dev.chaossuper.ChaosSuper.grant(p, "phantom_ruby");
    }

    private static void tick(MinecraftServer server) {
        now = server.getTicks();
        record(server);
        if (HOMING.isEmpty()) return;
        HOMING.entrySet().removeIf(en -> {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
            if (p == null || !p.isAlive()) return true;
            Homing hm = en.getValue();
            Entity t = p.getWorld().getEntityById(hm.targetId());
            if (!(t instanceof LivingEntity target) || !target.isAlive() || hm.ticksLeft() <= 0) return true;
            Vec3d to = target.getBoundingBox().getCenter().subtract(p.getPos().add(0, 0.9, 0));
            ServerWorld w = p.getServerWorld();
            w.spawnParticles(new DustParticleEffect(new Vector3f(0.3f, 0.6f, 1f), 1.4f), p.getX(), p.getY() + 0.9, p.getZ(), 3, 0.2, 0.2, 0.2, 0);
            if (to.length() < 1.9) {
                boolean active = SuperForms.isActive(p);
                float dmg = (float) (Config.homing().damage * (active ? 1 + SuperForms.power(p) : 1));
                target.damage(p.getDamageSources().playerAttack(p), dmg);
                dev.chaossuper.sonic.Showcase.comboHit(p);
                p.setVelocity(0, 0.85, 0);
                p.velocityModified = true;
                p.fallDistance = 0;
                w.spawnParticles(ParticleTypes.CRIT, target.getX(), target.getBodyY(0.5), target.getZ(), 20, 0.4, 0.4, 0.4, 0.4);
                w.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.2f, 1.2f);
                return true;
            }
            Vec3d v = to.normalize().multiply(Math.min(2.2, to.length()));
            p.setVelocity(v);
            p.velocityModified = true;
            p.fallDistance = 0;
            en.setValue(new Homing(hm.targetId(), hm.ticksLeft() - 1));
            return false;
        });
    }
}
