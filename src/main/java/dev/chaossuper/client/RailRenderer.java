package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.level.RailPost;
import dev.chaossuper.level.Spline;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Draws each spline rail (from its lower-end post) as a banked steel tube with a lit stripe and support ties. */
public class RailRenderer implements BlockEntityRenderer<RailPost.Entity> {
    private static final Identifier TEX = ChaosSuper.id("textures/block/grind_rail.png");
    private static final int STEPS = 24;
    private static final float W = 0.085f, H = 0.07f;

    public RailRenderer(BlockEntityRendererFactory.Context ctx) {}

    @Override public boolean rendersOutsideBoundingBox(RailPost.Entity be) { return true; }
    @Override public int getRenderDistance() { return 160; }

    @Override
    public void render(RailPost.Entity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
        try {
            draw(be, matrices, buffers, overlay);
        } catch (RuntimeException ex) {
            // never crash rendering over a rail
            if (!warned) { warned = true; dev.chaossuper.ChaosSuper.LOGGER.warn("Couldn't draw a rail", ex); }
        }
    }

    private static boolean warned;

    private void draw(RailPost.Entity be, MatrixStack matrices, VertexConsumerProvider buffers, int overlay) {
        if (be.getWorld() == null) return;
        var segs = RailNet.owned(be.getPos());
        if (segs.isEmpty()) return;
        VertexConsumer vc = buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEX));
        MatrixStack.Entry entry = matrices.peek();
        Vec3d origin = Vec3d.of(be.getPos());
        long time = be.getWorld().getTime();
        for (Spline.Segment s : segs) {
            int steps = Math.max(6, Math.min(48, (int) (s.length * 2.5)));
            Vec3d[] c = new Vec3d[steps + 1], up = new Vec3d[steps + 1], left = new Vec3d[steps + 1];
            int[] lights = new int[steps + 1];
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps;
                c[i] = s.point(t).subtract(origin);
                up[i] = s.up(t);
                left[i] = up[i].crossProduct(s.tangent(t)).normalize();
                lights[i] = WorldRenderer.getLightmapCoordinates(be.getWorld(), BlockPos.ofFloored(s.point(t).add(0, 0.3, 0)));
            }
            float vAcc = 0;
            for (int i = 0; i < steps; i++) {
                float v0 = vAcc, v1 = vAcc + (float) (s.length / steps);
                vAcc = v1;
                // four faces of the tube: top (bright), sides, bottom (dark)
                face(vc, entry, c, up, left, i, H, W, H, -W, v0, v1, 235, lights, overlay);
                face(vc, entry, c, up, left, i, -H, -W, -H, W, v0, v1, 110, lights, overlay);
                face(vc, entry, c, up, left, i, H, -W, -H, -W, v0, v1, 175, lights, overlay);
                face(vc, entry, c, up, left, i, -H, W, H, W, v0, v1, 175, lights, overlay);
                // a glowing guide stripe on top that pulses along the rail
                float glow = (float) (0.5 + 0.5 * Math.sin((i - time * 0.6) * 0.7));
                stripe(vc, entry, c, up, left, i, v0, v1, (int) (80 + 120 * glow), overlay);
            }
            // ties underneath every ~1.5 blocks
            int ties = Math.max(1, (int) (s.length / 1.5));
            for (int k = 1; k < ties; k++) {
                double t = k / (double) ties;
                Vec3d p = s.point(t).subtract(origin), u = s.up(t), l = u.crossProduct(s.tangent(t)).normalize(), f = s.tangent(t);
                int lt = WorldRenderer.getLightmapCoordinates(be.getWorld(), BlockPos.ofFloored(s.point(t)));
                box(vc, entry, p.subtract(u.multiply(0.12)), u, l, f, 0.04, 0.28, 0.06, 140, lt, overlay);
            }
        }
    }

    private static void face(VertexConsumer vc, MatrixStack.Entry e, Vec3d[] c, Vec3d[] up, Vec3d[] left, int i,
                             double u0, double l0, double u1, double l1, float v0, float v1, int shade, int[] lights, int overlay) {
        Vec3d a0 = c[i].add(up[i].multiply(u0)).add(left[i].multiply(l0)), b0 = c[i].add(up[i].multiply(u1)).add(left[i].multiply(l1));
        Vec3d a1 = c[i + 1].add(up[i + 1].multiply(u0)).add(left[i + 1].multiply(l0)), b1 = c[i + 1].add(up[i + 1].multiply(u1)).add(left[i + 1].multiply(l1));
        Vec3d n = up[i].multiply((u0 + u1) / 2).add(left[i].multiply((l0 + l1) / 2)).normalize();
        v(vc, e, a0, 0f, v0, shade, lights[i], overlay, n);
        v(vc, e, b0, 1f, v0, shade, lights[i], overlay, n);
        v(vc, e, b1, 1f, v1, shade, lights[i + 1], overlay, n);
        v(vc, e, a1, 0f, v1, shade, lights[i + 1], overlay, n);
    }

    private static void stripe(VertexConsumer vc, MatrixStack.Entry e, Vec3d[] c, Vec3d[] up, Vec3d[] left, int i, float v0, float v1, int glow, int overlay) {
        double h = H + 0.003, w = 0.025;
        Vec3d a0 = c[i].add(up[i].multiply(h)).add(left[i].multiply(w)), b0 = c[i].add(up[i].multiply(h)).add(left[i].multiply(-w));
        Vec3d a1 = c[i + 1].add(up[i + 1].multiply(h)).add(left[i + 1].multiply(w)), b1 = c[i + 1].add(up[i + 1].multiply(h)).add(left[i + 1].multiply(-w));
        int full = 0xF000F0;
        vc.vertex(e.getPositionMatrix(), (float) a0.x, (float) a0.y, (float) a0.z).color(glow / 3, glow, 255, 255).texture(0.45f, v0).overlay(overlay).light(full).normal(e, 0, 1, 0);
        vc.vertex(e.getPositionMatrix(), (float) b0.x, (float) b0.y, (float) b0.z).color(glow / 3, glow, 255, 255).texture(0.55f, v0).overlay(overlay).light(full).normal(e, 0, 1, 0);
        vc.vertex(e.getPositionMatrix(), (float) b1.x, (float) b1.y, (float) b1.z).color(glow / 3, glow, 255, 255).texture(0.55f, v1).overlay(overlay).light(full).normal(e, 0, 1, 0);
        vc.vertex(e.getPositionMatrix(), (float) a1.x, (float) a1.y, (float) a1.z).color(glow / 3, glow, 255, 255).texture(0.45f, v1).overlay(overlay).light(full).normal(e, 0, 1, 0);
    }

    private static void box(VertexConsumer vc, MatrixStack.Entry e, Vec3d p, Vec3d u, Vec3d l, Vec3d f, double hu, double hl, double hf,
                            int shade, int light, int overlay) {
        Vec3d[] axes = {u.multiply(hu), l.multiply(hl), f.multiply(hf)};
        for (int ax = 0; ax < 3; ax++) {
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                Vec3d n = axes[ax].multiply(sgn), a = axes[(ax + 1) % 3], b = axes[(ax + 2) % 3];
                Vec3d c = p.add(n);
                Vec3d nn = n.normalize();
                v(vc, e, c.subtract(a).subtract(b), 0, 0, shade, light, overlay, nn);
                v(vc, e, c.add(a).subtract(b), 1, 0, shade, light, overlay, nn);
                v(vc, e, c.add(a).add(b), 1, 1, shade, light, overlay, nn);
                v(vc, e, c.subtract(a).add(b), 0, 1, shade, light, overlay, nn);
            }
        }
    }

    private static void v(VertexConsumer vc, MatrixStack.Entry e, Vec3d p, float u, float v, int shade, int light, int overlay, Vec3d n) {
        vc.vertex(e.getPositionMatrix(), (float) p.x, (float) p.y, (float) p.z).color(shade, shade, Math.min(255, shade + 12), 255)
            .texture(u, v).overlay(overlay).light(light).normal(e, (float) n.x, (float) n.y, (float) n.z);
    }
}
