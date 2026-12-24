package dev.chaossuper.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Under a Sky Projector the fog takes the projected horizon colour, so the land fades into the new sky. */
@Mixin(BackgroundRenderer.class)
public abstract class SkyFogMixin {
    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private static void chaossuper$projectedFog(CallbackInfo ci) {
        float[] t = dev.chaossuper.client.IncursionClient.tint();
        if (t != null) {
            red = MathHelper.lerp(t[3], red, t[0]);
            green = MathHelper.lerp(t[3], green, t[1]);
            blue = MathHelper.lerp(t[3], blue, t[2]);
            RenderSystem.clearColor(red, green, blue, 0f);
        }
        float[] h = dev.chaossuper.client.SkyClient.horizon();
        if (h == null) return;
        float w = dev.chaossuper.client.SkyClient.weight();
        red = MathHelper.lerp(w, red, h[0]);
        green = MathHelper.lerp(w, green, h[1]);
        blue = MathHelper.lerp(w, blue, h[2]);
        RenderSystem.clearColor(red, green, blue, 0f);
    }
}
