package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.movie.EggmanDroneEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public class DroneRenderer extends MobEntityRenderer<EggmanDroneEntity, DroneModel> {
    private static final Identifier TEXTURE = ChaosSuper.id("textures/entity/eggman_drone.png");

    public DroneRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new DroneModel(ctx.getPart(DroneModel.LAYER)), 0.35f);
    }

    @Override
    public Identifier getTexture(EggmanDroneEntity entity) {
        return TEXTURE;
    }

    /** The eye glows, brighter as the laser charges. */
    @Override
    protected int getBlockLight(EggmanDroneEntity e, BlockPos pos) {
        return Math.max(super.getBlockLight(e, pos), 6 + (int) (9 * e.charge()));
    }
}
