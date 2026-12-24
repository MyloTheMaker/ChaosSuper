package dev.chaossuper.client;

import dev.chaossuper.sonic.BlueSpheres;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

/**
 * Sonic Mania bits on the client: running the Blue Spheres stage (you run on your own; left/right turn you a quarter
 * turn, snapped to the grid) and the classic SCORE / TIME / RINGS HUD (/classichud).
 */
public final class ManiaClient {
    private ManiaClient() {}

    private static BlueSpheres.StagePayload stage;
    private static int stageTicks;
    private static boolean wasLeft, wasRight;

    private static long score, timeStart;
    private static int lastRings = -1;
    private static final Map<Integer, Long> HIT = new HashMap<>();

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(BlueSpheres.StagePayload.ID, (p, ctx) -> ctx.client().execute(() -> {
            if (!p.on()) { stage = null; return; }
            if (stage == null) stageTicks = 0;
            stage = p;
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ManiaClient::tick);
        HudRenderCallback.EVENT.register((ctx, tc) -> hud(ctx));
        AttackEntityCallback.EVENT.register((pl, w, hand, e, hit) -> {
            if (w.isClient) HIT.put(e.getId(), w.getTime());
            return ActionResult.PASS;
        });
    }

    private static void tick(MinecraftClient mc) {
        var p = mc.player;
        if (p == null || mc.world == null) { stage = null; lastRings = -1; timeStart = 0; return; }
        if (timeStart == 0) timeStart = System.currentTimeMillis();
        // score: 10 a ring picked up, 100 for each thing you hit that then dies
        int rings = p.getInventory().count(dev.chaossuper.item.ModItems.RING);
        if (lastRings >= 0 && rings > lastRings) score += 10L * (rings - lastRings);
        lastRings = rings;
        for (var it = HIT.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            var ent = mc.world.getEntityById(e.getKey());
            if (ent instanceof net.minecraft.entity.LivingEntity le && le.isDead()) { score += 100; it.remove(); }
            else if (ent == null || mc.world.getTime() - e.getValue() > 200) it.remove();
        }
        if (p.isDead()) timeStart = System.currentTimeMillis();
        if (stage == null) return;
        // Blue Spheres: always running; a quarter turn on left/right, lined up with the grid
        stageTicks++;
        boolean left = mc.options.leftKey.isPressed(), right = mc.options.rightKey.isPressed();
        if (left && !wasLeft || right && !wasRight) {
            float yaw = Math.round(p.getYaw() / 90f) * 90f + (left && !wasLeft ? -90f : 90f);
            p.setYaw(yaw);
            p.prevYaw = yaw;
            p.setPosition(Math.floor(p.getX()) + 0.5, p.getY(), Math.floor(p.getZ()) + 0.5);
            p.playSound(net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK.value(), 0.3f, 1.8f);
        }
        wasLeft = left;
        wasRight = right;
        float snapped = Math.round(p.getYaw() / 90f) * 90f;
        double speed = Math.min(0.42, 0.2 + stageTicks * 0.0004);
        Vec3d f = Vec3d.fromPolar(0, snapped).multiply(speed);
        p.setVelocity(f.x, p.getVelocity().y, f.z);
        p.setSprinting(false);
    }

    private static void hud(DrawContext ctx) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        var tr = mc.textRenderer;
        if (stage != null) {
            String s = "BLUE SPHERES LEFT: " + stage.left();
            ctx.getMatrices().push();
            ctx.getMatrices().translate(ctx.getScaledWindowWidth() / 2f, 12, 0);
            ctx.getMatrices().scale(1.6f, 1.6f, 1);
            ctx.drawCenteredTextWithShadow(tr, Text.literal(s).formatted(Formatting.BOLD), 0, 0, 0x5A8CFF);
            ctx.getMatrices().pop();
        }
        if (!ClientConfig.v.classicHud) return;
        // the classic HUD, Mania style: yellow labels, white numbers, rings flash red at zero
        long ms = System.currentTimeMillis() - timeStart;
        String time = (ms / 60000) + "'" + String.format("%02d", ms / 1000 % 60) + "\"" + String.format("%02d", ms / 10 % 100);
        int rings = Math.max(0, lastRings);
        boolean flash = rings == 0 && (mc.player.age / 8) % 2 == 0;
        int x = 10, y = 10;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(1.5f, 1.5f, 1);
        row(ctx, tr, 0, "SCORE", String.valueOf(score), 0xFFE020);
        row(ctx, tr, 11, "TIME", time, 0xFFE020);
        row(ctx, tr, 22, "RINGS", String.valueOf(rings), flash ? 0xFF2020 : 0xFFE020);
        ctx.getMatrices().pop();
    }

    private static void row(DrawContext ctx, net.minecraft.client.font.TextRenderer tr, int y, String label, String value, int labelColor) {
        ctx.drawTextWithShadow(tr, Text.literal(label).formatted(Formatting.BOLD, Formatting.ITALIC), 0, y, labelColor);
        ctx.drawTextWithShadow(tr, Text.literal(value).formatted(Formatting.BOLD), 44, y, 0xFFFFFF);
    }

    /** /classichud */
    public static void toggle() {
        ClientConfig.v.classicHud = !ClientConfig.v.classicHud;
        ClientConfig.save();
        var p = MinecraftClient.getInstance().player;
        if (p != null) p.sendMessage(Text.literal("Classic HUD " + (ClientConfig.v.classicHud ? "on" : "off")), true);
    }

    static float unused() { return MathHelper.PI; }
}
