package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.TeleportTarget;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Blue Spheres, the bonus stage (as in Mania): use a star post with 25+ rings and bonus stars circle above it; jump
 * into them within 10 seconds. A checkerboard stage is built high in the sky; you run forward on your own and turn with
 * left/right. Blue spheres turn red when you pass them; touch a red one and it's over. Turn every blue red to win.
 * Afterwards the stage vanishes and you're back at the star post.
 */
public final class BlueSpheres {
    private BlueSpheres() {}

    public static final int SIZE = 25;

    public record StagePayload(boolean on, int x, int y, int z, int size, int left) implements CustomPayload {
        public static final Id<StagePayload> ID = new Id<>(ChaosSuper.id("blue_spheres"));
        public static final PacketCodec<RegistryByteBuf, StagePayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeBoolean(v.on); b.writeInt(v.x); b.writeInt(v.y); b.writeInt(v.z); b.writeVarInt(v.size); b.writeVarInt(v.left); },
            b -> new StagePayload(b.readBoolean(), b.readInt(), b.readInt(), b.readInt(), b.readVarInt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final class Stage {
        ServerWorld world;
        BlockPos origin; // the floor's corner
        final Map<BlockPos, BlockState> was = new HashMap<>();
        int left, total, age;
        BlockPos lastCell;
        Vec3d back;
        float yaw;
    }

    private static final Map<UUID, Stage> STAGES = new HashMap<>();
    /** Bonus stars over a star post: owner -> {x, y, z, expiry tick}. */
    private static final Map<UUID, long[]> STARS = new HashMap<>();

    public static boolean playing(ServerPlayerEntity p) {
        return STAGES.containsKey(p.getUuid());
    }

    /** Called by the star post: with 25+ rings, bonus stars appear above it. */
    public static void offer(ServerPlayerEntity p, BlockPos post) {
        if (playing(p) || p.getInventory().count(dev.chaossuper.item.ModItems.RING) < 25) return;
        STARS.put(p.getUuid(), new long[]{post.getX(), post.getY() + 2, post.getZ(), p.getServerWorld().getTime() + 200});
        p.sendMessage(Text.literal("Bonus stars! Jump into them!").withColor(0xFFE040), true);
        p.getServerWorld().playSound(null, post, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.5f, 1.4f);
    }

    private static void set(Stage s, BlockPos at, BlockState st) {
        s.was.putIfAbsent(at.toImmutable(), s.world.getBlockState(at));
        s.world.setBlockState(at, st, net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
    }

    public static String start(ServerPlayerEntity p) {
        if (playing(p)) return "You're already in a bonus stage.";
        ServerWorld w = p.getServerWorld();
        int y = Math.min(w.getTopY() - 12, Math.max((int) p.getY() + 90, 220));
        BlockPos o = new BlockPos(p.getBlockX() - SIZE / 2, y, p.getBlockZ() - SIZE / 2);
        Stage s = new Stage();
        s.world = w;
        s.origin = o;
        s.back = p.getPos();
        s.yaw = p.getYaw();
        Random r = w.getRandom();
        BlockState blueFloor = Blocks.BLUE_CONCRETE.getDefaultState(), lightFloor = Blocks.LIGHT_BLUE_CONCRETE.getDefaultState();
        BlockState blue = dev.chaossuper.block.ModBlocks.BLUE_SPHERE.getDefaultState(), red = dev.chaossuper.block.ModBlocks.RED_SPHERE.getDefaultState();
        for (int x = -1; x <= SIZE; x++) for (int z = -1; z <= SIZE; z++) {
            boolean edge = x < 0 || z < 0 || x >= SIZE || z >= SIZE;
            set(s, o.add(x, 0, z), edge ? Blocks.BARRIER.getDefaultState() : (x + z) % 2 == 0 ? blueFloor : lightFloor);
            for (int h = 1; h <= 4; h++) set(s, o.add(x, h, z), edge ? Blocks.BARRIER.getDefaultState() : Blocks.AIR.getDefaultState());
        }
        int c = SIZE / 2;
        // patterns: hollow squares and lines of blue, a scatter of red (never right by the start)
        for (int k = 0; k < 7; k++) {
            int sx = 1 + r.nextInt(SIZE - 6), sz = 1 + r.nextInt(SIZE - 6), n = 2 + r.nextInt(3);
            for (int i = 0; i <= n; i++) for (int j = 0; j <= n; j++)
                if (i == 0 || j == 0 || i == n || j == n) {
                    BlockPos at = o.add(sx + i, 1, sz + j);
                    if (Math.abs(sx + i - c) + Math.abs(sz + j - c) > 1) set(s, at, blue);
                }
        }
        for (int k = 0; k < 5; k++) {
            boolean alongX = r.nextBoolean();
            int a = 1 + r.nextInt(SIZE - 2), b0 = 1 + r.nextInt(SIZE / 2);
            for (int i = 0; i < 6 + r.nextInt(6) && b0 + i < SIZE - 1; i++) {
                int x = alongX ? b0 + i : a, z = alongX ? a : b0 + i;
                if (Math.abs(x - c) + Math.abs(z - c) > 1) set(s, o.add(x, 1, z), blue);
            }
        }
        for (int k = 0; k < SIZE * SIZE / 9; k++) {
            int x = r.nextInt(SIZE), z = r.nextInt(SIZE);
            if (Math.abs(x - c) <= 2 && Math.abs(z - c) <= 2) continue;
            if (s.world.getBlockState(o.add(x, 1, z)).isAir()) set(s, o.add(x, 1, z), red);
        }
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) if (w.getBlockState(o.add(x, 1, z)).isOf(blue.getBlock())) s.left++;
        s.total = s.left;
        STAGES.put(p.getUuid(), s);
        p.teleportTo(new TeleportTarget(w, Vec3d.ofBottomCenter(o.add(c, 1, c)), Vec3d.ZERO, 0, 10, TeleportTarget.NO_OP));
        p.fallDistance = 0;
        s.lastCell = o.add(c, 1, c);
        sync(p, s);
        dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "BLUE SPHERES", "turn every blue sphere red. Left / right to turn", 0x3A6CFF);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.6f);
        return "Bonus stage!";
    }

    private static void sync(ServerPlayerEntity p, Stage s) {
        if (ServerPlayNetworking.canSend(p, StagePayload.ID))
            ServerPlayNetworking.send(p, s == null ? new StagePayload(false, 0, 0, 0, 0, 0)
                : new StagePayload(true, s.origin.getX(), s.origin.getY(), s.origin.getZ(), SIZE, s.left));
    }

    private static void end(ServerPlayerEntity p, boolean won) {
        Stage s = STAGES.remove(p.getUuid());
        if (s == null) return;
        for (var e : s.was.entrySet()) s.world.setBlockState(e.getKey(), e.getValue(), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
        sync(p, null);
        if (p.isRemoved()) return;
        p.teleportTo(new TeleportTarget(s.world, s.back, Vec3d.ZERO, s.yaw, 0, TeleportTarget.NO_OP));
        p.fallDistance = 0;
        if (won) {
            boolean perfect = s.age < 20 * 60;
            dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, perfect ? "PERFECT!" : "STAGE CLEAR", "blue spheres", 0x3A6CFF);
            p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD, perfect ? 3 : 2));
            p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.RING, 50));
            if (perfect && p.getRandom().nextInt(3) == 0) p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
            p.playSoundToPlayer(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, 1.2f);
        } else {
            dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "STAGE FAILED", (s.total - s.left) + " of " + s.total + " spheres", 0xFF4040);
            p.playSoundToPlayer(SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.PLAYERS, 1f, 0.8f);
        }
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(StagePayload.ID, StagePayload.CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> server.execute(() -> end(h.player, false)));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (UUID u : new java.util.ArrayList<>(STAGES.keySet())) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(u);
                if (p != null) end(p, false);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(BlueSpheres::tick);
    }

    private static void tick(MinecraftServer server) {
        // bonus stars over star posts: jump into them
        for (var it = STARS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            long[] st = e.getValue();
            if (p == null || p.getServerWorld().getTime() > st[3]) { it.remove(); continue; }
            ServerWorld w = p.getServerWorld();
            double cx = st[0] + 0.5, cy = st[1] + 0.5, cz = st[2] + 0.5;
            if (w.getTime() % 2 == 0) for (int k = 0; k < 6; k++) {
                double a = w.getTime() * 0.15 + k * Math.PI / 3;
                w.spawnParticles(p, ParticleTypes.WAX_ON, true, cx + Math.cos(a) * 0.9, cy + Math.sin(w.getTime() * 0.2 + k) * 0.2, cz + Math.sin(a) * 0.9, 1, 0, 0, 0, 0);
            }
            if (p.getPos().add(0, 1, 0).squaredDistanceTo(cx, cy, cz) < 1.6 * 1.6) {
                it.remove();
                start(p);
            }
        }
        for (var it = STAGES.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            Stage s = e.getValue();
            if (p == null) continue;
            s.age++;
            p.fallDistance = 0;
            BlockPos cell = BlockPos.ofFloored(p.getX(), s.origin.getY() + 1, p.getZ());
            boolean off = p.getWorld() != s.world || p.getY() < s.origin.getY() - 2 || s.age > 20 * 180
                || cell.getX() < s.origin.getX() || cell.getZ() < s.origin.getZ() || cell.getX() >= s.origin.getX() + SIZE || cell.getZ() >= s.origin.getZ() + SIZE;
            if (off) { it.remove(); STAGES.put(e.getKey(), s); end(p, false); return; }
            if (cell.equals(s.lastCell) || p.getY() > s.origin.getY() + 1.6) continue;
            s.lastCell = cell;
            BlockState at = s.world.getBlockState(cell);
            if (at.isOf(dev.chaossuper.block.ModBlocks.BLUE_SPHERE)) {
                s.world.setBlockState(cell, dev.chaossuper.block.ModBlocks.RED_SPHERE.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
                s.left--;
                s.world.playSound(null, cell, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 0.8f, 1.2f + (s.total - s.left) % 8 * 0.1f);
                sync(p, s);
                if (s.left <= 0) { it.remove(); STAGES.put(e.getKey(), s); end(p, true); return; }
            } else if (at.isOf(dev.chaossuper.block.ModBlocks.RED_SPHERE)) {
                it.remove();
                STAGES.put(e.getKey(), s);
                end(p, false);
                return;
            }
        }
    }
}
