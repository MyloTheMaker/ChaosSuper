package dev.chaossuper.client;

import dev.chaossuper.sonic.Shields;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/** Press jump in mid-air with an elemental shield to use its move (once per jump). */
public final class ShieldClient {
    private ShieldClient() {}

    private static boolean wasJump, used;

    /** True while a shield move is on offer this airtime (personality air moves wait their turn). */
    public static boolean claimsJump(ClientPlayerEntity p) {
        return Shields.of(p) != 0 && !used && !p.isOnGround();
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        boolean jump = mc.options.jumpKey.isPressed();
        if (p.isOnGround() || p.isTouchingWater() || p.isClimbing()) used = false;
        int k = Shields.of(p);
        if (jump && !wasJump && k != 0 && !used && !p.isOnGround() && !p.getAbilities().flying && !p.isTouchingWater()
            && !(ClientState.form(p.getId()) != null && ClientState.form(p.getId()).active())) {
            used = true;
            ClientPlayNetworking.send(new Shields.ShieldMovePayload(k));
        }
        wasJump = jump;
    }
}
