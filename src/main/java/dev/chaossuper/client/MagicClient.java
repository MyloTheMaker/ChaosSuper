package dev.chaossuper.client;

import dev.chaossuper.magic.IceMagic;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Tells the server whether you have Iceshock equipped (so others can tell you to Proceed). */
public final class MagicClient {
    private MagicClient() {}
    private static Boolean sent;
    private static int t;

    private static net.minecraft.client.option.KeyBinding proceed;

    public static void register() {
        proceed = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.option.KeyBinding(
            "key.chaossuper.proceed", net.minecraft.client.util.InputUtil.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_X, "key.categories.chaossuper"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (proceed.wasPressed()) {
                int id = -1;
                if (mc.targetedEntity instanceof net.minecraft.entity.player.PlayerEntity pl) id = pl.getId();
                else if (mc.player != null) {
                    // generous aim: the player nearest your crosshair within 10 blocks
                    var eye = mc.player.getEyePos(); var dir = mc.player.getRotationVector(); double best = 0.9;
                    for (var o : mc.world.getPlayers()) {
                        if (o == mc.player || o.squaredDistanceTo(mc.player) > 100) continue;
                        double dot = o.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(dir);
                        if (dot > best) { best = dot; id = o.getId(); }
                    }
                }
                if (ClientPlayNetworking.canSend(IceMagic.ProceedPayload.ID)) ClientPlayNetworking.send(new IceMagic.ProceedPayload(id));
            }
            if (mc.player == null) { sent = null; return; }
            if (++t % 20 != 0) return;
            boolean on = false;
            for (int i = 0; i < 3; i++) if (Loadout.slot(i) == Loadout.Ability.ICESHOCK) on = true;
            if ((sent == null || sent != on || t % 400 == 0) && ClientPlayNetworking.canSend(IceMagic.MagePayload.ID)) {
                ClientPlayNetworking.send(new IceMagic.MagePayload(on));
                sent = on;
            }
        });
    }
}
