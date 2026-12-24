package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A floating, spinning ring for building levels: run through it to collect it. (Creative players don't pick them up.) */
public class RingPickupBlock extends BlockWithEntity {
    public static final MapCodec<RingPickupBlock> CODEC = createCodec(RingPickupBlock::new);
    private static final VoxelShape SHAPE = Block.createCuboidShape(4, 4, 4, 12, 12, 12);

    public RingPickupBlock(Settings settings) {
        super(settings);
    }

    /** Collected rings come back after a minute (so levels can be played again). */
    private record Respawn(net.minecraft.registry.RegistryKey<World> dim, BlockPos pos, long at) {}
    private static final java.util.List<Respawn> RESPAWN = new java.util.ArrayList<>();

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (RESPAWN.isEmpty() || s.getTicks() % 20 != 0) return;
            RESPAWN.removeIf(r -> {
                ServerWorld w = s.getWorld(r.dim());
                if (w == null) return true;
                if (w.getTime() < r.at()) return false;
                if (w.isChunkLoaded(r.pos()) && w.getBlockState(r.pos()).isAir()) w.setBlockState(r.pos(), ModBlocks.RING_PICKUP.getDefaultState());
                return true;
            });
        });
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new RingPickupBlockEntity(pos, state);
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return VoxelShapes.empty();
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        if (world.isClient || !(entity instanceof PlayerEntity p) || p.isCreative() || p.isSpectator()) return;
        ItemStack ring = new ItemStack(ModItems.RING);
        if (!p.giveItemStack(ring)) p.dropItem(ring, false);
        world.removeBlock(pos, false);
        RESPAWN.add(new Respawn(world.getRegistryKey(), pos.toImmutable(), world.getTime() + 20 * 60));
        ((ServerWorld) world).spawnParticles(ParticleTypes.WAX_OFF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.2);
        world.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 0.6f, 2f);
        if (dev.chaossuper.festive.Festive.season()) world.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.PLAYERS, 0.5f, 1.5f + world.getRandom().nextFloat() * 0.4f);
    }
}
