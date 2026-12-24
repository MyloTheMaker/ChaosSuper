package dev.chaossuper.festive;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.ChaosSuper;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.joml.Vector3f;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Holidays all year round, by the real date (an admin can preview any with /chaossuper holiday <name>):
 * New Year, Lunar New Year, Valentine's, St. Patrick's, April Fools, Easter, Sonic's birthday (June 23rd), summer,
 * Halloween and the harvest festival (Christmas has its own festive season). Each brings decorations, treats and an event.
 */
public final class Holidays {
    private Holidays() {}

    public enum Holiday {
        NEW_YEAR("Happy New Year!", 0xFFD040),
        LUNAR_NEW_YEAR("Happy Lunar New Year!", 0xE02020),
        VALENTINES("Happy Valentine's Day!", 0xFF5A8C),
        ST_PATRICKS("Happy St. Patrick's Day!", 0x30C050),
        APRIL_FOOLS("April Fools!", 0xB060FF),
        EASTER("Happy Easter! Egg hunt is on", 0xF0A0D0),
        SONIC_BIRTHDAY("Happy Birthday, Sonic!", 0x3A6CFF),
        SUMMER("Summer festival!", 0xFFA030),
        HALLOWEEN("Happy Halloween!", 0xFF7A10),
        HARVEST("Harvest festival!", 0xD08030);

        public final String greeting;
        public final int color;
        Holiday(String g, int c) { greeting = g; color = c; }
    }

    private static final LocalDate[] LUNAR = {LocalDate.of(2027, 2, 6), LocalDate.of(2028, 1, 26), LocalDate.of(2029, 2, 13),
        LocalDate.of(2030, 2, 3), LocalDate.of(2031, 1, 23), LocalDate.of(2032, 2, 11), LocalDate.of(2033, 1, 31), LocalDate.of(2034, 2, 19)};

    /** Western Easter Sunday (the anonymous Gregorian algorithm). */
    static LocalDate easter(int y) {
        int a = y % 19, b = y / 100, c = y % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3, h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31, day = (h + l - 7 * m + 114) % 31 + 1;
        return LocalDate.of(y, month, day);
    }

    private static boolean within(LocalDate d, LocalDate start, LocalDate end) {
        return !d.isBefore(start) && !d.isAfter(end);
    }

    /** An admin's preview (null: go by the date). */
    public static Holiday forced;
    public static boolean forcedNone;

