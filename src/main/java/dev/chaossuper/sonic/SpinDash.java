package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.net.Net;
import dev.chaossuper.personality.Personalities;
import dev.chaossuper.personality.Personality;
import dev.chaossuper.power.SuperForms;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

/**
 * The Spin Dash. Crouch, tap jump to rev it up (up to five times), let go of crouch to blast off as a spinning ball.
 * The movement is the client's; the server plays the sounds, shows everyone the ball and does the hitting.
 * Speedy players and anyone in a Super form can use it.
 */
public final class SpinDash {
    private SpinDash() {}

    private static final class Dash {
        int ticks;
        final float damage;
        final Set<Integer> hit = new HashSet<>();

        Dash(int ticks, float damage) {
            this.ticks = ticks;
            this.damage = damage;
        }
    }

    private static final Map<UUID, Dash> DASHES = new HashMap<>();

    public static boolean allowed(ServerPlayerEntity p) {
        return Config.sonic().spinDash && (SuperForms.isActive(p) || Personalities.effective(p) == Personality.SPEEDY
            || dev.chaossuper.robot.Mods.has(p, dev.chaossuper.robot.Mods.Kind.BOOSTER));
    }

    public static void onPacket(ServerPlayerEntity p, int phase, int charge) {
        if (!allowed(p) || p.isSpectator()) return;
        int c = Math.max(0, Math.min(5, charge));
        ServerWorld w = p.getServerWorld();
        if (phase == 0) {
            Net.sendAction(p, Net.ACTION_SPIN_CHARGE, 14);
            dev.chaossuper.sonic.Sfx.play(w, null, p.getX(), p.getY(), p.getZ(), "spin_dash_charge", SoundCategory.PLAYERS, 0.7f, 1.2f + c * 0.15f);
            w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 4, 0.3, 0.05, 0.3, 0.02);
            return;
        }
        int ticks = 16 + c * 3;
        float dmg = (float) (Config.sonic().spinDashDamage * (1 + c * 0.15) * (SuperForms.isActive(p) ? 1 + SuperForms.power(p) : 1));
        DASHES.put(p.getUuid(), new Dash(ticks, dmg));
        Net.sendAction(p, Net.ACTION_SPIN_DASH, ticks);
        dev.chaossuper.sonic.Sfx.play(w, null, p.getX(), p.getY(), p.getZ(), "spin_dash_release", SoundCategory.PLAYERS, 1f, 1.3f);
        if (c >= 3) ChaosSuper.grant(p, "spin_dash");
    }

    public static void tick(MinecraftServer server) {
        if (DASHES.isEmpty()) return;
        DASHES.entrySet().removeIf(en -> {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
            Dash d = en.getValue();
            if (p == null || !p.isAlive() || d.ticks-- <= 0) return true;
            p.fallDistance = 0;
            ServerWorld w = p.getServerWorld();
            if (p.isOnGround()) w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 1, 0.1, 0.02, 0.1, 0.01);
            for (Entity e : w.getOtherEntities(p, p.getBoundingBox().expand(0.6), e -> e instanceof LivingEntity le && le.isAlive())) {
                if (!d.hit.add(e.getId())) continue;
                e.damage(p.getDamageSources().playerAttack(p), d.damage);
                w.spawnParticles(ParticleTypes.CRIT, e.getX(), e.getBodyY(0.5), e.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
                w.playSound(null, e.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1f, 1.3f);
            }
            return false;
        });
    }
}
