package dev.chaossuper.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Hidden debug log for the camera/aim check in gravity fields (/chaosgravdebug toggles it). */
public final class GravityDebug {
    private GravityDebug() {}

    public static boolean on;
    private static int ticks;

    public static void tick(MinecraftClient mc) {
        if (!on || mc.player == null || ++ticks % 10 != 0) return;
        var p = mc.player;
        var cam = mc.gameRenderer.getCamera();
        var cf = cam.getHorizontalPlane();
        Vec3d camF = new Vec3d(cf.x(), cf.y(), cf.z());
        Vec3d look = p.getRotationVec(1f);
        Vec3d ours = dev.chaossuper.space.GravityLink.look(p, 1f);
        Vec3d ge = cc.sighs.gravityengine.client.GravityPresentationIntegration.viewVector(p, 1f);
        var g = cc.sighs.gravityengine.api.GravityEngineApi.entityGravity(p).orElse(null);
        String up = g == null ? "-" : g.referenceFrame().map(f -> String.format("(%.3f,%.3f,%.3f)", f.up().x(), f.up().y(), f.up().z())).orElse("none");
        dev.chaossuper.ChaosSuper.LOGGER.info(String.format(
            "GRAVDEBUG box=%s boxSize=(%.2f,%.2f,%.2f) boxVsPos=%.3f ground=%s vel=%s pos=(%.2f,%.2f,%.2f) yaw=%.1f pitch=%.1f camYaw=%.1f camPitch=%.1f camF=%s look=%s geView=%s up=%s camVsGe=%.1fdeg camVsLook=%.1fdeg camVsOurs=%.1fdeg",
            v(p.getBoundingBox().getCenter()), p.getBoundingBox().getLengthX(), p.getBoundingBox().getLengthY(), p.getBoundingBox().getLengthZ(),
            p.getBoundingBox().getCenter().distanceTo(p.getPos()), p.isOnGround(), v(p.getVelocity()),
            p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch(), cam.getYaw(), cam.getPitch(), v(camF), v(look), v(ge), up,
            ang(camF, ge), ang(camF, look), ang(camF, ours)));
    }

    private static String v(Vec3d a) {
        return String.format("(%.3f,%.3f,%.3f)", a.x, a.y, a.z);
    }

    private static double ang(Vec3d a, Vec3d b) {
        double d = a.normalize().dotProduct(b.normalize());
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, d))));
    }
}
