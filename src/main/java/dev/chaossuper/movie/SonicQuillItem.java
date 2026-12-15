package dev.chaossuper.movie;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.sonic.MotobugEntity;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * One of Sonic's quills, crackling with the energy that blacked out the Pacific Northwest. Use it to let out a burst of
 * blue lightning: it arcs to every hostile thing nearby, knocks it back and slows it, and fries Badniks outright.
 */
public class SonicQuillItem extends Item {
    private static final Vector3f BLUE = new Vector3f(0.3f, 0.7f, 1f), WHITE = new Vector3f(0.85f, 0.95f, 1f);

    public SonicQuillItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        user.getItemCooldownManager().set(this, Math.max(1, Config.sonic().quillCooldownSeconds) * 20);
        if (!(world instanceof ServerWorld w)) return TypedActionResult.success(stack, true);
        double radius = Config.sonic().quillRadius;
        Vec3d c = user.getPos().add(0, 1, 0);
        w.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.PLAYERS, 1.2f, 1.7f);
        w.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1f, 0.6f);
        // the burst: rings of blue sparks racing outward
        for (int ring = 1; ring <= (int) radius; ring++) {
            int n = 10 + ring * 5;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, c.x + Math.cos(a) * ring, c.y - 0.6, c.z + Math.sin(a) * ring, 1, 0, 0.05, 0, 0.02);
            }
        }
        w.spawnParticles(new DustParticleEffect(BLUE, 2f), c.x, c.y, c.z, 40, 0.6, 0.8, 0.6, 0);
        List<LivingEntity> hit = w.getEntitiesByClass(LivingEntity.class, user.getBoundingBox().expand(radius), e -> e != user && e.isAlive()
            && !e.isSpectator() && !(e instanceof PlayerEntity) && !(e instanceof TameableEntity t && user.getUuid().equals(t.getOwnerUuid()))
            && (e instanceof net.minecraft.entity.mob.Monster || e instanceof MotobugEntity || e instanceof EggmanDroneEntity)
            && e.squaredDistanceTo(user) <= radius * radius && user.canSee(e));
        for (LivingEntity e : hit) {
            bolt(w, c, e.getBoundingBox().getCenter());
            boolean badnik = e instanceof MotobugEntity || e instanceof EggmanDroneEntity;
            e.damage(w.getDamageSources().playerAttack(user), badnik ? 1000f : (float) Config.sonic().quillDamage);
            Vec3d away = e.getPos().subtract(user.getPos()).normalize().multiply(1.1);
            e.addVelocity(away.x, 0.45, away.z);
            e.velocityModified = true;
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
        }
        if (user instanceof ServerPlayerEntity p) ChaosSuper.grant(p, "sonic_quill");
        stack.damage(1, user, hand == Hand.MAIN_HAND ? net.minecraft.entity.EquipmentSlot.MAINHAND : net.minecraft.entity.EquipmentSlot.OFFHAND);
        return TypedActionResult.success(stack, false);
    }

    /** A jagged blue bolt from a to b. */
    static void bolt(ServerWorld w, Vec3d a, Vec3d b) {
        Vec3d d = b.subtract(a);
        int steps = Math.max(4, (int) (d.length() * 3));
        Vec3d p = a;
        for (int i = 1; i <= steps; i++) {
            Vec3d next = a.add(d.multiply(i / (double) steps));
            if (i < steps) next = next.add((w.random.nextDouble() - 0.5) * 0.5, (w.random.nextDouble() - 0.5) * 0.5, (w.random.nextDouble() - 0.5) * 0.5);
            for (int k = 0; k < 3; k++) {
                Vec3d q = p.lerp(next, k / 3.0);
                w.spawnParticles(new DustParticleEffect(k == 0 ? WHITE : BLUE, 0.9f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            p = next;
        }
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, b.x, b.y, b.z, 8, 0.2, 0.2, 0.2, 0.2);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.sonic_quill").formatted(Formatting.AQUA));
    }
}
