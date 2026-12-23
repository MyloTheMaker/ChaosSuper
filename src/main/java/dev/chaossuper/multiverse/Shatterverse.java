package dev.chaossuper.multiverse;

import dev.chaossuper.ChaosSuper;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtLongArray;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

/**
 * The Shatterverse: the world broke into shards, each a twisted take on home with its own echoes of the people you
 * know. A Prism Shard tears a rift from one to the next; sneak-use it to go back where you came from.
 */
public final class Shatterverse {
    private Shatterverse() {}

    public enum Shard {
        NEON("neon_shard", Formatting.LIGHT_PURPLE, 0.7f),
        MAZE("maze_shard", Formatting.GREEN, 0.3f),
        SEA("sea_shard", Formatting.AQUA, 0.6f),
        BARREN("barren_shard", Formatting.GOLD, 0.25f);

        public final String id;
        public final Formatting color;
        /** How likely an echo here is to be hostile. */
        public final float hostile;
        /** The shard's present. */
        public final RegistryKey<World> key;
        /** Each shard has a timeline of its own: {past, present, future}. */
        public final RegistryKey<World>[] times;

        @SuppressWarnings("unchecked")
        Shard(String id, Formatting color, float hostile) {
            this.id = id;
            this.color = color;
            this.hostile = hostile;
            this.key = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id(id));
            this.times = new RegistryKey[]{RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id(id + "_past")), key,
                RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id(id + "_future"))};
        }

        public int era(int time) {
            return ERA_BASE + ordinal() * 3 + time;
        }

        public Text title() {
            return Text.translatable("shard.chaossuper." + id).formatted(color);
        }
    }

    public static final int PAST = 0, PRESENT = 1, FUTURE = 2;
    /** Era numbers for the shards' own timelines: ERA_BASE + shard * 3 + time. */
    public static final int ERA_BASE = 1000;

    public static Shard of(World w) {
        return of(w.getRegistryKey());
    }

    public static Shard of(RegistryKey<World> k) {
        for (Shard s : Shard.values()) for (var t : s.times) if (t == k) return s;
        return null;
    }

    /** 0 past, 1 present, 2 future of whichever shard this is (-1 if it isn't one). */
    public static int timeOf(RegistryKey<World> k) {
        for (Shard s : Shard.values()) for (int i = 0; i < 3; i++) if (s.times[i] == k) return i;
        return -1;
    }

    public static boolean isShardEra(int era) {
        return era >= ERA_BASE && era < ERA_BASE + Shard.values().length * 3;
    }

    public static Shard shardOfEra(int era) {
        return Shard.values()[(era - ERA_BASE) / 3];
    }

    public static int timeOfEra(int era) {
        return (era - ERA_BASE) % 3;
    }

    public static RegistryKey<World> keyOfEra(int era) {
        return shardOfEra(era).times[timeOfEra(era)];
    }

    /** The era of a shard world, or -1. */
    public static int eraOf(RegistryKey<World> k) {
        Shard s = of(k);
        return s == null ? -1 : s.era(timeOf(k));
    }

    /** Shapes a chunk right away (a landing spot), if it hasn't been yet. */
    public static void prepare(ServerWorld w, net.minecraft.world.chunk.WorldChunk c) {
        Shard sh = of(w);
        if (sh == null) return;
        Built b = Built.of(w);
        if (!b.done.add(c.getPos().toLong())) return;
        b.markDirty();
        ShardBuilder.build(w, sh, timeOf(w.getRegistryKey()), c);
    }

    /** Where you were before you first stepped into the Shatterverse: {dimension, x, y, z}. */
    public record Home(Identifier dim, double x, double y, double z) {
        static final com.mojang.serialization.Codec<Home> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.fieldOf("dim").forGetter(Home::dim),
            com.mojang.serialization.Codec.DOUBLE.fieldOf("x").forGetter(Home::x),
            com.mojang.serialization.Codec.DOUBLE.fieldOf("y").forGetter(Home::y),
            com.mojang.serialization.Codec.DOUBLE.fieldOf("z").forGetter(Home::z)).apply(i, Home::new));
    }

    public static final AttachmentType<Home> HOME = AttachmentRegistry.<Home>builder().persistent(Home.CODEC).copyOnDeath()
        .buildAndRegister(ChaosSuper.id("shatter_home"));

    private static final java.util.Map<RegistryKey<World>, LongArrayFIFOQueue> PENDING = new java.util.HashMap<>();

    public static void init() {
        ShardEcho.init();
        ServerChunkEvents.CHUNK_LOAD.register((w, chunk) -> {
            if (of(w) == null || Built.of(w).done.contains(chunk.getPos().toLong())) return;
            PENDING.computeIfAbsent(w.getRegistryKey(), k -> new LongArrayFIFOQueue()).enqueue(chunk.getPos().toLong());
        });
        ServerTickEvents.END_SERVER_TICK.register(Shatterverse::tick);
    }

    private static void tick(MinecraftServer s) {
        long start = System.nanoTime();
        for (var e : PENDING.entrySet()) {
            ServerWorld w = s.getWorld(e.getKey());
            Shard sh = w == null ? null : of(w);
            var q = e.getValue();
            while (sh != null && !q.isEmpty() && System.nanoTime() - start < 4_000_000L) {
                long key = q.dequeueLong();
                int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
                Built b = Built.of(w);
                if (b.done.contains(key) || !w.getChunkManager().isChunkLoaded(cx, cz)) continue;
                try {
                    ShardBuilder.build(w, sh, timeOf(w.getRegistryKey()), w.getChunk(cx, cz));
                } catch (RuntimeException ex) {
                    ChaosSuper.LOGGER.warn("Couldn't shape shard chunk {}, {}", cx, cz, ex);
                }
                b.done.add(key);
                b.markDirty();
            }
        }
        if (s.getTicks() % 80 == 0) for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            Shard sh = of(p.getWorld());
            if (sh != null) ShardEcho.populate((ServerWorld) p.getWorld(), sh, p);
        }
    }

    // ------------------------------------------------------------------ travel

    /** Opens a rift to a shard. From outside, your way back home is remembered. */
    public static void travel(ServerPlayerEntity p, Shard to) {
        MinecraftServer s = p.getServer();
        ServerWorld w = s == null ? null : s.getWorld(to.key);
        if (w == null) return;
        if (of(p.getWorld()) == null)
            p.setAttached(HOME, new Home(p.getWorld().getRegistryKey().getValue(), p.getX(), p.getY(), p.getZ()));
        rift(p);
        int x = (int) p.getX() + p.getRandom().nextInt(200) - 100, z = (int) p.getZ() + p.getRandom().nextInt(200) - 100;
        prepare(w, w.getChunk(x >> 4, z >> 4));
        int y = Math.max(w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), w.getSeaLevel()) + 1;
        BlockPos at = new BlockPos(x, y, z);
        if (!w.getBlockState(at.down()).isSolidBlock(w, at.down()))
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                if (w.getBlockState(at.add(dx, -1, dz)).isAir() || !w.getFluidState(at.add(dx, -1, dz)).isEmpty())
                    w.setBlockState(at.add(dx, -1, dz), net.minecraft.block.Blocks.AMETHYST_BLOCK.getDefaultState());
        Vec3d v = Vec3d.ofBottomCenter(at);
        p.teleportTo(new TeleportTarget(w, v, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        rift(p);
        p.sendMessage(Text.translatable("message.chaossuper.shard.enter", to.title()), true);
    }

    /** Back to where you were before the Shatterverse. */
    public static void home(ServerPlayerEntity p) {
        MinecraftServer s = p.getServer();
        Home h = p.getAttached(HOME);
        ServerWorld w = h == null ? null : s.getWorld(RegistryKey.of(RegistryKeys.WORLD, h.dim()));
        Vec3d v;
        if (w == null) {
            w = s.getOverworld();
            v = Vec3d.ofBottomCenter(w.getSpawnPos());
        } else v = new Vec3d(h.x(), h.y(), h.z());
        rift(p);
        p.teleportTo(new TeleportTarget(w, v, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        rift(p);
        p.removeAttached(HOME);
        p.sendMessage(Text.translatable("message.chaossuper.shard.home").formatted(Formatting.GRAY), true);
    }

    /** The next shard after the one you're in (or a random one from outside). */
    public static Shard next(ServerPlayerEntity p) {
        Shard cur = of(p.getWorld());
        Shard[] all = Shard.values();
        return cur == null ? all[p.getRandom().nextInt(all.length)] : all[(cur.ordinal() + 1) % all.length];
    }

    private static void rift(ServerPlayerEntity p) {
        ServerWorld w = (ServerWorld) p.getWorld();
        w.spawnParticles(net.minecraft.particle.ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 80, 0.5, 1, 0.5, 0.2);
        w.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.8, 0.4, 0.05);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1.5f, 0.6f);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 1f, 0.7f);
    }

    public static List<String> names() {
        return java.util.Arrays.stream(Shard.values()).map(s -> s.id.replace("_shard", "")).toList();
    }

    /** Which shard chunks have been shaped. */
    static final class Built extends PersistentState {
        final LongOpenHashSet done = new LongOpenHashSet();
        private static final Type<Built> TYPE = new Type<>(Built::new, Built::read, null);

        static Built of(ServerWorld w) {
            return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_shard_built");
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
}
