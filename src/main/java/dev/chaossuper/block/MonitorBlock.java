package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.ModEffects;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * Item monitors: break one for what's on its screen. Rings come from the loot table; the others give an effect:
 * Speed Shoes (Speed III), Shield (absorption), Invincibility (immune to damage, sparkling) or a 1-Up (the next death
 * is cancelled).
 */
public class MonitorBlock extends Block {
    public enum Kind { RINGS, SPEED, SHIELD, INVINCIBLE, ONE_UP, FLAME, BUBBLE, LIGHTNING }

    private static final VoxelShape SHAPE = Block.createCuboidShape(2, 0, 2, 14, 15, 14);
    private final Kind kind;

    public MonitorBlock(Settings settings) {
        this(Kind.RINGS, settings);
    }

    public MonitorBlock(Kind kind, Settings settings) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return createCodec(MonitorBlock::new);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient && world instanceof ServerWorld sw) {
            double x = pos.getX() + 0.5, y = pos.getY() + 0.6, z = pos.getZ() + 0.5;
            sw.spawnParticles(ParticleTypes.POOF, x, y, z, 12, 0.3, 0.3, 0.3, 0.05);
            dev.chaossuper.sonic.Sfx.play(sw, null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, "monitor_break", SoundCategory.BLOCKS, 0.4f, 1.8f);
            switch (kind) {
                case SPEED -> {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 400, 2));
                    sw.playSound(null, pos, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.PLAYERS, 1f, 1.6f);
                }
                case SHIELD -> {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 1200, 1));
                    sw.playSound(null, pos, SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1f, 1.4f);
                }
                case INVINCIBLE -> {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 300, 4));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 300, 0, false, false, false));
                    sw.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 1.8f);
                }
                case ONE_UP -> {
                    player.addStatusEffect(new StatusEffectInstance(ModEffects.EXTRA_LIFE, 24000, 0));
                    player.sendMessage(Text.translatable("message.chaossuper.one_up").formatted(Formatting.GREEN, Formatting.BOLD), true);
                    sw.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.8f, 1.6f);
                }
                case FLAME, BUBBLE, LIGHTNING -> dev.chaossuper.sonic.Shields.give(player, kind);
                default -> {
                }
            }
        }
        return super.onBreak(world, pos, state, player);
    }
}
