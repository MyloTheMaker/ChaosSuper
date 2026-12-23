package dev.chaossuper.client;

import dev.chaossuper.time.TimeTravel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.MathHelper;

/** The screen side of a time jump: rings and light streaks closing in, a white flash, then fading out on the other side. */
public final class TimeWarpClient {
    private static final int OUT = 24;
    private static long start = -1;
    private static int era;

    private TimeWarpClient() {}

    public static void onStart(TimeTravel.TimeWarpPayload p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        era = p.era();
        start = System.currentTimeMillis();
    }

    private static int color(float a) {
        Integer shc = dev.chaossuper.multiverse.Shatterverse.isShardEra(era) ? dev.chaossuper.multiverse.Shatterverse.shardOfEra(era).color.getColorValue() : null;
        int rgb = shc != null ? shc : era >= TimeTravel.BRANCH_BASE ? 0xFF73D9 : era == TimeTravel.PAST_ERA ? 0xFFAE4C : era == TimeTravel.FUTURE_ERA ? 0x72D8FF : era == TimeTravel.JUNGLE_ERA ? 0x66FF70 : era == TimeTravel.PRIMORDIAL_ERA ? 0xFF7A2A
            : era == TimeTravel.MACHINE_ERA ? 0xB8BCC8 : era == TimeTravel.FROZEN_ERA ? 0xE0F4FF : era == TimeTravel.FLOODED_ERA ? 0x3A78FF
            : era == TimeTravel.CRYSTAL_ERA ? 0xC066FF : era == TimeTravel.VOLCANIC_ERA ? 0xFF4020 : era == TimeTravel.KINGDOM_ERA ? 0xFFD933 : era == TimeTravel.DAWN_ERA ? 0x8C26E6
            : era == TimeTravel.SHATTERED_ERA ? 0xF2F299 : era == TimeTravel.NIGHTFALL_ERA ? 0x404D99 : era == TimeTravel.METAL_ERA ? 0x8C99B3 : 0xFFE680;
        return ((int) (MathHelper.clamp(a, 0, 1) * 255) << 24) | rgb;
    }

    /** Away from the Present: the time you're in, small at the top of the screen. */
    private static void eraLabel(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.options.hudHidden || mc.currentScreen != null) return;
        var k = mc.world.getRegistryKey();
        if (!TimeTravel.isAway(k)) return;
        int era = TimeTravel.eraOf(k);
        String name;
        int color;
        if (era >= TimeTravel.BRANCH_BASE) {
            name = "A Branch of Time";
            var st = TimelineScreen.state;
            if (st != null) for (int i = 0; i < st.branchIds().length; i++) {
                if (TimeTravel.BRANCH_BASE + st.branchIds()[i] == era) name = st.branchNames().get(i);
            }
            color = 0xFF73D9;
        } else {
            name = TimelineScreen.NAMES[era];
            color = TimelineScreen.COLORS[era];
        }
        ctx.drawCenteredTextWithShadow(mc.textRenderer, net.minecraft.text.Text.literal(name), ctx.getScaledWindowWidth() / 2, 3, 0xFF000000 | color);
    }

    public static void hud(DrawContext ctx, RenderTickCounter counter) {
        eraLabel(ctx);
        if (start < 0) return;
        float t = (System.currentTimeMillis() - start) / 50f; // ticks, smooth through the teleport's world switch
        int total = TimeTravel.WARP_TICKS + OUT;
        if (t > total) {
            start = -1;
            return;
        }
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        int cx = w / 2, cy = h / 2;
        float build = MathHelper.clamp(t / TimeTravel.WARP_TICKS, 0, 1);
        float after = t > TimeTravel.WARP_TICKS ? (t - TimeTravel.WARP_TICKS) / OUT : 0;
        float fade = 1 - after;

        // tint the whole screen in the era's colour
        ctx.fill(0, 0, w, h, color(0.35f * build * build * fade));
        // rings closing in on the centre, faster as the warp builds
        int maxR = (int) Math.hypot(w, h) / 2;
        for (int i = 0; i < 6; i++) {
            float phase = ((t * (0.02f + 0.05f * build)) + i / 6f) % 1f;
            int r = (int) (maxR * (1 - phase));
            float a = (0.15f + 0.5f * build) * phase * fade;
            ring(ctx, cx, cy, r, Math.max(1, (int) (2 + 4 * build)), color(a));
        }
        // streaks of light shooting past the edges
        java.util.Random rnd = new java.util.Random(7);
        int streaks = (int) (10 + 40 * build);
        for (int i = 0; i < streaks; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            float sp = 0.3f + rnd.nextFloat();
            float d = ((t * 0.04f * sp * (1 + 3 * build)) + rnd.nextFloat()) % 1f;
            float r0 = maxR * (0.15f + d * 0.85f), len = 6 + 40 * build * d;
            for (int k = 0; k < len; k += 2) {
                int x = cx + (int) (Math.cos(ang) * (r0 + k)), y = cy + (int) (Math.sin(ang) * (r0 + k));
                ctx.fill(x, y, x + 2, y + 2, color((0.6f * d) * fade));
            }
        }
        // the flash: builds over the last quarter, peaks as you arrive, then clears
        float flash = t < TimeTravel.WARP_TICKS ? MathHelper.clamp((build - 0.75f) * 4, 0, 1) : 1 - after * 1.6f;
        if (flash > 0) ctx.fill(0, 0, w, h, ((int) (MathHelper.clamp(flash, 0, 1) * 255) << 24) | 0xFFFFFF);
    }

    private static void ring(DrawContext ctx, int cx, int cy, int r, int thick, int col) {
        if (r <= 0 || (col >>> 24) == 0) return;
        int seg = Math.max(24, r / 2);
        for (int i = 0; i < seg; i++) {
            double a = i * Math.PI * 2 / seg;
            int x = cx + (int) (Math.cos(a) * r), y = cy + (int) (Math.sin(a) * r);
            ctx.fill(x - thick / 2, y - thick / 2, x + thick, y + thick, col);
        }
    }
}
