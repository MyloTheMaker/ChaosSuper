package dev.chaossuper.robot;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/**
 * Where a hit lands on a robot body (a Comet Bot, or a player who has become one), and what breaks. Hits from above
 * tend to land on the head, low hits on the legs, hits from behind on the back; falls hurt the legs, explosions and
 * fire hurt everything a little. About 40% of the body's health in hits on one part breaks it.
 */
public final class Limbs {
    private Limbs() {}

    /**
     * Wears the parts down for a hit. Returns the slot that just broke, or -1.
     */
    public static int hit(RobotDesign d, LivingEntity body, DamageSource src, float amount, float maxHealth) {
        if (amount <= 0 || maxHealth <= 0) return -1;
        if (src.isOf(DamageTypes.DROWN) || src.isOf(DamageTypes.STARVE) || src.isOf(DamageTypes.OUT_OF_WORLD)
            || src.isOf(DamageTypes.GENERIC_KILL) || src.isOf(DamageTypes.MAGIC) || src.isOf(DamageTypes.WITHER)) return -1;
        float points = amount / maxHealth * 250f;
        if (src.isIn(DamageTypeTags.IS_FALL)) {
            int r = add(d, RobotDesign.LEGS, points * 0.75f), l = add(d, RobotDesign.LEFT_LEG, points * 0.75f);
            return r >= 0 ? r : l;
        }
        if (src.isIn(DamageTypeTags.IS_EXPLOSION) || src.isIn(DamageTypeTags.IS_FIRE) || src.isOf(DamageTypes.LIGHTNING_BOLT)) {
            int broke = -1;
            for (int s = 0; s < RobotDesign.SLOT_COUNT; s++) {
                int b = add(d, s, points * 0.35f);
                if (broke < 0) broke = b;
            }
            return broke;
        }
        return add(d, pick(body, src), points);
    }

    private static int add(RobotDesign d, int slot, float points) {
        int before = d.wear[slot];
        d.wear[slot] = Math.min(100, before + Math.max(1, Math.round(points)));
        return before < 100 && d.wear[slot] >= 100 ? slot : -1;
    }

    /** Which part a hit lands on: weighted by where the hit came from. */
    private static int pick(LivingEntity body, DamageSource src) {
        // head, right arm, right leg, back, core, left arm, left leg
        float[] w = {12, 13, 11, 10, 30, 13, 11};
        Entity from = src.getSource();
        Vec3d pos = src.getPosition();
        if (from != null || pos != null) {
            double y = from instanceof LivingEntity le ? le.getEyeY() - 0.4 : from != null ? from.getY() : pos.y;
            double rel = (y - body.getY()) / Math.max(0.5, body.getHeight());
            if (rel > 0.8) { w[RobotDesign.HEAD] += 40; w[RobotDesign.ARMS] += 5; w[RobotDesign.LEFT_ARM] += 5; }
            if (rel < 0.35) { w[RobotDesign.LEGS] += 22; w[RobotDesign.LEFT_LEG] += 22; }
            Vec3d at = from != null ? from.getPos() : pos;
            Vec3d to = at.subtract(body.getPos()).multiply(1, 0, 1);
            if (to.lengthSquared() > 1e-4) {
                Vec3d dir = to.normalize();
                Vec3d facing = Vec3d.fromPolar(0, body.bodyYaw);
                Vec3d right = Vec3d.fromPolar(0, body.bodyYaw + 90);
                if (dir.dotProduct(facing) < -0.3) w[RobotDesign.BACK] += 40;
                // a hit from one side lands on that side's arm and leg
                double side = dir.dotProduct(right);
                if (side > 0.3) { w[RobotDesign.ARMS] += 14; w[RobotDesign.LEGS] += 10; }
                if (side < -0.3) { w[RobotDesign.LEFT_ARM] += 14; w[RobotDesign.LEFT_LEG] += 10; }
            }
        }
        float total = 0;
        for (float f : w) total += f;
        float r = body.getRandom().nextFloat() * total;
        for (int i = 0; i < w.length; i++) {
            r -= w[i];
            if (r <= 0) return i;
        }
        return RobotDesign.CORE;
    }

    /** The bang when a part breaks, and a message for whoever owns (or is) the body. */
    public static void broke(ServerWorld w, LivingEntity body, int slot, ServerPlayerEntity tell, Text who) {
        w.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.NEUTRAL, 1f, 0.7f);
        w.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.BLOCK_CHAIN_BREAK, SoundCategory.NEUTRAL, 1f, 0.6f);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, body.getX(), body.getBodyY(0.6), body.getZ(), 25, 0.3, 0.4, 0.3, 0.25);
        w.spawnParticles(ParticleTypes.LARGE_SMOKE, body.getX(), body.getBodyY(0.6), body.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
        if (tell != null) {
            tell.sendMessage(Text.translatable("message.chaossuper.limb.broke", who,
                Text.translatable("slot.chaossuper." + RobotDesign.SLOTS[slot]), Text.translatable("limb.chaossuper.effect." + RobotDesign.SLOTS[slot]))
                .formatted(Formatting.RED), false);
        }
    }

    /** Sparks from broken parts and smoke from badly damaged ones. */
    public static void fx(ServerWorld w, LivingEntity body, RobotDesign d, int age) {
        if (d.anyBroken() && age % 8 == 0) {
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, body.getX(), body.getBodyY(0.3 + body.getRandom().nextDouble() * 0.6), body.getZ(),
                2, 0.25, 0.1, 0.25, 0.15);
            if (age % 40 == 0) w.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.BLOCK_BEEHIVE_WORK, SoundCategory.NEUTRAL, 0.4f, 2f);
        }
        if (age % 20 == 0) {
            for (int s = 0; s < RobotDesign.SLOT_COUNT; s++) {
                if (d.wear[s] >= 60) {
                    w.spawnParticles(ParticleTypes.SMOKE, body.getX(), body.getBodyY(0.7), body.getZ(), 1, 0.2, 0.2, 0.2, 0.01);
                    break;
                }
            }
        }
    }
}
