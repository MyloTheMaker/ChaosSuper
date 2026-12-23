package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.ModItems;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Power sources. Every machine runs on a battery (normal speed), or on an engine that burns fuel for extra speed:
 * coal, redstone, blaze, chaos, and the Master engine at the top. An engine refuels itself from what the bot has
 * gathered, then from its owner's pockets (a robot player's own engine burns from their inventory). Out of fuel, it
 * falls back to battery speed.
 */
public final class BotPower {
    private BotPower() {}

    /** One kind of engine: its fuels (and how many ticks each burns for) and the speed boost while burning. */
    public record Engine(String id, double speed, Item[] fuels, int[] burn, int tint, String particle) {}

    public static final Engine[] ENGINES = {
        new Engine("coal", 0.20, new Item[]{Items.COAL, Items.CHARCOAL, Items.COAL_BLOCK}, new int[]{1600, 1600, 16000}, 0x333333, "smoke"),
        new Engine("redstone", 0.35, new Item[]{Items.REDSTONE, Items.REDSTONE_BLOCK}, new int[]{600, 5400}, 0xFF2020, "redstone"),
        new Engine("blaze", 0.50, new Item[]{Items.BLAZE_POWDER, Items.BLAZE_ROD}, new int[]{1200, 2400}, 0xFF9020, "flame"),
        new Engine("chaos", 0.75, null, new int[]{3000}, 0x40E0FF, "chaos"),
        new Engine("master", 1.10, null, new int[]{6000}, 0x30FF60, "master"),
    };

    public static Engine engine(String id) {
        for (Engine e : ENGINES) if (e.id().equals(id)) return e;
        return null;
    }

    /** Fuels the chaos-tier engines take (items registered after this class loads). */
    private static Item[] fuels(Engine e) {
        if (e.fuels() != null) return e.fuels();
        return e.id().equals("chaos") ? new Item[]{ModItems.CHAOS_SHARD} : new Item[]{ModItems.CHAOS_SHARD, Items.NETHER_STAR};
    }

    private static int burnOf(Engine e, Item item) {
        Item[] f = fuels(e);
        for (int i = 0; i < f.length; i++) if (f[i] == item) return e.burn()[Math.min(i, e.burn().length - 1)] * (item == Items.NETHER_STAR ? 20 : 1);
        return 0;
    }

    private static final Identifier SPEED = ChaosSuper.id("engine_speed"), FLY = ChaosSuper.id("engine_fly");

