package cc.sighs.gravityengine.platform;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/** Fabric port of NeoForge's attachment serializer. */
public interface IAttachmentSerializer<S extends Tag, T> {
    T read(IAttachmentHolder holder, S tag, HolderLookup.Provider registries);

    @Nullable
    S write(T attachment, HolderLookup.Provider registries);
}
