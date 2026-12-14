package dev.chaossuper.client;

import dev.chaossuper.item.ModItems;
import dev.chaossuper.sonic.SnowboardEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** The snowboard is its item, laid flat along the way it's going, tipping into turns. */
public class SnowboardRenderer extends EntityRenderer<SnowboardEntity> {
    private static final ItemStack BOARD = new ItemStack(ModItems.SNOWBOARD);
    private final ItemRenderer items;

    public SnowboardRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.items = ctx.getItemRenderer();
        this.shadowRadius = 0.5f;
    }

    @Override
    public void render(SnowboardEntity board, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light) {
        matrices.push();
        float y = MathHelper.lerpAngleDegrees(tickDelta, board.prevYaw, board.getYaw());
        matrices.translate(0, 0.07, 0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-y + 90f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
        matrices.scale(1.5f, 1.5f, 1.5f);
        items.renderItem(BOARD, ModelTransformationMode.FIXED, light, OverlayTexture.DEFAULT_UV, matrices, vcp, board.getWorld(), board.getId());
        matrices.pop();
        super.render(board, yaw, tickDelta, matrices, vcp, light);
    }

    @Override
    public Identifier getTexture(SnowboardEntity entity) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
