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

    private static final net.minecraft.util.Identifier ORB = dev.chaossuper.ChaosSuper.id("textures/gui/snow_orb.png");
    private static final float[][] ORBS = new float[70][4]; // x, y (0-1 of the screen), size, speed
    static { var r = new java.util.Random(); for (float[] o : ORBS) { o[0] = r.nextFloat(); o[1] = r.nextFloat(); o[2] = 4 + r.nextFloat() * 12; o[3] = 0.002f + r.nextFloat() * 0.005f; } }

    /** The SNOWGRAVE+ screen: a dark purple-blue night with a glowing grid, and big white snow falling. */
    private static void cine(net.minecraft.client.gui.DrawContext ctx) {
        if (cineLeft <= 0) return;
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.player == null) return;
        double d = Math.sqrt(mc.player.squaredDistanceTo(cx, cy, cz));
        float near = (float) Math.max(0, 1 - d / 64);
        float k = cineLeft > cineTotal - 40 ? (cineTotal - cineLeft) / 40f : Math.min(1, cineLeft / 30f);
        float a = near * k;
        if (a <= 0.01f) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        // night tint: purple at the top, deep blue at the bottom
        ctx.fillGradient(0, 0, w, h, ((int) (a * 150)) << 24 | 0x2A1450, ((int) (a * 170)) << 24 | 0x0A1240);
        // the grid: lines rushing out from a point on the horizon, and rows getting closer together toward it
        int gc = ((int) (a * 110)) << 24 | 0x9A50E0;
        int hx = w / 2, hy = h * 2 / 5;
        for (int i = 1; i < 12; i++) {
            float f = (float) Math.pow(i / 12f, 2);
            int yy = hy + (int) ((h - hy) * f);
            ctx.fill(0, yy, w, yy + 1, gc);
            int yu = hy - (int) (hy * f);
            ctx.fill(0, yu, w, yu + 1, gc);
        }
        for (int i = -8; i <= 8; i++) {
            int ex = hx + i * w / 6;
            for (int s2 = 0; s2 <= 40; s2++) {
                float f = s2 / 40f;
                int x = (int) (hx + (ex - hx) * f), yb = (int) (hy + (h - hy) * f), yt = (int) (hy - hy * f);
                ctx.fill(x, yb, x + 1, yb + 2, gc);
                ctx.fill(x, yt - 2, x + 1, yt, gc);
            }
        }
        // big soft snow
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        ctx.setShaderColor(1f, 1f, 1f, Math.min(1f, a * 1.1f));
        for (float[] o : ORBS) {
            int sz = (int) o[2];
            ctx.drawTexture(ORB, (int) (o[0] * w) - sz / 2, (int) (o[1] * h) - sz / 2, sz, sz, 0, 0, 64, 64, 64, 64);
        }
        ctx.setShaderColor(1f, 1f, 1f, 1f);
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(IceMagic.FrostPayload.ID, (pl, ctx) -> ctx.client().execute(() -> frost = pl.level()));
        ClientPlayNetworking.registerGlobalReceiver(IceMagic.CinePayload.ID, (pl, ctx) -> ctx.client().execute(() -> {
            cx = pl.x(); cy = pl.y(); cz = pl.z(); cineLeft = cineTotal = pl.ticks();
        }));
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((ctx, tc) -> cine(ctx));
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
                for (float[] o : ORBS) { o[1] += o[3]; o[0] += (float) Math.sin((o[1] + o[2]) * 6) * 0.0008f; if (o[1] > 1.05f) { o[1] = -0.05f; o[0] = (float) Math.random(); } }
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
