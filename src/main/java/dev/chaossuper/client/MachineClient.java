package dev.chaossuper.client;

import dev.chaossuper.movie.Movie;
import dev.chaossuper.robot.CometBotEntity;
import dev.chaossuper.robot.RobotDesign;
import dev.chaossuper.robot.RobotNet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Players in robot bodies, on the client: who is a machine, drawing them as their robot (a stand-in bot that copies
 * the player's movement), the Machine key, and the parts readout.
 */
public final class MachineClient {
    private MachineClient() {}

    public static KeyBinding key;

    private static final Map<UUID, RobotDesign> BODIES = new HashMap<>();
    private static final Map<UUID, CometBotEntity> STAND_INS = new HashMap<>();

    public static void receive(RobotNet.MachinePayload p) {
        if (p.design().isEmpty()) {
            BODIES.remove(p.player());
            STAND_INS.remove(p.player());
        } else {
            BODIES.put(p.player(), RobotDesign.fromNbt(p.design()));
        }
    }

    public static void clear() {
        BODIES.clear();
        STAND_INS.clear();
    }

    public static RobotDesign self() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player == null ? null : BODIES.get(mc.player.getUuid());
    }

    /** For the Robot Workshop: your own body's design, if you're a machine. */
    public static NbtCompound selfNbt() {
        RobotDesign d = self();
        return d == null ? null : d.toNbt();
    }

    public static Text keyName() {
        return key == null ? Text.literal("G") : key.getBoundKeyLocalizedText();
    }

    // ------------------------------------------------------------------ drawing a player as their robot

    private static CometBotEntity standIn(AbstractClientPlayerEntity player, RobotDesign d) {
        MinecraftClient mc = MinecraftClient.getInstance();
        CometBotEntity bot = STAND_INS.get(player.getUuid());
        if (bot == null || bot.getWorld() != mc.world) {
            bot = Movie.COMET_BOT.create(mc.world);
            if (bot == null) return null;
            STAND_INS.put(player.getUuid(), bot);
        }
        if (!d.equals(bot.robotDesign()) || !java.util.Arrays.equals(d.wear, bot.robotDesign().wear)) bot.setDesign(d.copy());
        return bot;
    }

    /** Draws the player as their robot body instead. Returns false (draw normally) if they aren't a machine. */
    public static boolean render(AbstractClientPlayerEntity player, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        RobotDesign d = BODIES.get(player.getUuid());
        if (d == null) return false;
        CometBotEntity bot = standIn(player, d);
        if (bot == null) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        bot.setPosition(player.getPos());
        bot.age = player.age;
        bot.setYaw(player.getYaw());
        bot.prevYaw = player.prevYaw;
        bot.setPitch(player.getPitch());
        bot.prevPitch = player.prevPitch;
        bot.bodyYaw = player.bodyYaw;
        bot.prevBodyYaw = player.prevBodyYaw;
        bot.headYaw = player.headYaw;
        bot.prevHeadYaw = player.prevHeadYaw;
        bot.handSwingProgress = player.handSwingProgress;
        bot.lastHandSwingProgress = player.lastHandSwingProgress;
        bot.handSwinging = player.handSwinging;
        bot.hurtTime = player.hurtTime;
        bot.deathTime = player.deathTime;
        bot.setOnGround(player.isOnGround());
        bot.setSneaking(player.isSneaking());
        bot.setInvisible(player.isInvisible());
        bot.setClientFlying(player.getAbilities().flying || player.isFallFlying()
            || !player.isOnGround() && ClientState.form(player.getId()) != null && ClientState.form(player.getId()).active());
        if (player != mc.player) {
            bot.setCustomName(player.getDisplayName());
            bot.setCustomNameVisible(!player.isSneaking());
        } else {
            bot.setCustomName(null);
        }
        var renderer = mc.getEntityRenderDispatcher().getRenderer(bot);
        renderer.render(bot, yaw, tickDelta, m, vcp, light);
        return true;
    }

    /** Walking animation: the stand-ins step along with their players. */
    private static void tickStandIns(MinecraftClient mc) {
        if (mc.world == null) return;
        for (Map.Entry<UUID, CometBotEntity> e : STAND_INS.entrySet()) {
            var player = mc.world.getPlayerByUuid(e.getKey());
            if (player != null) e.getValue().limbAnimator.updateLimbs(player.limbAnimator.getSpeed(), 1f);
        }
    }

    // ------------------------------------------------------------------ the Machine key

    public static void tick(MinecraftClient mc) {
        tickStandIns(mc);
        if (key == null) return;
        while (key.wasPressed()) {
            if (mc.player == null || !ClientPlayNetworking.canSend(RobotNet.MachineKeyPayload.ID)) continue;
            if (PilotClient.active()) {
                ClientPlayNetworking.send(new RobotNet.MachineKeyPayload(false, -1));
                continue;
            }
            ClientPlayNetworking.send(new RobotNet.MachineKeyPayload(mc.player.isSneaking(), lookedAtBot(mc)));
        }
    }

    /** The bot you're looking at, up to 64 blocks away (not through walls), or -1. */
    private static int lookedAtBot(MinecraftClient mc) {
        if (mc.crosshairTarget instanceof EntityHitResult eh && eh.getEntity() instanceof CometBotEntity b) return b.getId();
        Entity me = mc.player;
        Vec3d eye = me.getEyePos(), end = eye.add(me.getRotationVec(1f).multiply(64));
        HitResult block = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, me));
        if (block.getType() != HitResult.Type.MISS) end = block.getPos();
        EntityHitResult hit = ProjectileUtil.raycast(me, eye, end, new Box(eye, end).expand(1), e -> e instanceof CometBotEntity && e.isAlive(),
            eye.squaredDistanceTo(end));
        return hit == null ? -1 : hit.getEntity().getId();
    }

    // ------------------------------------------------------------------ the parts readout

    private static final int[] ORDER = {RobotDesign.HEAD, RobotDesign.ARMS, RobotDesign.LEFT_ARM, RobotDesign.LEGS, RobotDesign.LEFT_LEG,
        RobotDesign.BACK, RobotDesign.CORE};

    /** A list of the body's parts with their condition. */
    public static void drawLimbs(DrawContext ctx, RobotDesign d, int x, int y) {
        var tr = MinecraftClient.getInstance().textRenderer;
        for (int i = 0; i < ORDER.length; i++) {
            int s = ORDER[i], w = d.wear[s];
            int col = w >= 100 ? 0xE03030 : w >= 60 ? 0xF08A24 : w > 0 ? 0xE8D040 : 0x60E070;
            Text state = w >= 100 ? Text.translatable("tooltip.chaossuper.limb.broken") : Text.literal((100 - w) + "%");
            ctx.drawTextWithShadow(tr, Text.translatable("slot.chaossuper." + RobotDesign.SLOTS[s]).append(": ").formatted(Formatting.GRAY), x, y + i * 10, 0xFFFFFF);
            ctx.drawTextWithShadow(tr, state, x + 62, y + i * 10, col);
        }
    }

    /** While you're a machine, your parts' condition sits in the corner (only once something's damaged). */
    public static void hud(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (PilotClient.active() || mc.options.hudHidden || mc.currentScreen != null) return;
        RobotDesign d = self();
        if (d == null || d.totalWear() == 0) return;
        drawLimbs(ctx, d, 4, ctx.getScaledWindowHeight() - 7 * 10 - 40);
    }
}
