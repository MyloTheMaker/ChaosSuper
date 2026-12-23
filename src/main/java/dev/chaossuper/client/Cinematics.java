package dev.chaossuper.client;

import dev.chaossuper.client.fx.SonicFx;
import dev.chaossuper.client.fx.Visuals;
import dev.chaossuper.hero.HeroMoments;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * The director. Big moments get real camera work: the camera leaves your head, frames the shot, and eases back when
 * it's done, with letterbox bars, flashes, shakes and title cards timed to the beats.
 * <ul>
 *   <li><b>Transformation</b>: the camera circles you low while the emeralds spin in, then snaps to a hero shot from
 *   the front as the power bursts out (flash, shake, burst lines, the title card).</li>
 *   <li><b>Superhero landing</b>: a low-angle shot looking up as you hit the ground, slowly pushing in.</li>
 *   <li><b>Team Finisher</b>: a slow sweeping orbit around the target as it all goes off.</li>
 *   <li><b>Sovereign Decree</b>: over your shoulder, then craning up high to look down on the ring of lightning.</li>
 *   <li><b>Giga Comet</b>: low on the ground, looking up at the giant as the camera pulls back.</li>
 *   <li><b>The Wardens</b>: a vertigo dolly-zoom as they step out of time. <b>Pruned</b>: a spinning drop from above.</li>
 * </ul>
 * Everyone nearby sees the poses that go with them (see {@link HeroPoses}). "Cinematic camera" in Menu > Effects turns
 * the camera work off (the cards and effects stay).
 */
public final class Cinematics {
    private Cinematics() {}

    private static final int TRANSFORM = 100;
    public static final int EMERALD = 101, SEVEN = 102, BOSS = 103, ARRIVAL = 104;
    private static Entity subject;

    /** Plays a cutscene shot (see {@link Cutscenes}): a camera shot plus its title card and a flash. */
    public static void play(int kind, float len, Vec3d at, Entity about, String t, String s, int c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        subject = about;
        start(kind, len, at, about == null);
        if (!t.isEmpty()) card(t, s, c);
        if (kind != ARRIVAL) flash(c);
    }

    public static boolean busy() {
        return shot >= 0;
    }

    // the title card
    private static String title = "", sub = "";
    private static int color = 0xFFFFFF;
    private static long cardAt = -100000;
    private static final long CARD_MS = 3000;

    // the current shot
    private static int shot = -1;
    private static long shotAt;
    private static float shotLen, baseYaw;
    private static Vec3d focus = Vec3d.ZERO;
    private static boolean followActor;
    private static long revealAt = -1;
    private static Perspective before;

    // beats
    private static long flashAt = -100000, burstAt = -100000;
    private static int flashColor = 0xFFFFFF;
    private static boolean wasTransforming;

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(HeroMoments.CinePayload.ID, (p, ctx) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null) return;
            Entity actor = mc.world.getEntityById(p.actor());
            HeroPoses.start(p.actor(), p.kind());
            if (actor != mc.player) return;
            Vec3d at = new Vec3d(p.x(), p.y(), p.z());
            switch (p.kind()) {
                case HeroMoments.LANDING -> {
                    flash(0xFFFFFF);
                    Visuals.impact(0xFFFFFF);
                    SonicFx.shake(1.4f);
                    start(HeroMoments.LANDING, 1.25f, mc.player.getPos(), true);
                }
                case HeroMoments.FINISHER -> {
                    start(HeroMoments.FINISHER, 2.2f, at, false);
                    card(p.title(), p.sub(), p.color());
                }
                case HeroMoments.DECREE -> {
                    start(HeroMoments.DECREE, 2.0f, mc.player.getPos(), true);
                    card(p.title(), p.sub(), p.color());
                }
                case HeroMoments.MERGE -> {
                    start(HeroMoments.MERGE, 2.6f, at, false);
                    card(p.title(), p.sub(), p.color());
                    flash(p.color());
                }
                case HeroMoments.PRUNED, HeroMoments.WARDENS -> {
                    start(p.kind(), p.kind() == HeroMoments.WARDENS ? 2.2f : 1.8f, mc.player.getPos(), true);
                    card(p.title(), p.sub(), p.color());
                }
                default -> card(p.title(), p.sub(), p.color());
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(Cinematics::tick);
        HudRenderCallback.EVENT.register(Cinematics::hud);
    }

    public static void card(String t, String s, int c) {
        title = t;
        sub = s;
        color = ClientConfig.v.cardColorMode == 1 ? 0xFFFFFF : ClientConfig.v.cardColorMode == 2 ? ClientConfig.v.cardColor : c;
        cardAt = System.currentTimeMillis();
    }

