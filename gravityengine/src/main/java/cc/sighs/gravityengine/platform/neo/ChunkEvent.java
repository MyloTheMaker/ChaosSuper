package cc.sighs.gravityengine.platform.neo;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;

public final class ChunkEvent {
    private ChunkEvent() {}
    public record Load(LevelAccessor getLevel, ChunkAccess getChunk) {}
    public record Unload(LevelAccessor getLevel, ChunkAccess getChunk) {}
}
