package dev.chaossuper.client;

import dev.chaossuper.compat.Vivecraft;
import java.lang.reflect.Method;
import net.minecraft.client.MinecraftClient;

/** Client-only Vivecraft checks (kept out of compat.Vivecraft so servers never load client classes). */
public final class VivecraftClient {
    private VivecraftClient() {}

    /** Is the local player in VR right now? (Camera effects step aside.) */
    public static boolean localVR() {
        if (!Vivecraft.LOADED) return false;
        var mc = MinecraftClient.getInstance();
        if (mc.player != null && Vivecraft.isVR(mc.player)) return true;
        try {
            Method m = Vivecraft.clientActive();
            if (m != null) return (boolean) m.invoke(m.getDeclaringClass().getField("INSTANCE").get(null));
        } catch (Throwable ignored) {
        }
        return false;
    }
}
