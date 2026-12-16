package dev.chaossuper.client;

import dev.chaossuper.robot.CustomParts;
import dev.chaossuper.robot.RobotBody;
import dev.chaossuper.robot.RobotDesign;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;

/**
 * Draws imported custom parts on a robot, each hanging from its slot's bone (and mirrored onto the left arm or leg),
 * so they move with the robot's animations. Tinted parts take the slot's paint colour; textures named "glow" glow.
 */
public class CustomPartFeature<T extends MobEntity & RobotBody> extends FeatureRenderer<T, RobotModel<T>> {
    /** Per design custom slot (head, right arm, right leg, back, body, left arm, left leg): paint channel and bone. */
    private static final int[] CHANNEL = {RobotDesign.C_HEAD, RobotDesign.C_ARMS, RobotDesign.C_LEGS, RobotDesign.C_BACK, RobotDesign.C_BODY,
        RobotDesign.C_ARMS, RobotDesign.C_LEGS};
    private static final String[] BONES = {"head", "right_arm", "right_leg", "back", "body", "left_arm", "left_leg"};

    public CustomPartFeature(FeatureRendererContext<T, RobotModel<T>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider vcp, int light, T e, float limbAngle, float limbDistance, float tickDelta,
                       float animationProgress, float headYaw, float headPitch) {
        RobotDesign d = e.robotDesign();
        RobotModel<T> model = getContextModel();
        int overlay = LivingEntityRenderer.getOverlay(e, 0f);
        for (int slot = 0; slot < d.custom.length; slot++) {
            String id = d.custom[slot];
            if (id.isEmpty()) continue;
            ClientParts.Part part = ClientParts.get(id);
            if (part == null) continue;
            CustomParts.Info info = ClientParts.INDEX.get(id);
            boolean tint = info != null && info.tint();
            m.push();
            for (ModelPart bone : model.chain(BONES[slot])) bone.rotate(m);
            if (slot >= 5) m.scale(-1f, 1f, 1f); // parts are modelled as right limbs: mirrored onto the left
            draw(m, vcp, part, light, overlay, tint ? d.colors[CHANNEL[slot]] : 0xFFFFFF, tint ? d.colors[RobotDesign.C_GLOW] : 0xFFFFFF,
                model.isHologram() ? model.hologramColor() : 0);
            m.pop();
        }
    }

    /**
     * Draws every custom part's shape in one colour, for overlays on a robot body (the Super tint, the energy aura,
     * Dark Super's smoke). layerFor picks the layer from each part's texture (or ignores it, for a fixed one).
     */
    public static void drawShape(RobotModel<?> model, RobotDesign d, MatrixStack m, VertexConsumerProvider vcp,
                                 java.util.function.Function<net.minecraft.util.Identifier, RenderLayer> layerFor, int light, int overlay, int argb) {
        for (int slot = 0; slot < d.custom.length; slot++) {
            String id = d.custom[slot];
            if (id.isEmpty()) continue;
            ClientParts.Part part = ClientParts.get(id);
            if (part == null) continue;
            m.push();
            for (ModelPart bone : model.chain(BONES[slot])) bone.rotate(m);
            if (slot >= 5) m.scale(-1f, 1f, 1f);
            MatrixStack.Entry entry = m.peek();
            for (int t = 0; t < part.textures().length; t++) {
                VertexConsumer vc = vcp.getBuffer(layerFor.apply(part.textures()[t]));
                for (ClientParts.Quad q : part.quads()) {
                    if (q.texture() != t) continue;
                    for (int k = 0; k < 4; k++) {
                        vc.vertex(entry, q.pos()[k * 3], q.pos()[k * 3 + 1], q.pos()[k * 3 + 2]).color(argb)
                            .texture(q.uv()[k * 2], q.uv()[k * 2 + 1]).overlay(overlay).light(light)
                            .normal(entry, q.nx(), q.ny(), q.nz());
                    }
                }
            }
            m.pop();
        }
    }

    /** holo: a projection's see-through colour (ARGB), or 0 to draw the part normally. */
    private static void draw(MatrixStack m, VertexConsumerProvider vcp, ClientParts.Part part, int light, int overlay, int rgb, int glowRgb, int holo) {
        MatrixStack.Entry entry = m.peek();
        for (int t = 0; t < part.textures().length; t++) {
            boolean glow = part.glow()[t];
            VertexConsumer vc = vcp.getBuffer(holo != 0 ? RenderLayer.getEntityTranslucent(part.textures()[t])
                : glow ? RenderLayer.getEyes(part.textures()[t])
                : part.translucent()[t] ? RenderLayer.getEntityTranslucent(part.textures()[t]) : RenderLayer.getEntityCutoutNoCull(part.textures()[t]));
            int color = holo != 0 ? holo : 0xFF000000 | (glow ? glowRgb : rgb);
            for (ClientParts.Quad q : part.quads()) {
                if (q.texture() != t) continue;
                for (int k = 0; k < 4; k++) {
                    vc.vertex(entry, q.pos()[k * 3], q.pos()[k * 3 + 1], q.pos()[k * 3 + 2]).color(color)
                        .texture(q.uv()[k * 2], q.uv()[k * 2 + 1]).overlay(overlay).light(glow ? 0xF000F0 : light)
                        .normal(entry, q.nx(), q.ny(), q.nz());
                }
            }
        }
    }
}
