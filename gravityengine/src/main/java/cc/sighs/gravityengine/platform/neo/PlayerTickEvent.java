package cc.sighs.gravityengine.platform.neo;

import net.minecraft.world.entity.player.Player;

public final class PlayerTickEvent {
    private PlayerTickEvent() {}
    public record Pre(Player getEntity) {}
    public record Post(Player getEntity) {}
}
