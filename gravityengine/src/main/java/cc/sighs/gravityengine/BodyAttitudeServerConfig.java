package cc.sighs.gravityengine;

import cc.sighs.gravityengine.attitude.BodyAttitudeConfigSnapshot;
import cc.sighs.gravityengine.network.BodyAttitudeReplicationService;
import net.minecraft.server.MinecraftServer;
import cc.sighs.gravityengine.platform.neo.SubscribeEvent;

/** Server-published control law for owning-client body-attitude production (Fabric port: the original defaults). */
public final class BodyAttitudeServerConfig {
    private BodyAttitudeServerConfig() {}

    /** Installs the defaults (called once at start-up). */
    public static void load() {
        cc.sighs.gravityengine.attitude.runtime.BodyAttitudeRuntime.Config.reloadServer(snapshot());
    }

    static BodyAttitudeConfigSnapshot snapshot() {
        return new BodyAttitudeConfigSnapshot(
                .35,                 // lowGravitySwimThresholdRatio
                180,                 // controllerRollRateDegPerSec
                1.0,                 // elytraEffectiveAngularInertia
                6.283185307179586,   // elytraRollTorque
                6.0,                 // elytraHeadingTorqueGain
                0.0,                 // elytraHeadingDamping
                2.0,                 // elytraAngularDamping
                .35,                 // elytraVelocityAlignment
                .1,                  // elytraVelocityAlignStartSpeed
                1,                   // elytraVelocityAlignFullSpeed
                1e-8,                // quaternionEpsilon
                1e-10,               // vectorEpsilon
                .05,                 // maxSubstepSeconds
                8);                  // maxSubsteps
    }
}
