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

/** The Volcanic Past: the world on fire. Ash and basalt ground, magma cracks, lava pools and the odd smoking cone. */
final class Volcanic {
    private Volcanic() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void grow(ServerWorld w, WorldChunk chunk) {
        Random r = Random.create(chunk.getPos().toLong() * 61 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                for (int y = top; y > top - 10 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isAir()) continue;
                    if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.TALL_GRASS)
                        || s.isOf(Blocks.FERN) || s.isOf(Blocks.SNOW) || s.isOf(Blocks.VINE)) {
                        w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS);
                    } else if (s.isIn(BlockTags.LOGS)) {
                        w.setBlockState(m, Blocks.BASALT.getDefaultState(), FLAGS); // petrified trunks
                    } else if (s.isOf(Blocks.WATER)) {
                        w.setBlockState(m, r.nextInt(3) == 0 ? Blocks.MAGMA_BLOCK.getDefaultState() : Blocks.OBSIDIAN.getDefaultState(), FLAGS);
                    } else if (y >= top - 3 && (s.isIn(BlockTags.DIRT) || s.isOf(Blocks.SAND) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.STONE)
                        || s.isOf(Blocks.SNOW_BLOCK) || s.isOf(Blocks.RED_SAND) || s.isIn(BlockTags.TERRACOTTA))) {
                        int roll = r.nextInt(100);
                        BlockState g = roll < 45 ? Blocks.BLACKSTONE.getDefaultState() : roll < 75 ? Blocks.BASALT.getDefaultState()
                            : roll < 88 ? Blocks.TUFF.getDefaultState() : roll < 96 ? Blocks.MAGMA_BLOCK.getDefaultState() : Blocks.COAL_ORE.getDefaultState();
                        w.setBlockState(m, g, FLAGS);
                    }
                }
            }
        }
        // a lava pool now and then (kept inside the chunk)
        if (r.nextInt(100) < 25) {
            int cx = bx + 4 + r.nextInt(8), cz = bz + 4 + r.nextInt(8), rad = 2 + r.nextInt(2);
            int y = w.getTopY(Heightmap.Type.OCEAN_FLOOR, cx, cz) - 1;
            for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) {
                if (x * x + z * z > rad * rad) continue;
                w.setBlockState(m.set(cx + x, y, cz + z), Blocks.LAVA.getDefaultState(), Block.NOTIFY_LISTENERS);
                w.setBlockState(m.set(cx + x, y - 1, cz + z), Blocks.BLACKSTONE.getDefaultState(), FLAGS);
            }
        }
        // a small smoking cone, rarely
        if (r.nextInt(100) < 6) {
            int cx = bx + 8, cz = bz + 8, base = w.getTopY(Heightmap.Type.OCEAN_FLOOR, cx, cz);
            int h = 6 + r.nextInt(5);
            for (int y = 0; y < h; y++) {
                int rad = Math.max(1, (h - y) * 6 / h);
                for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) {
                    int d2 = x * x + z * z;
                    if (d2 > rad * rad) continue;
                    BlockState s = d2 <= 1 && y > 1 ? Blocks.LAVA.getDefaultState() : (r.nextInt(5) == 0 ? Blocks.MAGMA_BLOCK : Blocks.BASALT).getDefaultState();
                    w.setBlockState(m.set(cx + x, base + y, cz + z), s, d2 <= 1 ? Block.NOTIFY_LISTENERS : FLAGS);
                }
            }
            w.setBlockState(m.set(cx, base + h, cz), Blocks.CAMPFIRE.getDefaultState(), FLAGS); // smoke rising from the crater
        }
    }
}
