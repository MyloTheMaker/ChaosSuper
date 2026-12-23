package dev.chaossuper.mixin.client;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In a 2D level the mouse doesn't turn you: you face whichever way you're running. */
@Mixin(Entity.class)
public abstract class LookLockMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void chaossuper$lock2d(double dx, double dy, CallbackInfo ci) {
        if (dev.chaossuper.client.LevelClient.lockLook((Entity) (Object) this)) ci.cancel();
    }
}
