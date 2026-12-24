package dev.chaossuper.multiverse;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Incursions: another Earth (a shard of the Shatterverse, or a universe someone made) collides with yours.
 * Above the incursion point you can see it, the real thing, hanging upside down, its ground facing yours, coming
 * closer as the countdown runs out. Climb or fly up into it and you fall into that world (and from there, the
 * same back). Its land bleeds into yours, invaders drop out of it, and a core of crying obsidian anchors it.
 * Seal it before the worlds touch: kill invaders and strike the core. Fail and they collide.
 * It does real damage (gamerule chaossuperIncursionDamage, on by default): each world's ground bleeds into the
 * other's, land tears loose and rises into the other world, and if it isn't sealed the worlds collide, smashing the
 * other land into yours with blasts and fire. With the gamerule off, everything goes back when it ends.
 * Only admins can start one.
 */
public final class Incursion {
    private Incursion() {}

    public static final int R = 24, DEPTH = 6;
    /** The real portal (with Immersive Portals) spans the whole sky. */
    public static final int SKY = 2048;

    /** On: incursions leave real, permanent damage (the bleed stays, land is torn away, a collision wrecks both worlds). Off: everything goes back. */
    public static final GameRules.Key<GameRules.BooleanRule> DAMAGE = GameRuleRegistry.register("chaossuperIncursionDamage",
        GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

    private static boolean damages(State s) {
        return s.home.getServer().getGameRules().getBoolean(DAMAGE);
    }

    /** One side of an incursion, as seen from the other: the blocks of the other world near the point. */
    record Snapshot(List<BlockState> palette, int[] entries, int maxTop, int[] tops, BlockState[] surface) {}

    /** A world that can collide with yours: a shard, or a made universe. */
    public record Other(ServerWorld world, String name, int color) {}

    /** Extra worlds that can take part (made universes register here). */
    public static final List<java.util.function.Function<MinecraftServer, List<Other>>> SOURCES = new ArrayList<>();

    private static final class State {
        ServerWorld home, other;
        String name;
        int color;
        BlockPos point;
        int total, age;
        float seal;
        Snapshot ofOther, ofHome;
        ServerBossBar bar;
        BlockPos core;
        BlockState coreWas;
        final Map<Spot, BlockState> changed = new HashMap<>();
        final Set<UUID> invaders = new HashSet<>();
        /** Land torn loose, rising into the other world. */
        final List<net.minecraft.entity.FallingBlockEntity> debris = new ArrayList<>();
        final Map<UUID, Long> hitCool = new HashMap<>();
        /** With Immersive Portals: the real portal pair (null: our own view). */
        net.minecraft.entity.Entity[] portals;
    }

    record Spot(ServerWorld world, BlockPos pos) {}

    private static State S;

    public static boolean active() {
        return S != null;
    }

    // ------------------------------------------------------------------ network

    /** The other world as seen from `dim`: where, how high it hangs (plane), and its blocks. */
    public record ViewPayload(boolean on, String dim, String name, int color, int cx, int cz, float plane, float ref, float progress, float seal) implements CustomPayload {
        public static final Id<ViewPayload> ID = new Id<>(ChaosSuper.id("incursion_view"));
        public static final PacketCodec<RegistryByteBuf, ViewPayload> CODEC = PacketCodec.of(
            (v, b) -> {
                b.writeBoolean(v.on); b.writeString(v.dim); b.writeString(v.name); b.writeInt(v.color); b.writeInt(v.cx); b.writeInt(v.cz);
                b.writeFloat(v.plane); b.writeFloat(v.ref); b.writeFloat(v.progress); b.writeFloat(v.seal);
            },
            b -> new ViewPayload(b.readBoolean(), b.readString(), b.readString(), b.readInt(), b.readInt(), b.readInt(),
                b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** One chunk of the other world (the top of its land, run-length coded) for the 3D view. */
    public record ChunkPayload(int cx, int cz, int base, int height, int[] palette, int[] rle, String biome) implements CustomPayload {
        public static final Id<ChunkPayload> ID = new Id<>(ChaosSuper.id("incursion_chunk"));
        public static final PacketCodec<RegistryByteBuf, ChunkPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeInt(v.cx); b.writeInt(v.cz); b.writeInt(v.base); b.writeVarInt(v.height); b.writeIntArray(v.palette); b.writeIntArray(v.rle); b.writeString(v.biome); },
            b -> new ChunkPayload(b.readInt(), b.readInt(), b.readInt(), b.readVarInt(), b.readIntArray(), b.readIntArray(), b.readString()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** What's moving in the other world: {id, type, x, y, z, yaw, pitch, headYaw, bodyYaw} (+ uuid and name for players). */
    public record Ent(int id, String type, double x, double y, double z, float yaw, float pitch, float head, float body, UUID uuid, String name) {}

    public record EntitiesPayload(List<Ent> list) implements CustomPayload {
        public static final Id<EntitiesPayload> ID = new Id<>(ChaosSuper.id("incursion_entities"));
        public static final PacketCodec<RegistryByteBuf, EntitiesPayload> CODEC = PacketCodec.of(
            (v, b) -> {
                b.writeVarInt(v.list.size());
                for (Ent e : v.list) {
                    b.writeVarInt(e.id()); b.writeString(e.type()); b.writeDouble(e.x()); b.writeDouble(e.y()); b.writeDouble(e.z());
                    b.writeFloat(e.yaw()); b.writeFloat(e.pitch()); b.writeFloat(e.head()); b.writeFloat(e.body());
                    b.writeBoolean(e.uuid() != null);
                    if (e.uuid() != null) { b.writeUuid(e.uuid()); b.writeString(e.name()); }
                }
            },
            b -> {
                int n = Math.min(b.readVarInt(), 256);
                List<Ent> l = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    int id = b.readVarInt(); String t = b.readString(); double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
                    float yaw = b.readFloat(), pitch = b.readFloat(), head = b.readFloat(), body = b.readFloat();
                    UUID u = null; String nm = null;
                    if (b.readBoolean()) { u = b.readUuid(); nm = b.readString(); }
                    l.add(new Ent(id, t, x, y, z, yaw, pitch, head, body, u, nm));
                }
                return new EntitiesPayload(l);
            });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record TickPayload(float plane, float progress, float seal) implements CustomPayload {
        public static final Id<TickPayload> ID = new Id<>(ChaosSuper.id("incursion_tick"));
        public static final PacketCodec<RegistryByteBuf, TickPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeFloat(v.plane); b.writeFloat(v.progress); b.writeFloat(v.seal); },
            b -> new TickPayload(b.readFloat(), b.readFloat(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    // ------------------------------------------------------------------ sampling

    private static BlockState display(BlockState s) {
        if (s.getFluidState().isOf(net.minecraft.fluid.Fluids.WATER) && s.isOf(Blocks.WATER)) return Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();
        if (s.isOf(Blocks.LAVA)) return Blocks.MAGMA_BLOCK.getDefaultState();
        return s;
    }

    private static Snapshot sample(ServerWorld w, int cx, int cz) {
        int n = 2 * R + 1;
        int[] tops = new int[n * n];
        BlockState[] surface = new BlockState[n * n];
        for (int x = cx - R - 16; x <= cx + R + 16; x += 16) for (int z = cz - R - 16; z <= cz + R + 16; z += 16) {
            var c = w.getChunk(x >> 4, z >> 4);
            if (c instanceof net.minecraft.world.chunk.WorldChunk wc) { Shatterverse.prepare(w, wc); Universes.prepare(w, wc); }
        }
        int maxTop = w.getBottomY();
        for (int dx = 0; dx < n; dx++) for (int dz = 0; dz < n; dz++) {
            int t = w.getTopY(Heightmap.Type.WORLD_SURFACE, cx - R + dx, cz - R + dz) - 1;
            tops[dx * n + dz] = t;
            surface[dx * n + dz] = w.getBlockState(new BlockPos(cx - R + dx, t, cz - R + dz));
            maxTop = Math.max(maxTop, t);
        }
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> idx = new HashMap<>();
        List<Integer> entries = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dx = 0; dx < n; dx++) for (int dz = 0; dz < n; dz++) {
            int t = tops[dx * n + dz];
            for (int d = 0; d < DEPTH; d++) {
                int y = t - d;
                BlockState s = w.getBlockState(m.set(cx - R + dx, y, cz - R + dz));
                if (s.isAir()) continue;
                boolean exposed = d == 0;
                if (!exposed) for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int ox = dx + o[0], oz = dz + o[1];
                    if (ox < 0 || oz < 0 || ox >= n || oz >= n || tops[ox * n + oz] < y) { exposed = true; break; }
                }
                if (!exposed) continue;
                BlockState ds = display(s);
                int pi = idx.computeIfAbsent(ds, k -> { palette.add(k); return palette.size() - 1; });
                entries.add(dx | dz << 6 | d << 12 | pi << 16);
            }
        }
        return new Snapshot(palette, entries.stream().mapToInt(Integer::intValue).toArray(), maxTop, tops, surface);
    }

    /** How high the other world hangs above this one (its ground's underside). */
    private static float plane(State s, boolean fromHome) {
        float gap = 4 + 150 * (1 - Math.min(1f, s.age / (float) s.total));
        return (fromHome ? s.ofHome.maxTop() : s.ofOther.maxTop()) + gap;
    }

    private static ViewPayload view(State s, boolean fromHome) {
        String dim = (fromHome ? s.home : s.other).getRegistryKey().getValue().toString();
        // ref: the height in the other world that sits on the plane
        float ref = (fromHome ? s.ofOther : s.ofHome).maxTop() + 1;
        return new ViewPayload(true, dim, s.name, s.color, s.point.getX(), s.point.getZ(), plane(s, fromHome), ref, s.age / (float) s.total, s.seal);
    }

    private static boolean near(ServerPlayerEntity p, State s, double r) {
        return (p.getWorld() == s.home || p.getWorld() == s.other) && Math.abs(p.getX() - s.point.getX()) < r && Math.abs(p.getZ() - s.point.getZ()) < r;
    }

    private static void sendView(ServerPlayerEntity p, State s) {
        if (!ServerPlayNetworking.canSend(p, ViewPayload.ID)) return;
        STREAM.remove(p.getUuid());
        if (s == null) { ServerPlayNetworking.send(p, new ViewPayload(false, "", "", 0, 0, 0, 0, 0, 0, 0)); return; }
        ServerPlayNetworking.send(p, view(s, p.getWorld() == s.home));
        if (s.portals == null) stream(p, s);
    }

    // ------------------------------------------------------------------ streaming the other world (the 3D view)

    /** How far the 3D view reaches, in chunks from the point (13x13 chunks: the whole sky overhead). */
    public static final int VIEW_CHUNKS = 6;
    private static final Map<UUID, java.util.ArrayDeque<long[]>> STREAM = new HashMap<>();
    private static final Map<String, ChunkPayload> CACHE = new HashMap<>();

    private static void stream(ServerPlayerEntity p, State s) {
        ServerWorld src = p.getWorld() == s.home ? s.other : s.home;
        int pcx = s.point.getX() >> 4, pcz = s.point.getZ() >> 4;
        List<long[]> l = new ArrayList<>();
        for (int dx = -VIEW_CHUNKS; dx <= VIEW_CHUNKS; dx++) for (int dz = -VIEW_CHUNKS; dz <= VIEW_CHUNKS; dz++)
            l.add(new long[]{pcx + dx, pcz + dz, dx * dx + dz * dz});
        l.sort(java.util.Comparator.comparingLong(a -> a[2]));
        java.util.ArrayDeque<long[]> q = new java.util.ArrayDeque<>();
        for (long[] c : l) q.add(new long[]{c[0], c[1], src == s.home ? 0 : 1});
        STREAM.put(p.getUuid(), q);
    }

    private static ChunkPayload encode(ServerWorld w, int cx, int cz) {
        String key = w.getRegistryKey().getValue() + "/" + cx + "/" + cz;
        ChunkPayload cached = CACHE.get(key);
        if (cached != null) return cached;
        var c = w.getChunk(cx, cz);
        Shatterverse.prepare(w, c);
        Universes.prepare(w, c);
        int[] tops = new int[256];
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int t = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
            tops[lx * 16 + lz] = t;
            lo = Math.min(lo, t - 20);
            hi = Math.max(hi, t);
        }
        int base = Math.max(Math.max(lo, hi - 95), w.getBottomY());
        int height = Math.max(1, hi - base + 1);
        List<Integer> palette = new ArrayList<>();
        Map<BlockState, Integer> idx = new HashMap<>();
        List<Integer> rle = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int run = 0, last = -1;
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int t = tops[lx * 16 + lz];
            for (int y = base; y < base + height; y++) {
                BlockState st = y > t || y < t - 20 ? Blocks.AIR.getDefaultState() : c.getBlockState(m.set(cx * 16 + lx, y, cz * 16 + lz));
                int i = idx.computeIfAbsent(st, k -> { palette.add(Block.getRawIdFromState(k)); return palette.size() - 1; });
                if (i == last) run++;
                else { if (run > 0) { rle.add(run); rle.add(last); } last = i; run = 1; }
            }
        }
        if (run > 0) { rle.add(run); rle.add(last); }
        String biome = w.getBiome(new BlockPos(cx * 16 + 8, hi, cz * 16 + 8)).getKey().map(k -> k.getValue().toString()).orElse("minecraft:plains");
        ChunkPayload out = new ChunkPayload(cx, cz, base, height, palette.stream().mapToInt(Integer::intValue).toArray(),
            rle.stream().mapToInt(Integer::intValue).toArray(), biome);
        CACHE.put(key, out);
        return out;
    }

    private static void streamTick(MinecraftServer server, State s) {
        long start = System.nanoTime();
        for (var it = STREAM.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            if (p == null || !ServerPlayNetworking.canSend(p, ChunkPayload.ID)) { it.remove(); continue; }
            var q = e.getValue();
            while (!q.isEmpty() && System.nanoTime() - start < 5_000_000L) {
                long[] c = q.poll();
                ServerWorld w = c[2] == 0 ? s.home : s.other;
                try { ServerPlayNetworking.send(p, encode(w, (int) c[0], (int) c[1])); } catch (RuntimeException ex) { ChaosSuper.LOGGER.warn("Incursion view chunk failed", ex); }
            }
            if (q.isEmpty()) it.remove();
        }
        // what's moving over there
        if (s.age % 3 == 0) {
            EntitiesPayload toHome = entities(s.other, s), toOther = entities(s.home, s);
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (!near(p, s, 200) || !ServerPlayNetworking.canSend(p, EntitiesPayload.ID)) continue;
                ServerPlayNetworking.send(p, p.getWorld() == s.home ? toHome : toOther);
            }
        }
        // the land changes (bleed, tearing): refresh the view now and then
        if (s.age % 600 == 0) {
            CACHE.clear();
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) if (near(p, s, 200)) stream(p, s);
        }
    }

    private static EntitiesPayload entities(ServerWorld w, State s) {
        int r = VIEW_CHUNKS * 16 + 8;
        net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(s.point.getX() - r, w.getBottomY(), s.point.getZ() - r,
            s.point.getX() + r, w.getTopY(), s.point.getZ() + r);
        List<Ent> out = new ArrayList<>();
        for (var e : w.getEntitiesByClass(net.minecraft.entity.LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator() && !e.isInvisible())) {
            if (out.size() >= 120) break;
            boolean pl = e instanceof ServerPlayerEntity;
            out.add(new Ent(e.getId(), net.minecraft.registry.Registries.ENTITY_TYPE.getId(e.getType()).toString(), e.getX(), e.getY(), e.getZ(),
                e.getYaw(), e.getPitch(), e.getHeadYaw(), e.getBodyYaw(), pl ? e.getUuid() : null, pl ? e.getName().getString() : null));
        }
        return new EntitiesPayload(out);
    }

    // ------------------------------------------------------------------ start, stop

    public static List<Other> candidates(MinecraftServer server) {
        List<Other> out = new ArrayList<>();
        for (Shatterverse.Shard sh : Shatterverse.Shard.values()) {
            ServerWorld w = server.getWorld(sh.key);
            if (w != null) out.add(new Other(w, sh.title().getString(), sh.color.getColorValue() == null ? 0xB050FF : sh.color.getColorValue()));
        }
        for (var src : SOURCES) out.addAll(src.apply(server));
        return out;
    }

    /** Starts an incursion near this player, with `with` (null: a random world). Returns a message. */
    public static String start(ServerPlayerEntity near, Other with, int seconds) {
        if (S != null) return "An incursion is already happening.";
        ServerWorld home = near.getServerWorld();
        List<Other> all = candidates(home.getServer());
        all.removeIf(o -> o.world() == home);
        if (with == null) {
            if (all.isEmpty()) return "There's no other world to collide with.";
            with = all.get(near.getRandom().nextInt(all.size()));
        }
        double a = near.getRandom().nextDouble() * Math.PI * 2, d = near.getRandom().nextBetween(40, 90);
        int x = (int) (near.getX() + Math.cos(a) * d), z = (int) (near.getZ() + Math.sin(a) * d);
        State s = new State();
        s.home = home;
        s.other = with.world();
        s.name = with.name();
        s.color = with.color();
        s.total = Math.max(60, seconds) * 20;
        s.ofHome = sample(home, x, z);
        s.ofOther = sample(with.world(), x, z);
        int ty = home.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        s.point = new BlockPos(x, ty, z);
        s.core = s.point;
        s.coreWas = home.getBlockState(s.core);
        home.setBlockState(s.core, Blocks.CRYING_OBSIDIAN.getDefaultState());
        s.bar = new ServerBossBar(Text.literal(""), BossBar.Color.PURPLE, BossBar.Style.NOTCHED_10);
        s.bar.setThickenFog(true);
        s.bar.setDarkenSky(true);
        s.portals = PortalCompat.open(home, new Vec3d(x + 0.5, plane(s, true), z + 0.5), SKY, with.world().getRegistryKey(),
            new Vec3d(x + 0.5, s.ofOther.maxTop() + 1.5, z + 0.5));
        S = s;
        for (ServerPlayerEntity p : home.getServer().getPlayerManager().getPlayerList()) {
            if (!near(p, s, 400)) continue;
            sendView(p, s);
            if (s.portals == null && p.hasPermissionLevel(2)) for (String n : PortalCompat.note()) p.sendMessage(Text.literal(n).withColor(0xAAAAAA));
            dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "INCURSION", s.name + " is colliding with this world", s.color);
            p.playSoundToPlayer(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.8f, 0.5f);
        }
        return "Incursion with " + s.name + " at " + x + ", " + z + ".";
    }

