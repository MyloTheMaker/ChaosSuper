package cc.sighs.gravityengine.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;

/** Fabric port of NeoForge's AttachmentType (entities only), saved under "gravityengine:attachments". */
public final class AttachmentType<T> {
    static final List<AttachmentType<?>> ALL = new ArrayList<>();

    String id;
    private final Function<IAttachmentHolder, T> factory;
    private final IAttachmentSerializer<Tag, T> serializer;
    final boolean copyOnDeath;

    private AttachmentType(Function<IAttachmentHolder, T> factory, IAttachmentSerializer<Tag, T> serializer, boolean copyOnDeath) {
        this.factory = factory;
        this.serializer = serializer;
        this.copyOnDeath = copyOnDeath;
    }

    T create(IAttachmentHolder holder) {
        return factory.apply(holder);
    }

    public static <T> Builder<T> builder(Function<IAttachmentHolder, T> factory) {
        return new Builder<>(factory);
    }

    public static <T> Builder<T> builder(Supplier<T> factory) {
        return new Builder<>(h -> factory.get());
    }

    /** For data that saves and loads itself. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <S extends Tag, T extends INBTSerializable<S>> Builder<T> serializable(Supplier<T> factory) {
        Builder<T> b = new Builder<>(h -> factory.get());
        b.serializer = (IAttachmentSerializer) new IAttachmentSerializer<S, T>() {
            @Override public T read(IAttachmentHolder holder, S tag, HolderLookup.Provider r) {
                T t = factory.get();
                t.deserializeNBT(r, tag);
                return t;
            }
            @Override public S write(T a, HolderLookup.Provider r) {
                return a.serializeNBT(r);
            }
        };
        return b;
    }

    public static final class Builder<T> {
        private final Function<IAttachmentHolder, T> factory;
        private IAttachmentSerializer<Tag, T> serializer;
        private boolean copyOnDeath;

        Builder(Function<IAttachmentHolder, T> factory) {
            this.factory = factory;
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        public <S extends Tag> Builder<T> serialize(IAttachmentSerializer<S, T> s) {
            this.serializer = (IAttachmentSerializer) s;
            return this;
        }

        public Builder<T> copyOnDeath() {
            this.copyOnDeath = true;
            return this;
        }

        public AttachmentType<T> build() {
            return new AttachmentType<>(factory, serializer, copyOnDeath);
        }
    }

    /** Gives a type its save name (called once while registering). */
    public static <T> AttachmentType<T> register(String id, AttachmentType<T> type) {
        type.id = id;
        ALL.add(type);
        return type;
    }

    // ------------------------------------------------------------------ saving, loading, copying

    public static void save(Entity e, CompoundTag out) {
        var map = ((IAttachmentHolder) e).gravityengine$attachments();
        if (map.isEmpty()) return;
        HolderLookup.Provider r = e.registryAccess();
        CompoundTag all = new CompoundTag();
        for (AttachmentType<?> t : ALL) {
            Object v = map.get(t);
            if (v == null || t.serializer == null) continue;
            Tag tag = write(t, v, r);
            if (tag != null) all.put(t.id, tag);
        }
        if (!all.isEmpty()) out.put("gravityengine:attachments", all);
    }

    @SuppressWarnings("unchecked")
    private static <T> Tag write(AttachmentType<T> t, Object v, HolderLookup.Provider r) {
        return t.serializer.write((T) v, r);
    }

    public static void load(Entity e, CompoundTag in) {
        if (!in.contains("gravityengine:attachments")) return;
        CompoundTag all = in.getCompound("gravityengine:attachments");
        HolderLookup.Provider r = e.registryAccess();
        var map = ((IAttachmentHolder) e).gravityengine$attachments();
        for (AttachmentType<?> t : ALL) {
            if (t.serializer == null || !all.contains(t.id)) continue;
            map.put(t, t.serializer.read((IAttachmentHolder) e, all.get(t.id), r));
        }
    }

    /** A player was replaced (respawn or End return): bring over what should carry across. */
    public static void copy(Entity from, Entity to, boolean alive) {
        var src = ((IAttachmentHolder) from).gravityengine$attachments();
        var dst = ((IAttachmentHolder) to).gravityengine$attachments();
        HolderLookup.Provider r = to.registryAccess();
        for (AttachmentType<?> t : ALL) {
            Object v = src.get(t);
            if (v == null || t.serializer == null || !(alive || t.copyOnDeath)) continue;
            Tag tag = write(t, v, r);
            if (tag != null) dst.put(t, t.serializer.read((IAttachmentHolder) to, tag, r));
        }
    }
}
