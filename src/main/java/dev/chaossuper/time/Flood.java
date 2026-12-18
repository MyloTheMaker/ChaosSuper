package dev.chaossuper.time;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/** The Flooded Future: the ice melted and the sea rose 24 blocks over everything. Only hills and towers break the surface. */
final class Flood {
    private Flood() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static int level(ServerWorld w) {
        return w.getSeaLevel() + 24;
    }

    static void grow(ServerWorld w, WorldChunk chunk) {
        Random r = Random.create(chunk.getPos().toLong() * 67 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ(), sea = level(w);
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int floor = chunk.sampleHeightmap(Heightmap.Type.OCEAN_FLOOR, lx, lz);
                for (int y = floor; y <= sea; y++) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isAir() || s.isReplaceable() && s.getFluidState().isEmpty()) w.setBlockState(m, Blocks.WATER.getDefaultState(), FLAGS);
                    else if (s.contains(Properties.WATERLOGGED) && !s.get(Properties.WATERLOGGED)) w.setBlockState(m, s.with(Properties.WATERLOGGED, true), FLAGS);
                }
                // the drowned land grows a little sea life
                m.set(bx + lx, floor, bz + lz);
                if (floor < sea - 2 && chunk.getBlockState(m).isOf(Blocks.WATER) && r.nextInt(8) == 0) {
                    BlockState below = chunk.getBlockState(m.down());
                    if (below.isSideSolidFullSquare(w, m.down(), net.minecraft.util.math.Direction.UP)) {
                        w.setBlockState(m, r.nextInt(3) == 0 ? Blocks.SEA_PICKLE.getDefaultState() : Blocks.SEAGRASS.getDefaultState(), FLAGS);
                    }
                }
            }
        }
    }

    /** Builds under the risen sea: lights out, everything that can hold water does. */
    static BlockState weather(BlockState s, Random r) {
        if (s.isOf(dev.chaossuper.block.ModBlocks.TIME_CAPSULE) || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING)
            || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING_DOOR) || s.isOf(dev.chaossuper.block.ModBlocks.TIME_CORE)) return null;
        if (s.isOf(Blocks.TORCH) || s.isOf(Blocks.WALL_TORCH) || s.isOf(Blocks.CAMPFIRE)) return Blocks.AIR.getDefaultState();
        if (s.isOf(Blocks.COBBLESTONE)) return Blocks.MOSSY_COBBLESTONE.getDefaultState();
        if (s.isOf(Blocks.STONE_BRICKS)) return Blocks.MOSSY_STONE_BRICKS.getDefaultState();
        return s;
    }
}
