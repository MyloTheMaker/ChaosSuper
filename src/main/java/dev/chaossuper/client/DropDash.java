package dev.chaossuper.client;

import dev.chaossuper.sonic.Shields;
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

    private static int peel;

    /** Super Peel Out: stand still, look up and hold sprint to rev your legs into a blur; let go to tear off. */
    private static void peelOut(MinecraftClient mc, ClientPlayerEntity p) {
        boolean rev = ClientConfig.v.peelOutDash && p.isOnGround() && p.getPitch() < -45 && mc.options.sprintKey.isPressed()
            && p.input.movementForward == 0 && p.input.movementSideways == 0 && !p.getAbilities().flying && !GravityClient.inField;
        if (rev) {
            peel = Math.min(30, peel + 1);
            p.setVelocity(0, p.getVelocity().y, 0);
            if (peel % 4 == 0) p.playSound(SoundEvents.BLOCK_NOTE_BLOCK_SNARE.value(), 0.5f, 0.8f + peel * 0.04f);
            for (int i = 0; i < 2; i++) mc.world.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), (Math.random() - 0.5) * 0.2, 0.02, (Math.random() - 0.5) * 0.2);
        } else if (peel > 0) {
            if (peel >= 15 && p.isOnGround()) {
                float yaw = (float) Math.toRadians(p.getYaw());
                Vec3d dir = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
                var form = ClientState.form(p.getId());
                double sp = (form != null && form.active() ? 2.0 : 1.3) * (0.6 + peel / 75.0);
                p.setVelocity(dir.multiply(sp).add(0, 0.05, 0));
                p.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.8f, 1.2f);
            }
            peel = 0;
        }
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        peelOut(mc, p);
        boolean down = p.input.jumping, ground = p.isOnGround();
        if (!ClientConfig.v.dropDash || p.getAbilities().flying || p.isTouchingWater() || p.hasVehicle()
            || GravityClient.inField || GrindClient.grinding() || SuperMovement.locked()) {
            armed = false; charge = 0; wasDown = down; wasGround = ground;
            return;
        }
        if (!ground) {
            if (!down) armed = true;          // let go of the first jump...
            if (armed && down && !wasDown && Shields.of(p) == 0 && ClientConfig.v.instaShield
                && !(ClientState.form(p.getId()) != null && ClientState.form(p.getId()).active())) {
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new Shields.ShieldMovePayload(0)); // tap: Insta-Shield
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6;
                    mc.world.addParticle(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * 0.9, p.getY() + 0.9, p.getZ() + Math.sin(a) * 0.9, 0, 0, 0);
                }
            }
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
