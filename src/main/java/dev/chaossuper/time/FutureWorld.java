package dev.chaossuper.time;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The Future: the same land, long dead. Each chunk is aged the first time it loads: trees stripped to bare trunks,
 * grass gone to coarse dirt, plants withered, and ruins everywhere (gutted buildings, tower skeletons, rubble). What
 * players have built in the overworld turns up here too, weathered: every block a player places in the overworld is
 * logged, and when a Future chunk loads (as someone enters or travels through it) the builds there are copied in,
 * cracked, mossy and missing pieces.
 */
public final class FutureWorld {
    private FutureWorld() {}

    // ------------------------------------------------------------------ the overworld build log

    /** Blocks players have placed in the overworld, per chunk, with a version that bumps on every change. */
    public static final class Builds extends PersistentState {
        final Long2ObjectMap<Long2ObjectMap<BlockState>> chunks = new Long2ObjectOpenHashMap<>();
        final Long2IntOpenHashMap versions = new Long2IntOpenHashMap();

        static final Type<Builds> TYPE = new Type<>(Builds::new, Builds::read, DataFixTypes.LEVEL);

        static Builds of(ServerWorld overworld) {
            return overworld.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_builds");
        }

        void put(BlockPos pos, BlockState state) {
            long c = ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4);
            Long2ObjectMap<BlockState> m = chunks.computeIfAbsent(c, k -> new Long2ObjectOpenHashMap<>());
            if (state.isAir()) m.remove(pos.asLong());
            else m.put(pos.asLong(), state);
            versions.addTo(c, 1);
            markDirty();
        }

