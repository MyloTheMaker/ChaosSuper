package dev.chaossuper.client;

import dev.chaossuper.oc.CatForm;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Cat Form on the client: everyone's ears, tail, glowing eyes and light orbs (in their own colours), and your own
 * moves: pounce (sneak + jump), climb walls (hold jump against one), meow (;). /catform sets it all up.
 */
public final class CatClient {
    private CatClient() {}

    public record Look(int fur, int rim, int accent, int flags) {}
    public static final Map<Integer, Look> LOOKS = new HashMap<>();
    public static KeyBinding meow, menu;
    private static boolean wasJump;

    public static void register() {
        meow = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.meow", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_SEMICOLON, "key.categories.chaossuper"));
        menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.chaossuper.cat_menu", InputUtil.UNKNOWN_KEY.getCode(), "key.categories.chaossuper"));
        ClientPlayNetworking.registerGlobalReceiver(CatForm.LookPayload.ID, (p, ctx) -> {
            if (p.on()) LOOKS.put(p.entityId(), new Look(p.fur(), p.rim(), p.accent(), p.flags()));
            else LOOKS.remove(p.entityId());
        });
        ClientTickEvents.END_CLIENT_TICK.register(CatClient::tick);
    }

    public static Look of(net.minecraft.entity.Entity e) {
        return e == null ? null : LOOKS.get(e.getId());
    }

