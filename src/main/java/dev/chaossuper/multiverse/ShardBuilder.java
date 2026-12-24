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

/**
 * Shapes each shard's chunks as they first load: neon towers, hedge mazes, island seas and a dried-out wasteland.
 * Every shard has its own timeline, so each is shaped three ways: its past (younger, still being built), its present,
 * and its future (worn down and taken over).
 */
final class ShardBuilder {
    private ShardBuilder() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    static void build(ServerWorld w, Shatterverse.Shard sh, int time, WorldChunk c) {
        Random r = Random.create(c.getPos().toLong() * 341873128712L + w.getSeed() + sh.ordinal());
        switch (sh) {
            case NEON -> neon(w, c, r, time);
            case MAZE -> maze(w, c, r, time);
            case SEA -> sea(w, c, r, time);
            case BARREN -> barren(w, c, r, time);
        }
        if (time == Shatterverse.FUTURE && sh != Shatterverse.Shard.SEA) decay(w, c, r);
    }

    /** The future of a shard: cracked, mossy, cobwebbed and overgrown. */
    private static void decay(ServerWorld w, WorldChunk c, Random r) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int t = top(c, lx, lz);
            for (int y = t; y > t - 40 && y > w.getBottomY(); y--) {
                BlockState s = w.getBlockState(m.set(bx + lx, y, bz + lz));
                if (s.isAir()) continue;
                BlockState n = s.isOf(Blocks.STONE_BRICKS) ? Blocks.CRACKED_STONE_BRICKS.getDefaultState()
                    : s.isOf(Blocks.SMOOTH_STONE) || s.isOf(Blocks.BLACK_CONCRETE) || s.isOf(Blocks.GRAY_CONCRETE) ? (r.nextInt(3) == 0
                    ? Blocks.MOSSY_COBBLESTONE.getDefaultState() : r.nextInt(4) == 0 ? Blocks.AIR.getDefaultState() : null)
                    : s.isOf(Blocks.SEA_LANTERN) || s.isOf(Blocks.SHROOMLIGHT) ? Blocks.REDSTONE_LAMP.getDefaultState()
                    : s.isIn(net.minecraft.registry.tag.BlockTags.IMPERMEABLE) && r.nextInt(3) == 0 ? Blocks.AIR.getDefaultState()
                    : s.isIn(net.minecraft.registry.tag.BlockTags.LEAVES) && r.nextInt(4) == 0 ? Blocks.AIR.getDefaultState() : null;
                if (n != null) set(w, m, bx + lx, y, bz + lz, n);
                if (r.nextInt(90) == 0 && w.getBlockState(m.set(bx + lx, y - 1, bz + lz)).isAir())
                    set(w, m, bx + lx, y - 1, bz + lz, Blocks.COBWEB.getDefaultState());
            }
            if (r.nextInt(14) == 0) {
                int g = top(c, lx, lz);
                set(w, m, bx + lx, g, bz + lz, r.nextBoolean() ? Blocks.MOSS_CARPET.getDefaultState() : Blocks.SHORT_GRASS.getDefaultState());
            }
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

