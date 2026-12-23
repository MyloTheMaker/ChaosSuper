package cc.sighs.gravityengine.platform;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.entity.player.Player;

/** Hooks the Fabric port fires from its own mixins (set by the client initializer; null on servers). */
public final class PlatformHooks {
    private PlatformHooks() {}

    public static Consumer<Player> playerTickPre, playerTickPost;
    /** (new player, old player) after the client's player object was replaced by a respawn. */
    public static BiConsumer<Player, Player> clientClone;
}
