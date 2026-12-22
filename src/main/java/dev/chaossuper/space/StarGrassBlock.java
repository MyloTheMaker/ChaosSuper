package dev.chaossuper.space;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * Star Grass: grass whose top can face any way. It grows on whichever side is "up" where it sits (away from a
 * Gravity Core's pull, or the side you placed it on), and spreads over nearby dirt the same way.
 */
public class StarGrassBlock extends Block {
    public static final DirectionProperty FACING = Properties.FACING;

    public StarGrassBlock(Settings s) {
        super(s);
        setDefaultState(getDefaultState().with(FACING, Direction.UP));
    }

    @Override protected MapCodec<? extends Block> getCodec() { return createCodec(StarGrassBlock::new); }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(FACING); }

    /** "Up" at a spot: away from the field's pull if there is one. */
    public static Direction upAt(World w, BlockPos pos, Direction fallback) {
        var f = GravityCore.fieldAt(w, Vec3d.ofCenter(pos));
        if (f == null || f.accel().lengthSquared() < 1e-8) return fallback;
        Vec3d up = f.accel().multiply(-1);
        return Direction.getFacing(up.x, up.y, up.z);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, upAt(ctx.getWorld(), ctx.getBlockPos(), ctx.getSide()));
    }

    private static boolean covered(World w, BlockPos pos, Direction up) {
        BlockPos a = pos.offset(up);
        BlockState s = w.getBlockState(a);
        return s.isOpaqueFullCube(w, a);
    }

    @Override
    protected void randomTick(BlockState state, ServerWorld w, BlockPos pos, Random r) {
        Direction up = state.get(FACING);
        if (covered(w, pos, up)) {
            w.setBlockState(pos, Blocks.DIRT.getDefaultState());
            return;
        }
        for (int i = 0; i < 4; i++) {
            BlockPos q = pos.add(r.nextInt(3) - 1, r.nextInt(3) - 1, r.nextInt(3) - 1);
            if (!w.getBlockState(q).isOf(Blocks.DIRT)) continue;
            Direction qUp = upAt(w, q, up);
            if (!covered(w, q, qUp) && w.getBlockState(q.offset(qUp)).isAir())
                w.setBlockState(q, getDefaultState().with(FACING, qUp));
        }
    }

    @Override protected boolean hasRandomTicks(BlockState state) { return true; }
}
