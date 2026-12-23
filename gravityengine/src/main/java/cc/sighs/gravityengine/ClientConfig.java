package cc.sighs.gravityengine;

import cc.sighs.gravityengine.attitude.presentation.BodyAttitudeVisualConfigSnapshot;


/** Client-only visual and diagnostic settings (Fabric port: the original defaults). */
public final class ClientConfig {
    public static volatile boolean gravityHitboxes = false;
    public static volatile boolean bodyAttitudeDebug = false;
    public static volatile cc.sighs.gravityengine.attitude.presentation.BodyAttitudeVisualConfigSnapshot
            bodyAttitudeVisual = new cc.sighs.gravityengine.attitude.presentation.BodyAttitudeVisualConfigSnapshot(1.0D, 4.0D);

    private ClientConfig() {}

    public static void refresh() {}
}
