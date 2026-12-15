package dev.chaossuper.client;

import dev.chaossuper.block.WarpRingBlockEntity;
import dev.chaossuper.movie.PortalRingEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * A ring from the Ring Bag, drawn with the Warp Ring's model: small and spinning while it flies, then swelling into a
 * full-size golden ring with a glowing portal inside when it opens.
 */
public class PortalRingRenderer extends EntityRenderer<PortalRingEntity> {
    /** The thrown ring's size compared to a Warp Ring, and the open portal's. */
    private static final float FLYING = 0.22f, OPEN = 1.3f / (float) WarpRingBlockEntity.RADIUS;

    public PortalRingRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(PortalRingEntity e, Frustum frustum, double x, double y, double z) {
        // the open ring is much bigger than the entity
        return e.isOpen() ? frustum.isVisible(e.getBoundingBox().expand(1.6)) : super.shouldRender(e, frustum, x, y, z);
    }

    @Override
    public void render(PortalRingEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        float t = e.age + tickDelta;
        int full = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        m.push();
        if (e.isOpen()) {
            if (e.clientOpenAge == 0) e.clientOpenAge = e.age;
            float grow = MathHelper.clamp((e.age - e.clientOpenAge + tickDelta) / 6f, 0.05f, 1f);
            // an overshoot as it pops open
            float s = OPEN * grow * (1 + 0.12f * MathHelper.sin(grow * MathHelper.PI));
            m.multiply(RotationAxis.POSITIVE_Y.rotation(MathHelper.HALF_PI - e.facing()));
            m.scale(s, s, s);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(t * 3f));
            WarpRingRenderer.torus(m, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(WarpRingRenderer.GOLD)), full, t);
            WarpRingRenderer.disc(m, vcp.getBuffer(RenderLayer.getEyes(WarpRingRenderer.PORTAL)), full, t);
        } else {
            // a spinning ring in flight, like a thrown ring
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 35f));
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(20f));
            m.scale(FLYING, FLYING, FLYING);
            WarpRingRenderer.torus(m, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(WarpRingRenderer.GOLD)), full, t);
        }
        m.pop();
        super.render(e, yaw, tickDelta, m, vcp, light);
    }

    @Override
    public Identifier getTexture(PortalRingEntity e) {
        return WarpRingRenderer.GOLD;
    }
}
