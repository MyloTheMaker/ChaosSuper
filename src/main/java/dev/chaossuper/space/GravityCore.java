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
 * </ul>
 */
public final class GravityCore {
    private GravityCore() {}

    public static final String[] MODES = {"planet", "cylinder", "ring", "cube", "plane", "repel", "zero"};
    public static final int PLANET = 0, CYLINDER = 1, RING = 2, CUBE = 3, PLANE = 4, REPEL = 5, ZERO = 6;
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
        Set<Core> set = (w.isClient ? CLIENT : SERVER).get(w);
        if (set == null || set.isEmpty()) return null;
        Core best = null;
        double bd = Double.MAX_VALUE;
        for (Core c : set) {
            if (c.isRemoved()) continue;
            double d = Vec3d.ofCenter(c.getPos()).squaredDistanceTo(at);
            if (d <= (double) c.radius * c.radius && d < bd) { bd = d; best = c; }
        }
        if (best == null) return null;
        return new Field(best.pull(at), true);
    }

    /**
     * Turns a flat-world launch (sideways part + "y" part) to fit the field the entity stands in:
     * sideways runs along the ground, "y" points away from the core. Unchanged outside fields.
     */
    public static Vec3d onPlanet(net.minecraft.entity.Entity e, Vec3d v) {
        Field f = fieldAt(e.getWorld(), e.getBoundingBox().getCenter());
        if (f == null || f.accel().lengthSquared() < 1e-8) return v;
        Vec3d up = f.accel().normalize().multiply(-1);
        Vec3d h = new Vec3d(v.x, 0, v.z);
        double hl = h.length();
        Vec3d t = h.subtract(up.multiply(h.dotProduct(up)));
        if (t.lengthSquared() < 1e-4 && hl > 1e-4) {
            Vec3d cur = e.getVelocity();
            t = cur.subtract(up.multiply(cur.dotProduct(up)));
        }
        t = t.lengthSquared() < 1e-4 ? Vec3d.ZERO : t.normalize().multiply(hl);
        return t.add(up.multiply(v.y));
    }

    private static void tickWorld(ServerWorld w) {
        Set<Core> set = SERVER.get(w);
        if (set == null || set.isEmpty()) return;
        for (Core c : new ArrayList<>(set)) {
            if (c.isRemoved()) { set.remove(c); continue; }
            Vec3d cc = Vec3d.ofCenter(c.getPos());
            for (Entity e : w.getOtherEntities(null, new Box(c.getPos()).expand(c.radius), e -> !e.isSpectator() && !e.hasNoGravity() && !e.hasVehicle())) {
                Vec3d at = e.getBoundingBox().getCenter();
                if (at.squaredDistanceTo(cc) > (double) c.radius * c.radius) continue;
                if (fieldAt(w, at) == null) continue;
                Field f = fieldAt(w, at);
                e.fallDistance = 0;
                if (e instanceof PlayerEntity) continue; // players move themselves (GravityClient)
                double vanilla = e instanceof LivingEntity ? 0.08 : 0.04;
                Vec3d acc = f.accel();
                e.setVelocity(e.getVelocity().add(acc.x, vanilla + acc.y, acc.z));
                e.velocityModified = true;
            }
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

        /** The pull at a point. */
        public Vec3d pull(Vec3d at) {
            double g = strength * 0.02;
            Vec3d c = Vec3d.ofCenter(pos), rel = at.subtract(c);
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
                case CUBE -> {
                    double ax = Math.abs(rel.x), ay = Math.abs(rel.y), az = Math.abs(rel.z);
                    yield ax >= ay && ax >= az ? new Vec3d(-Math.signum(rel.x), 0, 0) : ay >= az ? new Vec3d(0, -Math.signum(rel.y), 0) : new Vec3d(0, 0, -Math.signum(rel.z));
                }
                case PLANE -> axis;
                default -> Vec3d.ZERO;
            };
            return dir.lengthSquared() < 1e-6 ? Vec3d.ZERO : dir.normalize().multiply(g);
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
