package dev.chaossuper.client;

import com.mojang.authlib.GameProfile;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.robot.RobotBody;
import dev.chaossuper.robot.RobotDesign;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Draws a Comet robot in its design's colours with a glowing visor and core, or, when the design wears a Minecraft
 * skin, as that player's skin on a player body.
 */
public class RobotRenderer<T extends MobEntity & RobotBody> extends MobEntityRenderer<T, RobotModel<T>> {
    public static final Identifier TEXTURE = ChaosSuper.id("textures/entity/comet_robot.png");
    private static final RenderLayer GLOW = RenderLayer.getEyes(TEXTURE);

    private final SkinBody<T> wide, slim;

    public RobotRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new RobotModel<>(ctx.getPart(RobotModel.LAYER)), 0.45f);
        addFeature(new FeatureRenderer<>(this) {
            @Override
            public void render(MatrixStack m, VertexConsumerProvider vcp, int light, T e, float limbAngle, float limbDistance, float tickDelta,
                               float animationProgress, float headYaw, float headPitch) {
                // the visor, core and thrusters glow in the dark
                getContextModel().renderGroup(m, vcp.getBuffer(GLOW), 0xF000F0, OverlayTexture.DEFAULT_UV, 0xFFFFFFFF, RobotModel.GLOW);
            }
        });
        addFeature(new CustomPartFeature<>(this));
        wide = new SkinBody<>(ctx, false);
        slim = new SkinBody<>(ctx, true);
    }

    @Override
    public Identifier getTexture(T e) {
        return TEXTURE;
    }

    /** Draws the robot's extras (glowing parts, custom parts) on the model as it's currently posed. */
    public void renderFeatures(T e, MatrixStack m, VertexConsumerProvider vcp, int light, float limbAngle, float limbDistance, float tickDelta,
                               float animationProgress, float headYaw, float headPitch) {
        for (var f : features) f.render(m, vcp, light, e, limbAngle, limbDistance, tickDelta, animationProgress, headYaw, headPitch);
    }

    /** A design that wears a Minecraft skin instead of robot parts: that skin's texture (else null). */
    public static Identifier skinTexture(RobotDesign d) {
        return d.useSkin && !d.skin.isEmpty() ? Skins.get(d.skin).texture() : null;
    }

    @Override
    public void render(T e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        RobotDesign d = e.robotDesign();
        if (d.useSkin && !d.skin.isEmpty()) {
            SkinTextures skin = Skins.get(d.skin);
            (skin.model() == SkinTextures.Model.SLIM ? slim : wide).draw(e, skin.texture(), yaw, tickDelta, m, vcp, light);
            return;
        }
        super.render(e, yaw, tickDelta, m, vcp, light);
    }

    @Override
    protected void setupTransforms(T e, MatrixStack m, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        super.setupTransforms(e, m, animationProgress, bodyYaw, tickDelta, scale);
        if (e.robotPose() == RobotBody.DASH) {
            m.translate(0, 0.9, 0);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(70f));
            m.translate(0, -0.9, 0);
        } else if (e.robotPose() == RobotBody.HOVER) {
            m.translate(0, 0.06 * MathHelper.sin(animationProgress * 0.12f), 0);
        }
    }

    /** The player-skin look: a normal player body wearing the skin. */
    private static final class SkinBody<T extends MobEntity & RobotBody> extends LivingEntityRenderer<T, PlayerEntityModel<T>> {
        private Identifier tex;

        SkinBody(EntityRendererFactory.Context ctx, boolean slim) {
            super(ctx, new PlayerEntityModel<>(ctx.getPart(slim ? EntityModelLayers.PLAYER_SLIM : EntityModelLayers.PLAYER), slim), 0.5f);
        }

        void draw(T e, Identifier texture, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
            tex = texture;
            render(e, yaw, tickDelta, m, vcp, light);
        }

        @Override
        public Identifier getTexture(T e) {
            return tex;
        }

        @Override
        protected boolean hasLabel(T e) {
            return e.hasCustomName() && e.isCustomNameVisible();
        }
    }

    /** Skins by player name, looked up once each (the default skin until it arrives, or if the name doesn't exist). */
    static final class Skins {
        private static final Map<String, SkinTextures> CACHE = new HashMap<>();
        private static final Map<String, Boolean> ASKED = new HashMap<>();

        static SkinTextures get(String name) {
            String key = name.toLowerCase(java.util.Locale.ROOT);
            SkinTextures s = CACHE.get(key);
            if (s != null) return s;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (ASKED.putIfAbsent(key, true) == null) {
                SkullBlockEntity.fetchProfileByName(name).thenAccept(p -> p.ifPresent(profile ->
                    mc.getSkinProvider().fetchSkinTextures(profile).thenAccept(t -> mc.execute(() -> CACHE.put(key, t)))));
            }
            return net.minecraft.client.util.DefaultSkinHelper.getSkinTextures(java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes()));
        }
    }
}