    /** A robot player's fuel left (ticks). */
    public static final AttachmentType<Integer> PLAYER_FUEL = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).copyOnDeath().buildAndRegister(ChaosSuper.id("engine_fuel"));
    private static final Map<CometBotEntity, int[]> BOT_FUEL = new WeakHashMap<>();

    // ------------------------------------------------------------------ bots

    static void tickBot(CometBotEntity bot, ServerWorld w) {
        Engine e = engine(bot.robotDesign().engine);
        int[] fuel = BOT_FUEL.computeIfAbsent(bot, b -> new int[1]);
        boolean burning = false;
        if (e != null && !bot.robotDesign().broken(RobotDesign.CORE)) {
            if (fuel[0] <= 0) fuel[0] = refuelBot(bot, e);
            if (fuel[0] > 0) {
                if (bot.getVelocity().horizontalLengthSquared() > 1e-4 || !bot.isOnGround() || bot.order() == CometBotEntity.MINE) fuel[0]--; // idles standing still
                burning = true;
                if (bot.age % 6 == 0 && bot.getVelocity().horizontalLengthSquared() > 1e-3) exhaust(w, bot, e);
            }
        }
        if (bot.age % 20 == 0) apply(bot, burning ? e.speed() : 0);
    }

    /** Whether a bot's engine is running right now (an engine lets it fly). */
    static boolean burning(CometBotEntity bot) {
        int[] f = BOT_FUEL.get(bot);
        return f != null && f[0] > 0 && engine(bot.robotDesign().engine) != null;
    }

    /** Fuel from what the bot has dug up first, then from its own inventory (never yours). */
    private static int refuelBot(CometBotEntity bot, Engine e) {
        if (bot.age % 40 != 0) return 0;
        java.util.List<ItemStack> held = new java.util.ArrayList<>();
        for (int i = 0; i < bot.supplies.size(); i++) held.add(bot.supplies.getStack(i));
        int chaos = dev.chaossuper.eggman.EggTech.emeraldFuel(bot, held);
        if (chaos > 0) return chaos;
        BotMining.Job j = BotMining.JOBS_VIEW(bot);
        if (j != null) {
            for (ItemStack s : j.carried) {
                int b = burnOf(e, s.getItem());
                if (b > 0) {
                    s.decrement(1);
                    j.carried.removeIf(ItemStack::isEmpty);
                    return b;
                }
            }
        }
        for (int i = 0; i < bot.supplies.size(); i++) {
            ItemStack s = bot.supplies.getStack(i);
            int b = burnOf(e, s.getItem());
            if (b > 0) {
                s.decrement(1);
                bot.supplies.markDirty();
                return b;
            }
        }
        return 0;
    }

    static void saveBot(CometBotEntity bot, NbtCompound nbt) {
        int[] f = BOT_FUEL.get(bot);
        if (f != null) nbt.putInt("EngineFuel", f[0]);
    }

    static void loadBot(CometBotEntity bot, NbtCompound nbt) {
        BOT_FUEL.computeIfAbsent(bot, b -> new int[1])[0] = nbt.getInt("EngineFuel");
    }

    // ------------------------------------------------------------------ robot players

    static void tickPlayer(ServerPlayerEntity p, RobotDesign d) {
        Engine e = engine(d.engine);
        int fuel = p.getAttachedOrElse(PLAYER_FUEL, 0);
        boolean burning = false;
        if (e != null && !d.broken(RobotDesign.CORE)) {
            if (fuel <= 0 && p.age % 40 == 0) {
                fuel = dev.chaossuper.eggman.EggTech.emeraldFuel(p, p.getInventory().main);
                if (fuel <= 0) fuel = burnFrom(p, e);
                if (fuel <= 0 && p.age % 400 == 0) {
                    p.sendMessage(Text.translatable("message.chaossuper.engine.empty", Text.translatable("engine.chaossuper." + e.id())).formatted(Formatting.GRAY), true);
                }
            }
            if (fuel > 0) {
                // an engine idles when you stand still: fuel only burns while you move or fly
                boolean moving = p.getVelocity().horizontalLengthSquared() > 1e-4 || p.getAbilities().flying || Math.abs(p.getVelocity().y) > 0.1;
                if (moving) fuel--;
                burning = true;
                if (p.age % 6 == 0 && p.getVelocity().horizontalLengthSquared() > 1e-3) exhaust(p.getServerWorld(), p, e);
                if (e.id().equals("blaze") && p.age % 100 == 0) p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 140, 0, true, false, false));
            }
        }
        if (fuel > 0) p.setAttached(PLAYER_FUEL, fuel);
        else if (p.hasAttached(PLAYER_FUEL)) p.removeAttached(PLAYER_FUEL);
        if (p.age % 20 == 0) apply(p, burning ? e.speed() : 0);
        engineFlight(p, burning);
        // the fuel gauge on screen
        if (p.age % 10 == 0 && net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, GaugePayload.ID)) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new GaugePayload(e == null ? "battery" : e.id(), fuel,
                e == null ? 0 : countFuel(p.getInventory(), e)));
        }
    }

    private static final java.util.Set<java.util.UUID> ENGINE_FLIGHT = new java.util.HashSet<>();

    /** A robot player with a burning engine can fly: slowly, but Super-style. Super's own flight takes over while Super. */
    static void engineFlight(ServerPlayerEntity p, boolean burning) {
        if (p.isCreative() || p.isSpectator() || dev.chaossuper.power.SuperForms.isActive(p)) {
            ENGINE_FLIGHT.remove(p.getUuid());
            return;
        }
        var a = p.getAbilities();
        if (burning) {
            boolean changed = false;
            if (!a.allowFlying) {
                a.allowFlying = true;
                changed = true;
            }
            if (Math.abs(a.getFlySpeed() - 0.03f) > 1e-4) {
                a.setFlySpeed(0.03f);
                changed = true;
            }
            ENGINE_FLIGHT.add(p.getUuid());
            if (changed) p.sendAbilitiesUpdate();
        } else if (ENGINE_FLIGHT.remove(p.getUuid())) {
            if (MachineForm.isProjection(p)) return; // a projection floats anyway
            a.allowFlying = false;
            a.setFlySpeed(0.05f);
            if (a.flying) {
                a.flying = false;
                if (!p.isOnGround()) p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 100, 0, false, false, true));
            }
            p.sendAbilitiesUpdate();
        }
    }

    private static int countFuel(net.minecraft.inventory.Inventory inv, Engine e) {
        int n = 0;
        for (int i = 0; i < inv.size(); i++) if (burnOf(e, inv.getStack(i).getItem()) > 0) n += inv.getStack(i).getCount();
        return n;
    }

    /** S2C: a robot player's engine, fuel left in it (ticks) and fuel items in reserve. */
    public record GaugePayload(String engine, int fuel, int spare) implements net.minecraft.network.packet.CustomPayload {
        public static final Id<GaugePayload> ID = new Id<>(ChaosSuper.id("engine_gauge"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, GaugePayload> CODEC =
            net.minecraft.network.codec.PacketCodec.of((g, b) -> {
                b.writeString(g.engine());
                b.writeVarInt(g.fuel());
                b.writeVarInt(g.spare());
            }, b -> new GaugePayload(b.readString(), b.readVarInt(), b.readVarInt()));
        @Override public Id<? extends net.minecraft.network.packet.CustomPayload> getId() { return ID; }
    }

    public static void initNet() {
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(GaugePayload.ID, GaugePayload.CODEC);
    }

    /** Takes one fuel item from an inventory; returns how long it burns. */
    private static int burnFrom(PlayerEntity p, Engine e) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            int b = burnOf(e, s.getItem());
            if (b > 0) {
                if (!p.isCreative()) s.decrement(1);
                return b;
            }
        }
        return 0;
    }

    private static void apply(LivingEntity le, double boost) {
        set(le.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED), SPEED, boost);
        set(le.getAttributeInstance(EntityAttributes.GENERIC_FLYING_SPEED), FLY, boost);
    }

    private static void set(EntityAttributeInstance inst, Identifier id, double v) {
        if (inst == null) return;
        EntityAttributeModifier cur = inst.getModifier(id);
        if (cur != null && cur.value() == v) return;
        if (cur != null) inst.removeModifier(id);
        if (v != 0) inst.addTemporaryModifier(new EntityAttributeModifier(id, v, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void exhaust(ServerWorld w, LivingEntity le, Engine e) {
        ParticleEffect fx = switch (e.particle()) {
            case "redstone" -> new DustParticleEffect(new org.joml.Vector3f(1f, 0.1f, 0.1f), 1f);
            case "flame" -> ParticleTypes.FLAME;
            case "chaos" -> ParticleTypes.END_ROD;
            case "master" -> ParticleTypes.HAPPY_VILLAGER;
            default -> ParticleTypes.SMOKE;
        };
        double back = 0.4;
        double x = le.getX() - Math.sin(Math.toRadians(-le.getBodyYaw())) * back, z = le.getZ() - Math.cos(Math.toRadians(-le.getBodyYaw())) * back;
        w.spawnParticles(fx, x, le.getBodyY(0.6), z, 2, 0.08, 0.08, 0.08, 0.01);
    }

    // ------------------------------------------------------------------ engine items

    /** An engine part: use it on one of your bots (or on yourself, as a robot player) to fit it. */
    public static class EngineItem extends Item {
        public final String engine;

        public EngineItem(String engine, Settings settings) {
            super(settings);
            this.engine = engine;
        }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack s = user.getStackInHand(hand);
            if (world.isClient) return TypedActionResult.success(s);
            if (!(user instanceof ServerPlayerEntity p) || !MachineForm.isMachine(p)) {
                user.sendMessage(Text.translatable("message.chaossuper.engine.how").formatted(Formatting.GRAY), true);
                return TypedActionResult.fail(s);
            }
            RobotDesign d = MachineForm.design(p);
            String old = d.engine;
            d.engine = engine;
            MachineForm.setDesign(p, d);
            p.removeAttached(PLAYER_FUEL);
            give(p, old);
            if (!p.isCreative()) s.decrement(1);
            fitted(p, engine);
            return TypedActionResult.consume(s);
        }

        @Override
        public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
            if (!(entity instanceof CometBotEntity bot) || !bot.isOwner(user)) return ActionResult.PASS;
            if (user.getWorld().isClient) return ActionResult.SUCCESS;
            RobotDesign d = bot.robotDesign();
            String old = d.engine;
            d.engine = engine;
            bot.setDesign(d);
            BOT_FUEL.remove(bot);
            give(user, old);
            if (!user.isCreative()) stack.decrement(1);
            fitted(user, engine);
            return ActionResult.CONSUME;
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext ctx, List<Text> tooltip, TooltipType type) {
            Engine e = engine(engine);
            if (e == null) return;
            tooltip.add(Text.translatable("engine.chaossuper.speed", Math.round(e.speed() * 100)).formatted(Formatting.GREEN));
            tooltip.add(Text.translatable("engine.chaossuper.fuel." + e.id()).formatted(Formatting.GRAY));
            tooltip.add(Text.translatable("engine.chaossuper.how").formatted(Formatting.DARK_GRAY));
        }
    }

    private static void give(PlayerEntity p, String old) {
        Item back = ModItems.ENGINES.get(old);
        if (back != null && !p.isCreative()) p.giveItemStack(new ItemStack(back));
    }

    private static void fitted(PlayerEntity p, String engine) {
        p.getWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_SMITHING_TABLE_USE, SoundCategory.PLAYERS, 1f, 1.2f);
        p.sendMessage(Text.translatable("message.chaossuper.engine.fitted", Text.translatable("engine.chaossuper." + engine)).formatted(Formatting.AQUA), true);
    }
}