    public static Set<Holiday> active() {
        Set<Holiday> out = EnumSet.noneOf(Holiday.class);
        if (forcedNone) return out;
        if (forced != null) { out.add(forced); return out; }
        LocalDate d = LocalDate.now();
        int y = d.getYear(), m = d.getMonthValue(), day = d.getDayOfMonth();
        if (m == 12 && day == 31 || m == 1 && day <= 2) out.add(Holiday.NEW_YEAR);
        for (LocalDate l : LUNAR) if (within(d, l.minusDays(1), l.plusDays(6))) out.add(Holiday.LUNAR_NEW_YEAR);
        if (m == 2 && day >= 13 && day <= 15) out.add(Holiday.VALENTINES);
        if (m == 3 && day >= 16 && day <= 18) out.add(Holiday.ST_PATRICKS);
        if (m == 4 && day == 1) out.add(Holiday.APRIL_FOOLS);
        LocalDate e = easter(y);
        if (within(d, e.minusDays(3), e.plusDays(1))) out.add(Holiday.EASTER);
        if (m == 6 && day == 23) out.add(Holiday.SONIC_BIRTHDAY);
        if (m == 6 && day >= 20 || m == 7 && day <= 10) out.add(Holiday.SUMMER);
        if (m == 10 && day >= 24 || m == 11 && day == 1) out.add(Holiday.HALLOWEEN);
        LocalDate thanks = LocalDate.of(y, 11, 1).with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY));
        if (within(d, thanks.minusDays(2), thanks.plusDays(3))) out.add(Holiday.HARVEST);
        return out;
    }

    public static boolean is(Holiday h) {
        return active().contains(h);
    }

    // ------------------------------------------------------------------ network: which holidays are on

    public record HolidayPayload(List<String> on) implements CustomPayload {
        public static final Id<HolidayPayload> ID = new Id<>(ChaosSuper.id("holidays"));
        public static final PacketCodec<RegistryByteBuf, HolidayPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.on.size()); for (String s : v.on) b.writeString(s); },
            b -> { int n = Math.min(b.readVarInt(), 16); List<String> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(b.readString()); return new HolidayPayload(l); });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static HolidayPayload payload() {
        List<String> l = new ArrayList<>();
        for (Holiday h : active()) l.add(h.name());
        return new HolidayPayload(l);
    }

    private static Set<Holiday> last = EnumSet.noneOf(Holiday.class);

    /** Sends everyone the list, and greets them for any holiday that just began. */
    public static void refresh(MinecraftServer s) {
        Set<Holiday> now = active();
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            if (ServerPlayNetworking.canSend(p, HolidayPayload.ID)) ServerPlayNetworking.send(p, payload());
            for (Holiday h : now) if (!last.contains(h)) greet(p, h);
        }
        last = now;
    }

    private static void greet(ServerPlayerEntity p, Holiday h) {
        dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, h.greeting.toUpperCase(), "", h.color);
    }

    // ------------------------------------------------------------------ fireworks

    public static void fireworks(ServerWorld w, double x, double y, double z, int n) {
        Random r = w.getRandom();
        for (int i = 0; i < n; i++) {
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            int c1 = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f) & 0xFFFFFF, c2 = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.6f, 1f) & 0xFFFFFF;
            var shape = FireworkExplosionComponent.Type.values()[r.nextInt(FireworkExplosionComponent.Type.values().length)];
            rocket.set(DataComponentTypes.FIREWORKS, new FireworksComponent(1 + r.nextInt(2),
                List.of(new FireworkExplosionComponent(shape, IntList.of(c1, c2), IntList.of(c2), r.nextBoolean(), r.nextBoolean()))));
            w.spawnEntity(new FireworkRocketEntity(w, x + r.nextGaussian() * 6, y, z + r.nextGaussian() * 6, rocket));
        }
    }

    // ------------------------------------------------------------------ items and blocks

    /** Confetti and a pop. */
    public static class PartyPopper extends Item {
        public PartyPopper(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (w instanceof ServerWorld sw) {
                var look = p.getRotationVec(1f);
                Random r = sw.getRandom();
                for (int i = 0; i < 40; i++) {
                    int c = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f);
                    var dust = new DustParticleEffect(new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), 1f);
                    sw.spawnParticles(dust, p.getX() + look.x * (1 + r.nextFloat() * 3), p.getEyeY() + look.y * 2 + r.nextGaussian() * 0.6,
                        p.getZ() + look.z * (1 + r.nextFloat() * 3), 1, 0.3, 0.3, 0.3, 0);
                }
                sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, 1f, 1.6f);
                if (!p.getAbilities().creativeMode) st.decrement(1);
            }
            return TypedActionResult.success(st, w.isClient);
        }
    }

    /** A red envelope: open it for lucky rings (and maybe gold). */
    public static class RedEnvelope extends Item {
        public RedEnvelope(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (w instanceof ServerWorld sw) {
                Random r = sw.getRandom();
                int[] lucky = {8, 18, 28, 38, 58, 88};
                p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.RING, lucky[r.nextInt(lucky.length)]));
                if (r.nextInt(4) == 0) p.giveItemStack(new ItemStack(Items.GOLD_INGOT, 1 + r.nextInt(3)));
                if (r.nextInt(8) == 0) p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD));
                sw.spawnParticles(ParticleTypes.WAX_ON, p.getX(), p.getEyeY(), p.getZ(), 20, 0.4, 0.4, 0.4, 0.1);
                sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1f, 1.2f);
                st.decrement(1);
            }
            return TypedActionResult.success(st, w.isClient);
        }
    }

    /** A love letter: give it to another player (use it on them) and you both feel better. */
    public static class LoveLetter extends Item {
        public LoveLetter(Settings s) { super(s); }

        @Override
        public ActionResult useOnEntity(ItemStack st, PlayerEntity user, LivingEntity target, Hand hand) {
            if (!(target instanceof PlayerEntity other)) return ActionResult.PASS;
            if (user.getWorld() instanceof ServerWorld sw) {
                for (PlayerEntity pl : List.of(user, other)) {
                    pl.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 1));
                    sw.spawnParticles(ParticleTypes.HEART, pl.getX(), pl.getEyeY() + 0.4, pl.getZ(), 8, 0.4, 0.3, 0.4, 0);
                }
                other.sendMessage(Text.literal("\u2764 " + user.getName().getString() + " sent you a love letter").withColor(0xFF5A8C), true);
                sw.playSound(null, other.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1f, 1.4f);
                st.decrement(1);
            }
            return ActionResult.SUCCESS;
        }
    }

    /** A four-leaf clover: use it for a long stretch of luck. */
    public static class Clover extends Item {
        public Clover(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (w instanceof ServerWorld sw) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK, 20 * 600, 1));
                sw.spawnParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getEyeY(), p.getZ(), 20, 0.5, 0.5, 0.5, 0);
                sw.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1f, 1.8f);
                st.decrement(1);
            }
            return TypedActionResult.success(st, w.isClient);
        }
    }

    /** A sparkler: fizzes and sparkles while you hold it. */
    public static class Sparkler extends Item {
        public Sparkler(Settings s) { super(s); }

        @Override
        public void inventoryTick(ItemStack st, World w, Entity e, int slot, boolean selected) {
            if (!(w instanceof ServerWorld sw) || !(e instanceof LivingEntity le)) return;
            if (!selected && le.getOffHandStack() != st) return;
            var look = le.getRotationVec(1f);
            double x = le.getX() + look.x * 0.6 - look.z * 0.35, y = le.getEyeY() - 0.4, z = le.getZ() + look.z * 0.6 + look.x * 0.35;
            sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 3, 0.05, 0.05, 0.05, 0.15);
            if (le.age % 4 == 0) sw.spawnParticles(ParticleTypes.WAX_ON, x, y, z, 1, 0.1, 0.1, 0.1, 0.05);
            if (le.age % 20 == 0) sw.playSound(null, le.getBlockPos(), SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.PLAYERS, 0.4f, 2f);
        }
    }

    /** A paper lantern: hang it from a ceiling; it glows red. */
    public static class Lantern extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(4, 2, 4, 12, 15, 12);

        public Lantern(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Lantern::new); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }

        @Override
        protected boolean canPlaceAt(BlockState state, WorldView w, BlockPos pos) {
            return !w.getBlockState(pos.up()).isAir();
        }

        @Override
        protected BlockState getStateForNeighborUpdate(BlockState s, Direction d, BlockState n, net.minecraft.world.WorldAccess w, BlockPos pos, BlockPos np) {
            return d == Direction.UP && !canPlaceAt(s, w, pos) ? Blocks.AIR.getDefaultState() : s;
        }
    }

    /** A whoopee cushion. Step on it. */
    public static class Cushion extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(3, 0, 3, 13, 3, 13);

        public Cushion(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Cushion::new); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }

        @Override
        public void onSteppedOn(World w, BlockPos pos, BlockState state, Entity e) {
            if (!w.isClient && e instanceof LivingEntity && w.getTime() % 10 == 0)
                w.playSound(null, pos, SoundEvents.ENTITY_GOAT_SCREAMING_HURT, SoundCategory.BLOCKS, 0.7f, 0.5f + w.getRandom().nextFloat() * 0.2f);
            super.onSteppedOn(w, pos, state, e);
        }
    }

    /** A hidden Easter egg: find it and open it. */
    public static class HuntEgg extends Block {
        public static final net.minecraft.state.property.IntProperty COLOR = net.minecraft.state.property.IntProperty.of("color", 0, 3);
        private static final VoxelShape SHAPE = Block.createCuboidShape(5, 0, 5, 11, 8, 11);

        public HuntEgg(Settings s) {
            super(s);
            setDefaultState(getDefaultState().with(COLOR, 0));
        }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(HuntEgg::new); }
        @Override protected void appendProperties(net.minecraft.state.StateManager.Builder<Block, BlockState> b) { b.add(COLOR); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            if (w instanceof ServerWorld sw) {
                w.removeBlock(pos, false);
                Random r = sw.getRandom();
                Block.dropStack(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.RING, 5 + r.nextInt(11)));
                if (r.nextBoolean()) Block.dropStack(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.CHOCOLATE_BUNNY));
                if (r.nextInt(10) == 0) Block.dropStack(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD));
                sw.spawnParticles(ParticleTypes.CHERRY_LEAVES, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 15, 0.3, 0.3, 0.3, 0.05);
                sw.playSound(null, pos, SoundEvents.ENTITY_CHICKEN_EGG, SoundCategory.BLOCKS, 1f, 1.4f);
                p.sendMessage(Text.literal("You found an egg!").withColor(0xF0A0D0), true);
            }
            return ActionResult.SUCCESS;
        }
    }

    // ------------------------------------------------------------------ events

    private static int countdown = -1;
    private static long lastMinute = -1;

    public static void init() {
        PayloadTypeRegistry.playS2C().register(HolidayPayload.ID, HolidayPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((h, snd, s) -> s.execute(() -> {
            if (ServerPlayNetworking.canSend(h.player, HolidayPayload.ID)) ServerPlayNetworking.send(h.player, payload());
            for (Holiday x : active()) greet(h.player, x);
        }));
        ServerTickEvents.END_SERVER_TICK.register(Holidays::tick);
        // Halloween: trick or treat at villagers (once each a day)
        UseEntityCallback.EVENT.register((p, w, hand, e, hit) -> {
            if (!(e instanceof VillagerEntity v) || !is(Holiday.HALLOWEEN) || !p.getStackInHand(hand).isEmpty() || hand != Hand.MAIN_HAND) return ActionResult.PASS;
            if (!(w instanceof ServerWorld sw)) return ActionResult.SUCCESS;
            String tag = "chaossuper_tot_" + LocalDate.now().getDayOfYear() + "_" + p.getUuidAsString().substring(0, 8);
            if (v.getCommandTags().contains(tag)) { p.sendMessage(Text.literal("\"You already came by today!\""), true); return ActionResult.SUCCESS; }
            v.addCommandTag(tag);
            if (sw.getRandom().nextInt(4) > 0) {
                p.giveItemStack(new ItemStack(dev.chaossuper.item.ModItems.CANDY_CORN, 1 + sw.getRandom().nextInt(3)));
                if (sw.getRandom().nextBoolean()) p.giveItemStack(new ItemStack(Items.COOKIE, 1 + sw.getRandom().nextInt(2)));
                p.sendMessage(Text.literal("Treat!").withColor(0xFF7A10), true);
                sw.playSound(null, v.getBlockPos(), SoundEvents.ENTITY_VILLAGER_YES, SoundCategory.NEUTRAL, 1f, 1.2f);
            } else {
                for (int i = 0; i < 4; i++) {
                    var bat = EntityType.BAT.create(sw);
                    if (bat == null) continue;
                    bat.refreshPositionAndAngles(v.getX(), v.getEyeY(), v.getZ(), 0, 0);
                    sw.spawnEntity(bat);
                }
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 30, 0));
                p.sendMessage(Text.literal("Trick!").withColor(0x8A20C0), true);
                sw.playSound(null, v.getBlockPos(), SoundEvents.ENTITY_WITCH_CELEBRATE, SoundCategory.NEUTRAL, 1f, 1f);
            }
            return ActionResult.SUCCESS;
        });
        // Halloween: monsters in pumpkin heads
        ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
            if (!(e instanceof ZombieEntity || e instanceof AbstractSkeletonEntity) || !is(Holiday.HALLOWEEN)) return;
            MobEntity m = (MobEntity) e;
            if (m.getCommandTags().contains("chaossuper_pumpkined") || !m.getEquippedStack(EquipmentSlot.HEAD).isEmpty()) return;
            m.addCommandTag("chaossuper_pumpkined");
            if (w.getRandom().nextFloat() < 0.4f) {
                m.equipStack(EquipmentSlot.HEAD, new ItemStack(w.getRandom().nextBoolean() ? Items.CARVED_PUMPKIN : Items.JACK_O_LANTERN));
                m.setEquipmentDropChance(EquipmentSlot.HEAD, 0f);
            }
        });
        // St. Patrick's: clovers in the grass; Harvest: bonus crops
        PlayerBlockBreakEvents.AFTER.register((w, p, pos, st, be) -> {
            if (!(w instanceof ServerWorld sw)) return;
            if (is(Holiday.ST_PATRICKS) && (st.isOf(Blocks.SHORT_GRASS) || st.isOf(Blocks.TALL_GRASS) || st.isOf(Blocks.FERN)) && sw.getRandom().nextFloat() < 0.05f)
                Block.dropStack(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.FOUR_LEAF_CLOVER));
            if (is(Holiday.HARVEST) && st.getBlock() instanceof CropBlock crop && crop.isMature(st) && sw.getRandom().nextFloat() < 0.35f) {
                ItemStack bonus = st.getBlock().getPickStack(sw, pos, st);
                if (!bonus.isEmpty()) { Block.dropStack(sw, pos, bonus); sw.spawnParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0); }
            }
        });
    }

    private static void tick(MinecraftServer s) {
        // once a minute: has a holiday begun?
        long minute = System.currentTimeMillis() / 60000;
        if (minute != lastMinute) { lastMinute = minute; refresh(s); }
        Set<Holiday> on = active();
        // New Year: the countdown to real midnight, then fireworks over everyone
        if (s.getTicks() % 20 == 0) {
            LocalDateTime now = LocalDateTime.now();
            boolean eve = now.getMonthValue() == 12 && now.getDayOfMonth() == 31 && now.getHour() == 23 && now.getMinute() == 59 && now.getSecond() >= 50;
            if (eve || forced == Holiday.NEW_YEAR && countdown == -1 && s.getTicks() % 6000 == 20) {
                int left = eve ? 60 - now.getSecond() : 10;
                if (countdown == -1 || eve) countdown = left;
            }
            if (countdown > 0) {
                for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList())
                    dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, String.valueOf(countdown), "", 0xFFD040);
                countdown--;
            } else if (countdown == 0) {
                countdown = -2;
                for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                    dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "HAPPY NEW YEAR!", String.valueOf(LocalDate.now().getYear()), 0xFFD040);
                    fireworks(p.getServerWorld(), p.getX(), p.getY() + 2, p.getZ(), 12);
                }
            } else if (countdown < -1 && countdown > -40) {
                countdown--;
                if (countdown % 3 == 0) for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) fireworks(p.getServerWorld(), p.getX(), p.getY() + 2, p.getZ(), 4);
            } else if (countdown <= -40) countdown = -1;
        }
        // fireworks at the in-game midnight during New Year, Lunar New Year and the summer festival
        if (s.getTicks() % 40 == 0 && (on.contains(Holiday.NEW_YEAR) || on.contains(Holiday.LUNAR_NEW_YEAR) || on.contains(Holiday.SUMMER) || on.contains(Holiday.SONIC_BIRTHDAY))) {
            for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                long t = p.getServerWorld().getTimeOfDay() % 24000;
                if (t > 17500 && t < 18500 && p.getServerWorld().getDimension().hasSkyLight()) fireworks(p.getServerWorld(), p.getX(), p.getY() + 4, p.getZ(), 2);
            }
        }
        if (s.getTicks() % 20 != 0) return;
        int sec = s.getTicks() / 20;
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            ServerWorld w = p.getServerWorld();
            Random r = w.getRandom();
            if (p.isSpectator()) continue;
            // Sonic's birthday: rings rain down
            if (on.contains(Holiday.SONIC_BIRTHDAY) && sec % 30 == 0)
                for (int i = 0; i < 8; i++) {
                    ItemEntity ring = new ItemEntity(w, p.getX() + r.nextGaussian() * 5, p.getY() + 12 + r.nextInt(6), p.getZ() + r.nextGaussian() * 5,
                        new ItemStack(dev.chaossuper.item.ModItems.RING, 1 + r.nextInt(3)));
                    ring.setPickupDelay(10);
                    w.spawnEntity(ring);
                }
            // Easter: eggs hidden in the grass nearby
            if (on.contains(Holiday.EASTER) && sec % 20 == 0 && r.nextBoolean()) {
                int x = p.getBlockX() + r.nextBetween(-24, 24), z = p.getBlockZ() + r.nextBetween(-24, 24);
                if (w.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) {
                    BlockPos at = new BlockPos(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                    BlockState here = w.getBlockState(at), below = w.getBlockState(at.down());
                    if ((here.isAir() || here.isOf(Blocks.SHORT_GRASS)) && below.isOf(Blocks.GRASS_BLOCK))
                        w.setBlockState(at, dev.chaossuper.block.ModBlocks.HUNT_EGG.getDefaultState().with(HuntEgg.COLOR, r.nextInt(4)));
                }
            }
            // Halloween: bat swarms at night
            if (on.contains(Holiday.HALLOWEEN) && sec % 60 == 0 && w.isNight() && w.getDimension().hasSkyLight() && r.nextFloat() < 0.3f)
                for (int i = 0; i < 5; i++) {
                    var bat = EntityType.BAT.create(w);
                    if (bat == null) continue;
                    bat.refreshPositionAndAngles(p.getX() + r.nextGaussian() * 4, p.getEyeY() + 2, p.getZ() + r.nextGaussian() * 4, 0, 0);
                    w.spawnEntity(bat);
                }
        }
    }
}
