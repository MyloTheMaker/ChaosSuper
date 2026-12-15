package dev.chaossuper.client;

import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * Gear moves that need your inputs:
 * Air Shoes: jump again in mid-air for an air dash, hold jump while falling to hover on their jets.
 * Shovel Claws: walk into a wall to climb it (sneak to hang on), hold jump while falling to glide like Knuckles.
 */
public final class GearClient {
    private GearClient() {}

    private static boolean jumpWas, safeSent;
    private static int dashes;

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        boolean jump = mc.options.jumpKey.isPressed();
        boolean edge = jump && !jumpWas;
        jumpWas = jump;
        boolean safe = false;
        if (p.isOnGround() || p.isTouchingWater()) dashes = 1;
        boolean free = !p.getAbilities().flying && !p.hasVehicle() && !p.isTouchingWater() && !p.isFallFlying() && !p.isSpectator()
            && mc.currentScreen == null;
        if (!free) {
            sendSafe(false);
            return;
        }
        Vec3d v = p.getVelocity();

        // ---- Air Shoes
        if (p.getEquippedStack(EquipmentSlot.FEET).isOf(ModItems.AIR_SHOES) && !p.isOnGround()) {
            if (edge && dashes > 0 && v.y < 0.35) {
                dashes--;
                Vec3d d = Vec3d.fromPolar(0, p.getYaw());
                p.setVelocity(d.x * 1.15, 0.32, d.z * 1.15);
                for (int i = 0; i < 12; i++) {
                    p.getWorld().addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(),
                        -d.x * 0.2 + (p.getRandom().nextDouble() - 0.5) * 0.2, -0.05, -d.z * 0.2 + (p.getRandom().nextDouble() - 0.5) * 0.2);
                }
                p.getWorld().playSound(p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_BREEZE_JUMP, SoundCategory.PLAYERS, 0.7f, 1.4f, false);
                safe = true;
            } else if (jump && !edge && v.y < -0.05) {
                p.setVelocity(v.x * 1.01, -0.05, v.z * 1.01);
                if (p.age % 2 == 0) {
                    p.getWorld().addParticle(ParticleTypes.SMALL_FLAME, p.getX() + 0.15, p.getY(), p.getZ(), 0, -0.15, 0);
                    p.getWorld().addParticle(ParticleTypes.SMALL_FLAME, p.getX() - 0.15, p.getY(), p.getZ(), 0, -0.15, 0);
                }
                safe = true;
            }
        }

        // ---- Shovel Claws
        boolean claws = p.getMainHandStack().isOf(ModItems.SHOVEL_CLAWS) || p.getOffHandStack().isOf(ModItems.SHOVEL_CLAWS);
        if (claws && !safe) {
            if (p.horizontalCollision && mc.options.forwardKey.isPressed()) {
                // climb (or hang on while sneaking)
                p.setVelocity(v.x, p.isSneaking() ? 0 : 0.2, v.z);
                p.fallDistance = 0;
                if (p.age % 6 == 0) p.getWorld().playSound(p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_STONE_HIT, SoundCategory.PLAYERS, 0.4f, 1.3f, false);
                safe = true;
            } else if (!p.isOnGround() && jump && !edge && v.y < -0.1) {
                // glide
                Vec3d look = Vec3d.fromPolar(0, p.getYaw());
                double sp = Math.max(0.38, Math.sqrt(v.x * v.x + v.z * v.z) * 0.98);
                p.setVelocity(look.x * sp, -0.08, look.z * sp);
                safe = true;
            }
        }
        sendSafe(safe);
    }

    private static void sendSafe(boolean safe) {
        if (safe == safeSent || !ClientPlayNetworking.canSend(Net.AirSafePayload.ID)) return;
        safeSent = safe;
        ClientPlayNetworking.send(new Net.AirSafePayload(safe));
    }
}
