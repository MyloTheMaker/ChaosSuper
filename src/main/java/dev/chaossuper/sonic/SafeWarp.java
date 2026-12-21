package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Crash-proof long-distance warps (Ring Bag portals, Warp Rings). Nothing here ever loads or generates a chunk on the
 * server thread: the destination is requested with a ticket (loaded in the background like a Nether portal's), and
 * the entity is moved only once it's ready, a few per tick, after the world tick, inside a try/catch. Also:
 * - destinations are checked (finite, inside the world border and build height) and clamped,
 * - an entity can only warp once a second (no ping-pong loops between two portals),
 * - entities with riders/vehicles are skipped, and a queue cap stops item floods,
 * - anything waiting more than 15 seconds is given up on.
 */
public final class SafeWarp {
    private SafeWarp() {}

    private static final int MAX_QUEUE = 256, PER_TICK = 6, TIMEOUT = 300, COOLDOWN = 20;

    private record Job(Entity entity, ServerWorld to, ChunkPos chunk, Consumer<Entity> action, int queued) {}

    private static final ArrayDeque<Job> QUEUE = new ArrayDeque<>();
    private static final Map<UUID, Integer> LAST = new HashMap<>();
    private static int ticks;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(SafeWarp::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { QUEUE.clear(); LAST.clear(); });
    }

    /** Asks for the chunk around pos to be loaded in the background (and kept for ~15 s). Never blocks. */
    public static void preload(ServerWorld w, BlockPos pos) {
        try {
            w.getChunkManager().addTicket(ChunkTicketType.PORTAL, new ChunkPos(pos), 2, pos);
        } catch (RuntimeException ex) {
            ChaosSuper.LOGGER.warn("Couldn't preload warp destination {}", pos, ex);
        }
    }

    public static boolean loaded(ServerWorld w, BlockPos pos) {
        return w.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /** A safe spot to send things to, or null if the destination makes no sense. */
    public static Vec3d sanitize(ServerWorld to, Vec3d dest) {
        if (dest == null || !Double.isFinite(dest.x) || !Double.isFinite(dest.y) || !Double.isFinite(dest.z)) return null;
        var border = to.getWorldBorder();
        double x = MathHelper.clamp(dest.x, border.getBoundWest() + 1, border.getBoundEast() - 1);
        double z = MathHelper.clamp(dest.z, border.getBoundNorth() + 1, border.getBoundSouth() - 1);
        double y = MathHelper.clamp(dest.y, to.getBottomY() + 1, to.getTopY() - 2);
        if (Math.abs(x) > 29_000_000 || Math.abs(z) > 29_000_000) return null;
        return new Vec3d(x, y, z);
    }

    /** True if this entity may be sent right now (not on cooldown, nothing riding/ridden). */
    public static boolean canSend(Entity e) {
        if (e == null || e.isRemoved() || !e.isAlive() || e.hasVehicle() || e.hasPassengers()) return false;
        Integer last = LAST.get(e.getUuid());
        return last == null || ticks - last >= COOLDOWN || ticks < last;
    }

    /**
     * Queues an entity to be moved to `to` once the chunk at `dest` is loaded; `action` does the actual move (it runs
     * on the server thread between ticks, guarded). Returns false if it can't be queued.
     */
    public static boolean queue(Entity e, ServerWorld to, BlockPos dest, Consumer<Entity> action) {
        if (to == null || !canSend(e)) return false;
        if (QUEUE.size() >= MAX_QUEUE) return false;
        for (Job j : QUEUE) if (j.entity == e) return false;
        LAST.put(e.getUuid(), ticks);
        preload(to, dest);
        QUEUE.add(new Job(e, to, new ChunkPos(dest), action, ticks));
        return true;
    }

    private static void tick(MinecraftServer server) {
        ticks++;
        if (ticks % 1200 == 0) LAST.values().removeIf(t -> ticks - t > COOLDOWN * 3);
        if (QUEUE.isEmpty()) return;
        int done = 0;
        List<Job> retry = new ArrayList<>();
        Iterator<Job> it = QUEUE.iterator();
        while (it.hasNext() && done < PER_TICK) {
            Job j = it.next();
            it.remove();
            try {
                if (j.entity.isRemoved() || !j.entity.isAlive() || j.entity.hasVehicle() || j.entity.hasPassengers()) continue;
                if (server.getWorld(j.to.getRegistryKey()) != j.to) continue; // world went away
                if (!j.to.getChunkManager().isChunkLoaded(j.chunk.x, j.chunk.z)) {
                    if (ticks - j.queued > TIMEOUT) {
                        if (j.entity instanceof ServerPlayerEntity p) p.sendMessage(Text.translatable("message.chaossuper.warp.timeout").formatted(Formatting.RED), true);
                        continue;
                    }
                    if ((ticks - j.queued) % 100 == 99) j.to.getChunkManager().addTicket(ChunkTicketType.PORTAL, j.chunk, 2, j.chunk.getStartPos());
                    if (j.entity instanceof ServerPlayerEntity p && ticks - j.queued == 20)
                        p.sendMessage(Text.translatable("message.chaossuper.warp.loading").formatted(Formatting.GOLD), true);
                    retry.add(j);
                    continue;
                }
                done++;
                j.action.accept(j.entity);
            } catch (Throwable ex) {
                // never take the server down over a warp
                ChaosSuper.LOGGER.warn("Warp of {} failed and was skipped", j.entity, ex);
            }
        }
        QUEUE.addAll(retry);
    }
}
