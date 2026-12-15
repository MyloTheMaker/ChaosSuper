package dev.chaossuper.mixin.client;

import dev.chaossuper.client.PilotClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** While piloting, the view turns with your mouse at full frame rate instead of waiting for the bot to turn. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getYaw(F)F"), require = 0)
    private float chaossuper$pilotYaw(Entity focused, float tickDelta) {
        return PilotClient.yaw(focused, tickDelta, focused.getYaw(tickDelta));
    }

    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getPitch(F)F"), require = 0)
    private float chaossuper$pilotPitch(Entity focused, float tickDelta) {
        return PilotClient.pitch(focused, tickDelta, focused.getPitch(tickDelta));
    }
}
