package dev.chaossuper.mixin.client;

import dev.chaossuper.client.MachineClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armour is shaped for a human body: it isn't drawn on a robot body (it still protects). */
@Mixin(ArmorFeatureRenderer.class)
public abstract class ArmorFeatureRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V",
        at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$robotArmor(MatrixStack m, VertexConsumerProvider vcp, int light, LivingEntity e, float a, float b, float c, float d,
                                       float f, float g, CallbackInfo ci) {
        if (e instanceof AbstractClientPlayerEntity p && MachineClient.hidesSkin(p)) ci.cancel();
    }
}
