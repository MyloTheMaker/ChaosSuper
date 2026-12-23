package cc.sighs.gravityengine.platform.neo;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class PlayerEvent {
    private PlayerEvent() {}
    public record PlayerLoggedInEvent(Player getEntity) {}
    public record PlayerLoggedOutEvent(Player getEntity) {}
    public record PlayerRespawnEvent(Player getEntity) {}
    public record PlayerChangedDimensionEvent(Player getEntity) {}
    public record StartTracking(Player getEntity, Entity getTarget) {}
    public record StopTracking(Player getEntity, Entity getTarget) {}
    public record Clone(Player getEntity, Player getOriginal, boolean isWasDeath) {}
}
