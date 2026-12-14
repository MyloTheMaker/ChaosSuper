package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.WarpRingBlockEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/** The "Sonic world" extras: the snowboard, Warp Rings, ring loss and Fake Chaos Emeralds. */
public final class Sonic {
    private Sonic() {}

    public static final EntityType<SnowboardEntity> SNOWBOARD = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("snowboard"),
        EntityType.Builder.<SnowboardEntity>create(SnowboardEntity::new, SpawnGroup.MISC).dimensions(1.2f, 0.2f).maxTrackingRange(10)
            .build("snowboard"));

    public static void init() {
        // a 1-Up: the next death is cancelled
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof net.minecraft.server.network.ServerPlayerEntity p) || !p.hasStatusEffect(dev.chaossuper.ModEffects.EXTRA_LIFE)) return true;
            if (source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
            p.removeStatusEffect(dev.chaossuper.ModEffects.EXTRA_LIFE);
            p.setHealth(p.getMaxHealth() * 0.5f);
            p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.RESISTANCE, 60, 4));
            p.getServerWorld().spawnParticles(net.minecraft.particle.ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.6, 0.4, 0.3);
            p.getServerWorld().playSound(null, p.getBlockPos(), net.minecraft.sound.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                net.minecraft.sound.SoundCategory.PLAYERS, 1f, 1.3f);
            p.sendMessage(net.minecraft.text.Text.translatable("message.chaossuper.one_up_used").formatted(net.minecraft.util.Formatting.GREEN), true);
            return false;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            RingLoss.tick(server);
            WarpRingBlockEntity.flush(server);
        });
    }
}
