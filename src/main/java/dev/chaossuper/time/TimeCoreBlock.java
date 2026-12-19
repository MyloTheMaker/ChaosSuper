package dev.chaossuper.time;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The heart of a time machine. Right-click: pick where to go. Sneak + right-click (or a redstone pulse): go. */
public class TimeCoreBlock extends Block {
    public static final MapCodec<TimeCoreBlock> CODEC = createCodec(TimeCoreBlock::new);
    /** Destination era: 0 Present, 1 Past, 2 Future (TimeTravel's era numbers). */
    public static final IntProperty TARGET = IntProperty.of("target", 0, TimeTravel.ERAS - 1);
    public static final net.minecraft.state.property.BooleanProperty POWERED = net.minecraft.state.property.Properties.POWERED;

    public TimeCoreBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(TARGET, TimeTravel.PAST_ERA).with(POWERED, false));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> b) {
        b.add(TARGET, POWERED);
    }

    static int eraOf(World w) {
        return TimeTravel.eraOf(w.getRegistryKey());
    }

    static String eraName(int era) {
        return TimeTravel.eraName(era);
    }

    /** Where it's set to go from here (never the time it's already in). */
    /** A machine can only go one step along the timeline, and only to an unlocked time. */
    private static boolean ok(ServerWorld w, int here, int t) {
        return t != here && Timeline.unlocked(w.getServer(), t) && TimeTravel.adjacent(here, t, e -> TimeTravel.branchParent(w.getServer(), e));
    }

    static int target(World w, BlockState s) {
        int t = s.get(TARGET), here = eraOf(w);
        if (!(w instanceof ServerWorld sw)) return t;
        for (int i = 0; i < TimeTravel.ERAS && !ok(sw, here, t); i++) t = (t + 1) % TimeTravel.ERAS;
        return t;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (!TimeTravel.isTimeWorld(world.getRegistryKey())) {
            player.sendMessage(Text.translatable("message.chaossuper.machine.wrong_world").formatted(Formatting.RED), true);
            return ActionResult.CONSUME;
        }
        if (player.isSneaking()) {
            TimeMachine.launch((ServerWorld) world, pos, target(world, state), (ServerPlayerEntity) player);
            return ActionResult.CONSUME;
        }
        int here = eraOf(world), next = target(world, state);
        var server = ((ServerWorld) world).getServer();
        int tries = 0;
        do next = (next + 1) % TimeTravel.ERAS; while (!ok((ServerWorld) world, here, next) && ++tries < TimeTravel.ERAS);
        world.setBlockState(pos, state.with(TARGET, next), Block.NOTIFY_ALL);
        player.sendMessage(Text.translatable("message.chaossuper.machine.target",
            Text.translatable("message.chaossuper.machine.era." + eraName(next))).formatted(Formatting.AQUA), true);
        return ActionResult.CONSUME;
    }

    @Override
    protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block block, BlockPos from, boolean notify) {
        boolean powered = world.isReceivingRedstonePower(pos);
        if (powered == state.get(POWERED)) return;
        world.setBlockState(pos, state.with(POWERED, powered), Block.NOTIFY_LISTENERS);
        if (powered && world instanceof ServerWorld sw && TimeTravel.isTimeWorld(world.getRegistryKey())) {
            TimeMachine.launch(sw, pos, target(world, state), null);
        }
    }
}
