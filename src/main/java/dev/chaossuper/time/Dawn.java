package dev.chaossuper.time;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/** The Dawn of Time: the world just cooled. No life at all; bare stone and basalt, seas of magma under a black sky. */
final class Dawn {
    private Dawn() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void grow(ServerWorld w, WorldChunk chunk) {
        Random r = Random.create(chunk.getPos().toLong() * 73 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                for (int y = top; y > top - 16 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isAir()) continue;
                    if (s.isOf(Blocks.WATER) || s.isOf(Blocks.KELP) || s.isOf(Blocks.KELP_PLANT) || s.isOf(Blocks.SEAGRASS) || s.isOf(Blocks.TALL_SEAGRASS)) {
                        w.setBlockState(m, y == top || r.nextInt(3) == 0 ? Blocks.MAGMA_BLOCK.getDefaultState() : Blocks.BLACKSTONE.getDefaultState(), FLAGS);
                    } else if (s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS) || s.isReplaceable() || s.isIn(BlockTags.SAPLINGS)) {
                        w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS); // nothing has grown yet
                    } else if (y >= top - 4 && (s.isIn(BlockTags.DIRT) || s.isOf(Blocks.SAND) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.SNOW_BLOCK)
                        || s.isOf(Blocks.SANDSTONE) || s.isOf(Blocks.CLAY) || s.isOf(Blocks.ICE) || s.isOf(Blocks.PACKED_ICE))) {
                        int roll = r.nextInt(100);
                        w.setBlockState(m, (roll < 50 ? Blocks.STONE : roll < 75 ? Blocks.BASALT : roll < 92 ? Blocks.DEEPSLATE : Blocks.TUFF).getDefaultState(), FLAGS);
                    }
                }
            }
        }
    }
}
