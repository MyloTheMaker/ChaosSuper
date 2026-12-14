package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.sonic.MotobugEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

public class MotobugRenderer extends MobEntityRenderer<MotobugEntity, MotobugModel> {
    private static final Identifier TEXTURE = ChaosSuper.id("textures/entity/motobug.png");

    public MotobugRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new MotobugModel(ctx.getPart(MotobugModel.LAYER)), 0.45f);
    }

    @Override
    public Identifier getTexture(MotobugEntity entity) {
        return TEXTURE;
    }
}
