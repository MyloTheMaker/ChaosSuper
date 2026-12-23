package dev.chaossuper.robot;

import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Giga Comet: three or more of your Comet Bots combine into one giant robot (look straight up and sneak-use a Bot
 * Remote). It's as tough as all of them together, hits harder, stomps the ground around it, and you can pilot it like
 * any other bot. Do it again to split them back apart; if the giant falls, the bots inside tumble back out, battered.
 * <p>
 * Bot ranks: bots gain experience from what they defeat and rank up (to rank 10), a little stronger every rank.
 */
public final class Mega {
    private Mega() {}

    private static final Identifier HP = dev.chaossuper.ChaosSuper.id("mega_health"), DMG = dev.chaossuper.ChaosSuper.id("mega_damage"),
        ARMOR = dev.chaossuper.ChaosSuper.id("mega_armor"), SCALE = dev.chaossuper.ChaosSuper.id("mega_scale"),
        RANK_HP = dev.chaossuper.ChaosSuper.id("rank_health"), RANK_DMG = dev.chaossuper.ChaosSuper.id("rank_damage");
    public static final int MAX_RANK = 10;

    // ------------------------------------------------------------------ merging

    /** Merge the bots this remote commands, or split the giant they made. Returns false if there was nothing to do. */
    public static boolean toggle(ServerWorld w, PlayerEntity p, List<CometBotEntity> bots) {
        for (CometBotEntity b : bots)
            if (b.merged.size() > 0) {
                release(b, -1);
                p.sendMessage(Text.translatable("message.chaossuper.bot.split").formatted(Formatting.AQUA), true);
                return true;
            }
        if (bots.size() < 3) {
            p.sendMessage(Text.translatable("message.chaossuper.bot.merge_need").formatted(Formatting.GRAY), true);
            return false;
        }
        CometBotEntity host = bots.get(0);
        float health = host.getHealth();
        for (CometBotEntity b : bots.subList(1, Math.min(bots.size(), 9))) {
            Vec3d from = b.getPos().add(0, 1, 0), to = host.getPos().add(0, 1, 0);
            for (int i = 0; i <= 16; i++) {
                Vec3d q = from.lerp(to, i / 16.0);
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            if (b.getVehicle() != null) b.stopRiding();
            NbtCompound n = new NbtCompound();
            if (!b.saveNbt(n)) continue;
            host.merged.add(n);
            health += b.getHealth();
            b.discard();
        }
        apply(host);
        host.setHealth(Math.min(host.getMaxHealth(), health));
        w.spawnParticles(ParticleTypes.FLASH, host.getX(), host.getY() + 1, host.getZ(), 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.EXPLOSION, host.getX(), host.getY() + 1, host.getZ(), 6, 1, 1, 1, 0);
        w.playSound(null, host.getBlockPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.NEUTRAL, 2f, 0.5f);
        w.playSound(null, host.getBlockPos(), SoundEvents.ENTITY_IRON_GOLEM_REPAIR, SoundCategory.NEUTRAL, 2f, 0.6f);
        if (p instanceof ServerPlayerEntity sp)
            dev.chaossuper.hero.HeroMoments.send(sp, dev.chaossuper.hero.HeroMoments.MERGE, "GIGA COMET", (host.merged.size() + 1) + " bots, one machine", 0x4FC3FF, host.getPos());
        return true;
    }

    /** Lets the bots inside back out. health < 0 keeps each one's own health; otherwise it's that fraction. */
    public static void release(CometBotEntity host, float health) {
        if (!(host.getWorld() instanceof ServerWorld w) || host.merged.isEmpty()) return;
        int n = host.merged.size(), i = 0;
        for (NbtElement el : host.merged) {
            double a = i++ * Math.PI * 2 / n;
            Vec3d at = host.getPos().add(Math.cos(a) * 2, 0.2, Math.sin(a) * 2);
            Entity e = EntityType.loadEntityWithPassengers((NbtCompound) el, w, x -> {
                x.refreshPositionAndAngles(at.x, at.y, at.z, x.getYaw(), 0);
                return x;
            });
            if (e instanceof CometBotEntity b) {
                if (health >= 0) b.setHealth(Math.max(1, b.getMaxHealth() * health));
                b.setTarget(null);
                w.spawnNewEntityAndPassengers(b);
            }
        }
        host.merged = new NbtList();
        apply(host);
        if (host.getHealth() > host.getMaxHealth()) host.setHealth(host.getMaxHealth());
        w.spawnParticles(ParticleTypes.EXPLOSION, host.getX(), host.getY() + 1, host.getZ(), 4, 1, 1, 1, 0);
        w.playSound(null, host.getBlockPos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.NEUTRAL, 2f, 0.6f);
    }

    /** Size and strength for however many bots are inside, plus the bot's rank. */
    public static void apply(CometBotEntity b) {
        int n = b.merged.size();
        double absorbedHp = 0;
        for (NbtElement el : b.merged) absorbedHp += Math.max(20, ((NbtCompound) el).getFloat("Health"));
        set(b, EntityAttributes.GENERIC_MAX_HEALTH, HP, n == 0 ? 0 : absorbedHp, EntityAttributeModifier.Operation.ADD_VALUE);
        set(b, EntityAttributes.GENERIC_ATTACK_DAMAGE, DMG, 0.5 * n, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(b, EntityAttributes.GENERIC_ARMOR, ARMOR, 2 * n, EntityAttributeModifier.Operation.ADD_VALUE);
        set(b, EntityAttributes.GENERIC_SCALE, SCALE, Math.min(2.2, 0.45 * n), EntityAttributeModifier.Operation.ADD_VALUE);
        int r = rank(b.xp) - 1;
        set(b, EntityAttributes.GENERIC_MAX_HEALTH, RANK_HP, 0.08 * r, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(b, EntityAttributes.GENERIC_ATTACK_DAMAGE, RANK_DMG, 0.08 * r, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void set(LivingEntity e, RegistryEntry<EntityAttribute> a, Identifier id, double v, EntityAttributeModifier.Operation op) {
        var inst = e.getAttributeInstance(a);
        if (inst == null) return;
        inst.removeModifier(id);
        if (v != 0) inst.addPersistentModifier(new EntityAttributeModifier(id, v, op));
    }

    /** The giant stomps when something's close: a shockwave that throws enemies off their feet. */
    static void tick(CometBotEntity b, ServerWorld w) {
        if (b.merged.isEmpty() || b.stompCooldown-- > 0) return;
        LivingEntity t = b.getTarget();
        if (t == null || !t.isAlive() || t.squaredDistanceTo(b) > 25 * b.getScale()) return;
        b.stompCooldown = 80;
        double r = 3 + b.getScale() * 1.5;
        for (int k = 0; k < 36; k++) {
            double a = k * Math.PI / 18;
            w.spawnParticles(ParticleTypes.CLOUD, b.getX() + Math.cos(a) * r * 0.6, b.getY() + 0.1, b.getZ() + Math.sin(a) * r * 0.6, 1,
                Math.cos(a) * 0.2, 0, Math.sin(a) * 0.2, 0.3);
        }
        w.playSound(null, b.getBlockPos(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.NEUTRAL, 2f, 0.5f);
        w.playSound(null, b.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.NEUTRAL, 0.8f, 0.6f);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, b.getBoundingBox().expand(r), e -> e != b && e.isAlive())) {
            if (e instanceof PlayerEntity || e instanceof CometBotEntity) continue;
            if (!(e instanceof Monster) && e != t) continue;
            Vec3d d = e.getPos().subtract(b.getPos()).normalize();
            e.takeKnockback(1.4, -d.x, -d.z);
            e.addVelocity(0, 0.5, 0);
            e.damage(w.getDamageSources().mobAttack(b), 8 + 3 * b.merged.size());
        }
    }

    // ------------------------------------------------------------------ ranks

    public static int rank(int xp) {
        return Math.min(MAX_RANK, 1 + (int) Math.sqrt(xp / 20.0));
    }

    /** A bot defeated something: experience, and maybe a new rank. */
    static void gain(CometBotEntity b, LivingEntity victim) {
        if (!(b.getWorld() instanceof ServerWorld w)) return;
        int before = rank(b.xp);
        b.xp += Math.max(1, (int) (victim.getMaxHealth() / 2));
        int after = rank(b.xp);
        if (after <= before) return;
        float frac = b.getHealth() / b.getMaxHealth();
        apply(b);
        b.setHealth(b.getMaxHealth() * frac);
        w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, b.getX(), b.getY() + 1, b.getZ(), 20, 0.4, 0.6, 0.4, 0);
        w.playSound(null, b.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.NEUTRAL, 0.8f, 1.4f);
        if (b.ownerPlayer() instanceof ServerPlayerEntity sp)
            sp.sendMessage(Text.translatable("message.chaossuper.bot.rank_up", b.getDisplayName(), after).formatted(Formatting.GREEN), false);
    }
}