    private static void neon(ServerWorld w, WorldChunk c, Random r, int time) {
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
        if (time == Shatterverse.PAST) { // the city's still going up: brick, plain glass and scaffolding, no lights yet
            h = Math.max(6, h / 2);
            glass = Blocks.GLASS.getDefaultState();
            wall = r.nextBoolean() ? Blocks.BRICKS.getDefaultState() : Blocks.WHITE_TERRACOTTA.getDefaultState();
        }
        for (int y = 1; y <= h; y++) for (int dx = 0; dx < size; dx++) for (int dz = 0; dz < size; dz++) {
            boolean edge = dx == 0 || dz == 0 || dx == size - 1 || dz == size - 1;
            if (!edge && y % 5 != 0) continue;
            boolean corner = (dx == 0 || dx == size - 1) && (dz == 0 || dz == size - 1);
            BlockState s = !edge ? Blocks.SMOOTH_STONE.getDefaultState() : corner ? wall : y % 5 == 0 ? wall : y % 5 == 2 ? glass : wall;
            if (edge && !corner && y <= 3 && (dx == size / 2 || dz == size / 2)) s = Blocks.AIR.getDefaultState(); // doors
            set(w, m, x0 + dx, ground + y, z0 + dz, s);
        }
        if (time == Shatterverse.PAST) {
            for (int y = 1; y <= 6; y++) for (int dx = 0; dx < size; dx += size - 1)
                set(w, m, x0 + dx, ground + h + y, z0 - 1, Blocks.SCAFFOLDING.getDefaultState());
            return;
        }
        // neon trim round the roof and a sign up the side
        for (int dx = 0; dx < size; dx++) for (int dz = 0; dz < size; dz++)
            if (dx == 0 || dz == 0 || dx == size - 1 || dz == size - 1) set(w, m, x0 + dx, ground + h + 1, z0 + dz, Blocks.SEA_LANTERN.getDefaultState());
        int sign = 4 + r.nextInt(Math.max(1, h - 8));
        for (int y = 0; y < 5; y++) set(w, m, x0 - 1, ground + sign + y, z0 + 4, r.nextBoolean() ? Blocks.SHROOMLIGHT.getDefaultState() : glass);
    }

    // ------------------------------------------------------------------ Maze Shard: the jungle grew into walls

    private static void maze(ServerWorld w, WorldChunk c, Random r, int time) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        // the past: young hedges, knee-high; the future: walls grown into towers
        BlockState hedge = (time == Shatterverse.PAST ? Blocks.OAK_LEAVES : time == Shatterverse.FUTURE ? Blocks.AZALEA_LEAVES : Blocks.JUNGLE_LEAVES)
            .getDefaultState().with(LeavesBlock.PERSISTENT, true);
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
            int hgt = (time == Shatterverse.PAST ? 2 : time == Shatterverse.FUTURE ? 9 : 5) + (int) ((hsh >> 3) & 1);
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

