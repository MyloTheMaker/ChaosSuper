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
    private static int frost;
    private static double cx, cy, cz;
    private static int cineLeft, cineTotal;

    public static boolean frostmancer() { return frost >= IceMagic.MAX; }
    public static int frost() { return frost; }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(IceMagic.FrostPayload.ID, (pl, ctx) -> ctx.client().execute(() -> frost = pl.level()));
        ClientPlayNetworking.registerGlobalReceiver(IceMagic.CinePayload.ID, (pl, ctx) -> ctx.client().execute(() -> {
            cx = pl.x(); cy = pl.y(); cz = pl.z(); cineLeft = cineTotal = pl.ticks();
        }));
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((ctx, tc) -> {
            if (cineLeft <= 0) return;
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc.player == null) return;
            double d = Math.sqrt(mc.player.squaredDistanceTo(cx, cy, cz));
            float near = (float) Math.max(0, 1 - d / 64);
            float k = cineLeft > cineTotal - 40 ? (cineTotal - cineLeft) / 40f : Math.min(1, cineLeft / 30f);
            int a = (int) (near * k * 150);
            int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
            ctx.fill(0, 0, w, h, (a / 3) << 24 | 0xCFEFFF);
            int band = h / 9; // letterbox bars, like a cutscene
            int bar = (int) (band * k * near);
            ctx.fill(0, 0, w, bar, 0xFF000000);
            ctx.fill(0, h - bar, w, h, 0xFF000000);
            ctx.fillGradient(0, 0, w, h / 4, a << 24 | 0xFFFFFF, 0x00FFFFFF);
            ctx.fillGradient(0, h - h / 4, w, h, 0x00FFFFFF, a << 24 | 0xFFFFFF);
        });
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
            if (mc.player == null) { sent = null; frost = 0; cineLeft = 0; return; }
            if (cineLeft > 0) {
                cineLeft--;
                double d = Math.sqrt(mc.player.squaredDistanceTo(cx, cy, cz));
                if (d < 48 && cineLeft < cineTotal - 40 && cineLeft % 3 == 0) dev.chaossuper.client.fx.SonicFx.shake((float) (0.6 * (1 - d / 48)));
            }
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
