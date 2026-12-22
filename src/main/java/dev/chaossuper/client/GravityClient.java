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
        inField = p != null && !mc.isPaused() && gravity_changer.api.GravityChangerAPI.getGravityDirection(p) != Direction.DOWN;
    }
}
