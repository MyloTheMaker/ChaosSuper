package dev.chaossuper.time;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/** The Frozen Future: an ice age. Seas are solid, everything's buried in snow, trees are frosted skeletons. */
final class Frost {
    private Frost() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void grow(ServerWorld w, WorldChunk chunk, boolean ruins) {
        Random r = Random.create(chunk.getPos().toLong() * 59 + w.getSeed());
        if (ruins && r.nextInt(100) < 25) FutureWorld.ruin(w, chunk, r);
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        // freeze the water solid, all the way down
        var sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].isEmpty() || !sections[i].getBlockStateContainer().hasAny(Frost::wet)) continue;
            int by = chunk.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState s = sections[i].getBlockState(x, y, z);
                if (!wet(s)) continue;
                m.set(bx + x, by + y, bz + z);
                if (s.isOf(Blocks.WATER) || s.isOf(Blocks.BUBBLE_COLUMN)) w.setBlockState(m, (r.nextInt(5) == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).getDefaultState(), FLAGS);
                else if (s.contains(Properties.WATERLOGGED)) w.setBlockState(m, s.with(Properties.WATERLOGGED, false), FLAGS);
                else w.setBlockState(m, Blocks.PACKED_ICE.getDefaultState(), FLAGS); // kelp and seagrass frozen in
            }
        }
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                for (int y = top; y > top - 14 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isAir()) continue;
                    if (s.isIn(BlockTags.LEAVES)) w.setBlockState(m, r.nextInt(3) == 0 ? Blocks.SNOW_BLOCK.getDefaultState() : Blocks.AIR.getDefaultState(), FLAGS);
                    else if (s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.TALL_GRASS) || s.isOf(Blocks.FERN)
                        || s.isOf(Blocks.LARGE_FERN) || s.isIn(BlockTags.SAPLINGS) || s.isOf(Blocks.VINE)) w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS);
                    else if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.SAND) || s.isOf(Blocks.COARSE_DIRT)) {
                        if (y >= top - 1) w.setBlockState(m, Blocks.SNOW_BLOCK.getDefaultState(), FLAGS);
                    }
                }
                // a blanket of snow on whatever's on top
                int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx + lx, bz + lz);
                m.set(bx + lx, y, bz + lz);
                if (w.getBlockState(m).isAir() && w.getBlockState(m.down()).isSideSolidFullSquare(w, m.down(), net.minecraft.util.math.Direction.UP)) {
                    w.setBlockState(m, Blocks.SNOW.getDefaultState().with(Properties.LAYERS, 1 + r.nextInt(4)), FLAGS);
                }
            }
        }
    }

    private static boolean wet(BlockState s) {
        return s.isOf(Blocks.WATER) || s.isOf(Blocks.BUBBLE_COLUMN) || s.isOf(Blocks.KELP) || s.isOf(Blocks.KELP_PLANT) || s.isOf(Blocks.SEAGRASS)
            || s.isOf(Blocks.TALL_SEAGRASS) || s.contains(Properties.WATERLOGGED) && s.get(Properties.WATERLOGGED);
    }

    /** Builds in the Frozen Future (null: not copied). */
    static BlockState weather(BlockState s, Random r) {
        if (s.isOf(dev.chaossuper.block.ModBlocks.TIME_CAPSULE) || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING)
            || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING_DOOR) || s.isOf(dev.chaossuper.block.ModBlocks.TIME_CORE)) return null;
        if (s.isOf(Blocks.WATER)) return Blocks.ICE.getDefaultState();
        if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.SAPLINGS)) return Blocks.AIR.getDefaultState();
        if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.FARMLAND)) return Blocks.SNOW_BLOCK.getDefaultState();
        if (s.isOf(Blocks.TORCH) || s.isOf(Blocks.WALL_TORCH) || s.isOf(Blocks.CAMPFIRE)) return Blocks.AIR.getDefaultState();
        if (s.contains(Properties.WATERLOGGED) && s.get(Properties.WATERLOGGED)) return s.with(Properties.WATERLOGGED, false);
        return s;
    }
}
