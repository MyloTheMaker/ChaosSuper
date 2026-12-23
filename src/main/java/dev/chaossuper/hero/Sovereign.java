package dev.chaossuper.hero;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The Sovereign power set: an iron-fisted sorcerer-king's gauntlet. Tap use for a Mystic Bolt, hold to charge a
 * Sovereign Decree (a ring of lightning and a shockwave), sneak-use for an Arcane Barrier.
 */
public final class Sovereign {
    private Sovereign() {}

    /** Within a Chaos Generator's reach (or carrying a Chaos Emerald) the gauntlet recharges twice as fast. */
    static int charged(PlayerEntity p, int ticks) {
        boolean chaos = dev.chaossuper.eggman.EggTech.power(p.getWorld(), p.getBlockPos()) > 0
            || p.getInventory().containsAny(dev.chaossuper.eggman.EggTech::emerald);
        return chaos ? ticks / 2 : ticks;
    }

    static final org.joml.Vector3f GREEN = new org.joml.Vector3f(0.35f, 1f, 0.45f);

    static void init() {}

    public static class GauntletItem extends Item {
        public GauntletItem(Settings s) {
            super(s);
        }

        @Override
        public int getMaxUseTime(ItemStack st, LivingEntity user) {
            return 72000;
        }

        @Override
        public UseAction getUseAction(ItemStack st) {
            return UseAction.BOW;
        }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (p.isSneaking()) {
                if (!w.isClient) barrier((ServerPlayerEntity) p);
                p.getItemCooldownManager().set(this, charged(p, 400));
                return TypedActionResult.success(st, w.isClient);
            }
            p.setCurrentHand(hand);
            return TypedActionResult.consume(st);
        }

        @Override
        public void usageTick(World w, LivingEntity user, ItemStack st, int left) {
            int held = getMaxUseTime(st, user) - left;
            if (w instanceof ServerWorld sw && held % 4 == 0)
                sw.spawnParticles(new DustParticleEffect(GREEN, 1f), user.getX(), user.getY() + 1, user.getZ(), Math.min(held / 4, 10), 0.5, 0.6, 0.5, 0);
            if (held == 40 && w instanceof ServerWorld sw)
                sw.playSound(null, user.getBlockPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 0.5f);
        }

        @Override
        public void onStoppedUsing(ItemStack st, World w, LivingEntity user, int left) {
            if (!(user instanceof ServerPlayerEntity p)) return;
            int held = getMaxUseTime(st, user) - left;
            if (held >= 40) {
                decree(p);
                p.getItemCooldownManager().set(this, charged(p, 200));
            } else {
                bolt(p);
                p.getItemCooldownManager().set(this, 12);
            }
        }

        @Override
        public void appendTooltip(ItemStack st, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
            tip.add(Text.translatable("item.chaossuper.sovereign_gauntlet.tip1").formatted(Formatting.GREEN));
            tip.add(Text.translatable("item.chaossuper.sovereign_gauntlet.tip2").formatted(Formatting.GREEN));
            tip.add(Text.translatable("item.chaossuper.sovereign_gauntlet.tip3").formatted(Formatting.GRAY));
        }
    }

    /** A green bolt that pierces through everything along its line. */
    static void bolt(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        Vec3d from = p.getEyePos(), dir = dev.chaossuper.space.GravityLink.look(p, 1f);
        Vec3d to = from.add(dir.multiply(32));
        var hit = w.raycast(new net.minecraft.world.RaycastContext(from, to, net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
            net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
        to = hit.getPos();
        double len = from.distanceTo(to);
        for (double d = 1; d < len; d += 0.4) {
            Vec3d q = from.add(dir.multiply(d));
            w.spawnParticles(new DustParticleEffect(GREEN, 1.3f), q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0);
        }
        Vec3d end = to;
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(from, end).expand(1), e -> e != p && e.isAlive())) {
            var bb = e.getBoundingBox().expand(0.4);
            if (bb.raycast(from, end).isPresent() || bb.contains(from)) {
                e.damage(w.getDamageSources().indirectMagic(p, p), 9);
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
            }
        }
        w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, to.x, to.y, to.z, 8, 0.3, 0.3, 0.3, 0);
        w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EVOKER_CAST_SPELL, SoundCategory.PLAYERS, 1f, 1.4f);
    }

    /** Charged: lightning falls in a ring and everything near is thrown back. */
    static void decree(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3;
            var bolt = net.minecraft.entity.EntityType.LIGHTNING_BOLT.create(w);
            if (bolt == null) continue;
            bolt.refreshPositionAfterTeleport(p.getX() + Math.cos(a) * 6, p.getY(), p.getZ() + Math.sin(a) * 6);
            bolt.setCosmetic(true);
            w.spawnEntity(bolt);
        }
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(8), e -> e != p && e.isAlive())) {
            Vec3d d = e.getPos().subtract(p.getPos()).normalize();
            e.takeKnockback(2, -d.x, -d.z);
            if (!(e instanceof PlayerEntity)) e.damage(w.getDamageSources().indirectMagic(p, p), 14);
        }
        w.spawnParticles(new DustParticleEffect(GREEN, 2f), p.getX(), p.getY() + 1, p.getZ(), 120, 4, 1, 4, 0);
        HeroMoments.broadcast(p, HeroMoments.DECREE, "SOVEREIGN DECREE", "Kneel.", 0x5BFF73, p.getPos());
    }

    /** A shimmering green barrier: resistance, and anything that comes close is pushed away. */
    static void barrier(ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 120, 2));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 120, 0));
        ServerWorld w = p.getServerWorld();
        for (int k = 0; k < 60; k++) {
            double a = k * 0.42, y = k / 60.0 * 2.2;
            w.spawnParticles(new DustParticleEffect(GREEN, 1f), p.getX() + Math.cos(a) * 1.3, p.getY() + y, p.getZ() + Math.sin(a) * 1.3, 1, 0, 0, 0, 0);
        }
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(4), e -> e != p && e.isAlive())) {
            Vec3d d = e.getPos().subtract(p.getPos()).normalize();
            e.takeKnockback(1.5, -d.x, -d.z);
        }
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.3f);
    }
}
