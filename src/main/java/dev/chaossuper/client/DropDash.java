package dev.chaossuper.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** Drop Dash: jump, then press and hold jump again in the air; land still holding it and you rocket off along the ground. */
public final class DropDash {
    private DropDash() {}

    private static boolean armed, wasDown, wasGround;
    private static int charge;

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        boolean down = p.input.jumping, ground = p.isOnGround();
        if (!ClientConfig.v.dropDash || p.getAbilities().flying || p.isTouchingWater() || p.hasVehicle()
            || GravityClient.inField || GrindClient.grinding() || SuperMovement.locked()) {
            armed = false; charge = 0; wasDown = down; wasGround = ground;
            return;
        }
        if (!ground) {
            if (!down) armed = true;          // let go of the first jump...
            if (armed && down) {              // ...then hold it again to rev
                charge++;
                if (charge == 8) p.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 0.8f, 1.8f);
                if (charge >= 8 && charge % 2 == 0)
                    mc.world.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.5, p.getZ(), 0, 0, 0);
            } else charge = 0;
        } else if (!wasGround) {
            if (charge >= 8 && down) {
                float yaw = (float) Math.toRadians(p.getYaw());
                Vec3d dir = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
                var form = ClientState.form(p.getId());
                double sp = form != null && form.active() ? 1.6 : 1.05;
                Vec3d v = p.getVelocity();
                double keep = Math.max(0, v.x * dir.x + v.z * dir.z);
                p.setVelocity(dir.multiply(Math.max(sp, keep + 0.4)).add(0, 0.05, 0));
                p.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7f, 1.4f);
                for (int i = 0; i < 10; i++)
                    mc.world.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), -dir.x * 0.2, 0.05, -dir.z * 0.2);
            }
            armed = false;
            charge = 0;
        }
        wasDown = down;
        wasGround = ground;
    }
}
