package dev.chaossuper.mixin.client;

import dev.chaossuper.client.FormSkinsClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wear your custom skin for the form you're in (and its arm shape, classic or slim). */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void chaossuper$formSkin(CallbackInfoReturnable<SkinTextures> cir) {
        FormSkinsClient.Entry e = FormSkinsClient.active((AbstractClientPlayerEntity) (Object) this);
        if (e == null) return;
        SkinTextures s = cir.getReturnValue();
        cir.setReturnValue(new SkinTextures(e.texture(), null, s.capeTexture(), s.elytraTexture(),
            e.slim() ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE, false));
    }
}
