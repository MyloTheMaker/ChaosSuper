package dev.chaossuper.client;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;

/**
 * A player in a robot body: their skin is hidden and this draws the robot instead, posed exactly like the player
 * model (so every player animation works: Super flight, snowboarding, swimming, sneaking, swings). The player's other
 * layers (the Super aura, the snowboard, held items) still draw around it. A projection is drawn as a hologram.
 */
public class RobotBodyFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public RobotBodyFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                       float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (player.isInvisible()) return;
        MachineClient.Posed p = MachineClient.posed(player, getContextModel(), limbAngle, limbDistance, animationProgress, headYaw, headPitch);
        if (p == null) return;
        int overlay = LivingEntityRenderer.getOverlay(player, 0f);
        RenderLayer layer = p.model().isHologram() ? RenderLayer.getEntityTranslucent(RobotRenderer.TEXTURE) : p.model().getLayer(RobotRenderer.TEXTURE);
        p.model().render(m, vcp.getBuffer(layer), light, overlay, -1);
        p.renderer().renderFeatures(p.bot(), m, vcp, light, limbAngle, limbDistance, tickDelta, animationProgress, headYaw, headPitch);
    }
}
