package cc.sighs.gravityengine.platform.neo;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public record EntityJoinLevelEvent(Entity getEntity, Level getLevel) {}
