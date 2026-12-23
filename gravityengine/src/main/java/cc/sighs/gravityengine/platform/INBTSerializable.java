package cc.sighs.gravityengine.platform;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.Tag;

/** Fabric port of NeoForge's INBTSerializable. */
public interface INBTSerializable<T extends Tag> {
    T serializeNBT(HolderLookup.Provider provider);

    void deserializeNBT(HolderLookup.Provider provider, T nbt);
}
