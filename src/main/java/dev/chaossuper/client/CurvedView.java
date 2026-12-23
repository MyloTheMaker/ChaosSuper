package dev.chaossuper.client;

import dev.chaossuper.space.GravityCore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Curved gravity for the eyes. Gravity Changer can only pull along one of six axes, so on a round planet your body
 * turns 90 degrees at a time. The view instead follows the planet's real "up", eased so it glides: the axis turns
 * happen underneath and you just see yourself walking round a curve.
 */
public final class CurvedView {
    private CurvedView() {}

    private static Vector3f smooth;
    private static long last;

    /** The extra rotation to put on the camera this frame, or null for none. */
    public static Quaternionf tilt(Entity focused, Quaternionf camRot, float pitchDeg, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!ClientConfig.v.curvedView || focused == null || focused != mc.player || mc.world == null
            || dev.chaossuper.client.VivecraftClient.localVR()) { smooth = null; return null; }
        // the body's own up (what Gravity Changer is showing), from the camera rotation minus the look pitch
        double p = Math.toRadians(pitchDeg);
        Vector3f body = new Vector3f(0, (float) Math.cos(p), (float) Math.sin(p)).rotate(camRot).normalize();
        Vec3d eye = focused.getCameraPosVec(tickDelta);
        Vec3d real = GravityCore.curvedUpAt(mc.world, eye);
        Vector3f target = real == null ? new Vector3f(body) : new Vector3f((float) real.x, (float) real.y, (float) real.z);
        // never tilt further than 70 degrees from the body (it would mean the field and gravity disagree)
        if (target.dot(body) < 0.34f) target.set(body);
        long now = System.nanoTime();
        float dt = last == 0 ? 0.05f : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        if (smooth == null) smooth = new Vector3f(body);
        // ease toward the target (about a quarter of a second)
        smooth.lerp(target, 1f - (float) Math.exp(-dt * 9f)).normalize();
        if (real == null && smooth.dot(body) > 0.99995f) { smooth = null; return null; }
        if (smooth.dot(body) > 0.99999f) return null;
        return new Quaternionf().rotationTo(body, smooth);
    }
}
