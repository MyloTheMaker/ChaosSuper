package dev.chaossuper.client;

import dev.chaossuper.compat.Vivecraft;
import dev.chaossuper.gear.GrappleItem;
import dev.chaossuper.gear.WebLine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Swinging, client side, one line per hand. Pendulum physics: a line only ever pulls, so you fall, it catches you and
 * you arc through the bottom; steer with where you look. Lines snag on blocks in the way and unwrap again. Two lines
 * at once (one Swing Line in each hand) both hold you: hang between buildings, or swing off one while the other
 * catches. Let go to fling yourself up and forward; a quick tap zips you straight there; sneak reels in.
 * Buttons: holding one Swing Line, the use button fires it. Holding two, use = main hand, attack = off hand (swap in
 * the Swing Line settings, or bind the two "Swing line" keys yourself, e.g. to VR controller buttons). In VR each line
 * fires from and aims with its own controller.
 */
public final class SwingClient {
    private SwingClient() {}

    static final class Line {
        final int hand; // 0 main, 1 off
        final List<Vec3d> pts = new ArrayList<>();
        double length;
        int age, held;
        boolean down;
        Line(int hand) { this.hand = hand; }
        boolean on() { return !pts.isEmpty(); }
        Vec3d pivot() { return pts.get(pts.size() - 1); }
    }

    private static final Line[] LINES = {new Line(0), new Line(1)};
    /** (entityId * 2 + hand) -> points, for everyone else's lines. */
    private static final Map<Integer, List<Vec3d>> OTHERS = new HashMap<>();
    public static KeyBinding mainKey, offKey;

