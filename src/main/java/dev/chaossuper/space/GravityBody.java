package dev.chaossuper.space;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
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
        BlockPos ground;          // the block you last stood on
        boolean grounded;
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
        var hit = p.getWorld().raycast(new RaycastContext(center, center.add(down.multiply(p.getHeight() * 0.5 + 0.4)),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        boolean grounded = hit.getType() == HitResult.Type.BLOCK;
        if (grounded) s.ground = ((net.minecraft.util.hit.BlockHitResult) hit).getBlockPos();
        // walked off an edge: swing round it onto the next face, the way you were going (Mario Galaxy style)
        if (!grounded && s.grounded && s.ground != null && wrap(p, s, anchor)) {
            grounded = true;
            down = s.up.multiply(-1);
            center = p.getBoundingBox().getCenter();
        }
        s.grounded = grounded;
        GravityCore.Field f = GravityCore.fieldAt(p.getWorld(), center, s.up.y > 0.999 && !grounded ? null : down);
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

    /** Turns you 90 degrees round the edge of the block you just walked off, if the field there agrees. */
    private static boolean wrap(PlayerEntity p, State s, boolean anchor) {
        Box b = new Box(s.ground);
        Vec3d u = s.up, feet = p.getPos();
        Vec3d n = null;
        double over = 0.05;
        for (Vec3d a : new Vec3d[]{new Vec3d(1, 0, 0), new Vec3d(-1, 0, 0), new Vec3d(0, 1, 0), new Vec3d(0, -1, 0), new Vec3d(0, 0, 1), new Vec3d(0, 0, -1)}) {
            if (Math.abs(a.dotProduct(u)) > 0.5) continue;
            double face = a.x + a.y + a.z > 0 ? max(b, a) : -min(b, a);
            double o = feet.dotProduct(a) - face;
            if (o > over) { over = o; n = a; }
        }
        if (n == null) return false;
        // only if the field would keep you on that face
        Vec3d newDown = n.multiply(-1);
        GravityCore.Field f = GravityCore.fieldAt(p.getWorld(), feet.add(n.multiply(0.3)), newDown);
        if (f == null || f.accel().lengthSquared() < 1e-8 || f.accel().normalize().dotProduct(newDown) < 0.99) return false;
        if (anchor) {
            // the edge line: the block's face along n, and its face along your old up
            double pn = n.x + n.y + n.z > 0 ? max(b, n) : min(b, n);
            double pu = u.x + u.y + u.z > 0 ? max(b, u) : min(b, u);
            double a = feet.dotProduct(n) - pn * (n.x + n.y + n.z), bb = feet.dotProduct(u) - pu * (u.x + u.y + u.z);
            Vec3d nf = feet.add(n.multiply(bb - a + 0.02)).add(u.multiply(-a - bb));
            Vec3d v = p.getVelocity();
            double vn = v.dotProduct(n), vu = v.dotProduct(u);
            p.setVelocity(v.add(n.multiply(vu - vn)).add(u.multiply(-vn - vu)));
            s.up = n;
            p.setPosition(nf.x, nf.y, nf.z);
        } else {
            s.up = n;
            p.setPosition(p.getX(), p.getY(), p.getZ());
        }
        return true;
    }

    private static double max(Box b, Vec3d a) { return Math.abs(a.x) > 0.5 ? b.maxX : Math.abs(a.y) > 0.5 ? b.maxY : b.maxZ; }
    private static double min(Box b, Vec3d a) { return Math.abs(a.x) > 0.5 ? b.minX : Math.abs(a.y) > 0.5 ? b.minY : b.minZ; }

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
