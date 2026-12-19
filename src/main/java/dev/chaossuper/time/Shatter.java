package dev.chaossuper.time;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The Shattered Present: a Chaos Control gone wrong broke the world apart. The land floats in islands over a deep
 * chasm (everything from a dozen or so blocks under the surface down about 48 more is gone), some chunks have fallen
 * away entirely, and the water spilled out.
 */
final class Shatter {
    private Shatter() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void grow(ServerWorld w, WorldChunk chunk) {
        Random r = Random.create(chunk.getPos().toLong() * 79 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        boolean gone = r.nextInt(100) < 18; // a chunk-sized hole in the world
        int depth = 8 + r.nextInt(14);
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                // ragged island undersides: deeper near the middle of the chunk
                int edge = Math.min(Math.min(lx, 15 - lx), Math.min(lz, 15 - lz));
                int cut = gone ? top + 1 : top - depth - edge + r.nextInt(3);
                int floor = Math.max(w.getBottomY() + 1, (gone ? top - 60 : cut - 48));
                for (int y = floor; y <= top; y++) {
                    m.set(bx + lx, y, bz + lz);
                    var s = chunk.getBlockState(m);
                    if (s.isAir()) continue;
                    if (y < cut || s.isOf(Blocks.WATER) || s.isOf(Blocks.LAVA) || s.isOf(Blocks.KELP) || s.isOf(Blocks.KELP_PLANT)
                        || s.isOf(Blocks.SEAGRASS) || s.isOf(Blocks.TALL_SEAGRASS)) {
                        w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS);
                    }
                }
            }
        }
    }
}
