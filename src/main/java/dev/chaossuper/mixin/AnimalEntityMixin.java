package dev.chaossuper.mixin;

import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animals bred in the Past leave descendants in the Present. */
@Mixin(AnimalEntity.class)
public abstract class AnimalEntityMixin {
    @Inject(method = "breed(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/passive/AnimalEntity;Lnet/minecraft/entity/passive/PassiveEntity;)V",
        at = @At("HEAD"), require = 0)
    private void chaossuper$bredInThePast(ServerWorld world, AnimalEntity other, PassiveEntity baby, CallbackInfo ci) {
        dev.chaossuper.time.TimeRipples.bred(world, (AnimalEntity) (Object) this);
    }
}
