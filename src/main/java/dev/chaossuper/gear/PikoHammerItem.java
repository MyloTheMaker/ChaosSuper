package dev.chaossuper.gear;

import dev.chaossuper.ModParticles;
import dev.chaossuper.config.Config;
import java.util.List;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Amy's Piko Piko Hammer. Hits send things flying. Hold use to wind up, let go to slam the ground: a shockwave that
 * hurts and throws back everything around you (bigger the longer you wound up). Sneak when you let go for a Hammer
 * Jump: slam the ground under your own feet and launch yourself into the air.
 */
public class PikoHammerItem extends Item {
    public PikoHammerItem(Settings settings) {
        super(settings.attributeModifiers(AttributeModifiersComponent.builder()
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, new EntityAttributeModifier(BASE_ATTACK_DAMAGE_MODIFIER_ID, 8.0,
                EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
            .add(EntityAttributes.GENERIC_ATTACK_SPEED, new EntityAttributeModifier(BASE_ATTACK_SPEED_MODIFIER_ID, -3.0,
                EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
            .build()));
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.takeKnockback(1.4, attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
        target.addVelocity(0, 0.25, 0);
        attacker.getWorld().playSound(null, target.getBlockPos(), SoundEvents.ENTITY_SLIME_JUMP, SoundCategory.PLAYERS, 1f, 1.6f);
        return true;
    }

    @Override
    public void postDamageEntity(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.damage(1, attacker, EquipmentSlot.MAINHAND);
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.SPEAR;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        user.setCurrentHand(hand);
        return TypedActionResult.consume(user.getStackInHand(hand));
    }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (!(user instanceof PlayerEntity p) || !(world instanceof ServerWorld w)) return;
        int charge = getMaxUseTime(stack, user) - remainingUseTicks;
        if (charge < 8) return;
        float k = MathHelper.clamp(charge / 30f, 0.25f, 1f);
        Config.Gear c = Config.get().gear;
        p.getItemCooldownManager().set(this, 16);
        stack.damage(2, p, p.getActiveHand() == Hand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        w.playSound(null, p.getBlockPos(), SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, SoundCategory.PLAYERS, 1f, 1.1f);
        w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_SLIME_JUMP, SoundCategory.PLAYERS, 1f, 0.7f);
        var below = w.getBlockState(p.getSteppingPos());
        if (p.isSneaking() && c.hammerJump) {
            // Hammer Jump
            Vec3d look = Vec3d.fromPolar(0, p.getYaw());
            p.setVelocity(look.x * 0.4, 1.0 + 0.6 * k, look.z * 0.4);
            p.velocityModified = true;
            p.fallDistance = 0;
            Gear.markHammerJump(p);
            w.spawnParticles(ModParticles.SHOCKWAVE, p.getX(), p.getY() + 0.05, p.getZ(), 0, 0, 2.5, 0, 1);
            return;
        }
        double radius = 2.5 + 3.5 * k;
        float dmg = (float) (c.hammerShockwaveDamage * (0.5 + k));
        w.spawnParticles(ModParticles.SHOCKWAVE, p.getX(), p.getY() + 0.05, p.getZ(), 0, 0, radius, 0, 1);
        if (!below.isAir()) {
            w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, below), p.getX(), p.getY() + 0.1, p.getZ(), (int) (30 * k) + 10,
                radius * 0.4, 0.1, radius * 0.4, 0.2);
        }
        List<LivingEntity> hit = w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(radius, 1.5, radius),
            e -> e != p && e.isAlive() && e.squaredDistanceTo(p) <= radius * radius);
        for (LivingEntity e : hit) {
            e.damage(p.getDamageSources().playerAttack(p), dmg);
            Vec3d away = e.getPos().subtract(p.getPos()).multiply(1, 0, 1);
            if (away.lengthSquared() < 1e-4) away = new Vec3d(0, 0, 1);
            away = away.normalize().multiply(0.6 + k);
            e.addVelocity(away.x, 0.45 + 0.35 * k, away.z);
            e.velocityModified = true;
        }
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.piko_piko_hammer").formatted(Formatting.GRAY));
    }
}
