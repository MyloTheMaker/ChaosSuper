package dev.chaossuper.sonic;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** A pinball bumper: touch it and you're flung away from it with a "boing". */
public class BumperBlock extends Block {
    public BumperBlock(Settings settings) {
        super(settings);
    }

    private static void bump(World world, BlockPos pos, Entity e) {
        if (!(e instanceof LivingEntity) || e.isSneaking()) return;
        Vec3d away = e.getBoundingBox().getCenter().subtract(pos.toCenterPos());
        if (away.lengthSquared() < 1e-4) away = new Vec3d(0, 1, 0);
        away = away.normalize().multiply(1.3);
        e.setVelocity(away.x, Math.max(0.45, away.y), away.z);
        e.velocityModified = true;
        e.fallDistance = 0;
        if (world instanceof ServerWorld w) {
            w.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.BLOCKS, 0.8f, 1.9f);
            w.playSound(null, pos, SoundEvents.ENTITY_SLIME_JUMP, SoundCategory.BLOCKS, 0.7f, 1.4f);
            w.spawnParticles(ParticleTypes.CRIT, e.getX(), e.getBodyY(0.5), e.getZ(), 10, 0.3, 0.3, 0.3, 0.3);
        }
    }

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        bump(world, pos, entity);
        super.onSteppedOn(world, pos, state, entity);
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        bump(world, pos, entity);
    }

    @Override
    protected net.minecraft.util.shape.VoxelShape getCollisionShape(BlockState state, net.minecraft.world.BlockView world, BlockPos pos,
                                                                  net.minecraft.block.ShapeContext context) {
        // slightly smaller than a full block, so walking into a side touches it
        return Block.createCuboidShape(0.5, 0, 0.5, 15.5, 15.5, 15.5);
    }
}
