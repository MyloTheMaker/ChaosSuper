package dev.chaossuper.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** /infohud: speed, coordinates, facing and biome in the corner. Ice mages also get a frost meter (always shown). */
public final class InfoHud {
    private InfoHud() {}
    public static boolean on;
    private static double speed;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) return;
            var v = mc.player.getPos().subtract(mc.player.prevX, mc.player.prevY, mc.player.prevZ);
            speed = speed * 0.7 + v.length() * 20 * 0.3;
        });
        HudRenderCallback.EVENT.register((ctx, tc) -> draw(ctx));
    }

    private static void draw(DrawContext c) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        var tr = mc.textRenderer;
        int y = 4;
        if (on) {
            var p = mc.player;
            String biome = mc.world.getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().getPath().replace('_', ' ')).orElse("?");
            String[] lines = {
                String.format("%.1f blocks/s", speed),
                String.format("XYZ %d / %d / %d", p.getBlockX(), p.getBlockY(), p.getBlockZ()),
                "Facing " + p.getHorizontalFacing().asString() + ", " + biome,
                "Habitat: " + HabitatClient.current.title
            };
            for (String l : lines) { c.drawTextWithShadow(tr, l, 4, y, 0xE0E0E0); y += 10; }
        }
        int f = MagicClient.frost();
        if (f > 0) {
            boolean max = f >= dev.chaossuper.magic.IceMagic.MAX;
            c.drawTextWithShadow(tr, max ? "FROSTMANCER" : "Frost", 4, y + 2, max ? 0xFF7FD4FF : 0xFFBFE8FF);
            int x0 = 4 + tr.getWidth(max ? "FROSTMANCER" : "Frost") + 4;
            for (int i = 0; i < 10; i++)
                c.fill(x0 + i * 7, y + 3, x0 + i * 7 + 5, y + 9, i < f ? (max ? 0xFF3CB4FF : 0xFFA8E4FF) : 0x55FFFFFF);
        }
    }
}
