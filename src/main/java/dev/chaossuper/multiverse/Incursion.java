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
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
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
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Incursions: another Earth (a Shatterverse shard, or a universe someone made) collides with yours, everywhere.
 * The whole sky is the other world, turned over, its ground facing yours (each player is streamed the other world's
 * land and creatures around wherever they are, loading it as they go), sinking lower as the countdown runs. Gravity
 * weakens as the worlds close in, both pulling at you. Reach its ground and you fall into it.
 * Around every player its land bleeds into yours, the ground tears loose and rises into it, and invaders drop out.
 * Seal it at the core (strike it, kill invaders) before the worlds touch. If they do, they collide wherever anyone is.
 * Damage is real and permanent (gamerule chaossuperIncursionDamage, on by default; off puts every block back).
 * Only admins can start one.
 */
public final class Incursion {
    private Incursion() {}

    /** Chunks streamed around each player, each way (17x17). */
    public static final int VIEW_CHUNKS = 8;

    public static final GameRules.Key<GameRules.BooleanRule> DAMAGE = GameRuleRegistry.register("chaossuperIncursionDamage",
        GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

    /** A world that can collide with yours: a shard, or a made universe. */
    public record Other(ServerWorld world, String name, int color) {}

    /** Extra worlds that can take part (made universes register here). */
    public static final List<Function<MinecraftServer, List<Other>>> SOURCES = new ArrayList<>();

    record Spot(ServerWorld world, BlockPos pos) {}

    private static final class Viewer {
        final Set<Long> sent = new HashSet<>(), queued = new HashSet<>();
        final ArrayDeque<long[]> queue = new ArrayDeque<>();
        int inflight;
        ServerWorld src;
    }

    private static final class State {
        ServerWorld home, other;
        String name;
        int color;
        BlockPos point;
        /** The mirror line: the other world is turned over about z = pz (a chunk boundary, so chunks map onto chunks). */
        int pz;
        int total, age;
        float seal;
        ServerBossBar bar;
        BlockPos core;
        BlockState coreWas;
        final Map<Spot, BlockState> changed = new HashMap<>();
        final Set<UUID> invaders = new HashSet<>();
        final Map<UUID, Long> hitCool = new HashMap<>();
        final List<FallingBlockEntity> debris = new ArrayList<>();
        final Map<UUID, Viewer> viewers = new HashMap<>();
        /** Chunks of the far world's ground falling onto this one: {entity, last x, y, z}. */
        final List<Object[]> meteors = new ArrayList<>();
        UUID herald;
        boolean heraldCame;
    }

    private static State S;

    public static boolean active() {
        return S != null;
    }

    private static boolean damages(State s) {
        return s.home.getServer().getGameRules().getBoolean(DAMAGE);
    }

    // ------------------------------------------------------------------ network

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

    // ------------------------------------------------------------------ geometry

    private static float progress(State s) {
        return Math.min(1f, s.age / (float) s.total);
    }

    /** How high the other world's "sea level" hangs over `w`: high in the sky at first, down to near the ground at the end. */
    static float plane(State s, ServerWorld w) {
        float top = Math.min(w.getTopY() - 4, 300), low = w.getSeaLevel() + 24;
        return top - (top - low) * progress(s);
    }

    /** The height in the far world that sits on the plane (its sea level). */
    static float ref(State s, ServerWorld viewerWorld) {
        return (viewerWorld == s.home ? s.other : s.home).getSeaLevel();
    }

    static ServerWorld far(State s, ServerWorld w) {
        return w == s.home ? s.other : s.home;
    }

    /** The column in the far world that hangs over (x, z). */
    static int mirrorZ(State s, int z) {
        return 2 * s.pz - 1 - z;
    }

    /** Where the far world's ground is drawn over (x, z) in `w` (or the plane, if that land isn't loaded). */
    private static float groundAbove(State s, ServerWorld w, int x, int z) {
        ServerWorld f = far(s, w);
        int mz = mirrorZ(s, z);
        float p = plane(s, w);
        if (!f.getChunkManager().isChunkLoaded(x >> 4, mz >> 4)) return p;
        int top = f.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, mz);
        return p + (ref(s, w) - top);
    }

