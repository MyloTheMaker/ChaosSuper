package dev.chaossuper.movie;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * A ring from the Ring Bag. Thrown, it flies like a ring; when it hits something (or after a second in the air) it
 * opens into a golden portal to wherever the bag was set, like in the movies. Anything that walks through goes there.
 */
public class PortalRingEntity extends ThrownItemEntity {
    private static final Vector3f GOLD = new Vector3f(1f, 0.8f, 0.15f), PALE = new Vector3f(1f, 0.95f, 0.6f);
    private static final double RADIUS = 1.3;

    private static final net.minecraft.entity.data.TrackedData<Boolean> OPEN = net.minecraft.entity.data.DataTracker.registerData(
        PortalRingEntity.class, net.minecraft.entity.data.TrackedDataHandlerRegistry.BOOLEAN);
    private static final net.minecraft.entity.data.TrackedData<Float> FACING = net.minecraft.entity.data.DataTracker.registerData(
        PortalRingEntity.class, net.minecraft.entity.data.TrackedDataHandlerRegistry.FLOAT);

    private boolean open;
    private int openTicks, flightTicks;
    private float facing;
    private String destDim = "";
    private Vec3d dest = Vec3d.ZERO;
    private float destYaw;
    private final Set<UUID> sent = new HashSet<>();

    public PortalRingEntity(EntityType<? extends PortalRingEntity> type, World world) {
        super(type, world);
    }

    public PortalRingEntity(World world, LivingEntity owner, String dim, Vec3d dest, float yaw) {
        super(Movie.PORTAL_RING, owner, world);
        this.destDim = dim;
        this.dest = dest;
        this.destYaw = yaw;
    }

