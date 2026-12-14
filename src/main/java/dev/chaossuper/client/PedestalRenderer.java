package dev.chaossuper.client;

import dev.chaossuper.block.EmeraldPedestalBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** The gem on a pedestal floats, bobs and turns, glowing at full brightness. */
public class PedestalRenderer implements BlockEntityRenderer<EmeraldPedestalBlockEntity> {
    public PedestalRenderer(BlockEntityRendererFactory.Context ctx) {
    }

    @Override
    public void render(EmeraldPedestalBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light, int overlay) {
        ItemStack stack = be.getStack();
        if (stack.isEmpty() || be.getWorld() == null) return;
        float t = be.getWorld().getTime() + tickDelta + (be.getPos().asLong() % 100);
        matrices.push();
        matrices.translate(0.5, 1.22 + 0.06 * MathHelper.sin(t * 0.08f), 0.5);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 2.2f));
        matrices.scale(0.55f, 0.55f, 0.55f);
        MinecraftClient.getInstance().getItemRenderer().renderItem(stack, ModelTransformationMode.FIXED, LightmapTextureManager.MAX_LIGHT_COORDINATE,
            OverlayTexture.DEFAULT_UV, matrices, vcp, be.getWorld(), (int) be.getPos().asLong());
        matrices.pop();
    }
}
