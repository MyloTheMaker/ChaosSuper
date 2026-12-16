package dev.chaossuper.client;

import dev.chaossuper.robot.RobotNet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.Input;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * The hijack quick-time event on the client: the arrow sequence on screen, read from your movement keys (which don't
 * move you while you're hacking), and a timer bar.
 */
public final class HackClient {
    private HackClient() {}

    private static final String[] ARROWS = {"↑", "←", "↓", "→"};
    private static int botId = -1, index, ticksLeft, total, resultTicks, result;
    private static int[] seq = new int[0];
    private static boolean wrong;

    public static boolean active() {
        return botId >= 0;
    }

    public static void onStart(RobotNet.HackPayload p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        botId = p.botId();
        seq = p.seq();
        index = 0;
        ticksLeft = total = p.ticks();
        wrong = false;
        resultTicks = 0;
        // logged for the automated in-game test, which can't read the screen
        StringBuilder sb = new StringBuilder();
        for (int v : seq) sb.append(v);
        dev.chaossuper.ChaosSuper.LOGGER.info("hack sequence: {}", sb);
        // forget any key presses from before the hack started
        for (KeyBinding k : keys(mc)) while (k.wasPressed()) { }
    }

    public static void onResult(RobotNet.HackResultPayload p) {
        botId = -1;
        result = p.result();
        resultTicks = p.result() < 0 ? 0 : 40;
    }

    public static void clear() {
        botId = -1;
        resultTicks = 0;
    }

    private static KeyBinding[] keys(MinecraftClient mc) {
        return new KeyBinding[]{mc.options.forwardKey, mc.options.leftKey, mc.options.backKey, mc.options.rightKey};
    }

    /** While hacking, your movement keys type the sequence instead of moving you. */
    public static void capture(Input in) {
        if (!active()) return;
        in.movementForward = 0;
        in.movementSideways = 0;
        in.jumping = false;
        in.pressingForward = in.pressingBack = in.pressingLeft = in.pressingRight = false;
    }

    public static void tick(MinecraftClient mc) {
        if (resultTicks > 0) resultTicks--;
        if (!active() || mc.player == null) return;
        if (ticksLeft > 0) ticksLeft--;
        KeyBinding[] k = keys(mc);
        for (int dir = 0; dir < 4; dir++) {
            while (k[dir].wasPressed()) {
                if (wrong || index >= seq.length) continue;
                ClientPlayNetworking.send(new RobotNet.HackInputPayload(dir));
                if (seq[index] == dir) index++;
                else wrong = true;
            }
        }
    }

    public static void hud(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        var tr = mc.textRenderer;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        int cx = w / 2, cy = h / 2 + 30;
        if (!active()) {
            if (resultTicks > 0) {
                Text t = result == 1 ? Text.translatable("hud.chaossuper.hack.granted").formatted(Formatting.GREEN, Formatting.BOLD)
                    : Text.translatable("hud.chaossuper.hack.denied").formatted(Formatting.RED, Formatting.BOLD);
                ctx.drawCenteredTextWithShadow(tr, t, cx, cy, 0xFFFFFF);
            }
            return;
        }
        int bw = Math.max(140, seq.length * 22 + 20);
        ctx.fill(cx - bw / 2, cy - 22, cx + bw / 2, cy + 26, 0xC0101820);
        ctx.fill(cx - bw / 2, cy - 22, cx + bw / 2, cy - 21, 0xFF40E0FF);
        Entity bot = mc.world == null ? null : mc.world.getEntityById(botId);
        Text name = bot == null ? Text.literal("?") : bot.getDisplayName();
        ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.chaossuper.hack", name).formatted(Formatting.AQUA), cx, cy - 18, 0xFFFFFF);
        // the sequence: done in green, the next one big and yellow, the rest grey
        int x0 = cx - (seq.length * 22) / 2 + 11;
        for (int i = 0; i < seq.length; i++) {
            int col = i < index ? 0x50FF70 : i == index ? (wrong ? 0xFF4040 : 0xFFE040) : 0x808890;
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x0 + i * 22, cy - 2, 0);
            float sc = i == index ? 2.0f : 1.5f;
            ctx.getMatrices().scale(sc, sc, 1);
            ctx.drawCenteredTextWithShadow(tr, Text.literal(ARROWS[seq[i]]), 0, -4, col);
            ctx.getMatrices().pop();
        }
        // timer
        float frac = total == 0 ? 0 : ticksLeft / (float) total;
        int barW = bw - 20;
        ctx.fill(cx - barW / 2, cy + 14, cx + barW / 2, cy + 17, 0xFF303040);
        ctx.fill(cx - barW / 2, cy + 14, cx - barW / 2 + (int) (barW * frac), cy + 17, frac > 0.3f ? 0xFF40E0FF : 0xFFE04040);
        ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.chaossuper.hack.keys").formatted(Formatting.GRAY), cx, cy + 30, 0xFFFFFF);
    }
}
