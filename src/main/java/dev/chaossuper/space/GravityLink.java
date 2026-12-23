package dev.chaossuper.space;

import cc.sighs.gravityengine.api.GravityEngineApi;
import cc.sighs.gravityengine.api.GravityFieldProvider;
import cc.sighs.gravityengine.api.field.FieldCoverage;
import cc.sighs.gravityengine.api.field.GravityContribution;
import cc.sighs.gravityengine.api.field.GravityFieldCompositionMode;
import cc.sighs.gravityengine.api.field.GravityFieldProviderResult;
import dev.chaossuper.ChaosSuper;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Hooks Gravity Cores into the bundled GravityEngine (a Fabric port of GravityEngine, GPL-3.0). Gravity can point
 * any way, Mario Galaxy style: round planets, cylinders, rings and auto-shaped cores pull straight toward their
 * centre (or axis) from every side, so you walk all the way round them; cube and flat cores pull straight along
 * one face. Between the planets in space there's a gentle, floaty pull. GravityEngine does the rest: movement,
 * collision, turning your body and view, and syncing.
 */
public final class GravityLink {
    private GravityLink() {}

    /** The floaty drift between planets in space (a third of normal gravity). */
    private static final double SPACE_DRIFT = 0.08 * 0.35;

    public static void init() {
        GravityEngineApi.registerFieldProvider(ChaosSuper.id("gravity_cores"), level -> new GravityFieldProvider() {
            @Override
            public GravityFieldProviderResult evaluate(cc.sighs.gravityengine.api.field.GravityFieldQuery query) {
                var q = query.position();
                Vec3d at = new Vec3d(q.x(), q.y(), q.z());
                GravityCore.Placed f = GravityCore.fieldFor(level, at);
                if (f != null) {
                    Vec3d a = f.accel();
                    return new GravityFieldProviderResult(FieldCoverage.COMPLETE, List.of(contribution("chaossuper:gravity_core", f.pos(),
                        a, GravityFieldCompositionMode.OVERRIDE)));
                }
                if (level.getRegistryKey() == Space.SPACE)
                    return new GravityFieldProviderResult(FieldCoverage.COMPLETE, List.of(contribution("chaossuper:space_drift",
                        BlockPos.ofFloored(at), new Vec3d(0, -SPACE_DRIFT, 0), GravityFieldCompositionMode.OVERRIDE)));
                return new GravityFieldProviderResult(FieldCoverage.COMPLETE, List.of());
            }
        });
    }

    private static GravityContribution contribution(String id, BlockPos pos, Vec3d a, GravityFieldCompositionMode mode) {
        return new GravityContribution(id, "chaossuper:gravity_core", pos.getX(), pos.getY(), pos.getZ(),
            new cc.sighs.gravityengine.api.math.Vec3d(a.x, a.y, a.z), mode, 0);
    }

    /** Sets an entity's velocity in world directions. */
    public static void setWorldVelocity(Entity e, Vec3d v) {
        e.setVelocity(v);
        e.velocityModified = true;
    }

    public static Vec3d getWorldVelocity(Entity e) {
        return e.getVelocity();
    }
}
