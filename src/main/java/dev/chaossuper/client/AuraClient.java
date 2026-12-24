package dev.chaossuper.client;

import dev.chaossuper.sonic.AuraFarm;
import dev.chaossuper.sonic.Style;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aura farming, client side: the key (U) starts it, sneak + U picks the aura. Strike your aura pose, the aura roars
 * up around you, the camera slowly orbits, letterbox bars come in, and your aura score ticks up (much faster while
 * people are looking at you). Move and it's over.
 */
public final class AuraClient {
    private AuraClient() {}

    public static final String[] STYLES = {"Golden", "Shadow", "Thunder", "Inferno", "Frost", "Chaos", "Divine", "Hurricane", "Emerald", "Sakura"};
    public static final int[] COLORS = {0xFFD23C, 0x8A1C2C, 0x5AE6FF, 0xFF6A1A, 0xA8E4FF, 0xB050FF, 0xFFFFF0, 0xDDEEFF, 0x3CFF78, 0xFFA8D8};

    public static KeyBinding key;
    public static boolean on;
    private static long startMs;
    private static Perspective before;
    /** entityId -> [style, startTick] for everyone farming that we can see (you included). */
    private static final Map<Integer, int[]> FARMERS = new HashMap<>();
    private static long total;
    private static int watchers, streak;
    private static float charge;
    private static final List<Object[]> POPUPS = new ArrayList<>(); // text, colour, time
    private static float bars;
    private static int ticks;

