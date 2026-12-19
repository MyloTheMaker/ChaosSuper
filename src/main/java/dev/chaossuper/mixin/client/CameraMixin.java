package dev.chaossuper.mixin.client;

import dev.chaossuper.client.PilotClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.util.math.Vec3d;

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

    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow public abstract Vec3d getPos();
    @Shadow public abstract float getYaw();
    @Shadow public abstract float getPitch();

    /** Switching bodies through the Machine menu: the view climbs into the sky and drops into the new body. */
    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void chaossuper$switchCam(CallbackInfo ci) {
        if (!dev.chaossuper.client.SwitchCam.active()) return;
        Vec3d at = getPos();
        setRotation(getYaw(), dev.chaossuper.client.SwitchCam.pitch(getPitch()));
        setPos(at.x, at.y + dev.chaossuper.client.SwitchCam.lift(), at.z);
    }
}
