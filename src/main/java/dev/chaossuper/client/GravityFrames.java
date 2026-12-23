package dev.chaossuper.client;

import cc.sighs.gravityengine.api.GravityEngineApi;
import cc.sighs.gravityengine.api.GravityFrameView;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * GravityEngine keeps velocity in world directions, but ChaosSuper's movement (boosts, momentum, jumps, wall runs)
 * was written with "up" = +Y. Running that movement inside the player's own gravity frame makes it work on walls,
 * ceilings and round planets: velocity goes into the frame before, and back out after. In normal gravity the
 * frame is the world, so nothing changes.
 */
public final class GravityFrames {
    private GravityFrames() {}

    /** The entity's gravity frame, or null when it's just ordinary downward gravity. */
    public static GravityFrameView frame(Entity e) {
        if (e == null) return null;
        var g = GravityEngineApi.entityGravity(e);
        if (g.isEmpty()) return null;
        var f = g.get().referenceFrame().orElse(null);
        if (f == null || f.up().y() > 0.99999) return null;
        return f;
    }

    public static Vec3d toLocal(GravityFrameView f, Vec3d w) {
        var l = f.left(); var u = f.up(); var fw = f.forward();
        return new Vec3d(w.x * l.x() + w.y * l.y() + w.z * l.z(), w.x * u.x() + w.y * u.y() + w.z * u.z(),
            w.x * fw.x() + w.y * fw.y() + w.z * fw.z());
    }

    public static Vec3d toWorld(GravityFrameView f, Vec3d v) {
        var l = f.left(); var u = f.up(); var fw = f.forward();
        return new Vec3d(l.x() * v.x + u.x() * v.y + fw.x() * v.z, l.y() * v.x + u.y() * v.y + fw.y() * v.z,
            l.z() * v.x + u.z() * v.y + fw.z() * v.z);
    }

    /** Wraps a client tick so the local player's movement code works in their gravity frame. */
    public static Consumer<MinecraftClient> local(Consumer<MinecraftClient> body) {
        return mc -> {
            var p = mc.player;
            GravityFrameView f = frame(p);
            if (f == null) { body.accept(mc); return; }
            p.setVelocity(toLocal(f, p.getVelocity()));
            try {
                body.accept(mc);
            } finally {
                p.setVelocity(toWorld(f, p.getVelocity()));
            }
        };
    }
}
