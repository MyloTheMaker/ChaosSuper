package dev.chaossuper.time;

import dev.chaossuper.artifact.MetalMassBlock;
import dev.chaossuper.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/** The Metal Future: the Metal Virus won. Everything living (and most of what was built) is metal, and towers of it rise everywhere. */
final class MetalFuture {
    private MetalFuture() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    /** A block from the Present, as it stands in the Metal Future. */
    static BlockState weather(BlockState s) {
        BlockState m = MetalMassBlock.metalOf(s);
        return m != null ? m : s;
    }

    static void grow(ServerWorld w, WorldChunk chunk) {
        Random r = Random.create(chunk.getPos().toLong() * 53 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
            for (int y = top; y > top - 14 && y > w.getBottomY(); y--) {
                m.set(bx + lx, y, bz + lz);
                BlockState s = chunk.getBlockState(m);
                if (s.isAir()) continue;
                BlockState to = MetalMassBlock.metalOf(s);
                if (to == null && y >= top - 2 && (s.isOf(Blocks.STONE) || s.isOf(Blocks.SAND) || s.isOf(Blocks.GRAVEL) || s.isIn(BlockTags.BASE_STONE_OVERWORLD)))
                    to = r.nextInt(3) == 0 ? ModBlocks.METAL_BRICKS.getDefaultState() : ModBlocks.METAL_DIRT.getDefaultState();
                if (to != null) w.setBlockState(m, to, FLAGS);
            }
        }
        // the virus built: walls, pillars and towers of metal
        int builds = r.nextInt(3);
        for (int i = 0; i < builds; i++) {
            int cx = bx + 2 + r.nextInt(12), cz = bz + 2 + r.nextInt(12), base = w.getTopY(Heightmap.Type.MOTION_BLOCKING, cx, cz);
            BlockState brick = ModBlocks.METAL_BRICKS.getDefaultState(), plate = ModBlocks.METAL_PLATING.getDefaultState();
            if (r.nextInt(3) == 0) {
                int h = 10 + r.nextInt(20); // tower
                for (int y = 0; y < h; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                    if (y < h - 3 || (x == 0 && z == 0)) w.setBlockState(m.set(cx + x, base + y, cz + z), y % 6 == 5 ? plate : brick, FLAGS);
            } else {
                int h = 3 + r.nextInt(8);
                for (int y = 0; y < h; y++) w.setBlockState(m.set(cx, base + y, cz), y == h - 1 ? plate : brick, FLAGS);
            }
        }
    }
}
