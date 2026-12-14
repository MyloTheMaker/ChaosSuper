package dev.chaossuper.compat;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import java.lang.reflect.Method;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

/**
 * Optional compat with Soulbound: Turnbattle and DeltaItems. Everything is looked up by reflection, so neither mod is
 * needed to build or run ChaosSuper; when one is missing (or changes) these quietly return the "not there" answer.
 */
public final class Compat {
    private Compat() {}

    public static boolean turnbattle;
    public static boolean deltaitems;
    private static Method isInBattle;
    private static Method isDarkWorld;

    public static void init() {
        FabricLoader fl = FabricLoader.getInstance();
        turnbattle = fl.isModLoaded("turnbattle");
        deltaitems = fl.isModLoaded("deltaitems");
        if (turnbattle) {
            try {
                isInBattle = Class.forName("com.pixelcite.turnbattle.BattleManager").getMethod("isInBattle", UUID.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                ChaosSuper.LOGGER.info("[ChaosSuper] Turnbattle found, but not its battle check ({}); battle compat off", e.toString());
            }
            try {
                isDarkWorld = Class.forName("com.pixelcite.turnbattle.DarkFountainManager").getMethod("isDarkWorld", RegistryKey.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                ChaosSuper.LOGGER.info("[ChaosSuper] Turnbattle found, but not its Dark World check ({})", e.toString());
            }
        }
        if (turnbattle || deltaitems) {
            ChaosSuper.LOGGER.info("[ChaosSuper] compat on for:{}{}", turnbattle ? " Turnbattle" : "", deltaitems ? " DeltaItems" : "");
        }
    }

    /** Whether the player is in a Turnbattle battle right now. */
    public static boolean inBattle(ServerPlayerEntity p) {
        if (isInBattle == null) return false;
        try {
            return (boolean) isInBattle.invoke(null, p.getUuid());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Whether a world is a Dark World (Turnbattle's own check, plus DeltaItems' dimensions when that's switched on). */
    public static boolean isDarkWorld(RegistryKey<World> key) {
        if (deltaitems && Config.get().compat.deltaitemsDimensionsAreDarkWorlds && key.getValue().getNamespace().equals("deltaitems")) return true;
        if (isDarkWorld == null) return false;
        try {
            return (boolean) isDarkWorld.invoke(null, key);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return key.getValue().toString().startsWith("turnbattle:dark_world_");
        }
    }
}
