package dev.chaossuper.time;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.item.GemInventory;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The Time Branch: right-click to split the timeline here (you need a Time Stone on you). Once split, right-clicking
 * it takes you into the branch; inside a branch, the copy of the block takes you back to where it split from.
 * Rename the block in an anvil to name the branch.
 */
public class BranchBlock extends BlockWithEntity {
    public static final MapCodec<BranchBlock> CODEC = createCodec(BranchBlock::new);

    public BranchBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (world.getBlockEntity(pos) instanceof Entity e && stack.contains(DataComponentTypes.CUSTOM_NAME)) {
            e.name = stack.getName().getString();
            e.markDirty();
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!(world instanceof ServerWorld w) || !(player instanceof ServerPlayerEntity p)) return ActionResult.SUCCESS;
        if (!(w.getBlockEntity(pos) instanceof Entity e)) return ActionResult.CONSUME;
        if (e.branch >= 0 && Branches.get(w.getServer(), e.branch) != null) {
            TimeTravel.jump(p, TimeTravel.BRANCH_BASE + e.branch);
            return ActionResult.CONSUME;
        }
        // the copy of a branch block inside its own branch leads back to where it split from
        int here = Branches.idOf(w.getRegistryKey());
        if (here >= 0) {
            var b = Branches.get(w.getServer(), here);
            if (b != null && b.at().equals(pos)) {
                TimeTravel.jump(p, TimeTravel.eraOf(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.WORLD,
                    net.minecraft.util.Identifier.of(b.parent()))));
                return ActionResult.CONSUME;
            }
        }
        if (!TimeTravel.isTimeWorld(w.getRegistryKey()) || dev.chaossuper.multiverse.Shatterverse.of(w) != null) {
            p.sendMessage(Text.translatable("message.chaossuper.machine.wrong_world").formatted(Formatting.RED), true);
            return ActionResult.CONSUME;
        }
        if (GemInventory.of(p).time.isEmpty() && !p.isCreative()) {
            p.sendMessage(Text.translatable("message.chaossuper.branch.need_stone").formatted(Formatting.YELLOW), true);
            return ActionResult.CONSUME;
        }
        String name = defaultName(w, e);
        // set the branch up first: a screen with its name, size, weather, daylight, mobs and twist
        if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, SetupPayload.ID)) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new SetupPayload(pos, name));
        } else {
            split(p, pos, name, 3, 0, 0, true, 0, false);
        }
        return ActionResult.CONSUME;
    }

    private static String defaultName(ServerWorld w, Entity e) {
        return e.name.isEmpty() ? "Branch " + (Branches.all(w.getServer()).size() + 1) + " (from "
            + TimeTravel.eraTitle(w.getServer(), TimeTravel.eraOf(w.getRegistryKey())).getString().replaceFirst("^The ", "the ") + ")" : e.name;
    }

    /** S2C: open the branch setup screen for the block here. */
    public record SetupPayload(BlockPos pos, String name) implements net.minecraft.network.packet.CustomPayload {
        public static final Id<SetupPayload> ID = new Id<>(dev.chaossuper.ChaosSuper.id("branch_setup"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, SetupPayload> CODEC =
            net.minecraft.network.codec.PacketCodec.of((p, b) -> {
                b.writeBlockPos(p.pos());
                b.writeString(p.name());
            }, b -> new SetupPayload(b.readBlockPos(), b.readString()));
        @Override public Id<? extends net.minecraft.network.packet.CustomPayload> getId() { return ID; }
    }

    /** C2S: split the timeline at this block, set up like this. */
    public record CreatePayload(BlockPos pos, String name, int size, int weather, int daylight, boolean mobs, int twist, boolean machines)
        implements net.minecraft.network.packet.CustomPayload {
        public static final Id<CreatePayload> ID = new Id<>(dev.chaossuper.ChaosSuper.id("branch_create"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, CreatePayload> CODEC =
            net.minecraft.network.codec.PacketCodec.of((p, b) -> {
                b.writeBlockPos(p.pos());
                b.writeString(p.name(), 64);
                b.writeVarInt(p.size());
                b.writeVarInt(p.weather());
                b.writeVarInt(p.daylight());
                b.writeBoolean(p.mobs());
                b.writeVarInt(p.twist());
                b.writeBoolean(p.machines());
            }, b -> new CreatePayload(b.readBlockPos(), b.readString(64), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt(),
                b.readBoolean()));
        @Override public Id<? extends net.minecraft.network.packet.CustomPayload> getId() { return ID; }
    }

    static void split(ServerPlayerEntity p, BlockPos pos, String name, int size, int weather, int daylight, boolean mobs, int twist, boolean machines) {
        ServerWorld w = p.getServerWorld();
        if (!w.isChunkLoaded(pos) || p.squaredDistanceTo(pos.toCenterPos()) > 64 || !(w.getBlockEntity(pos) instanceof Entity e) || e.branch >= 0) return;
        if (!TimeTravel.isTimeWorld(w.getRegistryKey())) return;
        if (GemInventory.of(p).time.isEmpty() && !p.isCreative()) {
            p.sendMessage(Text.translatable("message.chaossuper.branch.need_stone").formatted(Formatting.YELLOW), true);
            return;
        }
        String clean = name.trim().isEmpty() ? defaultName(w, e) : name.trim();
        if (clean.length() > 48) clean = clean.substring(0, 48);
        int id = Branches.create(w, pos, clean, size, weather, daylight, mobs, twist, machines, p.getUuidAsString());
        if (id >= 0 && p instanceof net.minecraft.server.network.ServerPlayerEntity sp) dev.chaossuper.hero.Wardens.variance(sp, 4);
        if (id < 0) {
            p.sendMessage(Text.translatable("message.chaossuper.branch.full", Branches.MAX).formatted(Formatting.RED), true);
            return;
        }
        e.branch = id;
        e.markDirty();
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 80, 0.4, 0.8, 0.4, 0.2);
        w.spawnParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 40, 0.2, 1.5, 0.2, 0.05);
        w.playSound(null, pos, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, 0.6f, 1.6f);
        w.getServer().getPlayerManager().broadcast(Text.translatable("message.chaossuper.branch.created", p.getDisplayName(), clean)
            .formatted(Formatting.LIGHT_PURPLE), false);
    }

    public static void initNet() {
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(SetupPayload.ID, SetupPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(CreatePayload.ID, CreatePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(CreatePayload.ID, (m, ctx) ->
            split(ctx.player(), m.pos(), m.name(), m.size(), m.weather(), m.daylight(), m.mobs(), m.twist(), m.machines()));
    }

    public static class Entity extends BlockEntity {
        int branch = -1;
        String name = "";

        public Entity(BlockPos pos, BlockState state) {
            super(dev.chaossuper.block.ModBlocks.TIME_BRANCH_ENTITY, pos, state);
        }

        @Override
        protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.writeNbt(nbt, lookup);
            nbt.putInt("Branch", branch);
            nbt.putString("BranchName", name);
        }

        @Override
        protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.readNbt(nbt, lookup);
            branch = nbt.contains("Branch") ? nbt.getInt("Branch") : -1;
            name = nbt.getString("BranchName");
        }
    }
}
