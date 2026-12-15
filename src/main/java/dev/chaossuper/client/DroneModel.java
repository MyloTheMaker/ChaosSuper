package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.movie.EggmanDroneEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/** A white pod with a dark band, a red eye in front, two side pods and a little antenna. */
public class DroneModel extends SinglePartEntityModel<EggmanDroneEntity> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(ChaosSuper.id("eggman_drone"), "main");

    private final ModelPart root, body, podL, podR;

    public DroneModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.podL = body.getChild("pod_l");
        this.podR = body.getChild("pod_r");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData md = new ModelData();
        ModelPartData root = md.getRoot();
        ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4f, -8f, -4f, 8, 8, 8)       // the pod
                .uv(32, 0).cuboid(-2f, -6f, -5f, 4, 3, 1)       // the eye
                .uv(32, 4).cuboid(-0.5f, -11f, -0.5f, 1, 3, 1), // antenna
            ModelTransform.pivot(0f, 22f, 0f));
        body.addChild("pod_l", ModelPartBuilder.create().uv(0, 16).cuboid(-3f, -2f, -2f, 3, 4, 4), ModelTransform.pivot(-4f, -4f, 0f));
        body.addChild("pod_r", ModelPartBuilder.create().uv(14, 16).cuboid(0f, -2f, -2f, 3, 4, 4), ModelTransform.pivot(4f, -4f, 0f));
        return TexturedModelData.of(md, 64, 32);
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    @Override
    public void setAngles(EggmanDroneEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        body.pivotY = 22f + MathHelper.sin(age * 0.15f) * 1.0f;
        body.pitch = headPitch * 0.01f;
        float tilt = MathHelper.sin(age * 0.1f) * 0.12f;
        podL.roll = tilt;
        podR.roll = -tilt;
    }
}
