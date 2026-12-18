package dev.chaossuper.mixin;

import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Past is the land before anyone built anything: no villages, temples or any other structures. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    @Inject(method = "setStructureStarts", at = @At("HEAD"), cancellable = true)
    private void chaossuper$noStructuresInThePast(DynamicRegistryManager reg, StructurePlacementCalculator calc, StructureAccessor accessor,
                                                  Chunk chunk, StructureTemplateManager templates, CallbackInfo ci) {
        if (((StructureAccessorAccessor) accessor).chaossuper$world() instanceof ServerWorld w
            && dev.chaossuper.time.TimeTravel.noStructures(w.getRegistryKey())) ci.cancel();
    }
}
