package dev.chaossuper.mixin.client;

import dev.chaossuper.client.SuperPoses;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whole-body Super animation: leaning into flight, the homing-attack spin, the transformation spin. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(method = "setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V",
        at = @At("TAIL"))
    private void chaossuper$superBody(AbstractClientPlayerEntity player, MatrixStack matrices, float animationProgress, float bodyYaw,
                                      float tickDelta, float scale, CallbackInfo ci) {
        SuperPoses.body(player, matrices, tickDelta);
    }

    /** A player in a robot body: their skin is hidden (RobotBodyFeature draws the robot, posed like them). */
    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void chaossuper$hideSkin(AbstractClientPlayerEntity player, CallbackInfo ci) {
        if (dev.chaossuper.client.MachineClient.hidesSkin(player)) ((PlayerEntityRenderer) (Object) this).getModel().setVisible(false);
    }

    /** A robot body whose design wears a Minecraft skin: the player is drawn with that skin. */
    @Inject(method = "getTexture(Lnet/minecraft/client/network/AbstractClientPlayerEntity;)Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
    private void chaossuper$designSkin(AbstractClientPlayerEntity player, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.util.Identifier> cir) {
        net.minecraft.util.Identifier skin = dev.chaossuper.client.MachineClient.skinTexture(player);
        if (skin != null) cir.setReturnValue(skin);
    }
}
