package dev.chaossuper.gear;

import dev.chaossuper.config.Config;
import dev.chaossuper.power.SuperForms;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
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
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * Shadow's Inhibitor Ring. Use it to throw a Chaos Spear: a bolt of yellow chaos energy that strikes the first thing
 * in its path. Each one costs rings (free and twice as strong while you're Super).
 */
public class InhibitorRingItem extends Item {
    public InhibitorRingItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(user instanceof ServerPlayerEntity p) || !(world instanceof ServerWorld w)) return TypedActionResult.success(stack, true);
        Config.Gear c = Config.get().gear;
        boolean sup = SuperForms.isActive(p);
        if (!sup && !SuperForms.takeRings(p, c.chaosSpearRingCost)) {
            p.sendMessage(Text.translatable("message.chaossuper.chaos_spear.rings", c.chaosSpearRingCost).formatted(Formatting.RED), true);
            return TypedActionResult.fail(stack);
        }
        p.getItemCooldownManager().set(this, 12);
        Vec3d from = p.getEyePos();
        Vec3d dir = dev.chaossuper.compat.Vivecraft.aim(p);
        double range = 32;
        Vec3d to = from.add(dir.multiply(range));
        BlockHitResult block = w.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        if (block.getType() != HitResult.Type.MISS) to = block.getPos();
        EntityHitResult ent = ProjectileUtil.raycast(p, from, to, new Box(from, to).expand(1), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator(),
            from.squaredDistanceTo(to));
        Vec3d end = ent != null ? ent.getPos() : to;
        // the spear's trail
        double len = end.distanceTo(from);
        DustParticleEffect gold = new DustParticleEffect(new Vector3f(1f, 0.85f, 0.2f), 1.2f);
        for (double d = 0.8; d < len; d += 0.35) {
            Vec3d at = from.add(dir.multiply(d)).add(0, -0.2, 0);
            w.spawnParticles(gold, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
        }
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 14, 0.2, 0.2, 0.2, 0.4);
        w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EVOKER_CAST_SPELL, SoundCategory.PLAYERS, 0.8f, 1.8f);
        w.playSound(null, p.getBlockPos(), SoundEvents.ITEM_TRIDENT_THROW.value(), SoundCategory.PLAYERS, 1f, 1.4f);
        if (ent != null) {
            Entity e = ent.getEntity();
            float dmg = (float) (c.chaosSpearDamage * (sup ? 2 : 1));
            e.damage(p.getDamageSources().indirectMagic(p, p), dmg);
            e.addVelocity(dir.x * 0.4, 0.15, dir.z * 0.4);
            e.velocityModified = true;
            w.playSound(null, e.getBlockPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.PLAYERS, 0.5f, 1.8f);
        }
        return TypedActionResult.success(stack, false);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.inhibitor_ring", Config.get().gear.chaosSpearRingCost).formatted(Formatting.GRAY));
    }
}
