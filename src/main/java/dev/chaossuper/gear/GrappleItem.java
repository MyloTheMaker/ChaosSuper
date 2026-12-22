package dev.chaossuper.gear;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Grapple Gun: fire a line at any block up to 40 away and get yanked there, keeping your momentum. */
public class GrappleItem extends Item {
    public GrappleItem(Settings s) { super(s); }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
        ItemStack st = p.getStackInHand(hand);
        // in VR, the line goes where your hand points
        Vec3d from = dev.chaossuper.compat.Vivecraft.handPos(p);
        HitResult hit = from == null ? p.raycast(40, 0, false) : world.raycast(new net.minecraft.world.RaycastContext(from,
            from.add(dev.chaossuper.compat.Vivecraft.aim(p).multiply(40)), net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
            net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return TypedActionResult.fail(st);
        Vec3d to = bh.getPos().subtract(p.getEyePos());
        double d = to.length();
        Vec3d pull = to.normalize().multiply(Math.min(3.0, 0.9 + d * 0.09)).add(0, 0.35, 0);
        p.setVelocity(p.getVelocity().multiply(0.3).add(pull));
        p.velocityModified = true;
        p.fallDistance = 0;
        p.getItemCooldownManager().set(this, 12);
        world.playSound(null, p.getBlockPos(), SoundEvents.ITEM_CROSSBOW_SHOOT, SoundCategory.PLAYERS, 0.8f, 1.6f);
        if (world instanceof ServerWorld sw) {
            int n = (int) Math.min(40, d * 2);
            for (int i = 0; i < n; i++) {
                Vec3d at = p.getEyePos().add(to.multiply(i / (double) n));
                sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            st.damage(1, p, hand == Hand.MAIN_HAND ? net.minecraft.entity.EquipmentSlot.MAINHAND : net.minecraft.entity.EquipmentSlot.OFFHAND);
        }
        return TypedActionResult.success(st, world.isClient);
    }
}
