package cc.sighs.gravityengine.mixin;

import cc.sighs.gravityengine.platform.PlatformHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric port of NeoForge's client-side PlayerEvent.Clone (fired when the local player is replaced on respawn). */
@Mixin(ClientPacketListener.class)
public abstract class PlatformClientRespawnMixin {
    @Unique private Player gravityengine$before;

    @Inject(method = "handleRespawn", at = @At("HEAD"))
    private void gravityengine$beforeRespawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
        gravityengine$before = Minecraft.getInstance().player;
    }

    @Inject(method = "handleRespawn", at = @At("TAIL"))
    private void gravityengine$afterRespawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
        Player now = Minecraft.getInstance().player;
        if (gravityengine$before != null && now != null && now != gravityengine$before && PlatformHooks.clientClone != null)
            PlatformHooks.clientClone.accept(now, gravityengine$before);
        gravityengine$before = null;
    }
}