    private static void flash(int c) {
        flashAt = System.currentTimeMillis();
        flashColor = c;
    }

    private static void start(int kind, float len, Vec3d at, boolean actor) {
        MinecraftClient mc = MinecraftClient.getInstance();
        shot = kind;
        shotAt = System.currentTimeMillis();
        shotLen = kind == TRANSFORM ? len : len * ClientConfig.v.shotScale;
        focus = at;
        followActor = actor;
        baseYaw = mc.player.bodyYaw;
        revealAt = -1;
        if (ClientConfig.v.cinematicCamera && mc.options.getPerspective().isFirstPerson() && before == null) {
            before = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
    }

    private static void end() {
        shot = -1;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (before != null) {
            mc.options.setPerspective(before);
            before = null;
        }
    }

    private static float secs() {
        return (System.currentTimeMillis() - shotAt) / 1000f;
    }

    // ------------------------------------------------------------------ ticking

    private static void tick(MinecraftClient mc) {
        if (mc.player == null) {
            if (shot >= 0) end();
            return;
        }
        HeroPoses.tick(mc);
        ClientState.FormInfo f = ClientState.local();
        boolean tr = f != null && f.transforming();
        if (tr && !wasTransforming) start(TRANSFORM, 30f, mc.player.getPos(), true);
        if (wasTransforming && !tr) {
            if (f != null && f.active()) reveal(mc, f);
            else if (shot == TRANSFORM) end();
        }
        wasTransforming = tr;
        if (shot >= 0 && secs() > shotLen) end();
    }

    /** The power bursts out: hero shot, flash, shake, burst lines, the card. */
    private static void reveal(MinecraftClient mc, ClientState.FormInfo f) {
        String custom = StyleClient.of(mc.player).formName();
        String name = custom != null && !custom.isBlank() ? custom : f.merged()
            ? FormWheelScreen.label(f.form()) + " + " + FormWheelScreen.label(f.form2()) : FormWheelScreen.label(f.form()) + " Super";
        if (f.form() == dev.chaossuper.power.SuperForms.OMEGA || f.form() == dev.chaossuper.power.SuperForms.DARKSPINE
            || f.form() == dev.chaossuper.power.SuperForms.NEO) name = FormWheelScreen.label(f.form());
        int c = SuperAuraFeature.formColor(f, mc.player.age);
        card(name.toUpperCase(), mc.player.getName().getString(), c);
        flash(c);
        burstAt = System.currentTimeMillis();
        Visuals.impact(c);
        SonicFx.shake(1.6f);
        HeroPoses.start(mc.player.getId(), HeroPoses.POWER_UP);
        if (shot == TRANSFORM) {
            revealAt = System.currentTimeMillis();
            shotLen = secs() + 2.4f;
        }
    }

    // ------------------------------------------------------------------ the camera

    private static float ease(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** How much of the shot to show right now (eases in and out). */
    private static float weight() {
        if (shot < 0 || !ClientConfig.v.cinematicCamera) return 0;
        float t = secs();
        float in = shot == HeroMoments.LANDING ? 0.08f : 0.35f;
        return ease(t / in) * ease((shotLen - t) / 0.45f);
    }

    /** Narrower or wider than normal during a shot (the Wardens' dolly-zoom). */
    public static float fovMul() {
        if (shot != HeroMoments.WARDENS || !ClientConfig.v.cinematicCamera) return 1f;
        float k = ease(secs() / 1.6f);
        return MathHelper.lerp(weight(), 1f, MathHelper.lerp(k, 1.25f, 0.5f));
    }

    /**
     * Where the camera goes: {yaw, pitch, x, y, z}, blended from the normal camera {@code (yaw0, pitch0, from)}.
     * Null when there's no shot.
     */
    public static double[] camera(Entity focused, float delta, float yaw0, float pitch0, Vec3d from) {
        float w = weight();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (w <= 0.001f || focused != mc.player) return null;
        float t = secs();
        Vec3d c = followActor ? focused.getLerpedPos(delta) : focus;
        double fyaw = Math.toRadians(baseYaw);
        Vec3d front = new Vec3d(-Math.sin(fyaw), 0, Math.cos(fyaw));
        Vec3d cam, look;
        switch (shot) {
            case TRANSFORM -> {
                if (revealAt < 0) { // circling, low, while the emeralds spin in
                    float k = ease(t / 3f);
                    double a = fyaw + Math.PI * 0.15 + k * Math.PI * 1.25 + t * 0.15;
                    double r = MathHelper.lerp(k, 4.8, 3.0), h = MathHelper.lerp(k, 0.15, 1.3);
                    cam = c.add(-Math.sin(a) * r, h, Math.cos(a) * r);
                    look = c.add(0, 1.0, 0);
                } else { // the hero shot: low and in front, a punch back then a slow push in
                    float r0 = (System.currentTimeMillis() - revealAt) / 1000f;
                    double r = r0 < 0.15 ? MathHelper.lerp(r0 / 0.15, 2.0, 3.6) : MathHelper.lerp(ease((r0 - 0.15f) / 2f), 3.6, 2.9);
                    Vec3d side = new Vec3d(front.z, 0, -front.x);
                    cam = c.add(front.multiply(r)).add(side.multiply(0.6)).add(0, 0.35, 0);
                    look = c.add(0, 1.35, 0);
                }
            }
            case HeroMoments.LANDING -> {
                Vec3d dir = rotate(front, 0.6);
                double r = MathHelper.lerp(ease(t / 1.2f), 3.6, 2.7);
                cam = c.add(dir.multiply(r)).add(0, 0.25, 0);
                look = c.add(0, 1.0, 0);
            }
            case HeroMoments.FINISHER -> {
                Vec3d me = focused.getLerpedPos(delta).subtract(c);
                double a0 = Math.atan2(me.z, me.x) + Math.PI / 2, a = a0 + ease(t / shotLen) * Math.PI * 0.85;
                cam = c.add(Math.cos(a) * 6.5, MathHelper.lerp(ease(t / shotLen), 2.6, 1.0), Math.sin(a) * 6.5);
                look = c.add(0, 1.0, 0);
            }
            case HeroMoments.DECREE -> {
                float k = ease((t - 0.2f) / 1.4f);
                Vec3d start = c.subtract(front.multiply(2.4)).add(rotate(front, Math.PI / 2).multiply(0.8)).add(0, 1.9, 0);
                Vec3d high = c.subtract(front.multiply(4)).add(0, 10, 0);
                cam = start.lerp(high, k);
                look = c.add(front.multiply(1 - k)).add(0, MathHelper.lerp(k, 1.4, 0), 0);
            }
            case HeroMoments.MERGE -> {
                Vec3d away = focused.getLerpedPos(delta).subtract(c);
                away = away.horizontalLengthSquared() < 0.01 ? front : new Vec3d(away.x, 0, away.z).normalize();
                double r = MathHelper.lerp(ease(t / shotLen), 5, 10);
                cam = c.add(away.multiply(r)).add(0, 0.3, 0);
                look = c.add(0, 2.8, 0);
            }
            case HeroMoments.WARDENS -> { // the dolly-zoom: the camera pulls back as the lens tightens
                double r = MathHelper.lerp(ease(t / 1.6f), 2.2, 7.5);
                cam = c.add(front.multiply(r)).add(0, 1.6, 0);
                look = c.add(0, 1.5, 0);
            }
            case HeroMoments.PRUNED -> {
                double a = t * 4.0, h = MathHelper.lerp(ease(t / shotLen), 10, 3);
                cam = c.add(Math.cos(a) * 1.5, h, Math.sin(a) * 1.5);
                look = c;
            }
            case EMERALD -> { // a close orbit, the gem held up
                double a = fyaw + Math.PI * 0.8 + ease(t / shotLen) * Math.PI * 0.9;
                cam = c.add(-Math.sin(a) * 2.3, 1.5 + 0.3 * MathHelper.sin(t * 2), Math.cos(a) * 2.3);
                look = c.add(0, 1.3, 0);
            }
            case SEVEN -> { // a slow rising orbit while all seven circle you
                float k = ease(t / shotLen);
                double a = fyaw + Math.PI + k * Math.PI * 2.2;
                double r = MathHelper.lerp(k, 2.5, 5.5);
                cam = c.add(-Math.sin(a) * r, MathHelper.lerp(k, 0.4, 3.8), Math.cos(a) * r);
                look = c.add(0, 1.2, 0);
            }
            case BOSS -> { // from beside you, a dolly toward the boss, looking up at it
                Entity b = subject != null && subject.isAlive() ? subject : null;
                Vec3d bp = b != null ? b.getLerpedPos(delta) : focus;
                double bh = b != null ? b.getHeight() : 2;
                Vec3d me = focused.getLerpedPos(delta);
                Vec3d toB = bp.subtract(me);
                Vec3d flat = new Vec3d(toB.x, 0, toB.z);
                flat = flat.lengthSquared() < 1e-3 ? front : flat.normalize();
                Vec3d side = new Vec3d(flat.z, 0, -flat.x);
                float k = ease(t / shotLen);
                Vec3d start = me.add(side.multiply(1.6)).add(flat.multiply(-1.5)).add(0, 1.2, 0);
                Vec3d end = me.lerp(bp, 0.55).add(side.multiply(2.2)).add(0, 0.4, 0);
                cam = start.lerp(end, k);
                look = bp.add(0, bh * 0.6, 0);
            }
            case ARRIVAL -> { // an establishing shot: high above, swooping down to you
                float k = ease(t / shotLen);
                Vec3d high = c.subtract(front.multiply(22)).add(0, 28, 0);
                Vec3d low = c.subtract(front.multiply(4)).add(0, 2.4, 0);
                cam = high.lerp(low, k);
                look = c.add(front.multiply(MathHelper.lerp(k, 12, 0))).add(0, 1, 0);
            }
            default -> { return null; }
        }
        // don't put the camera inside a wall
        var hit = mc.world.raycast(new RaycastContext(look, cam, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, focused));
        if (hit.getType() != HitResult.Type.MISS) cam = hit.getPos().add(look.subtract(cam).normalize().multiply(0.25));
        Vec3d d = look.subtract(cam);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        Vec3d pos = from.lerp(cam, w);
        return new double[]{yaw0 + MathHelper.wrapDegrees(yaw - yaw0) * w, MathHelper.lerp(w, pitch0, pitch), pos.x, pos.y, pos.z};
    }

    private static Vec3d rotate(Vec3d v, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3d(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    // ------------------------------------------------------------------ the screen

    private static void hud(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        long now = System.currentTimeMillis();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        // letterbox: for the whole shot, or just the card
        long t = now - cardAt;
        float cardBars = t >= 0 && t <= CARD_MS ? Math.min(ease(t / 300f), ease((CARD_MS - t) / 400f)) : 0;
        float bars = Math.max(cardBars, shot >= 0 ? ease(secs() / 0.3f) * ease((shotLen - secs()) / 0.45f) : 0);
        if (bars > 0) {
            int bar = (int) (h * 0.12f * bars * ClientConfig.v.letterboxScale);
            ctx.fill(0, 0, w, bar, 0xFF000000);
            ctx.fill(0, h - bar, w, h, 0xFF000000);
            // a soft vignette in the shot
            for (int i = 0; i < 24; i++) {
                int a = (int) (bars * 70 * (1 - i / 24f));
                ctx.fill(0, bar + i, w, bar + i + 1, a << 24);
                ctx.fill(0, h - bar - i - 1, w, h - bar - i, a << 24);
            }
        }
        float fl = 1 - (now - flashAt) / 450f;
        if (fl > 0) ctx.fill(0, 0, w, h, (int) (fl * fl * 200) << 24 | flashColor & 0xFFFFFF);
        // burst lines from the centre at the reveal
        float bt = (now - burstAt) / 600f;
        if (bt >= 0 && bt < 1) {
            var rnd = new java.util.Random(burstAt);
            int cx = w / 2, cy = h / 2;
            int col = (int) ((1 - bt) * 220) << 24 | 0xFFFFFF;
            for (int k = 0; k < 40; k++) {
                double a = rnd.nextDouble() * Math.PI * 2, r0 = 30 + bt * 220 + rnd.nextDouble() * 40, len = 40 + rnd.nextDouble() * 80;
                for (double r = r0; r < r0 + len; r += 2) {
                    int x = cx + (int) (Math.cos(a) * r), y = cy + (int) (Math.sin(a) * r);
                    ctx.fill(x, y, x + 2, y + 2, col);
                }
            }
        }
        if (t < 0 || t > CARD_MS || title.isEmpty()) return;
        float out = MathHelper.clamp((CARD_MS - t) / 400f, 0, 1);
        float a = MathHelper.clamp((t - 120) / 250f, 0, 1) * out;
        if (a <= 0.02f) return;
        int alpha = (int) (a * 255) << 24;
        // the title slams in big, then settles and drifts
        float slam = 1 + 1.6f * (1 - ease((t - 120) / 220f));
        float scale = (2.6f + 0.2f * (t / (float) CARD_MS)) * slam * ClientConfig.v.cardScale;
        int ty = (int) (h * 0.36f);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(w / 2f, ty, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, Text.literal(title), 0, -4, alpha | (color & 0xFFFFFF));
        ctx.getMatrices().pop();
        int half = (int) (w * 0.2f * ease((t - 250) / 400f) * out);
        ctx.fill(w / 2 - half, ty + 14, w / 2 + half, ty + 15, alpha | (color & 0xFFFFFF));
        // the subtitle types itself out
        if (!sub.isEmpty()) {
            int n = (int) MathHelper.clamp((t - 400) / 35f, 0, sub.length());
            ctx.drawCenteredTextWithShadow(mc.textRenderer, Text.literal(sub.substring(0, n)), w / 2, ty + 19, alpha | 0xDDDDDD);
        }
    }
}
