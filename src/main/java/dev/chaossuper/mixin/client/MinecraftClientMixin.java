package dev.chaossuper.mixin.client;

import dev.chaossuper.client.PilotClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While piloting a bot, attack is the bot's attack, and your own hands do nothing (no mining, no using items). */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void chaossuper$pilotAttack(CallbackInfoReturnable<Boolean> cir) {
        if (PilotClient.active()) {
            PilotClient.attack();
            cir.setReturnValue(false);
        } else if (dev.chaossuper.client.SwingClient.blocksAttack()) cir.setReturnValue(false);
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void chaossuper$pilotUse(CallbackInfo ci) {
        if (PilotClient.active() || dev.chaossuper.client.SwingClient.blocksUse()) ci.cancel();
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void chaossuper$pilotMine(boolean breaking, CallbackInfo ci) {
        if (PilotClient.active() || dev.chaossuper.client.SwingClient.blocksAttack()) ci.cancel();
    }
}
