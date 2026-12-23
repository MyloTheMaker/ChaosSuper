package dev.chaossuper.mixin.client;

import dev.chaossuper.client.SuperPoses;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Super poses for players (runs before PlayerEntityModel copies the limbs onto the sleeves and pants). */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void chaossuper$superPose(LivingEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw,
                                      float headPitch, CallbackInfo ci) {
        if (entity instanceof PlayerEntity && !dev.chaossuper.client.ModelCompat.emoting(entity)) SuperPoses.apply((BipedEntityModel<?>) (Object) this, entity, limbAngle, limbDistance, animationProgress);
    }
}
