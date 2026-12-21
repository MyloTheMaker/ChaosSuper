package dev.chaossuper.mixin.client;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In a Gravity Core field the field steers you (GravityClient): the flat-world walking and jumping step aside. */
@Mixin(LivingEntity.class)
public abstract class GravityTravelMixin {
    private boolean chaossuper$mine() {
        return (Object) this == net.minecraft.client.MinecraftClient.getInstance().player && dev.chaossuper.client.GravityClient.inField
            && !((LivingEntity) (Object) this).isTouchingWater();
    }

    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true, require = 0)
    private Vec3d chaossuper$noFlatWalking(Vec3d input) {
        return chaossuper$mine() ? Vec3d.ZERO : input;
    }

    @Inject(method = "jump", at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$noFlatJump(CallbackInfo ci) {
        if (chaossuper$mine()) ci.cancel();
    }
}