    private static boolean involved(ServerPlayerEntity p, State s) {
        return p.getWorld() == s.home || p.getWorld() == s.other;
    }

    private static ViewPayload view(State s, ServerWorld w) {
        return new ViewPayload(true, w.getRegistryKey().getValue().toString(), s.name, s.color, s.point.getX(), s.pz, plane(s, w), ref(s, w), progress(s), s.seal);
    }

    private static void sendView(ServerPlayerEntity p, State s) {
        if (!ServerPlayNetworking.canSend(p, ViewPayload.ID)) return;
        if (s == null || !involved(p, s)) {
            ServerPlayNetworking.send(p, new ViewPayload(false, "", "", 0, 0, 0, 0, 0, 0, 0));
            if (s != null) s.viewers.remove(p.getUuid());
            return;
        }
        ServerPlayNetworking.send(p, view(s, p.getServerWorld()));
        Viewer v = new Viewer();
        v.src = far(s, p.getServerWorld());
        s.viewers.put(p.getUuid(), v);
    }

    // ------------------------------------------------------------------ streaming the far world around each player

    private static final Map<String, ChunkPayload> CACHE = new HashMap<>();

    private static ChunkPayload encode(ServerWorld w, WorldChunk c) {
        int cx = c.getPos().x, cz = c.getPos().z;
        String key = w.getRegistryKey().getValue() + "/" + cx + "/" + cz;
        ChunkPayload cached = CACHE.get(key);
        if (cached != null) return cached;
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
        if (CACHE.size() > 4000) CACHE.clear();
        CACHE.put(key, out);
        return out;
    }

