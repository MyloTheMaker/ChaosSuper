package dev.chaossuper.level;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * The end-of-act capsule: use it to pop it open, freeing a few animals (and finishing your act, like a Goal Sign).
 * It closes again after 30 seconds.
 */
public class PrisonCapsule extends Block {
    public static final BooleanProperty OPEN = BooleanProperty.of("open");
    private static final EntityType<?>[] ANIMALS = {EntityType.RABBIT, EntityType.CHICKEN, EntityType.PIG, EntityType.SHEEP, EntityType.FOX,
        EntityType.PARROT, EntityType.FROG, EntityType.ARMADILLO};

    public PrisonCapsule(Settings s) {
        super(s);
        setDefaultState(getStateManager().getDefaultState().with(OPEN, false));
    }

    @Override protected MapCodec<? extends Block> getCodec() { return createCodec(PrisonCapsule::new); }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(OPEN); }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (state.get(OPEN)) return ActionResult.PASS;
        if (!(world instanceof ServerWorld sw)) return ActionResult.SUCCESS;
        sw.setBlockState(pos, state.with(OPEN, true));
        sw.scheduleBlockTick(pos, this, 600);
        int n = 3 + sw.random.nextInt(3);
        for (int i = 0; i < n; i++) {
            var e = ANIMALS[sw.random.nextInt(ANIMALS.length)].create(sw);
            if (e == null) continue;
            e.refreshPositionAndAngles(pos.getX() + 0.5 + sw.random.nextGaussian() * 0.3, pos.getY() + 1, pos.getZ() + 0.5 + sw.random.nextGaussian() * 0.3,
                sw.random.nextFloat() * 360, 0);
            e.setVelocity(sw.random.nextGaussian() * 0.25, 0.5, sw.random.nextGaussian() * 0.25);
            sw.spawnEntity(e);
        }
        sw.spawnParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 12, 0.6, 0.4, 0.6, 0);
        sw.spawnParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 40, 0.3, 0.3, 0.3, 0.2);
        sw.playSound(null, pos, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.BLOCKS, 1f, 1f);
        sw.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS, 1f, 0.7f);
        if (player instanceof ServerPlayerEntity sp) Acts.finish(sp, pos);
        return ActionResult.SUCCESS;
    }

    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (state.get(OPEN)) world.setBlockState(pos, state.with(OPEN, false));
    }
}
