package dev.chaossuper.mixin.turnbattle;

import com.pixelcite.turnbattle.BattleData;
import com.pixelcite.turnbattle.BattleManager;
import com.pixelcite.turnbattle.CharStats;
import dev.chaossuper.compat.TurnbattleBoost;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Turnbattle works out every battle number (offense, defense, magic, max HP, luck, graze TP) from
 * {@code BattleManager.effectiveStatsOf}. While you're transformed this returns a boosted copy of your stats.
 */
@Mixin(value = BattleManager.class, remap = false)
public abstract class BattleManagerStatsMixin {
    @Inject(method = "effectiveStatsOf", at = @At("RETURN"), cancellable = true, require = 0)
    private static void chaossuper$superStats(UUID actor, BattleData.PlayerProgress prog, CallbackInfoReturnable<CharStats> cir) {
        CharStats s = cir.getReturnValue();
        if (s != null && actor != null) {
            CharStats boosted = TurnbattleBoost.boost(actor, s);
            if (boosted != s) cir.setReturnValue(boosted);
        }
    }
}