        @Override
        public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            NbtList list = new NbtList();
            for (var e : chunks.long2ObjectEntrySet()) {
                NbtCompound c = new NbtCompound();
                c.putLong("Chunk", e.getLongKey());
                c.putInt("Version", versions.get(e.getLongKey()));
                NbtList blocks = new NbtList();
                for (var b : e.getValue().long2ObjectEntrySet()) {
                    NbtCompound n = new NbtCompound();
                    n.putLong("Pos", b.getLongKey());
                    n.put("State", NbtHelper.fromBlockState(b.getValue()));
                    blocks.add(n);
                }
                c.put("Blocks", blocks);
                list.add(c);
            }
            nbt.put("Chunks", list);
            return nbt;
        }

        static Builds read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            Builds b = new Builds();
            var blocksLookup = Registries.BLOCK.getReadOnlyWrapper();
            for (var el : nbt.getList("Chunks", 10)) {
                NbtCompound c = (NbtCompound) el;
                long key = c.getLong("Chunk");
                Long2ObjectMap<BlockState> m = new Long2ObjectOpenHashMap<>();
                for (var be : c.getList("Blocks", 10)) {
                    NbtCompound n = (NbtCompound) be;
                    m.put(n.getLong("Pos"), NbtHelper.toBlockState(blocksLookup, n.getCompound("State")));
                }
                b.chunks.put(key, m);
                b.versions.put(key, c.getInt("Version"));
            }
            return b;
        }
    }

    /** Whether a player placed something at this overworld spot. */
    static boolean playerBuilt(ServerWorld overworld, BlockPos pos) {
        var m = Builds.of(overworld).chunks.get(net.minecraft.util.math.ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4));
        if (m == null) return false;
        BlockState s = m.get(pos.asLong());
        return s != null && !s.isAir();
    }

    /** Called when a player places a block (BlockItemMixin) or breaks one. */
    /** Forgets what was built here (a time machine took it away): the Future keeps whatever it had. */
    static void unlog(ServerWorld overworld, BlockPos pos) {
        Builds b = Builds.of(overworld);
        var m = b.chunks.get(net.minecraft.util.math.ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4));
        if (m != null && m.remove(pos.asLong()) != null) b.markDirty();
    }

    public static void logBuild(World w, BlockPos pos, BlockState state) {
        if (w instanceof ServerWorld sw && sw.getRegistryKey() == World.OVERWORLD) Builds.of(sw).put(pos.toImmutable(), state);
    }

    // ------------------------------------------------------------------ the Future's own record

    /** Which Future chunks have been aged, and which build version each has copied in. */
    static final class Aged extends PersistentState {
        final LongOpenHashSet aged = new LongOpenHashSet();
        final Long2IntOpenHashMap copied = new Long2IntOpenHashMap();

        static final Type<Aged> TYPE = new Type<>(Aged::new, Aged::read, DataFixTypes.LEVEL);

        static Aged of(ServerWorld future) {
            return future.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_future");
        }

        @Override
        public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            nbt.putLongArray("Aged", aged.toLongArray());
            long[] keys = copied.keySet().toLongArray();
            int[] vals = new int[keys.length];
            for (int i = 0; i < keys.length; i++) vals[i] = copied.get(keys[i]);
            nbt.putLongArray("CopiedChunks", keys);
            nbt.putIntArray("CopiedVersions", vals);
            return nbt;
        }

        static Aged read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            Aged a = new Aged();
            for (long l : nbt.getLongArray("Aged")) a.aged.add(l);
            long[] keys = nbt.getLongArray("CopiedChunks");
            int[] vals = nbt.getIntArray("CopiedVersions");
            for (int i = 0; i < Math.min(keys.length, vals.length); i++) a.copied.put(keys[i], vals[i]);
            return a;
        }
    }

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    /**
     * Future chunks waiting to be aged. Ageing can't happen inside the load itself (editing a chunk while it's still
     * loading makes the server wait on itself and freeze), so it's done on the next ticks, a few chunks at a time.
     */
    private static final java.util.Map<net.minecraft.registry.RegistryKey<World>, it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet> PENDING =
        new java.util.HashMap<>();

    private static it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet pending(ServerWorld w) {
        return PENDING.computeIfAbsent(w.getRegistryKey(), k -> new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet());
    }

    private static void onLoad(ServerWorld w, WorldChunk chunk) {
        if (TimeTravel.processed(w.getRegistryKey())) pending(w).add(chunk.getPos().toLong());
    }

    private static void tick(net.minecraft.server.MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        long start = System.nanoTime();
        for (var e : PENDING.entrySet()) {
            var set = e.getValue();
            if (set.isEmpty()) continue;
            ServerWorld w = server.getWorld(e.getKey());
            if (w == null) {
                set.clear();
                continue;
            }
            // at least one chunk a tick, more while there's time to spare (15 ms in all)
            for (int done = 0; !set.isEmpty() && (done == 0 || System.nanoTime() - start < 15_000_000L); done++) {
                long key = set.removeFirstLong();
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                if (w.getChunkManager().isChunkLoaded(cx, cz)) process(w, w.getChunk(cx, cz));
            }
        }
    }

    /** Ages a fully loaded Future chunk (once) and copies in any new builds. */
    static void process(ServerWorld w, WorldChunk chunk) {
        Aged a = Aged.of(w);
        long key = chunk.getPos().toLong();
        pending(w).remove(key);
        if (w.getRegistryKey() == TimeTravel.VOLCANIC || w.getRegistryKey() == TimeTravel.DAWN) { // nothing to copy: only reshape
            if (a.aged.add(key)) {
                if (w.getRegistryKey() == TimeTravel.DAWN) Dawn.grow(w, chunk);
                else Volcanic.grow(w, chunk);
                a.markDirty();
            }
            return;
        }
        if (a.aged.add(key)) {
            boolean lived = copyOverworld(w, chunk);
            var k = w.getRegistryKey();
            if (k == TimeTravel.JUNGLE) Overgrowth.grow(w, chunk, !lived);
            else if (k == TimeTravel.MACHINE) Mechanize.grow(w, chunk, !lived);
            else if (k == TimeTravel.FROZEN) Frost.grow(w, chunk, !lived);
            else if (k == TimeTravel.FLOODED) Flood.grow(w, chunk);
            else if (k == TimeTravel.CRYSTAL) Crystal.grow(w, chunk);
            else if (k == TimeTravel.METAL) MetalFuture.grow(w, chunk);
            else if (k == TimeTravel.SHATTERED) Shatter.grow(w, chunk);
            else if (k == TimeTravel.NIGHTFALL) { } // the same land, only dark
            else age(w, chunk, !lived);
            a.markDirty();
        }
        copyBuilds(w, chunk, a);
    }

    /**
     * If this spot already exists in the overworld (saved on disk or loaded), copy it into the Future first, so builds
     * from before the build log existed come along. The overworld is never generated just for this. Grass and snow
     * turn to sand (the Future is all desert), and the water and ice dry up in the ageing that follows. Returns
     * whether players spent real time there (then no random ruins are dropped on their builds).
     */
    private static boolean copyOverworld(ServerWorld future, WorldChunk fc) {
        ServerWorld over = future.getServer().getOverworld();
        ChunkPos cp = fc.getPos();
        var oc = over.getChunkManager().getChunk(cp.x, cp.z, net.minecraft.world.chunk.ChunkStatus.EMPTY, true);
        if (oc == null || !oc.getStatus().isAtLeast(net.minecraft.world.chunk.ChunkStatus.FULL)) return false;
        var sections = oc.getSectionArray();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int bx = cp.getStartX(), bz = cp.getStartZ();
        boolean jungle = future.getRegistryKey() != TimeTravel.FUTURE; // only the Ruined Future turns everything to desert
        for (int i = 0; i < sections.length && i < fc.getSectionArray().length; i++) {
            var os = sections[i];
            if (os.isEmpty() && fc.getSectionArray()[i].isEmpty()) continue;
            int by = fc.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState s = jungle ? os.getBlockState(x, y, z) : desert(os.getBlockState(x, y, z));
                m.set(bx + x, by + y, bz + z);
                if (fc.getBlockState(m) != s) future.setBlockState(m, s, FLAGS);
            }
        }
        return oc.getInhabitedTime() > 1200;
    }

    /** Overworld ground as the desert Future has it. */
    private static BlockState desert(BlockState s) {
        if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.MYCELIUM) || s.isOf(Blocks.SNOW_BLOCK)) return Blocks.SAND.getDefaultState();
        BlockState d = dry(s);
        return d != null ? d : s;
    }

    /** No water, ice or snow in the Future: what a block becomes once dried out (null = unchanged). */
    private static BlockState dry(BlockState s) {
        if (s.isOf(Blocks.WATER) || s.isOf(Blocks.BUBBLE_COLUMN) || s.isOf(Blocks.KELP) || s.isOf(Blocks.KELP_PLANT) || s.isOf(Blocks.SEAGRASS)
            || s.isOf(Blocks.TALL_SEAGRASS) || s.isIn(BlockTags.ICE) || s.isOf(Blocks.SNOW) || s.isOf(Blocks.POWDER_SNOW)) return Blocks.AIR.getDefaultState();
        if (s.isOf(Blocks.SNOW_BLOCK)) return Blocks.SAND.getDefaultState();
        if (s.contains(Properties.WATERLOGGED) && s.get(Properties.WATERLOGGED)) return s.with(Properties.WATERLOGGED, false);
        return null;
    }

    private static boolean wet(BlockState s) {
        return dry(s) != null;
    }

    /** Players arriving: catch up any chunks around them that were already loaded. */
    static void onEnter(ServerWorld w, ServerPlayerEntity p) {
        Aged a = Aged.of(w);
        ChunkPos c = p.getChunkPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (w.getChunkManager().isChunkLoaded(c.x + dx, c.z + dz)) process(w, w.getChunk(c.x + dx, c.z + dz));
            }
        }
    }

    // ------------------------------------------------------------------ ageing the land

    static void age(ServerWorld w, WorldChunk chunk, boolean ruins) {
        Random r = Random.create(chunk.getPos().toLong() * 31 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        // dry everything out: seas become empty basins, and no ice or snow anywhere (sections with none are skipped)
        var sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].isEmpty() || !sections[i].getBlockStateContainer().hasAny(FutureWorld::wet)) continue;
            int by = chunk.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState d = dry(sections[i].getBlockState(x, y, z));
                if (d != null) w.setBlockState(m.set(bx + x, by + y, bz + z), d, FLAGS);
            }
        }
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                for (int y = top; y > top - 14 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isIn(BlockTags.LEAVES)) {
                        w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS); // bare, dead trees
                    } else if (s.isOf(Blocks.GRASS_BLOCK)) {
                        w.setBlockState(m, r.nextInt(3) == 0 ? Blocks.DIRT.getDefaultState() : Blocks.COARSE_DIRT.getDefaultState(), FLAGS);
                    } else if (s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.TALL_GRASS) || s.isOf(Blocks.FERN)
                        || s.isOf(Blocks.LARGE_FERN) || s.isIn(BlockTags.SAPLINGS)) {
                        boolean lower = !s.contains(Properties.DOUBLE_BLOCK_HALF) || s.get(Properties.DOUBLE_BLOCK_HALF).name().equals("LOWER");
                        w.setBlockState(m, lower && r.nextInt(4) == 0 ? Blocks.DEAD_BUSH.getDefaultState() : Blocks.AIR.getDefaultState(), FLAGS);
                    } else if (s.isOf(Blocks.VINE) || s.isOf(Blocks.SWEET_BERRY_BUSH)) {
                        w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS);
                    }
                }
            }
        }
        // ruins in nearly every other chunk (kept inside this chunk, so ageing never loads its neighbours)
        if (ruins && r.nextInt(100) < 55) ruin(w, chunk, r);
    }

    private static final BlockState[] WALLS = {Blocks.STONE_BRICKS.getDefaultState(), Blocks.CRACKED_STONE_BRICKS.getDefaultState(),
        Blocks.MOSSY_STONE_BRICKS.getDefaultState(), Blocks.GRAY_CONCRETE.getDefaultState(), Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(),
        Blocks.COBBLESTONE.getDefaultState(), Blocks.POLISHED_ANDESITE.getDefaultState()};

    private static BlockState wall(Random r) {
        return WALLS[r.nextInt(WALLS.length)];
    }

    static void ruin(ServerWorld w, WorldChunk chunk, Random r) {
        int type = r.nextInt(3);
        int sx = type == 1 ? 3 : 5 + r.nextInt(5), sz = type == 1 ? 3 : 5 + r.nextInt(5);
        int ox = chunk.getPos().getStartX() + r.nextInt(16 - sx + 1), oz = chunk.getPos().getStartZ() + r.nextInt(16 - sz + 1);
        int base = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, (ox & 15) + sx / 2, (oz & 15) + sz / 2) + 1;
        if (base <= w.getBottomY() + 1 || base > w.getTopY() - 40) return;
        // (the seas are dry by now, so ruins can stand in old sea beds too)
        BlockPos.Mutable m = new BlockPos.Mutable();
        switch (type) {
            case 0 -> { // a gutted building: broken walls, a floor, no roof, barred windows, cobwebs
                int h = 4 + r.nextInt(7);
                for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
                    boolean edge = x == 0 || z == 0 || x == sx - 1 || z == sz - 1;
                    w.setBlockState(m.set(ox + x, base - 1, oz + z), wall(r), FLAGS);
                    if (!edge) continue;
                    int colH = h - r.nextInt(h);
                    for (int y = 0; y < colH; y++) {
                        BlockState st = r.nextInt(5) == 0 ? Blocks.AIR.getDefaultState() : y % 3 == 1 && r.nextInt(3) == 0
                            ? Blocks.IRON_BARS.getDefaultState() : wall(r);
                        w.setBlockState(m.set(ox + x, base + y, oz + z), st, FLAGS);
                    }
                }
                for (int i = 0; i < 3; i++) w.setBlockState(m.set(ox + 1 + r.nextInt(sx - 2), base + r.nextInt(3), oz + 1 + r.nextInt(sz - 2)),
                    Blocks.COBWEB.getDefaultState(), FLAGS);
                // a time capsule: a barrel sunk into the floor, left behind by whoever lived here
                if (r.nextInt(100) < 35) {
                    m.set(ox + 1 + r.nextInt(sx - 2), base - 1, oz + 1 + r.nextInt(sz - 2));
                    w.setBlockState(m, Blocks.BARREL.getDefaultState().with(net.minecraft.block.BarrelBlock.FACING, net.minecraft.util.math.Direction.UP), FLAGS);
                    if (r.nextInt(100) < 8) { // a Time Stone someone left behind: a way out for the stranded
                        if (w.getBlockEntity(m) instanceof net.minecraft.block.entity.BarrelBlockEntity barrel) {
                            barrel.setStack(13, TimeRipples.randomTimeStone(r));
                            barrel.setStack(4, new net.minecraft.item.ItemStack(net.minecraft.item.Items.PAPER, 1 + r.nextInt(3)));
                        }
                    } else if (w.getBlockEntity(m) instanceof net.minecraft.block.entity.BarrelBlockEntity barrel) {
                        barrel.setLootTable(r.nextInt(4) == 0 ? net.minecraft.loot.LootTables.ANCIENT_CITY_CHEST
                            : net.minecraft.loot.LootTables.ABANDONED_MINESHAFT_CHEST, r.nextLong());
                    }
                }
            }
            case 1 -> { // a tower skeleton
                int h = 12 + r.nextInt(18);
                for (int y = -1; y < h; y++) for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) {
                    boolean corner = (x != 1) && (z != 1);
                    if (corner || y % 6 == 5 && r.nextInt(3) > 0) {
                        w.setBlockState(m.set(ox + x, base + y, oz + z), r.nextInt(12) == 0 ? Blocks.AIR.getDefaultState()
                            : y % 6 == 5 ? Blocks.IRON_BARS.getDefaultState() : Blocks.GRAY_CONCRETE.getDefaultState(), FLAGS);
                    }
                }
            }
            default -> { // rubble
                for (int i = 0; i < 18 + r.nextInt(20); i++) {
                    int x = ox + r.nextInt(sx), z = oz + r.nextInt(sz);
                    int y = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x & 15, z & 15) + 1;
                    w.setBlockState(m.set(x, y, z), r.nextBoolean() ? Blocks.GRAVEL.getDefaultState() : wall(r), FLAGS);
                }
            }
        }
    }

    // ------------------------------------------------------------------ copying builds forward

    private static void copyBuilds(ServerWorld future, net.minecraft.world.chunk.Chunk chunk, Aged a) {
        ServerWorld over = future.getServer().getOverworld();
        Builds b = Builds.of(over);
        long key = chunk.getPos().toLong();
        int version = b.versions.get(key);
        if (version == 0 || a.copied.get(key) == version) return;
        Long2ObjectMap<BlockState> blocks = b.chunks.get(key);
        if (blocks != null) {
            Random r = Random.create(key * 7919);
            BlockPos.Mutable m = new BlockPos.Mutable();
            for (var e : blocks.long2ObjectEntrySet()) {
                // a tree planted in the Present still stands in the Future: a living oasis in the dust
                if (e.getValue().getBlock() instanceof net.minecraft.block.SaplingBlock sap) {
                    m.set(e.getLongKey());
                    if (!future.getBlockState(m).isIn(BlockTags.LOGS)) {
                        BlockState grown = e.getValue().with(net.minecraft.block.SaplingBlock.STAGE, 1);
                        future.setBlockState(m, grown, FLAGS);
                        sap.generate(future, m.toImmutable(), grown, future.getRandom());
                    }
                    continue;
                }
                var fk = future.getRegistryKey();
                BlockState s = fk == TimeTravel.JUNGLE ? Overgrowth.weather(e.getValue(), r) : fk == TimeTravel.MACHINE ? Mechanize.weather(e.getValue(), r)
                    : fk == TimeTravel.FROZEN ? Frost.weather(e.getValue(), r) : fk == TimeTravel.FLOODED ? Flood.weather(e.getValue(), r)
                    : fk == TimeTravel.CRYSTAL ? Crystal.weather(e.getValue(), r)
                    : fk == TimeTravel.METAL ? MetalFuture.weather(e.getValue())
                    : fk == TimeTravel.SHATTERED || fk == TimeTravel.NIGHTFALL ? Overgrowth.travels(e.getValue()) : weather(e.getValue(), r);
                if (s == null) continue;
                m.set(e.getLongKey());
                future.setBlockState(m, s, FLAGS);
            }
        }
        a.copied.put(key, version);
        a.markDirty();
    }

    /** Ages a copied block: some are gone, glass breaks, stone cracks and gets mossy, wool rots. Null = skip. */
    static BlockState weather(BlockState s, Random r) {
        if (s.isOf(dev.chaossuper.block.ModBlocks.TIME_CAPSULE)) return null; // capsules carry themselves forward
        // time machines travel by themselves: no ghost copies left in the Future
        if (s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING) || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING_DOOR)
            || s.isOf(dev.chaossuper.block.ModBlocks.TIME_CORE)) return null;
        // copper goes green all the way (waxed copper keeps its shine)
        if (net.minecraft.block.Oxidizable.getIncreasedOxidationBlock(s.getBlock()).isPresent()) {
            net.minecraft.block.Block o = s.getBlock();
            for (var n = net.minecraft.block.Oxidizable.getIncreasedOxidationBlock(o); n.isPresent(); n = net.minecraft.block.Oxidizable.getIncreasedOxidationBlock(o)) o = n.get();
            return o.getStateWithProperties(s);
        }
        if (s.contains(Properties.DOUBLE_BLOCK_HALF) || s.contains(Properties.BED_PART)) return null; // two-block things don't copy whole
        if (r.nextInt(100) < 12) return Blocks.AIR.getDefaultState();
        if (s.isIn(BlockTags.IMPERMEABLE) || s.isOf(Blocks.GLASS_PANE)) return r.nextBoolean() ? Blocks.AIR.getDefaultState() : s;
        if (s.isIn(BlockTags.WOOL) || s.isIn(BlockTags.WOOL_CARPETS)) return r.nextBoolean() ? Blocks.AIR.getDefaultState() : s;
        if (s.isIn(BlockTags.PLANKS) && r.nextInt(5) == 0) return Blocks.AIR.getDefaultState();
        if (s.isOf(Blocks.STONE_BRICKS)) return r.nextInt(3) == 0 ? Blocks.CRACKED_STONE_BRICKS.getDefaultState()
            : r.nextInt(3) == 0 ? Blocks.MOSSY_STONE_BRICKS.getDefaultState() : s;
        if (s.isOf(Blocks.COBBLESTONE) && r.nextInt(3) == 0) return Blocks.MOSSY_COBBLESTONE.getDefaultState();
        if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.SAPLINGS) || s.isOf(Blocks.TORCH)
            || s.isOf(Blocks.WALL_TORCH) || s.isOf(Blocks.LANTERN)) return Blocks.AIR.getDefaultState();
        return s;
    }

    static void init() {
        ServerChunkEvents.CHUNK_LOAD.register(FutureWorld::onLoad);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(FutureWorld::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> PENDING.clear());
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> logBuild(world, pos, Blocks.AIR.getDefaultState()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> {
            if (to.getRegistryKey() == TimeTravel.FUTURE) onEnter(to, p);
        });
    }
}
