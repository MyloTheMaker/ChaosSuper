package dev.chaossuper.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Method;

/**
 * Vivecraft (VR) support. Talks to Vivecraft's API by reflection, so ChaosSuper runs the same with or without it.
 * With Vivecraft, a VR player's abilities aim where their main hand points (not just where their head looks),
 * and camera tricks that would fight a headset (chase camera, roll, shake) are switched off.
 */
public final class Vivecraft {
    private Vivecraft() {}

    public static final boolean LOADED = FabricLoader.getInstance().isModLoaded("vivecraft");
    private static Object api;
    private static Method isVR, getPose, mainHand, offHand, dir, pos, clientActive;
    private static boolean tried;

    private static void setup() {
        if (tried) return;
        tried = true;
        if (!LOADED) return;
        try {
            Class<?> c = Class.forName("org.vivecraft.api.VRAPI");
            api = c.getMethod("instance").invoke(null);
            isVR = c.getMethod("isVRPlayer", PlayerEntity.class);
            getPose = c.getMethod("getVRPose", PlayerEntity.class);
            Class<?> pose = getPose.getReturnType();
            mainHand = pose.getMethod("getMainHand");
            try { offHand = pose.getMethod("getOffHand"); } catch (Throwable ignored) {}
            Class<?> part = mainHand.getReturnType();
            dir = part.getMethod("getDir");
            pos = part.getMethod("getPos");
        } catch (Throwable t) {
            api = null;
            dev.chaossuper.ChaosSuper.LOGGER.info("Vivecraft is installed but its API wasn't found; VR aiming is off ({})", t.toString());
        }
        try {
            Class<?> cc = Class.forName("org.vivecraft.client.api_impl.ClientAPIImpl");
            clientActive = cc.getMethod("isVrActive");
        } catch (Throwable ignored) {
        }
    }

    /** Whether this player is playing in VR. */
    public static boolean isVR(PlayerEntity p) {
        setup();
        if (api == null || p == null) return false;
        try {
            return (boolean) isVR.invoke(api, p);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Where a VR player's main hand points (null if not in VR or unknown). */
    public static Vec3d handDir(PlayerEntity p) {
        if (!isVR(p)) return null;
        try {
            Object pose = getPose.invoke(api, p);
            if (pose == null) return null;
            Object hand = mainHand.invoke(pose);
            return hand == null ? null : ((Vec3d) dir.invoke(hand)).normalize();
        } catch (Throwable t) {
            return null;
        }
    }

    /** Where a VR player's main hand is (null if not in VR or unknown). */
    public static Vec3d handPos(PlayerEntity p) {
        if (!isVR(p)) return null;
        try {
            Object pose = getPose.invoke(api, p);
            Object hand = pose == null ? null : mainHand.invoke(pose);
            return hand == null ? null : (Vec3d) pos.invoke(hand);
        } catch (Throwable t) {
            return null;
        }
    }

    /** A VR player's hand (off = the off hand): {position, direction}, or null if not in VR or unknown. */
    public static Vec3d[] hand(PlayerEntity p, boolean off) {
        if (!isVR(p)) return null;
        try {
            Object pose = getPose.invoke(api, p);
            Method m = off ? offHand : mainHand;
            Object hand = pose == null || m == null ? null : m.invoke(pose);
            return hand == null ? null : new Vec3d[]{(Vec3d) pos.invoke(hand), ((Vec3d) dir.invoke(hand)).normalize()};
        } catch (Throwable t) {
            return null;
        }
    }

    /** Aim for abilities: the main hand in VR, otherwise where they look. */
    public static Vec3d aim(PlayerEntity p) {
        Vec3d h = handDir(p);
        return h != null ? h : dev.chaossuper.space.GravityLink.look(p, 1f);
    }

    /** Vivecraft's client "is VR active" method, for the client-only check in VivecraftClient (null if missing). */
    public static Method clientActive() {
        setup();
        return clientActive;
    }
}
