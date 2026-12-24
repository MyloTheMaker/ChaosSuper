package dev.chaossuper.multiverse;

import dev.chaossuper.ChaosSuper;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtLongArray;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Universes players make. There are 8 slots, each a world that starts as an alternate take on your own Earth (same
 * land, same seed) and is reshaped by the rules its maker chose at the Universe Forge as its land first loads:
 * what the ground, stone, water and leaves are made of, a twist (craters, pillars, a flood, crystals), the sky's
 * colours, gravity, and whether monsters live there. Travel with the Universe Key the Forge gives you; made universes
 * can also take part in incursions.
 */
public final class Universes {
    private Universes() {}

    public static final int SLOTS = 8;

    public static final String[] GROUND = {"keep", "sand", "snow_block", "mycelium", "crimson_nylium", "warped_nylium", "moss_block", "end_stone",
        "amethyst_block", "red_sand", "podzol", "packed_ice", "mud", "white_concrete", "black_concrete", "glowstone"};
    public static final String[] STONE = {"keep", "deepslate", "blackstone", "end_stone", "netherrack", "sandstone", "prismarine", "obsidian",
        "quartz_block", "calcite", "tuff", "purpur_block", "red_sandstone", "basalt"};
    public static final String[] WATER = {"keep", "lava", "ice", "air"};
    public static final String[] LEAVES = {"keep", "cherry_leaves", "azalea_leaves", "nether_wart_block", "warped_wart_block", "amethyst_block", "glowstone", "air"};
    public static final String[] TWISTS = {"None", "Craters", "Pillars", "Flooded", "Crystals"};