    private static void streamTick(MinecraftServer server, State s) {
        int dist = Math.min(VIEW_CHUNKS, server.getPlayerManager().getViewDistance());
        for (var it = s.viewers.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            Viewer v = e.getValue();
            if (p == null || !involved(p, s) || far(s, p.getServerWorld()) != v.src) { it.remove(); continue; }
            // what should be around them (over their heads: the mirrored chunks)
            if (s.age % 10 == 0) {
                int pcx = p.getBlockX() >> 4, pcz = mirrorZ(s, p.getBlockZ()) >> 4;
                v.sent.removeIf(k -> { int x = (int) (k >> 32), z = (int) (long) k; return Math.abs(x - pcx) > dist + 2 || Math.abs(z - pcz) > dist + 2; });
                List<long[]> want = new ArrayList<>();
                for (int dx = -dist; dx <= dist; dx++) for (int dz = -dist; dz <= dist; dz++) {
                    long k = (long) (pcx + dx) << 32 | ((pcz + dz) & 0xFFFFFFFFL);
                    if (!v.sent.contains(k) && !v.queued.contains(k)) want.add(new long[]{pcx + dx, pcz + dz, dx * dx + dz * dz});
                }
                want.sort(java.util.Comparator.comparingLong(a -> a[2]));
                for (long[] w : want) { v.queue.add(w); v.queued.add((long) w[0] << 32 | (w[1] & 0xFFFFFFFFL)); }
            }
            // load them as needed (in the background), and send them as they're ready
            while (v.inflight < 6 && !v.queue.isEmpty()) {
                long[] c = v.queue.poll();
                long k = c[0] << 32 | (c[1] & 0xFFFFFFFFL);
                v.inflight++;
                ServerWorld src = v.src;
                src.getChunkManager().getChunkFutureSyncOnMainThread((int) c[0], (int) c[1], ChunkStatus.FULL, true).thenAcceptAsync(opt -> {
                    v.inflight--;
                    v.queued.remove(k);
                    var ch = opt.orElse(null);
                    if (!(ch instanceof WorldChunk wc) || S != s) return;
                    ServerPlayerEntity pl = server.getPlayerManager().getPlayer(e.getKey());
                    if (pl == null || !ServerPlayNetworking.canSend(pl, ChunkPayload.ID)) return;
                    try {
                        ServerPlayNetworking.send(pl, encode(src, wc));
                        v.sent.add(k);
                    } catch (RuntimeException ex) {
                        ChaosSuper.LOGGER.warn("Incursion view chunk failed", ex);
                    }
                }, server);
            }
            // what's moving over their heads
            if (s.age % 3 == 0 && ServerPlayNetworking.canSend(p, EntitiesPayload.ID)) {
                int mz = mirrorZ(s, p.getBlockZ()), r = dist * 16;
                Box box = new Box(p.getX() - r, v.src.getBottomY(), mz - r, p.getX() + r, v.src.getTopY(), mz + r);
                List<Ent> out = new ArrayList<>();
                for (var le : v.src.getEntitiesByClass(LivingEntity.class, box, x -> x.isAlive() && !x.isSpectator() && !x.isInvisible())) {
                    if (out.size() >= 120) break;
                    boolean pl = le instanceof ServerPlayerEntity;
                    out.add(new Ent(le.getId(), net.minecraft.registry.Registries.ENTITY_TYPE.getId(le.getType()).toString(), le.getX(), le.getY(), le.getZ(),
                        le.getYaw(), le.getPitch(), le.getHeadYaw(), le.getBodyYaw(), pl ? le.getUuid() : null, pl ? le.getName().getString() : null));
                }
                ServerPlayNetworking.send(p, new EntitiesPayload(out));
            }
        }
        // the land changes (bleed, tearing): resend everything now and then
        if (s.age % 1200 == 0) {
            CACHE.clear();
            for (Viewer v : s.viewers.values()) v.sent.clear();
        }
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

    /** Starts an incursion in this player's world, with `with` (null: a random world). Returns a message. */
    public static String start(ServerPlayerEntity near, Other with, int seconds) {
        if (S != null) return "An incursion is already happening.";
        ServerWorld home = near.getServerWorld();
        List<Other> all = candidates(home.getServer());
        all.removeIf(o -> o.world() == home);
        if (with == null) {
            if (all.isEmpty()) return "There's no other world to collide with.";
            with = all.get(near.getRandom().nextInt(all.size()));
        }
        State s = new State();
        s.home = home;
        s.other = with.world();
        s.name = with.name();
        s.color = with.color();
        s.total = Math.max(60, seconds) * 20;
        int x = near.getBlockX() + near.getRandom().nextBetween(-30, 30), z = near.getBlockZ() + near.getRandom().nextBetween(-30, 30);
        s.point = new BlockPos(x, home.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        s.pz = (z >> 4) << 4;
        s.core = s.point;
        s.coreWas = home.getBlockState(s.core);
        home.setBlockState(s.core, Blocks.CRYING_OBSIDIAN.getDefaultState());
        s.bar = new ServerBossBar(Text.literal(""), BossBar.Color.PURPLE, BossBar.Style.NOTCHED_10);
        s.bar.setThickenFog(true);
        s.bar.setDarkenSky(true);
        S = s;
        for (ServerPlayerEntity p : home.getServer().getPlayerManager().getPlayerList()) {
            if (!involved(p, s)) continue;
            sendView(p, s);
            dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "INCURSION", s.name + " is colliding with this world", s.color);
            p.playSoundToPlayer(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.8f, 0.5f);
        }
        return "Incursion with " + s.name + ". Its core is at " + x + ", " + s.point.getY() + ", " + z + ".";
    }

    private static final Identifier PULL = ChaosSuper.id("incursion_pull");

    private static void gravity(ServerPlayerEntity p, float mul) {
        var inst = p.getAttributeInstance(EntityAttributes.GENERIC_GRAVITY);
        if (inst == null) return;
        inst.removeModifier(PULL);
        if (mul < 0.999f) inst.addTemporaryModifier(new EntityAttributeModifier(PULL, mul - 1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void restore(State s) {
        for (var d : s.debris) d.discard();
        s.debris.clear();
        if (!damages(s)) for (var e : s.changed.entrySet()) e.getKey().world().setBlockState(e.getKey().pos(), e.getValue());
        s.changed.clear();
        if (s.home.getBlockState(s.core).isOf(Blocks.CRYING_OBSIDIAN)) s.home.setBlockState(s.core, s.coreWas);
        for (Object[] m : s.meteors) ((FallingBlockEntity) m[0]).discard();
        s.meteors.clear();
        if (s.herald != null) { var h = s.home.getEntity(s.herald); if (h != null) h.discard(); }
        for (UUID u : s.invaders) {
            var e = s.home.getEntity(u);
            if (e != null) e.discard();
        }
    }

    public static void stop(MinecraftServer server, boolean sealed, boolean quiet) {
        State s = S;
        if (s == null) return;
        S = null;
        CACHE.clear();
        restore(s);
        s.bar.clearPlayers();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            gravity(p, 1f);
            boolean in = involved(p, s);
            sendView(p, null);
            if (quiet || !in) continue;
            if (sealed) {
                dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "INCURSION SEALED", "the worlds drift apart", s.color);
                p.addExperienceLevels(5);
                p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
                p.playSoundToPlayer(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, 1f);
            } else {
                dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "THE WORLDS COLLIDED", s.name, 0xFF3030);
                p.damage(p.getDamageSources().magic(), 16);
                p.addVelocity(0, 1.6, 0);
                p.velocityModified = true;
                p.playSoundToPlayer(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 1.5f, 0.4f);
                p.getServerWorld().spawnParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY() + 3, p.getZ(), 6, 6, 3, 6, 0);
            }
        }
    }

