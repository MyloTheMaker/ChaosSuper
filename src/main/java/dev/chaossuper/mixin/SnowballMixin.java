package dev.chaossuper.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Snowball fights in the festive season: a hit chills (a moment's slowness, a puff of snow and frost). */
@Mixin(SnowballEntity.class)
public abstract class SnowballMixin {
    @Inject(method = "onEntityHit", at = @At("TAIL"), require = 0)
    private void chaossuper$snowballFight(EntityHitResult hit, CallbackInfo ci) {
        SnowballEntity self = (SnowballEntity) (Object) this;
        if (!(self.getWorld() instanceof ServerWorld w) || !dev.chaossuper.festive.Festive.season()) return;
        if (!(hit.getEntity() instanceof LivingEntity le)) return;
        le.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 1));
        le.setFrozenTicks(Math.min(le.getMinFreezeDamageTicks() - 1, le.getFrozenTicks() + 40));
        w.spawnParticles(ParticleTypes.SNOWFLAKE, le.getX(), le.getEyeY(), le.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
    }
}
