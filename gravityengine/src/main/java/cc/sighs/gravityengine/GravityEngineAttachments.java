package cc.sighs.gravityengine;

import cc.sighs.gravityengine.attitude.persistence.BodyAttitudePersistenceSerializer;
import cc.sighs.gravityengine.attitude.persistence.BodyAttitudePersistenceSlot;
import cc.sighs.gravityengine.gravity.persistence.GravityPersistenceSerializer;
import cc.sighs.gravityengine.gravity.persistence.GravityPersistenceSlot;
import cc.sighs.gravityengine.platform.AttachmentType;

/** Fabric port: same attachments as on NeoForge, on the ported attachment system. */
public final class GravityEngineAttachments {
    public static final AttachmentType<BodyAttitudePersistenceSlot> BODY_ATTITUDE_PERSISTENCE = AttachmentType.register(
            "gravityengine:body_attitude_persistence",
            AttachmentType.builder(BodyAttitudePersistenceSlot::forHolder).serialize(BodyAttitudePersistenceSerializer.INSTANCE).build());

    /** Durable gravity continuity (survives death respawn). */
    public static final AttachmentType<GravityPersistenceSlot> GRAVITY_PERSISTENCE = AttachmentType.register(
            "gravityengine:gravity_persistence",
            AttachmentType.builder(GravityPersistenceSlot::forHolder).serialize(GravityPersistenceSerializer.INSTANCE).copyOnDeath().build());


    private GravityEngineAttachments() {}

    public static void init() {}
}