    // ------------------------------------------------------------------ crossing over

    /** Up into the far world: you come out where you saw yourself going, and fall onto its ground. */
    private static void cross(ServerPlayerEntity p, State s) {
        ServerWorld from = p.getServerWorld(), to = far(s, from);
        int x = p.getBlockX();
        double mz = 2 * s.pz - p.getZ();
        to.getChunk(x >> 4, (int) Math.floor(mz) >> 4);
        int y = to.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, (int) Math.floor(mz)) + 10;
        if (Shatterverse.of(from) == null && Universes.slotOf(from) < 0 && p.getAttached(Shatterverse.HOME) == null)
            p.setAttached(Shatterverse.HOME, new Shatterverse.Home(from.getRegistryKey().getValue(), p.getX(), p.getY() - 20, p.getZ()));
        from.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.4);
        p.teleportTo(new TeleportTarget(to, new Vec3d(p.getX(), y, mz), new Vec3d(0, -0.3, 0), 180 - p.getYaw(), 40, TeleportTarget.NO_OP));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 50, 0, false, false, true));
        p.fallDistance = 0;
        to.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.PLAYERS, 0.6f, 1.6f);
    }

    // ------------------------------------------------------------------ damage

    /** A column near `around` in `w` takes on the far world's ground (if that land's loaded). */
    private static void bleed(State s, ServerWorld w, Vec3d around, Random rnd) {
        ServerWorld f = far(s, w);
        double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * 48;
        int x = (int) (around.x + Math.cos(a) * d), z = (int) (around.z + Math.sin(a) * d), mz = mirrorZ(s, z);
        if (IncursionAnchor.held(w, x, z)) return;
        if (!f.getChunkManager().isChunkLoaded(x >> 4, mz >> 4) || !w.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return;
        BlockPos fp = new BlockPos(x, f.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, mz) - 1, mz);
        BlockState st = f.getBlockState(fp);
        BlockPos at = new BlockPos(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        BlockState mine = w.getBlockState(at);
        if (st.isAir() || !st.getFluidState().isEmpty() || !st.isFullCube(f, fp) || !mine.isFullCube(w, at) || st == mine
            || (w == s.home && at.equals(s.core)) || mine.hasBlockEntity() || mine.getHardness(w, at) < 0) return;
        s.changed.putIfAbsent(new Spot(w, at.toImmutable()), mine);
        w.setBlockState(at, st);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, x + 0.5, at.getY() + 1.1, z + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
    }

    /** A block near `around` torn loose, floating up into the far world (gone for good). */
    private static void tear(State s, ServerWorld w, Vec3d around, Random rnd) {
        if (s.debris.size() > 240) return;
        double a = rnd.nextDouble() * Math.PI * 2, d = Math.sqrt(rnd.nextDouble()) * 40;
        int x = (int) (around.x + Math.cos(a) * d), z = (int) (around.z + Math.sin(a) * d);
        if (!w.getChunkManager().isChunkLoaded(x >> 4, z >> 4) || IncursionAnchor.held(w, x, z)) return;
        BlockPos at = new BlockPos(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        BlockState st = w.getBlockState(at);
        if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity() || st.getHardness(w, at) < 0 || (w == s.home && at.equals(s.core))) return;
        var fb = FallingBlockEntity.spawnFromBlock(w, at, st);
        fb.setNoGravity(true);
        fb.setVelocity((rnd.nextDouble() - 0.5) * 0.05, 0.25 + rnd.nextDouble() * 0.3 + progress(s) * 0.3, (rnd.nextDouble() - 0.5) * 0.05);
        fb.velocityModified = true;
        fb.dropItem = false;
        s.debris.add(fb);
        if (rnd.nextInt(6) == 0) w.playSound(null, at, SoundEvents.BLOCK_GRAVEL_BREAK, SoundCategory.BLOCKS, 0.6f, 0.6f);
    }

    /** The worlds collide around `around`: the far land smashes into this one, with blasts and fires. */
    private static void collide(State s, ServerWorld w, Vec3d around) {
        ServerWorld f = far(s, w);
        var rnd = w.getRandom();
        int cx = (int) around.x, cz = (int) around.z, rad = 32;
        BlockPos.Mutable m = new BlockPos.Mutable(), fm = new BlockPos.Mutable();
        for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
            if (dx * dx + dz * dz > rad * rad || rnd.nextInt(3) == 0) continue;
            int x = cx + dx, z = cz + dz, mz = mirrorZ(s, z);
            if (!w.getChunkManager().isChunkLoaded(x >> 4, z >> 4) || IncursionAnchor.held(w, x, z)) continue;
            f.getChunk(x >> 4, mz >> 4);
            int ty = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), fy = f.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, mz);
            int depth = 2 + rnd.nextInt(5);
            for (int k = 0; k < depth; k++) {
                BlockState st = f.getBlockState(fm.set(x, fy - 1 - k, mz));
                m.set(x, ty - 1 - k, z);
                BlockState cur = w.getBlockState(m);
                if (st.hasBlockEntity() || cur.hasBlockEntity() || cur.getHardness(w, m) < 0 || st.getHardness(f, fm) < 0) continue;
                w.setBlockState(m, st, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
        for (int i = 0; i < 6; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = rnd.nextDouble() * rad;
            int x = (int) (cx + Math.cos(a) * d), z = (int) (cz + Math.sin(a) * d);
            if (IncursionAnchor.held(w, x, z)) continue;
            w.createExplosion(null, x + 0.5, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 5f + rnd.nextFloat() * 3, true, World.ExplosionSourceType.TNT);
        }
    }

    /** A lump of the far world's ground near (above) this player, falling: it lands as a block, with a bang. */
    private static void meteor(State s, ServerPlayerEntity p, Random rnd) {
        ServerWorld w = p.getServerWorld(), f = far(s, w);
        int x = p.getBlockX() + rnd.nextBetween(-28, 28), z = p.getBlockZ() + rnd.nextBetween(-28, 28), mz = mirrorZ(s, z);
        if (IncursionAnchor.held(w, x, z) || !f.getChunkManager().isChunkLoaded(x >> 4, mz >> 4)) return;
        BlockPos fp = new BlockPos(x, f.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, mz) - 1, mz);
        BlockState st = f.getBlockState(fp);
        if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity() || st.getHardness(f, fp) < 0) return;
        int y = (int) Math.min(groundAbove(s, w, x, z) - 2, p.getY() + 50);
        BlockPos at = new BlockPos(x, y, z);
        if (y <= w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) + 4 || !w.getBlockState(at).isAir()) return;
        w.setBlockState(at, st);
        var fb = FallingBlockEntity.spawnFromBlock(w, at, st);
        fb.dropItem = false;
        fb.setVelocity(rnd.nextGaussian() * 0.1, -0.6, rnd.nextGaussian() * 0.1);
        s.meteors.add(new Object[]{fb, fb.getX(), fb.getY(), fb.getZ()});
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, x + 0.5, y + 0.5, z + 0.5, 20, 0.4, 0.4, 0.4, 0.2);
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

    private static void tick(MinecraftServer server) {
        State s = S;
        if (s == null) return; // incursions only ever start when an admin starts one
        s.age++;
        float progress = progress(s);
        if (s.seal >= 100) { stop(server, true, false); return; }
        List<ServerPlayerEntity> players = new ArrayList<>();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) if (involved(p, s) && !p.isSpectator()) players.add(p);
        if (s.age >= s.total) {
            if (damages(s)) {
                collide(s, s.home, Vec3d.of(s.point));
                for (ServerPlayerEntity p : players) collide(s, p.getServerWorld(), p.getPos());
            }
            stop(server, false, false);
            return;
        }
        var rnd = s.home.getRandom();
        streamTick(server, s);
        if (s.age % 20 == 1) {
            int left = (s.total - s.age) / 20;
            s.bar.setName(Text.literal("INCURSION: " + s.name + "  " + left / 60 + ":" + String.format("%02d", left % 60) + "   Sealed " + Math.round(s.seal) + "%").withColor(s.color));
            s.bar.setPercent(1 - progress);
            // gravity weakens as the worlds close in (both pulling at you)
            float g = 1f - 0.85f * progress * progress;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                boolean in = involved(p, s);
                if (in) s.bar.addPlayer(p); else s.bar.removePlayer(p);
                gravity(p, in ? g : 1f);
                if (in && !s.viewers.containsKey(p.getUuid())) sendView(p, s);
                if (in && ServerPlayNetworking.canSend(p, TickPayload.ID))
                    ServerPlayNetworking.send(p, new TickPayload(plane(s, p.getServerWorld()), progress, s.seal));
            }
        }
        // reaching the far world's ground: you fall into it
        if (s.age % 4 == 0) for (ServerPlayerEntity p : players)
            if (p.getY() + p.getHeight() >= groundAbove(s, p.getServerWorld(), p.getBlockX(), p.getBlockZ()) - 0.3) cross(p, s);
        // around everyone: the bleed and the tearing
        int every = Math.max(2, 10 - (int) (progress * 8));
        if (s.age % every == 0) for (ServerPlayerEntity p : players) {
            bleed(s, p.getServerWorld(), p.getPos(), rnd);
            if (damages(s)) tear(s, p.getServerWorld(), p.getPos(), rnd);
        }
        if (s.age % 6 == 0) bleed(s, s.home, Vec3d.of(s.point), rnd);
        s.debris.removeIf(d -> {
            boolean gone = !d.isAlive() || d.getY() > plane(s, (ServerWorld) d.getWorld()) - 1.5 || d.age > 600;
            if (gone) d.discard();
            return gone;
        });
        // invaders, dropping out of the sky near people in your world
        s.invaders.removeIf(u -> { var e = s.home.getEntity(u); return e == null || !e.isAlive(); });
        if (s.age % 160 == 40 && s.invaders.size() < 12) {
            List<ServerPlayerEntity> here = players.stream().filter(p -> p.getWorld() == s.home).toList();
            for (int k = 0; k < 2 && !here.isEmpty(); k++) {
                ServerPlayerEntity near = here.get(rnd.nextInt(here.size()));
                MobEntity m = invaderType(s, rnd.nextInt(5)).create(s.home);
                if (m == null) continue;
                double x = near.getX() + rnd.nextBetween(-20, 20), z = near.getZ() + rnd.nextBetween(-20, 20);
                m.refreshPositionAndAngles(x, Math.min(groundAbove(s, s.home, (int) x, (int) z) - 2, near.getY() + 40), z, rnd.nextFloat() * 360, 0);
                m.initialize(s.home, s.home.getLocalDifficulty(m.getBlockPos()), SpawnReason.EVENT, null);
                m.setCustomName(Text.literal(s.name + " invader").withColor(s.color));
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 400, 0));
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 400, 0));
                m.addCommandTag("chaossuper_invader");
                s.home.spawnEntity(m);
                s.invaders.add(m.getUuid());
            }
        }
        // meteors: lumps of the far world's ground falling out of the sky near people (with damage on)
        if (damages(s) && s.age % Math.max(20, 120 - (int) (progress * 100)) == 0) for (ServerPlayerEntity p : players) meteor(s, p, rnd);
        for (var it = s.meteors.iterator(); it.hasNext(); ) {
            Object[] m = it.next();
            FallingBlockEntity fb = (FallingBlockEntity) m[0];
            if (fb.isAlive() && fb.age < 400) { m[1] = fb.getX(); m[2] = fb.getY(); m[3] = fb.getZ(); continue; }
            it.remove();
            ServerWorld w = (ServerWorld) fb.getWorld();
            if (!IncursionAnchor.held(w, (int) (double) m[1], (int) (double) m[3]))
                w.createExplosion(null, (double) m[1], (double) m[2], (double) m[3], 1.8f, false, World.ExplosionSourceType.TNT);
        }
        // lightning crackles in the sky around people
        if (s.age % 50 == 0) for (ServerPlayerEntity p : players) {
            if (rnd.nextFloat() > 0.25f + progress * 0.5f) continue;
            var bolt = EntityType.LIGHTNING_BOLT.create(p.getServerWorld());
            if (bolt == null) continue;
            double a = rnd.nextDouble() * Math.PI * 2, d = 24 + rnd.nextDouble() * 40;
            int x = (int) (p.getX() + Math.cos(a) * d), z = (int) (p.getZ() + Math.sin(a) * d);
            bolt.setCosmetic(true);
            bolt.refreshPositionAfterTeleport(x, p.getServerWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, x, z), z);
            p.getServerWorld().spawnEntity(bolt);
        }
        // the Herald: halfway through, something big comes through
        if (!s.heraldCame && progress >= 0.5f) {
            s.heraldCame = true;
            var m = EntityType.RAVAGER.create(s.home);
            if (m != null) {
                double x = s.core.getX() + rnd.nextBetween(-8, 8), z = s.core.getZ() + rnd.nextBetween(-8, 8);
                m.refreshPositionAndAngles(x, s.home.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z) + 20, z, 0, 0);
                m.initialize(s.home, s.home.getLocalDifficulty(m.getBlockPos()), SpawnReason.EVENT, null);
                var hp = m.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
                if (hp != null) hp.setBaseValue(300);
                m.setHealth(300);
                m.setCustomName(Text.literal("Herald of " + s.name).withColor(s.color));
                m.setCustomNameVisible(true);
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 200, 0));
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 20 * 60 * 30, 0));
                m.addCommandTag("chaossuper_herald");
                s.home.spawnEntity(m);
                s.herald = m.getUuid();
                for (ServerPlayerEntity p : players)
                    dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "THE HERALD", "something came through. Kill it to seal 30%", s.color);
                s.home.playSound(null, s.core, SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 3f, 0.6f);
            }
        }
        // anchors: each (up to 4) helps seal it, and shines up into the sky
        if (s.age % 20 == 0) {
            int n = 0;
            for (BlockPos a : IncursionAnchor.in(s.home)) {
                if (n++ >= 4) break;
                s.seal = Math.min(100, s.seal + 0.06f);
                s.home.spawnParticles(ParticleTypes.END_ROD, a.getX() + 0.5, a.getY() + 1.5, a.getZ() + 0.5, 8, 0.1, 2, 0.1, 0.02);
            }
        }
        // the core pulses
        if (s.age % 3 == 0)
            s.home.spawnParticles(ParticleTypes.REVERSE_PORTAL, s.core.getX() + 0.5, s.core.getY() + 1.2, s.core.getZ() + 0.5, 3, 0.3, 0.4, 0.3, 0.05);
        if (s.age % 100 == 0) s.home.playSound(null, s.core, SoundEvents.BLOCK_BEACON_AMBIENT, SoundCategory.HOSTILE, 2f, 0.5f);
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(ViewPayload.ID, ViewPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TickPayload.ID, TickPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ChunkPayload.ID, ChunkPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EntitiesPayload.ID, EntitiesPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(Incursion::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop(server, false, true));
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            State s = S;
            if (s != null && e.getCommandTags().contains("chaossuper_herald") && e.getUuid().equals(s.herald)) {
                s.seal = Math.min(100, s.seal + 30);
                s.home.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, e.getX(), e.getY() + 1, e.getZ(), 2, 1, 1, 1, 0);
            }
            if (s != null && e.getCommandTags().contains("chaossuper_invader") && s.invaders.remove(e.getUuid())) {
                s.seal = Math.min(100, s.seal + 6);
                s.home.spawnParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1, e.getZ(), 30, 0.3, 0.6, 0.3, 0.3);
            }
        });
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
        sendView(p, S);
        if (S == null || !involved(p, S)) {
            gravity(p, 1f);
        }
    }
}
