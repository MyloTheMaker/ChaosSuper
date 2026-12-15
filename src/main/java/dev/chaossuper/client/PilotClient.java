package dev.chaossuper.client;

import dev.chaossuper.robot.CometBotEntity;
import dev.chaossuper.robot.RobotDesign;
import dev.chaossuper.robot.RobotNet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.Input;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Remote piloting on the client: the camera moves into the bot, your movement keys drive the bot instead of you (your
 * own body stands still), attack fires the bot's punch or blaster, and the mouse aims.
 */
public final class PilotClient {
    private PilotClient() {}

    private static int botId = -1, missing;
    private static float forward, sideways;
    private static boolean jump, sneak;

    public static boolean active() {
        return botId >= 0;
    }

    public static Entity bot() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return botId < 0 || mc.world == null ? null : mc.world.getEntityById(botId);
    }

    public static void onState(int id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        botId = id;
        missing = 0;
        if (id < 0 && mc.player != null) mc.setCameraEntity(mc.player);
    }

    public static void clear() {
        botId = -1;
    }

    /** Called after the keyboard is read each tick: keep the controls for the bot, and leave your own body still. */
    public static void capture(Input in) {
        if (!active()) return;
        forward = in.movementForward;
        sideways = in.movementSideways;
        jump = in.jumping;
        sneak = in.sneaking;
        in.movementForward = 0;
        in.movementSideways = 0;
        in.jumping = false;
        in.sneaking = false;
        in.pressingForward = in.pressingBack = in.pressingLeft = in.pressingRight = false;
    }

    public static void attack() {
        if (ClientPlayNetworking.canSend(RobotNet.PilotActionPayload.ID)) ClientPlayNetworking.send(new RobotNet.PilotActionPayload(0));
    }

    public static void tick(MinecraftClient mc) {
        if (!active()) return;
        if (mc.player == null || mc.world == null || !mc.player.isAlive()) {
            botId = -1;
            return;
        }
        Entity e = bot();
        if (e == null || e.isRemoved()) {
            // it may not have arrived yet; give up after two seconds
            if (++missing > 40) {
                onState(-1);
                ClientPlayNetworking.send(new RobotNet.MachineKeyPayload(false, -1));
            }
            return;
        }
        missing = 0;
        if (mc.getCameraEntity() != e) mc.setCameraEntity(e);
        int flags = (jump ? 1 : 0) | (sneak ? 2 : 0) | (mc.options.sprintKey.isPressed() ? 4 : 0);
        ClientPlayNetworking.send(new RobotNet.PilotInputPayload(forward, sideways, flags, mc.player.getYaw(), mc.player.getPitch()));
    }

    /** The view's rotation follows your mouse straight away (the bot catches up a moment later). */
    public static float yaw(Entity focused, float tickDelta, float fallback) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return active() && focused == bot() && mc.player != null ? mc.player.getYaw(tickDelta) : fallback;
    }

    public static float pitch(Entity focused, float tickDelta, float fallback) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return active() && focused == bot() && mc.player != null ? mc.player.getPitch(tickDelta) : fallback;
    }

    /** The pilot's readout: which bot, its health and damaged parts, and how to disconnect. */
    public static void hud(DrawContext ctx, RenderTickCounter counter) {
        if (!active()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(bot() instanceof CometBotEntity b) || mc.options.hudHidden) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        // a faint scanline frame
        for (int y = 0; y < h; y += 4) ctx.fill(0, y, w, y + 1, 0x0C40E0FF);
        ctx.fill(0, 0, w, 2, 0x8040E0FF);
        ctx.fill(0, h - 2, w, h, 0x8040E0FF);
        var tr = mc.textRenderer;
        ctx.drawTextWithShadow(tr, Text.translatable("hud.chaossuper.pilot", b.getDisplayName()).formatted(Formatting.AQUA), 6, 6, 0xFFFFFF);
        ctx.drawTextWithShadow(tr, Text.translatable("hud.chaossuper.pilot.health", Math.round(b.getHealth()), Math.round(b.getMaxHealth())), 6, 18, 0xFFFFFF);
        MachineClient.drawLimbs(ctx, b.robotDesign(), 6, 32);
        Text key = MachineClient.keyName();
        ctx.drawTextWithShadow(tr, Text.translatable("hud.chaossuper.pilot.leave", key).formatted(Formatting.GRAY), 6, 32 + 7 * 10 + 4, 0xFFFFFF);
        RobotDesign d = b.robotDesign();
        if (d.working(RobotDesign.ARMS, "blaster") > 0) {
            ctx.drawCenteredTextWithShadow(tr, Text.literal("[ + ]"), w / 2, h / 2 - 4, 0x80FF4040);
        }
    }
}
