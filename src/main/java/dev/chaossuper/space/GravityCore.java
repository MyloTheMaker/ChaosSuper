package dev.chaossuper.space;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.block.ModBlocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The Gravity Core: makes its own gravity, Mario-Galaxy style. Build a planet round one and you can walk all the way
 * round it. Use it to change mode, sneak-use to change its reach, use with redstone dust to change its strength,
 * and use with a compass to turn its direction (for Plane, Cylinder and Ring). Modes:
 * <ul>
 *   <li>Planet: everything falls toward the core.</li>
 *   <li>Cylinder: toward a line through the core (walk round a column).</li>
 *   <li>Ring: toward a circle round the core (a donut world).</li>
 *   <li>Cube: toward the nearest face of a box (six flat worlds).</li>
 *   <li>Plane: one fixed direction, any way up (walk on walls or ceilings).</li>
 *   <li>Repel: everything is pushed away.</li>
 *   <li>Zero-G: no gravity at all, just drift.</li>
 *   <li>Orbit: mobs and items (not players) are drawn into a ring round the core and carried round it; strength sets the speed.</li>
 *   <li>Auto: reads the blocks built round the core and pulls you onto whichever surface of them is nearest.</li>
 * </ul>
 * Gravity only ever points straight along one axis (down, up, north, south, east or west), never at an angle,
 * so every surface is flat ground: a planet is walked face by face, like a cube.
 */
public final class GravityCore {
    private GravityCore() {}

    public static final String[] MODES = {"planet", "cylinder", "ring", "cube", "plane", "repel", "zero", "auto", "orbit"};
    public static final int PLANET = 0, CYLINDER = 1, RING = 2, CUBE = 3, PLANE = 4, REPEL = 5, ZERO = 6, AUTO = 7, ORBIT = 8;
    private static final int[] RADII = {8, 12, 16, 24, 32, 48, 64};

    /** A field at a point: the pull (blocks/tick^2), and whether vanilla gravity is switched off there. */
    public record Field(Vec3d accel, boolean cancelGravity) {}

    private static final Map<World, Set<Core>> SERVER = new WeakHashMap<>(), CLIENT = new WeakHashMap<>();

