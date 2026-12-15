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

    /** Which of the design's custom-part slots a bone belongs to (head, r. arm, r. leg, back, body, l. arm, l. leg). */
    static int customSlot(String bone) {
        return switch (bone) {
            case "head" -> 0;
            case "right_arm", "right_fore" -> 1;
            case "right_leg", "right_shin" -> 2;
            case "back" -> 3;
            case "left_arm", "left_fore" -> 5;
            case "left_leg", "left_shin" -> 6;
            default -> 4;
        };
    }

    /** Which part slot a bone belongs to, for its side's part and damage. */
    static int partSlot(String bone) {
        return switch (customSlot(bone)) {
            case 0 -> RobotDesign.HEAD;
            case 1 -> RobotDesign.ARMS;
            case 2 -> RobotDesign.LEGS;
            case 3 -> RobotDesign.BACK;
            case 5 -> RobotDesign.LEFT_ARM;
            case 6 -> RobotDesign.LEFT_LEG;
            default -> RobotDesign.CORE;
        };
    }

    private static String bone(RobotModelData.Leaf l) {
        return l.path()[l.path().length - 1];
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
        int slot = l.slot();
        // the left arm and leg take their own part
        if (slot == RobotDesign.ARMS || slot == RobotDesign.LEGS) slot = partSlot(bone);
        int v = design.part(slot);
        for (int x : l.values()) if (x == v) return true;
        return false;
    }

    /** Draws one colour group (or every group but glow when group = -1, each in its own colour). */
    /** A player's projection: everything in a flickering cyan, see-through. */
    private boolean hologram;
    private float flicker = 1f;

    @Override
    public void render(MatrixStack matrices, VertexConsumer vc, int light, int overlay, int color) {
        if (hologram && !shape) color = hologramColor();
        for (int g = 0; g < 8; g++) renderGroup(matrices, vc, light, overlay, color, g);
    }

    /** Drawing just the body's shape in one colour (for overlays like the Super aura). */
    private boolean shape;

    public void renderShape(MatrixStack matrices, VertexConsumer vc, int light, int overlay, int argb) {
        shape = true;
        try {
            render(matrices, vc, light, overlay, argb);
        } finally {
            shape = false;
        }
    }

    public boolean isHologram() {
        return hologram;
    }

    /** A projection's colour this frame: flickering see-through cyan. */
    public int hologramColor() {
        int a = (int) (MathHelper.clamp(flicker, 0.15f, 0.9f) * 255);
        return (a << 24) | 0x9FEFFF;
    }

    /**
     * Strikes the same pose as a player model (for a player in a robot body, so every player animation carries over:
     * walking, swimming, sneaking, swings, Super flight, snowboarding). The robot's head and arms hang off its body,
     * while the player's all hang off the root, so their rotations are converted into the body's frame.
     */
    public void copyBipedPose(net.minecraft.client.render.entity.model.BipedEntityModel<?> b) {
        copy(body, b.body);
        copy(rightLeg, b.rightLeg);
        copy(leftLeg, b.leftLeg);
        org.joml.Quaternionf inv = new org.joml.Quaternionf().rotationZYX(b.body.roll, b.body.yaw, b.body.pitch).conjugate();
        copyChild(head, b.head, b.body, inv);
        copyChild(rightArm, b.rightArm, b.body, inv);
        copyChild(leftArm, b.leftArm, b.body, inv);
        rightFore.resetTransform();
        leftFore.resetTransform();
        rightShin.resetTransform();
        leftShin.resetTransform();
    }

    private static void copy(ModelPart robot, ModelPart player) {
        var rd = robot.getDefaultTransform();
        var pd = player.getDefaultTransform();
        robot.pitch = player.pitch;
        robot.yaw = player.yaw;
        robot.roll = player.roll;
        robot.pivotX = rd.pivotX + (player.pivotX - pd.pivotX);
        robot.pivotY = rd.pivotY + (player.pivotY - pd.pivotY);
        robot.pivotZ = rd.pivotZ + (player.pivotZ - pd.pivotZ);
    }

    private static void copyChild(ModelPart robot, ModelPart player, ModelPart playerBody, org.joml.Quaternionf bodyInv) {
        org.joml.Quaternionf q = new org.joml.Quaternionf(bodyInv).mul(new org.joml.Quaternionf().rotationZYX(player.roll, player.yaw, player.pitch));
        org.joml.Vector3f e = q.getEulerAnglesZYX(new org.joml.Vector3f());
        robot.pitch = e.x;
        robot.yaw = e.y;
        robot.roll = e.z;
        var rd = robot.getDefaultTransform();
        var pd = player.getDefaultTransform();
        var bd = playerBody.getDefaultTransform();
        org.joml.Vector3f shift = new org.joml.Vector3f(
            (player.pivotX - pd.pivotX) - (playerBody.pivotX - bd.pivotX),
            (player.pivotY - pd.pivotY) - (playerBody.pivotY - bd.pivotY),
            (player.pivotZ - pd.pivotZ) - (playerBody.pivotZ - bd.pivotZ));
        bodyInv.transform(shift);
        robot.pivotX = rd.pivotX + shift.x;
        robot.pivotY = rd.pivotY + shift.y;
        robot.pivotZ = rd.pivotZ + shift.z;
    }

    public void renderGroup(MatrixStack matrices, VertexConsumer vc, int light, int overlay, int color, int group) {
        // drawn once per damage level, so a worn or broken part looks scorched (glow parts stay bright)
        int done = 0;
        for (int tier = 0; tier < 3; tier++) {
            boolean any = false;
            for (Piece p : pieces) {
                boolean show = p.leaf().group() == group && fitted(p.leaf());
                if (show) show = (group == RobotDesign.C_GLOW ? 0 : wearTier(design.wear[partSlot(bone(p.leaf()))])) == tier;
                p.part().visible = show;
                any |= show;
            }
            if (!any) continue;
            int c = hologram || shape ? 0xFFFFFF : design.colors[group];
            if (shape) {
                root.render(matrices, vc, light, overlay, color);
                done++;
                continue;
            }
            if (tier == 1) c = shade(c, 0.7f);
            if (tier == 2) c = shade(c, 0.35f);
            int tint = ColorHelper.Argb.mixColor(color, 0xFF000000 | c);
            root.render(matrices, vc, light, overlay, tint);
            done++;
        }
        if (done == 0) for (Piece p : pieces) p.part().visible = false;
    }

    private static int wearTier(int wear) {
        return wear >= 100 ? 2 : wear >= 60 ? 1 : 0;
    }

    private static int shade(int rgb, float f) {
        int r = (int) (((rgb >> 16) & 0xFF) * f), g = (int) (((rgb >> 8) & 0xFF) * f), b = (int) ((rgb & 0xFF) * f);
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public void setAngles(T e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        design = e.robotDesign();
        hologram = e instanceof dev.chaossuper.robot.CometBotEntity b && b.isHologram();
        flicker = 0.55f + 0.15f * MathHelper.sin(age * 0.6f) + (((int) age * 7919) % 23 == 0 ? -0.3f : 0f);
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
