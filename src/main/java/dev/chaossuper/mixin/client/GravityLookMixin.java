package dev.chaossuper.mixin.client;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where you're looking turns with your gravity frame too, so aiming and the crosshair match the view. */
@Mixin(Entity.class)
public abstract class GravityLookMixin {
    @Inject(method = "getRotationVec", at = @At("RETURN"), cancellable = true, require = 0)
    private void chaossuper$gravityLook(float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        if ((Object) this != net.minecraft.client.MinecraftClient.getInstance().player || !dev.chaossuper.client.GravityClient.viewActive()) return;
        Vec3d v = cir.getReturnValue();
        org.joml.Vector3f r = dev.chaossuper.client.GravityClient.frame(tickDelta).transform(new org.joml.Vector3f((float) v.x, (float) v.y, (float) v.z));
        cir.setReturnValue(new Vec3d(r.x, r.y, r.z));
    }
}
