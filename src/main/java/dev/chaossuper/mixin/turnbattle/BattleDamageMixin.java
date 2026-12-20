package dev.chaossuper.mixin.turnbattle;

import com.pixelcite.turnbattle.BattleManager;
import java.util.UUID;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Turnbattle battles: while Super, hits destroy rings instead of battle HP (as many as the damage). Run out of rings
 * and you drop out of Super, and the rest of the hit lands. Get downed and you fall out of Super too.
 */
@Mixin(value = BattleManager.class, remap = false)
public abstract class BattleDamageMixin {
    @ModifyVariable(method = "applyDownableDamage", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static float chaossuper$ringsFirst(float amount, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) UUID id,
                                               @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) PlayerManager players) {
        ServerPlayerEntity p = players == null ? null : players.getPlayer(id);
        return dev.chaossuper.compat.TurnbattleBoost.battleHit(p, amount);
    }

    @Inject(method = "applyDownableDamage", at = @At("TAIL"), require = 0)
    private static void chaossuper$downedEndsSuper(com.pixelcite.turnbattle.BattleState state, UUID id, float amount, PlayerManager players, CallbackInfo ci) {
        if (players != null && BattleManager.isPlayerDowned(id)) dev.chaossuper.compat.TurnbattleBoost.downed(players.getPlayer(id));
    }
}