    private static void sea(ServerWorld w, WorldChunk c, Random r, int time) {
        if (r.nextInt(time == Shatterverse.PAST ? 3 : 5) != 0) return;
        // the past: the islands were bigger, before the sea rose; the future: they've sunk, palms and all
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ(), sea = w.getSeaLevel() + (time == Shatterverse.FUTURE ? -7 : 0);
        BlockPos.Mutable m = new BlockPos.Mutable();
        int rad = 4 + r.nextInt(4) + (time == Shatterverse.PAST ? 4 : 0), cx = bx + 8, cz = bz + 8;
        for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > rad) continue;
            int hh = (int) Math.round((rad - d) * 0.6);
            for (int y = sea - 6; y <= sea + hh; y++) set(w, m, cx + dx, y, cz + dz, y == sea + hh ? Blocks.SAND.getDefaultState() : Blocks.SANDSTONE.getDefaultState());
        }
        int base = sea + (int) Math.round(rad * 0.6) + 1, palm = 4 + r.nextInt(3);
        if (time == Shatterverse.FUTURE) { // a drowned island: a dead trunk, coral and a sunken chest
            for (int y = 0; y < palm; y++) set(w, m, cx, base + y, cz, Blocks.STRIPPED_JUNGLE_LOG.getDefaultState());
            for (int k = 0; k < 6; k++) set(w, m, cx - 3 + r.nextInt(7), base - 1, cz - 3 + r.nextInt(7), Blocks.BRAIN_CORAL_BLOCK.getDefaultState());
            set(w, m, cx + 2, base - 1, cz - 1, Blocks.CHEST.getDefaultState().with(net.minecraft.block.ChestBlock.WATERLOGGED, true));
            loot(w, m.set(cx + 2, base - 1, cz - 1), r);
            return;
        }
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

    private static void barren(ServerWorld w, WorldChunk c, Random r, int time) {
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        if (time == Shatterverse.PAST) { // before it dried up: still green, the tower whole and lived in
            if (r.nextInt(6) == 0) {
                int x = bx + 5, z = bz + 5, t = top(c, 5, 5), h = 12;
                for (int y = 0; y < h; y++) for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++)
                    if (dx == 0 || dx == 3 || dz == 0 || dz == 3) set(w, m, x + dx, t + y, z + dz,
                        y == h / 2 && (dx == 1 || dz == 1) ? Blocks.GLASS_PANE.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState());
                for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++) set(w, m, x + dx, t + h, z + dz, Blocks.STONE_BRICK_SLAB.getDefaultState());
                set(w, m, x + 1, t, z + 1, Blocks.CHEST.getDefaultState());
                loot(w, m.set(x + 1, t, z + 1), r);
            }
            return;
        }
        boolean dust = time == Shatterverse.FUTURE; // the future: dunes over everything
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int t = top(c, lx, lz);
            // dried-up seas: the top 12 blocks of water turn to sandstone (loose sand over deep water
            // used to become thousands of falling blocks), with a skin of red sand on the supported top
            if (w.getBlockState(m.set(bx + lx, t, bz + lz)).isOf(Blocks.WATER)) {
                int y = t;
                while (y > t - 12 && y > w.getBottomY() && !w.getFluidState(m.set(bx + lx, y, bz + lz)).isEmpty()) y--;
                for (int k = y + 1; k <= t; k++)
                    set(w, m, bx + lx, k, bz + lz, k == t ? Blocks.AIR.getDefaultState() : k == t - 1 ? Blocks.RED_SAND.getDefaultState() : Blocks.RED_SANDSTONE.getDefaultState());
                continue;
            }
            for (int y = t; y > t - 12; y--) {
                BlockState s = w.getBlockState(m.set(bx + lx, y, bz + lz));
                if (s.isOf(Blocks.WATER) || !s.getFluidState().isEmpty()) set(w, m, bx + lx, y, bz + lz, Blocks.RED_SANDSTONE.getDefaultState());
                else if (s.isIn(net.minecraft.registry.tag.BlockTags.LEAVES) || s.isIn(net.minecraft.registry.tag.BlockTags.LOGS))
                    set(w, m, bx + lx, y, bz + lz, Blocks.AIR.getDefaultState());
                else if (s.isOf(Blocks.GRASS_BLOCK)) set(w, m, bx + lx, y, bz + lz, dust ? supported(w, m, bx + lx, y, bz + lz) : Blocks.COARSE_DIRT.getDefaultState());
                else if (dust && y == t && s.isOf(Blocks.DIRT)) set(w, m, bx + lx, y, bz + lz, supported(w, m, bx + lx, y, bz + lz));
            }
            if (r.nextInt(40) == 0) {
                int g = top(c, lx, lz);
                set(w, m, bx + lx, g, bz + lz, Blocks.DEAD_BUSH.getDefaultState());
            }
        }
        if (r.nextInt(6) == 0) { // a broken tower (in the future, just a stump of one)
            int x = bx + 5, z = bz + 5, t = top(c, 5, 5), h = dust ? 1 + r.nextInt(3) : 4 + r.nextInt(10);
            for (int y = 0; y < h; y++) for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++) {
                if ((dx == 0 || dx == 3 || dz == 0 || dz == 3) && r.nextInt(5) != 0)
                    set(w, m, x + dx, t + y, z + dz, r.nextBoolean() ? Blocks.CRACKED_STONE_BRICKS.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState());
            }
            if (r.nextBoolean()) { set(w, m, x + 1, t, z + 1, Blocks.CHEST.getDefaultState()); loot(w, m.set(x + 1, t, z + 1), r); }
        }
    }

    /** Sand only where something holds it up (else sandstone), so dunes never collapse into falling blocks. */
    private static BlockState supported(ServerWorld w, BlockPos.Mutable m, int x, int y, int z) {
        BlockState below = w.getBlockState(m.set(x, y - 1, z));
        m.set(x, y, z);
        return below.isSolidBlock(w, m.down()) ? Blocks.SAND.getDefaultState() : Blocks.SANDSTONE.getDefaultState();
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
