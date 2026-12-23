package dev.chaossuper.mixin.client;

import dev.chaossuper.client.PilotClient;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While piloting a bot, your movement keys drive the bot and your own body stays put. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void chaossuper$pilot(CallbackInfo ci) {
        PilotClient.capture((KeyboardInput) (Object) this);
        dev.chaossuper.client.HackClient.capture((KeyboardInput) (Object) this);
        dev.chaossuper.client.LevelClient.capture((KeyboardInput) (Object) this);
    }
}
