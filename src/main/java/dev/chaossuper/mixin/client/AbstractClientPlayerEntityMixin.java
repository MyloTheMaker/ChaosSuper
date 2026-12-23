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
        AbstractClientPlayerEntity self = (AbstractClientPlayerEntity) (Object) this;
        SkinTextures s = cir.getReturnValue();
        // a disguised Mimic wears their target's skin (glitching now and then)
        SkinTextures mimic = dev.chaossuper.client.MimicClient.skin(self, s);
        if (mimic != null) {
            s = mimic;
            cir.setReturnValue(s);
        }
        FormSkinsClient.Entry e = FormSkinsClient.active(self);
        if (e == null) return;
        cir.setReturnValue(new SkinTextures(e.texture(), null, s.capeTexture(), s.elytraTexture(),
            e.slim() ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE, false));
    }

    @Inject(method = "getFovMultiplier", at = @At("RETURN"), cancellable = true)
    private void chaossuper$speedFov(CallbackInfoReturnable<Float> cir) {
        if ((Object) this == net.minecraft.client.MinecraftClient.getInstance().player)
            cir.setReturnValue(dev.chaossuper.client.fx.Visuals.fovKick(cir.getReturnValue()));
    }
}
