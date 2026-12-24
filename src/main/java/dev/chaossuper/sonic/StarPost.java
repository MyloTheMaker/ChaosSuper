package dev.chaossuper.sonic;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A star post: run past it and it lights up and spins, and you'll respawn there. */
public class StarPost extends Block {
    public static final BooleanProperty LIT = Properties.LIT;
    private static final VoxelShape SHAPE = Block.createCuboidShape(6, 0, 6, 10, 16, 10);

    public StarPost(Settings s) {
        super(s);
        setDefaultState(getDefaultState().with(LIT, false));
    }

    @Override protected MapCodec<? extends Block> getCodec() { return createCodec(StarPost::new); }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> b) {
        b.add(LIT);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return net.minecraft.util.shape.VoxelShapes.empty();
    }

    @Override
    protected void onEntityCollision(BlockState state, World w, BlockPos pos, Entity e) {
        if (!(e instanceof ServerPlayerEntity p) || p.isSpectator()) return;
        if (pos.equals(p.getSpawnPointPosition()) && w.getRegistryKey() == p.getSpawnPointDimension()) return;
        p.setSpawnPoint(w.getRegistryKey(), pos, p.getYaw(), true, false);
        if (!state.get(LIT)) w.setBlockState(pos, state.with(LIT, true));
        ((ServerWorld) w).spawnParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20, 0.2, 0.2, 0.2, 0.08);
        w.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 1f, 1.4f);
        w.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.PLAYERS, 0.8f, 2f);
        p.sendMessage(Text.literal("Star post: checkpoint set").withColor(0x5AB4FF), true);
    }
}
