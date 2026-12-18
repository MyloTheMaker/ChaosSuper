package dev.chaossuper.client;

import dev.chaossuper.net.Net;
import dev.chaossuper.personality.Personality;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** The Spin Dash controls: crouch, tap jump to rev (up to 5), release crouch to launch. */
public final class SpinDashClient {
    private SpinDashClient() {}

    private static int charge;
    private static boolean charging;
    private static int dashTicks;
    private static double dashSpeed;

    public static boolean charging() {
        return charging;
    }

    private static boolean eligible(ClientPlayerEntity p) {
        if (p.hasVehicle() || p.isSpectator() || p.getAbilities().flying || p.isTouchingWater() || p.isFallFlying()) return false;
        ClientState.FormInfo f = ClientState.local();
        return ClientState.personality == Personality.SPEEDY || MachineClient.boosted(p.getUuid()) || f != null && f.active();
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        if (!ClientPlayNetworking.canSend(Net.SpinDashPayload.ID)) return;
        boolean ok = eligible(p);
        boolean sneak = mc.options.sneakKey.isPressed();
        if (ok && sneak && p.isOnGround() && mc.currentScreen == null) {
            while (mc.options.jumpKey.wasPressed()) {
                charge = Math.min(charge + 1, 5);
                charging = true;
                ClientPlayNetworking.send(new Net.SpinDashPayload(0, charge));
            }
            if (charging) mc.options.jumpKey.setPressed(false); // revving, not jumping
        } else if (charging) {
            if (ok && !sneak && p.isOnGround()) launch(p);
            charging = false;
            charge = 0;
        }
        if (dashTicks > 0) {
            dashTicks--;
            if (p.horizontalCollision) {
                dashTicks = 0;
                return;
            }
            // keep rolling the way you look, slowing down
            Vec3d dir = Vec3d.fromPolar(0, p.getYaw());
            Vec3d v = p.getVelocity();
            double along = v.x * dir.x + v.z * dir.z;
            dashSpeed *= p.isOnGround() ? 0.955 : 0.985;
            if (along < dashSpeed) p.setVelocity(dir.x * dashSpeed, v.y, dir.z * dashSpeed);
        }
    }

    private static void launch(ClientPlayerEntity p) {
        ClientState.FormInfo f = ClientState.local();
        boolean sup = f != null && f.active();
        dashSpeed = (0.75 + 0.22 * charge) * (sup ? 1.35 : 1.0);
        dashTicks = 16 + charge * 3;
        Vec3d dir = Vec3d.fromPolar(0, p.getYaw());
        p.setVelocity(dir.x * dashSpeed, Math.max(p.getVelocity().y, 0.05), dir.z * dashSpeed);
        p.setSprinting(true);
        ClientPlayNetworking.send(new Net.SpinDashPayload(1, charge));
    }

    /** 0..1 how revved up we are (for the HUD). */
    public static float chargeFraction() {
        return MathHelper.clamp(charge / 5f, 0f, 1f);
    }
}
