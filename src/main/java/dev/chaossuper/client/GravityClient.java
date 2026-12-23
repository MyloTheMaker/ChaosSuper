package dev.chaossuper.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Direction;

/**
 * Gravity Core fields on the client. The turning itself (view, controls, hitbox, bodies) is done by the bundled
 * Gravity Changer; this just tells ChaosSuper's own flat-world moves (wall runs, loops, drop dash) to step aside
 * while your gravity isn't straight down.
 */
public final class GravityClient {
    private GravityClient() {}

    public static boolean inField;

    public static void tick(MinecraftClient mc) {
        var p = mc.player;
        inField = p != null && !mc.isPaused() && cc.sighs.gravityengine.api.GravityEngineApi.entityGravity(p)
            .map(g -> g.appliedDirection().y() > -0.999 || Math.abs(g.appliedStrength() - 0.08) > 0.005).orElse(false);
    }
}
