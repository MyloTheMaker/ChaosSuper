package dev.chaossuper.mixin.client;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mobs in a Gravity Core field stand up along the field's up too (players are turned in SuperPoses). */
@Mixin(LivingEntityRenderer.class)
public abstract class GravityMobRenderMixin {
    @Inject(method = "setupTransforms", at = @At("HEAD"), require = 0)
    private void chaossuper$turnMob(LivingEntity e, MatrixStack m, float age, float bodyYaw, float tickDelta, float scale, CallbackInfo ci) {
        if (e instanceof PlayerEntity) return;
        var f = dev.chaossuper.space.GravityCore.fieldAt(e.getWorld(), e.getPos().add(0, e.getHeight() * 0.5, 0));
        if (f == null || f.accel().lengthSquared() < 1e-8) return;
        var up = f.accel().normalize().multiply(-1);
        if (up.y > 0.999) return;
        m.multiply(new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) up.x, (float) up.y, (float) up.z));
    }
}
