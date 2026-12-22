package dev.chaossuper.gear;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Gadget guns: the Burst Gun (fire) and the Hover Gun (glide). */
public final class WisponItems {
    private WisponItems() {}

    private static net.minecraft.entity.EquipmentSlot slot(Hand h) {
        return h == Hand.MAIN_HAND ? net.minecraft.entity.EquipmentSlot.MAINHAND : net.minecraft.entity.EquipmentSlot.OFFHAND;
    }

    /** Use: a cone of fire. Crouch + use in mid-air: a fiery burst jump. */
    public static class Burst extends Item {
        public Burst(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (p.isSneaking() && !p.isOnGround()) {
                Vec3d v = p.getVelocity();
                p.setVelocity(v.x, 0.95, v.z);
                p.velocityModified = true;
                p.fallDistance = 0;
                p.getItemCooldownManager().set(this, 30);
                if (world instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 30, 0.3, 0.1, 0.3, 0.08);
                    sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.4f, 1.8f);
                    st.damage(1, p, slot(hand));
                }
                return TypedActionResult.success(st, world.isClient);
            }
            if (world instanceof ServerWorld sw) {
                Vec3d look = p.getRotationVec(1f), eye = p.getEyePos();
                for (int i = 1; i <= 7; i++) {
                    Vec3d at = eye.add(look.multiply(i));
                    sw.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 4 + i, 0.12 * i, 0.12 * i, 0.12 * i, 0.02);
                }
                for (LivingEntity e : sw.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().stretch(look.multiply(7)).expand(1.5), e -> e != p && e.isAlive())) {
                    Vec3d to = e.getBoundingBox().getCenter().subtract(eye).normalize();
                    if (to.dotProduct(look) < 0.75) continue;
                    e.damage(p.getDamageSources().onFire(), 4);
                    e.setOnFireFor(4);
                }
                sw.playSound(null, p.getBlockPos(), SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 0.7f, 1.3f);
                st.damage(1, p, slot(hand));
            }
            p.getItemCooldownManager().set(this, 8);
            return TypedActionResult.success(st, world.isClient);
        }
    }

    /** Hold use: hover and glide forward on a cushion of air. */
    public static class Hover extends Item {
        public Hover(Settings s) { super(s); }

        @Override public UseAction getUseAction(ItemStack stack) { return UseAction.NONE; }
        @Override public int getMaxUseTime(ItemStack stack, LivingEntity user) { return 200; }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
            p.setCurrentHand(hand);
            return TypedActionResult.consume(p.getStackInHand(hand));
        }

        @Override
        public void usageTick(World world, LivingEntity user, ItemStack stack, int left) {
            if (!(user instanceof PlayerEntity p) || p.isOnGround()) return;
            Vec3d v = p.getVelocity(), look = p.getRotationVec(1f);
            Vec3d flat = new Vec3d(look.x, 0, look.z).normalize().multiply(0.06);
            p.setVelocity(v.x * 0.98 + flat.x, Math.max(v.y, -0.04), v.z * 0.98 + flat.z);
            p.fallDistance = 0;
            if (world instanceof ServerWorld sw) {
                if (left % 3 == 0) sw.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() - 0.2, p.getZ(), 2, 0.25, 0.05, 0.25, 0.01);
                if (left % 20 == 0) stack.damage(1, p, p.getActiveHand() == Hand.MAIN_HAND ? net.minecraft.entity.EquipmentSlot.MAINHAND : net.minecraft.entity.EquipmentSlot.OFFHAND);
            }
        }

        @Override
        public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
            if (user instanceof PlayerEntity p) p.getItemCooldownManager().set(this, 30);
            return stack;
        }
    }
}
