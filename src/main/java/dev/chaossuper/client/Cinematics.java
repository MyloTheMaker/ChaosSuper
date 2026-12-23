package dev.chaossuper.client;

import dev.chaossuper.hero.HeroMoments;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** Cinematic beats: letterbox bars and a big title card (transformations, finishers, decrees), and a flash on landings. */
public final class Cinematics {
    private Cinematics() {}

    private static String title = "", sub = "";
    private static int color = 0xFFFFFF;
    private static long cardAt = -100000, flashAt = -100000;
    private static final long CARD_MS = 2600;
    private static boolean wasTransforming;

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(HeroMoments.CinePayload.ID, (p, ctx) -> {
            if (p.kind() == HeroMoments.LANDING) {
                flashAt = System.currentTimeMillis();
                dev.chaossuper.client.fx.Visuals.impact(0xFFFFFF);
            } else {
                card(p.title(), p.sub(), p.color());
                if (p.kind() == HeroMoments.FINISHER) dev.chaossuper.client.fx.Visuals.impact(p.color());
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(Cinematics::tick);
        HudRenderCallback.EVENT.register(Cinematics::hud);
    }

    public static void card(String t, String s, int c) {
        title = t;
        sub = s;
        color = c;
        cardAt = System.currentTimeMillis();
    }

    /** Your own transformation finishing: the form's title card. */
    private static void tick(MinecraftClient mc) {
        if (mc.player == null) return;
        ClientState.FormInfo f = ClientState.local();
        boolean tr = f != null && f.transforming();
        if (wasTransforming && !tr && f != null && f.active()) {
            String custom = StyleClient.of(mc.player).formName();
            String name = custom != null && !custom.isBlank() ? custom : f.merged()
                ? FormWheelScreen.label(f.form()) + " + " + FormWheelScreen.label(f.form2()) : FormWheelScreen.label(f.form()) + " Super";
            if (f.form() == dev.chaossuper.power.SuperForms.OMEGA || f.form() == dev.chaossuper.power.SuperForms.DARKSPINE
                || f.form() == dev.chaossuper.power.SuperForms.NEO) name = FormWheelScreen.label(f.form());
            card(name.toUpperCase(), mc.player.getName().getString(), SuperAuraFeature.formColor(f, mc.player.age));
        }
        wasTransforming = tr;
    }

    private static void hud(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        long now = System.currentTimeMillis();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float flash = 1 - (now - flashAt) / 350f;
        if (flash > 0) ctx.fill(0, 0, w, h, (int) (flash * 120) << 24 | 0xFFFFFF);
        long t = now - cardAt;
        if (t < 0 || t > CARD_MS) return;
        // bars slide in, hold, slide out
        float in = MathHelper.clamp(t / 300f, 0, 1), out = MathHelper.clamp((CARD_MS - t) / 400f, 0, 1);
        float e = Math.min(in, out);
        e = e * e * (3 - 2 * e);
        int bar = (int) (h * 0.12f * e);
        ctx.fill(0, 0, w, bar, 0xFF000000);
        ctx.fill(0, h - bar, w, h, 0xFF000000);
        float a = MathHelper.clamp((t - 150) / 300f, 0, 1) * out;
        if (a <= 0.02f) return;
        int alpha = (int) (a * 255) << 24;
        float scale = 2.6f + 0.25f * (t / (float) CARD_MS);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(w / 2f, h * 0.36f, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, Text.literal(title), 0, -4, alpha | (color & 0xFFFFFF));
        ctx.getMatrices().pop();
        if (!sub.isEmpty()) ctx.drawCenteredTextWithShadow(mc.textRenderer, Text.literal(sub), w / 2, (int) (h * 0.36f) + 18, alpha | 0xDDDDDD);
        // a thin line under the title, drawn out from the centre
        int half = (int) (w * 0.18f * a);
        ctx.fill(w / 2 - half, (int) (h * 0.36f) + 14, w / 2 + half, (int) (h * 0.36f) + 15, alpha | (color & 0xFFFFFF));
    }
}
