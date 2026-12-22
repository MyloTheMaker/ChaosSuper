package dev.chaossuper.space;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A player's body in a Gravity Core field: which way is their "up" (always one axis), and the box that goes with it.
 * The hitbox really turns: standing on a wall, you stick out of the wall 1.8 blocks, not 0.3, so you don't sink in.
 * Worked out once a tick per player ({@link #update}), the same way on the client and the server.
 */
public final class GravityBody {
    private GravityBody() {}

    private static final Vec3d UP = new Vec3d(0, 1, 0);

    private static final class State {
        Vec3d up = UP;            // current up (UP when normal)
        GravityCore.Field field;  // this tick's field
        int air;                  // ticks without ground under you
    }

    private static final Map<Entity, State> CLIENT = new WeakHashMap<>(), SERVER = new WeakHashMap<>();

    private static State state(Entity e) {
        return (e.getWorld().isClient ? CLIENT : SERVER).computeIfAbsent(e, k -> new State());
    }

    /** This tick's field for the entity (null outside one, or while flying, spectating or riding). */
    public static GravityCore.Field field(Entity e) {
        State s = (e.getWorld().isClient ? CLIENT : SERVER).get(e);
        return s == null ? null : s.field;
    }

    /** The entity's up when it isn't the world's up (a unit axis), else null. */
    public static Vec3d up(Entity e) {
        if (!(e instanceof PlayerEntity)) return null;
        State s = (e.getWorld().isClient ? CLIENT : SERVER).get(e);
        return s == null || s.up.y > 0.999 ? null : s.up;
    }

    /**
     * Recomputes the field and up. With {@code anchor}, a change of up keeps the middle of your body where it was
     * (so you swing round your middle onto the new surface instead of being shoved into it).
     */
    public static GravityCore.Field update(PlayerEntity p, boolean anchor) {
        State s = state(p);
        if (p.isSpectator() || p.hasVehicle() || p.getAbilities().flying) {
            s.field = null;
            setUp(p, s, UP, anchor);
            return null;
        }
        Vec3d down = s.up.multiply(-1);
        Vec3d center = p.getBoundingBox().getCenter();
        // over an edge with nothing under you for a moment: let go of the old down so the next face can take over
        var hit = p.getWorld().raycast(new RaycastContext(center, center.add(down.multiply(p.getHeight() * 0.5 + 0.4)),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        s.air = hit.getType() == HitResult.Type.BLOCK ? 0 : s.air + 1;
        GravityCore.Field f = GravityCore.fieldAt(p.getWorld(), center, s.air > 3 || s.up.y > 0.999 ? null : down);
        s.field = f;
        Vec3d up = f == null || f.accel().lengthSquared() < 1e-8 ? UP : f.accel().normalize().multiply(-1);
        setUp(p, s, up, anchor);
        return f;
    }

    private static void setUp(PlayerEntity p, State s, Vec3d up, boolean anchor) {
        if (up.squaredDistanceTo(s.up) < 1e-6) return;
        double h = p.getHeight() * 0.5;
        Vec3d mid = p.getPos().add(s.up.multiply(h));
        s.up = up;
        if (anchor) {
            Vec3d np = mid.subtract(up.multiply(h));
            p.setPosition(np.x, np.y, np.z);
        } else p.setPosition(p.getX(), p.getY(), p.getZ()); // refresh the box
    }

    /** The hitbox for a body standing with this up: its height runs along the up axis from the feet. */
    public static Box box(Entity e, Vec3d up) {
        double w = e.getWidth() * 0.5, h = e.getHeight();
        double x = e.getX(), y = e.getY(), z = e.getZ();
        return new Box(
            up.x > 0.5 ? x : up.x < -0.5 ? x - h : x - w,
            up.y > 0.5 ? y : up.y < -0.5 ? y - h : y - w,
            up.z > 0.5 ? z : up.z < -0.5 ? z - h : z - w,
            up.x > 0.5 ? x + h : up.x < -0.5 ? x : x + w,
            up.y > 0.5 ? y + h : up.y < -0.5 ? y : y + w,
            up.z > 0.5 ? z + h : up.z < -0.5 ? z : z + w);
    }
}
