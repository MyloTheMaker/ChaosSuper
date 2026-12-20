package dev.chaossuper.villain;

import dev.chaossuper.sonic.MotobugEntity;
import dev.chaossuper.sonic.Sonic;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** Tools for players who'd rather be the mad scientist: badnik kits and animal capsules. */
public final class VillainItems {
    private VillainItems() {}

    /** Builds a Motobug loyal to you: it attacks anyone else (and monsters near you), never you or your other badniks. */
    public static class BadnikKit extends Item {
        public BadnikKit(Settings s) {
            super(s);
        }

        @Override
        public ActionResult useOnBlock(ItemUsageContext ctx) {
            if (!(ctx.getWorld() instanceof ServerWorld w) || ctx.getPlayer() == null) return ActionResult.SUCCESS;
            BlockPos at = ctx.getBlockPos().offset(ctx.getSide());
            Entity e = Sonic.MOTOBUG.spawn(w, at, SpawnReason.SPAWN_EGG);
            if (e instanceof MotobugEntity m) {
                m.setMaster(ctx.getPlayer().getUuid());
                m.setCustomName(Text.translatable("entity.chaossuper.loyal_badnik", ctx.getPlayer().getName()));
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.3, 0.3, 0.3, 0.2);
                w.playSound(null, at, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.6f, 1.6f);
                if (!ctx.getPlayer().isCreative()) ctx.getStack().decrement(1);
            }
            return ActionResult.CONSUME;
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext c, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("item.chaossuper.badnik_kit.desc").formatted(Formatting.GRAY));
        }
    }

    /** Captures an animal (right-click it), and lets it out again wherever you right-click a block. */
    public static class AnimalCapsule extends Item {
        public AnimalCapsule(Settings s) {
            super(s);
        }

        private static NbtCompound held(ItemStack s) {
            NbtCompound n = s.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
            return n.contains("Captured") ? n.getCompound("Captured") : null;
        }

        @Override
        public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
            if (!(entity instanceof AnimalEntity) || held(stack) != null) return ActionResult.PASS;
            if (!(user.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
            NbtCompound data = new NbtCompound();
            entity.saveSelfNbt(data);
            data.remove("UUID");
            ItemStack full = stack.copyWithCount(1);
            NbtCompound n = new NbtCompound();
            n.put("Captured", data);
            full.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
            full.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.chaossuper.animal_capsule.full", entity.getType().getName())
                .styled(st -> st.withItalic(false)));
            w.spawnParticles(ParticleTypes.POOF, entity.getX(), entity.getBodyY(0.5), entity.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
            w.playSound(null, entity.getBlockPos(), SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 1f, 0.6f);
            entity.discard();
            stack.decrement(1);
            if (!user.getInventory().insertStack(full)) user.dropItem(full, false);
            return ActionResult.CONSUME;
        }

        @Override
        public ActionResult useOnBlock(ItemUsageContext ctx) {
            NbtCompound data = held(ctx.getStack());
            if (data == null) return ActionResult.PASS;
            if (!(ctx.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
            BlockPos at = ctx.getBlockPos().offset(ctx.getSide());
            Entity e = EntityType.loadEntityWithPassengers(data, w, ent -> {
                ent.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, ent.getYaw(), ent.getPitch());
                return ent;
            });
            if (e == null) return ActionResult.FAIL;
            w.spawnEntity(e);
            w.spawnParticles(ParticleTypes.POOF, e.getX(), e.getBodyY(0.5), e.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
            ItemStack empty = new ItemStack(this);
            ctx.getStack().decrement(1);
            if (ctx.getPlayer() != null && !ctx.getPlayer().getInventory().insertStack(empty)) ctx.getPlayer().dropItem(empty, false);
            return ActionResult.CONSUME;
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext c, List<Text> tooltip, TooltipType type) {
            NbtCompound d = held(stack);
            if (d == null) tooltip.add(Text.translatable("item.chaossuper.animal_capsule.desc").formatted(Formatting.GRAY));
            else {
                EntityType<?> t = Registries.ENTITY_TYPE.get(Identifier.tryParse(d.getString("id")));
                tooltip.add(Text.translatable("item.chaossuper.animal_capsule.holding", t.getName()).formatted(Formatting.YELLOW));
            }
        }
    }
}