    private static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), size);
    }

    private static void tick(MinecraftClient mc) {
        var p = mc.player;
        if (p == null || mc.world == null) { LOOKS.clear(); return; }
        while (menu.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new CatFormScreen());
        Look me = of(p);
        while (meow.wasPressed()) if (me != null && mc.currentScreen == null) ClientPlayNetworking.send(new CatForm.SetPayload(1, true, 0, 0, 0, 0));
        // the light orbs drifting around every cat
        for (var pl : mc.world.getPlayers()) {
            Look l = of(pl);
            if (l == null || (l.flags() & 8) == 0 || pl.isInvisible() || pl.squaredDistanceTo(p) > 48 * 48) continue;
            if (pl == p && mc.options.getPerspective().isFirstPerson() && pl.age % 3 != 0) continue;
            float t = (pl.age + pl.getId() * 13) * 0.05f;
            for (int k = 0; k < 3; k++) {
                double a = t + k * Math.PI * 2 / 3;
                double r = 0.8 + 0.15 * Math.sin(t * 1.7 + k);
                double x = pl.getX() + Math.cos(a) * r, y = pl.getY() + 1.3 + Math.sin(t * 1.3 + k * 2) * 0.35, z = pl.getZ() + Math.sin(a) * r;
                mc.world.addParticle(dust(k == 1 ? 0xE8F8FF : 0xBFEFFF, 1.1f), x, y, z, 0, 0, 0);
                if (pl.age % 9 == k) mc.world.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.005, 0);
            }
        }
        if (me == null) { wasJump = mc.options.jumpKey.isPressed(); return; }
        boolean jump = mc.options.jumpKey.isPressed();
        // pounce: sneak + jump from the ground
        if (jump && !wasJump && p.isSneaking() && p.isOnGround()) {
            Vec3d f = Vec3d.fromPolar(0, p.getYaw()).multiply(1.15);
            p.setVelocity(f.x, 0.55, f.z);
            ClientPlayNetworking.send(new CatForm.SetPayload(2, true, 0, 0, 0, 0));
            for (int i = 0; i < 6; i++) mc.world.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 0, 0.03, 0);
        }
        // climbing: hold jump against a wall
        if (jump && p.horizontalCollision && !p.isOnGround() && !p.getAbilities().flying) {
            p.setVelocity(p.getVelocity().x * 0.5, 0.22, p.getVelocity().z * 0.5);
            p.fallDistance = 0;
            if (p.age % 4 == 0) mc.world.addParticle(ParticleTypes.CRIT, p.getX(), p.getY() + 0.5, p.getZ(), 0, 0, 0);
        }
        wasJump = jump;
    }

    // ------------------------------------------------------------------ ears, tail, eyes

    static final Identifier TEX = dev.chaossuper.ChaosSuper.id("textures/entity/cat_parts.png");

    public static class Feature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
        private ModelPart ear, earInner, earRim, seg, segRim, eye;

        public Feature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
            super(ctx);
        }

        private void build() {
            ModelData md = new ModelData();
            var r = md.getRoot();
            r.addChild("ear", ModelPartBuilder.create().uv(0, 0).cuboid(-1.5f, -3.2f, -0.5f, 3, 3.2f, 1, Dilation.NONE), ModelTransform.NONE);
            r.addChild("earInner", ModelPartBuilder.create().uv(0, 0).cuboid(-0.9f, -2.4f, -0.62f, 1.8f, 2.2f, 0.2f, Dilation.NONE), ModelTransform.NONE);
            r.addChild("earRim", ModelPartBuilder.create().uv(0, 0).cuboid(-1.6f, -3.3f, 0.45f, 3.2f, 0.35f, 0.15f, Dilation.NONE), ModelTransform.NONE);
            r.addChild("seg", ModelPartBuilder.create().uv(0, 0).cuboid(-0.9f, -0.9f, 0, 1.8f, 1.8f, 3, Dilation.NONE), ModelTransform.NONE);
            r.addChild("segRim", ModelPartBuilder.create().uv(0, 0).cuboid(-0.45f, -1.15f, 0, 0.9f, 0.3f, 3, Dilation.NONE), ModelTransform.NONE);
            r.addChild("eye", ModelPartBuilder.create().uv(0, 0).cuboid(-0.9f, -0.5f, -0.08f, 1.8f, 1f, 0.06f, Dilation.NONE), ModelTransform.NONE);
            ModelPart root = TexturedModelData.of(md, 16, 16).createModel();
            ear = root.getChild("ear"); earInner = root.getChild("earInner"); earRim = root.getChild("earRim");
            seg = root.getChild("seg"); segRim = root.getChild("segRim"); eye = root.getChild("eye");
        }

        @Override
        public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p, float limbAngle, float limbDistance,
                           float tickDelta, float age, float headYaw, float headPitch) {
            Look l = of(p);
            if (l == null || p.isInvisible()) return;
            if (ear == null) build();
            var vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(TEX));
            int fur = 0xFF000000 | l.fur(), rim = 0xFF000000 | l.rim(), acc = 0xFF000000 | l.accent();
            int ov = OverlayTexture.DEFAULT_UV;
            PlayerEntityModel<AbstractClientPlayerEntity> m = getContextModel();
            // ears (and eyes), riding the head
            if ((l.flags() & 5) != 0) {
                ms.push();
                m.head.rotate(ms);
                if ((l.flags() & 1) != 0) for (int s = -1; s <= 1; s += 2) {
                    ms.push();
                    ms.translate(s * 2.5f / 16f, -8f / 16f, 0);
                    ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s * 12f + MathHelper.sin(age * 0.07f + s) * 3f));
                    ear.render(ms, vc, light, ov, fur);
                    earInner.render(ms, vc, light, ov, acc);
                    earRim.render(ms, vc, light, ov, rim);
                    ms.pop();
                }
                if ((l.flags() & 4) != 0) {
                    var ev = vcp.getBuffer(RenderLayer.getEyes(TEX));
                    for (int s = -1; s <= 1; s += 2) {
                        ms.push();
                        ms.translate(s * 2f / 16f, -4f / 16f, -4.02f / 16f);
                        eye.render(ms, ev, light, ov, acc);
                        ms.pop();
                    }
                }
                ms.pop();
            }
            // the tail: eight segments from the small of the back, drooping then curling up, swishing as you move
            if ((l.flags() & 2) != 0) {
                ms.push();
                m.body.rotate(ms);
                ms.translate(0, 10.5f / 16f, 2.1f / 16f);
                float move = Math.min(1f, limbDistance * 1.4f);
                float swish = age * (0.12f + move * 0.25f);
                for (int i = 0; i < 8; i++) {
                    float pitch = i == 0 ? -40f + move * 30f : 9f + move * 2f;
                    float yaw = MathHelper.sin(swish - i * 0.55f) * (6f + i * 1.2f) * (0.6f + move * 0.6f);
                    ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
                    ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
                    float sc = 1f - i * 0.05f;
                    ms.push();
                    ms.scale(sc, sc, 1f);
                    seg.render(ms, vc, light, ov, fur);
                    segRim.render(ms, vc, light, ov, i >= 6 ? acc : rim);
                    ms.pop();
                    ms.translate(0, 0, 2.8f / 16f);
                }
                ms.pop();
            }
        }
    }
}
