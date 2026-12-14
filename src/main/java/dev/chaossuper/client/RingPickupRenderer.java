package dev.chaossuper.client;

import dev.chaossuper.block.RingPickupBlockEntity;
import dev.chaossuper.item.ModItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** A floating ring, spinning in place like in the games (all of them spin in step). */
public class RingPickupRenderer implements BlockEntityRenderer<RingPickupBlockEntity> {
    private static final ItemStack RING = new ItemStack(ModItems.RING);

    public RingPickupRenderer(BlockEntityRendererFactory.Context ctx) {
    }

    @Override
    public void render(RingPickupBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light, int overlay) {
        if (be.getWorld() == null) return;
        float t = be.getWorld().getTime() + tickDelta;
        matrices.push();
        matrices.translate(0.5, 0.5 + 0.04 * MathHelper.sin(t * 0.1f), 0.5);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 9f));
        matrices.scale(0.85f, 0.85f, 0.85f);
        MinecraftClient.getInstance().getItemRenderer().renderItem(RING, ModelTransformationMode.FIXED, Math.max(light, 0xB000B0),
            OverlayTexture.DEFAULT_UV, matrices, vcp, be.getWorld(), 0);
        matrices.pop();
    }
}
