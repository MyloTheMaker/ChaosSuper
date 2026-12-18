package dev.chaossuper.time;

import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The Crystal Future: so much Chaos energy was used that it crystallised over the world. The ground is crusted with
 * amethyst and calcite, leaves turned to glass, and glowing crystals grow everywhere.
 */
final class Crystal {
    private Crystal() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void grow(ServerWorld w, WorldChunk chunk) {
        Random r = Random.create(chunk.getPos().toLong() * 71 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                for (int y = top; y > top - 12 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isAir()) continue;
                    if (s.isIn(BlockTags.LEAVES)) w.setBlockState(m, (r.nextBoolean() ? Blocks.PURPLE_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS).getDefaultState(), FLAGS);
                    else if (s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.TALL_GRASS) || s.isOf(Blocks.FERN)) {
                        w.setBlockState(m, r.nextInt(4) == 0 ? Blocks.SMALL_AMETHYST_BUD.getDefaultState() : Blocks.AIR.getDefaultState(), FLAGS);
                    } else if (y >= top - 2 && (s.isIn(BlockTags.DIRT) || s.isOf(Blocks.SAND) || s.isOf(Blocks.STONE) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.SNOW_BLOCK))) {
                        int roll = r.nextInt(100);
                        w.setBlockState(m, (roll < 35 ? Blocks.AMETHYST_BLOCK : roll < 65 ? Blocks.CALCITE : roll < 80 ? Blocks.SMOOTH_BASALT : Blocks.PURPUR_BLOCK)
                            .getDefaultState(), FLAGS);
                    }
                }
                // crystals sprout on top
                int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx + lx, bz + lz);
                m.set(bx + lx, y, bz + lz);
                if (r.nextInt(7) == 0 && w.getBlockState(m).isAir() && w.getBlockState(m.down()).isSideSolidFullSquare(w, m.down(), Direction.UP)) {
                    Block bud = r.nextInt(4) == 0 ? Blocks.AMETHYST_CLUSTER : r.nextBoolean() ? Blocks.LARGE_AMETHYST_BUD : Blocks.MEDIUM_AMETHYST_BUD;
                    w.setBlockState(m, bud.getDefaultState().with(AmethystClusterBlock.FACING, Direction.UP), FLAGS);
                }
            }
        }
        // a towering crystal spire, sometimes
        if (r.nextInt(100) < 15) {
            int cx = bx + 6 + r.nextInt(4), cz = bz + 6 + r.nextInt(4), base = w.getTopY(Heightmap.Type.MOTION_BLOCKING, cx, cz);
            int h = 8 + r.nextInt(14);
            for (int y = 0; y < h; y++) {
                int rad = y < h / 3 ? 1 : 0;
                for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) {
                    w.setBlockState(m.set(cx + x, base + y, cz + z), (y % 5 == 4 ? Blocks.SEA_LANTERN : Blocks.AMETHYST_BLOCK).getDefaultState(), FLAGS);
                }
            }
            w.setBlockState(m.set(cx, base + h, cz), Blocks.AMETHYST_CLUSTER.getDefaultState().with(AmethystClusterBlock.FACING, Direction.UP), FLAGS);
        }
    }

    /** Builds turned to crystal and glass (null: not copied). */
    static BlockState weather(BlockState s, Random r) {
        if (s.isOf(dev.chaossuper.block.ModBlocks.TIME_CAPSULE) || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING)
            || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING_DOOR) || s.isOf(dev.chaossuper.block.ModBlocks.TIME_CORE)) return null;
        if (s.isOf(Blocks.GLASS)) return Blocks.PURPLE_STAINED_GLASS.getDefaultState();
        if (s.isIn(BlockTags.LEAVES)) return Blocks.MAGENTA_STAINED_GLASS.getDefaultState();
        if (s.isOf(Blocks.COBBLESTONE) || s.isOf(Blocks.STONE)) return r.nextInt(4) == 0 ? Blocks.AMETHYST_BLOCK.getDefaultState() : s;
        if (s.isOf(Blocks.TORCH) || s.isOf(Blocks.WALL_TORCH)) return Blocks.AIR.getDefaultState();
        return s;
    }
}
