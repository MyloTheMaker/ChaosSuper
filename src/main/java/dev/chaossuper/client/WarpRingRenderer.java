package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.WarpRingBlockEntity;
import dev.chaossuper.sonic.WarpView;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * A Warp Ring: a big spinning golden torus. When it's linked, a shimmering portal fills it and, inside, a hologram of
 * what's on the other side (the side you'd come out on), shrunk to fit the ring.
 */
public class WarpRingRenderer implements BlockEntityRenderer<WarpRingBlockEntity> {
    private static final Identifier GOLD = ChaosSuper.id("textures/entity/warp_ring.png");
    private static final Identifier PORTAL = ChaosSuper.id("textures/entity/warp_portal.png");
    private static final float R = (float) WarpRingBlockEntity.RADIUS, TUBE = 0.15f;
    private static final float SCALE = 0.36f;
    private static final int SEG = 40, SIDES = 8;

    public WarpRingRenderer(BlockEntityRendererFactory.Context ctx) {
    }

    @Override
    public boolean rendersOutsideBoundingBox(WarpRingBlockEntity be) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

    @Override
    public void render(WarpRingBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light, int overlay) {
        if (be.getWorld() == null) return;
        Direction facing = be.facing();
        float t = be.getWorld().getTime() + tickDelta;
        boolean linked = be.linked();
        int full = LightmapTextureManager.MAX_LIGHT_COORDINATE;

        matrices.push();
        matrices.translate(0.5, WarpRingBlockEntity.CENTER_Y, 0.5);

        // the hologram of the other side
        if (linked) hologram(be, facing, matrices, vcp, full);

        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-facing.asRotation()));
        // a slow wobble so it feels alive
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(t * 1.5f));
        torus(matrices, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(GOLD)), full, t);
        // additive glow that doesn't write depth, so the hologram behind it stays visible
        if (linked) disc(matrices, vcp.getBuffer(RenderLayer.getEyes(PORTAL)), full, t);
        matrices.pop();
        matrices.pop();
    }

    private static void torus(MatrixStack matrices, VertexConsumer vc, int light, float t) {
        MatrixStack.Entry e = matrices.peek();
        Matrix4f m = e.getPositionMatrix();
        for (int i = 0; i < SEG; i++) {
            float u0 = i * MathHelper.TAU / SEG, u1 = (i + 1) * MathHelper.TAU / SEG;
            for (int j = 0; j < SIDES; j++) {
                float v0 = j * MathHelper.TAU / SIDES, v1 = (j + 1) * MathHelper.TAU / SIDES;
                float tu0 = (i / (float) SEG) * 4f, tu1 = ((i + 1) / (float) SEG) * 4f;
                float tv0 = j / (float) SIDES, tv1 = (j + 1) / (float) SIDES;
                tv(vc, m, e, u0, v0, tu0, tv0, light);
                tv(vc, m, e, u0, v1, tu0, tv1, light);
                tv(vc, m, e, u1, v1, tu1, tv1, light);
                tv(vc, m, e, u1, v0, tu1, tv0, light);
            }
        }
    }

    private static void tv(VertexConsumer vc, Matrix4f m, MatrixStack.Entry e, float u, float v, float tu, float tvv, int light) {
        float cu = MathHelper.cos(u), su = MathHelper.sin(u), cv = MathHelper.cos(v), sv = MathHelper.sin(v);
        float nx = cv * cu, ny = cv * su, nz = sv;
        float x = R * cu + TUBE * nx, y = R * su + TUBE * ny, z = TUBE * nz;
        // brighter on the outside rim, like polished gold
        int shade = (int) (200 + 55 * Math.max(0, cv));
        vc.vertex(m, x, y, z).color(shade, shade, shade, 255).texture(tu, tvv).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
    }

    private static void disc(MatrixStack matrices, VertexConsumer vc, int light, float t) {
        MatrixStack.Entry e = matrices.peek();
        Matrix4f m = e.getPositionMatrix();
        float r = R - TUBE * 0.5f;
        float spin = t * 0.02f;
        int n = 32;
        for (int i = 0; i < n; i++) {
            float a0 = i * MathHelper.TAU / n, a1 = (i + 1) * MathHelper.TAU / n;
            float pulse = 0.5f + 0.5f * MathHelper.sin(t * 0.15f);
            // see-through in the middle (so the projection shows), a glowing swirl toward the rim
            int alpha = (int) (55 + 30 * pulse);
            pv(vc, m, e, 0, 0, 0.5f + spin, 0.5f, 0, light);
            pv(vc, m, e, MathHelper.cos(a0) * r, MathHelper.sin(a0) * r, 0.5f + MathHelper.cos(a0) * 0.5f + spin, 0.5f + MathHelper.sin(a0) * 0.5f, alpha, light);
            pv(vc, m, e, MathHelper.cos(a1) * r, MathHelper.sin(a1) * r, 0.5f + MathHelper.cos(a1) * 0.5f + spin, 0.5f + MathHelper.sin(a1) * 0.5f, alpha, light);
            pv(vc, m, e, MathHelper.cos(a1) * r, MathHelper.sin(a1) * r, 0.5f + MathHelper.cos(a1) * 0.5f + spin, 0.5f + MathHelper.sin(a1) * 0.5f, alpha, light);
        }
    }

    private static void pv(VertexConsumer vc, Matrix4f m, MatrixStack.Entry e, float x, float y, float u, float v, int alpha, int light) {
        // additive: brightness stands in for opacity
        vc.vertex(m, x, y, 0).color(150 * alpha / 255, 230 * alpha / 255, 255 * alpha / 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0, 0, 1);
    }

    /** The partner's surroundings, turned to match this ring and shrunk to fit inside it. Only the far side shows. */
    private static void hologram(WarpRingBlockEntity be, Direction facing, MatrixStack matrices, VertexConsumerProvider vcp, int light) {
        WarpViewClient.View view = WarpViewClient.want(be.getPos());
        if (view.states == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.gameRenderer == null) return;
        Vec3d cam = mc.gameRenderer.getCamera().getPos();
        Vec3d n = Vec3d.of(facing.getVector());
        double s = cam.subtract(be.center()).dotProduct(n);
        int side = s >= 0 ? 1 : -1; // canonical z we show: the side away from the viewer
        BlockRenderManager brm = mc.getBlockRenderManager();
        float lim = (R - 0.12f) / SCALE;
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f - facing.asRotation()));
        matrices.scale(SCALE, SCALE, SCALE);
        float cy = (float) WarpRingBlockEntity.CENTER_Y;
        for (int x = -WarpView.HALF_W; x <= WarpView.HALF_W; x++) {
            for (int y = WarpView.Y_MIN; y <= WarpView.Y_MAX; y++) {
                float dy = y + 0.5f - cy;
                if (x * x + dy * dy > lim * lim) continue; // keep it round, inside the ring
                for (int z = 0; z <= WarpView.DEPTH; z++) {
                    int zz = z * side;
                    BlockState st = view.states[WarpView.index(x, y, zz)];
                    if (st == null || st.isAir() || st.getRenderType() != BlockRenderType.MODEL) continue;
                    matrices.push();
                    matrices.translate(x - 0.5f, y - cy, zz - 0.5f);
                    brm.renderBlockAsEntity(st, matrices, vcp, light, OverlayTexture.DEFAULT_UV);
                    matrices.pop();
                }
            }
        }
        matrices.pop();
    }
}
