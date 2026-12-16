package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.ModItems;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * The EMP Grenade: thrown, it bursts on impact into an electromagnetic pulse. Comet bots in range are knocked out for
 * 10 seconds (and anyone piloting one is cut off), robot bodies have their blaster, jetpack and shield jammed and
 * stagger, projections flicker, and badniks, drones, the Chrome Comet and golems take heavy damage. Living things
 * that aren't machines are left alone.
 */
public final class Emp {
    private Emp() {}

    public static final double RADIUS = 7.0;
    public static final int STUN = 200;

    public static final EntityType<Grenade> GRENADE = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("emp_grenade"),
        EntityType.Builder.<Grenade>create(Grenade::new, SpawnGroup.MISC).dimensions(0.25f, 0.25f)
            .maxTrackingRange(4).trackingTickInterval(10).build("emp_grenade"));

    public static void init() {
        GRENADE.getTranslationKey();
    }

    /** The pulse. */
    public static void burst(ServerWorld w, Vec3d at, Entity thrower) {
        w.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.NEUTRAL, 1.5f, 0.6f);
        w.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.NEUTRAL, 0.8f, 1.8f);
        w.spawnParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        // an expanding ring of blue static
        DustParticleEffect blue = new DustParticleEffect(new Vector3f(0.35f, 0.75f, 1f), 1.4f);
        for (int i = 0; i < 72; i++) {
            double a = i * (Math.PI * 2 / 72);
            for (double r = 1.5; r <= RADIUS; r += 1.8) {
                w.spawnParticles(blue, at.x + Math.cos(a) * r, at.y + 0.3, at.z + Math.sin(a) * r, 1, 0, 0.05, 0, 0);
            }
        }
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 80, RADIUS / 3, 1, RADIUS / 3, 0.4);
        List<Entity> hit = w.getOtherEntities(thrower, new Box(at, at).expand(RADIUS), e -> e.squaredDistanceTo(at) <= RADIUS * RADIUS);
        ServerPlayerEntity by = thrower instanceof ServerPlayerEntity sp ? sp : null;
        for (Entity e : hit) {
            var src = by != null ? w.getDamageSources().indirectMagic(thrower, by) : w.getDamageSources().magic();
            if (e instanceof CometBotEntity b) {
                b.emp(STUN);
                b.damage(src, 4f);
            } else if (e instanceof ServerPlayerEntity p) {
                if (MachineForm.isMind(p)) MachineForm.emp(p, STUN);
                if (Pilot.linked(p)) Pilot.end(p, "message.chaossuper.pilot.emp");
            } else if (e instanceof ChromeCometEntity c) {
                c.damage(src, 14f);
                c.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 3));
            } else if (mechanical(e) && e instanceof LivingEntity le) {
                le.damage(src, 10f);
                le.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 6));
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, le.getX(), le.getBodyY(0.5), le.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
            }
        }
        // a bot piloted from out here still loses its link if the bot was caught in the pulse (handled by emp());
        // and a pilot standing in the pulse is cut off from a bot far away (handled above)
    }

    /** Badniks, Eggman's drones and golems: things the pulse fries. */
    private static boolean mechanical(Entity e) {
        return e instanceof dev.chaossuper.sonic.MotobugEntity || e instanceof dev.chaossuper.movie.EggmanDroneEntity
            || e instanceof IronGolemEntity || e instanceof SnowGolemEntity;
    }

    /** The grenade in flight. */
    public static class Grenade extends ThrownItemEntity {
        public Grenade(EntityType<? extends Grenade> type, World world) {
            super(type, world);
        }

        public Grenade(World world, LivingEntity owner) {
            super(GRENADE, owner, world);
        }

        @Override
        protected Item getDefaultItem() {
            return ModItems.EMP_GRENADE;
        }

        @Override
        public void tick() {
            super.tick();
            if (getWorld() instanceof ServerWorld w && age % 2 == 0) {
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.05);
            }
        }

        @Override
        protected void onCollision(HitResult hit) {
            super.onCollision(hit);
            if (getWorld() instanceof ServerWorld w && !isRemoved()) {
                burst(w, getPos(), getOwner());
                discard();
            }
        }
    }

    /** The item: throw it. */
    public static class GrenadeItem extends Item {
        public GrenadeItem(Settings settings) {
            super(settings);
        }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 0.6f, 0.8f);
            if (!world.isClient) {
                Grenade g = new Grenade(world, user);
                g.setItem(stack);
                g.setVelocity(user, user.getPitch(), user.getYaw(), 0f, 1.2f, 1f);
                world.spawnEntity(g);
            }
            user.getItemCooldownManager().set(this, 20);
            stack.decrementUnlessCreative(1, user);
            return TypedActionResult.success(stack, world.isClient());
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("tooltip.chaossuper.emp_grenade").formatted(Formatting.GRAY));
        }
    }

    static int ticks(float seconds) {
        return MathHelper.ceil(seconds * 20);
    }
}
