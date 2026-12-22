package dev.chaossuper.artifact;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.List;

/** Artifacts: the Warp Topaz, the Heart Crystal and the Metal Virus sample. */
public final class Artifacts {
    private Artifacts() {}

    private static void tip(List<Text> t, String key) {
        t.add(Text.translatable(key).formatted(Formatting.GRAY));
    }

    /** The Warp Topaz: cures the Metal Virus around you; sneak-use to warp a short way. */
    public static class WarpTopaz extends Item {
        public WarpTopaz(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack st = user.getStackInHand(hand);
            if (!(world instanceof ServerWorld w)) return TypedActionResult.success(st, true);
            if (user.isSneaking()) {
                Vec3d eye = user.getEyePos(), end = eye.add(user.getRotationVector().multiply(16));
                var hit = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, user));
                Vec3d to = (hit.getType() == HitResult.Type.MISS ? end : hit.getPos().subtract(user.getRotationVector().multiply(0.8))).subtract(0, 1, 0);
                w.spawnParticles(ParticleTypes.END_ROD, user.getX(), user.getY() + 1, user.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
                user.requestTeleport(to.x, to.y, to.z);
                user.fallDistance = 0;
                w.playSound(null, to.x, to.y, to.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 1.6f);
                user.getItemCooldownManager().set(this, 100);
                return TypedActionResult.success(st, false);
            }
            int cured = 0;
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, user.getBoundingBox().expand(8), MetalVirus::infected)) {
                MetalVirus.cure(e);
                cured++;
            }
            for (var op : w.getEntitiesByClass(net.minecraft.server.network.ServerPlayerEntity.class, user.getBoundingBox().expand(8), x -> true))
                if (MetalVirus.unrobot(op)) cured++;
            // and the metal it left in the ground goes back to earth
            for (var bp : net.minecraft.util.math.BlockPos.iterate(user.getBlockPos().add(-8, -4, -8), user.getBlockPos().add(8, 4, 8))) {
                var back = MetalMassBlock.cured(w.getBlockState(bp));
                if (back != null) w.setBlockState(bp, back);
            }
            w.spawnParticles(ParticleTypes.WAX_ON, user.getX(), user.getY() + 1, user.getZ(), 80, 4, 1.5, 4, 0.1);
            w.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.6f);
            user.sendMessage(Text.translatable("message.chaossuper.topaz.cured", cured).formatted(Formatting.GOLD), true);
            user.getItemCooldownManager().set(this, 600);
            return TypedActionResult.success(st, false);
        }

        @Override
        public void appendTooltip(ItemStack s, TooltipContext c, List<Text> t, TooltipType type) { tip(t, "item.chaossuper.warp_topaz.desc"); }
    }

    /** The Heart Crystal: heals you fully and wraps you in extra hearts. */
    public static class HeartCrystal extends Item {
        public HeartCrystal(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack st = user.getStackInHand(hand);
            if (!(world instanceof ServerWorld w)) return TypedActionResult.success(st, true);
            user.setHealth(user.getMaxHealth());
            user.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 1200, 1));
            user.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 1));
            w.spawnParticles(ParticleTypes.HEART, user.getX(), user.getY() + 1.5, user.getZ(), 15, 0.6, 0.6, 0.6, 0.1);
            w.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.2f, 1.2f);
            user.getItemCooldownManager().set(this, 2400);
            return TypedActionResult.success(st, false);
        }

        @Override
        public void appendTooltip(ItemStack s, TooltipContext c, List<Text> t, TooltipType type) { tip(t, "item.chaossuper.heart_crystal.desc"); }
    }

    /** A sealed sample of the Metal Virus: use it on a creature to infect it. */
    public static class VirusSample extends Item {
        public VirusSample(Settings s) { super(s); }

        @Override
        public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity target, Hand hand) {
            if (user.getWorld().isClient) return ActionResult.SUCCESS;
            if (MetalVirus.infect(target)) {
                if (!user.isCreative()) stack.decrement(1);
                return ActionResult.SUCCESS;
            }
            user.sendMessage(Text.translatable("message.chaossuper.virus.immune").formatted(Formatting.GRAY), true);
            return ActionResult.FAIL;
        }

        @Override
        public ActionResult useOnBlock(net.minecraft.item.ItemUsageContext ctx) {
            if (!(ctx.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
            if (!MetalMassBlock.infectBlock(w, ctx.getBlockPos())) return ActionResult.PASS;
            if (ctx.getPlayer() != null && !ctx.getPlayer().isCreative()) ctx.getStack().decrement(1);
            w.playSound(null, ctx.getBlockPos(), SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 1f, 0.6f);
            return ActionResult.SUCCESS;
        }

        @Override
        public void appendTooltip(ItemStack s, TooltipContext c, List<Text> t, TooltipType type) { tip(t, "item.chaossuper.metal_virus_sample.desc"); }
    }
}
