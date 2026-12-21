package dev.chaossuper.mixin;

import dev.chaossuper.personality.Mimic;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ...and in the player list. */
@Mixin(ServerPlayerEntity.class)
public abstract class MimicListNameMixin {
    @Inject(method = "getPlayerListName", at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$mimicListName(CallbackInfoReturnable<Text> cir) {
        String name = Mimic.nameOf(((ServerPlayerEntity) (Object) this).getUuid());
        if (name != null) cir.setReturnValue(Text.literal(name));
    }
}
