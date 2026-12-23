package dev.chaossuper.mixin.client;

import dev.chaossuper.client.CurvedView;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Curved gravity: tilts the view (after Gravity Changer has set it) so it follows the real curve of a planet. */
@Mixin(Camera.class)
public abstract class CameraCurveMixin {
    @Shadow private Quaternionf rotation;
    @Shadow private Vector3f horizontalPlane;
    @Shadow private Vector3f verticalPlane;
    @Shadow private Vector3f diagonalPlane;
    @Shadow private float pitch;

    @Inject(method = "update", at = @At("TAIL"))
    private void chaossuper$curve(BlockView area, Entity focused, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        Quaternionf tilt = CurvedView.tilt(focused, rotation, pitch, tickDelta);
        if (tilt == null) return;
        rotation.premul(tilt);
        new Vector3f(0, 0, -1).rotate(rotation, horizontalPlane);
        new Vector3f(0, 1, 0).rotate(rotation, verticalPlane);
        new Vector3f(-1, 0, 0).rotate(rotation, diagonalPlane);
    }
}
