package dev.chaossuper.mixin.client;

import dev.chaossuper.client.fx.SonicFx;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Camera shake from hard landings and sonic booms, added where the game tilts the view when you're hurt. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "tiltViewWhenHurt", at = @At("TAIL"))
    private void chaossuper$shake(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        SonicFx.applyShake(matrices, tickDelta);
    }
}
