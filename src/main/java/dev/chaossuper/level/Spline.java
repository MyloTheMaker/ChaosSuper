package dev.chaossuper.level;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Map;

/**
 * Spline rails: Rail Posts linked to each other make a network; each link is a Hermite curve whose end tangents come
 * from the neighbouring links (Catmull-Rom), so chains of posts bend smoothly through turns and slopes. Each post adds
 * a manual tilt, and curves also bank into their turns automatically.
 */
public final class Spline {
    private Spline() {}

    public record Node(BlockPos pos, List<BlockPos> links, int tilt) {}

    public static Vec3d at(BlockPos p) {
        return new Vec3d(p.getX() + 0.5, p.getY() + 0.95, p.getZ() + 0.5);
    }

    public static long key(BlockPos a, BlockPos b) {
        return a.asLong() * 31 + b.asLong();
    }

    public static final class Segment {
        public final BlockPos a, b;
        public final Vec3d p0, p1, t0, t1;
        public final float tiltA, tiltB;
        public final double length;
        public final Vec3d[] samples = new Vec3d[17];
        public final Vec3d min, max;

        public Segment(BlockPos a, BlockPos b, Map<BlockPos, Node> nodes) {
            this.a = a;
            this.b = b;
            p0 = at(a);
            p1 = at(b);
            Node na = nodes.get(a), nb = nodes.get(b);
            Vec3d d = p1.subtract(p0);
            // tangent at A: from the link most "behind" A (as seen going to B) through to B
            BlockPos ca = behind(na, b, p0, d.multiply(-1));
            t0 = ca == null ? d : p1.subtract(at(ca)).multiply(0.5);
            BlockPos cb = behind(nb, a, p1, d);
            t1 = cb == null ? d : at(cb).subtract(p0).multiply(0.5);
            tiltA = na == null ? 0 : na.tilt();
            tiltB = nb == null ? 0 : nb.tilt();
            double len = 0;
            double x0 = 1e9, y0 = 1e9, z0 = 1e9, x1 = -1e9, y1 = -1e9, z1 = -1e9;
            for (int i = 0; i <= 16; i++) {
                samples[i] = point(i / 16.0);
                if (i > 0) len += samples[i].distanceTo(samples[i - 1]);
                x0 = Math.min(x0, samples[i].x); y0 = Math.min(y0, samples[i].y); z0 = Math.min(z0, samples[i].z);
                x1 = Math.max(x1, samples[i].x); y1 = Math.max(y1, samples[i].y); z1 = Math.max(z1, samples[i].z);
            }
            length = Math.max(0.1, len);
            min = new Vec3d(x0, y0, z0);
            max = new Vec3d(x1, y1, z1);
        }

        /** The other link of node n that continues straight on from the direction `away` (or null). */
        private static BlockPos behind(Node n, BlockPos not, Vec3d from, Vec3d away) {
            if (n == null) return null;
            BlockPos best = null;
            double bd = 0.2;
            Vec3d aw = away.normalize();
            for (BlockPos l : n.links()) {
                if (l.equals(not)) continue;
                double dot = at(l).subtract(from).normalize().dotProduct(aw);
                if (dot > bd) { bd = dot; best = l; }
            }
            return best;
        }

        public Vec3d point(double t) {
            double t2 = t * t, t3 = t2 * t;
            return p0.multiply(2 * t3 - 3 * t2 + 1).add(t0.multiply(t3 - 2 * t2 + t)).add(p1.multiply(-2 * t3 + 3 * t2)).add(t1.multiply(t3 - t2));
        }

        public Vec3d deriv(double t) {
            double t2 = t * t;
            Vec3d v = p0.multiply(6 * t2 - 6 * t).add(t0.multiply(3 * t2 - 4 * t + 1)).add(p1.multiply(-6 * t2 + 6 * t)).add(t1.multiply(3 * t2 - 2 * t));
            return v.lengthSquared() < 1e-8 ? p1.subtract(p0) : v;
        }

        public Vec3d tangent(double t) {
            return deriv(MathHelper.clamp(t, 0, 1)).normalize();
        }

        /** Bank angle in degrees (positive leans left, going from a to b): manual tilt plus leaning into turns. */
        public double bank(double t) {
            t = MathHelper.clamp(t, 0, 1);
            double s = t * t * (3 - 2 * t);
            double manual = tiltA + (tiltB - tiltA) * s;
            double h = 0.02;
            Vec3d u = deriv(Math.max(0, t - h)), v = deriv(Math.min(1, t + h));
            double da = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(v.x, v.z) - Math.atan2(u.x, u.z)));
            double flat = Math.max(0.05, Math.hypot(u.x, u.z) / (Math.hypot(u.x, u.z) + Math.abs(u.y) + 1e-6));
            double perBlock = Math.toRadians(da) / (length * 2 * h) * flat;
            return manual + MathHelper.clamp(perBlock * 125, -40, 40);
        }

        /** The rail's "up" at t, banked. */
        public Vec3d up(double t) {
            Vec3d tan = tangent(t);
            Vec3d up = new Vec3d(0, 1, 0);
            up = up.subtract(tan.multiply(tan.dotProduct(up)));
            if (up.lengthSquared() < 1e-4) up = new Vec3d(1, 0, 0);
            up = up.normalize();
            Vec3d left = up.crossProduct(tan);
            double r = Math.toRadians(bank(t));
            return up.multiply(Math.cos(r)).add(left.multiply(Math.sin(r))).normalize();
        }

        /** Closest t on this curve to a point. */
        public double nearest(Vec3d p) {
            int bi = 0;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i <= 16; i++) {
                double d = samples[i].squaredDistanceTo(p);
                if (d < bd) { bd = d; bi = i; }
            }
            double lo = Math.max(0, (bi - 1) / 16.0), hi = Math.min(1, (bi + 1) / 16.0);
            for (int k = 0; k < 20; k++) {
                double m1 = lo + (hi - lo) / 3, m2 = hi - (hi - lo) / 3;
                if (point(m1).squaredDistanceTo(p) < point(m2).squaredDistanceTo(p)) hi = m2; else lo = m1;
            }
            return (lo + hi) / 2;
        }

        public boolean near(Vec3d p, double r) {
            return p.x > min.x - r && p.x < max.x + r && p.y > min.y - r && p.y < max.y + r && p.z > min.z - r && p.z < max.z + r;
        }
    }
}
