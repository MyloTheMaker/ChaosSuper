package cc.sighs.gravityengine.platform.neo;

import net.minecraft.server.MinecraftServer;

public record ServerStoppedEvent(MinecraftServer getServer) {}
