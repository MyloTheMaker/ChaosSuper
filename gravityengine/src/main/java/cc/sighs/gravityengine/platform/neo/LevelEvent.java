package cc.sighs.gravityengine.platform.neo;

import net.minecraft.world.level.LevelAccessor;

public final class LevelEvent {
    private LevelEvent() {}
    public record Load(LevelAccessor getLevel) {}
    public record Unload(LevelAccessor getLevel) {}
}
