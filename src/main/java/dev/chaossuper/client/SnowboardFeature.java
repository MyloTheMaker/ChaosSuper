package dev.chaossuper.client;

import dev.chaossuper.item.ModItems;
import dev.chaossuper.sonic.Boarding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;

/** The held snowboard, drawn under the rider's feet (it turns and flips with them). */
public class SnowboardFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final ItemStack BOARD = new ItemStack(ModItems.SNOWBOARD);

    public SnowboardFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity player, float limbAngle,
                       float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (!Boarding.isBoarding(player) || player.isInvisible()) return;
        matrices.push();
        // model space: y points down, feet at 1.5; the board runs along the rider's left-right axis
        matrices.translate(0, 1.47, 0);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
        matrices.scale(1.7f, 1.7f, 1.7f);
        MinecraftClient.getInstance().getItemRenderer().renderItem(BOARD, ModelTransformationMode.FIXED, light, OverlayTexture.DEFAULT_UV,
            matrices, vcp, player.getWorld(), player.getId());
        matrices.pop();
    }
}
