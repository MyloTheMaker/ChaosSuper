package dev.chaossuper.client;

import dev.chaossuper.boss.MirrorDouble;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.ArmorEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Your reflection: your skin, mirrored left-to-right, wearing your gear. */
public class MirrorDoubleRenderer extends BipedEntityRenderer<MirrorDouble, PlayerEntityModel<MirrorDouble>> {
    public MirrorDoubleRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER), false), 0.5f);
        addFeature(new ArmorFeatureRenderer<>(this, new ArmorEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_INNER_ARMOR)),
            new ArmorEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
    }

    @Override
    public Identifier getTexture(MirrorDouble e) {
        var who = e.copied().orElse(null);
        if (who == null) return DefaultSkinHelper.getTexture();
        var nh = MinecraftClient.getInstance().getNetworkHandler();
        PlayerListEntry le = nh == null ? null : nh.getPlayerListEntry(who);
        return le != null ? le.getSkinTextures().texture() : DefaultSkinHelper.getSkinTextures(who).texture();
    }

    @Override
    protected void scale(MirrorDouble e, MatrixStack matrices, float amount) {
        matrices.scale(-0.9375f, 0.9375f, 0.9375f); // a reflection: left and right swapped
    }
}
