package cc.sighs.gravityengine.gravity.integration.compat.sable;

import cc.sighs.gravityengine.gravity.runtime.ExternalSubLevelMoveEvidence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Fabric port: Sable (NeoForge-only) is never present, so every hook takes its "not installed" path. */
public final class SableMovementCompatibility {
    private SableMovementCompatibility() {}

    public static boolean available() { return false; }
    public static Vec3 projectOut(Entity actor, Vec3 position) { return position; }
    public static void captureEnvironment(cc.sighs.gravityengine.gravity.integration.MovementEnvironmentCapture.Builder result) {}
    public static java.util.List<cc.sighs.gravityengine.gravity.kinematic.geometry.OrientedBox> fluidOcclusion(
            cc.sighs.gravityengine.gravity.integration.MovementEnvironmentCapture.Builder result) { return java.util.List.of(); }
    public record ParentMotion(cc.sighs.gravityengine.gravity.collision.RigidTrajectory trajectory,
                               cc.sighs.gravityengine.api.math.Vec3d plotOrigin, java.util.UUID identity) {}
    public static java.util.Optional<ParentMotion> parentMotion(Entity entity, cc.sighs.gravityengine.gravity.kinematic.KinematicStepContext time) {
        return java.util.Optional.empty();
    }
    public static boolean isPlotPosition(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) { return false; }
    public static void unload(net.minecraft.world.level.Level level) {}
    public static java.util.Optional<cc.sighs.gravityengine.gravity.integration.BlockContactResolver.Resolved>
    resolveBlockContact(Entity entity, cc.sighs.gravityengine.gravity.collision.GravitySupportContact contact) { return java.util.Optional.empty(); }
    public static ExternalSubLevelMoveEvidence capture(Entity entity, Vec3 parentSolverMovement) { return null; }
    public static void restoreTrackingAfterParentWorldWorldYChange(Entity entity) {}
    public static boolean isInheritedSupportTransport(Entity entity, Vec3 movement) { return false; }
    public static boolean finalizedMinorHorizontalCollision(Entity entity, boolean base) { return base; }
}
