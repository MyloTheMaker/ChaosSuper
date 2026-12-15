package dev.chaossuper.movie;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.world.biome.BiomeKeys;

/** Things from the Sonic movies: the bag of rings, Sonic's quill and its blue lightning, Robotnik's drones. */
public final class Movie {
    private Movie() {}

    public static final EntityType<PortalRingEntity> PORTAL_RING = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("portal_ring"),
        EntityType.Builder.<PortalRingEntity>create(PortalRingEntity::new, SpawnGroup.MISC).dimensions(0.4f, 0.4f).maxTrackingRange(8)
            .trackingTickInterval(5).build("portal_ring"));

    public static final EntityType<EggmanDroneEntity> DRONE = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("eggman_drone"),
        EntityType.Builder.<EggmanDroneEntity>create(EggmanDroneEntity::new, SpawnGroup.MONSTER).dimensions(0.7f, 0.6f).maxTrackingRange(10)
            .build("eggman_drone"));

    public static final EntityType<dev.chaossuper.robot.ChromeCometEntity> CHROME_COMET = Registry.register(Registries.ENTITY_TYPE,
        ChaosSuper.id("chrome_comet"), EntityType.Builder.<dev.chaossuper.robot.ChromeCometEntity>create(dev.chaossuper.robot.ChromeCometEntity::new,
            SpawnGroup.MONSTER).dimensions(0.8f, 1.9f).makeFireImmune().maxTrackingRange(12).build("chrome_comet"));

    public static final EntityType<dev.chaossuper.robot.CometBotEntity> COMET_BOT = Registry.register(Registries.ENTITY_TYPE,
        ChaosSuper.id("comet_bot"), EntityType.Builder.<dev.chaossuper.robot.CometBotEntity>create(dev.chaossuper.robot.CometBotEntity::new,
            SpawnGroup.MISC).dimensions(0.7f, 1.9f).maxTrackingRange(10).build("comet_bot"));

    public static void init() {
        FabricDefaultAttributeRegistry.register(COMET_BOT, dev.chaossuper.robot.CometBotEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DRONE, EggmanDroneEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CHROME_COMET, dev.chaossuper.robot.ChromeCometEntity.createAttributes());
        if (Config.sonic().drones) {
            BiomeModifications.addSpawn(BiomeSelectors.includeByKey(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS, BiomeKeys.DESERT,
                    BiomeKeys.SAVANNA, BiomeKeys.BADLANDS, BiomeKeys.WINDSWEPT_HILLS, BiomeKeys.MEADOW),
                SpawnGroup.MONSTER, DRONE, 6, 1, 2);
        }
    }
}
