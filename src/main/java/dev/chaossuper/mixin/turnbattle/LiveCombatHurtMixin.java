package dev.chaossuper.mixin.turnbattle;

import com.pixelcite.turnbattle.LiveCombat;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Turnbattle live combat: the same ring health while Super (hits eat rings; out of rings, out of Super). */
@Mixin(value = LiveCombat.class, remap = false)
public abstract class LiveCombatHurtMixin {
    @ModifyVariable(method = "applyHurt", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static float chaossuper$ringsFirst(float amount, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) ServerPlayerEntity p) {
        return dev.chaossuper.compat.TurnbattleBoost.battleHit(p, amount);
    }
}
