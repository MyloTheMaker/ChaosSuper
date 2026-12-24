package dev.chaossuper.multiverse;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Immersive Portals support, by reflection (it's optional). With it installed, an incursion opens a real,
 * see-through portal: the other world itself, its land and everything moving in it, hanging upside down above you,
 * and you pass through seamlessly. Without it (or if its API has moved), incursions fall back to their own view.
 */
public final class PortalCompat {
    private PortalCompat() {}

    public static final boolean LOADED = FabricLoader.getInstance().isModLoaded("imm_ptl_core") || FabricLoader.getInstance().isModLoaded("immersive_portals");
    private static boolean warned;

    private static Method find(Class<?> c, String name, int args) {
        for (Class<?> k = c; k != null; k = k.getSuperclass())
            for (Method m : k.getDeclaredMethods())
                if (m.getName().equals(name) && m.getParameterCount() == args) { m.setAccessible(true); return m; }
        return null;
    }

    private static Object call(Object o, String name, Object... args) throws Exception {
        Method m = find(o instanceof Class<?> c ? c : o.getClass(), name, args.length);
        if (m == null) throw new NoSuchMethodException(name);
        return m.invoke(o instanceof Class<?> ? null : o, args);
    }

    private static Object quaternion(Vec3d axis, double degrees) throws Exception {
        Class<?> q = Class.forName("qouteall.q_misc_util.my_util.DQuaternion");
        return call(q, "rotationByDegrees", axis, degrees);
    }

    /**
     * A horizontal portal at `origin` (size x size), seen from below, looking into `to` at `dest`, turned upside
     * down; plus its partner on the other side. Returns {portal, partner}, or null if it couldn't.
     */
    public static Entity[] open(ServerWorld home, Vec3d origin, double size, RegistryKey<World> to, Vec3d dest) {
        if (!LOADED) return null;
        try {
            Class<?> portalClass = Class.forName("qouteall.imm_ptl.core.portal.Portal");
            @SuppressWarnings("unchecked")
            EntityType<Entity> type = (EntityType<Entity>) portalClass.getField("ENTITY_TYPE").get(null);
            Entity portal = type.create(home);
            if (portal == null) return null;
            call(portal, "setOriginPos", origin);
            call(portal, "setDestinationDimension", to);
            call(portal, "setDestination", dest);
            // width along x, height along z: the normal (x cross z) points down, so it's seen from below
            call(portal, "setOrientationAndSize", new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), size, size);
            Object rot = quaternion(new Vec3d(1, 0, 0), 180);
            try { call(portal, "setRotation", rot); } catch (NoSuchMethodException e) { call(portal, "setRotationTransformationD", rot); }
            portal.addCommandTag("chaossuper_incursion");
            home.spawnEntity(portal);
            Class<?> manip = Class.forName("qouteall.imm_ptl.core.portal.PortalManipulation");
            Entity back = (Entity) call(manip, "completeBiWayPortal", portal, type);
            if (back != null) back.addCommandTag("chaossuper_incursion");
            return new Entity[]{portal, back};
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                ChaosSuper.LOGGER.warn("Immersive Portals is installed but its portal API didn't match; incursions use their own view ({})", t.toString());
            }
            return null;
        }
    }

    /** Moves the portal (the other world sinking closer), keeping its partner pointed back at it. */
    public static void move(Entity[] pair, Vec3d origin) {
        if (pair == null) return;
        try {
            call(pair[0], "setOriginPos", origin);
            call(pair[0], "reloadAndSyncToClient");
            if (pair[1] != null) {
                call(pair[1], "setDestination", origin);
                call(pair[1], "reloadAndSyncToClient");
            }
        } catch (Throwable ignored) {
        }
    }

    public static void close(Entity[] pair) {
        if (pair == null) return;
        for (Entity e : pair) if (e != null) e.discard();
    }

    /** Clears any incursion portals left behind (say, after a crash). */
    public static void sweep(ServerWorld w) {
        if (!LOADED) return;
        for (Entity e : w.iterateEntities()) if (e.getCommandTags().contains("chaossuper_incursion")) e.discard();
    }

    public static List<String> note() {
        return LOADED ? List.of() : List.of("Install Immersive Portals to see the other world for real (land, mobs and players) and pass straight through.");
    }
}
