package cc.sighs.gravityengine.platform.neo;

import net.minecraft.world.level.Level;

public final class LevelTickEvent {
    private LevelTickEvent() {}
    public record Post(Level getLevel) {}
}
