package dev.chaossuper.level;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.ModBlocks;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The Sky Projector: paints its own sky over everyone within its reach. Pick a preset (Green Hill, Sunset, Night,
 * Space, Casino, Chemical, Ice Cap, Desert), your own two-colour gradient, or a picture: a PNG in
 * config/chaossuper/skies wrapped all the way round you (an equirectangular panorama works best). Use it to set it up
 * (creative or op).
 */
public final class SkyProjector {
    private SkyProjector() {}

    public static final String[] PRESETS = {"Custom colours", "Green Hill", "Sunset", "Night", "Space", "Casino", "Chemical", "Ice Cap", "Desert", "Picture"};
    /** {top, horizon, stars} for each preset (custom and picture use the block's own colours). */
    public static final int[][] COLORS = {
        {0x3E8EF7, 0xBFE6FF, 0}, {0x3E8EF7, 0xBFE6FF, 0}, {0x3B2A6B, 0xFF9A4D, 0}, {0x05061A, 0x1B2550, 1}, {0x000000, 0x0A0A1A, 1},
        {0x2A0A4A, 0xFF4FD8, 1}, {0x0A2A3A, 0x2EE6C8, 0}, {0x6FA8DC, 0xEAF6FF, 0}, {0xE8A65A, 0xFFE2A8, 0}, {0x3E8EF7, 0xBFE6FF, 0},
    };
    public static final int PICTURE = 9;

    /** C2S: save a projector's settings. */
    public record SetPayload(BlockPos pos, NbtCompound data) implements CustomPayload {
        public static final Id<SetPayload> ID = new Id<>(ChaosSuper.id("sky_projector"));
        public static final PacketCodec<RegistryByteBuf, SetPayload> CODEC = PacketCodec.of((p, b) -> { b.writeBlockPos(p.pos); b.writeNbt(p.data); },
            b -> new SetPayload(b.readBlockPos(), b.readNbt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(SetPayload.ID, SetPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SetPayload.ID, (p, ctx) -> {
            var pl = ctx.player();
            if (!pl.isCreative() && !pl.hasPermissionLevel(2)) return;
            if (pl.getBlockPos().getSquaredDistance(p.pos()) > 16 * 16) return;
            if (!(pl.getWorld().getBlockEntity(p.pos()) instanceof Entity be) || p.data() == null) return;
            be.load(p.data());
            be.markDirty();
            pl.getWorld().updateListeners(p.pos(), be.getCachedState(), be.getCachedState(), Block.NOTIFY_ALL);
            pl.sendMessage(Text.translatable("message.chaossuper.sky.saved").formatted(Formatting.AQUA), true);
        });
    }

    /** Opens the settings screen (set from the client so the server never touches client classes). */
    public static java.util.function.Consumer<Entity> opener = e -> {};

    public static class ProjectorBlock extends Block implements BlockEntityProvider {
        public ProjectorBlock(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(ProjectorBlock::new); }
        @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            if (!(w.getBlockEntity(pos) instanceof Entity be)) return ActionResult.PASS;
            if (w.isClient) {
                if (p.isCreative() || p.hasPermissionLevel(2)) opener.accept(be);
                else p.sendMessage(Text.translatable("message.chaossuper.sky.creative").formatted(Formatting.GRAY), true);
            }
            return ActionResult.SUCCESS;
        }
    }

    public static class Entity extends BlockEntity {
        public int preset = 1, top = 0x3E8EF7, bottom = 0xBFE6FF, radius = 64;
        public boolean stars;
        public String picture = "";

        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.SKY_PROJECTOR_ENTITY, pos, state); }

        public NbtCompound save() {
            NbtCompound n = new NbtCompound();
            n.putInt("Preset", preset);
            n.putInt("Top", top);
            n.putInt("Bottom", bottom);
            n.putInt("Radius", radius);
            n.putBoolean("Stars", stars);
            n.putString("Picture", picture);
            return n;
        }

        public void load(NbtCompound n) {
            preset = Math.floorMod(n.getInt("Preset"), PRESETS.length);
            top = n.getInt("Top") & 0xFFFFFF;
            bottom = n.getInt("Bottom") & 0xFFFFFF;
            radius = Math.max(4, Math.min(512, n.contains("Radius") ? n.getInt("Radius") : 64));
            stars = n.getBoolean("Stars");
            String pic = n.getString("Picture");
            picture = pic.matches("[A-Za-z0-9_ .-]{0,64}") ? pic : "";
        }

        /** The colours actually shown: {top, horizon, stars?1:0}. */
        public int[] colors() {
            if (preset == 0 || preset == PICTURE) return new int[]{top, bottom, stars ? 1 : 0};
            int[] c = COLORS[preset];
            return new int[]{c[0], c[1], c[2] == 1 || stars ? 1 : 0};
        }

        @Override
        protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.writeNbt(nbt, reg);
            nbt.put("Sky", save());
        }

        @Override
        protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.readNbt(nbt, reg);
            if (nbt.contains("Sky")) load(nbt.getCompound("Sky"));
            if (world != null && world.isClient) ClientHook.seen.accept(this);
        }

        @Override
        public void setWorld(World world) {
            super.setWorld(world);
            if (world.isClient) ClientHook.seen.accept(this);
        }

        @Override
        public Packet<ClientPlayPacketListener> toUpdatePacket() {
            return BlockEntityUpdateS2CPacket.create(this);
        }

        @Override
        public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup reg) {
            return createNbt(reg);
        }
    }

    /** Lets the client keep track of the projectors it has loaded. */
    public static final class ClientHook {
        public static java.util.function.Consumer<Entity> seen = e -> {};
    }
}
