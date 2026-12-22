package dev.chaossuper.mixin;

import dev.chaossuper.space.GravityBody;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Players in a sideways Gravity Core field: the hitbox and eyes turn with their up. */
@Mixin(Entity.class)
public abstract class GravityBodyMixin {
    @Inject(method = "calculateBoundingBox", at = @At("RETURN"), cancellable = true, require = 0)
    private void chaossuper$turnBox(CallbackInfoReturnable<Box> cir) {
        Entity e = (Entity) (Object) this;
        Vec3d up = GravityBody.up(e);
        if (up != null) cir.setReturnValue(GravityBody.box(e, up));
    }

    @Inject(method = "getEyePos", at = @At("RETURN"), cancellable = true, require = 0)
    private void chaossuper$turnEyes(CallbackInfoReturnable<Vec3d> cir) {
        Entity e = (Entity) (Object) this;
        Vec3d up = GravityBody.up(e);
        if (up != null) cir.setReturnValue(e.getPos().add(up.multiply(e.getStandingEyeHeight())));
    }

    @Inject(method = "getCameraPosVec", at = @At("RETURN"), cancellable = true, require = 0)
    private void chaossuper$turnCameraPos(float delta, CallbackInfoReturnable<Vec3d> cir) {
        Entity e = (Entity) (Object) this;
        Vec3d up = GravityBody.up(e);
        if (up != null) cir.setReturnValue(e.getLerpedPos(delta).add(up.multiply(e.getStandingEyeHeight())));
    }
}
