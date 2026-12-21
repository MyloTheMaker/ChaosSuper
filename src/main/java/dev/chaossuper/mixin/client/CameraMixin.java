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
    @org.spongepowered.asm.mixin.Final @Shadow private org.joml.Quaternionf rotation;
    @org.spongepowered.asm.mixin.Final @Shadow private org.joml.Vector3f horizontalPlane;
    @org.spongepowered.asm.mixin.Final @Shadow private org.joml.Vector3f verticalPlane;
    @org.spongepowered.asm.mixin.Final @Shadow private org.joml.Vector3f diagonalPlane;

    /** Gravity Core fields: the whole view turns with your "up", so walking round a planet looks right. */
    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void chaossuper$gravityView(net.minecraft.world.BlockView area, Entity focused, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (focused != net.minecraft.client.MinecraftClient.getInstance().player || !dev.chaossuper.client.GravityClient.viewActive()) return;
        org.joml.Quaternionf frame = dev.chaossuper.client.GravityClient.frame(tickDelta);
        rotation.premul(frame);
        frame.transform(horizontalPlane);
        frame.transform(verticalPlane);
        frame.transform(diagonalPlane);
        // the eye sits "above" the middle of you, by your own up
        Vec3d center = focused.getLerpedPos(tickDelta).add(0, focused.getHeight() * 0.5, 0);
        org.joml.Vector3f up = frame.transform(new org.joml.Vector3f(0, 1, 0));
        double eye = focused.getStandingEyeHeight() - focused.getHeight() * 0.5;
        Vec3d at = center.add(up.x * eye, up.y * eye, up.z * eye);
        if (thirdPerson) {
            org.joml.Vector3f back = rotation.transform(new org.joml.Vector3f(0, 0, inverseView ? -4 : 4));
            at = at.add(back.x, back.y, back.z);
        }
        setPos(at.x, at.y, at.z);
    }

    /** The optional 3D-Sonic chase camera. */
    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void chaossuper$sonicCam(net.minecraft.world.BlockView area, Entity focused, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (!dev.chaossuper.client.SonicCam.active(focused)) return;
        double[] c = dev.chaossuper.client.SonicCam.place(focused, tickDelta);
        setRotation((float) c[0], (float) c[1]);
        setPos(c[2], c[3], c[4]);
    }

    /** Switching bodies through the Machine menu: the view climbs into the sky and drops into the new body. */
    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void chaossuper$switchCam(CallbackInfo ci) {
        if (!dev.chaossuper.client.SwitchCam.active()) return;
        Vec3d at = getPos();
        setRotation(getYaw(), dev.chaossuper.client.SwitchCam.pitch(getPitch()));
        setPos(at.x, at.y + dev.chaossuper.client.SwitchCam.lift(), at.z);
    }
}