    private static void restore(State s) {
        PortalCompat.close(s.portals);
        for (var d : s.debris) d.discard();
        s.debris.clear();
        // with damage on, the scars stay; off, everything goes back
        if (!damages(s)) for (var e : s.changed.entrySet()) e.getKey().world().setBlockState(e.getKey().pos(), e.getValue());
        s.changed.clear();
        if (s.home.getBlockState(s.core).isOf(Blocks.CRYING_OBSIDIAN)) s.home.setBlockState(s.core, s.coreWas);
        for (UUID u : s.invaders) {
            var e = s.home.getEntity(u);
            if (e != null) e.discard();
        }
    }

    public static void stop(MinecraftServer server, boolean sealed, boolean quiet) {
        State s = S;
        if (s == null) return;
        S = null;
        STREAM.clear();
        CACHE.clear();
        restore(s);
        s.bar.clearPlayers();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            sendView(p, null);
            if (quiet || !near(p, s, 300)) continue;
            if (sealed) {
                dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "INCURSION SEALED", "the worlds drift apart", s.color);
                p.addExperienceLevels(5);
                p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
                p.playSoundToPlayer(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, 1f);
            } else {
                dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "THE WORLDS COLLIDED", s.name, 0xFF3030);
                if (near(p, s, 80)) {
                    p.damage(p.getDamageSources().magic(), 16);
                    p.addVelocity(0, 1.6, 0);
                    p.velocityModified = true;
                }
                p.playSoundToPlayer(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 1.5f, 0.4f);
                if (p.getWorld() instanceof ServerWorld w)
                    w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY() + 3, p.getZ(), 6, 6, 3, 6, 0);
            }
        }
    }

    // ------------------------------------------------------------------ crossing over

    /** Up into the other world: you come out above its ground and fall onto it. */
    private static void cross(ServerPlayerEntity p, State s, boolean toOther) {
        ServerWorld to = toOther ? s.other : s.home;
        int x = (int) Math.floor(p.getX()), z = (int) Math.floor(p.getZ());
        to.getChunk(x >> 4, z >> 4);
        int y = to.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) + 10;
        if (toOther && Shatterverse.of(p.getWorld()) == null && p.getAttached(Shatterverse.HOME) == null)
            p.setAttached(Shatterverse.HOME, new Shatterverse.Home(p.getWorld().getRegistryKey().getValue(), p.getX(), p.getY() - 20, p.getZ()));
        ((ServerWorld) p.getWorld()).spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.4);
        // the other world is seen turned over (north-south flipped), so you come out where you saw yourself going
        double mz = 2 * s.point.getZ() + 1 - p.getZ();
        to.getChunk(x >> 4, (int) Math.floor(mz) >> 4);
        y = to.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, (int) Math.floor(mz)) + 10;
        p.teleportTo(new TeleportTarget(to, new Vec3d(p.getX(), y, mz), new Vec3d(0, -0.3, 0), 180 - p.getYaw(), 40, TeleportTarget.NO_OP));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 50, 0, false, false, true));
        p.fallDistance = 0;
        to.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.PLAYERS, 0.6f, 1.6f);
        sendView(p, s);
    }

    // ------------------------------------------------------------------ ticking

    private static EntityType<? extends MobEntity> invaderType(State s, int i) {
        return switch (Math.floorMod(s.name.hashCode() + i, 5)) {
            case 0 -> EntityType.VINDICATOR;
            case 1 -> EntityType.HUSK;
            case 2 -> EntityType.STRAY;
            case 3 -> EntityType.DROWNED;
            default -> EntityType.ZOMBIE;
        };
    }

    /** One column of `w` takes on the other world's ground (from its snapshot). */
    private static void bleed(State s, ServerWorld w, Snapshot theirs, net.minecraft.util.math.random.Random rnd) {
        int n = 2 * R + 1;
        double r = 3 + (R - 3) * (s.age / (float) s.total);
        double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * r;
        int dx = (int) Math.round(Math.cos(a) * d), dz = (int) Math.round(Math.sin(a) * d);
        int i = (dx + R) * n + (dz + R);
        if (i < 0 || i >= n * n) return;
        BlockState st = theirs.surface()[i];
        int x = s.point.getX() + dx, z = s.point.getZ() + dz;
        BlockPos at = new BlockPos(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        BlockState mine = w.getBlockState(at);
        if (st == null || st.isAir() || !st.getFluidState().isEmpty() || !st.isFullCube(w, at) || !mine.isFullCube(w, at)
            || (w == s.home && at.equals(s.core)) || mine.hasBlockEntity() || mine.getHardness(w, at) < 0) return;
        s.changed.putIfAbsent(new Spot(w, at.toImmutable()), mine);
        w.setBlockState(at, st);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, x + 0.5, at.getY() + 1.1, z + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
    }

    /** A block of `w`'s surface torn loose, floating up toward the other world (and gone for good). */
    private static void tear(State s, ServerWorld w, float plane, net.minecraft.util.math.random.Random rnd, float progress) {
        double r = 6 + 58 * progress;
        double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * r;
        int x = s.point.getX() + (int) Math.round(Math.cos(a) * d), z = s.point.getZ() + (int) Math.round(Math.sin(a) * d);
        BlockPos at = new BlockPos(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        BlockState st = w.getBlockState(at);
        if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity() || st.getHardness(w, at) < 0 || (w == s.home && at.equals(s.core))) return;
        if (s.debris.size() > 160) return;
        var fb = net.minecraft.entity.FallingBlockEntity.spawnFromBlock(w, at, st);
        fb.setNoGravity(true);
        fb.setVelocity((rnd.nextDouble() - 0.5) * 0.05, 0.25 + rnd.nextDouble() * 0.3 + progress * 0.3, (rnd.nextDouble() - 0.5) * 0.05);
        fb.velocityModified = true;
        fb.dropItem = false;
        s.debris.add(fb);
        if (rnd.nextInt(6) == 0) w.playSound(null, at, SoundEvents.BLOCK_GRAVEL_BREAK, SoundCategory.BLOCKS, 0.6f, 0.6f);
    }

    /** The worlds collide: the other land smashes into this one around the point, with blasts and fires. */
    private static void collide(State s, ServerWorld w, ServerWorld from) {
        var rnd = w.getRandom();
        int cx = s.point.getX(), cz = s.point.getZ(), rad = 40;
        BlockPos.Mutable m = new BlockPos.Mutable(), f = new BlockPos.Mutable();
        for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
            if (dx * dx + dz * dz > rad * rad || rnd.nextInt(3) == 0) continue;
            int x = cx + dx, z = cz + dz;
            int ty = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), fy = from.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            int depth = 2 + rnd.nextInt(5);
            for (int k = 0; k < depth; k++) {
                BlockState st = from.getBlockState(f.set(x, fy - 1 - k, z));
                m.set(x, ty - 1 - k, z);
                BlockState cur = w.getBlockState(m);
                if (st.hasBlockEntity() || cur.hasBlockEntity() || cur.getHardness(w, m) < 0 || st.getHardness(from, f) < 0) continue;
                w.setBlockState(m, st, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
        for (int i = 0; i < 9; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = rnd.nextDouble() * rad;
            int x = (int) (cx + Math.cos(a) * d), z = (int) (cz + Math.sin(a) * d);
            w.createExplosion(null, x + 0.5, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 5f + rnd.nextFloat() * 3, true, World.ExplosionSourceType.TNT);
        }
    }

    private static void tick(MinecraftServer server) {
        State s = S;
        if (s == null) return; // incursions only ever start when an admin starts one
        s.age++;
        float progress = s.age / (float) s.total;
        if (s.portals == null) streamTick(server, s);
        if (s.seal >= 100) { stop(server, true, false); return; }
        if (s.age >= s.total) {
            if (damages(s)) { collide(s, s.home, s.other); collide(s, s.other, s.home); }
            stop(server, false, false);
            return;
        }
        var rnd = s.home.getRandom();
        // the boss bar, and who sees what
        if (s.age % 20 == 1) {
            int left = (s.total - s.age) / 20;
            s.bar.setName(Text.literal("INCURSION: " + s.name + "  " + left / 60 + ":" + String.format("%02d", left % 60) + "   Sealed " + Math.round(s.seal) + "%").withColor(s.color));
            s.bar.setPercent(1 - progress);
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                boolean in = near(p, s, 256);
                if (in) s.bar.addPlayer(p); else s.bar.removePlayer(p);
                if (in && ServerPlayNetworking.canSend(p, TickPayload.ID))
                    ServerPlayNetworking.send(p, new TickPayload(plane(s, p.getWorld() == s.home), progress, s.seal));
            }
        }
        // with a real portal: it sinks closer (and you just pass through it)
        if (s.portals != null && s.age % 20 == 0)
            PortalCompat.move(s.portals, new Vec3d(s.point.getX() + 0.5, plane(s, true), s.point.getZ() + 0.5));
        // crossing over (and the view following you between worlds)
        if (s.portals == null && s.age % 4 == 0) for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!near(p, s, VIEW_CHUNKS * 16) || p.isSpectator()) continue;
            boolean atHome = p.getWorld() == s.home;
            if (p.getY() + p.getHeight() >= plane(s, atHome) - 0.6) cross(p, s, atHome);
        }
        // the bleed: each world's ground replacing the other's, spreading out from the point
        int bleeds = 1 + (int) (progress * 3);
        for (int k = 0; k < bleeds && s.age % 4 == 0; k++) {
            bleed(s, s.home, s.ofOther, rnd);
            bleed(s, s.other, s.ofHome, rnd);
        }
        // the land tearing loose and rising into the other world
        if (damages(s) && s.age % Math.max(2, 12 - (int) (progress * 10)) == 0) {
            tear(s, s.home, plane(s, true), rnd, progress);
            tear(s, s.other, plane(s, false), rnd, progress);
        }
        s.debris.removeIf(d -> {
            boolean gone = !d.isAlive() || d.getY() > plane(s, d.getWorld() == s.home) - 1.5;
            if (gone) d.discard();
            return gone;
        });
        // invaders, dropping out of the other world
        s.invaders.removeIf(u -> { var e = s.home.getEntity(u); return e == null || !e.isAlive(); });
        if (s.age % 160 == 40 && s.invaders.size() < 10) {
            for (int k = 0; k < 2; k++) {
                MobEntity m = invaderType(s, rnd.nextInt(5)).create(s.home);
                if (m == null) continue;
                double x = s.point.getX() + rnd.nextBetween(-R + 4, R - 4) + 0.5, z = s.point.getZ() + rnd.nextBetween(-R + 4, R - 4) + 0.5;
                m.refreshPositionAndAngles(x, plane(s, true) - 2, z, rnd.nextFloat() * 360, 0);
                m.initialize(s.home, s.home.getLocalDifficulty(m.getBlockPos()), SpawnReason.EVENT, null);
                m.setCustomName(Text.literal(s.name + " invader").withColor(s.color));
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 400, 0));
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 400, 0));
                m.addCommandTag("chaossuper_invader");
                s.home.spawnEntity(m);
                s.invaders.add(m.getUuid());
            }
        }
        // the seam: sparks where the worlds meet, and the core pulsing
        if (s.age % 3 == 0) {
            float pl = plane(s, true);
            s.home.spawnParticles(ParticleTypes.PORTAL, s.point.getX() + rnd.nextBetween(-R, R), pl - 0.5, s.point.getZ() + rnd.nextBetween(-R, R), 6, 2, 0.2, 2, 0.4);
            s.home.spawnParticles(ParticleTypes.REVERSE_PORTAL, s.core.getX() + 0.5, s.core.getY() + 1.2, s.core.getZ() + 0.5, 3, 0.3, 0.4, 0.3, 0.05);
        }
        if (s.age % 100 == 0) s.home.playSound(null, s.core, SoundEvents.BLOCK_BEACON_AMBIENT, SoundCategory.HOSTILE, 2f, 0.5f);
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(ViewPayload.ID, ViewPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TickPayload.ID, TickPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ChunkPayload.ID, ChunkPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EntitiesPayload.ID, EntitiesPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(Incursion::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop(server, false, true));
        ServerLifecycleEvents.SERVER_STARTED.register(server -> { for (ServerWorld w : server.getWorlds()) PortalCompat.sweep(w); });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            State s = S;
            if (s != null && e.getCommandTags().contains("chaossuper_invader") && s.invaders.remove(e.getUuid())) {
                s.seal = Math.min(100, s.seal + 6);
                s.home.spawnParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1, e.getZ(), 30, 0.3, 0.6, 0.3, 0.3);
            }
        });
        // strike the core to push the worlds apart (it can't be broken)
        AttackBlockCallback.EVENT.register((p, w, hand, pos, dir) -> {
            State s = S;
            if (s == null || w != s.home || !pos.equals(s.core)) return ActionResult.PASS;
            if (!w.isClient) {
                long now = s.home.getTime();
                if (s.hitCool.getOrDefault(p.getUuid(), 0L) <= now) {
                    s.hitCool.put(p.getUuid(), now + 6);
                    s.seal = Math.min(100, s.seal + 0.8f);
                    s.home.spawnParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.3);
                    s.home.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, SoundCategory.PLAYERS, 1f, 0.6f);
                }
            }
            return ActionResult.FAIL;
        });
        PlayerBlockBreakEvents.BEFORE.register((w, p, pos, st, be) -> S == null || w != S.home || !pos.equals(S.core));
    }

    /** Called when a player changes world or joins: the right view for where they are. */
    public static void refresh(ServerPlayerEntity p) {
        if (S != null && near(p, S, 400)) sendView(p, S);
        else sendView(p, null);
    }
}
