package dev.chaossuper.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * A 3D-Sonic-style chase camera (toggle key, off by default): low behind you, swinging after your turns with a little
 * lag, pulling further back the faster you go and leaning toward where you're heading.
 */
public final class SonicCam {
    private SonicCam() {}

    private static float yaw = Float.NaN, dist = 4.5f, lift = 0f;
    private static long lastNanos;
    /** Velocity and camera offset, eased every frame (velocity only changes 20 times a second, which made the camera step). */
    private static Vec3d smoothVel = Vec3d.ZERO, smoothOff = null;

    public static void toggle() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientConfig.v.sonicCamera = !ClientConfig.v.sonicCamera;
        ClientConfig.save();
        mc.options.setPerspective(ClientConfig.v.sonicCamera ? Perspective.THIRD_PERSON_BACK : Perspective.FIRST_PERSON);
        yaw = Float.NaN;
        smoothOff = null;
        if (mc.player != null) mc.player.sendMessage(Text.literal(ClientConfig.v.sonicCamera ? "Sonic camera: ON" : "Sonic camera: OFF")
            .formatted(ClientConfig.v.sonicCamera ? Formatting.AQUA : Formatting.GRAY), true);
    }

    public static boolean active(Entity focused) {
        if (VivecraftClient.localVR()) return false; // never move a VR headset's camera
        MinecraftClient mc = MinecraftClient.getInstance();
        return ClientConfig.v.sonicCamera && focused != null && focused == mc.player && mc.options.getPerspective() == Perspective.THIRD_PERSON_BACK
            && !SwitchCam.active()
            && !GravityClient.inField; // in a gravity field GravityEngine owns the camera (it turns with you)
    }

    /** {yaw, pitch, x, y, z} for the camera this frame. */
    public static double[] place(Entity e, float tickDelta) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016f : MathHelper.clamp((now - lastNanos) / 1e9f, 0.001f, 0.1f);
        lastNanos = now;
        float targetYaw = e.getYaw(tickDelta);
        if (Float.isNaN(yaw)) yaw = targetYaw;
        // swing after the player's facing: fast enough to stay usable, slow enough to feel like a chase cam
        yaw += MathHelper.wrapDegrees(targetYaw - yaw) * (1 - (float) Math.exp(-dt * 9));
        Vec3d raw = e.getVelocity();
        smoothVel = smoothVel.add(raw.subtract(smoothVel).multiply(1 - Math.exp(-dt * 8)));
        Vec3d vel = smoothVel;
        double speed = Math.hypot(vel.x, vel.z);
        float wantDist = 4.2f + (float) Math.min(speed * 5.5, 5.5);
        dist += (wantDist - dist) * (1 - (float) Math.exp(-dt * 3));
        float wantLift = (float) MathHelper.clamp(-vel.y * 1.5, -1.0, 1.5); // drops behind you on jumps, rises on falls
        lift += (wantLift - lift) * (1 - (float) Math.exp(-dt * 4));
        float pitch = MathHelper.clamp(e.getPitch(tickDelta) * 0.55f + 14f, -30f, 70f);
        Vec3d pivot = e.getLerpedPos(tickDelta).add(0, e.getStandingEyeHeight() * 0.85 + 0.35 + lift * 0.3, 0)
            .add(new Vec3d(vel.x, 0, vel.z).multiply(2.0)); // look a little ahead of where you're running
        double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
        Vec3d back = new Vec3d(Math.sin(ry) * Math.cos(rp), Math.sin(rp), -Math.cos(ry) * Math.cos(rp));
        Vec3d want = pivot.add(back.multiply(dist));
        var hit = e.getWorld().raycast(new RaycastContext(pivot, want, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, e));
        // ease the camera's offset from you (not its position, so it never trails behind at speed)
        Vec3d off = want.subtract(pivot);
        smoothOff = smoothOff == null ? off : smoothOff.add(off.subtract(smoothOff).multiply(1 - Math.exp(-dt * 12)));
        want = pivot.add(smoothOff);
        hit = e.getWorld().raycast(new RaycastContext(pivot, want, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, e));
        Vec3d at = hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS ? want
            : pivot.add(hit.getPos().subtract(pivot).multiply(Math.max(0, (hit.getPos().distanceTo(pivot) - 0.3) / Math.max(0.01, hit.getPos().distanceTo(pivot)))));
        return new double[]{yaw, pitch, at.x, at.y, at.z};
    }
}
