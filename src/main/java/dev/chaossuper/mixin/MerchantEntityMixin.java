package dev.chaossuper.mixin;

import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.TradeOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Trade with villagers in the Past and a golden age begins (an alternate Past opens). */
@Mixin(MerchantEntity.class)
public abstract class MerchantEntityMixin {
    @Inject(method = "trade", at = @At("HEAD"), require = 0)
    private void chaossuper$tradeInThePast(TradeOffer offer, CallbackInfo ci) {
        if (((MerchantEntity) (Object) this).getWorld() instanceof ServerWorld w && w.getRegistryKey() == dev.chaossuper.time.TimeTravel.PAST) {
            dev.chaossuper.time.Timeline.traded(w.getServer());
        }
    }
}
