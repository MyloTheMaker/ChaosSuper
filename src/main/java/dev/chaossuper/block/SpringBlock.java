package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A Sonic spring: land on it (or walk onto it) and you're flung straight up. */
public class SpringBlock extends Block {
    private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 1, 15, 9, 15);
    private final double power;

    public SpringBlock(double power, Settings settings) {
        super(settings);
        this.power = power;
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return createCodec(s -> new SpringBlock(1.35, s));
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    public void onLandedUpon(World world, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        entity.handleFallDamage(fallDistance, 0.0F, world.getDamageSources().fall());
    }

    @Override
    public void onEntityLand(BlockView world, Entity entity) {
        bounce(entity);
    }

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        if (entity.isOnGround() && !entity.bypassesSteppingEffects()) bounce(entity);
        super.onSteppedOn(world, pos, state, entity);
    }

    private void bounce(Entity entity) {
        Vec3d v = entity.getVelocity();
        // velocity is in the entity's own frame (Gravity Changer), so "up" is already away from the core
        if (false) {
            var field = dev.chaossuper.space.GravityCore.fieldAt(entity.getWorld(), entity.getBoundingBox().getCenter());
            // on a planet, "up" is away from the core
            Vec3d up = field.accel().normalize().multiply(-1);
            if (v.dotProduct(up) > power * 0.5) return;
            entity.setVelocity(v.subtract(up.multiply(v.dotProduct(up))).add(up.multiply(power)));
        } else {
            if (v.y > power * 0.5) return;
            entity.setVelocity(v.x, power, v.z);
        }
        entity.fallDistance = 0;
        if (entity instanceof LivingEntity) entity.velocityModified = true;
        World w = entity.getWorld();
        if (!w.isClient) dev.chaossuper.sonic.Sfx.play(w, null, entity.getX(), entity.getY(), entity.getZ(), "spring", SoundCategory.BLOCKS, 0.7f, 1.6f);
    }
}
