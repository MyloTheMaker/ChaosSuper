package cc.sighs.gravityengine.gravity.integration.compat.create;

import cc.sighs.gravityengine.gravity.collision.GravitySupportContact;
import cc.sighs.gravityengine.gravity.integration.BlockContactResolver;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import java.util.Optional;

/** Fabric port: Create contraption support is not ported; every hook takes its "not installed" path. */
public final class CreateCompatibility {
    private CreateCompatibility() {}
    public static void captureEnvironment(cc.sighs.gravityengine.gravity.integration.MovementEnvironmentCapture.Builder result) {}
    public static void joined(Entity entity) {}
    public static void left(Entity entity) {}
    public static void unload(Level level) {}
    public static void invalidateBounds(Level level) {}
    public static boolean publishes(Object contraption) { return false; }
    public static Optional<BlockContactResolver.Resolved> resolve(Entity actor, GravitySupportContact contact) { return Optional.empty(); }
}
