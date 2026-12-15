package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.movie.MetalSonicEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class MetalSonicRenderer extends MobEntityRenderer<MetalSonicEntity, MetalSonicModel> {
    private static final Identifier TEXTURE = ChaosSuper.id("textures/entity/metal_sonic.png");
    private static final RenderLayer EYES = RenderLayer.getEyes(ChaosSuper.id("textures/entity/metal_sonic_eyes.png"));

    public MetalSonicRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new MetalSonicModel(ctx.getPart(MetalSonicModel.LAYER)), 0.45f);
        addFeature(new EyesFeatureRenderer<>(this) {
            @Override
            public RenderLayer getEyesTexture() {
                return EYES;
            }
        });
    }

    @Override
    public Identifier getTexture(MetalSonicEntity e) {
        return TEXTURE;
    }

    @Override
    protected void setupTransforms(MetalSonicEntity e, MatrixStack m, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        super.setupTransforms(e, m, animationProgress, bodyYaw, tickDelta, scale);
        if (e.state() == MetalSonicEntity.DASH) {
            // tipped forward like a missile
            m.translate(0, 0.9, 0);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(70f));
            m.translate(0, -0.9, 0);
        } else if (!e.isOnGround()) {
            m.translate(0, 0.06 * MathHelper.sin(animationProgress * 0.12f), 0);
        }
    }
}
