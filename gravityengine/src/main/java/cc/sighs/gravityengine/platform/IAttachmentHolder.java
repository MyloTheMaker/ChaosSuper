package cc.sighs.gravityengine.platform;

import java.util.Map;

/**
 * Fabric port of NeoForge's attachment holder: data objects kept on an entity, saved with it and (optionally)
 * copied to a player's respawned self. Entity gets this interface (Loom interface injection + EntityAttachmentsMixin).
 */
public interface IAttachmentHolder {
    default Map<AttachmentType<?>, Object> gravityengine$attachments() {
        throw new UnsupportedOperationException("attachments are only on entities");
    }

    @SuppressWarnings("unchecked")
    default <T> T getData(AttachmentType<T> type) {
        return (T) gravityengine$attachments().computeIfAbsent(type, k -> type.create(this));
    }

    @SuppressWarnings("unchecked")
    default <T> T getExistingDataOrNull(AttachmentType<T> type) {
        return (T) gravityengine$attachments().get(type);
    }

    default <T> boolean hasData(AttachmentType<T> type) {
        return gravityengine$attachments().containsKey(type);
    }

    default <T> void setData(AttachmentType<T> type, T value) {
        gravityengine$attachments().put(type, value);
    }

    default <T> T removeData(AttachmentType<T> type) {
        @SuppressWarnings("unchecked") T t = (T) gravityengine$attachments().remove(type);
        return t;
    }
}
