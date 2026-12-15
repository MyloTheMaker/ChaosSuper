package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.movie.MetalSonicEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Metal Sonic, blocky: a big spiky blue head with a black visor and red eyes over a silver jaw, a small blue body with
 * the gold-ringed engine in its chest, thin silver joints, blue forearms and shins, big silver fists with gold plates,
 * and red shoes with a white strap.
 */
public class MetalSonicModel extends SinglePartEntityModel<MetalSonicEntity> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(ChaosSuper.id("metal_sonic"), "main");

    private final ModelPart root, body, head, rightArm, leftArm, rightLeg, leftLeg, rightFore, leftFore, rightShin, leftShin;

    public MetalSonicModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head = body.getChild("head");
        this.rightArm = body.getChild("right_arm");
        this.leftArm = body.getChild("left_arm");
        this.rightFore = rightArm.getChild("fore");
        this.leftFore = leftArm.getChild("fore");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        this.rightShin = rightLeg.getChild("shin");
        this.leftShin = leftLeg.getChild("shin");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData md = new ModelData();
        ModelPartData root = md.getRoot();
        // body: pivot at the hips
        ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-3.5f, -6f, -2.5f, 7, 6, 5)     // torso
                .uv(26, 24).cuboid(-2f, -5f, -3.5f, 4, 4, 1)      // chest engine
                .uv(38, 24).cuboid(-1f, -8f, -1f, 2, 2, 2)        // neck
                .uv(38, 30).cuboid(-2f, 0f, -1.5f, 4, 2, 3),      // hips
            ModelTransform.pivot(0f, 12f, 0f));
        ModelPartData head = body.addChild("head", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-6f, -11f, -5.5f, 12, 11, 11)      // head
                .uv(48, 0).cuboid(-5f, -7.5f, -6.5f, 10, 4, 1)      // visor (red eyes)
                .uv(48, 6).cuboid(-3f, -3.5f, -7.5f, 6, 3, 2)       // silver jaw
                .uv(72, 0).cuboid(-5.5f, -14f, -2f, 3, 4, 2)        // ears
                .uv(72, 0).mirrored().cuboid(2.5f, -14f, -2f, 3, 4, 2)
                .uv(84, 0).cuboid(-3f, -13f, -4f, 6, 2, 8),         // top quill
            ModelTransform.pivot(0f, -7f, 0f));
        // back quills sweeping out behind
        head.addChild("quill_a", ModelPartBuilder.create().uv(48, 12).cuboid(-4f, -2f, 0f, 8, 4, 6), ModelTransform.of(0f, -8.5f, 5f, 0.3f, 0f, 0f));
        head.addChild("quill_b", ModelPartBuilder.create().uv(76, 12).cuboid(-3f, -1.5f, 0f, 6, 3, 6), ModelTransform.of(0f, -4.5f, 5f, 0f, 0f, 0f));
        head.addChild("quill_c", ModelPartBuilder.create().uv(100, 12).cuboid(-2f, -1f, 0f, 4, 2, 6), ModelTransform.of(0f, -1.5f, 4.5f, -0.35f, 0f, 0f));
        for (int side = -1; side <= 1; side += 2) {
            String n = side < 0 ? "right_arm" : "left_arm";
            ModelPartData arm = body.addChild(n, ModelPartBuilder.create().uv(0, 36).cuboid(-1f, -1f, -1f, 2, 4, 2),
                ModelTransform.pivot(side * 5f, -5f, 0f));
            ModelPartData fore = arm.addChild("fore", ModelPartBuilder.create()
                    .uv(10, 36).cuboid(-1.5f, 0f, -1.5f, 3, 4, 3)
                    .uv(24, 36).cuboid(-2.5f, 4f, -2.5f, 5, 4, 5),   // big fist
                ModelTransform.pivot(0f, 3f, 0f));
            ModelPartData leg = root.addChild(side < 0 ? "right_leg" : "left_leg", ModelPartBuilder.create().uv(46, 36).cuboid(-1f, 0f, -1f, 2, 4, 2),
                ModelTransform.pivot(side * 2.2f, 14f, 0f));
            leg.addChild("shin", ModelPartBuilder.create()
                    .uv(56, 36).cuboid(-2f, 0f, -2f, 4, 4, 4)
                    .uv(74, 36).cuboid(-2.5f, 3f, -4.5f, 5, 3, 7),   // red shoe
                ModelTransform.pivot(0f, 4f, 0f));
        }
        return TexturedModelData.of(md, 128, 64);
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    @Override
    public void setAngles(MetalSonicEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        root.traverse().forEach(ModelPart::resetTransform);
        head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
        head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.7f;
        float bob = MathHelper.sin(age * 0.12f);
        int st = e.state();
        boolean flying = !e.isOnGround();
        if (st == MetalSonicEntity.DASH) {
            // a missile: arms swept back, legs trailing
            rightArm.pitch = leftArm.pitch = 1.3f;
            rightArm.roll = 0.25f;
            leftArm.roll = -0.25f;
            rightLeg.pitch = leftLeg.pitch = 0.5f;
            rightShin.pitch = leftShin.pitch = 0.3f;
            head.pitch -= 0.9f; // look ahead (the whole body is tipped forward)
        } else if (st == MetalSonicEntity.DASH_CHARGE) {
            // crouched in the air, fists back, about to launch
            rightArm.pitch = leftArm.pitch = 0.9f;
            rightFore.pitch = leftFore.pitch = -1.1f;
            rightLeg.pitch = leftLeg.pitch = -0.7f;
            rightShin.pitch = leftShin.pitch = 1.2f;
            body.pitch = 0.35f;
        } else if (st == MetalSonicEntity.LASER_CHARGE || st == MetalSonicEntity.LASER) {
            // chest out, arms thrown wide for the engine blast
            rightArm.roll = 1.25f;
            leftArm.roll = -1.25f;
            rightArm.pitch = leftArm.pitch = 0.15f;
            body.pitch = -0.2f;
            rightLeg.roll = 0.15f;
            leftLeg.roll = -0.15f;
        } else if (st == MetalSonicEntity.SHIELD) {
            // Black Shield: arms crossed in front
            rightArm.pitch = leftArm.pitch = -1.4f;
            rightArm.yaw = 0.7f;
            leftArm.yaw = -0.7f;
            rightFore.pitch = leftFore.pitch = -0.6f;
        } else if (flying) {
            // hovering: loose and ready, fists half-raised
            rightArm.roll = 0.5f + 0.05f * bob;
            leftArm.roll = -0.5f - 0.05f * bob;
            rightArm.pitch = leftArm.pitch = -0.25f;
            rightFore.pitch = leftFore.pitch = -0.8f;
            rightLeg.pitch = 0.15f + 0.05f * bob;
            leftLeg.pitch = -0.25f - 0.05f * bob;
            rightShin.pitch = 0.4f;
            leftShin.pitch = 0.7f;
        } else {
            // on foot
            float swing = MathHelper.cos(limbAngle * 0.6662f) * 1.3f * limbDistance;
            rightLeg.pitch = swing;
            leftLeg.pitch = -swing;
            rightShin.pitch = Math.max(0, -swing) * 0.8f;
            leftShin.pitch = Math.max(0, swing) * 0.8f;
            rightArm.pitch = -swing * 0.8f;
            leftArm.pitch = swing * 0.8f;
            rightArm.roll = 0.3f;
            leftArm.roll = -0.3f;
            rightFore.pitch = leftFore.pitch = -0.4f;
        }
    }
}
