package dev.chaossuper.mixin;

import dev.chaossuper.personality.Mimic;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A disguised Mimic shows their target's name (nametag, chat, death messages); it scrambles while they glitch. */
@Mixin(PlayerEntity.class)
public abstract class MimicNameMixin {
    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$mimicName(CallbackInfoReturnable<Text> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        String name = Mimic.nameOf(self.getUuid());
        if (name == null) return;
        if (self.getWorld().isClient && Mimic.glitching.test(self.getUuid())) cir.setReturnValue(Text.literal(name).formatted(Formatting.OBFUSCATED));
        else cir.setReturnValue(Text.literal(name));
    }
}
