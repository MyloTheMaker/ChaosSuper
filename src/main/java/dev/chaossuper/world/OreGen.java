package dev.chaossuper.world;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;

/** Chaos ore: in the Overworld, and (optionally) in every modded biome, including DeltaItems' Dark Worlds. */
public final class OreGen {
    private OreGen() {}

    public static final RegistryKey<PlacedFeature> ORE = RegistryKey.of(RegistryKeys.PLACED_FEATURE, ChaosSuper.id("ore_chaos"));
    public static final RegistryKey<PlacedFeature> ORE_MODDED = RegistryKey.of(RegistryKeys.PLACED_FEATURE, ChaosSuper.id("ore_chaos_modded"));

    public static void init() {
        if (Config.get().world.chaosOre) {
            BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES, ORE);
        }
        if (Config.get().world.chaosOreInModdedDimensions) {
            BiomeModifications.addFeature(ctx -> !ctx.getBiomeKey().getValue().getNamespace().equals("minecraft")
                    && !ctx.getBiomeKey().getValue().getNamespace().equals(ChaosSuper.MOD_ID),
                GenerationStep.Feature.UNDERGROUND_ORES, ORE_MODDED);
        }
    }
}
