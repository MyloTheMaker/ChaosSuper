package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.sonic.MotobugEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/** A ladybug shell on a single wheel, with a face and two antennae. */
public class MotobugModel extends SinglePartEntityModel<MotobugEntity> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(ChaosSuper.id("motobug"), "main");

    private final ModelPart root, body, wheel, antennaL, antennaR;

    public MotobugModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.wheel = root.getChild("wheel");
        this.antennaL = body.getChild("antenna_l");
        this.antennaR = body.getChild("antenna_r");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData md = new ModelData();
        ModelPartData root = md.getRoot();
        ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4f, -9f, -5f, 8, 7, 11)
                .uv(0, 18).cuboid(-3f, -7f, -8f, 6, 5, 3)
                .uv(32, 18).cuboid(-1f, -6f, 6f, 2, 2, 3),
            ModelTransform.pivot(0f, 24f, 0f));
        body.addChild("antenna_l", ModelPartBuilder.create().uv(38, 0).cuboid(-0.5f, -5f, -0.5f, 1, 5, 1),
            ModelTransform.of(-2f, -9f, -4f, -0.45f, 0f, -0.25f));
        body.addChild("antenna_r", ModelPartBuilder.create().uv(42, 0).cuboid(-0.5f, -5f, -0.5f, 1, 5, 1),
            ModelTransform.of(2f, -9f, -4f, -0.45f, 0f, 0.25f));
        root.addChild("wheel", ModelPartBuilder.create().uv(18, 18).cuboid(-1f, -2.5f, -2.5f, 2, 5, 5),
            ModelTransform.pivot(0f, 21.5f, -1f));
        return TexturedModelData.of(md, 64, 32);
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    @Override
    public void setAngles(MotobugEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        wheel.pitch = limbAngle * 1.6f;
        body.pivotY = 24f + MathHelper.sin(limbAngle * 1.3f) * 0.4f * limbDistance;
        body.yaw = headYaw * 0.004f;
        float wob = MathHelper.sin(age * 0.25f) * 0.12f;
        antennaL.roll = -0.25f + wob;
        antennaR.roll = 0.25f - wob;
    }
}
