package dev.chaossuper.time;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.VineBlock;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;

/**
 * The Good Future: nature took everything back. Ground turns to grass and moss, stone goes mossy, walls are hung with
 * vines, ruins are swallowed by leaves, and jungle trees grow wherever there's room.
 */
final class Overgrowth {
    private Overgrowth() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void grow(ServerWorld w, WorldChunk chunk, boolean ruins) {
        Random r = Random.create(chunk.getPos().toLong() * 47 + w.getSeed());
        if (ruins && r.nextInt(100) < 35) FutureWorld.ruin(w, chunk, r); // fewer ruins, and they're about to vanish under green
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                for (int y = top; y > top - 16 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isAir()) continue;
                    BlockState above = chunk.getBlockState(m.up());
                    boolean open = above.isAir() || above.isReplaceable();
                    BlockState g = weather(s, r);
                    if (open && g != null && g != s) w.setBlockState(m, g, FLAGS);
                    if (open && y == top) {
                        // bare ground greens over
                        if (s.isOf(Blocks.SAND) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.COARSE_DIRT) || s.isOf(Blocks.RED_SAND)) {
                            w.setBlockState(m, r.nextInt(4) == 0 ? Blocks.MOSS_BLOCK.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState(), FLAGS);
                        } else if (s.isOf(Blocks.STONE) || s.isOf(Blocks.COBBLESTONE) || s.isOf(Blocks.ANDESITE) || s.isOf(Blocks.DIORITE)
                            || s.isOf(Blocks.GRANITE) || s.isIn(BlockTags.STONE_BRICKS)) {
                            if (r.nextInt(3) == 0) w.setBlockState(m, Blocks.MOSS_BLOCK.getDefaultState(), FLAGS);
                        } else if (s.isOpaqueFullCube(w, m) && !s.isOf(Blocks.GRASS_BLOCK) && !s.isOf(Blocks.MOSS_BLOCK) && !s.isIn(BlockTags.LEAVES)
                            && r.nextInt(3) == 0) {
                            // the tops of buildings sprout leaves
                            w.setBlockState(m.up(), Blocks.JUNGLE_LEAVES.getDefaultState().with(Properties.PERSISTENT, true), FLAGS);
                        }
                        BlockState now = chunk.getBlockState(m);
                        if ((now.isOf(Blocks.GRASS_BLOCK) || now.isOf(Blocks.MOSS_BLOCK)) && above.isAir()) {
                            int roll = r.nextInt(100);
                            if (roll < 30) w.setBlockState(m.up(), Blocks.SHORT_GRASS.getDefaultState(), FLAGS);
                            else if (roll < 36) w.setBlockState(m.up(), Blocks.FERN.getDefaultState(), FLAGS);
                            else if (roll < 38) w.setBlockState(m.up(), r.nextBoolean() ? Blocks.POPPY.getDefaultState() : Blocks.BLUE_ORCHID.getDefaultState(), FLAGS);
                        }
                    }
                }
                // vines hang down any wall facing open air (keeping inside this chunk)
                if (lx == 0 || lx == 15 || lz == 0 || lz == 15) continue;
                for (int y = top + 1; y > top - 12 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    if (!chunk.getBlockState(m).isAir() || r.nextInt(5) != 0) continue;
                    for (Direction d : Direction.Type.HORIZONTAL) {
                        BlockPos wall = m.offset(d);
                        BlockState ws = chunk.getBlockState(wall);
                        if (!ws.isSideSolidFullSquare(w, wall, d.getOpposite()) || ws.isIn(BlockTags.LEAVES)) continue;
                        BlockState vine = Blocks.VINE.getDefaultState().with(VineBlock.getFacingProperty(d), true);
                        int len = 1 + r.nextInt(5);
                        for (int k = 0; k < len && m.getY() - k > w.getBottomY(); k++) {
                            BlockPos at = m.down(k);
                            if (!chunk.getBlockState(at).isAir()) break;
                            w.setBlockState(at, vine, FLAGS);
                        }
                        break;
                    }
                }
            }
        }
        // a jungle tree or two where there's room (centred, so they stay inside this chunk)
        var trees = w.getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE);
        for (int i = 0; i < 2; i++) {
            if (r.nextInt(100) >= 45) continue;
            int x = bx + 5 + r.nextInt(6), z = bz + 5 + r.nextInt(6);
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, y, z);
            BlockState ground = w.getBlockState(at.down());
            if (!(ground.isOf(Blocks.GRASS_BLOCK) || ground.isOf(Blocks.MOSS_BLOCK) || ground.isIn(BlockTags.DIRT))) continue;
            trees.getEntry(TreeConfiguredFeatures.JUNGLE_TREE).ifPresent(f -> f.value().generate(w, w.getChunkManager().getChunkGenerator(), r, at));
        }
    }

    /** Builds copied into an alternate Present as they are (capsules and machines arrive on their own). */
    static BlockState travels(BlockState s) {
        if (s.isOf(dev.chaossuper.block.ModBlocks.TIME_CAPSULE) || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING)
            || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING_DOOR) || s.isOf(dev.chaossuper.block.ModBlocks.TIME_CORE)) return null;
        return s;
    }

    /** What the years did to a block in the Good Future (null: it's gone; capsules and machines arrive on their own). */
    static BlockState weather(BlockState s, Random r) {
        if (s.isOf(dev.chaossuper.block.ModBlocks.TIME_CAPSULE) || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING)
            || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING_DOOR) || s.isOf(dev.chaossuper.block.ModBlocks.TIME_CORE)) return null;
        if (s.isOf(Blocks.COBBLESTONE)) return Blocks.MOSSY_COBBLESTONE.getDefaultState();
        if (s.isOf(Blocks.STONE_BRICKS)) return Blocks.MOSSY_STONE_BRICKS.getDefaultState();
        if (s.isOf(Blocks.COBBLESTONE_WALL)) return Blocks.MOSSY_COBBLESTONE_WALL.getDefaultState();
        if (s.isOf(Blocks.STONE_BRICK_WALL)) return Blocks.MOSSY_STONE_BRICK_WALL.getDefaultState();
        if (s.isOf(Blocks.DIRT) || s.isOf(Blocks.COARSE_DIRT) || s.isOf(Blocks.FARMLAND)) return Blocks.GRASS_BLOCK.getDefaultState();
        if (s.isOf(Blocks.DEAD_BUSH)) return Blocks.FERN.getDefaultState();
        if ((s.isIn(BlockTags.IMPERMEABLE) || s.isOf(Blocks.GLASS_PANE)) && r.nextInt(3) == 0) return Blocks.AIR.getDefaultState(); // roots cracked it
        if (s.isOf(Blocks.TORCH) || s.isOf(Blocks.WALL_TORCH)) return Blocks.AIR.getDefaultState();
        if (net.minecraft.block.Oxidizable.getIncreasedOxidationBlock(s.getBlock()).isPresent()) {
            Block o = s.getBlock();
            for (var n = net.minecraft.block.Oxidizable.getIncreasedOxidationBlock(o); n.isPresent(); n = net.minecraft.block.Oxidizable.getIncreasedOxidationBlock(o)) o = n.get();
            return o.getStateWithProperties(s);
        }
        return s;
    }
}
