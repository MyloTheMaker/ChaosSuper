package dev.chaossuper.time;

import dev.chaossuper.block.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

/**
 * A time machine: any closed box of Chaos Plating (doors count, closed or open) with a Time Core somewhere inside. When
 * launched, the whole box and everything in it (blocks, chests and their contents, mobs, players) is lifted out of
 * this time and set down in the same spot in another.
 */
public final class TimeMachine {
    private TimeMachine() {}

    /** Most open cells a machine can hold (about a 32x32x32 room). */
    public static final int MAX_INSIDE = 32768;
    /** How far the inside may reach from the core along any axis. */
    public static final int MAX_REACH = 40;

    static boolean hull(BlockState s) {
        return s.isOf(ModBlocks.CHAOS_PLATING) || s.isOf(ModBlocks.CHAOS_PLATING_DOOR);
    }

    /** The inside (everything not hull, flood-filled from the core) and the hull around it; null if it isn't sealed. */
    record Shape(Set<BlockPos> inside, Set<BlockPos> hull, BlockBox bounds) {}

    static Shape scan(ServerWorld w, BlockPos core) {
        Set<BlockPos> inside = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        inside.add(core);
        queue.add(core);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos q = p.offset(d);
                if (inside.contains(q)) continue;
                if (q.getY() <= w.getBottomY() || q.getY() >= w.getTopY() - 1) return null; // leaks out of the world
                if (Math.abs(q.getX() - core.getX()) > MAX_REACH || Math.abs(q.getY() - core.getY()) > MAX_REACH
                    || Math.abs(q.getZ() - core.getZ()) > MAX_REACH) return null;
                if (hull(w.getBlockState(q))) continue;
                inside.add(q);
                if (inside.size() > MAX_INSIDE) return null;
                queue.add(q);
            }
        }
        // the hull: every plating block touching the inside, edges and corners included
        Set<BlockPos> hull = new HashSet<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (BlockPos p : inside) {
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz);
                if (!inside.contains(m) && !hull.contains(m) && hull(w.getBlockState(m))) hull.add(m.toImmutable());
            }
        }
        List<BlockPos> all = new ArrayList<>(inside);
        all.addAll(hull);
        return new Shape(inside, hull, BlockBox.encompassPositions(all).orElseThrow());
    }

    // ------------------------------------------------------------------ launching

    private record Pending(ServerWorld world, BlockPos core, int target, int[] ticks) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    static void launch(ServerWorld w, BlockPos core, int target, ServerPlayerEntity by) {
        if (PENDING.stream().anyMatch(p -> p.world() == w && p.core().equals(core))) return;
        Shape shape = scan(w, core);
        String blocked = shape == null ? null : blocked(w, shape, target);
        if (blocked != null) {
            if (by != null) by.sendMessage(Text.translatable(blocked).formatted(Formatting.RED), true);
            w.playSound(null, core, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1f, 0.6f);
            return;
        }
        if (shape == null) {
            if (by != null) by.sendMessage(Text.translatable("message.chaossuper.machine.unsealed").formatted(Formatting.RED), true);
            w.playSound(null, core, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1f, 0.6f);
            return;
        }
        PENDING.add(new Pending(w, core, target, new int[]{TimeTravel.WARP_TICKS}));
        w.playSound(null, core, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 2f, 0.5f);
        w.playSound(null, core, SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, 0.8f, 1.4f);
        for (Entity e : riders(w, shape)) {
            if (e instanceof ServerPlayerEntity p && ServerPlayNetworking.canSend(p, TimeTravel.TimeWarpPayload.ID)) {
                ServerPlayNetworking.send(p, new TimeTravel.TimeWarpPayload(target));
            }
        }
    }

    private static List<Entity> riders(ServerWorld w, Shape s) {
        BlockBox b = s.bounds();
        Box box = new Box(b.getMinX(), b.getMinY(), b.getMinZ(), b.getMaxX() + 1, b.getMaxY() + 1, b.getMaxZ() + 1);
        return w.getOtherEntities(null, box, e -> !e.hasVehicle() && e.isAlive()
            && (s.inside().contains(e.getBlockPos()) || s.hull().contains(e.getBlockPos())));
    }

    private static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            int left = --p.ticks()[0];
            ServerWorld w = p.world();
            if (!w.getBlockState(p.core()).isOf(ModBlocks.TIME_CORE)) {
                it.remove();
                continue;
            }
            // the hull crackles with light, faster and faster
            int t = TimeTravel.WARP_TICKS - left;
            for (int i = 0; i < 2 + t / 4; i++) {
                double x = p.core().getX() + 0.5 + (w.random.nextDouble() - 0.5) * 6, y = p.core().getY() + w.random.nextDouble() * 3,
                    z = p.core().getZ() + 0.5 + (w.random.nextDouble() - 0.5) * 6;
                w.spawnParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 1, 0, 0, 0, 0.05);
                w.spawnParticles(ParticleTypes.END_ROD, x, y, z, 1, 0, 0.1, 0, 0.02);
            }
            if (t % 8 == 0) w.playSound(null, p.core(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 1.5f, 0.5f + t * 0.03f);
            if (left > 0) continue;
            it.remove();
            Shape shape = scan(w, p.core());
            if (shape == null) {
                w.playSound(null, p.core(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1f, 0.6f);
                continue;
            }
            displace(w, shape, p.target());
        }
    }

    // ------------------------------------------------------------------ the jump itself

    private record Cell(BlockPos pos, BlockState state, NbtCompound data) {}

    private static final int MOVE = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS | Block.MOVED;

    /** Branches are closed to time machines unless their creator allowed them, and a machine must fit inside one. */
    static String blocked(ServerWorld src, Shape shape, int era) {
        var s = src.getServer();
        int here = Branches.idOf(src.getRegistryKey());
        if (here >= 0) {
            var b = Branches.get(s, here);
            if (b != null && !b.machines()) return "message.chaossuper.machine.branch_locked";
        }
        if (era >= TimeTravel.BRANCH_BASE) {
            var b = Branches.get(s, era - TimeTravel.BRANCH_BASE);
            if (b == null || !b.machines()) return "message.chaossuper.machine.branch_locked";
            BlockBox box = shape.bounds();
            if (!b.contains(box.getMinX(), box.getMinZ()) || !b.contains(box.getMaxX(), box.getMaxZ())) return "message.chaossuper.machine.branch_outside";
        }
        return null;
    }

    static void displace(ServerWorld src, Shape shape, int era) {
        if (blocked(src, shape, era) != null) return;
        RegistryKey<World> to = TimeTravel.keyOf(era);
        ServerWorld dest = src.getServer().getWorld(to);
        if (dest == null || dest == src) return;
        BlockBox b = shape.bounds();
        // wake (and, in the Future, age) the landing site first, so nothing overwrites the machine later
        for (int cx = b.getMinX() >> 4; cx <= b.getMaxX() >> 4; cx++) {
            for (int cz = b.getMinZ() >> 4; cz <= b.getMaxZ() >> 4; cz++) {
                var c = dest.getChunk(cx, cz);
                if (TimeTravel.processed(to) && c instanceof WorldChunk wc) FutureWorld.process(dest, wc);
                if (TimeTravel.isBranch(to) && c instanceof WorldChunk wc) Branches.prepare(dest, wc);
            }
        }
        // take a copy of everything, block entities (chests and their contents) included
        List<Cell> cells = new ArrayList<>();
        List<BlockPos> all = new ArrayList<>(shape.inside());
        all.addAll(shape.hull());
        all.sort((a, c) -> Integer.compare(a.getY(), c.getY())); // bottom up: supports before what stands on them
        for (BlockPos pos : all) {
            BlockState s = src.getBlockState(pos);
            BlockEntity be = src.getBlockEntity(pos);
            cells.add(new Cell(pos, s, be == null ? null : be.createNbtWithIdentifyingData(src.getRegistryManager())));
        }
        List<Entity> riders = riders(src, shape);
        // set it down in the other time
        for (Cell c : cells) {
            if (dest.getBlockEntity(c.pos()) != null) dest.removeBlockEntity(c.pos());
            dest.setBlockState(c.pos(), c.state(), MOVE);
            if (c.data() != null) {
                BlockEntity be = dest.getBlockEntity(c.pos());
                if (be != null) {
                    be.read(c.data(), dest.getRegistryManager());
                    be.markDirty();
                }
            }
        }
        // and lift it out of this one
        boolean fromPresent = src.getRegistryKey() == World.OVERWORLD;
        for (int i = cells.size() - 1; i >= 0; i--) {
            Cell c = cells.get(i);
            if (c.data() != null) src.removeBlockEntity(c.pos());
            src.setBlockState(c.pos(), Blocks.AIR.getDefaultState(), MOVE);
            if (fromPresent) FutureWorld.unlog(src, c.pos());
        }
        Timeline.arrived(src.getServer(), era);
        // everyone aboard comes along
        for (Entity e : riders) {
            Entity moved = e.teleportTo(new TeleportTarget(dest, e.getPos(), e.getVelocity(), e.getYaw(), e.getPitch(), TeleportTarget.NO_OP));
            if (moved != null) moved.fallDistance = 0;
            if (moved instanceof ServerPlayerEntity p) {
                p.removeAttached(TimeTravel.SPENT);
                TimeTravel.strain(p);
                p.sendMessage(Text.translatable("message.chaossuper.machine.arrived",
                    TimeTravel.eraTitle(src.getServer(), era)).formatted(Formatting.AQUA), true);
            }
        }
        BlockPos mid = new BlockPos(b.getCenter());
        src.spawnParticles(ParticleTypes.FLASH, mid.getX() + 0.5, mid.getY() + 0.5, mid.getZ() + 0.5, 1, 0, 0, 0, 0);
        src.spawnParticles(ParticleTypes.REVERSE_PORTAL, mid.getX() + 0.5, mid.getY() + 0.5, mid.getZ() + 0.5, 120,
            b.getBlockCountX() / 3.0, b.getBlockCountY() / 3.0, b.getBlockCountZ() / 3.0, 0.1);
        src.playSound(null, mid, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.BLOCKS, 2f, 0.5f);
        dest.spawnParticles(ParticleTypes.REVERSE_PORTAL, mid.getX() + 0.5, mid.getY() + 0.5, mid.getZ() + 0.5, 120,
            b.getBlockCountX() / 2.0, b.getBlockCountY() / 2.0, b.getBlockCountZ() / 2.0, 0.1);
        dest.playSound(null, mid, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 2f, 1.2f);
    }

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(TimeMachine::tick);
    }
}
