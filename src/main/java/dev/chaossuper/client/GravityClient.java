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
    /** The local player's current "down" (null outside a field). */
    public static Vec3d down;
    /** Whether we're inside a field right now (Sonic movement hands over to this). */
    public static boolean inField;
    /**
     * Your frame: the rotation from the world's up to yours. It turns a little each tick toward the field's up
     * (carried along, never snapping), so walking round a planet the view rolls smoothly with you.
     */
    private static final org.joml.Quaternionf FRAME = new org.joml.Quaternionf(), PREV = new org.joml.Quaternionf();

    public static boolean viewActive() {
        return FRAME.w < 0.99999f || PREV.w < 0.99999f;
    }

    /** The frame for this render frame (between last tick and this one). */
    public static org.joml.Quaternionf frame(float delta) {
        return new org.joml.Quaternionf(PREV).slerp(FRAME, delta);
    }

    /** A direction in your own frame, turned into the world's. */
    public static Vec3d toWorld(Vec3d local) {
        org.joml.Vector3f v = FRAME.transform(new org.joml.Vector3f((float) local.x, (float) local.y, (float) local.z));
        return new Vec3d(v.x, v.y, v.z);
    }

    /**
     * Turns the frame toward the exact rotation for this "up" (worked out fresh each time, so nothing builds up),
     * and snaps onto it once close: leaving a field always puts the view and controls back exactly to normal.
     */
    private static void turnFrame(Vec3d targetUp) {
        PREV.set(FRAME);
        org.joml.Quaternionf target = new org.joml.Quaternionf();
        if (targetUp.y < 0.999) {
            org.joml.Vector3f want = new org.joml.Vector3f((float) targetUp.x, (float) targetUp.y, (float) targetUp.z).normalize();
            if (want.y < -0.999f) target.rotationX((float) Math.PI); // straight down: a clean half turn
            else target.rotationTo(new org.joml.Vector3f(0, 1, 0), want);
        }
        if (Math.abs(FRAME.dot(target)) > 0.99995f) { FRAME.set(target); return; }
        if (FRAME.dot(target) < 0) target.mul(-1);
        FRAME.slerp(target, 0.25f).normalize();
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        down = null;
        inField = false;
        if (p == null) { FRAME.identity(); PREV.identity(); return; }
        if (mc.isPaused()) return;
        Vec3d center = p.getBoundingBox().getCenter();
        GravityCore.Field f = dev.chaossuper.space.GravityBody.update(p, true); // also turns your hitbox
        center = p.getBoundingBox().getCenter();
        // everyone else's body turns too (their positions come from the server)
        for (var o : mc.world.getPlayers()) if (o != p) dev.chaossuper.space.GravityBody.update(o, false);
        Vec3d acc = f == null ? null : f.accel();
        // the view follows your "up" (back to normal once you leave the field)
        turnFrame(acc != null && acc.lengthSquared() > 1e-8 ? acc.normalize().multiply(-1) : new Vec3d(0, 1, 0));
        boolean jump = p.input.jumping, jumpPressed = jump && !jumpWas;
        jumpWas = jump;
        if (f == null || p.getAbilities().flying) { charge = 0; return; }
        if (GrindClient.grinding() || SuperMovement.locked()) { inField = true; return; } // rails and homing attacks steer themselves
        inField = true;
        Vec3d v = p.getVelocity().add(0, 0.08 * 0.98, 0); // undo this tick's vanilla gravity
        p.fallDistance = 0;
        Vec3d look = toWorld(lookLocal(p));
        if (acc.lengthSquared() < 1e-8) {
            // zero-G: drift, with gentle thrust from your keys
            v = v.multiply(0.98).add(look.multiply(p.input.movementForward * 0.012));
            if (jump) v = v.add(toWorld(new Vec3d(0, 0.012, 0)));
            if (p.input.sneaking) v = v.add(toWorld(new Vec3d(0, -0.012, 0)));
            p.setVelocity(v);
            return;
        }
        Vec3d dn = acc.normalize(), up = dn.multiply(-1);
        down = dn;
        var hit = p.getWorld().raycast(new RaycastContext(center, center.add(dn.multiply(p.getHeight() * 0.5 + 0.3)),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        boolean grounded = hit.getType() == HitResult.Type.BLOCK;
        // your keys move you across the ground, whichever way up it is, the way your view faces
        Vec3d fwd = look.subtract(up.multiply(look.dotProduct(up)));
        if (fwd.lengthSquared() < 1e-4) fwd = toWorld(new Vec3d(0, 0, 1)).subtract(up.multiply(toWorld(new Vec3d(0, 0, 1)).dotProduct(up)));
        fwd = fwd.normalize();
        Vec3d left = up.crossProduct(fwd).normalize();
        // Sonic speed works here too: Super forms and the speedy run much faster, and boosting goes faster still
        var form = ClientState.form(p.getId());
        boolean superForm = form != null && form.active();
        // vanilla cancels sprinting on walls (it thinks you're bumping into them), so sprint is read from the key here
        boolean sprint = (p.isSprinting() || mc.options.sprintKey.isPressed()) && p.input.movementForward > 0 && !p.isSneaking()
            && (p.getHungerManager().getFoodLevel() > 6 || p.getAbilities().allowFlying);
        if (sprint && !p.isSprinting()) p.setSprinting(true);
        double sp = (sprint ? 0.34 : 0.22) * (superForm ? 1.6 + Math.min(1.5, form.power() * 0.15) : 1.0)
            * (ClientState.chosenPersonality == dev.chaossuper.personality.Personality.SPEEDY ? 1.2 : 1.0);
        Vec3d want = fwd.multiply(p.input.movementForward * sp).add(left.multiply(p.input.movementSideways * sp));
        Vec3d normalPart = up.multiply(v.dotProduct(up));
        Vec3d tangent = v.subtract(normalPart);
        boolean input = p.input.movementForward != 0 || p.input.movementSideways != 0;
        if (grounded) {
            // spin dash: crouch to rev, let go to blast off along the ground
            if (p.input.sneaking) { charge = Math.min(40, charge + 1); want = Vec3d.ZERO; }
            else if (charge > 0) { tangent = fwd.multiply(0.9 + charge * 0.04 * (superForm ? 1.5 : 1)); charge = -12; }
            if (charge < 0) charge++;
            // momentum only for real boosts (dash panel, spring, spin dash); normal walking grips the ground
            if (tangent.length() > sp * 1.7 && charge <= 0) tangent = tangent.multiply(input ? 0.96 : 0.85).add(want.multiply(0.04));
            else tangent = tangent.add(want.subtract(tangent).multiply(input ? 0.5 : 0.7));
            if (!input && tangent.lengthSquared() < 0.002) tangent = Vec3d.ZERO;
            if (normalPart.dotProduct(up) < 0) normalPart = normalPart.multiply(0.2); // landed: stop sinking into it
            if (jumpPressed) normalPart = up.multiply(superForm ? 0.8 : 0.55);
        } else {
            tangent = tangent.add(want.subtract(tangent).multiply(superForm ? 0.1 : 0.04));
        }
        p.setVelocity(tangent.add(normalPart).add(acc));
    }

    /** Your look direction in your own frame (from your yaw and pitch). */
    private static int charge;

    public static Vec3d lookLocal(ClientPlayerEntity p) {
        float yaw = (float) Math.toRadians(p.getYaw()), pitch = (float) Math.toRadians(p.getPitch());
        return new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }
}
