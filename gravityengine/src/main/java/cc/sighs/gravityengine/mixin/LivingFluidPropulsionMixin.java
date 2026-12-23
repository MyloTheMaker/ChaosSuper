package cc.sighs.gravityengine.mixin;

import cc.sighs.gravityengine.gravity.minecraft.GravityFrameAccess;
import cc.sighs.gravityengine.gravity.minecraft.math.MinecraftMathAdapter;
import cc.sighs.gravityengine.gravity.policy.GravityInfluencePolicy;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Swimming up and down follow assigned gravity (Fabric port: vanilla jumpInLiquid / goDownInWater). */
@Mixin(net.minecraft.world.entity.LivingEntity.class)
public abstract class LivingFluidPropulsionMixin {
    @WrapOperation(method = {"jumpInLiquid", "goDownInWater"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;"), require = 2, allow = 2)
    private Vec3 gravityengine$fluidPropulsion(Vec3 velocity,double x,double y,double z,Operation<Vec3> original) {
        var entity=(net.minecraft.world.entity.LivingEntity)(Object)this;
        var impulse=new Vec3(x,y,z);
        if (GravityInfluencePolicy.usesCustomLocomotion(entity))
            impulse=MinecraftMathAdapter.toMinecraft(GravityFrameAccess.authoritativeFrame(entity)
                    .localToWorld(MinecraftMathAdapter.toVec3d(impulse)));
        return original.call(velocity,impulse.x,impulse.y,impulse.z);
    }
}
