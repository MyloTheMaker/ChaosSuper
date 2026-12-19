package dev.chaossuper.time;

import dev.chaossuper.ChaosSuper;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import xyz.nucleoid.fantasy.Fantasy;
import xyz.nucleoid.fantasy.RuntimeWorldConfig;

/**
 * Player-made time branches. A Time Branch block splits the timeline wherever it stands: a new world forks off the
 * time it's in. The land around the block is copied exactly at the moment of the split, and the rest of the branch
 * copies its parent the first time each place is visited (containers come over empty: no duplicating). Branches can
 * be branched again. They show on the timeline page under the time they split from.
 */
public final class Branches extends PersistentState {
    public static final int MAX = 32;
    /**
     * A branch and how it was set up: snapshot size (chunk radius copied at the split), weather (0 as normal, 1 always
     * clear, 2 always storming), daylight (0 cycling, 1 frozen at noon, 2 frozen at midnight), whether mobs spawn,
     * and a twist laid over the copied land (see TWISTS).
     */
    public record Branch(int id, String name, String parent, BlockPos at, int size, int weather, int daylight, boolean mobs, int twist,
                         boolean machines, String owner, List<int[]> extra) {
        /** Whether a spot is inside the branch (it's only as big as its snapshot, plus any branches merged into it). */
        public boolean contains(int x, int z) {
            if (Math.abs((x >> 4) - (at.getX() >> 4)) <= size && Math.abs((z >> 4) - (at.getZ() >> 4)) <= size) return true;
            for (int[] a : extra) if (Math.abs((x >> 4) - a[0]) <= a[2] && Math.abs((z >> 4) - a[1]) <= a[2]) return true;
            return false;
        }

        /** Every area of the branch: {chunk x, chunk z, radius}. */
        public List<int[]> areas() {
            List<int[]> l = new ArrayList<>();
            l.add(new int[]{at.getX() >> 4, at.getZ() >> 4, size});
            l.addAll(extra);
            return l;
        }
    }

    /** What can happen to a branch's land as it's copied: as it was, or reshaped like one of the other times, or a template. */
    public static final String[] TWISTS = {"none", "overgrown", "frozen", "ruined", "machine", "crystal", "flooded", "volcanic", "islands",
        "nether", "mushroom", "cherry", "flat", "void"};
    /** Largest snapshot radius in chunks (25x25 chunks). */
    public static final int MAX_RADIUS = 12;

    final List<Branch> list = new ArrayList<>();
    private static final Type<Branches> TYPE = new Type<>(Branches::new, Branches::read, DataFixTypes.LEVEL);

    static Branches of(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_branches");
    }

