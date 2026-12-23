package dev.chaossuper.level;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.ModBlocks;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

/**
 * The level system: named levels (a start, a goal, and optionally a 2D plane) that anyone can pick from the Level
 * Select screen. Reaching the goal finishes the act (time, rings, rank, best times). Dying mid-level restarts it.
 * Levels in 2D lock you to a plane with a side-on camera, like the classics. The 2D Level Editor builds a level
 * straight into the world from a tile grid.
 */
public final class Levels {
    private Levels() {}

    /** A level. axis: 0 = 3D, 1 = runs along X (Z locked), 2 = runs along Z (X locked); dirX/dirZ: the way "right" runs. */
    public record Level(String name, String author, RegistryKey<World> dim, BlockPos start, float yaw, BlockPos goal, int axis, double coord,
                        int dirX, int dirZ) {
        NbtCompound save() {
            NbtCompound n = new NbtCompound();
            n.putString("Name", name);
            n.putString("Author", author);
            n.putString("Dim", dim.getValue().toString());
            n.putLong("Start", start.asLong());
            n.putFloat("Yaw", yaw);
            if (goal != null) n.putLong("Goal", goal.asLong());
            n.putInt("Axis", axis);
            n.putDouble("Coord", coord);
            n.putInt("DirX", dirX);
            n.putInt("DirZ", dirZ);
            return n;
        }

        static Level load(NbtCompound n) {
            return new Level(n.getString("Name"), n.getString("Author"), RegistryKey.of(RegistryKeys.WORLD, Identifier.of(n.getString("Dim"))),
                BlockPos.fromLong(n.getLong("Start")), n.getFloat("Yaw"), n.contains("Goal") ? BlockPos.fromLong(n.getLong("Goal")) : null,
                n.getInt("Axis"), n.getDouble("Coord"), n.getInt("DirX"), n.getInt("DirZ"));
        }

        Level withGoal(BlockPos g) { return new Level(name, author, dim, start, yaw, g, axis, coord, dirX, dirZ); }

        Level with2D(boolean on, Direction right) {
            if (!on) return new Level(name, author, dim, start, yaw, goal, 0, 0, 0, 0);
            boolean x = right.getAxis() == Direction.Axis.X;
            return new Level(name, author, dim, start, yaw, goal, x ? 1 : 2, x ? start.getZ() + 0.5 : start.getX() + 0.5,
                right.getOffsetX(), right.getOffsetZ());
        }
    }

    public static final class Store extends PersistentState {
        final Map<String, Level> levels = new LinkedHashMap<>();

        static Store read(NbtCompound nbt, RegistryWrapper.WrapperLookup l) {
            Store s = new Store();
            for (var e : nbt.getList("Levels", 10)) {
                Level lv = Level.load((NbtCompound) e);
                s.levels.put(lv.name().toLowerCase(), lv);
            }
            return s;
        }