    public static RegistryKey<World> key(int slot) {
        return RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("universe_" + (slot + 1)));
    }

    /** Which slot this world is (-1: not a made universe). */
    public static int slotOf(World w) {
        Identifier id = w.getRegistryKey().getValue();
        if (!id.getNamespace().equals(ChaosSuper.MOD_ID) || !id.getPath().startsWith("universe_")) return -1;
        try { return Integer.parseInt(id.getPath().substring(9)) - 1; } catch (NumberFormatException e) { return -1; }
    }

    // ------------------------------------------------------------------ saved data

    static final class Data extends PersistentState {
        final NbtCompound[] slots = new NbtCompound[SLOTS];
        private static final Type<Data> TYPE = new Type<>(Data::new, Data::read, null);

        static Data of(MinecraftServer s) {
            return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_universes");
        }

        static Data read(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            Data d = new Data();
            for (int i = 0; i < SLOTS; i++) if (n.contains("u" + i)) d.slots[i] = n.getCompound("u" + i);
            return d;
        }

        @Override
        public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            for (int i = 0; i < SLOTS; i++) if (slots[i] != null) n.put("u" + i, slots[i]);
            return n;
        }
    }

    static final class Built extends PersistentState {
        final LongOpenHashSet done = new LongOpenHashSet();
        private static final Type<Built> TYPE = new Type<>(Built::new, Built::read, null);

        static Built of(ServerWorld w) {
            return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_universe_built");
        }

        static Built read(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            Built b = new Built();
            for (long k : n.getLongArray("Done")) b.done.add(k);
            return b;
        }

        @Override
        public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            n.put("Done", new NbtLongArray(done.toLongArray()));
            return n;
        }
    }

    public static NbtCompound settings(MinecraftServer s, int slot) {
        return slot < 0 || slot >= SLOTS ? null : Data.of(s).slots[slot];
    }

    // ------------------------------------------------------------------ network

    /** Server to clients: every made universe ({u0: settings, ...}). */
    public record ListPayload(NbtCompound all) implements CustomPayload {
        public static final Id<ListPayload> ID = new Id<>(ChaosSuper.id("universes"));
        public static final PacketCodec<RegistryByteBuf, ListPayload> CODEC = PacketCodec.of((v, b) -> b.writeNbt(v.all), b -> new ListPayload(b.readNbt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client to server: 0 make (settings), 1 travel (slot), 2 unmake (slot), 3 a new key (slot). */
    public record ActionPayload(int action, int slot, NbtCompound settings) implements CustomPayload {
        public static final Id<ActionPayload> ID = new Id<>(ChaosSuper.id("universe_action"));
        public static final PacketCodec<RegistryByteBuf, ActionPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.action); b.writeVarInt(v.slot); b.writeNbt(v.settings); },
            b -> new ActionPayload(b.readVarInt(), b.readVarInt(), b.readNbt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static NbtCompound all(MinecraftServer s) {
        NbtCompound n = new NbtCompound();
        Data d = Data.of(s);
        for (int i = 0; i < SLOTS; i++) if (d.slots[i] != null) n.put("u" + i, d.slots[i]);
        return n;
    }

    private static void broadcast(MinecraftServer s) {
        ListPayload out = new ListPayload(all(s));
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) if (ServerPlayNetworking.canSend(p, ListPayload.ID)) ServerPlayNetworking.send(p, out);
    }

    private static int clampIdx(NbtCompound n, String k, int len) {
        return Math.floorMod(n.getInt(k), len);
    }

    /** Clean the settings a client sent (and stamp the maker). */
    private static NbtCompound clean(NbtCompound in, ServerPlayerEntity maker) {
        NbtCompound n = new NbtCompound();
        String name = in.getString("name").replaceAll("[^\\p{L}\\p{N} '\\-]", "").trim();
        n.putString("name", name.isEmpty() ? "Universe" : name.substring(0, Math.min(32, name.length())));
        n.putInt("ground", clampIdx(in, "ground", GROUND.length));
        n.putInt("stone", clampIdx(in, "stone", STONE.length));
        n.putInt("water", clampIdx(in, "water", WATER.length));
        n.putInt("leaves", clampIdx(in, "leaves", LEAVES.length));
        n.putInt("twist", clampIdx(in, "twist", TWISTS.length));
        n.putInt("top", in.getInt("top") & 0xFFFFFF);
        n.putInt("bottom", in.getInt("bottom") & 0xFFFFFF);
        n.putBoolean("sky", in.getBoolean("sky"));
        n.putBoolean("stars", in.getBoolean("stars"));
        n.putFloat("gravity", Math.max(0.2f, Math.min(2f, in.getFloat("gravity") == 0 ? 1f : in.getFloat("gravity"))));
        n.putBoolean("peaceful", in.getBoolean("peaceful"));
        n.putInt("color", in.getInt("color") & 0xFFFFFF);
        n.putString("maker", maker.getName().getString());
        n.putUuid("makerId", maker.getUuid());
        return n;
    }

    // ------------------------------------------------------------------ keys and travel

    public static ItemStack key(int slot, NbtCompound set) {
        ItemStack st = new ItemStack(dev.chaossuper.item.ModItems.UNIVERSE_KEY);
        NbtCompound t = new NbtCompound();
        t.putInt("universe", slot);
        st.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(t));
        st.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Key to " + set.getString("name")).withColor(set.getInt("color") == 0 ? 0xB050FF : set.getInt("color")));
        return st;
    }

    public static int keySlot(ItemStack st) {
        NbtComponent c = st.get(DataComponentTypes.CUSTOM_DATA);
        return c == null || !c.copyNbt().contains("universe") ? -1 : c.copyNbt().getInt("universe");
    }

    public static void travel(ServerPlayerEntity p, int slot) {
        MinecraftServer s = p.getServer();
        NbtCompound set = settings(s, slot);
        ServerWorld w = s.getWorld(key(slot));
        if (set == null || w == null) { p.sendMessage(Text.literal("That universe doesn't exist any more."), true); return; }
        if (Shatterverse.of(p.getWorld()) == null && slotOf(p.getWorld()) < 0)
            p.setAttached(Shatterverse.HOME, new Shatterverse.Home(p.getWorld().getRegistryKey().getValue(), p.getX(), p.getY(), p.getZ()));
        int x = (int) p.getX(), z = (int) p.getZ();
        WorldChunk c = w.getChunk(x >> 4, z >> 4);
        prepare(w, c);
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
        BlockPos at = new BlockPos(x, Math.max(y, w.getSeaLevel() + 1), z);
        if (!w.getBlockState(at.down()).isSolidBlock(w, at.down())) w.setBlockState(at.down(), Blocks.AMETHYST_BLOCK.getDefaultState());
        ((ServerWorld) p.getWorld()).spawnParticles(net.minecraft.particle.ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.3);
        p.teleportTo(new TeleportTarget(w, Vec3d.ofBottomCenter(at), Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        w.playSound(null, at, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.PLAYERS, 0.6f, 1.4f);
        p.sendMessage(Text.literal("Welcome to " + set.getString("name") + " (made by " + set.getString("maker") + "). Sneak-use the key to go home."), true);
    }

    // ------------------------------------------------------------------ shaping

    private static BlockState block(String id) {
        return Registries.BLOCK.get(Identifier.ofVanilla(id)).getDefaultState();
    }

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static final java.util.Map<RegistryKey<World>, LongArrayFIFOQueue> PENDING = new java.util.HashMap<>();

    public static void prepare(ServerWorld w, WorldChunk c) {
        int slot = slotOf(w);
        NbtCompound set = slot < 0 ? null : settings(w.getServer(), slot);
        if (set == null) return;
        Built b = Built.of(w);
        if (!b.done.add(c.getPos().toLong())) return;
        b.markDirty();
        shape(w, c, set);
    }

    private static void shape(ServerWorld w, WorldChunk c, NbtCompound set) {
        if (set.getBoolean("imported")) return; // an imported world stays exactly as it was
        int gi = set.getInt("ground"), si = set.getInt("stone"), wi = set.getInt("water"), li = set.getInt("leaves"), tw = set.getInt("twist");
        BlockState ground = gi == 0 ? null : block(GROUND[gi]), stone = si == 0 ? null : block(STONE[si]);
        BlockState water = wi == 0 ? null : block(WATER[wi]), leaves = li == 0 ? null : block(LEAVES[li]);
        Random r = Random.create(c.getPos().toLong() * 6364136223846793005L + w.getSeed());
        int bx = c.getPos().getStartX(), bz = c.getPos().getStartZ(), bottom = w.getBottomY(), sea = w.getSeaLevel();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int top = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
            boolean surfaced = false;
            for (int y = top; y >= Math.max(bottom, Math.min(top, sea) - 48); y--) {
                m.set(bx + lx, y, bz + lz);
                BlockState s = c.getBlockState(m);
                if (s.isAir()) continue;
                BlockState to = null;
                if (s.isIn(BlockTags.LEAVES)) to = leaves;
                else if (!s.getFluidState().isEmpty() && s.getFluidState().isIn(net.minecraft.registry.tag.FluidTags.WATER)) {
                    if (water != null) to = water;
                } else if (!surfaced && s.isOpaqueFullCube(w, m) && !s.isIn(BlockTags.LOGS)) {
                    surfaced = true;
                    if (ground != null && (s.isIn(BlockTags.DIRT) || s.isIn(BlockTags.SAND) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.SNOW_BLOCK) || s.isOf(Blocks.STONE)))
                        to = ground;
                } else if (stone != null && (s.isIn(BlockTags.BASE_STONE_OVERWORLD) || s.isOf(Blocks.DIRT) && y < top - 4)) to = stone;
                if (to != null && to != s) w.setBlockState(m, to, FLAGS);
            }
        }
        int topC = c.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, 8, 8);
        BlockState fill = stone != null ? stone : Blocks.STONE.getDefaultState();
        switch (tw) {
            case 1 -> { // craters
                if (r.nextInt(5) != 0) break;
                int cx = bx + 4 + r.nextInt(8), cz = bz + 4 + r.nextInt(8), rad = 3 + r.nextInt(4);
                int cy = c.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, cx - bx, cz - bz);
                for (int dx = -rad; dx <= rad; dx++) for (int dy = -rad; dy <= rad; dy++) for (int dz = -rad; dz <= rad; dz++)
                    if (dx * dx + dy * dy + dz * dz <= rad * rad) w.setBlockState(m.set(cx + dx, cy + dy, cz + dz), Blocks.AIR.getDefaultState(), FLAGS);
            }
            case 2 -> { // pillars
                if (r.nextInt(4) != 0) break;
                int px = bx + 3 + r.nextInt(10), pz = bz + 3 + r.nextInt(10), h = 10 + r.nextInt(30), rad = 1 + r.nextInt(2);
                int py = c.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, px - bx, pz - bz);
                for (int y = py - 2; y < py + h; y++) for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++)
                    if (dx * dx + dz * dz <= rad * rad + 1) w.setBlockState(m.set(px + dx, y, pz + dz), fill, FLAGS);
            }
            case 3 -> { // flooded
                BlockState f = water != null ? water : Blocks.WATER.getDefaultState();
                if (f.isAir()) break;
                for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++)
                    for (int y = c.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, lx, lz); y <= sea + 12; y++)
                        if (w.getBlockState(m.set(bx + lx, y, bz + lz)).isAir()) w.setBlockState(m, f, FLAGS);
            }
            case 4 -> { // crystals
                for (int k = 0; k < 5; k++) {
                    int x = bx + r.nextInt(16), z = bz + r.nextInt(16);
                    int y = c.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x - bx, z - bz);
                    for (int h = 0; h < 2 + r.nextInt(4); h++) w.setBlockState(m.set(x, y + h, z), Blocks.AMETHYST_BLOCK.getDefaultState(), FLAGS);
                    w.setBlockState(m.set(x, m.getY() + 1, z), Blocks.AMETHYST_CLUSTER.getDefaultState(), FLAGS);
                }
            }
            default -> {}
        }
    }

    private static void tick(MinecraftServer s) {
        long start = System.nanoTime();
        for (var e : PENDING.entrySet()) {
            ServerWorld w = s.getWorld(e.getKey());
            if (w == null) continue;
            NbtCompound set = settings(s, slotOf(w));
            var q = e.getValue();
            if (set == null) { q.clear(); continue; }
            Built b = Built.of(w);
            while (!q.isEmpty() && System.nanoTime() - start < 4_000_000L) {
                long k = q.dequeueLong();
                int cx = ChunkPos.getPackedX(k), cz = ChunkPos.getPackedZ(k);
                if (b.done.contains(k) || !w.getChunkManager().isChunkLoaded(cx, cz)) continue;
                try { shape(w, w.getChunk(cx, cz), set); } catch (RuntimeException ex) { ChaosSuper.LOGGER.warn("Couldn't shape universe chunk {}, {}", cx, cz, ex); }
                b.done.add(k);
                b.markDirty();
            }
        }
        // gravity, while you're in one
        if (s.getTicks() % 20 == 0) for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            var inst = p.getAttributeInstance(EntityAttributes.GENERIC_GRAVITY);
            if (inst == null) continue;
            NbtCompound set = settings(s, slotOf(p.getWorld()));
            float g = set == null ? 1f : set.getFloat("gravity");
            var cur = inst.getModifier(GRAVITY);
            if (g == 1f) { if (cur != null) inst.removeModifier(GRAVITY); }
            else if (cur == null || cur.value() != g - 1) {
                inst.removeModifier(GRAVITY);
                inst.addTemporaryModifier(new EntityAttributeModifier(GRAVITY, g - 1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    private static final Identifier GRAVITY = ChaosSuper.id("universe_gravity");

    // ------------------------------------------------------------------ importing another world (admins)

    private static final java.util.Set<Integer> IMPORTING = new java.util.HashSet<>();

    /** The folder a slot's land is saved in. */
    static java.nio.file.Path folder(MinecraftServer s, int slot) {
        return net.minecraft.world.dimension.DimensionType.getSaveDirectory(key(slot), s.getSavePath(net.minecraft.util.WorldSavePath.ROOT));
    }

    private static boolean unused(MinecraftServer s, int slot) {
        if (Data.of(s).slots[slot] != null || IMPORTING.contains(slot) || s.getWorld(key(slot)) == null) return false;
        ServerWorld w = s.getWorld(key(slot));
        if (!w.getPlayers().isEmpty() || !Built.of(w).done.isEmpty()) return false;
        java.nio.file.Path reg = folder(s, slot).resolve("region");
        try (var st = java.nio.file.Files.list(reg)) {
            return st.findAny().isEmpty();
        } catch (java.io.IOException e) {
            return true; // no region folder: never been visited
        }
    }

    /** Where to look for a world to import: the server's chaossuper_imports folder, then (singleplayer) the saves folder. */
    static java.nio.file.Path source(MinecraftServer s, String name) {
        java.nio.file.Path run = s.getRunDirectory();
        for (java.nio.file.Path base : List.of(run.resolve("chaossuper_imports"), run.resolve("saves"))) {
            java.nio.file.Path p = base.resolve(name).normalize();
            if (p.startsWith(base) && java.nio.file.Files.isDirectory(p)) return p;
        }
        return null;
    }

    /**
     * Copies another world's land (its overworld, nether or end: region, entity and POI files) into an unused slot,
     * as an alternate universe you can visit with a Universe Key or collide in an incursion. Older worlds are upgraded
     * by the game as their chunks load. The copy runs in the background; the source is only read.
     */
    public static String importWorld(ServerPlayerEntity by, String folderName, String dim, String name) {
        MinecraftServer s = by.getServer();
        java.nio.file.Path src = source(s, folderName);
        if (src == null) return "No world folder called \"" + folderName + "\" in chaossuper_imports/ (or saves/).";
        java.nio.file.Path from = switch (dim) { case "nether" -> src.resolve("DIM-1"); case "end" -> src.resolve("DIM1"); default -> src; };
        if (!java.nio.file.Files.isDirectory(from.resolve("region"))) return "That world has no " + dim + " land to import (no region folder).";
        int sl = reserve(s);
        if (sl < 0) return "No unused universe slot is left (imports need a slot that's never been visited).";
        String title = name == null || name.isBlank() ? folderName : name;
        copyIn(by, sl, from, title, folderName + " (" + dim + ")", null);
        return "Importing " + folderName + " (" + dim + ") into universe slot " + (sl + 1) + "...";
    }

    /** Claims a never-visited slot for an import (-1: none left). */
    static int reserve(MinecraftServer s) {
        for (int i = 0; i < SLOTS; i++) if (unused(s, i)) { IMPORTING.add(i); return i; }
        return -1;
    }

    static void unreserve(int slot) {
        IMPORTING.remove(slot);
    }

    /**
     * Copies a world folder's land (region, entities, poi) into the reserved slot in the background, then registers it
     * and hands `by` its key. `cleanup` (may be null) runs afterwards (deleting an upload's staging folder).
     */
    static void copyIn(ServerPlayerEntity by, int sl, java.nio.file.Path from, String title, String sourceLabel, Runnable cleanup) {
        MinecraftServer s = by.getServer();
        java.nio.file.Path to = folder(s, sl);
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                for (String sub : List.of("region", "entities", "poi")) {
                    java.nio.file.Path a = from.resolve(sub);
                    if (!java.nio.file.Files.isDirectory(a)) continue;
                    java.nio.file.Path b = to.resolve(sub);
                    java.nio.file.Files.createDirectories(b);
                    try (var st = java.nio.file.Files.list(a)) {
                        for (java.nio.file.Path f : (Iterable<java.nio.file.Path>) st::iterator)
                            if (f.getFileName().toString().endsWith(".mca"))
                                java.nio.file.Files.copy(f, b.resolve(f.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }).whenComplete((v, err) -> s.execute(() -> {
            IMPORTING.remove(sl);
            if (cleanup != null) cleanup.run();
            if (err != null) {
                ChaosSuper.LOGGER.warn("Universe import failed", err);
                by.sendMessage(Text.literal("The import failed: " + err.getMessage()));
                return;
            }
            NbtCompound set = new NbtCompound();
            set.putString("name", title.substring(0, Math.min(32, title.length())));
            set.putBoolean("imported", true);
            set.putString("source", sourceLabel);
            set.putFloat("gravity", 1f);
            set.putInt("color", 0x40C0FF);
            set.putString("maker", by.getName().getString());
            set.putUuid("makerId", by.getUuid());
            Data d = Data.of(s);
            d.slots[sl] = set;
            d.markDirty();
            broadcast(s);
            by.giveItemStack(key(sl, set));
            by.sendMessage(Text.literal("Imported " + sourceLabel + " as the universe \"" + set.getString("name") + "\" (slot " + (sl + 1) + "). Here's its key."));
        }));
    }

    public static List<String> describe(MinecraftServer s) {
        List<String> out = new ArrayList<>();
        Data d = Data.of(s);
        for (int i = 0; i < SLOTS; i++) {
            NbtCompound n = d.slots[i];
            out.add((i + 1) + ": " + (n == null ? (IMPORTING.contains(i) ? "(importing...)" : "(empty)")
                : n.getString("name") + " by " + n.getString("maker") + (n.getBoolean("imported") ? ", imported from " + n.getString("source") : "")));
        }
        return out;
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(ListPayload.ID, ListPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ActionPayload.ID, ActionPayload.CODEC);
        ServerChunkEvents.CHUNK_LOAD.register((w, chunk) -> {
            int slot = slotOf(w);
            if (slot < 0 || settings(w.getServer(), slot) == null || Built.of(w).done.contains(chunk.getPos().toLong())) return;
            PENDING.computeIfAbsent(w.getRegistryKey(), k -> new LongArrayFIFOQueue()).enqueue(chunk.getPos().toLong());
        });
        ServerTickEvents.END_SERVER_TICK.register(Universes::tick);
        ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
            if (e instanceof HostileEntity && !e.getCommandTags().contains("chaossuper_invader")) {
                NbtCompound set = settings(w.getServer(), slotOf(w));
                if (set != null && set.getBoolean("peaceful")) e.discard();
            }
        });
        ServerPlayConnectionEvents.JOIN.register((h, snd, s) -> s.execute(() -> {
            if (ServerPlayNetworking.canSend(h.player, ListPayload.ID)) ServerPlayNetworking.send(h.player, new ListPayload(all(s)));
        }));
        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            MinecraftServer s = ctx.server();
            Data d = Data.of(s);
            switch (pl.action()) {
                case 0 -> { // make
                    int free = -1;
                    for (int i = 0; i < SLOTS; i++) if (d.slots[i] == null && s.getWorld(key(i)) != null) { free = i; break; }
                    if (free < 0) { p.sendMessage(Text.literal("All " + SLOTS + " universes are taken: unmake one first."), true); return; }
                    if (!p.isCreative()) {
                        int at = -1;
                        for (int i = 0; i < p.getInventory().size(); i++) if (p.getInventory().getStack(i).isOf(dev.chaossuper.item.ModItems.PRISM_SHARD)) { at = i; break; }
                        if (at < 0) { p.sendMessage(Text.literal("Making a universe takes a Prism Shard."), true); return; }
                        p.getInventory().getStack(at).decrement(1);
                    }
                    NbtCompound set = clean(pl.settings(), p);
                    d.slots[free] = set;
                    d.markDirty();
                    // anything already loaded there gets reshaped as it's seen again (only ever-unseen land changes)
                    p.giveItemStack(key(free, set));
                    broadcast(s);
                    p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.PLAYERS, 0.8f, 1.2f);
                    dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, set.getString("name").toUpperCase(), "a new universe", set.getInt("color") == 0 ? 0xB050FF : set.getInt("color"));
                }
                case 1 -> travel(p, pl.slot());
                case 2 -> { // unmake (its maker, or an op)
                    NbtCompound set = settings(s, pl.slot());
                    if (set == null) return;
                    if (!p.hasPermissionLevel(2) && !(set.containsUuid("makerId") && set.getUuid("makerId").equals(p.getUuid()))) {
                        p.sendMessage(Text.literal("Only its maker (or an op) can unmake it."), true);
                        return;
                    }
                    ServerWorld w = s.getWorld(key(pl.slot()));
                    if (w != null) for (ServerPlayerEntity o : new ArrayList<>(w.getPlayers())) Shatterverse.home(o);
                    d.slots[pl.slot()] = null;
                    d.markDirty();
                    broadcast(s);
                    p.sendMessage(Text.literal("Unmade " + set.getString("name") + ". (Land already explored there stays as it was.)"), true);
                }
                case 3 -> {
                    NbtCompound set = settings(s, pl.slot());
                    if (set != null) p.giveItemStack(key(pl.slot(), set));
                }
                default -> {}
            }
        }));
        // made universes can collide with yours too
        Incursion.SOURCES.add(s -> {
            List<Incursion.Other> out = new ArrayList<>();
            Data d = Data.of(s);
            for (int i = 0; i < SLOTS; i++) {
                ServerWorld w = s.getWorld(key(i));
                if (d.slots[i] != null && w != null)
                    out.add(new Incursion.Other(w, d.slots[i].getString("name"), d.slots[i].getInt("color") == 0 ? 0xB050FF : d.slots[i].getInt("color")));
            }
            return out;
        });
    }
}