    public static void register() {
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.aura", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.chaossuper"));
        ClientPlayNetworking.registerGlobalReceiver(AuraFarm.AuraPayload.ID, (p, ctx) -> {
            if (p.on()) FARMERS.put(p.entityId(), new int[]{p.style(), ticks});
            else {
                FARMERS.remove(p.entityId());
                var me = MinecraftClient.getInstance().player;
                if (me != null && p.entityId() == me.getId() && on) end(false);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(AuraFarm.ScorePayload.ID, (p, ctx) -> {
            total = p.total();
            watchers = p.watchers();
            streak = p.streak();
            charge = p.charge();
            if (p.gain() != 0) POPUPS.add(new Object[]{(p.gain() > 0 ? "+" : "") + String.format("%,d", p.gain()) + " aura",
                p.gain() > 0 ? COLORS[ClientConfig.v.auraStyle % COLORS.length] : 0xFF3030, System.currentTimeMillis()});
            if (p.gain() < 0 && MinecraftClient.getInstance().player != null)
                MinecraftClient.getInstance().player.playSound(SoundEvents.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1f, 0.6f);
        });
        ClientTickEvents.END_CLIENT_TICK.register(AuraClient::tick);
        HudRenderCallback.EVENT.register((ctx, tc) -> hud(ctx));
    }

    public static boolean farming(Entity e) {
        return e != null && FARMERS.containsKey(e.getId());
    }

    private static void start() {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        on = true;
        startMs = System.currentTimeMillis();
        if (ClientConfig.v.auraCam) {
            before = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        pickPose();
        AnimPlayer.trigger("aura", true);
        ClientPlayNetworking.send(new AuraFarm.AuraPayload(0, true, ClientConfig.v.auraStyle));
        FARMERS.put(mc.player.getId(), new int[]{ClientConfig.v.auraStyle, ticks});
        if (ClientConfig.v.auraSound) mc.player.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
    }

    /** Uses the pose picked in Animation Slots, or else the one picked on the Aura screen. */
    private static void pickPose() {
        var me = MinecraftClient.getInstance().player;
        String picked = CustomAnims.PICKED.get("aura");
        CustomAnims.Clip c = picked == null ? null : CustomAnims.local("aura", picked);
        if (c == null || BuiltinAnims.NAMES.contains(c.name)) {
            List<CustomAnims.Clip> l = BuiltinAnims.all().get("aura");
            c = l.get(Math.floorMod(ClientConfig.v.auraPose, l.size()));
        }
        if (c.name.equals(picked)) return;
        CustomAnims.PICKED.put("aura", c.name);
        CustomAnims.REMOTE.computeIfAbsent(me.getId(), k -> new HashMap<>()).put("aura", c);
        ClientPlayNetworking.send(new Style.AnimPayload(0, "aura", c.toJson()));
    }

    static void end(boolean tell) {
        var mc = MinecraftClient.getInstance();
        on = false;
        AnimPlayer.release("aura");
        if (mc.player != null) FARMERS.remove(mc.player.getId());
        if (tell) ClientPlayNetworking.send(new AuraFarm.AuraPayload(0, false, 0));
        if (before != null) { mc.options.setPerspective(before); before = null; }
    }

    private static void tick(MinecraftClient mc) {
        ticks++;
        bars += ((on && ClientConfig.v.auraBars ? 1 : 0) - bars) * 0.12f;
        if (mc.world == null || mc.player == null) { FARMERS.clear(); on = false; return; }
        while (key.wasPressed()) {
            if (mc.currentScreen != null) continue;
            if (mc.player.isSneaking()) {
                ClientConfig.v.auraStyle = (ClientConfig.v.auraStyle + 1) % STYLES.length;
                ClientConfig.save();
                mc.player.sendMessage(Text.literal(STYLES[ClientConfig.v.auraStyle] + " aura").withColor(COLORS[ClientConfig.v.auraStyle]), true);
                if (on) {
                    ClientPlayNetworking.send(new AuraFarm.AuraPayload(0, true, ClientConfig.v.auraStyle));
                    FARMERS.put(mc.player.getId(), new int[]{ClientConfig.v.auraStyle, ticks});
                }
            } else if (on) end(true);
            else if (charge >= 20 && (mc.player.input.movementForward != 0 || mc.player.input.movementSideways != 0 || !mc.player.isOnGround())) {
                // moving or in the air: unleash it
                ClientPlayNetworking.send(new AuraFarm.ReleasePayload());
                AnimPlayer.ensure("emote5");
                AnimPlayer.trigger("emote5", false);
            } else start();
        }
        if (on && (mc.player.input.movementForward != 0 || mc.player.input.movementSideways != 0 || mc.player.input.jumping)) end(true);
        POPUPS.removeIf(o -> System.currentTimeMillis() - (long) o[2] > 1800);
        for (PlayerEntity p : mc.world.getPlayers()) {
            int[] st = FARMERS.get(p.getId());
            if (st != null && !(p == mc.player && mc.options.getPerspective().isFirstPerson() && !on)) particles(mc, p, st[0], ticks - st[1]);
        }
    }

    private static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), size);
    }

    private static ParticleEffect accent(int style) {
        return switch (style) {
            case 1 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 2 -> ParticleTypes.ELECTRIC_SPARK;
            case 3 -> ParticleTypes.FLAME;
            case 4 -> ParticleTypes.SNOWFLAKE;
            case 5 -> ParticleTypes.REVERSE_PORTAL;
            case 6 -> ParticleTypes.END_ROD;
            case 7 -> ParticleTypes.CLOUD;
            case 8 -> ParticleTypes.HAPPY_VILLAGER;
            case 9 -> ParticleTypes.CHERRY_LEAVES;
            default -> ParticleTypes.END_ROD;
        };
    }

    private static void particles(MinecraftClient mc, PlayerEntity p, int style, int age) {
        var w = mc.world;
        var r = p.getRandom();
        int col = COLORS[Math.floorMod(style, COLORS.length)];
        float ramp = Math.min(1f, age / 60f);
        double x = p.getX(), y = p.getY(), z = p.getZ();
        // the rising column
        int n = 2 + (int) (4 * ramp) + (p == mc.player ? AuraFarm.rank(total) : 0);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 0.3 + r.nextDouble() * 0.5;
            w.addParticle(dust(col, 0.8f + r.nextFloat() * 0.8f), x + Math.cos(a) * d, y + r.nextDouble() * 0.4, z + Math.sin(a) * d, 0, 0.15 + r.nextDouble() * 0.2, 0);
        }
        if (style == 1) w.addParticle(ParticleTypes.LARGE_SMOKE, x + r.nextGaussian() * 0.3, y + 0.2, z + r.nextGaussian() * 0.3, 0, 0.08, 0);
        // twin spirals
        for (int k = 0; k < 2; k++) {
            double a = age * 0.32 + k * Math.PI, h = (age * 0.06 + k * 1.1) % 2.4, rad = 0.9 - h * 0.15;
            w.addParticle(accent(style), x + Math.cos(a) * rad, y + h, z + Math.sin(a) * rad, 0, style == 7 ? 0.02 : 0.01, 0);
        }
        // sparks flicking off
        if (r.nextFloat() < 0.4f * ramp)
            w.addParticle(accent(style), x + r.nextGaussian() * 0.4, y + 1 + r.nextGaussian() * 0.4, z + r.nextGaussian() * 0.4, r.nextGaussian() * 0.08, 0.1, r.nextGaussian() * 0.08);
        // the pulse: a shockwave ring, chips off the ground, a heartbeat
        if (age % 50 == 25) {
            var below = w.getBlockState(p.getBlockPos().down());
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI * 2 / 28;
                w.addParticle(dust(col, 1.6f), x + Math.cos(a) * 0.6, y + 0.1, z + Math.sin(a) * 0.6, Math.cos(a) * 0.35, 0.02, Math.sin(a) * 0.35);
                if (!below.isAir() && i % 3 == 0)
                    w.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, below), x + Math.cos(a) * 1.2, y + 0.1, z + Math.sin(a) * 1.2, 0, 0.3, 0);
            }
            if (ClientConfig.v.auraSound && p.squaredDistanceTo(mc.player) < 40 * 40)
                w.playSound(x, y, z, SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 0.9f, 0.55f, false);
        }
    }

    /** The slow orbit around you while farming, eased in. null = leave the camera alone. */
    public static double[] camera(Entity focused, float td) {
        var mc = MinecraftClient.getInstance();
        if (!on || !ClientConfig.v.auraCam || focused != mc.player || mc.options.getPerspective() != Perspective.THIRD_PERSON_BACK) return null;
        float t = (System.currentTimeMillis() - startMs) / 1000f;
        float in = MathHelper.clamp(t / 1.5f, 0, 1);
        in = in * in * (3 - 2 * in);
        Vec3d c = focused.getLerpedPos(td).add(0, 1.15, 0);
        double ang = Math.toRadians(focused.getBodyYaw() + 150 + t * 9);
        double rad = MathHelper.lerp(in, 2.2, 4.6), hgt = MathHelper.lerp(in, 0.5, -0.45 + 0.25 * Math.sin(t * 0.6));
        Vec3d cam = c.add(-Math.sin(ang) * rad, hgt, Math.cos(ang) * rad);
        Vec3d d = c.subtract(cam);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        return new double[]{yaw, pitch, cam.x, cam.y, cam.z};
    }

    private static void sub0(DrawContext ctx, net.minecraft.client.font.TextRenderer tr, int w, int cy) {
        int r = AuraFarm.rank(total);
        ctx.drawCenteredTextWithShadow(tr, AuraFarm.RANKS[r].toUpperCase() + (r + 1 < AuraFarm.RANK_AT.length
            ? "  (next: " + String.format("%,d", AuraFarm.RANK_AT[r + 1]) + ")" : ""), w / 2, cy - 12, 0xDDDDDD);
    }

    private static void hud(DrawContext ctx) {
        var mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden && !on) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        if (bars > 0.01f) {
            int b = (int) (h * 0.11f * bars);
            ctx.fill(0, 0, w, b, 0xFF000000);
            ctx.fill(0, h - b, w, h, 0xFF000000);
            int a = (int) (90 * bars);
            ctx.fillGradient(0, b, w, b + 40, a << 24, 0);
            ctx.fillGradient(0, h - b - 40, w, h - b, 0, a << 24);
        }
        var tr = mc.textRenderer;
        int col = COLORS[ClientConfig.v.auraStyle % COLORS.length];
        if (ClientConfig.v.auraHud && charge > 0 && !mc.options.hudHidden) {
            // the charge bar, just above the hotbar
            int bw = 90, bx = w / 2 - bw / 2, by = h - 58;
            ctx.fill(bx - 1, by - 1, bx + bw + 1, by + 4, 0xA0000000);
            ctx.fill(bx, by, bx + (int) (bw * charge / 100f), by + 3, 0xFF000000 | col);
            String lbl = "AURA " + Math.round(charge) + "%" + (charge >= 20 && !on ? "  \u2022  U while moving: RELEASE" : "");
            ctx.drawCenteredTextWithShadow(tr, lbl, w / 2, by - 10, charge >= 20 ? col : 0xAAAAAA);
        }
        if (!ClientConfig.v.auraHud || (!on && POPUPS.isEmpty())) return;
        int cy = h - (int) (h * 0.11f * bars) - 58;
        if (on) {
            long el = System.currentTimeMillis() - startMs;
            if (el < 2500) {
                float a = el < 300 ? el / 300f : el > 1800 ? 1 - (el - 1800) / 700f : 1;
                String title = STYLES[ClientConfig.v.auraStyle % STYLES.length].toUpperCase() + " AURA";
                ctx.getMatrices().push();
                ctx.getMatrices().translate(w / 2f, h * 0.25f, 0);
                ctx.getMatrices().scale(3, 3, 1);
                ctx.drawCenteredTextWithShadow(tr, Text.literal(title).formatted(net.minecraft.util.Formatting.BOLD), 0, 0, col | (Math.max(8, (int) (a * 255)) << 24));
                ctx.getMatrices().pop();
            }
            ctx.getMatrices().push();
            ctx.getMatrices().translate(w / 2f, cy, 0);
            ctx.getMatrices().scale(2, 2, 1);
            ctx.drawCenteredTextWithShadow(tr, Text.literal("AURA " + String.format("%,d", total)).formatted(net.minecraft.util.Formatting.BOLD), 0, 0, col);
            ctx.getMatrices().pop();
            sub0(ctx, tr, w, cy);
            String sub = (watchers > 0 ? watchers + (watchers == 1 ? " person" : " people") + " watching  \u2022  " : "nobody's watching  \u2022  ") + streak + "s streak";
            ctx.drawCenteredTextWithShadow(tr, sub, w / 2, cy + 20, watchers > 0 ? 0xFFFFFF : 0x999999);
        }
        long now = System.currentTimeMillis();
        int i = 0;
        for (Object[] o : POPUPS) {
            float f = (now - (long) o[2]) / 1800f;
            int alpha = (int) (255 * (1 - f * f));
            ctx.drawCenteredTextWithShadow(tr, (String) o[0], w / 2 + 70 + (i++ % 3) * 6, cy - 10 - (int) (f * 40), (int) o[1] | (Math.max(8, alpha) << 24));
        }
    }
}
