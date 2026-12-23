package dev.chaossuper.multiverse;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/** Shapes each shard's chunks as they first load: neon towers, hedge mazes, island seas and a dried-out wasteland. */
final class ShardBuilder {
    private ShardBuilder() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void build(ServerWorld w, Shatterverse.Shard sh, WorldChunk c) {
        Random r = Random.create(c.getPos().toLong() * 341873128712L + w.getSeed() + sh.ordinal());
        switch (sh) {
            case NEON -> neon(w, c, r);
            case MAZE -> maze(w, c, r);
            case SEA -> sea(w, c, r);
            case BARREN -> barren(w, c, r);
        }
    }

    private static int top(WorldChunk c, int lx, int lz) {
        return c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
    }

    private static void set(ServerWorld w, BlockPos.Mutable m, int x, int y, int z, BlockState s) {
        w.setBlockState(m.set(x, y, z), s, FLAGS);
    }

    // ------------------------------------------------------------------ Neon Shard: a city that never sleeps

    private static final BlockState[] NEON = {Blocks.MAGENTA_STAINED_GLASS.getDefaultState(), Blocks.CYAN_STAINED_GLASS.getDefaultState(),
        Blocks.PURPLE_STAINED_GLASS.getDefaultState(), Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState()};

    private static void neon(ServerWorld w, WorldChunk c, Random r) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int ground = top(c, 8, 8);
        // flatten the block to street level and pave it; glowing lines down the middle of the roads
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int t = top(c, lx, lz);
            for (int y = ground + 1; y <= t; y++) set(w, m, bx + lx, y, bz + lz, Blocks.AIR.getDefaultState());
            for (int y = t + 1; y < ground; y++) set(w, m, bx + lx, y, bz + lz, Blocks.STONE.getDefaultState());
            boolean road = lx < 3 || lz < 3;
            BlockState pave = !road ? Blocks.SMOOTH_STONE.getDefaultState() : (lx == 1 || lz == 1) && (lx + lz) % 4 < 2
                ? Blocks.PURPLE_CONCRETE.getDefaultState() : Blocks.BLACK_CONCRETE.getDefaultState();
            set(w, m, bx + lx, ground, bz + lz, pave);
        }
        if (r.nextInt(5) == 0) { // a little plaza with a lamp
            for (int y = 1; y <= 4; y++) set(w, m, bx + 9, ground + y, bz + 9, Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState());
            set(w, m, bx + 9, ground + 5, bz + 9, Blocks.SEA_LANTERN.getDefaultState());
            return;
        }
        int h = 12 + r.nextInt(r.nextInt(4) == 0 ? 60 : 28), x0 = bx + 4, z0 = bz + 4, size = 10;
        BlockState glass = NEON[r.nextInt(NEON.length)], wall = r.nextBoolean() ? Blocks.BLACK_CONCRETE.getDefaultState() : Blocks.GRAY_CONCRETE.getDefaultState();
        for (int y = 1; y <= h; y++) for (int dx = 0; dx < size; dx++) for (int dz = 0; dz < size; dz++) {
            boolean edge = dx == 0 || dz == 0 || dx == size - 1 || dz == size - 1;
            if (!edge && y % 5 != 0) continue;
            boolean corner = (dx == 0 || dx == size - 1) && (dz == 0 || dz == size - 1);
            BlockState s = !edge ? Blocks.SMOOTH_STONE.getDefaultState() : corner ? wall : y % 5 == 0 ? wall : y % 5 == 2 ? glass : wall;
            if (edge && !corner && y <= 3 && (dx == size / 2 || dz == size / 2)) s = Blocks.AIR.getDefaultState(); // doors
            set(w, m, x0 + dx, ground + y, z0 + dz, s);
        }
        // neon trim round the roof and a sign up the side
        for (int dx = 0; dx < size; dx++) for (int dz = 0; dz < size; dz++)
            if (dx == 0 || dz == 0 || dx == size - 1 || dz == size - 1) set(w, m, x0 + dx, ground + h + 1, z0 + dz, Blocks.SEA_LANTERN.getDefaultState());
        int sign = 4 + r.nextInt(Math.max(1, h - 8));
        for (int y = 0; y < 5; y++) set(w, m, x0 - 1, ground + sign + y, z0 + 4, r.nextBoolean() ? Blocks.SHROOMLIGHT.getDefaultState() : glass);
    }

    // ------------------------------------------------------------------ Maze Shard: the jungle grew into walls

    private static void maze(ServerWorld w, WorldChunk c, Random r) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        BlockState hedge = Blocks.JUNGLE_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
        BlockState moss = Blocks.MOSSY_STONE_BRICKS.getDefaultState();
        long seed = w.getSeed();
        // a maze on a 4-block grid: every cell keeps one wall on its north or west side, chosen by a hash (a binary-tree maze)
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = bx + lx, z = bz + lz, cx = Math.floorDiv(x, 4), cz = Math.floorDiv(z, 4), ix = Math.floorMod(x, 4), iz = Math.floorMod(z, 4);
            long hsh = (cx * 73856093L) ^ (cz * 19349663L) ^ seed;
            boolean north = (hsh & 1) == 0;
            boolean wall = ix == 0 && iz == 0 || north && iz == 0 || !north && ix == 0;
            if (!wall) continue;
            int t = top(c, lx, lz);
            if (!w.getFluidState(m.set(x, t, z)).isEmpty()) continue;
            int hgt = 5 + (int) ((hsh >> 3) & 1);
            set(w, m, x, t, z, moss);
            for (int y = 1; y <= hgt; y++) set(w, m, x, t + y, z, y == 1 && r.nextInt(6) == 0 ? moss : hedge);
        }
        if (r.nextInt(7) == 0) { // a lost shrine with a chest
            int x = bx + 6, z = bz + 6, t = top(c, 6, 6);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(w, m, x + dx, t, z + dz, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
            set(w, m, x, t + 1, z, Blocks.CHEST.getDefaultState());
            loot(w, m.set(x, t + 1, z), r);
        }
    }

    // ------------------------------------------------------------------ Sea Shard: islands in an endless warm sea

    private static void sea(ServerWorld w, WorldChunk c, Random r) {
        if (r.nextInt(5) != 0) return;
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ(), sea = w.getSeaLevel();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int rad = 4 + r.nextInt(4), cx = bx + 8, cz = bz + 8;
        for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > rad) continue;
            int hh = (int) Math.round((rad - d) * 0.6);
            for (int y = sea - 6; y <= sea + hh; y++) set(w, m, cx + dx, y, cz + dz, y == sea + hh ? Blocks.SAND.getDefaultState() : Blocks.SANDSTONE.getDefaultState());
        }
        int base = sea + (int) Math.round(rad * 0.6) + 1, palm = 4 + r.nextInt(3);
        for (int y = 0; y < palm; y++) set(w, m, cx + (y > 3 ? 1 : 0), base + y, cz, Blocks.JUNGLE_LOG.getDefaultState());
        int tx = cx + (palm > 4 ? 1 : 0), ty = base + palm;
        BlockState leaf = Blocks.JUNGLE_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
        set(w, m, tx, ty, cz, leaf);
        for (int k = 1; k <= 3; k++) {
            int dy = k == 3 ? -1 : 0;
            set(w, m, tx + k, ty + dy, cz, leaf); set(w, m, tx - k, ty + dy, cz, leaf);
            set(w, m, tx, ty + dy, cz + k, leaf); set(w, m, tx, ty + dy, cz - k, leaf);
        }
        if (r.nextInt(3) == 0) {
            set(w, m, cx - 2, base, cz + 1, Blocks.BARREL.getDefaultState());
            loot(w, m.set(cx - 2, base, cz + 1), r);
        }
    }

    // ------------------------------------------------------------------ Barren Shard: everything dried up and fell over

    private static void barren(ServerWorld w, WorldChunk c, Random r) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int t = top(c, lx, lz);
            for (int y = t; y > t - 12; y--) {
                BlockState s = w.getBlockState(m.set(bx + lx, y, bz + lz));
                if (s.isOf(Blocks.WATER)) set(w, m, bx + lx, y, bz + lz, y == t ? Blocks.AIR.getDefaultState() : Blocks.RED_SAND.getDefaultState());
                else if (s.isIn(net.minecraft.registry.tag.BlockTags.LEAVES) || s.isIn(net.minecraft.registry.tag.BlockTags.LOGS))
                    set(w, m, bx + lx, y, bz + lz, Blocks.AIR.getDefaultState());
                else if (s.isOf(Blocks.GRASS_BLOCK)) set(w, m, bx + lx, y, bz + lz, Blocks.COARSE_DIRT.getDefaultState());
            }
            if (r.nextInt(40) == 0) {
                int g = top(c, lx, lz);
                set(w, m, bx + lx, g, bz + lz, Blocks.DEAD_BUSH.getDefaultState());
            }
        }
        if (r.nextInt(6) == 0) { // a broken tower
            int x = bx + 5, z = bz + 5, t = top(c, 5, 5), h = 4 + r.nextInt(10);
            for (int y = 0; y < h; y++) for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++) {
                if ((dx == 0 || dx == 3 || dz == 0 || dz == 3) && r.nextInt(5) != 0)
                    set(w, m, x + dx, t + y, z + dz, r.nextBoolean() ? Blocks.CRACKED_STONE_BRICKS.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState());
            }
            if (r.nextBoolean()) { set(w, m, x + 1, t, z + 1, Blocks.CHEST.getDefaultState()); loot(w, m.set(x + 1, t, z + 1), r); }
        }
    }

    // ------------------------------------------------------------------ loot

    private static void loot(ServerWorld w, BlockPos at, Random r) {
        if (!(w.getBlockEntity(at) instanceof net.minecraft.inventory.Inventory inv)) return;
        var items = new net.minecraft.item.ItemStack[]{
            new net.minecraft.item.ItemStack(dev.chaossuper.item.ModItems.RING, 5 + r.nextInt(25)),
            new net.minecraft.item.ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD, 1 + r.nextInt(3)),
            new net.minecraft.item.ItemStack(net.minecraft.item.Items.AMETHYST_SHARD, 2 + r.nextInt(6)),
            new net.minecraft.item.ItemStack(net.minecraft.item.Items.BREAD, 2 + r.nextInt(4)),
        };
        for (var s : items) if (r.nextInt(3) != 0) inv.setStack(r.nextInt(inv.size()), s);
        if (r.nextInt(5) == 0) inv.setStack(r.nextInt(inv.size()), new net.minecraft.item.ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
    }
}