    private static Set<Core> cores(World w) {
        return (w.isClient ? CLIENT : SERVER).computeIfAbsent(w, k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>()));
    }

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(GravityCore::tickWorld);
    }

    /** The strongest field covering this point, or null if none. */
    public static Field fieldAt(World w, Vec3d at) {
        return fieldAt(w, at, null);
    }

    /** As above, but sticking with {@code prefer} (the current down) unless another way is clearly better: no flicker at edges. */
    public static Field fieldAt(World w, Vec3d at, Vec3d prefer) {
        Set<Core> set = (w.isClient ? CLIENT : SERVER).get(w);
        if (set == null || set.isEmpty()) return null;
        Core best = null;
        double bd = Double.MAX_VALUE;
        for (Core c : set) {
            if (c.isRemoved() || c.mode == ORBIT || c.farFrom(at)) continue; // orbits carry things round; they're not gravity to stand in
            double d = c.nearestSource(at).squaredDistanceTo(at);
            if (d < bd && c.covers(at, d)) { bd = d; best = c; }
        }
        if (best == null) return null;
        return new Field(best.pull(at, prefer), true);
    }

    /** The pull at a point and the core it comes from (for GravityEngine). */
    public record Placed(Vec3d accel, BlockPos pos) {}

    /**
     * The gravity at a point, for GravityEngine: curved for round cores (toward the centre or axis from any side,
     * Mario Galaxy style), straight along one axis for cube, plane and zero cores. Null outside every field.
     */
    public static Placed fieldFor(World w, Vec3d at) {
        Set<Core> set = (w.isClient ? CLIENT : SERVER).get(w);
        if (set == null || set.isEmpty()) return null;
        Core best = null;
        double bd = Double.MAX_VALUE;
        for (Core c : set) {
            if (c.isRemoved() || c.mode == ORBIT || c.farFrom(at)) continue;
            double d = c.nearestSource(at).squaredDistanceTo(at);
            if (d < bd && c.covers(at, d)) { bd = d; best = c; }
        }
        if (best == null) return null;
        Vec3d raw = best.rawPull(at);
        Vec3d a = raw != null && raw.lengthSquared() > 1e-8 ? raw.normalize().multiply(best.strength * 0.02) : best.pull(at, null);
        return new Placed(a, best.getPos());
    }

    /**
     * The true "up" where curved gravity applies (planet, cylinder, ring, repel and auto-shaped cores), before it's
     * snapped to an axis: the camera follows this so walking round a round planet looks curved. Null elsewhere.
     */
    public static Vec3d curvedUpAt(World w, Vec3d at) {
        Set<Core> set = (w.isClient ? CLIENT : SERVER).get(w);
        if (set == null || set.isEmpty()) return null;
        Core best = null;
        double bd = Double.MAX_VALUE;
        for (Core c : set) {
            if (c.isRemoved() || c.mode == ORBIT || c.farFrom(at)) continue;
            double d = c.nearestSource(at).squaredDistanceTo(at);
            if (d < bd && c.covers(at, d)) { bd = d; best = c; }
        }
        if (best == null) return null;
        Vec3d dir = best.rawPull(at);
        return dir == null || dir.lengthSquared() < 1e-8 ? null : dir.normalize().multiply(-1);
    }

    /**
     * Turns a flat-world launch (sideways part + "y" part) to fit the field the entity stands in:
     * sideways runs along the ground, "y" points away from the core. Unchanged outside fields.
     */
    public static Vec3d onPlanet(net.minecraft.entity.Entity e, Vec3d v) {
        // Gravity Changer keeps velocity in the entity's own frame, so a flat-world launch already points the right way
        return v;
    }

    private static void tickWorld(ServerWorld w) {
        Set<Core> set = SERVER.get(w);
        if (set == null || set.isEmpty()) return;
        set.removeIf(Core::isRemoved);
        if (set.isEmpty()) return;
        for (Core c : set) if (c.mode == ORBIT) orbit(w, c);
        // everything else is done by Gravity Changer through GravityLink (bodies, hitboxes, views, mobs)
    }

    /** A quick outline of a core's reach in particles (shown when you change its settings). */
    static void showField(ServerWorld w, Core c) {
        Vec3d cc = Vec3d.ofCenter(c.getPos());
        var dust = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(0.5f, 0.8f, 1f), 1.5f);
        if (c.mode == AUTO) {
            Box b = c.shape();
            if (b == null) return;
            b = b.expand(c.radius);
            for (int i = 0; i <= 24; i++) {
                double t = i / 24.0;
                double x = b.minX + (b.maxX - b.minX) * t, y = b.minY + (b.maxY - b.minY) * t, z = b.minZ + (b.maxZ - b.minZ) * t;
                for (double[] p : new double[][]{{x, b.minY, b.minZ}, {x, b.maxY, b.maxZ}, {b.minX, y, b.minZ}, {b.maxX, y, b.maxZ}, {b.minX, b.minY, z}, {b.maxX, b.maxY, z}})
                    w.spawnParticles(dust, p[0], p[1], p[2], 1, 0, 0, 0, 0);
            }
            return;
        }
        double r = c.mode == ORBIT ? Math.max(2, c.radius * 0.5) : c.radius;
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36, cs = Math.cos(a) * r, sn = Math.sin(a) * r;
            w.spawnParticles(dust, cc.x + cs, cc.y, cc.z + sn, 1, 0, 0, 0, 0);
            if (c.mode != ORBIT) {
                w.spawnParticles(dust, cc.x + cs, cc.y + sn, cc.z, 1, 0, 0, 0, 0);
                w.spawnParticles(dust, cc.x, cc.y + cs, cc.z + sn, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Orbit mode: everything but players is pulled onto a ring (half the reach out, square to the facing) and swept round it. */
    private static void orbit(ServerWorld w, Core c) {
        Vec3d cc = Vec3d.ofCenter(c.getPos()), axis = Vec3d.of(c.facing.getVector());
        double ring = Math.max(2, c.radius * 0.5), speed = c.strength * 0.08; // blocks per tick along the ring
        for (Entity e : w.getOtherEntities(null, new Box(c.getPos()).expand(c.radius), e -> !(e instanceof PlayerEntity) && !e.isSpectator() && !e.hasVehicle())) {
            Vec3d rel = e.getPos().subtract(cc);
            if (rel.lengthSquared() > (double) c.radius * c.radius) continue;
            Vec3d flat = rel.subtract(axis.multiply(rel.dotProduct(axis)));
            if (flat.lengthSquared() < 1e-4) flat = Math.abs(axis.y) > 0.5 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
            Vec3d out = flat.normalize();
            Vec3d along = axis.crossProduct(out).normalize();
            Vec3d onRing = cc.add(out.multiply(ring));
            Vec3d target = onRing.add(along.multiply(speed));
            Vec3d v = target.subtract(e.getPos()).multiply(0.25);
            if (v.length() > 2.5) v = v.normalize().multiply(2.5);
            GravityLink.setWorldVelocity(e, v.add(along.multiply(speed * 0.75)));
            e.fallDistance = 0;
        }
    }

    public static class CoreBlock extends Block implements BlockEntityProvider {
        public CoreBlock(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(CoreBlock::new); }
        @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new Core(pos, state); }

        @Override
        protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
            if (!(world.getBlockEntity(pos) instanceof Core c)) return ActionResult.PASS;
            if (world.isClient) return ActionResult.SUCCESS;
            var held = player.getMainHandStack();
            if (held.isOf(Items.REDSTONE)) c.strength = c.strength % 8 + 1;
            else if (held.isOf(Items.COMPASS)) c.facing = Direction.values()[(c.facing.ordinal() + 1) % 6];
            else if (player.isSneaking()) {
                int i = 0;
                while (i < RADII.length && RADII[i] <= c.radius) i++;
                c.radius = RADII[i % RADII.length];
            } else c.mode = (c.mode + 1) % MODES.length;
            c.changed();
            player.sendMessage(c.describe(), true);
            if (world instanceof ServerWorld sw) showField(sw, c);
            world.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 0.8f, 0.8f + c.mode * 0.1f);
            return ActionResult.SUCCESS;
        }
    }

    public static class Core extends BlockEntity {
        public int mode = PLANET, radius = 24, strength = 4;
        public Direction facing = Direction.DOWN;

        public Core(BlockPos pos, BlockState state) { super(ModBlocks.GRAVITY_CORE_ENTITY, pos, state); }

        public Text describe() {
            return Text.translatable("message.chaossuper.gravity.status", Text.translatable("gravity.chaossuper." + MODES[mode]), radius, strength,
                facing.asString()).formatted(Formatting.AQUA);
        }

        private Box shape;
        private long scanned = Long.MIN_VALUE;

        /** Whether a point is inside this core's field (d2 = squared distance from the core). */
        private List<Vec3d> sources = List.of();
        private long sourcesAt = Long.MIN_VALUE;

        /**
         * The points gravity comes from: the core itself plus every Gravity Modifier joined to it in a chain
         * (touching face to face). Build them in a line or a platform and gravity comes from all of them equally.
         */
        List<Vec3d> sources() {
            if (world == null) return List.of(Vec3d.ofCenter(pos));
            long now = world.getTime();
            if (now - sourcesAt < 40 && !sources.isEmpty()) return sources;
            sourcesAt = now;
            List<Vec3d> out = new ArrayList<>();
            out.add(Vec3d.ofCenter(pos));
            java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
            it.unimi.dsi.fastutil.longs.LongOpenHashSet seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            todo.add(pos);
            seen.add(pos.asLong());
            while (!todo.isEmpty() && out.size() < 256) {
                BlockPos p = todo.poll();
                for (Direction d : Direction.values()) {
                    BlockPos q = p.offset(d);
                    if (!seen.add(q.asLong()) || !world.isChunkLoaded(q) || !world.getBlockState(q).isOf(ModBlocks.GRAVITY_MODIFIER)) continue;
                    out.add(Vec3d.ofCenter(q));
                    todo.add(q);
                }
            }
            sources = out;
            return out;
        }

        /** The closest point gravity comes from. */
        Vec3d nearestSource(Vec3d at) {
            List<Vec3d> src = sources();
            Vec3d best = src.get(0);
            double bd = best.squaredDistanceTo(at);
            for (int i = 1; i < src.size(); i++) {
                double d = src.get(i).squaredDistanceTo(at);
                if (d < bd) { bd = d; best = src.get(i); }
            }
            return best;
        }

        /** A cheap first check: far too far from this core (and any modifier line it could have) to be in its field. */
        boolean farFrom(Vec3d at) {
            double reach = radius + 80;
            return Math.abs(at.x - pos.getX()) > reach || Math.abs(at.y - pos.getY()) > reach || Math.abs(at.z - pos.getZ()) > reach;
        }

        boolean covers(Vec3d at, double d2) {
            if (mode != AUTO) return d2 <= (double) radius * radius;
            Box b = shape();
            return b != null && b.expand(radius).contains(at);
        }

        /**
         * Where a round core really pulls toward: the middle of the planet it's part of (the box round every block
         * connected to it), not the core block itself. A core placed near the surface (or anywhere off-centre) used to
         * pull toward its own block, which right next to it swung the pull wildly with every small step: you slid
         * toward it and rocked there, body and camera wobbling. Modifier lines and a core floating on its own keep the
         * old point-source pull.
         */
        Vec3d planetCentre(Vec3d at) {
            if (sources().size() > 1) return nearestSource(at);
            Box b = shape();
            if (b == null || b.getAverageSideLength() <= 1.5) return Vec3d.ofCenter(pos);
            return b.getCenter();
        }

        /** Auto mode: the box round every block connected to the core (rescanned every 10 seconds). */
        Box shape() {
            if (world == null) return null;
            long now = world.getTime();
            if (shape != null && now - scanned < 200) return shape;
            scanned = now;
            java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
            it.unimi.dsi.fastutil.longs.LongOpenHashSet seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            todo.add(pos);
            seen.add(pos.asLong());
            int x0 = pos.getX(), y0 = pos.getY(), z0 = pos.getZ(), x1 = x0, y1 = y0, z1 = z0;
            while (!todo.isEmpty() && seen.size() < 24000) {
                BlockPos p = todo.poll();
                for (Direction d : Direction.values()) {
                    BlockPos q = p.offset(d);
                    if (Math.abs(q.getX() - pos.getX()) > 64 || Math.abs(q.getY() - pos.getY()) > 64 || Math.abs(q.getZ() - pos.getZ()) > 64) continue;
                    if (!seen.add(q.asLong()) || !world.isChunkLoaded(q) || world.getBlockState(q).isAir()) continue;
                    todo.add(q);
                    x0 = Math.min(x0, q.getX()); y0 = Math.min(y0, q.getY()); z0 = Math.min(z0, q.getZ());
                    x1 = Math.max(x1, q.getX()); y1 = Math.max(y1, q.getY()); z1 = Math.max(z1, q.getZ());
                }
            }
            shape = new Box(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1);
            return shape;
        }

        private static final Vec3d[] AXES = {new Vec3d(0, -1, 0), new Vec3d(0, 1, 0), new Vec3d(0, 0, -1), new Vec3d(0, 0, 1), new Vec3d(-1, 0, 0), new Vec3d(1, 0, 0)};

        /** Auto mode: the nearest built surface straight along an axis. */
        private Vec3d autoDir(Vec3d at, Vec3d prefer) {
            Box b = shape();
            if (b == null) return Vec3d.ZERO;
            BlockPos.Mutable m = new BlockPos.Mutable();
            double best = Double.MAX_VALUE, preferDist = Double.MAX_VALUE;
            Vec3d bestDir = null;
            int reach = Math.max(4, radius);
            for (Vec3d a : AXES) {
                for (int i = 0; i <= reach; i++) {
                    m.set(at.x + a.x * i, at.y + a.y * i, at.z + a.z * i);
                    if (!b.contains(Vec3d.ofCenter(m))) { if (i > 0 && !b.expand(1).contains(Vec3d.ofCenter(m))) break; else continue; }
                    if (world.getBlockState(m).isAir()) continue;
                    if (i < best) { best = i; bestDir = a; }
                    if (prefer != null && a.dotProduct(prefer) > 0.9) preferDist = i;
                    break;
                }
            }
            if (prefer != null && preferDist <= best + 1.5) return snap(prefer);
            if (bestDir != null) return bestDir;
            return snap(b.getCenter().subtract(at)); // nothing in line: fall toward the middle
        }

        /** The strongest single axis of a direction, keeping {@code prefer} if it's nearly as strong. */
        static Vec3d snap(Vec3d d) {
            return snap(d, null);
        }

        static Vec3d snap(Vec3d d, Vec3d prefer) {
            if (d.lengthSquared() < 1e-8) return Vec3d.ZERO;
            double ax = Math.abs(d.x), ay = Math.abs(d.y), az = Math.abs(d.z), max = Math.max(ax, Math.max(ay, az));
            if (prefer != null) {
                double along = d.dotProduct(prefer);
                if (along > 0 && along >= max * 0.5) return snap(prefer);
            }
            return ay >= ax && ay >= az ? new Vec3d(0, Math.signum(d.y), 0) : ax >= az ? new Vec3d(Math.signum(d.x), 0, 0) : new Vec3d(0, 0, Math.signum(d.z));
        }

        public Vec3d pull(Vec3d at) {
            return pull(at, null);
        }

        /** The unsnapped pull direction for curved modes (null for cube, plane, zero and the like). */
        Vec3d rawPull(Vec3d at) {
            Vec3d axis = Vec3d.of(facing.getVector());
            if (mode == AUTO) { Box b = shape(); return b == null ? null : roundedBox(at, b); }
            Vec3d rel = at.subtract(mode == PLANET || mode == REPEL ? planetCentre(at) : nearestSource(at));
            return switch (mode) {
                case CUBE -> {
                    // flat faces, rounded edges (Mario Galaxy style): gravity sweeps round an edge over a few blocks
                    double m = Math.max(Math.abs(rel.x), Math.max(Math.abs(rel.y), Math.abs(rel.z)));
                    Vec3d c = nearestSource(at);
                    yield roundedBox(at, new Box(c.x - m, c.y - m, c.z - m, c.x + m, c.y + m, c.z + m));
                }
                case PLANET -> rel.multiply(-1);
                case REPEL -> rel;
                case CYLINDER -> rel.subtract(axis.multiply(rel.dotProduct(axis))).multiply(-1);
                case RING -> {
                    Vec3d flat = rel.subtract(axis.multiply(rel.dotProduct(axis)));
                    Vec3d onRing = flat.lengthSquared() < 1e-4 ? new Vec3d(radius * 0.5, 0, 0) : flat.normalize().multiply(radius * 0.5);
                    yield onRing.subtract(rel);
                }
                default -> null;
            };
        }

        /**
         * Pull toward a box with rounded edges: straight down onto each flat face, turning smoothly over the last
         * few blocks near an edge or corner, so walking over an edge is a smooth roll rather than a sudden flip.
         */
        static Vec3d roundedBox(Vec3d at, Box b) {
            double r = Math.min(3.0, 0.5 * Math.min(b.getLengthX(), Math.min(b.getLengthY(), b.getLengthZ())));
            Vec3d inner = new Vec3d(clampMid(at.x, b.minX + r, b.maxX - r), clampMid(at.y, b.minY + r, b.maxY - r),
                clampMid(at.z, b.minZ + r, b.maxZ - r));
            Vec3d q = at.subtract(inner);
            return q.lengthSquared() < 1e-6 ? b.getCenter().subtract(at) : q.multiply(-1);
        }

        private static double clampMid(double v, double lo, double hi) {
            return lo > hi ? (lo + hi) / 2 : Math.max(lo, Math.min(hi, v));
        }

        /** The pull at a point: always straight along one axis. */
        public Vec3d pull(Vec3d at, Vec3d prefer) {
            Vec3d pref = prefer == null || prefer.lengthSquared() < 1e-6 ? null : prefer.normalize();
            if (mode == AUTO) {
                Vec3d d = autoDir(at, pref);
                return d.multiply(strength * 0.02);
            }
            double g = strength * 0.02;
            Vec3d c = mode == PLANE || mode == ZERO ? Vec3d.ofCenter(pos) : nearestSource(at), rel = at.subtract(c);
            Vec3d axis = Vec3d.of(facing.getVector());
            Vec3d dir = switch (mode) {
                case PLANET -> rel.multiply(-1);
                case REPEL -> rel;
                case CYLINDER -> rel.subtract(axis.multiply(rel.dotProduct(axis))).multiply(-1);
                case RING -> {
                    Vec3d flat = rel.subtract(axis.multiply(rel.dotProduct(axis)));
                    Vec3d onRing = flat.lengthSquared() < 1e-4 ? new Vec3d(radius * 0.5, 0, 0) : flat.normalize().multiply(radius * 0.5);
                    yield onRing.subtract(rel);
                }
                case CUBE -> rel.multiply(-1); // snapped to a face below (sticking with the current one)
                case PLANE -> axis;
                default -> Vec3d.ZERO;
            };
            return dir.lengthSquared() < 1e-6 ? Vec3d.ZERO : snap(dir, pref).multiply(g);
        }

        void changed() {
            markDirty();
            if (world != null) world.updateListeners(pos, getCachedState(), getCachedState(), 3);
        }

        @Override public void setWorld(World w) { super.setWorld(w); cores(w).add(this); }

        @Override public void markRemoved() {
            super.markRemoved();
            if (world != null) cores(world).remove(this);
        }

        @Override protected void writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup r) {
            super.writeNbt(n, r);
            n.putInt("Mode", mode);
            n.putInt("Radius", radius);
            n.putInt("Strength", strength);
            n.putInt("Facing", facing.ordinal());
        }

        @Override protected void readNbt(NbtCompound n, RegistryWrapper.WrapperLookup r) {
            super.readNbt(n, r);
            mode = Math.floorMod(n.getInt("Mode"), MODES.length);
            radius = n.contains("Radius") ? Math.max(2, Math.min(96, n.getInt("Radius"))) : 24;
            strength = n.contains("Strength") ? Math.max(1, Math.min(8, n.getInt("Strength"))) : 4;
            facing = n.contains("Facing") ? Direction.values()[Math.floorMod(n.getInt("Facing"), 6)] : Direction.DOWN;
        }

        @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup r) { return createNbt(r); }
        @Override public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }
    }

    public static List<String> modes() { return List.of(MODES); }

    /** Players in a field never take fall damage there (the server side of GravityClient). */
    public static void playerTick(MinecraftServer s) {
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            if (fieldAt(p.getWorld(), p.getBoundingBox().getCenter()) != null) p.fallDistance = 0;
        }
    }
}
