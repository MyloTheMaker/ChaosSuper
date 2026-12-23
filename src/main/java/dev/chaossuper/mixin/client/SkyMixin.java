package dev.chaossuper.mixin.client;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sky Projectors: their sky replaces the vanilla one (and fades over it at the edge of their reach). */
@Mixin(WorldRenderer.class)
public abstract class SkyMixin {
    @Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$projectedSky(Matrix4f view, Matrix4f proj, float delta, Camera cam, boolean fog, Runnable fogCb, CallbackInfo ci) {
        if (dev.chaossuper.client.SkyClient.weight() >= 0.999f) {
            dev.chaossuper.client.SkyClient.render(view);
            ci.cancel();
        }
    }

    @Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At("TAIL"), require = 0)
    private void chaossuper$projectedSkyFade(Matrix4f view, Matrix4f proj, float delta, Camera cam, boolean fog, Runnable fogCb, CallbackInfo ci) {
        float w = dev.chaossuper.client.SkyClient.weight();
        if (w > 0 && w < 0.999f) dev.chaossuper.client.SkyClient.render(view);
    }
}
