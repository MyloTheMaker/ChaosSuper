package dev.chaossuper.client;

import dev.chaossuper.habitat.Habitats;
import dev.chaossuper.habitat.Habitats.Habitat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** Habitat on the client: which one you have, the picker key, and movement the server can't steer (gliding, lava swimming). */
public final class HabitatClient {
    private HabitatClient() {}
    public static Habitat current = Habitat.NONE;
    private static KeyBinding menu;

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Habitats.SyncPayload.ID, (pl, ctx) -> ctx.client().execute(() -> current = Habitat.of(pl.habitat())));
        menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.habitat_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.chaossuper"));
        ClientTickEvents.END_CLIENT_TICK.register(HabitatClient::tick);
    }

    private static void tick(MinecraftClient mc) {
        while (menu.wasPressed()) mc.setScreen(new HabitatScreen());
        var p = mc.player;
        if (p == null || p.getAbilities().flying || p.isFallFlying()) return;
        Vec3d v = p.getVelocity();
        if (current == Habitat.SKY && p.isSneaking() && !p.isOnGround() && !p.isTouchingWater() && v.y < -0.12) {
            Vec3d look = p.getRotationVector();
            p.setVelocity(v.x * 0.92 + look.x * 0.07, -0.12, v.z * 0.92 + look.z * 0.07);
            p.fallDistance = 0;
        } else if (current == Habitat.VOLCANIC && p.isInLava() && (p.input.movementForward != 0 || p.input.movementSideways != 0)) {
            p.setVelocity(v.x * 1.35, v.y + (p.input.jumping ? 0.03 : 0), v.z * 1.35);
        }
    }
}