        @Override
        public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup l) {
            NbtList list = new NbtList();
            levels.values().forEach(v -> list.add(v.save()));
            nbt.put("Levels", list);
            return nbt;
        }
    }

    private static final PersistentState.Type<Store> TYPE = new PersistentState.Type<>(Store::new, Store::read, null);

    public static Store store(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_levels");
    }

    /** Who's playing which level. */
    private static final Map<UUID, String> PLAYING = new HashMap<>();

    // ------------------------------------------------------------------ network

    /** S2C: lock to a plane (axis 0 = free). */
    public record PlanePayload(int axis, double coord, int dirX, int dirZ) implements CustomPayload {
        public static final Id<PlanePayload> ID = new Id<>(ChaosSuper.id("level_plane"));
        public static final PacketCodec<RegistryByteBuf, PlanePayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.axis); b.writeDouble(p.coord); b.writeVarInt(p.dirX); b.writeVarInt(p.dirZ);
        }, b -> new PlanePayload(b.readVarInt(), b.readDouble(), b.readVarInt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: ask for the level list. S2C: the list (an NBT list of {Name, Author, Axis, Best, BestName}). */
    public record ListPayload(NbtCompound data) implements CustomPayload {
        public static final Id<ListPayload> ID = new Id<>(ChaosSuper.id("level_list"));
        public static final PacketCodec<RegistryByteBuf, ListPayload> CODEC = PacketCodec.of((p, b) -> b.writeNbt(p.data),
            b -> new ListPayload(b.readNbt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ListRequest() implements CustomPayload {
        public static final Id<ListRequest> ID = new Id<>(ChaosSuper.id("level_list_request"));
        public static final PacketCodec<RegistryByteBuf, ListRequest> CODEC = PacketCodec.unit(new ListRequest());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: play a level ("" quits the one you're in). */
    public record PlayPayload(String name) implements CustomPayload {
        public static final Id<PlayPayload> ID = new Id<>(ChaosSuper.id("level_play"));
        public static final PacketCodec<RegistryByteBuf, PlayPayload> CODEC = PacketCodec.of((p, b) -> b.writeString(p.name, 64),
            b -> new PlayPayload(b.readString(64)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: build a level from the 2D editor: rows top to bottom, one character per tile. */
    public record BuildPayload(String name, int theme, int width, int height, String tiles) implements CustomPayload {
        public static final Id<BuildPayload> ID = new Id<>(ChaosSuper.id("level_build"));
        public static final PacketCodec<RegistryByteBuf, BuildPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeString(p.name, 64); b.writeVarInt(p.theme); b.writeVarInt(p.width); b.writeVarInt(p.height); b.writeString(p.tiles, 8192);
        }, b -> new BuildPayload(b.readString(64), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readString(8192)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(PlanePayload.ID, PlanePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ListPayload.ID, ListPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ListRequest.ID, ListRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(PlayPayload.ID, PlayPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BuildPayload.ID, BuildPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ListRequest.ID, (p, ctx) -> sendList(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(PlayPayload.ID, (p, ctx) -> {
            if (p.name().isEmpty()) quit(ctx.player(), true);
            else play(ctx.player(), p.name());
        });
        ServerPlayNetworking.registerGlobalReceiver(BuildPayload.ID, (p, ctx) -> build(ctx.player(), p));
        ServerTickEvents.END_SERVER_TICK.register(Levels::tick);
        ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> {
            String n = PLAYING.get(now.getUuid());
            if (n != null) now.getServer().execute(() -> play(now, n)); // died mid-level: back to the start
        });
        ServerPlayerEvents.LEAVE.register(p -> PLAYING.remove(p.getUuid()));
    }

    private static void sendList(ServerPlayerEntity p) {
        NbtList list = new NbtList();
        for (Level l : store(p.getServer()).levels.values()) {
            NbtCompound n = new NbtCompound();
            n.putString("Name", l.name());
            n.putString("Author", l.author());
            n.putInt("Axis", l.axis());
            ServerWorld w = p.getServer().getWorld(l.dim());
            NbtCompound best = w == null || l.goal() == null ? null : Acts.best(w, l.goal());
            if (best != null) {
                n.putString("Best", Acts.clockOf(best.getLong("Ticks")));
                n.putString("BestName", best.getString("Name"));
            }
            list.add(n);
        }
        NbtCompound d = new NbtCompound();
        d.put("Levels", list);
        d.putString("Playing", PLAYING.getOrDefault(p.getUuid(), ""));
        ServerPlayNetworking.send(p, new ListPayload(d));
    }

    // ------------------------------------------------------------------ playing

    public static Level get(MinecraftServer s, String name) {
        return store(s).levels.get(name.toLowerCase());
    }

    public static boolean play(ServerPlayerEntity p, String name) {
        Level l = get(p.getServer(), name);
        ServerWorld w = l == null ? null : p.getServer().getWorld(l.dim());
        if (w == null) {
            p.sendMessage(Text.translatable("message.chaossuper.level.none", name).formatted(Formatting.RED), false);
            return false;
        }
        Vec3d at = Vec3d.ofBottomCenter(l.start());
        p.teleport(w, at.x, at.y, at.z, l.yaw(), 0);
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified = true;
        p.fallDistance = 0;
        PLAYING.put(p.getUuid(), l.name());
        Acts.cancel(p);
        Acts.start(p);
        ServerPlayNetworking.send(p, new PlanePayload(l.axis(), l.coord(), l.dirX(), l.dirZ()));
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal(l.name().toUpperCase()).formatted(Formatting.YELLOW, Formatting.BOLD)));
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.translatable("message.chaossuper.level.by", l.author()).formatted(Formatting.GRAY)));
        return true;
    }

    public static void quit(ServerPlayerEntity p, boolean say) {
        if (PLAYING.remove(p.getUuid()) == null) return;
        Acts.cancel(p);
        ServerPlayNetworking.send(p, new PlanePayload(0, 0, 0, 0));
        if (say) p.sendMessage(Text.translatable("message.chaossuper.level.quit").formatted(Formatting.GRAY), true);
    }

    private static void tick(MinecraftServer s) {
        if (PLAYING.isEmpty()) return;
        for (var it = PLAYING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayerEntity p = s.getPlayerManager().getPlayer(e.getKey());
            Level l = get(s, e.getValue());
            if (p == null || l == null || p.getServerWorld().getRegistryKey() != l.dim()) {
                if (p != null) ServerPlayNetworking.send(p, new PlanePayload(0, 0, 0, 0));
                it.remove();
                continue;
            }
            // the act timed out (or ended some other way): the level's over too
            if (!Acts.running(p)) {
                ServerPlayNetworking.send(p, new PlanePayload(0, 0, 0, 0));
                it.remove();
                continue;
            }
            if (l.goal() != null && p.getPos().squaredDistanceTo(Vec3d.ofBottomCenter(l.goal())) < 2.5 * 2.5) {
                Acts.finish(p, l.goal());
                ServerPlayNetworking.send(p, new PlanePayload(0, 0, 0, 0));
                it.remove();
                continue;
            }
            // 2D: if the client has drifted far off the plane, pull it back
            if (l.axis() != 0) {
                double off = l.axis() == 1 ? p.getZ() - l.coord() : p.getX() - l.coord();
                if (Math.abs(off) > 2) p.requestTeleport(l.axis() == 1 ? p.getX() : l.coord(), p.getY(), l.axis() == 1 ? l.coord() : p.getZ());
            }
        }
    }

    // ------------------------------------------------------------------ making levels

    public static boolean validName(String n) {
        return n.matches("[A-Za-z0-9 _'!-]{1,32}");
    }

    public static boolean canEdit(ServerPlayerEntity p, Level l) {
        return l == null || l.author().equals(p.getGameProfile().getName()) || p.hasPermissionLevel(2);
    }

    /** A level starting where you stand. */
    public static Text create(ServerPlayerEntity p, String name) {
        if (!validName(name)) return Text.translatable("message.chaossuper.level.bad_name");
        Level old = get(p.getServer(), name);
        if (!canEdit(p, old)) return Text.translatable("message.chaossuper.level.not_yours");
        Level l = new Level(name, p.getGameProfile().getName(), p.getServerWorld().getRegistryKey(), p.getBlockPos(), p.getYaw(),
            old == null ? null : old.goal(), 0, 0, 0, 0);
        put(p.getServer(), l);
        return Text.translatable("message.chaossuper.level.created", name);
    }

    public static Text edit(ServerPlayerEntity p, String name, String what, boolean on) {
        Level l = get(p.getServer(), name);
        if (l == null) return Text.translatable("message.chaossuper.level.none", name);
        if (!canEdit(p, l)) return Text.translatable("message.chaossuper.level.not_yours");
        switch (what) {
            case "goal" -> put(p.getServer(), l.withGoal(p.getBlockPos()));
            case "2d" -> put(p.getServer(), l.with2D(on, p.getHorizontalFacing().rotateYClockwise()));
            case "delete" -> {
                store(p.getServer()).levels.remove(name.toLowerCase());
                store(p.getServer()).markDirty();
            }
            default -> { return Text.literal("?"); }
        }
        return Text.translatable("message.chaossuper.level.updated", l.name());
    }

    public static java.util.Collection<String> names(MinecraftServer s) {
        return store(s).levels.values().stream().map(Level::name).toList();
    }

    static void put(MinecraftServer s, Level l) {
        store(s).levels.put(l.name().toLowerCase(), l);
        store(s).markDirty();
    }

    /** The 2D editor's themes: {top, fill, backdrop}. */
    static final Block[][] THEMES = {
        {Blocks.GRASS_BLOCK, ModBlocks.CHECKERED_SOIL, null},
        {Blocks.CYAN_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.BLACK_STAINED_GLASS},
        {Blocks.MAGENTA_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.SEA_LANTERN},
        {Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.LIGHT_BLUE_STAINED_GLASS},
        {Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.CUT_RED_SANDSTONE},
    };

    /** Builds a 2D level in front of the player: it runs to their right, three blocks deep, with an optional back wall. */
    private static void build(ServerPlayerEntity p, BuildPayload b) {
        int w = b.width(), h = b.height();
        if (!p.isCreative() && !p.hasPermissionLevel(2)) {
            p.sendMessage(Text.translatable("message.chaossuper.level.creative").formatted(Formatting.RED), false);
            return;
        }
        if (w < 8 || w > 160 || h < 6 || h > 32 || b.tiles().length() != w * h || !validName(b.name())) return;
        Level old = get(p.getServer(), b.name());
        if (!canEdit(p, old)) {
            p.sendMessage(Text.translatable("message.chaossuper.level.not_yours").formatted(Formatting.RED), false);
            return;
        }
        ServerWorld world = p.getServerWorld();
        Direction fwd = p.getHorizontalFacing(), right = fwd.rotateYClockwise();
        BlockPos origin = p.getBlockPos().offset(fwd, 2).down();
        Block[] th = THEMES[Math.floorMod(b.theme(), THEMES.length)];
        BlockPos start = null, goal = null;
        // clear the space first (with headroom)
        for (int c = 0; c < w; c++) for (int r = -4; r < h; r++) for (int d = 0; d <= 3; d++)
            world.setBlockState(at(origin, right, fwd, c, h - 1 - r, d), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        for (int c = 0; c < w; c++) for (int r = 0; r < h; r++) {
            char t = b.tiles().charAt(r * w + c);
            int up = h - 1 - r;
            boolean solidAbove = r > 0 && "GB".indexOf(b.tiles().charAt((r - 1) * w + c)) >= 0;
            if (th[2] != null) world.setBlockState(at(origin, right, fwd, c, up, 3), th[2].getDefaultState(), Block.NOTIFY_LISTENERS);
            BlockState lane = switch (t) {
                case 'G' -> (solidAbove ? th[1] : th[0]).getDefaultState();
                case 'B' -> th[1].getDefaultState();
                case 'S' -> ModBlocks.SPIKES.getDefaultState();
                case 'y' -> ModBlocks.YELLOW_SPRING.getDefaultState();
                case 'r' -> ModBlocks.RED_SPRING.getDefaultState();
                case 'u' -> ModBlocks.UPDRAFT_FAN.getDefaultState();
                case 'd', 'l' -> ModBlocks.DASH_PANEL.getDefaultState().withIfExists(Properties.HORIZONTAL_FACING, t == 'd' ? right : right.getOpposite());
                default -> null;
            };
            if (lane != null) for (int d = 0; d < 3; d++) world.setBlockState(at(origin, right, fwd, c, up, d), lane, Block.NOTIFY_ALL);
            BlockPos mid = at(origin, right, fwd, c, up, 1);
            switch (t) {
                case 'o' -> world.setBlockState(mid, ModBlocks.RING_PICKUP.getDefaultState(), Block.NOTIFY_ALL);
                case 'M' -> world.setBlockState(mid, ModBlocks.RING_MONITOR.getDefaultState(), Block.NOTIFY_ALL);
                case 'm' -> {
                    var bug = dev.chaossuper.sonic.Sonic.MOTOBUG.create(world);
                    if (bug != null) {
                        bug.refreshPositionAndAngles(mid, right.asRotation(), 0);
                        bug.setPersistent();
                        world.spawnEntity(bug);
                    }
                }
                case 'P' -> {
                    start = mid;
                    world.setBlockState(at(origin, right, fwd, c, up, 2), ModBlocks.STAR_POST.getDefaultState(), Block.NOTIFY_ALL);
                }
                case 'F' -> {
                    goal = mid;
                    world.setBlockState(at(origin, right, fwd, c, up, 2), ModBlocks.GOAL_SIGN.getDefaultState()
                        .withIfExists(Properties.HORIZONTAL_FACING, fwd.getOpposite()), Block.NOTIFY_ALL);
                }
                default -> {}
            }
        }
        if (start == null) start = at(origin, right, fwd, 1, h - 1, 1).up();
        // every built level gets a Sky Projector set to its theme, covering the whole level
        BlockPos sky = at(origin, right, fwd, w / 2, 0, 3).down();
        world.setBlockState(sky, ModBlocks.SKY_PROJECTOR.getDefaultState(), Block.NOTIFY_ALL);
        if (world.getBlockEntity(sky) instanceof SkyProjector.Entity sp) {
            sp.preset = new int[]{1, 6, 5, 7, 8}[Math.floorMod(b.theme(), 5)];
            int[] c = SkyProjector.COLORS[sp.preset];
            sp.top = c[0];
            sp.bottom = c[1];
            sp.radius = Math.min(256, w / 2 + 24);
            sp.markDirty();
            world.updateListeners(sky, world.getBlockState(sky), world.getBlockState(sky), Block.NOTIFY_ALL);
        }
        boolean x = right.getAxis() == Direction.Axis.X;
        double coord = x ? start.getZ() + 0.5 : start.getX() + 0.5;
        put(p.getServer(), new Level(b.name(), p.getGameProfile().getName(), world.getRegistryKey(), start, right.asRotation(), goal, x ? 1 : 2, coord,
            right.getOffsetX(), right.getOffsetZ()));
        p.sendMessage(Text.translatable("message.chaossuper.level.built", b.name()).formatted(Formatting.GREEN), false);
        if (goal == null) p.sendMessage(Text.translatable("message.chaossuper.level.no_goal").formatted(Formatting.GOLD), false);
    }

    private static BlockPos at(BlockPos origin, Direction right, Direction fwd, int col, int up, int depth) {
        return origin.offset(right, col).up(up).offset(fwd, depth);
    }
}
