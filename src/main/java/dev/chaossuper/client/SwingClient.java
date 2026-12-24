package dev.chaossuper.client;

import dev.chaossuper.gear.GrappleItem;
import dev.chaossuper.gear.WebLine;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Swinging, client side. Pendulum physics: the line only ever pulls (never pushes), so you fall, it catches you and
 * you arc through the bottom, and you steer with where you look. It slowly reels in to keep the swing lively; sneak
 * to reel in hard. Let go to fling yourself up and forward; a quick tap zips you straight there.
 */
public final class SwingClient {
    private SwingClient() {}

    /** The anchor, then each corner the line has caught on; you swing around the last one. */
    private static final java.util.List<Vec3d> PTS = new java.util.ArrayList<>();
    private static Vec3d anchor; // = the last point (the pivot you're swinging round), null when not swinging
    /** The whole line's length; the free part is this minus the caught segments. */
    private static double length;
    private static int age;
    /** entityId -> anchor, for everyone else's lines. */
    private static final Map<Integer, java.util.List<Vec3d>> OTHERS = new HashMap<>();

    public static void register() {
        GrappleItem.clientStart = SwingClient::start;
        GrappleItem.clientTick = SwingClient::tick;
        GrappleItem.clientStop = SwingClient::stop;
        ClientPlayNetworking.registerGlobalReceiver(WebLine.WebPayload.ID, (p, ctx) -> {
            if (p.on() && !p.points().isEmpty()) OTHERS.put(p.entityId(), p.points());
            else OTHERS.remove(p.entityId());
        });
        WorldRenderEvents.AFTER_ENTITIES.register(SwingClient::render);
    }

    private static boolean local(PlayerEntity p) {
        return p == MinecraftClient.getInstance().player;
    }

