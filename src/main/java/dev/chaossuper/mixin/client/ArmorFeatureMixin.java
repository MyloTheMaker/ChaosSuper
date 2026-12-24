package dev.chaossuper.mixin.client;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A suit with a custom texture draws that instead of the armor layers. */
@Mixin(ArmorFeatureRenderer.class)
public abstract class ArmorFeatureMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V",
        at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$suitSkin(MatrixStack ms, VertexConsumerProvider vcp, int light, LivingEntity e, float a, float b, float c, float d, float f, float g, CallbackInfo ci) {
        if (dev.chaossuper.client.SuitSkinClient.replacesArmor(e)) ci.cancel();
    }
}