    private static Branches read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        Branches b = new Branches();
        for (NbtElement e : nbt.getList("Branches", NbtElement.COMPOUND_TYPE)) {
            NbtCompound c = (NbtCompound) e;
            b.list.add(new Branch(c.getInt("Id"), c.getString("Name"), c.getString("Parent"), BlockPos.fromLong(c.getLong("At")),
                c.contains("Size") ? c.getInt("Size") : 3, c.getInt("Weather"), c.getInt("Daylight"), !c.contains("Mobs") || c.getBoolean("Mobs"),
                c.getInt("Twist"), c.getBoolean("Machines"), c.getString("Owner"), readAreas(c.getIntArray("Extra"))));
        }
        return b;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        NbtList l = new NbtList();
        for (Branch b : list) {
            NbtCompound c = new NbtCompound();
            c.putInt("Id", b.id());
            c.putString("Name", b.name());
            c.putString("Parent", b.parent());
            c.putLong("At", b.at().asLong());
            c.putInt("Size", b.size());
            c.putInt("Weather", b.weather());
            c.putInt("Daylight", b.daylight());
            c.putBoolean("Mobs", b.mobs());
            c.putInt("Twist", b.twist());
            c.putBoolean("Machines", b.machines());
            c.putString("Owner", b.owner());
            int[] flat = new int[b.extra().size() * 3];
            for (int i = 0; i < b.extra().size(); i++) System.arraycopy(b.extra().get(i), 0, flat, i * 3, 3);
            c.putIntArray("Extra", flat);
            l.add(c);
        }
        nbt.put("Branches", l);
        return nbt;
    }

    private static List<int[]> readAreas(int[] flat) {
        List<int[]> l = new ArrayList<>();
        for (int i = 0; i + 2 < flat.length; i += 3) l.add(new int[]{flat[i], flat[i + 1], flat[i + 2]});
        return l;
    }

    public static RegistryKey<World> key(int id) {
        return RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("branch_" + id));
    }

    /** The branch number of a world, or -1 if it isn't a branch. */
    public static int idOf(RegistryKey<World> k) {
        Identifier id = k.getValue();
        if (!id.getNamespace().equals(ChaosSuper.MOD_ID) || !id.getPath().startsWith("branch_")) return -1;
        try {
            return Integer.parseInt(id.getPath().substring(7));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static Branch get(MinecraftServer s, int id) {
        for (Branch b : of(s).list) if (b.id() == id) return b;
        return null;
    }

    public static List<Branch> all(MinecraftServer s) {
        return List.copyOf(of(s).list);
    }

    private static RegistryKey<World> parentKey(Branch b) {
        return RegistryKey.of(RegistryKeys.WORLD, Identifier.of(b.parent()));
    }

    /** Opens (or returns) a branch's world, opening its parent first if that's a branch too. */
    static ServerWorld open(MinecraftServer s, Branch b, int depth) {
        ServerWorld w = s.getWorld(key(b.id()));
        if (w != null) return border(w, b);
        RegistryKey<World> pk = parentKey(b);
        ServerWorld parent = s.getWorld(pk);
        if (parent == null && depth < 16) {
            int pid = idOf(pk);
            Branch pb = pid >= 0 ? get(s, pid) : null;
            if (pb != null) parent = open(s, pb, depth + 1);
        }
        if (parent == null) return null;
        return border(Fantasy.get(s).getOrOpenPersistentWorld(key(b.id()).getValue(), config(parent, b)).asWorld(), b);
    }

    private static RuntimeWorldConfig config(ServerWorld parent, Branch b) {
        RuntimeWorldConfig config = new RuntimeWorldConfig()
            .setDimensionType(parent.getDimensionEntry())
            .setGenerator(parent.getChunkManager().getChunkGenerator())
            .setSeed(parent.getSeed())
            .setGameRule(net.minecraft.world.GameRules.DO_MOB_SPAWNING, b.mobs());
        if (b.weather() == 1) config.setGameRule(net.minecraft.world.GameRules.DO_WEATHER_CYCLE, false).setSunny(Integer.MAX_VALUE);
        if (b.weather() == 2) config.setGameRule(net.minecraft.world.GameRules.DO_WEATHER_CYCLE, false).setRaining(true).setThundering(true);
        if (b.daylight() > 0) config.setShouldTickTime(false).setTimeOfDay(b.daylight() == 1 ? 6000 : 18000);
        return config;
    }

    /** A branch is only as big as its snapshot: a world border around it. */
    private static ServerWorld border(ServerWorld w, Branch b) {
        var wb = w.getWorldBorder();
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (int[] a : b.areas()) {
            x0 = Math.min(x0, (a[0] - a[2]) * 16);
            z0 = Math.min(z0, (a[1] - a[2]) * 16);
            x1 = Math.max(x1, (a[0] + a[2] + 1) * 16);
            z1 = Math.max(z1, (a[1] + a[2] + 1) * 16);
        }
        double cx = (x0 + x1) / 2.0, cz = (z0 + z1) / 2.0, d = Math.max(x1 - x0, z1 - z0);
        if (wb.getCenterX() != cx || wb.getCenterZ() != cz) wb.setCenter(cx, cz);
        if (wb.getSize() != d) wb.setSize(d);
        return w;
    }

    /** Splits the timeline at this block. Returns the new branch's number, or -1 if there's no room for more. */
    public static int create(ServerWorld from, BlockPos at, String name, int size, int weather, int daylight, boolean mobs, int twist, boolean machines,
                             String owner) {
        MinecraftServer s = from.getServer();
        Branches all = of(s);
        if (all.list.size() >= MAX) return -1;
        int id = 0;
        for (Branch b : all.list) id = Math.max(id, b.id() + 1);
        Branch b = new Branch(id, name, from.getRegistryKey().getValue().toString(), at.toImmutable(),
            Math.max(1, Math.min(MAX_RADIUS, size)), Math.floorMod(weather, 3), Math.floorMod(daylight, 3), mobs, Math.floorMod(twist, TWISTS.length), machines,
            owner, new ArrayList<>());
        all.list.add(b);
        all.markDirty();
        ServerWorld branch = open(s, b, 0);
        if (branch == null) return id;
        // the moment of the split: the land around the block, copied over the next few seconds (nearest first)
        ChunkPos c = new ChunkPos(at);
        LongLinkedOpenHashSet chunks = new LongLinkedOpenHashSet();
        for (int r = 0; r <= b.size(); r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) == r) chunks.add(ChunkPos.toLong(c.x + dx, c.z + dz));
        }
        JOBS.add(new Job(from.getRegistryKey(), branch.getRegistryKey(), chunks, false, null));
        return id;
    }

    // ------------------------------------------------------------------ copying the rest as it's visited

    /** Chunks of a branch already copied from its parent. */
    static final class Copied extends PersistentState {
        final LongOpenHashSet done = new LongOpenHashSet();
        private static final Type<Copied> TYPE = new Type<>(Copied::new, Copied::read, DataFixTypes.LEVEL);

        static Copied of(ServerWorld w) {
            return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_branch_copied");
        }

        private static Copied read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            Copied c = new Copied();
            for (long l : nbt.getLongArray("Done")) c.done.add(l);
            return c;
        }

        @Override
        public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            nbt.putLongArray("Done", done.toLongArray());
            return nbt;
        }
    }

    private static final Map<RegistryKey<World>, LongLinkedOpenHashSet> PENDING = new HashMap<>();

    /** Copies the parent's blocks into a branch chunk (once). Containers and the like come over empty. */
    private static void copy(ServerWorld parent, ServerWorld branch, WorldChunk bc) {
        Copied done = Copied.of(branch);
        if (!done.done.add(bc.getPos().toLong())) return;
        done.markDirty();
        Branch me = get(branch.getServer(), idOf(branch.getRegistryKey()));
        if (me != null && !me.contains(bc.getPos().getStartX(), bc.getPos().getStartZ())) return; // outside the branch: never reached
        if (me != null && me.twist() == 13) { // a void pocket copies nothing
            twist(branch, bc);
            return;
        }
        var pc = parent.getChunkManager().getChunk(bc.getPos().x, bc.getPos().z, ChunkStatus.EMPTY, true);
        if (pc == null || !pc.getStatus().isAtLeast(ChunkStatus.FULL)) {
            twist(branch, bc);
            return;
        }
        var sections = pc.getSectionArray();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int bx = bc.getPos().getStartX(), bz = bc.getPos().getStartZ();
        for (int i = 0; i < sections.length && i < bc.getSectionArray().length; i++) {
            if (sections[i].isEmpty() && bc.getSectionArray()[i].isEmpty()) continue;
            int by = bc.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState s = sections[i].getBlockState(x, y, z);
                m.set(bx + x, by + y, bz + z);
                if (bc.getBlockState(m) != s) branch.setBlockState(m, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
        twist(branch, bc);
    }

    /** Lays the branch's chosen twist over freshly copied land. */
    private static void twist(ServerWorld branch, WorldChunk c) {
        Branch b = get(branch.getServer(), idOf(branch.getRegistryKey()));
        if (b == null) return;
        switch (b.twist()) {
            case 1 -> Overgrowth.grow(branch, c, false);
            case 2 -> Frost.grow(branch, c, false);
            case 3 -> FutureWorld.age(branch, c, false);
            case 4 -> Mechanize.grow(branch, c, false);
            case 5 -> Crystal.grow(branch, c);
            case 6 -> Flood.grow(branch, c);
            case 7 -> Volcanic.grow(branch, c);
            case 8 -> Shatter.grow(branch, c);
            case 9 -> Templates.nether(branch, c);
            case 10 -> Templates.mushroom(branch, c);
            case 11 -> Templates.cherry(branch, c);
            case 12 -> Templates.flat(branch, c, b.at().getY());
            case 13 -> Templates.voidPocket(branch, c, b.at());
            default -> { }
        }
    }

    // ------------------------------------------------------------------ snapshot and merge jobs, a few chunks a tick

    /** Copies chunks from one world into another over several ticks (with their block entities when merging). */
    private record Job(RegistryKey<World> from, RegistryKey<World> to, LongLinkedOpenHashSet chunks, boolean whole, Runnable done) {}

    private static final List<Job> JOBS = new ArrayList<>();

    private static void jobs(MinecraftServer s) {
        if (JOBS.isEmpty()) return;
        long start = System.nanoTime();
        Job j = JOBS.get(0);
        ServerWorld from = s.getWorld(j.from()), to = s.getWorld(j.to());
        if (from == null || to == null) {
            JOBS.remove(0);
            return;
        }
        while (!j.chunks().isEmpty() && System.nanoTime() - start < 20_000_000L) {
            long k = j.chunks().removeFirstLong();
            int cx = ChunkPos.getPackedX(k), cz = ChunkPos.getPackedZ(k);
            WorldChunk tc = to.getChunk(cx, cz);
            if (j.whole()) moveChunk(from, to, from.getChunk(cx, cz), tc);
            else copy(from, to, tc);
        }
        if (j.chunks().isEmpty()) {
            JOBS.remove(0);
            if (j.done() != null) j.done().run();
        }
    }

    /** Merging: moves a whole chunk across, containers and all (the source branch goes away, so nothing is duplicated). */
    private static void moveChunk(ServerWorld from, ServerWorld to, WorldChunk fc, WorldChunk tc) {
        Copied done = Copied.of(to);
        done.done.add(tc.getPos().toLong());
        done.markDirty();
        var sections = fc.getSectionArray();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int bx = tc.getPos().getStartX(), bz = tc.getPos().getStartZ();
        for (int i = 0; i < sections.length && i < tc.getSectionArray().length; i++) {
            if (sections[i].isEmpty() && tc.getSectionArray()[i].isEmpty()) continue;
            int by = tc.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState s = sections[i].getBlockState(x, y, z);
                m.set(bx + x, by + y, bz + z);
                if (to.getBlockEntity(m) != null) to.removeBlockEntity(m);
                if (tc.getBlockState(m) != s) to.setBlockState(m, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
        for (var e : new ArrayList<>(fc.getBlockEntities().entrySet())) {
            var nbt = e.getValue().createNbtWithIdentifyingData(from.getRegistryManager());
            var be = to.getBlockEntity(e.getKey());
            if (be != null) {
                be.read(nbt, to.getRegistryManager());
                be.markDirty();
            }
        }
    }

    /**
     * Merges one branch into another: its land is moved over at the same coordinates (where the two overlap, the
     * branch merged into wins), the border grows to hold both, anyone inside comes along, its own branches now split
     * from the merged one, and the old branch is gone. Returns a problem's message key, or null when it's under way.
     */
    public static String merge(MinecraftServer s, int intoId, int fromId) {
        Branches all = of(s);
        Branch into = get(s, intoId), from = get(s, fromId);
        if (into == null || from == null) return "message.chaossuper.branch.merge.missing";
        if (intoId == fromId) return "message.chaossuper.branch.merge.same";
        if (JOBS.stream().anyMatch(j -> j.whole())) return "message.chaossuper.branch.merge.busy";
        // the merged branch takes on the other's areas
        List<int[]> extra = new ArrayList<>(into.extra());
        extra.addAll(from.areas());
        Branch merged = new Branch(into.id(), into.name(), into.parent(), into.at(), into.size(), into.weather(), into.daylight(), into.mobs(),
            into.twist(), into.machines(), into.owner(), extra);
        all.list.set(all.list.indexOf(into), merged);
        all.markDirty();
        ServerWorld target = open(s, merged, 0), source = open(s, from, 0);
        if (target == null || source == null) return "message.chaossuper.branch.merge.missing";
        LongLinkedOpenHashSet chunks = new LongLinkedOpenHashSet();
        for (int[] a : from.areas()) for (int dx = -a[2]; dx <= a[2]; dx++) for (int dz = -a[2]; dz <= a[2]; dz++) {
            int cx = a[0] + dx, cz = a[1] + dz;
            if (!into.contains(cx << 4, cz << 4)) chunks.add(ChunkPos.toLong(cx, cz));
        }
        JOBS.add(new Job(source.getRegistryKey(), target.getRegistryKey(), chunks, true, () -> {
            // everyone (and everything) inside comes along, then the old branch is gone for good
            for (var e : toList(source)) {
                if (e.isAlive() && !e.hasVehicle()) e.teleportTo(new net.minecraft.world.TeleportTarget(target, e.getPos(), e.getVelocity(), e.getYaw(),
                    e.getPitch(), net.minecraft.world.TeleportTarget.NO_OP));
            }
            Branches now = of(s);
            for (int i = 0; i < now.list.size(); i++) {
                Branch c = now.list.get(i);
                if (c.parent().equals(key(fromId).getValue().toString())) now.list.set(i, new Branch(c.id(), c.name(), key(intoId).getValue().toString(),
                    c.at(), c.size(), c.weather(), c.daylight(), c.mobs(), c.twist(), c.machines(), c.owner(), c.extra()));
            }
            now.list.removeIf(b -> b.id() == fromId);
            now.markDirty();
            ServerWorld p = s.getWorld(parentKey(from));
            if (p != null) Fantasy.get(s).getOrOpenPersistentWorld(key(fromId).getValue(), config(p, from)).delete();
            s.getPlayerManager().broadcast(net.minecraft.text.Text.translatable("message.chaossuper.branch.merged", from.name(), merged.name())
                .formatted(net.minecraft.util.Formatting.LIGHT_PURPLE), false);
        }));
        return null;
    }

    private static List<net.minecraft.entity.Entity> toList(ServerWorld w) {
        List<net.minecraft.entity.Entity> l = new ArrayList<>();
        for (var e : w.iterateEntities()) l.add(e);
        return l;
    }

    private static void tick(MinecraftServer s) {
        jobs(s);
        if (PENDING.isEmpty()) return;
        long start = System.nanoTime();
        for (var e : PENDING.entrySet()) {
            var set = e.getValue();
            if (set.isEmpty()) continue;
            ServerWorld w = s.getWorld(e.getKey());
            Branch b = w == null ? null : get(s, idOf(e.getKey()));
            ServerWorld parent = b == null ? null : s.getWorld(parentKey(b));
            if (parent == null) {
                set.clear();
                continue;
            }
            for (int n = 0; !set.isEmpty() && (n == 0 || System.nanoTime() - start < 10_000_000L); n++) {
                long k = set.removeFirstLong();
                int cx = ChunkPos.getPackedX(k), cz = ChunkPos.getPackedZ(k);
                if (w.getChunkManager().isChunkLoaded(cx, cz)) copy(parent, w, w.getChunk(cx, cz));
            }
        }
    }

    /** Copy a landing spot right away (before a player or machine arrives in it). */
    static void prepare(ServerWorld w, WorldChunk c) {
        Branch b = get(w.getServer(), idOf(w.getRegistryKey()));
        ServerWorld parent = b == null ? null : w.getServer().getWorld(parentKey(b));
        if (parent != null) copy(parent, w, c);
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            for (Branch b : all(s)) open(s, b, 0);
        });
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            if (idOf(w.getRegistryKey()) >= 0) PENDING.computeIfAbsent(w.getRegistryKey(), k -> new LongLinkedOpenHashSet()).add(c.getPos().toLong());
        });
        ServerTickEvents.END_SERVER_TICK.register(Branches::tick);
        BranchBlock.initNet();
    }
}
