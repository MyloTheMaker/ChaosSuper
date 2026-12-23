package cc.sighs.gravityengine.platform.neo;

import java.lang.annotation.*;

/** Fabric port: marks the original NeoForge event handlers (wired explicitly in FabricEvents). */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SubscribeEvent {}