    private static BlockHitResult ray(PlayerEntity p, Vec3d from, Vec3d dir, double range) {
        HitResult h = p.getWorld().raycast(new RaycastContext(from, from.add(dir.multiply(range)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        return h instanceof BlockHitResult b && h.getType() == HitResult.Type.BLOCK ? b : null;
    }

    /** Where you aim, or (aim assist) the best anchor in a cone ahead of and above where you're looking. */
    private static Vec3d findAnchor(PlayerEntity p) {
        Vec3d from = dev.chaossuper.compat.Vivecraft.handPos(p);
        Vec3d look = from == null ? p.getRotationVec(1f) : dev.chaossuper.compat.Vivecraft.aim(p);
        if (from == null) from = p.getEyePos();
        BlockHitResult b = ray(p, from, look, 64);
        if (b != null) return b.getPos();
        float yaw = p.getYaw(), pitch = p.getPitch();
        Vec3d best = null;
        double bestScore = -1e9;
        for (int dp = 5; dp <= 45; dp += 8) for (int dy = -30; dy <= 30; dy += 10) {
            Vec3d dir = Vec3d.fromPolar(MathHelper.clamp(pitch - dp, -89, 89), yaw + dy);
            BlockHitResult h = ray(p, from, dir, 60);
            if (h == null) continue;
            Vec3d at = h.getPos();
            double up = at.y - from.y, d = at.distanceTo(from);
            if (up < 2 || d < 5) continue;
            // far-ish, high-ish, close to where you're looking
            double score = Math.min(d, 35) + up * 0.4 - Math.abs(dy) * 0.3 - dp * 0.15;
            if (score > bestScore) { bestScore = score; best = at; }
        }
        return best;
    }

    private static void start(PlayerEntity p) {
        if (!local(p)) return;
        Vec3d a = findAnchor(p);
        if (a == null) {
            p.playSound(SoundEvents.BLOCK_DISPENSER_FAIL, 0.6f, 1.8f);
            anchor = null;
            return;
        }
        anchor = a;
        PTS.clear();
        PTS.add(a);
        length = Math.max(3, a.distanceTo(p.getEyePos()) * 0.9);
        age = 0;
        p.playSound(SoundEvents.ENTITY_FISHING_BOBBER_THROW, 1f, 1.7f);
        p.playSound(SoundEvents.BLOCK_SLIME_BLOCK_PLACE, 0.5f, 1.6f);
        sync();
        AnimPlayer.ensure("swing");
        AnimPlayer.trigger("swing", true);
    }

    private static void sync() {
        ClientPlayNetworking.send(new WebLine.WebPayload(0, true, new java.util.ArrayList<>(PTS)));
    }

    /** The caught part of the line: anchor to the last corner, through every corner. */
    private static double caught() {
        double l = 0;
        for (int i = 1; i < PTS.size(); i++) l += PTS.get(i - 1).distanceTo(PTS.get(i));
        return l;
    }

    /**
     * Snagging: if a block's in the way between you and the pivot, the line catches on it (a new corner, just off the
     * block's surface). If you can see the corner before again, it unwraps.
     */
    private static void wrap(PlayerEntity p, Vec3d eye) {
        boolean changed = false;
        // unwrap first (only ever the latest corner, and only once it's clearly free)
        while (PTS.size() > 1) {
            Vec3d prev = PTS.get(PTS.size() - 2);
            Vec3d dir = prev.subtract(eye);
            double d = dir.length();
            if (d < 0.5 || ray(p, eye, dir.multiply(1 / d), d - 0.35) != null) break;
            PTS.remove(PTS.size() - 1);
            changed = true;
        }
        Vec3d pivot = PTS.get(PTS.size() - 1);
        Vec3d dir = pivot.subtract(eye);
        double d = dir.length();
        if (d > 0.8 && PTS.size() < 20) {
            BlockHitResult h = ray(p, eye, dir.multiply(1 / d), d - 0.4);
            if (h != null) {
                // nudge the corner off the face it hit, and a touch back towards you, so it sits on the edge
                Vec3d n = Vec3d.of(h.getSide().getVector());
                Vec3d corner = h.getPos().add(n.multiply(0.12)).add(eye.subtract(h.getPos()).normalize().multiply(0.05));
                if (corner.squaredDistanceTo(pivot) > 0.09) {
                    PTS.add(corner);
                    changed = true;
                    p.playSound(SoundEvents.BLOCK_WOOL_STEP, 0.4f, 1.6f);
                }
            }
        }
        anchor = PTS.get(PTS.size() - 1);
        if (changed) sync();
    }

    private static void tick(PlayerEntity p) {
        if (!local(p) || anchor == null) return;
        age++;
        Vec3d eye0 = p.getEyePos();
        if (age > 3) wrap(p, eye0);
        Vec3d eye = eye0;
        Vec3d d = anchor.subtract(eye);
        double dist = d.length();
        if (dist + caught() > 120) { stop(p, 99); return; }
        Vec3d dir = d.multiply(1 / dist);
        Vec3d v = p.getVelocity();
        // reel: always a little (keeps the arc lively, like the games), hard while sneaking
        double fixed = caught();
        length = Math.max(fixed + 2.5, length - (p.isSneaking() ? 0.7 : 0.06));
        double free = length - fixed;
        if (dist > free) {
            double out = v.dotProduct(dir);
            if (out < 0) v = v.subtract(dir.multiply(out)); // the line catches you: no moving away from the pivot
            v = v.add(dir.multiply(Math.min(0.5, (dist - free) * 0.25)));
        }
        if (p.isOnGround()) v = v.add(dir.multiply(0.2)).add(0, 0.25, 0); // lifts you off the ground
        // steer: push along where you look, flattened, a bit stronger at the bottom of the arc
        Vec3d look = p.getRotationVec(1f);
        Vec3d steer = new Vec3d(look.x, 0, look.z);
        if (steer.lengthSquared() > 1e-4) v = v.add(steer.normalize().multiply(0.045 + (dir.y > 0.7 ? 0.03 : 0)));
        double sp = v.length();
        if (sp > 2.6) v = v.multiply(2.6 / sp);
        p.setVelocity(v);
        p.fallDistance = 0;
        if (age % 4 == 0 && sp > 0.9) p.playSound(SoundEvents.ITEM_ELYTRA_FLYING, (float) Math.min(0.25, sp * 0.08), 1.4f);
    }

    private static void stop(PlayerEntity p, int held) {
        if (!local(p) || anchor == null) return;
        Vec3d v = p.getVelocity();
        if (held < 5) {
            // a tap: zip straight there
            Vec3d to = anchor.subtract(p.getEyePos());
            v = v.multiply(0.3).add(to.normalize().multiply(Math.min(3.0, 0.9 + to.length() * 0.09))).add(0, 0.35, 0);
            p.playSound(SoundEvents.ITEM_CROSSBOW_SHOOT, 0.8f, 1.6f);
        } else if (v.length() > 0.4) {
            // let go: fling up and forward
            Vec3d flat = new Vec3d(v.x, 0, v.z);
            if (flat.lengthSquared() > 1e-4) v = v.add(flat.normalize().multiply(0.3));
            v = v.add(0, 0.5, 0);
            p.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 1.5f);
            AnimPlayer.release("swing");
            AnimPlayer.ensure("swing_release");
            AnimPlayer.trigger("swing_release", false);
        }
        AnimPlayer.release("swing");
        p.setVelocity(v);
        anchor = null;
        PTS.clear();
        ClientPlayNetworking.send(new WebLine.WebPayload(0, false, java.util.List.of()));
    }

    // ------------------------------------------------------------------ the lines

    private static void render(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext ctx) {
        var mc = MinecraftClient.getInstance();
        if (mc.world == null || ctx.consumers() == null || ctx.matrixStack() == null || (anchor == null && OTHERS.isEmpty())) return;
        float td = ctx.tickCounter().getTickDelta(false);
        Vec3d cam = ctx.camera().getPos();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getDebugQuads());
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        if (anchor != null && mc.player != null) {
            Vec3d from;
            if (mc.options.getPerspective().isFirstPerson()) {
                Vec3d f = Vec3d.fromPolar(ctx.camera().getPitch(), ctx.camera().getYaw());
                Vec3d right = f.crossProduct(new Vec3d(0, 1, 0)).normalize();
                Vec3d up = right.crossProduct(f).normalize();
                from = cam.add(f.multiply(0.5)).add(right.multiply(0.28)).add(up.multiply(-0.2));
            } else from = hand(mc.player, td);
            poly(vc, m, cam, from, PTS, age + td);
        }
        for (var e : OTHERS.entrySet()) {
            if (mc.world.getEntityById(e.getKey()) instanceof PlayerEntity o) poly(vc, m, cam, hand(o, td), e.getValue(), 20);
        }
    }

    /** Hand to the last corner (shooting out at first), then corner to corner back to the anchor. */
    private static void poly(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d hand, java.util.List<Vec3d> pts, float age) {
        if (pts.isEmpty()) return;
        line(vc, m, cam, hand, pts.get(pts.size() - 1), age);
        for (int i = pts.size() - 1; i > 0; i--) line(vc, m, cam, pts.get(i), pts.get(i - 1), 99);
    }

    private static Vec3d hand(PlayerEntity p, float td) {
        double yaw = Math.toRadians(MathHelper.lerp(td, p.prevBodyYaw, p.bodyYaw));
        return p.getLerpedPos(td).add(-Math.cos(yaw) * 0.38, p.getHeight() * 1.05, -Math.sin(yaw) * 0.38);
    }

    /** A camera-facing white ribbon, with a little sag while the line is still shooting out. */
    private static void line(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d a, Vec3d b, float age) {
        float shoot = MathHelper.clamp(age / 3f, 0, 1);
        Vec3d end = a.lerp(b, shoot);
        int n = 14;
        Vec3d prev = a;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            double sag = Math.sin(t * Math.PI) * (1 - shoot) * 0.6;
            Vec3d cur = a.lerp(end, t).add(0, -sag, 0);
            Vec3d seg = cur.subtract(prev);
            Vec3d side = seg.crossProduct(prev.subtract(cam)).normalize().multiply(0.035);
            if (Double.isFinite(side.x)) {
                quad(vc, m, cam, prev.add(side), prev.subtract(side), cur.subtract(side), cur.add(side));
            }
            prev = cur;
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d... q) {
        for (Vec3d v : q) vc.vertex(m, (float) (v.x - cam.x), (float) (v.y - cam.y), (float) (v.z - cam.z)).color(245, 245, 250, 235);
    }
}
