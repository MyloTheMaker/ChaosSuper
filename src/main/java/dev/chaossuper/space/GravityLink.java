package dev.chaossuper.space;

import gravity_changer.GravityComponent;
import gravity_changer.api.GravityChangerAPI;
import gravity_changer.api.RotationParameters;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Hooks Gravity Cores into the bundled Gravity Changer: every tick, each entity in a field gets that field's
 * direction (always one axis) and strength. Gravity Changer then turns its body, hitbox, view and controls properly.
 * Players also swing round edges: walk off a face and you're carried 90 degrees round onto the next one.
 */
public final class GravityLink {
    private GravityLink() {}

    private static final class State { BlockPos ground; boolean grounded; Direction pending; int pendingTicks; }
    /** How long gravity turns take (smooth), and how many ticks a new direction must win before you turn (no flicker). */
    private static final int TURN_MS = 450, SETTLE_TICKS = 5;

    private static RotationParameters turn() {
        return RotationParameters.getDefault().withRotationTimeMs(TURN_MS);
    }
    private static final Map<Entity, State> CLIENT = new WeakHashMap<>(), SERVER = new WeakHashMap<>();

    public static void init() {
        GravityComponent.GRAVITY_UPDATE_EVENT.register((entity, comp) -> {
            try {
                update(entity, comp);
            } catch (Exception e) {
                dev.chaossuper.ChaosSuper.LOGGER.warn("Gravity Core update failed", e);
            }
        });
    }

    private static Vec3d vec(Direction d) { return Vec3d.of(d.getVector()); }

    private static void update(Entity e, GravityComponent comp) {
        if (e.isSpectator()) return;
        Direction cur = comp.getCurrGravityDirection();
        Vec3d down = vec(cur), up = down.multiply(-1);
        // judged just above the feet: Gravity Changer turns you about your feet, so this point doesn't jump when you turn
        Vec3d center = e.getPos().add(up.multiply(0.3));
        if (e instanceof PlayerEntity p) {
            State s = (e.getWorld().isClient ? CLIENT : SERVER).computeIfAbsent(e, k -> new State());
            boolean grounded = p.isOnGround();
            if (grounded) s.ground = BlockPos.ofFloored(p.getPos().add(down.multiply(0.2)));
            if (!grounded && s.grounded && s.ground != null && !p.getAbilities().flying) {
                Direction n = wrap(p, s.ground, cur);
                if (n != null) {
                    s.grounded = false;
                    comp.applyGravityDirectionEffect(n.getOpposite(), turn(), 10.0);
                    return;
                }
            }
            s.grounded = grounded;
        }
        GravityCore.Field f = GravityCore.fieldAt(e.getWorld(), center, down);
        if (f == null) {
            if (e.getWorld().getRegistryKey() == Space.SPACE) comp.applyGravityStrengthEffect(0.35); // floaty between planets
            return;
        }
        Vec3d a = f.accel();
        if (a.lengthSquared() < 1e-10) {
            comp.applyGravityStrengthEffect(0.0); // zero-G
            return;
        }
        Direction want = Direction.getFacing(a.x, a.y, a.z);
        if (want != cur) {
            // a new direction has to keep winning for a few ticks before you turn: no flicker at edges and corners
            State s = (e.getWorld().isClient ? CLIENT : SERVER).computeIfAbsent(e, k -> new State());
            if (s.pending != want) { s.pending = want; s.pendingTicks = 0; }
            if (++s.pendingTicks < SETTLE_TICKS) want = cur;
        } else {
            State s = (e.getWorld().isClient ? CLIENT : SERVER).get(e);
            if (s != null) s.pending = null;
        }
        comp.applyGravityDirectionEffect(want, turn(), 10.0);
        comp.applyGravityStrengthEffect(Math.max(0.1, a.length() / 0.08));
    }

    /**
     * Walked off an edge of the block you stood on: if the field there agrees, move your feet round the edge onto
     * the next face and return that face's up. (Gravity Changer turns you about your feet for a 90 degree change.)
     */
    private static Direction wrap(PlayerEntity p, BlockPos ground, Direction cur) {
        Box b = new Box(ground);
        Vec3d u = vec(cur.getOpposite()), feet = p.getPos();
        Direction best = null;
        double over = 0.05;
        for (Direction d : Direction.values()) {
            if (d.getAxis() == cur.getAxis()) continue;
            Vec3d a = vec(d);
            double face = d.getDirection() == Direction.AxisDirection.POSITIVE ? b.getMax(d.getAxis()) : -b.getMin(d.getAxis());
            double o = feet.dotProduct(a) - face;
            if (o > over) { over = o; best = d; }
        }
        if (best == null) return null;
        Vec3d n = vec(best);
        GravityCore.Field f = GravityCore.fieldAt(p.getWorld(), feet.add(n.multiply(0.3)), n.multiply(-1));
        if (f == null || f.accel().lengthSquared() < 1e-8 || f.accel().normalize().dotProduct(n) > -0.99) return null;
        if (p.getWorld().isClient || !(p instanceof net.minecraft.server.network.ServerPlayerEntity)) {
            double pn = best.getDirection() == Direction.AxisDirection.POSITIVE ? b.getMax(best.getAxis()) : b.getMin(best.getAxis());
            Direction ud = cur.getOpposite();
            double pu = ud.getDirection() == Direction.AxisDirection.POSITIVE ? b.getMax(ud.getAxis()) : b.getMin(ud.getAxis());
            double a = feet.dotProduct(n) - pn * best.getDirection().offset();
            double bb = feet.dotProduct(u) - pu * ud.getDirection().offset();
            Vec3d nf = feet.add(n.multiply(bb - a + 0.02)).add(u.multiply(-a - bb));
            p.setPosition(nf.x, nf.y, nf.z);
        }
        return best;
    }

    /** Sets an entity's velocity given in world directions (Gravity Changer keeps velocity in the entity's own frame). */
    public static void setWorldVelocity(Entity e, Vec3d v) {
        GravityChangerAPI.setWorldVelocity(e, v);
        e.velocityModified = true;
    }

    public static Vec3d getWorldVelocity(Entity e) {
        return GravityChangerAPI.getWorldVelocity(e);
    }
}
