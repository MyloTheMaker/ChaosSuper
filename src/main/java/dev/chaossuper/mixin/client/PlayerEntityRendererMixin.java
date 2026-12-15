package dev.chaossuper.mixin.client;

import dev.chaossuper.client.SuperPoses;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.render.VertexConsumerProvider;

/** Whole-body Super animation: leaning into flight, the homing-attack spin, the transformation spin. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(method = "setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V",
        at = @At("TAIL"))
    private void chaossuper$superBody(AbstractClientPlayerEntity player, MatrixStack matrices, float animationProgress, float bodyYaw,
                                      float tickDelta, float scale, CallbackInfo ci) {
        SuperPoses.body(player, matrices, tickDelta);
    }

    /** A player who has become a robot is drawn as their robot body. */
    @Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at = @At("HEAD"), cancellable = true)
    private void chaossuper$machineBody(AbstractClientPlayerEntity player, float yaw, float tickDelta, MatrixStack matrices,
                                        VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        if (dev.chaossuper.client.MachineClient.render(player, yaw, tickDelta, matrices, vcp, light)) ci.cancel();
    }
}
