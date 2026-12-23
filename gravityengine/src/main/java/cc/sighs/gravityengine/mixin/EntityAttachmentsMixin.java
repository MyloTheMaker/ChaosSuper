package cc.sighs.gravityengine.mixin;

import cc.sighs.gravityengine.platform.AttachmentType;
import cc.sighs.gravityengine.platform.IAttachmentHolder;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fabric port: gives every entity NeoForge-style attachment storage, saved and loaded with the entity. */
@Mixin(Entity.class)
public abstract class EntityAttachmentsMixin implements IAttachmentHolder {
    @Unique private final Map<AttachmentType<?>, Object> gravityengine$data = new IdentityHashMap<>();

    @Override
    public Map<AttachmentType<?>, Object> gravityengine$attachments() {
        return gravityengine$data;
    }

    @Inject(method = "saveWithoutId", at = @At("RETURN"))
    private void gravityengine$saveAttachments(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        AttachmentType.save((Entity) (Object) this, tag);
    }

    @Inject(method = "load", at = @At("RETURN"))
    private void gravityengine$loadAttachments(CompoundTag tag, CallbackInfo ci) {
        AttachmentType.load((Entity) (Object) this, tag);
    }
}
