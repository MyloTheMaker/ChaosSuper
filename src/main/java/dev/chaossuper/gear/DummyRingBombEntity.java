package dev.chaossuper.gear;

import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

/** Tails' Dummy Ring Bomb in flight: it looks like a ring until it hits something. */
public class DummyRingBombEntity extends ThrownItemEntity {
    public DummyRingBombEntity(EntityType<? extends DummyRingBombEntity> type, World world) {
        super(type, world);
    }

    public DummyRingBombEntity(World world, LivingEntity owner) {
        super(Gear.RING_BOMB, owner, world);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.DUMMY_RING_BOMB;
    }

    @Override
    protected void onCollision(HitResult hit) {
        super.onCollision(hit);
        if (getWorld() instanceof ServerWorld w && !isRemoved()) {
            Config.Gear c = Config.get().gear;
            w.createExplosion(this, getX(), getY(), getZ(), (float) c.ringBombPower,
                c.ringBombBreaksBlocks ? World.ExplosionSourceType.TNT : World.ExplosionSourceType.NONE);
            w.spawnParticles(ParticleTypes.WAX_OFF, getX(), getY(), getZ(), 20, 0.5, 0.5, 0.5, 0.5);
            discard();
        }
    }
}
