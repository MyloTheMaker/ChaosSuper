package dev.chaossuper.time;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;

/** Extra shapes a branch can take as it's copied: base templates and themed landscapes. */
final class Templates {
    private Templates() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private interface Surface {
        /** What a surface block becomes (null: unchanged). y = how deep under the top. */
        BlockState swap(BlockState s, int depth, Random r);
    }

    private static void surface(ServerWorld w, WorldChunk c, long salt, int depth, Surface f) {
        Random r = Random.create(c.getPos().toLong() * salt + w.getSeed());
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int top = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
            for (int y = top; y > top - depth && y > w.getBottomY(); y--) {
                m.set(bx + lx, y, bz + lz);
                BlockState s = c.getBlockState(m);
                if (s.isAir()) continue;
                BlockState n = f.swap(s, top - y, r);
                if (n != null && n != s) w.setBlockState(m, n, FLAGS);
            }
        }
    }

    /** Nether-touched: crimson and warped ground, nether wart and blackstone, lava where the water was. */
    static void nether(ServerWorld w, WorldChunk c) {
        surface(w, c, 83, 10, (s, d, r) -> {
            if (s.isOf(Blocks.GRASS_BLOCK)) return r.nextBoolean() ? Blocks.CRIMSON_NYLIUM.getDefaultState() : Blocks.WARPED_NYLIUM.getDefaultState();
            if (s.isIn(BlockTags.DIRT) || s.isOf(Blocks.SAND) || s.isOf(Blocks.GRAVEL)) return d < 4 ? Blocks.NETHERRACK.getDefaultState() : null;
            if (s.isOf(Blocks.STONE)) return r.nextInt(4) == 0 ? Blocks.BLACKSTONE.getDefaultState() : Blocks.NETHERRACK.getDefaultState();
            if (s.isIn(BlockTags.LOGS)) return r.nextBoolean() ? Blocks.CRIMSON_STEM.getDefaultState() : Blocks.WARPED_STEM.getDefaultState();
            if (s.isIn(BlockTags.LEAVES)) return r.nextBoolean() ? Blocks.NETHER_WART_BLOCK.getDefaultState() : Blocks.WARPED_WART_BLOCK.getDefaultState();
            if (s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.FERN)) return r.nextBoolean() ? Blocks.CRIMSON_ROOTS.getDefaultState() : Blocks.WARPED_ROOTS.getDefaultState();
            if (s.isOf(Blocks.WATER) && d < 3) return Blocks.MAGMA_BLOCK.getDefaultState();
            return null;
        });
    }

    /** Mushroom fields: mycelium everywhere, mushrooms instead of flowers, and the odd giant mushroom. */
    static void mushroom(ServerWorld w, WorldChunk c) {
        surface(w, c, 89, 6, (s, d, r) -> {
            if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.PODZOL)) return Blocks.MYCELIUM.getDefaultState();
            if (s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.FERN)) {
                return r.nextInt(3) == 0 ? (r.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).getDefaultState() : Blocks.AIR.getDefaultState();
            }
            return null;
        });
        Random r = Random.create(c.getPos().toLong() * 97 + w.getSeed());
        if (r.nextInt(3) == 0) tree(w, c, r, r.nextBoolean() ? TreeConfiguredFeatures.HUGE_RED_MUSHROOM : TreeConfiguredFeatures.HUGE_BROWN_MUSHROOM);
    }

    /** Cherry grove: pink leaves, petals on the grass, and cherry trees. */
    static void cherry(ServerWorld w, WorldChunk c) {
        surface(w, c, 101, 8, (s, d, r) -> {
            if (s.isIn(BlockTags.LEAVES)) return Blocks.CHERRY_LEAVES.getDefaultState().with(Properties.PERSISTENT, true);
            if (s.isIn(BlockTags.LOGS)) return Blocks.CHERRY_LOG.getDefaultState();
            if (s.isOf(Blocks.SHORT_GRASS) || s.isIn(BlockTags.FLOWERS)) {
                return Blocks.PINK_PETALS.getDefaultState().with(Properties.FLOWER_AMOUNT, 1 + r.nextInt(4));
            }
            return null;
        });
        Random r = Random.create(c.getPos().toLong() * 103 + w.getSeed());
        if (r.nextInt(2) == 0) tree(w, c, r, TreeConfiguredFeatures.CHERRY);
    }

    private static void tree(ServerWorld w, WorldChunk c, Random r, net.minecraft.registry.RegistryKey<net.minecraft.world.gen.feature.ConfiguredFeature<?, ?>> key) {
        int x = c.getPos().getStartX() + 5 + r.nextInt(6), z = c.getPos().getStartZ() + 5 + r.nextInt(6);
        BlockPos at = new BlockPos(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        w.getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE).getEntry(key)
            .ifPresent(f -> f.value().generate(w, w.getChunkManager().getChunkGenerator(), r, at));
    }

    /** Flat build plot: everything above the branch point is cleared, the ground levelled to a lawn just under it. */
    static void flat(ServerWorld w, WorldChunk c, int level) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int ground = level - 1;
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int top = Math.max(c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz), ground);
            for (int y = top; y >= ground - 4 && y > w.getBottomY(); y--) {
                m.set(bx + lx, y, bz + lz);
                BlockState want = y > ground ? Blocks.AIR.getDefaultState() : y == ground ? Blocks.GRASS_BLOCK.getDefaultState()
                    : Blocks.DIRT.getDefaultState();
                if (c.getBlockState(m) != want) w.setBlockState(m, want, FLAGS);
            }
        }
    }

    /** Void pocket: nothing but sky above and a deep drop below (48 blocks cleared), with a stone platform at the split. */
    static void voidPocket(ServerWorld w, WorldChunk c, BlockPos at) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int top = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
            for (int y = top; y > Math.max(w.getBottomY(), at.getY() - 48); y--) {
                m.set(bx + lx, y, bz + lz);
                if (!c.getBlockState(m).isAir()) w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS);
            }
        }
        // the platform: 9x9 of polished stone around the branch point
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int x = at.getX() + dx, z = at.getZ() + dz;
            if (x >> 4 != c.getPos().x || z >> 4 != c.getPos().z) continue;
            w.setBlockState(m.set(x, at.getY() - 1, z), Blocks.POLISHED_ANDESITE.getDefaultState(), FLAGS);
        }
    }
}
