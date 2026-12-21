package dev.chaossuper.block;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** A Warp Ring's link (another ring, maybe in another dimension) and the teleporting itself. */
public class WarpRingBlockEntity extends BlockEntity {
    /** The ring's radius and how far its centre floats above the block. */
    public static final double RADIUS = 1.35, CENTER_Y = 1.45;

    @Nullable private RegistryKey<World> targetWorld;
    @Nullable private BlockPos targetPos;
    /** entity -> server tick it may warp again (so it doesn't bounce straight back). */
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    /** Warps are done after the world tick (never while the world is busy ticking block entities). */
    private static final java.util.List<Runnable> PENDING = new java.util.ArrayList<>();

    public static void flush(net.minecraft.server.MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        java.util.List<Runnable> run = new java.util.ArrayList<>(PENDING);
        PENDING.clear();
        for (Runnable r : run) r.run();
    }

    public WarpRingBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WARP_RING_ENTITY, pos, state);
    }

    public boolean linked() {
        return targetWorld != null && targetPos != null;
    }

    @Nullable public RegistryKey<World> targetWorld() { return targetWorld; }
    @Nullable public BlockPos targetPos() { return targetPos; }

    public Direction facing() {
        BlockState s = getCachedState();
        return s.contains(WarpRingBlock.FACING) ? s.get(WarpRingBlock.FACING) : Direction.NORTH;
    }

    public Vec3d center() {
        return Vec3d.ofBottomCenter(pos).add(0, CENTER_Y, 0);
    }

    public void link(RegistryKey<World> world, BlockPos target) {
        targetWorld = world;
        targetPos = target;
        sync();
    }

    public void unlink() {
        targetWorld = null;
        targetPos = null;
        sync();
    }

    /** Called when this ring is broken: its partner forgets it. */
    public void unlinkPartner() {
        if (!(world instanceof ServerWorld sw) || !linked()) return;
        ServerWorld tw = sw.getServer().getWorld(targetWorld);
        if (tw != null && tw.isChunkLoaded(targetPos) && tw.getBlockEntity(targetPos) instanceof WarpRingBlockEntity other
            && pos.equals(other.targetPos)) {
            other.unlink();
        }
    }

    private void sync() {
        markDirty();
        if (world != null) world.updateListeners(pos, getCachedState(), getCachedState(), 3);
    }

    public static void serverTick(World world, BlockPos pos, BlockState state, WarpRingBlockEntity be) {
        if (!(world instanceof ServerWorld sw) || !be.linked() || !dev.chaossuper.config.Config.sonic().warpRings) return;
        Vec3d c = be.center();
        Vec3d n = Vec3d.of(be.facing().getVector());
        if (world.getTime() % 4 == 0) {
            double a = world.getTime() * 0.2;
            sw.spawnParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * n.z * RADIUS, c.y + Math.sin(a) * RADIUS, c.z + Math.cos(a) * n.x * RADIUS,
                1, 0, 0, 0, 0);
        }
        if (world.getTime() % 100 == (pos.asLong() & 63) && be.linked()) {
            ServerWorld far = sw.getServer().getWorld(be.targetWorld);
            if (far != null && !sw.getPlayers(pl -> pl.squaredDistanceTo(c) < 24 * 24).isEmpty()) dev.chaossuper.sonic.SafeWarp.preload(far, be.targetPos);
        }
        Box box = new Box(c, c).expand(RADIUS + 0.5);
        long now = sw.getServer().getTicks();
        for (Entity e : sw.getOtherEntities(null, box, e -> e.isAlive() && !e.isSpectator() && !e.hasVehicle() && !e.hasPassengers()
            && !(e instanceof AbstractDecorationEntity))) {
            Long until = COOLDOWN.get(e.getUuid());
            if (until != null && until > now) continue;
            Vec3d rel = e.getBoundingBox().getCenter().subtract(c);
            double along = rel.dotProduct(n);
            Vec3d inPlane = rel.subtract(n.multiply(along));
            if (Math.abs(along) > 0.45 || inPlane.length() > RADIUS - 0.2) continue;
            int side = along >= 0 ? -1 : 1;
            COOLDOWN.put(e.getUuid(), now + 20);
            ServerWorld to = sw.getServer().getWorld(be.targetWorld);
            if (to == null || !be.linked()) continue;
            if (to != sw && !dev.chaossuper.config.Config.sonic().warpRingsCrossDimension) continue;
            // the far ring's chunk loads in the background; the move happens once it's ready (never blocks the server)
            dev.chaossuper.sonic.SafeWarp.queue(e, to, be.targetPos, en -> { if (!be.isRemoved()) be.warp(sw, en, side, sw.getServer().getTicks()); });
        }
        if (now % 1200 == 0) COOLDOWN.values().removeIf(t -> t < now);
    }

    /** @param side which way the entity was crossing: +1 along the ring's facing, -1 against it */
    private void warp(ServerWorld from, Entity e, int side, long now) {
        ServerWorld to = from.getServer().getWorld(targetWorld);
        if (to == null || !linked()) return;
        if (to != from && !dev.chaossuper.config.Config.sonic().warpRingsCrossDimension) return;
        if (!dev.chaossuper.sonic.SafeWarp.loaded(to, targetPos)) return; // SafeWarp only calls once it's loaded
        if (!(to.getBlockEntity(targetPos) instanceof WarpRingBlockEntity target)) {
            unlink();
            return;
        }
        Vec3d v = e.getVelocity();
        Vec3d n = Vec3d.of(facing().getVector());
        // which side did it cross from? going with the ring's facing comes out going with the other's facing
        double vn = v.dotProduct(n);
        int dir = Math.abs(vn) > 0.02 ? (vn > 0 ? 1 : -1) : side;
        Vec3d tn = Vec3d.of(target.facing().getVector()).multiply(dir);
        double speed = Math.max(0.3, Math.sqrt(v.x * v.x + v.z * v.z));
        Vec3d out = target.center().add(tn.multiply(1.1)).subtract(0, e.getHeight() * 0.5, 0);
        Vec3d vel = new Vec3d(tn.x * speed, Math.max(v.y, 0.05), tn.z * speed);
        float yaw = (float) Math.toDegrees(Math.atan2(-tn.x, tn.z));
        COOLDOWN.put(e.getUuid(), now + 20);
        from.spawnParticles(ParticleTypes.FLASH, center().x, center().y, center().z, 1, 0, 0, 0, 0);
        from.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 1f, 1.9f);
        Entity moved = e.teleportTo(new TeleportTarget(to, out, vel, yaw, e.getPitch(), TeleportTarget.NO_OP));
        if (moved != null) {
            COOLDOWN.put(moved.getUuid(), now + 20);
            moved.setVelocity(vel);
            moved.velocityModified = true;
            moved.fallDistance = 0;
        }
        to.spawnParticles(ParticleTypes.FLASH, target.center().x, target.center().y, target.center().z, 1, 0, 0, 0, 0);
        to.playSound(null, targetPos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 1f, 1.9f);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        if (linked()) {
            nbt.putString("TargetWorld", targetWorld.getValue().toString());
            nbt.putLong("TargetPos", targetPos.asLong());
        }
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        if (nbt.contains("TargetWorld")) {
            targetWorld = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(nbt.getString("TargetWorld")));
            targetPos = BlockPos.fromLong(nbt.getLong("TargetPos"));
        } else {
            targetWorld = null;
            targetPos = null;
        }
    }

    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }
}
