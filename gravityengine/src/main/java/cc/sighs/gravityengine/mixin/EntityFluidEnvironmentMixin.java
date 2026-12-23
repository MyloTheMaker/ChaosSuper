package cc.sighs.gravityengine.mixin;

import cc.sighs.gravityengine.gravity.collision.*;
import cc.sighs.gravityengine.gravity.integration.MovementEnvironmentCapture;
import cc.sighs.gravityengine.gravity.minecraft.GravityFrameAccess;
import cc.sighs.gravityengine.gravity.minecraft.math.MinecraftMathAdapter;
import cc.sighs.gravityengine.gravity.policy.GravityInfluencePolicy;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Captured physical fluid geometry feeds native fluid metadata. Native baseTick
 * still owns splash, extinguishing, drowning, damage, swimming and cooldowns. */
@Mixin(Entity.class)
public abstract class EntityFluidEnvironmentMixin {
    // Fabric port: vanilla keeps fluid heights by tag (water, lava) rather than NeoForge FluidTypes
    @Shadow protected Object2DoubleMap<net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid>> fluidHeight;
    @Shadow protected boolean wasEyeInWater;
    @org.spongepowered.asm.mixin.Final @Shadow private java.util.Set<net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid>> fluidOnEyes;
    @Shadow public abstract boolean isEyeInFluid(net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> tag);

    @WrapMethod(method = "updateInWaterStateAndDoFluidPushing", require = 1)
    private boolean gravityengine$fluidMetadataScope(Operation<Boolean> original) {
        var entity=(Entity)(Object)this;
        if(!(entity instanceof LivingEntity actor) || actor.isPassenger() || actor.noPhysics
                || !GravityInfluencePolicy.usesCustomLocomotion(actor)) return original.call();
        MovementEnvironmentCapture.Snapshot snapshot;
        try { snapshot=MovementEnvironmentCapture.captureOrCurrent(actor); }
        catch(CollisionSceneCoverageException | CollisionComplexityLimitException unavailable) {
            cc.sighs.gravityengine.gravity.debug.CollisionCoverageDiagnostics.report(actor,unavailable);
            return actor.isInWater(); // Native maps have not been cleared; absence was not established.
        }
        try(var scope=MovementEnvironmentCapture.open(actor,snapshot)) { return original.call(); }
    }

    @WrapMethod(method = "updateFluidHeightAndDoFluidPushing", require = 1)
    private boolean gravityengine$physicalFluidFlow(net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> tag, double speed,
                                                     Operation<Boolean> original) {
        var entity=(Entity)(Object)this;
        if(!(entity instanceof LivingEntity actor) || actor.isPassenger() || actor.noPhysics
                || !GravityInfluencePolicy.usesCustomLocomotion(actor)) return original.call(tag,speed);
        MovementEnvironmentCapture.Snapshot snapshot;
        try { snapshot=MovementEnvironmentCapture.captureOrCurrent(actor); }
        catch(CollisionSceneCoverageException | CollisionComplexityLimitException unavailable) {
            // Expected missing evidence defers this update without an impulse or partial map write.
            cc.sighs.gravityengine.gravity.debug.CollisionCoverageDiagnostics.report(actor,unavailable);
            return fluidHeight.getDouble(tag)>0;
        }
        var update=MovementEnvironmentCapture.fluidUpdate(actor,snapshot,tag);
        // No partial metadata or current impulse is committed before every region was captured.
        actor.setDeltaMovement(update.velocity());
        double height=update.heights().getOrDefault(tag,0.0);
        fluidHeight.put(tag,height);
        return height>0;
    }

    @WrapMethod(method = "updateFluidOnEyes", require = 1)
    private void gravityengine$physicalEyeFluid(Operation<Void> original) {
        var entity=(Entity)(Object)this;
        if(!(entity instanceof LivingEntity actor) || actor.isPassenger() || actor.noPhysics
                || !GravityInfluencePolicy.usesCustomLocomotion(actor)) { original.call();return; }
        MovementEnvironmentCapture.Snapshot snapshot;
        try { snapshot=MovementEnvironmentCapture.captureOrCurrent(actor); }
        catch(CollisionSceneCoverageException | CollisionComplexityLimitException unavailable) {
            cc.sighs.gravityengine.gravity.debug.CollisionCoverageDiagnostics.report(actor,unavailable);return;
        }
        var eye=MinecraftMathAdapter.toVec3d(actor.getEyePosition());
        wasEyeInWater=isEyeInFluid(net.minecraft.tags.FluidTags.WATER);
        fluidOnEyes.clear();
        for(var region:snapshot.fluids()) {
            if(region.contains(eye)) {
                region.state().getTags().forEach(fluidOnEyes::add);break;
            }
        }
    }
}
