package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.robot.RobotBody;
import dev.chaossuper.robot.RobotDesign;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;

/**
 * The Comet robot. Its pieces come in part groups (head, body, arms, legs, back, trim, joints, glow); the texture is
 * greyscale, and each group is drawn in its own colour from the robot's design. Swappable parts are pieces that only
 * show with the right part fitted.
 */
public class RobotModel<T extends MobEntity & RobotBody> extends SinglePartEntityModel<T> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(ChaosSuper.id("comet_robot"), "main");
    public static final int GLOW = 7;

    private final ModelPart root, body, head, rightArm, leftArm, rightFore, leftFore, rightLeg, leftLeg, rightShin, leftShin;
    private record Piece(ModelPart part, RobotModelData.Leaf leaf) {}
    private final List<Piece> pieces = new ArrayList<>();
    private RobotDesign design = new RobotDesign();

    public RobotModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head = body.getChild("head");
        this.rightArm = body.getChild("right_arm");
        this.leftArm = body.getChild("left_arm");
        this.rightFore = rightArm.getChild("right_fore");
        this.leftFore = leftArm.getChild("left_fore");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        this.rightShin = rightLeg.getChild("right_shin");
        this.leftShin = leftLeg.getChild("left_shin");
        for (RobotModelData.Leaf l : RobotModelData.LEAVES) {
            ModelPart p = root;
            for (String b : l.path()) p = p.getChild(b);
            pieces.add(new Piece(p.getChild(l.name()), l));
        }
    }

    public static net.minecraft.client.model.TexturedModelData getTexturedModelData() {
        return RobotModelData.create();
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    public void setDesign(RobotDesign d) {
        this.design = d;
    }

    /** Which custom-part slot a bone belongs to (head, arms, legs, back, body). */
    static int customSlot(String bone) {
        return switch (bone) {
            case "head" -> 0;
            case "right_arm", "right_fore", "left_arm", "left_fore" -> 1;
            case "right_leg", "right_shin", "left_leg", "left_shin" -> 2;
            case "back" -> 3;
            default -> 4;
        };
    }

    /** The bones a custom part hangs from, outermost first (e.g. body, head). */
    public ModelPart[] chain(String bone) {
        return switch (bone) {
            case "body" -> new ModelPart[]{root, body};
            case "head" -> new ModelPart[]{root, body, head};
            case "back" -> new ModelPart[]{root, body, body.getChild("back")};
            case "right_arm" -> new ModelPart[]{root, body, rightArm};
            case "left_arm" -> new ModelPart[]{root, body, leftArm};
            case "right_leg" -> new ModelPart[]{root, rightLeg};
            default -> new ModelPart[]{root, leftLeg};
        };
    }

    public RobotDesign design() {
        return design;
    }

    private boolean fitted(RobotModelData.Leaf l) {
        String bone = l.path()[l.path().length - 1];
        String custom = design.custom[customSlot(bone)];
        if (!custom.isEmpty() && ClientParts.get(custom) != null) return false; // replaced by an imported part
        if (l.slot() < 0) return true;
        int v = design.part(l.slot());
        for (int x : l.values()) if (x == v) return true;
        return false;
    }

    /** Draws one colour group (or every group but glow when group = -1, each in its own colour). */
    @Override
    public void render(MatrixStack matrices, VertexConsumer vc, int light, int overlay, int color) {
        for (int g = 0; g < 8; g++) renderGroup(matrices, vc, light, overlay, color, g);
    }

    public void renderGroup(MatrixStack matrices, VertexConsumer vc, int light, int overlay, int color, int group) {
        boolean any = false;
        for (Piece p : pieces) {
            p.part().visible = p.leaf().group() == group && fitted(p.leaf());
            any |= p.part().visible;
        }
        if (!any) return;
        int c = design.colors[group];
        int tint = ColorHelper.Argb.mixColor(color, 0xFF000000 | c);
        root.render(matrices, vc, light, overlay, tint);
    }

    @Override
    public void setAngles(T e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        design = e.robotDesign();
        root.traverse().forEach(ModelPart::resetTransform);
        head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
        head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
        float bob = MathHelper.sin(age * 0.12f);
        switch (e.robotPose()) {
            case RobotBody.DASH -> {
                rightArm.pitch = leftArm.pitch = 1.3f;
                rightArm.roll = 0.2f;
                leftArm.roll = -0.2f;
                rightLeg.pitch = leftLeg.pitch = 0.45f;
                rightShin.pitch = leftShin.pitch = 0.3f;
                head.pitch -= 1.0f;
            }
            case RobotBody.DASH_CHARGE -> {
                rightArm.pitch = leftArm.pitch = 0.9f;
                rightFore.pitch = leftFore.pitch = -1.2f;
                rightLeg.pitch = leftLeg.pitch = -0.7f;
                rightShin.pitch = leftShin.pitch = 1.2f;
                body.pitch = 0.35f;
            }
            case RobotBody.BLAST -> {
                rightArm.roll = 1.2f;
                leftArm.roll = -1.2f;
                body.pitch = -0.2f;
                rightLeg.roll = 0.15f;
                leftLeg.roll = -0.15f;
            }
            case RobotBody.SHIELD -> {
                rightArm.pitch = leftArm.pitch = -1.4f;
                rightArm.yaw = 0.7f;
                leftArm.yaw = -0.7f;
                rightFore.pitch = leftFore.pitch = -0.6f;
            }
            case RobotBody.AIM -> {
                // blaster arm up and pointed where it's looking
                rightArm.pitch = -MathHelper.HALF_PI + head.pitch;
                rightArm.yaw = head.yaw;
                leftArm.roll = -0.3f;
                walk(limbAngle, limbDistance, false);
            }
            case RobotBody.STANDBY -> {
                // powered down: head bowed, arms hanging
                head.pitch = 0.5f;
                head.yaw = 0;
                rightArm.roll = 0.08f;
                leftArm.roll = -0.08f;
                body.pitch = 0.08f;
            }
            case RobotBody.HOVER -> {
                rightArm.roll = 0.45f + 0.05f * bob;
                leftArm.roll = -0.45f - 0.05f * bob;
                rightArm.pitch = leftArm.pitch = -0.2f;
                rightFore.pitch = leftFore.pitch = -0.7f;
                rightLeg.pitch = 0.15f + 0.05f * bob;
                leftLeg.pitch = -0.2f - 0.05f * bob;
                rightShin.pitch = 0.4f;
                leftShin.pitch = 0.65f;
            }
            default -> walk(limbAngle, limbDistance, true);
        }
    }

    private void walk(float limbAngle, float limbDistance, boolean arms) {
        float swing = MathHelper.cos(limbAngle * 0.6662f) * 1.2f * limbDistance;
        rightLeg.pitch = swing;
        leftLeg.pitch = -swing;
        rightShin.pitch = Math.max(0, -swing) * 0.8f;
        leftShin.pitch = Math.max(0, swing) * 0.8f;
        if (arms) {
            rightArm.pitch = -swing * 0.7f;
            leftArm.pitch = swing * 0.7f;
            rightArm.roll = 0.12f;
            leftArm.roll = -0.12f;
            rightFore.pitch = leftFore.pitch = -0.25f;
        }
    }
}
