package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.exo.ExoSuit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Drawing suits going on and coming off. Mechanical marks: each piece is a set of plates (textured with the suit)
 * that swing shut onto your body on their hinges, piece by piece, boots up; suiting down they swing open again and
 * fold away. The Nano suit instead spreads over you pixel by pixel from the chest reactor (with a glowing front), and
 * pours back into it.
 */
public final class AssemblyFx {
    private AssemblyFx() {}

    private record Fx(int mark, int dir, int body, int trim, long start) {}
    private static final Map<Integer, Fx> ACTIVE = new HashMap<>();
    private static long ticks;

    static final Identifier L1 = ChaosSuper.id("textures/models/armor/exo_layer_1.png"), L2 = ChaosSuper.id("textures/models/armor/exo_layer_2.png");
    private static NativeImage img1, img2;
    private static boolean loaded;

    /** A box of the player model (pixels, model space: y down, front is -z), its texture offset, layer and piece. */
    private record Part(float x, float y, float z, int w, int h, int d, int u, int v, boolean layer2, float inflate, int piece, int hinge) {}

    // hinge: which way the plates swing: 0 = from the top edge, 1 = from the bottom edge (the helmet closes up over the head)
    private static final List<Part> PARTS = List.of(
        new Part(-3.9f, 12, -2, 4, 12, 4, 0, 16, false, 1.0f, 0, 0), new Part(-0.1f, 12, -2, 4, 12, 4, 0, 16, false, 1.0f, 0, 0),   // boots
        new Part(-3.9f, 12, -2, 4, 12, 4, 0, 16, true, 0.5f, 1, 0), new Part(-0.1f, 12, -2, 4, 12, 4, 0, 16, true, 0.5f, 1, 0),     // leggings
        new Part(-4, 0, -2, 8, 12, 4, 16, 16, true, 0.5f, 1, 0),
        new Part(-4, 0, -2, 8, 12, 4, 16, 16, false, 1.0f, 2, 0),                                                                   // chestplate
        new Part(-8, 0, -2, 4, 12, 4, 40, 16, false, 1.0f, 2, 0), new Part(4, 0, -2, 4, 12, 4, 40, 16, false, 1.0f, 2, 0),
        new Part(-4, -8, -4, 8, 8, 8, 0, 0, false, 1.0f, 3, 1));                                                                    // helmet

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ExoSuit.AssemblyPayload.ID, (p, ctx) ->
            ACTIVE.put(p.entityId(), new Fx(p.mark(), p.dir(), p.body(), p.trim(), ticks)));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ticks++;
            ACTIVE.entrySet().removeIf(e -> ticks - e.getValue().start() > length(e.getValue()) + 2);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(AssemblyFx::render);
    }

    private static int length(Fx f) {
        ExoSuit.Mark m = ExoSuit.MARKS[f.mark()];
        return m.nano() ? m.stepTicks() : m.stepTicks() * (f.dir() > 0 ? 4 : 5);
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            var rm = MinecraftClient.getInstance().getResourceManager();
            img1 = NativeImage.read(rm.getResource(L1).orElseThrow().getInputStream());
            img2 = NativeImage.read(rm.getResource(L2).orElseThrow().getInputStream());
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("Couldn't read the Exo Suit textures for the nano effect: {}", e.toString());
        }
    }

    private static boolean solid(boolean layer2, int x, int y) {
        NativeImage im = layer2 ? img2 : img1;
        if (im == null) return true;
        if (x < 0 || y < 0 || x >= im.getWidth() || y >= im.getHeight()) return false;
        return (im.getColor(x, y) >>> 24) > 16;
    }

    private static void render(WorldRenderContext ctx) {
        if (ACTIVE.isEmpty() || ctx.consumers() == null || ctx.matrixStack() == null) return;
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        load();
        float td = ctx.tickCounter().getTickDelta(false);
        Vec3d cam = ctx.camera().getPos();
        for (var en : ACTIVE.entrySet()) {
            if (!(mc.world.getEntityById(en.getKey()) instanceof PlayerEntity p)) continue;
            if (p == mc.player && mc.options.getPerspective().isFirstPerson()) continue;
            Fx f = en.getValue();
            float t = ticks - f.start() + td;
            MatrixStack ms = ctx.matrixStack();
            ms.push();
            Vec3d at = p.getLerpedPos(td).subtract(cam);
            ms.translate(at.x, at.y, at.z);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f - MathHelper.lerpAngleDegrees(td, p.prevBodyYaw, p.bodyYaw)));
            ms.scale(-1, -1, 1);
            ms.scale(0.9375f, 0.9375f, 0.9375f);
            ms.translate(0, -1.501f, 0);
            ms.scale(1 / 16f, 1 / 16f, 1 / 16f);
            int light = WorldRenderer.getLightmapCoordinates(mc.world, p.getBlockPos());
            Identifier skin = SuitSkinClient.texture(p);
            if (ExoSuit.MARKS[f.mark()].nano()) nano(ctx, ms, f, t, light, skin);
            else plates(ctx, ms, f, t, light, skin);
            ms.pop();
        }
    }

    // ------------------------------------------------------------------ mechanical: hinged plates

    private static float easeOutBack(float x) {
        float c1 = 1.70158f, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(x - 1, 3) + c1 * (float) Math.pow(x - 1, 2);
    }

    private static void plates(WorldRenderContext ctx, MatrixStack ms, Fx f, float t, int light, Identifier skin) {
        int step = ExoSuit.MARKS[f.mark()].stepTicks();
        for (Part part : PARTS) {
            // suiting up, piece k folds on during [k*step, (k+1)*step], then the real armor appears.
            // suiting down, the real piece goes at (k+1)*step (helmet first) and its plates fold off over the next step.
            float local;
            if (f.dir() > 0) local = (t - part.piece() * step) / step;
            else local = (t - (4 - part.piece()) * step) / step;
            if (local < 0 || local >= 1) continue;
            if (skin != null && part.layer2()) continue;
            VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(skin != null ? skin : part.layer2() ? L2 : L1));
            int col = skin != null ? 0xFFFFFF : part.piece() == 3 ? f.trim() : f.body();
            float texH = skin != null ? 64f : 32f;
            List<float[][]> faces = faces(part);
            for (int i = 0; i < faces.size(); i++) {
                float[][] q = faces.get(i);
                // the plates close one after another
                float p = MathHelper.clamp(local * 1.6f - i * 0.1f, 0, 1);
                float closed = f.dir() > 0 ? easeOutBack(p) : 1 - p * p;
                float shrink = f.dir() > 0 ? 1 : MathHelper.clamp((1 - p) * 2.5f, 0, 1);
                plate(ms, vc, q, part, 1 - closed, shrink, col, light, texH);
            }
        }
    }

    /** Each face as {4 corners xyz, uv rect, normal, hinge a, hinge b}. */
    private static List<float[][]> faces(Part b) {
        float i = b.inflate();
        float x0 = b.x() - i, y0 = b.y() - i, z0 = b.z() - i, x1 = b.x() + b.w() + i, y1 = b.y() + b.h() + i, z1 = b.z() + b.d() + i;
        int u = b.u(), v = b.v(), w = b.w(), h = b.h(), d = b.d();
        boolean bottomHinge = b.hinge() == 1;
        float hy = bottomHinge ? y1 : y0;
        List<float[][]> out = new ArrayList<>();
        // front (-z), back (+z), right (-x), left (+x): hinged along the top (or bottom) edge
        out.add(new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {u + d, v + d, u + d + w, v + d + h}, {0, 0, -1}, {x0, hy, z0}, {x1, hy, z0}});
        out.add(new float[][]{{x1, y0, z1}, {x0, y0, z1}, {x0, y1, z1}, {x1, y1, z1}, {u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h}, {0, 0, 1}, {x0, hy, z1}, {x1, hy, z1}});
        out.add(new float[][]{{x0, y0, z1}, {x0, y0, z0}, {x0, y1, z0}, {x0, y1, z1}, {u, v + d, u + d, v + d + h}, {-1, 0, 0}, {x0, hy, z0}, {x0, hy, z1}});
        out.add(new float[][]{{x1, y0, z0}, {x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}, {u + d + w, v + d, u + 2 * d + w, v + d + h}, {1, 0, 0}, {x1, hy, z0}, {x1, hy, z1}});
        // top and bottom: hinged at the back edge
        out.add(new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {u + d, v, u + d + w, v + d}, {0, -1, 0}, {x0, y0, z1}, {x1, y0, z1}});
        out.add(new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}, {u + d + w, v, u + d + 2 * w, v + d}, {0, 1, 0}, {x0, y1, z1}, {x1, y1, z1}});
        return out;
    }

    private static Vec3d rot(Vec3d p, Vec3d a, Vec3d axis, double ang) {
        Vec3d r = p.subtract(a);
        double c = Math.cos(ang), s = Math.sin(ang);
        Vec3d k = axis;
        Vec3d out = r.multiply(c).add(k.crossProduct(r).multiply(s)).add(k.multiply(k.dotProduct(r) * (1 - c)));
        return out.add(a);
    }

    /** One plate, swung `open` (0 shut .. 1 wide open, 115 degrees and pushed out) about its hinge, shrunk toward the hinge. */
    private static void plate(MatrixStack ms, VertexConsumer vc, float[][] q, Part part, float open, float shrink, int col, int light, float texH) {
        if (shrink <= 0.01f) return;
        Vec3d a = new Vec3d(q[6][0], q[6][1], q[6][2]), b = new Vec3d(q[7][0], q[7][1], q[7][2]);
        Vec3d axis = b.subtract(a).normalize();
        Vec3d n = new Vec3d(q[5][0], q[5][1], q[5][2]);
        Vec3d c = Vec3d.ZERO;
        for (int i = 0; i < 4; i++) c = c.add(q[i][0] / 4, q[i][1] / 4, q[i][2] / 4);
        // swing outward, whichever way round the hinge is
        double sign = rot(c, a, axis, 0.1).subtract(c).dotProduct(n) >= 0 ? 1 : -1;
        double ang = sign * open * Math.toRadians(115);
        Vec3d push = n.multiply(open * 3);
        Vec3d mid = a.add(b).multiply(0.5);
        float[] uv = q[4];
        float[][] tex = {{uv[0], uv[1]}, {uv[2], uv[1]}, {uv[2], uv[3]}, {uv[0], uv[3]}};
        Vec3d nn = rot(n.add(mid), mid, axis, ang).subtract(mid);
        var e = ms.peek();
        int r = col >> 16 & 255, g = col >> 8 & 255, bl = col & 255;
        for (int i = 0; i < 4; i++) {
            Vec3d p = new Vec3d(q[i][0], q[i][1], q[i][2]);
            p = mid.add(p.subtract(mid).multiply(shrink));
            p = rot(p, a, axis, ang).add(push);
            vc.vertex(e.getPositionMatrix(), (float) p.x, (float) p.y, (float) p.z).color(r, g, bl, 255)
                .texture(tex[i][0] / 64f, tex[i][1] / texH).overlay(OverlayTexture.DEFAULT_UV).light(light)
                .normal(e, (float) nn.x, (float) nn.y, (float) nn.z);
        }
    }

    // ------------------------------------------------------------------ nano: pixel by pixel from the reactor

    private static void nano(WorldRenderContext ctx, MatrixStack ms, Fx f, float t, int light, Identifier skin) {
        float total = ExoSuit.MARKS[f.mark()].stepTicks() - 4;     // done spreading a few ticks before the real suit appears
        Vec3d reactor = new Vec3d(0, 3, -3);
        var e = ms.peek();
        for (Part part : PARTS) {
            if (part.layer2() && (skin != null || part.piece() == 1 && part.w() == 8)) continue; // the waist's hidden under the chest
            VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityCutoutNoCull(skin != null ? skin : part.layer2() ? L2 : L1));
            int col = skin != null ? 0xFFFFFF : part.piece() == 3 ? f.trim() : f.body();
            float texH = skin != null ? 64f : 32f;
            for (float[][] q : faces(part)) {
                float[] uv = q[4];
                int tw = (int) (uv[2] - uv[0]), th = (int) (uv[3] - uv[1]);
                Vec3d o = new Vec3d(q[0][0], q[0][1], q[0][2]);
                Vec3d du = new Vec3d(q[1][0] - q[0][0], q[1][1] - q[0][1], q[1][2] - q[0][2]).multiply(1.0 / tw);
                Vec3d dv = new Vec3d(q[3][0] - q[0][0], q[3][1] - q[0][1], q[3][2] - q[0][2]).multiply(1.0 / th);
                for (int px = 0; px < tw; px++) for (int py = 0; py < th; py++) {
                    int tx = (int) uv[0] + px, ty = (int) uv[1] + py;
                    if (skin == null && !solid(part.layer2(), tx, ty)) continue;
                    Vec3d c = o.add(du.multiply(px + 0.5)).add(dv.multiply(py + 0.5));
                    float jitter = ((tx * 73856093 ^ ty * 19349663 ^ part.piece() * 83492791) & 255) / 255f * 2.5f;
                    float reveal = (float) (c.distanceTo(reactor) / 26.0) * total + jitter;
                    float age = f.dir() > 0 ? t - reveal : (total + 3 - reveal) - t;
                    if (age < 0) continue;
                    // the spreading front glows
                    boolean front = age < 2.5f;
                    int cr = front ? 190 : col >> 16 & 255, cg = front ? 245 : col >> 8 & 255, cb = front ? 255 : col & 255;
                    float s = front ? 0.5f + age * 0.2f : 1f;
                    Vec3d hu = du.multiply(0.5 * s), hv = dv.multiply(0.5 * s);
                    Vec3d[] corners = {c.subtract(hu).subtract(hv), c.add(hu).subtract(hv), c.add(hu).add(hv), c.subtract(hu).add(hv)};
                    float u0 = tx / 64f, v0 = ty / texH, u1 = (tx + 1) / 64f, v1 = (ty + 1) / texH;
                    float[][] tuv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
                    for (int i = 0; i < 4; i++)
                        vc.vertex(e.getPositionMatrix(), (float) corners[i].x, (float) corners[i].y, (float) corners[i].z).color(cr, cg, cb, 255)
                            .texture(tuv[i][0], tuv[i][1]).overlay(OverlayTexture.DEFAULT_UV).light(front ? 0xF000F0 : light)
                            .normal(e, q[5][0], q[5][1], q[5][2]);
                }
            }
        }
    }
}
