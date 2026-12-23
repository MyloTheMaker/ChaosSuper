package cc.sighs.gravityengine.mixin;

import cc.sighs.gravityengine.platform.PlatformHooks;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric port of NeoForge's PlayerTickEvent.Pre/Post. */
@Mixin(Player.class)
public abstract class PlatformPlayerTickMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void gravityengine$tickPre(CallbackInfo ci) {
        if (PlatformHooks.playerTickPre != null) PlatformHooks.playerTickPre.accept((Player) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void gravityengine$tickPost(CallbackInfo ci) {
        if (PlatformHooks.playerTickPost != null) PlatformHooks.playerTickPost.accept((Player) (Object) this);
    }
}
