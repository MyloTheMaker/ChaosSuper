package dev.chaossuper.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.chaossuper.power.SuperForms;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Super hits harder and shrugs hits off: every hit on a living thing passes through {@link SuperForms#modifyDamage}. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {
    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float chaossuper$scaleDamage(float amount, @Local(argsOnly = true) DamageSource source) {
        float a = SuperForms.modifyDamage((LivingEntity) (Object) this, source, amount);
        return dev.chaossuper.sonic.RingLoss.onHurt((LivingEntity) (Object) this, source, a);
    }
}