    public static void register() {
        mainKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.web_main", InputUtil.UNKNOWN_KEY.getCode(), "key.categories.chaossuper"));
        offKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.web_off", InputUtil.UNKNOWN_KEY.getCode(), "key.categories.chaossuper"));
        ClientPlayNetworking.registerGlobalReceiver(WebLine.WebPayload.ID, (p, ctx) -> {
            int k = p.entityId() * 2 + p.hand();
            if (p.on() && !p.points().isEmpty()) OTHERS.put(k, p.points());
            else OTHERS.remove(k);
        });
        ClientTickEvents.START_CLIENT_TICK.register(SwingClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(SwingClient::render);
    }

    private static boolean holds(PlayerEntity p, int hand) {
        return p != null && p.getStackInHand(hand == 0 ? Hand.MAIN_HAND : Hand.OFF_HAND).getItem() instanceof GrappleItem;
    }

    private static boolean dual(PlayerEntity p) {
        return holds(p, 0) && holds(p, 1);
    }

    /** Swing Lines take over the use button (and attack too, with one in each hand): no opening doors or mining by accident. */
    public static boolean blocksUse() {
        var p = MinecraftClient.getInstance().player;
        return holds(p, 0) || holds(p, 1);
    }

    public static boolean blocksAttack() {
        return dual(MinecraftClient.getInstance().player);
    }

    /** Is the button for this hand down? */
    private static boolean pressed(MinecraftClient mc, int hand) {
        if ((hand == 0 ? mainKey : offKey).isPressed()) return true;
        var p = mc.player;
        if (!holds(p, hand)) return false;
        if (!dual(p)) return mc.options.useKey.isPressed();
        boolean swap = ClientConfig.v.webSwapButtons;
        return (hand == 0) != swap ? mc.options.useKey.isPressed() : mc.options.attackKey.isPressed();
    }

    private static void tick(MinecraftClient mc) {
        PlayerEntity p = mc.player;
        if (p == null || mc.world == null) {
            for (Line l : LINES) { l.pts.clear(); l.down = false; }
            OTHERS.clear();
            return;
        }
        boolean any = false;
        for (Line l : LINES) {
            boolean now = mc.currentScreen == null && pressed(mc, l.hand);
            if (now && !l.down) start(p, l);
            else if (!now && l.down) stop(p, l);
            else if (now && !holds(p, l.hand)) stop(p, l);
            l.down = now;
            if (l.on()) { l.held++; any = true; }
        }
        if (any) physics(p);
    }

    private static BlockHitResult ray(PlayerEntity p, Vec3d from, Vec3d dir, double range) {
        HitResult h = p.getWorld().raycast(new RaycastContext(from, from.add(dir.multiply(range)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        return h instanceof BlockHitResult b && h.getType() == HitResult.Type.BLOCK ? b : null;
    }

    /** {from, direction} for a hand: the VR controller if in VR, else your eyes (and a slight lean to that hand's side when dual wielding). */
    private static Vec3d[] aim(PlayerEntity p, int hand) {
        Vec3d[] vr = Vivecraft.hand(p, hand == 1);
        if (vr != null) return vr;
        Vec3d look = p.getRotationVec(1f);
        if (dual(p)) {
            boolean right = (hand == 0) == (p.getMainArm() == Arm.RIGHT);
            look = Vec3d.fromPolar(p.getPitch(), p.getYaw() + (right ? 8 : -8));
        }
        return new Vec3d[]{p.getEyePos(), look};
    }

    /** Where you aim, or (aim assist) the best anchor in a cone ahead of and above where you're aiming. */
    private static Vec3d findAnchor(PlayerEntity p, int hand) {
        Vec3d[] a = aim(p, hand);
        Vec3d from = a[0];
        BlockHitResult b = ray(p, from, a[1], 64);
        if (b != null) return b.getPos();
        float yaw = (float) Math.toDegrees(Math.atan2(-a[1].x, a[1].z));
        float pitch = (float) -Math.toDegrees(Math.asin(MathHelper.clamp(a[1].y, -1, 1)));
        Vec3d best = null;
        double bestScore = -1e9;
        for (int dp = 5; dp <= 45; dp += 8) for (int dy = -30; dy <= 30; dy += 10) {
            Vec3d dir = Vec3d.fromPolar(MathHelper.clamp(pitch - dp, -89, 89), yaw + dy);
            BlockHitResult h = ray(p, from, dir, 60);
            if (h == null) continue;
            Vec3d at = h.getPos();
            double up = at.y - from.y, d = at.distanceTo(from);
            if (up < 2 || d < 5) continue;
            double score = Math.min(d, 35) + up * 0.4 - Math.abs(dy) * 0.3 - dp * 0.15;
            if (score > bestScore) { bestScore = score; best = at; }
        }
        return best;
    }

    private static boolean anyOn() {
        return LINES[0].on() || LINES[1].on();
    }

    private static void start(PlayerEntity p, Line l) {
        if (!holds(p, l.hand)) return;
        Vec3d a = findAnchor(p, l.hand);
        if (a == null) {
            p.playSound(SoundEvents.BLOCK_DISPENSER_FAIL, 0.6f, 1.8f);
            return;
        }
        boolean first = !anyOn();
        l.pts.clear();
        l.pts.add(a);
        l.length = Math.max(3, a.distanceTo(p.getEyePos()) * 0.9);
        l.age = 0;
        l.held = 0;
        p.playSound(SoundEvents.ENTITY_FISHING_BOBBER_THROW, 1f, 1.7f);
        p.playSound(SoundEvents.BLOCK_SLIME_BLOCK_PLACE, 0.5f, 1.6f);
        p.swingHand(l.hand == 0 ? Hand.MAIN_HAND : Hand.OFF_HAND);
        sync(l);
        if (first) {
            AnimPlayer.ensure("swing");
            AnimPlayer.trigger("swing", true);
        }
    }

    private static void sync(Line l) {
        ClientPlayNetworking.send(new WebLine.WebPayload(0, l.hand, true, new ArrayList<>(l.pts)));
    }

    private static double caught(Line l) {
        double d = 0;
        for (int i = 1; i < l.pts.size(); i++) d += l.pts.get(i - 1).distanceTo(l.pts.get(i));
        return d;
    }

    /** Snagging on blocks in the way, and unwrapping once you can see the corner before again. */
    private static void wrap(PlayerEntity p, Line l, Vec3d eye) {
        boolean changed = false;
        while (l.pts.size() > 1) {
            Vec3d prev = l.pts.get(l.pts.size() - 2);
            Vec3d dir = prev.subtract(eye);
            double d = dir.length();
            if (d < 0.5 || ray(p, eye, dir.multiply(1 / d), d - 0.35) != null) break;
            l.pts.remove(l.pts.size() - 1);
            changed = true;
        }
        Vec3d pivot = l.pivot();
        Vec3d dir = pivot.subtract(eye);
        double d = dir.length();
        if (d > 0.8 && l.pts.size() < 20) {
            BlockHitResult h = ray(p, eye, dir.multiply(1 / d), d - 0.4);
            if (h != null) {
                Vec3d n = Vec3d.of(h.getSide().getVector());
                Vec3d corner = h.getPos().add(n.multiply(0.12)).add(eye.subtract(h.getPos()).normalize().multiply(0.05));
                if (corner.squaredDistanceTo(pivot) > 0.09) {
                    l.pts.add(corner);
                    changed = true;
                    p.playSound(SoundEvents.BLOCK_WOOL_STEP, 0.4f, 1.6f);
                }
            }
        }
        if (changed) sync(l);
    }

    private static void physics(PlayerEntity p) {
        Vec3d eye = p.getEyePos();
        Vec3d v = p.getVelocity();
        int count = 0;
        Vec3d pull = Vec3d.ZERO;
        for (Line l : LINES) {
            if (!l.on()) continue;
            l.age++;
            if (l.age > 3) wrap(p, l, eye);
            Vec3d d = l.pivot().subtract(eye);
            double dist = d.length();
            double fixed = caught(l);
            if (dist + fixed > 120) { stop(p, l); continue; }
            Vec3d dir = d.multiply(1 / Math.max(dist, 1e-4));
            l.length = Math.max(fixed + 2.5, l.length - (p.isSneaking() ? 0.7 : 0.06));
            double free = l.length - fixed;
            if (dist > free) {
                double out = v.dotProduct(dir);
                if (out < 0) v = v.subtract(dir.multiply(out)); // a line only pulls
                v = v.add(dir.multiply(Math.min(0.5, (dist - free) * 0.25)));
            }
            pull = pull.add(dir);
            count++;
        }
        if (count == 0) return;
        if (p.isOnGround()) v = v.add(pull.normalize().multiply(0.2)).add(0, 0.25, 0);
        Vec3d look = p.getRotationVec(1f);
        Vec3d steer = new Vec3d(look.x, 0, look.z);
        if (steer.lengthSquared() > 1e-4) v = v.add(steer.normalize().multiply((0.045 + (pull.normalize().y > 0.7 ? 0.03 : 0)) / count));
        double sp = v.length();
        if (sp > 2.6) v = v.multiply(2.6 / sp);
        p.setVelocity(v);
        p.fallDistance = 0;
        if (p.age % 4 == 0 && sp > 0.9) p.playSound(SoundEvents.ITEM_ELYTRA_FLYING, (float) Math.min(0.25, sp * 0.08), 1.4f);
    }

    private static void stop(PlayerEntity p, Line l) {
        if (!l.on()) return;
        Vec3d v = p.getVelocity();
        boolean other = LINES[1 - l.hand].on();
        if (l.held < 5) {
            Vec3d to = l.pivot().subtract(p.getEyePos());
            v = v.multiply(0.3).add(to.normalize().multiply(Math.min(3.0, 0.9 + to.length() * 0.09))).add(0, 0.35, 0);
            p.playSound(SoundEvents.ITEM_CROSSBOW_SHOOT, 0.8f, 1.6f);
        } else if (v.length() > 0.4 && !other) {
            Vec3d flat = new Vec3d(v.x, 0, v.z);
            if (flat.lengthSquared() > 1e-4) v = v.add(flat.normalize().multiply(0.3));
            v = v.add(0, 0.5, 0);
            p.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 1.5f);
            AnimPlayer.release("swing");
            AnimPlayer.ensure("swing_release");
            AnimPlayer.trigger("swing_release", false);
        }
        if (!other) AnimPlayer.release("swing");
        p.setVelocity(v);
        l.pts.clear();
        ClientPlayNetworking.send(new WebLine.WebPayload(0, l.hand, false, List.of()));
    }

    // ------------------------------------------------------------------ the lines

    private static void render(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext ctx) {
        var mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || ctx.consumers() == null || ctx.matrixStack() == null || (!anyOn() && OTHERS.isEmpty())) return;
        float td = ctx.tickCounter().getTickDelta(false);
        Vec3d cam = ctx.camera().getPos();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getDebugQuads());
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        for (Line l : LINES) {
            if (!l.on()) continue;
            Vec3d[] vr = Vivecraft.hand(mc.player, l.hand == 1);
            Vec3d from;
            boolean right = (l.hand == 0) == (mc.player.getMainArm() == Arm.RIGHT);
            if (vr != null) from = vr[0];
            else if (mc.options.getPerspective().isFirstPerson()) {
                Vec3d f = Vec3d.fromPolar(ctx.camera().getPitch(), ctx.camera().getYaw());
                Vec3d side = f.crossProduct(new Vec3d(0, 1, 0)).normalize();
                Vec3d up = side.crossProduct(f).normalize();
                from = cam.add(f.multiply(0.5)).add(side.multiply(right ? 0.28 : -0.28)).add(up.multiply(-0.2));
            } else from = hand(mc.player, td, right);
            poly(vc, m, cam, from, l.pts, l.age + td);
        }
        for (var e : OTHERS.entrySet()) {
            if (mc.world.getEntityById(e.getKey() / 2) instanceof PlayerEntity o) {
                boolean right = (e.getKey() % 2 == 0) == (o.getMainArm() == Arm.RIGHT);
                poly(vc, m, cam, hand(o, td, right), e.getValue(), 20);
            }
        }
    }

    private static void poly(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d hand, List<Vec3d> pts, float age) {
        if (pts.isEmpty()) return;
        line(vc, m, cam, hand, pts.get(pts.size() - 1), age);
        for (int i = pts.size() - 1; i > 0; i--) line(vc, m, cam, pts.get(i), pts.get(i - 1), 99);
    }

    private static Vec3d hand(PlayerEntity p, float td, boolean right) {
        double yaw = Math.toRadians(MathHelper.lerp(td, p.prevBodyYaw, p.bodyYaw));
        double s = right ? -0.38 : 0.38;
        return p.getLerpedPos(td).add(Math.cos(yaw) * s, p.getHeight() * 1.05, Math.sin(yaw) * s);
    }

    private static void line(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d a, Vec3d b, float age) {
        float shoot = MathHelper.clamp(age / 3f, 0, 1);
        Vec3d end = a.lerp(b, shoot);
        int n = 14;
        Vec3d prev = a;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            double sag = Math.sin(t * Math.PI) * (1 - shoot) * 0.6;
            Vec3d cur = a.lerp(end, t).add(0, -sag, 0);
            Vec3d side = cur.subtract(prev).crossProduct(prev.subtract(cam)).normalize().multiply(0.035);
            if (Double.isFinite(side.x)) quad(vc, m, cam, prev.add(side), prev.subtract(side), cur.subtract(side), cur.add(side));
            prev = cur;
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d... q) {
        for (Vec3d v : q) vc.vertex(m, (float) (v.x - cam.x), (float) (v.y - cam.y), (float) (v.z - cam.z)).color(245, 245, 250, 235);
    }
}
