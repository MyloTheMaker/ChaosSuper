package dev.chaossuper.client;

import dev.chaossuper.sonic.EmeraldRadar;
import dev.chaossuper.sonic.GemScan;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * On-screen readouts: the Emerald Radar (signal bar, what it's picking up and, for a machine's built-in radar, an
 * arrow pointing the way) and a machine's gem scan of the player in its sights.
 */
public final class RobotHud {
    private RobotHud() {}

    private static EmeraldRadar.RadarPayload radar;
    private static long radarAt;
    private static GemScan.ScanPayload scan;
    private static long scanAt;

    public static void radar(EmeraldRadar.RadarPayload p) {
        radar = p.strength() < 0 ? null : p;
        radarAt = System.currentTimeMillis();
    }

    public static void scan(GemScan.ScanPayload p) {
        scan = p.name().isEmpty() ? null : p;
        scanAt = System.currentTimeMillis();
    }

    private static dev.chaossuper.robot.BotPower.GaugePayload gauge;
    private static long gaugeAt;

    public static void gauge(dev.chaossuper.robot.BotPower.GaugePayload p) {
        gauge = p;
        gaugeAt = System.currentTimeMillis();
    }

    public static void hud(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.player == null) return;
        long now = System.currentTimeMillis();
        var tr = mc.textRenderer;
        int w = ctx.getScaledWindowWidth();
        if (radar != null && now - radarAt < 1500) {
            int x = w - 108, y = 6;
            ctx.fill(x - 4, y - 4, x + 102, y + 34, 0x90000814);
            ctx.drawBorder(x - 4, y - 4, 106, 38, 0xFF2AA8D8);
            float s = radar.strength();
            String what = s <= 0 ? "No signal" : radar.emerald() ? "Chaos Emerald" : "Chaos ore";
            ctx.drawText(tr, "EMERALD RADAR", x, y, 0xFF5FE0FF, false);
            ctx.drawText(tr, what, x, y + 10, s <= 0 ? 0xFF777777 : radar.emerald() ? 0xFF66FF88 : 0xFF66DDFF, false);
            // signal bar, green to red as it closes in
            for (int i = 0; i < 20; i++) {
                boolean on = i < Math.round(s * 20);
                int col = !on ? 0xFF333333 : i > 15 ? 0xFFFF4040 : i > 8 ? 0xFFFFD040 : 0xFF50FF60;
                ctx.fill(x + i * 5, y + 22, x + i * 5 + 4, y + 28, col);
            }
            // the machine radar's heading arrow
            if (!Float.isNaN(radar.bearing()) && s > 0) {
                int ax = x + 92, ay = y + 8;
                double a = Math.toRadians(radar.bearing());
                for (int k = 0; k < 7; k++) {
                    int px = ax + (int) Math.round(Math.sin(a) * (k - 3)), py = ay - (int) Math.round(Math.cos(a) * (k - 3));
                    ctx.fill(px, py, px + 2, py + 2, k > 4 ? 0xFFFFFFFF : 0xFF5FE0FF);
                }
            }
        }
        // the engine gauge, bottom left above the hotbar
        if (gauge != null && now - gaugeAt < 1500 && !"battery".equals(gauge.engine())) {
            int x = 6, y = ctx.getScaledWindowHeight() - 44;
            ctx.fill(x - 3, y - 3, x + 112, y + 24, 0x90000814);
            String title = net.minecraft.text.Text.translatable("engine.chaossuper." + gauge.engine()).getString();
            ctx.drawText(tr, title, x, y, 0xFFFFC060, false);
            int secs = gauge.fuel() / 20;
            float frac = Math.min(1f, gauge.fuel() / 1600f);
            ctx.fill(x, y + 11, x + 106, y + 15, 0xFF333333);
            ctx.fill(x, y + 11, x + (int) (106 * frac), y + 15, gauge.fuel() > 0 ? 0xFFFF9030 : 0xFF552222);
            ctx.drawText(tr, gauge.fuel() > 0 ? secs + "s burning, " + gauge.spare() + " spare" : "Out of fuel (" + gauge.spare() + " spare)", x, y + 16,
                gauge.fuel() > 0 ? 0xFFDDDDDD : 0xFFFF6060, false);
        }
        if (scan != null && now - scanAt < 600) {
            int n = scan.items().size();
            int cx = w / 2 + 14, cy = ctx.getScaledWindowHeight() / 2 - 10;
            int boxW = Math.max(90, tr.getWidth(scan.name()) + 10), boxH = 14 + Math.max(1, n) * 18;
            ctx.fill(cx, cy, cx + boxW, cy + boxH, 0x90000814);
            ctx.drawBorder(cx, cy, boxW, boxH, 0xFF66FF88);
            ctx.drawText(tr, scan.name(), cx + 4, cy + 3, 0xFFFFFFFF, false);
            if (n == 0) ctx.drawText(tr, "no gems", cx + 4, cy + 16, 0xFF888888, false);
            for (int i = 0; i < n; i++) {
                var item = Registries.ITEM.get(Identifier.of(scan.items().get(i)));
                ItemStack st = new ItemStack(item);
                int y = cy + 13 + i * 18;
                ctx.drawItem(st, cx + 3, y);
                ctx.drawText(tr, MathHelper.clamp(scan.counts()[i], 0, 999) + "x " + st.getName().getString(), cx + 22, y + 5, 0xFFDDFFDD, false);
            }
        }
    }
}
