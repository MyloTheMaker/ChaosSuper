package dev.chaossuper.client;

import dev.chaossuper.space.GravityCore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Walking round Gravity Core planets: inside a field, your "down" is the field's pull. Your movement keys move you
 * along the ground you're standing on (whichever way up it is) and jump pushes you away from it.
 */
public final class GravityClient {
    private GravityClient() {}

    private static boolean jumpWas;
    /** The local player's current "down" (null outside a field), for the camera and poses. */
    public static Vec3d down;

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        down = null;
        if (p == null || mc.isPaused() || p.getAbilities().flying || p.isSpectator() || p.hasVehicle()) return;
        Vec3d center = p.getBoundingBox().getCenter();
        GravityCore.Field f = GravityCore.fieldAt(p.getWorld(), center);
        boolean jump = p.input.jumping, jumpPressed = jump && !jumpWas;
        jumpWas = jump;
        if (f == null) return;
        Vec3d acc = f.accel();
        Vec3d v = p.getVelocity().add(0, 0.08 * 0.98, 0); // undo this tick's vanilla gravity
        p.fallDistance = 0;
        if (acc.lengthSquared() < 1e-8) {
            // zero-G: drift, with gentle thrust from your keys
            Vec3d look = p.getRotationVec(1f);
            v = v.multiply(0.98).add(look.multiply(p.input.movementForward * 0.01));
            if (jump) v = v.add(0, 0.01, 0);
            if (p.input.sneaking) v = v.add(0, -0.01, 0);
            p.setVelocity(v);
            return;
        }
        Vec3d dn = acc.normalize(), up = dn.multiply(-1);
        down = dn;
        var hit = p.getWorld().raycast(new RaycastContext(center, center.add(dn.multiply(p.getHeight() * 0.5 + 0.25)),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        boolean grounded = hit.getType() == HitResult.Type.BLOCK;
        // your keys move you across the ground, whichever way up it is
        Vec3d look = p.getRotationVec(1f);
        Vec3d fwd = look.subtract(up.multiply(look.dotProduct(up)));
        if (fwd.lengthSquared() < 1e-4) fwd = new Vec3d(-Math.sin(Math.toRadians(p.getYaw())), 0, Math.cos(Math.toRadians(p.getYaw()))).subtract(up.multiply(0));
        fwd = fwd.normalize();
        Vec3d left = up.crossProduct(fwd).normalize();
        double sp = p.isSprinting() ? 0.32 : 0.22;
        Vec3d want = fwd.multiply(p.input.movementForward * sp).add(left.multiply(p.input.movementSideways * sp));
        Vec3d normalPart = up.multiply(v.dotProduct(up));
        Vec3d tangent = v.subtract(normalPart);
        if (grounded) {
            tangent = tangent.add(want.subtract(tangent).multiply(0.45));
            if (normalPart.dotProduct(up) < 0) normalPart = normalPart.multiply(0.2); // landed: stop sinking into it
            if (jumpPressed) normalPart = up.multiply(0.55);
        } else {
            tangent = tangent.add(want.subtract(tangent).multiply(0.04));
        }
        p.setVelocity(tangent.add(normalPart).add(acc));
    }
}