    @Override
    protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(OPEN, false);
        builder.add(FACING, 0f);
    }

    /** For the renderer: whether it has opened into a portal, and which way the opening faces. */
    public boolean isOpen() {
        return dataTracker.get(OPEN);
    }

    public float facing() {
        return dataTracker.get(FACING);
    }

    /** The portal's size, opening up over its first few ticks (client side, counted from when it opened). */
    public int clientOpenAge;

    @Override
    protected Item getDefaultItem() {
        return ModItems.RING;
    }

    @Override
    protected void onCollision(HitResult hit) {
        if (open || getWorld().isClient) return;
        Vec3d at = hit.getPos();
        if (hit instanceof BlockHitResult b) {
            // open just in front of the surface it hit, standing on the ground if it hit the floor
            at = at.add(Vec3d.of(b.getSide().getVector()).multiply(RADIUS * 0.9));
        }
        openAt(at);
    }

    private void openAt(Vec3d at) {
        Vec3d v = getVelocity();
        facing = (float) Math.atan2(v.z, v.x);
        open = true;
        openTicks = 0;
        dataTracker.set(OPEN, true);
        dataTracker.set(FACING, facing);
        setVelocity(Vec3d.ZERO);
        setNoGravity(true);
        setPosition(at);
        setItem(ItemStack.EMPTY); // the portal is drawn with particles
        if (getWorld() instanceof ServerWorld w) {
            limitPerOwner(w);
            // start loading the far side now, in the background, so it's ready by the time anyone steps through
            ServerWorld to = target(w);
            Vec3d safe = to == null ? null : dev.chaossuper.sonic.SafeWarp.sanitize(to, dest);
            if (safe != null) dev.chaossuper.sonic.SafeWarp.preload(to, net.minecraft.util.math.BlockPos.ofFloored(safe));
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.NEUTRAL, 1.2f, 1.4f);
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, SoundCategory.NEUTRAL, 1f, 1.6f);
            w.spawnParticles(ParticleTypes.FLASH, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        }
    }

    /** Each thrower keeps at most 3 portals open: opening a 4th closes their oldest. */
    private static final java.util.Map<UUID, java.util.ArrayDeque<PortalRingEntity>> OPEN_BY = new java.util.HashMap<>();

    private void limitPerOwner(ServerWorld w) {
        Entity owner = getOwner();
        if (owner == null) return;
        var q = OPEN_BY.computeIfAbsent(owner.getUuid(), k -> new java.util.ArrayDeque<>());
        q.removeIf(r -> r.isRemoved() || r == this);
        q.add(this);
        while (q.size() > 3) {
            PortalRingEntity old = q.poll();
            if (old != null && !old.isRemoved()) old.discard();
        }
        if (OPEN_BY.size() > 512) OPEN_BY.values().removeIf(d -> d.stream().allMatch(Entity::isRemoved));
    }

    @Override
    public void tick() {
        try {
            tickSafely();
        } catch (Throwable ex) {
            // a broken portal just closes; it never takes the server with it
            ChaosSuper.LOGGER.warn("Ring portal {} failed and was closed", this, ex);
            if (!getWorld().isClient) discard();
        }
    }

    private void tickSafely() {
        if (!getWorld().isClient && !Config.sonic().ringBagPortals) { discard(); return; } // portals are switched off
        if (getWorld().isClient) {
            if (isOpen()) age++; // hangs in place; the server runs the portal
            else super.tick();
            return;
        }
        if (!open) {
            super.tick();
            if (!getWorld().isClient && !isRemoved() && ++flightTicks > 20) openAt(getPos()); // opens in mid-air if it hits nothing
            if (age > 200) discard(); // never left flying about
            return;
        }
        if (!(getWorld() instanceof ServerWorld w)) return;
        openTicks++;
        if (openTicks > MathHelperClamp(Config.sonic().ringBagPortalSeconds) * 20) {
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.NEUTRAL, 0.8f, 1.6f);
            w.spawnParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 30, 0.6, 0.6, 0.6, 0.05);
            discard();
            return;
        }
        // the ring: a spinning golden circle with a swirl inside, opening up over the first few ticks
        double grow = Math.min(1.0, openTicks / 6.0);
        double r = RADIUS * grow;
        Vec3d along = new Vec3d(-Math.sin(facing), 0, Math.cos(facing)); // across the opening
        Vec3d up = new Vec3d(0, 1, 0);
        double spin = openTicks * 0.15;
        if (openTicks % 4 == 0) {
            // sparkles around the rim (the ring itself is drawn by the game)
            for (int i = 0; i < 4; i++) {
                double a = spin * 3 + i * Math.PI / 2;
                Vec3d p = getPos().add(along.multiply(Math.cos(a) * r)).add(up.multiply(Math.sin(a) * r));
                w.spawnParticles(new DustParticleEffect(PALE, 0.8f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
        for (int i = 0; i < 6; i++) {
            double a = -spin * 2 + i * Math.PI / 3, rr = r * (0.3 + 0.6 * ((openTicks + i * 3) % 10) / 10.0);
            Vec3d p = getPos().add(along.multiply(Math.cos(a) * rr)).add(up.multiply(Math.sin(a) * rr));
            w.spawnParticles(ParticleTypes.PORTAL, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        if (openTicks % 30 == 0) w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_PORTAL_AMBIENT, SoundCategory.NEUTRAL, 0.25f, 1.8f);
        if (openTicks < 6) return;
        // through it
        ServerWorld to = target(w);
        if (to == null) return;
        Vec3d safeDest = dev.chaossuper.sonic.SafeWarp.sanitize(to, dest);
        if (safeDest == null) { discard(); return; }
        if (openTicks % 100 == 0) dev.chaossuper.sonic.SafeWarp.preload(to, net.minecraft.util.math.BlockPos.ofFloored(safeDest));
        int sentThisTick = 0;
        Vec3d normal = new Vec3d(Math.cos(facing), 0, Math.sin(facing));
        for (Entity e : w.getOtherEntities(this, new Box(getPos(), getPos()).expand(RADIUS + 0.5),
            e -> e.isAlive() && !e.isSpectator() && !(e instanceof ProjectileEntity) && !e.hasVehicle() && !sent.contains(e.getUuid()))) {
            Vec3d mid = e.getBoundingBox().getCenter().subtract(getPos());
            double depth = Math.abs(mid.dotProduct(normal));
            double across = mid.subtract(normal.multiply(mid.dotProduct(normal))).length();
            if (depth > 0.6 || across > RADIUS) continue;
            if (sentThisTick >= 4 || sent.size() > 200) break;
            if (!send(to, e, safeDest, destYaw)) continue;
            sent.add(e.getUuid());
            sentThisTick++;
            w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.NEUTRAL, 1f, 1.3f);
        }
    }

    private static int MathHelperClamp(int secs) {
        return Math.max(1, Math.min(120, secs));
    }

    /**
     * Sends an entity through, via SafeWarp: the far side is loaded in the background (never on the server thread),
     * and the move happens between ticks once it's ready. Returns false if it couldn't be queued right now.
     */
    private static boolean send(ServerWorld to, Entity e, Vec3d dest, float yaw) {
        return dev.chaossuper.sonic.SafeWarp.queue(e, to, net.minecraft.util.math.BlockPos.ofFloored(dest), en -> {
            Entity moved = en.teleportTo(new TeleportTarget(to, dest, en.getVelocity(), yaw, en.getPitch(), TeleportTarget.NO_OP));
            if (moved == null) return;
            moved.fallDistance = 0;
            to.spawnParticles(new DustParticleEffect(GOLD, 1.5f), dest.x, dest.y + 1, dest.z, 30, 0.5, 0.8, 0.5, 0);
            to.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.NEUTRAL, 1f, 1.5f);
            if (moved instanceof ServerPlayerEntity p) ChaosSuper.grant(p, "ring_portal");
        });
    }

    private ServerWorld target(ServerWorld here) {
        if (destDim.isEmpty()) return null;
        Identifier id = Identifier.tryParse(destDim);
        if (id == null) return null;
        ServerWorld w = here.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
        if (w == null) return null;
        if (w != here && !Config.sonic().ringBagCrossDimension) return null;
        return w;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("Open", open);
        nbt.putInt("OpenTicks", openTicks);
        nbt.putFloat("Facing", facing);
        nbt.putString("DestDim", destDim);
        nbt.putDouble("DestX", dest.x);
        nbt.putDouble("DestY", dest.y);
        nbt.putDouble("DestZ", dest.z);
        nbt.putFloat("DestYaw", destYaw);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        open = nbt.getBoolean("Open");
        openTicks = nbt.getInt("OpenTicks");
        facing = nbt.getFloat("Facing");
        destDim = nbt.getString("DestDim");
        dest = new Vec3d(nbt.getDouble("DestX"), nbt.getDouble("DestY"), nbt.getDouble("DestZ"));
        destYaw = nbt.getFloat("DestYaw");
        if (open) {
            setNoGravity(true);
            dataTracker.set(OPEN, true);
            dataTracker.set(FACING, facing);
        }
    }
}
