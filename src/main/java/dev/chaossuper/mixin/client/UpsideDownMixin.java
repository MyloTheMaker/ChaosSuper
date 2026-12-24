package dev.chaossuper.mixin.client;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** April Fools: everyone's upside down. */
@Mixin(LivingEntityRenderer.class)
public abstract class UpsideDownMixin {
    @Inject(method = "shouldFlipUpsideDown", at = @At("HEAD"), cancellable = true, require = 0)
    private static void chaossuper$aprilFools(LivingEntity e, CallbackInfoReturnable<Boolean> cir) {
        if (e instanceof PlayerEntity && dev.chaossuper.client.HolidayClient.aprilFools()) cir.setReturnValue(true);
    }
}
