package dev.chaossuper;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Effect particles. They're spawned on each client for what it sees, so their "velocity" arguments sometimes carry
 * other meanings (noted below).
 */
public final class ModParticles {
    private ModParticles() {}

    /** A speed streak, drawn stretched along its velocity. */
    public static final SimpleParticleType WIND = reg("wind");
    /** A water droplet thrown by speed. */
    public static final SimpleParticleType SPRAY = reg("spray");
    /** A soft white puff of water mist. */
    public static final SimpleParticleType MIST = reg("mist");
    /** A flat expanding ring. Velocity = its facing (normal), and its length = the final radius. */
    public static final SimpleParticleType SHOCKWAVE = reg("shockwave");

    private static SimpleParticleType reg(String name) {
        return Registry.register(Registries.PARTICLE_TYPE, ChaosSuper.id(name), FabricParticleTypes.simple(true));
    }

    public static void init() {
    }
}
