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
    private static final java.util.Set<UUID> PROJECTIONS = new java.util.HashSet<>();
    private static RobotNet.SignalPayload signal;

    public static void receive(RobotNet.MachinePayload p) {
        if (p.design().isEmpty()) {
            BODIES.remove(p.player());
            BOOSTED.remove(p.player());
            STAND_INS.remove(p.player());
            PROJECTIONS.remove(p.player());
        } else {
            BODIES.put(p.player(), RobotDesign.fromNbt(p.design()));
            if (p.design().getBoolean("Booster")) BOOSTED.add(p.player());
            else BOOSTED.remove(p.player());
            if (p.design().getBoolean("Projection")) PROJECTIONS.add(p.player());
            else PROJECTIONS.remove(p.player());
        }
    }

    /** Machines with a Booster Mod: they move (and look) like a Speedy, whatever their personality. */
    private static final java.util.Set<java.util.UUID> BOOSTED = new java.util.HashSet<>();

    /** A machine with an engine fitted (it can fly Super-style while the engine burns). */
    public static boolean engined(java.util.UUID id) {
        var d = BODIES.get(id);
        return d != null && !PROJECTIONS.contains(id) && !"battery".equals(d.engine);
    }

    public static boolean boosted(java.util.UUID id) {
        return BOOSTED.contains(id) && !PROJECTIONS.contains(id);
    }

    public static void clear() {
        BOOSTED.clear();
        BODIES.clear();
        STAND_INS.clear();
        PROJECTIONS.clear();
        signal = null;
    }

    /** Your robot body, or null (human, or a projection). */
    public static RobotDesign self() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player == null || PROJECTIONS.contains(mc.player.getUuid()) ? null : BODIES.get(mc.player.getUuid());
    }

    public static boolean selfProjection() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && PROJECTIONS.contains(mc.player.getUuid());
    }

    public static void onSignal(RobotNet.SignalPayload p) {
        signal = p;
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

    /** A robot model posed for a player this frame, with the renderer and stand-in bot that go with it. */
    public record Posed(RobotRenderer<CometBotEntity> renderer, RobotModel<CometBotEntity> model, CometBotEntity bot) {}

    /** A player in a robot body that wears a Minecraft skin: drawn as a normal player with that skin. */
    public static net.minecraft.util.Identifier skinTexture(AbstractClientPlayerEntity player) {
        RobotDesign d = BODIES.get(player.getUuid());
        return d == null ? null : RobotRenderer.skinTexture(d);
    }

    /** Whether the player's own skin should be hidden (they're drawn as a robot). */
    public static boolean hidesSkin(AbstractClientPlayerEntity player) {
        RobotDesign d = BODIES.get(player.getUuid());
        return d != null && RobotRenderer.skinTexture(d) == null;
    }

    /**
     * Poses the robot model for a player, copying the player model's pose (null if they aren't drawn as a robot).
     */
    @SuppressWarnings("unchecked")
    public static Posed posed(AbstractClientPlayerEntity player, net.minecraft.client.render.entity.model.BipedEntityModel<?> pm,
                              float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
        RobotDesign d = BODIES.get(player.getUuid());
        if (d == null || RobotRenderer.skinTexture(d) != null) return null;
        CometBotEntity bot = standIn(player, d);
        if (bot == null) return null;
        boolean holo = PROJECTIONS.contains(player.getUuid());
        if (holo != bot.isHologram()) bot.setHologram(holo);
        bot.age = player.age;
        if (!(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(bot) instanceof RobotRenderer<?> r)) return null;
        RobotRenderer<CometBotEntity> rr = (RobotRenderer<CometBotEntity>) r;
        RobotModel<CometBotEntity> rm = rr.getModel();
        rm.setAngles(bot, limbAngle, limbDistance, animationProgress, headYaw, headPitch);
        rm.copyBipedPose(pm);
        return new Posed(rr, rm, bot);
    }

    // ------------------------------------------------------------------ the Machine key

    public static KeyBinding menuKey, boostKey, timelineKey;

    public static void tick(MinecraftClient mc) {
        if (timelineKey != null) while (timelineKey.wasPressed()) if (mc.player != null && mc.currentScreen == null) mc.setScreen(new TimelineScreen(null));
        if (boostKey != null) while (boostKey.wasPressed()) {
            if (mc.player != null && mc.currentScreen == null && ClientPlayNetworking.canSend(dev.chaossuper.robot.Mods.BoostPayload.ID)) {
                ClientPlayNetworking.send(new dev.chaossuper.robot.Mods.BoostPayload(mc.player.isSneaking()));
            }
        }
        if (menuKey != null) while (menuKey.wasPressed()) if (mc.player != null && mc.currentScreen == null) BodiesScreen.request();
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
        Vec3d eye = me.getEyePos(), end = eye.add(dev.chaossuper.space.GravityLink.look(me, 1f).multiply(64));
        HitResult block = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, me));
        if (block.getType() != HitResult.Type.MISS) end = block.getPos();
        EntityHitResult hit = ProjectileUtil.raycast(me, eye, end, new Box(eye, end).expand(1), e -> e instanceof CometBotEntity && e.isAlive(),
            eye.squaredDistanceTo(end));
        return hit == null ? -1 : hit.getEntity().getId();
    }

    // ------------------------------------------------------------------ a projection's tether

    private static void projectionHud(DrawContext ctx, MinecraftClient mc) {
        var tr = mc.textRenderer;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        // a faint hologram tint at the edges
        ctx.fillGradient(0, 0, w, h / 6, 0x3040E0FF, 0x0040E0FF);
        ctx.fillGradient(0, h - h / 6, w, h, 0x0040E0FF, 0x3040E0FF);
        ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.chaossuper.projection").formatted(Formatting.AQUA), w / 2, 6, 0xFFFFFF);
        RobotNet.SignalPayload s = signal;
        if (s == null) return;
        if (s.away() == -2) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.chaossuper.projection.no_core").formatted(Formatting.YELLOW), w / 2, 18, 0xFFFFFF);
            return;
        }
        Text where = s.distance() < 0 ? Text.translatable("hud.chaossuper.projection.other_dim")
            : Text.translatable("hud.chaossuper.projection.distance", s.distance(), s.range());
        boolean out = s.distance() < 0 || s.distance() > s.range();
        ctx.drawCenteredTextWithShadow(tr, where.copy().formatted(out ? Formatting.GOLD : Formatting.GRAY), w / 2, 18, 0xFFFFFF);
        if (s.away() > 0) {
            int left = Math.max(0, (s.limit() - s.away()) / 20);
            String time = String.format("%d:%02d", left / 60, left % 60);
            Text t = out ? Text.translatable("hud.chaossuper.projection.fading", time) : Text.translatable("hud.chaossuper.projection.recovering", time);
            ctx.drawCenteredTextWithShadow(tr, t.copy().formatted(out ? Formatting.RED : Formatting.GREEN), w / 2, 30, 0xFFFFFF);
            // the signal bar
            int bw = 120, x = w / 2 - bw / 2, y = 42;
            float frac = 1f - s.away() / (float) Math.max(1, s.limit());
            ctx.fill(x, y, x + bw, y + 3, 0xA0202030);
            ctx.fill(x, y, x + (int) (bw * frac), y + 3, out ? 0xFFE04040 : 0xFF40E0A0);
        }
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
        if (selfProjection()) {
            projectionHud(ctx, mc);
            return;
        }
        RobotDesign d = self();
        if (d == null || d.totalWear() == 0) return;
        drawLimbs(ctx, d, 4, ctx.getScaledWindowHeight() - 7 * 10 - 40);
    }
}
