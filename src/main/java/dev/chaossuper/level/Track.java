package dev.chaossuper.level;

import dev.chaossuper.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Boost-style running tracks. A Track block carries you along the way its arrows point, building you up to a fast
 * run; double-tap left or right on a track to quick-step a lane over. The Track Paver lays a five-wide road (three
 * track lanes and two kerbs) under you as you run, following the way you're heading.
 */
public final class Track {
    private Track() {}

    /** Top speed a track builds you up to (blocks per tick). */
    public static final double TOP = 1.15;

    public static class TrackBlock extends Block {
        public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

        public TrackBlock(Settings s) {
            super(s);
            setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
        }

        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getPlacementState(ItemPlacementContext ctx) {
            return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing());
        }

        @Override
        public void onSteppedOn(World w, BlockPos pos, BlockState state, Entity e) {
            // players move themselves (client side); everything else is pushed by the server
            if (e instanceof PlayerEntity p ? w.isClient && p.isMainPlayer() && !p.isSneaking() : !w.isClient && e.isOnGround()) carry(e, state.get(FACING));
            super.onSteppedOn(w, pos, state, e);
        }
    }

    /** Pulls you up to speed along the track, and keeps you from drifting off the way it runs. */
    static void carry(Entity e, Direction d) {
        Vec3d v = e.getVelocity();
        double along = v.x * d.getOffsetX() + v.z * d.getOffsetZ();
        double side = d.getAxis() == Direction.Axis.X ? v.z : v.x;
        double top = e instanceof PlayerEntity p && dev.chaossuper.power.SuperForms.isActive(p) ? TOP * 1.5 : TOP;
        double next = along < top ? Math.min(top, along + 0.09) : along;
        side *= 0.85;
        e.setVelocity(d.getAxis() == Direction.Axis.X ? new Vec3d(d.getOffsetX() * next, v.y, side) : new Vec3d(side, v.y, d.getOffsetZ() * next));
    }

    /** Lays track under you while you run with it in hand (creative, or with Track blocks in your inventory). */
    public static class PaverItem extends Item {
        public PaverItem(Settings s) {
            super(s);
        }

        @Override
        public void inventoryTick(ItemStack st, World w, Entity e, int slot, boolean selected) {
            if (w.isClient || !selected || !(e instanceof PlayerEntity p) || !on(st)) return;
            Vec3d v = p.getVelocity();
            if (v.horizontalLengthSquared() < 0.01) return;
            Direction d = Direction.getFacing(v.x, 0, v.z);
            BlockPos under = BlockPos.ofFloored(p.getX(), p.getY() - 0.5, p.getZ());
            Direction side = d.rotateYClockwise();
            for (int i = -2; i <= 2; i++) {
                BlockPos at = under.offset(side, i);
                BlockState cur = w.getBlockState(at);
                if (cur.getHardness(w, at) < 0 || cur.isOf(ModBlocks.TRACK) && cur.get(TrackBlock.FACING) == d) continue;
                BlockState put = Math.abs(i) == 2 ? ModBlocks.TRACK_KERB.getDefaultState() : ModBlocks.TRACK.getDefaultState().with(TrackBlock.FACING, d);
                if (cur.isOf(put.getBlock()) && Math.abs(i) == 2) continue;
                if (!p.isCreative()) {
                    int slotT = p.getInventory().getSlotWithStack(new ItemStack(ModBlocks.TRACK.asItem()));
                    if (slotT < 0) {
                        p.sendMessage(Text.translatable("message.chaossuper.paver.empty").formatted(Formatting.RED), true);
                        return;
                    }
                    p.getInventory().getStack(slotT).decrement(1);
                }
                w.setBlockState(at, put);
                for (int up = 1; up <= 2; up++) if (!w.getBlockState(at.up(up)).isAir() && w.getBlockState(at.up(up)).getHardness(w, at.up(up)) >= 0
                    && w.getBlockState(at.up(up)).getCollisionShape(w, at.up(up)).isEmpty()) w.setBlockState(at.up(up), Blocks.AIR.getDefaultState());
            }
        }

        static boolean on(ItemStack st) {
            var c = st.get(net.minecraft.component.DataComponentTypes.CUSTOM_DATA);
            return c != null && c.copyNbt().getBoolean("On");
        }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (!w.isClient) {
                boolean now = !on(st);
                net.minecraft.component.type.NbtComponent.set(net.minecraft.component.DataComponentTypes.CUSTOM_DATA, st, n -> n.putBoolean("On", now));
                p.sendMessage(Text.translatable(now ? "message.chaossuper.paver.on" : "message.chaossuper.paver.off").formatted(Formatting.AQUA), true);
            }
            return TypedActionResult.success(st, w.isClient);
        }

        @Override
        public boolean hasGlint(ItemStack st) {
            return on(st);
        }

        @Override
        public void appendTooltip(ItemStack st, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
            tip.add(Text.translatable("tooltip.chaossuper.track_paver").formatted(Formatting.GRAY));
        }
    }
}
