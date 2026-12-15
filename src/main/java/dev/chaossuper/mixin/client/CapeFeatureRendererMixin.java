package dev.chaossuper.mixin.client;

import dev.chaossuper.client.MachineClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No cape on a robot body. */
@Mixin(CapeFeatureRenderer.class)
public abstract class CapeFeatureRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/network/AbstractClientPlayerEntity;FFFFFF)V",
        at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$robotCape(MatrixStack m, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p, float a, float b, float c,
                                      float d, float f, float g, CallbackInfo ci) {
        if (MachineClient.hidesSkin(p)) ci.cancel();
    }
}
