package dev.chaossuper.habitat;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.mojang.serialization.Codec;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

/**
 * Habitats: pick where your character comes from. Each one gives perks and passives, and a drawback that changes how
 * you play (aquatic players need a glass block on their head, as a fish bowl, to breathe on land).
 */
public final class Habitats {
    private Habitats() {}

    public enum Habitat {
        NONE("None", 0xAAAAAA, new String[]{"Plain Minecraft."}, new String[]{}),
        LAND("Land", 0x7BC043,
            new String[]{"+4 max health", "10% faster on your feet", "Harder to knock back", "Hunger drains slower"},
            new String[]{"No special drawback, but no special tricks either"}),
        AQUATIC("Aquatic", 0x3C8CFF,
            new String[]{"Breathe underwater", "Swim fast, see clearly underwater", "Mine at full speed underwater", "Rain lets you breathe and heals you slowly"},
            new String[]{"You drown on land! Wear a glass block on your head (a fish bowl) or stay wet", "Slower on land"}),
        SKY("Sky", 0xBFE8FF,
            new String[]{"No fall damage", "Jump higher", "Glide: sneak while falling", "Faster in the open air"},
            new String[]{"-6 max health", "Weak and slow underground, away from the sky"}),
        VOLCANIC("Volcanic", 0xFF6A1F,
            new String[]{"Immune to fire and lava", "Stronger in the Nether", "Fast in lava"},
            new String[]{"Water and rain burn you", "Slow in cold places"}),
        ARCTIC("Arctic", 0xE0F4FF,
            new String[]{"Never freeze, even in powder snow", "Fast on snow and ice", "Cold places make you stronger"},
            new String[]{"Hot places drain your hunger and weaken you", "Fire burns you for longer"}),
        FOREST("Forest", 0x2E8B3A,
            new String[]{"Heal and move faster in forests and jungles", "Crops grow around you while you sneak"},
            new String[]{"Weak in deserts, badlands and the Nether", "Fire burns you for longer"}),
        CAVE("Cave", 0x8A7A9C,
            new String[]{"See in the dark underground", "Mine much faster underground", "Tougher when deep down"},
            new String[]{"Sunlight weakens and slows you"});

        public final String title; public final int color; public final String[] perks, drawbacks;
        Habitat(String title, int color, String[] perks, String[] drawbacks) {
            this.title = title; this.color = color; this.perks = perks; this.drawbacks = drawbacks;
        }
        public static Habitat of(int i) { Habitat[] v = values(); return i >= 0 && i < v.length ? v[i] : NONE; }
    }

    public static final AttachmentType<Integer> HABITAT = AttachmentRegistry.<Integer>builder()
        .persistent(Codec.INT).copyOnDeath().buildAndRegister(ChaosSuper.id("habitat"));

    public static Habitat of(net.minecraft.entity.player.PlayerEntity p) {
        Integer i = p.getAttached(HABITAT);
        return i == null ? Habitat.NONE : Habitat.of(i);
    }

    /** Both ways: client asks for a habitat; server tells the client which one it has. */
    public record HabitatPayload(int habitat) implements CustomPayload {
        public static final Id<HabitatPayload> C2S = new Id<>(ChaosSuper.id("habitat_set"));
        public static final PacketCodec<RegistryByteBuf, HabitatPayload> CODEC = PacketCodec.of(
            (v, b) -> b.writeVarInt(v.habitat), b -> new HabitatPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return C2S; }
    }
    public record SyncPayload(int habitat) implements CustomPayload {
        public static final Id<SyncPayload> ID = new Id<>(ChaosSuper.id("habitat_sync"));
        public static final PacketCodec<RegistryByteBuf, SyncPayload> CODEC = PacketCodec.of(
            (v, b) -> b.writeVarInt(v.habitat), b -> new SyncPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Identifier MOD = ChaosSuper.id("habitat");

    public static void set(ServerPlayerEntity p, Habitat h) {
        p.setAttached(HABITAT, h.ordinal());
        attributes(p, h);
        sync(p);
        p.sendMessage(Text.literal("Habitat: " + h.title).withColor(h.color), true);
    }

    private static void sync(ServerPlayerEntity p) {
        if (ServerPlayNetworking.canSend(p, SyncPayload.ID)) ServerPlayNetworking.send(p, new SyncPayload(of(p).ordinal()));
    }

    private static void mod(ServerPlayerEntity p, RegistryEntry<EntityAttribute> a, double v, EntityAttributeModifier.Operation op) {
        EntityAttributeInstance in = p.getAttributeInstance(a);
        if (in == null) return;
        in.removeModifier(MOD);
        if (v != 0) in.addTemporaryModifier(new EntityAttributeModifier(MOD, v, op));
    }

    private static void attributes(ServerPlayerEntity p, Habitat h) {
        var ADD = EntityAttributeModifier.Operation.ADD_VALUE;
        var MUL = EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        mod(p, EntityAttributes.GENERIC_MAX_HEALTH, h == Habitat.LAND ? 4 : h == Habitat.SKY ? -6 : 0, ADD);
        mod(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, h == Habitat.LAND ? 0.3 : 0, ADD);
        mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, h == Habitat.LAND ? 0.1 : h == Habitat.AQUATIC ? -0.1 : 0, MUL);
        mod(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, h == Habitat.SKY ? 1000 : 0, ADD);
        mod(p, EntityAttributes.GENERIC_JUMP_STRENGTH, h == Habitat.SKY ? 0.15 : 0, ADD);
        mod(p, EntityAttributes.PLAYER_SUBMERGED_MINING_SPEED, h == Habitat.AQUATIC ? 4 : 0, MUL);
        mod(p, EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY, h == Habitat.AQUATIC ? 1 : 0, ADD);
        mod(p, EntityAttributes.GENERIC_BURNING_TIME, h == Habitat.ARCTIC || h == Habitat.FOREST ? 1 : 0, MUL);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void fx(ServerPlayerEntity p, RegistryEntry<StatusEffect> e, int amp) {
        p.addStatusEffect(new StatusEffectInstance(e, e == StatusEffects.NIGHT_VISION ? 260 : 60, amp, true, false, true));
    }

    public static boolean fishBowl(ServerPlayerEntity p) {
        ItemStack s = p.getEquippedStack(EquipmentSlot.HEAD);
        return s.getItem() instanceof BlockItem bi && (bi.getBlock() instanceof net.minecraft.block.TransparentBlock
            || bi.getBlock() instanceof net.minecraft.block.StainedGlassBlock
            || s.isIn(net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags.GLASS_BLOCKS));
    }

    private static boolean underSky(ServerPlayerEntity p) {
        World w = p.getWorld();
        return w.getDimension().hasSkyLight() && w.getLightLevel(LightType.SKY, p.getBlockPos().up()) >= 12;
    }

    private static boolean underground(ServerPlayerEntity p) {
        World w = p.getWorld();
        return w.getLightLevel(LightType.SKY, p.getBlockPos().up()) == 0
            && p.getBlockY() < w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) - 4;
    }

    /** Every tick: breathing for aquatic players. */
    private static void breathe(ServerPlayerEntity p) {
        boolean wet = p.isSubmergedInWater() || p.isTouchingWaterOrRain() || fishBowl(p);
        if (wet) {
            if (p.getAir() < p.getMaxAir()) p.setAir(Math.min(p.getMaxAir(), p.getAir() + 4));
            return;
        }
        // vanilla gives back 4 air per tick on land; take 5, so you lose about one per tick (15 seconds from full)
        int air = p.getAir() - 5;
        if (air <= -20) {
            air = 0;
            p.damage(p.getDamageSources().drown(), 2f);
        }
        p.setAir(air);
    }

    private static void second(ServerPlayerEntity p, Habitat h) {
        ServerWorld w = p.getServerWorld();
        BlockPos at = p.getBlockPos();
        var biome = w.getBiome(at);
        float temp = biome.value().getTemperature();
        switch (h) {
            case LAND -> { if (p.getHungerManager().getExhaustion() > 0.2f) p.getHungerManager().addExhaustion(-0.2f); }
            case AQUATIC -> {
                if (p.isSubmergedInWater()) { fx(p, StatusEffects.WATER_BREATHING, 0); fx(p, StatusEffects.NIGHT_VISION, 0); fx(p, StatusEffects.DOLPHINS_GRACE, 0); }
                if (w.hasRain(at.up()) && p.getHealth() < p.getMaxHealth() && w.getTime() % 80 < 20) p.heal(1f);
            }
            case SKY -> {
                if (underground(p)) { fx(p, StatusEffects.SLOWNESS, 0); fx(p, StatusEffects.WEAKNESS, 0); fx(p, StatusEffects.MINING_FATIGUE, 0); }
                else if (underSky(p)) fx(p, StatusEffects.SPEED, 0);
            }
            case VOLCANIC -> {
                fx(p, StatusEffects.FIRE_RESISTANCE, 0);
                if (w.getRegistryKey() == World.NETHER) fx(p, StatusEffects.STRENGTH, 0);
                if (p.isTouchingWaterOrRain()) p.damage(p.getDamageSources().magic(), 1f);
                if (temp < 0.2f) fx(p, StatusEffects.SLOWNESS, 0);
            }
            case ARCTIC -> {
                if (temp < 0.2f) fx(p, StatusEffects.STRENGTH, 0);
                if (temp > 1.0f || w.getRegistryKey() == World.NETHER) {
                    fx(p, StatusEffects.WEAKNESS, 0);
                    p.getHungerManager().addExhaustion(0.6f);
                }
                BlockState below = w.getBlockState(at.down());
                if (below.isIn(BlockTags.ICE) || below.isIn(BlockTags.SNOW) || w.getBlockState(at).isOf(Blocks.SNOW)) fx(p, StatusEffects.SPEED, 1);
            }
            case FOREST -> {
                if (biome.isIn(BiomeTags.IS_FOREST) || biome.isIn(BiomeTags.IS_JUNGLE) || biome.isIn(BiomeTags.IS_TAIGA)) {
                    fx(p, StatusEffects.SPEED, 0);
                    if (w.getTime() % 100 < 20) fx(p, StatusEffects.REGENERATION, 0);
                }
                if (biome.isIn(BiomeTags.IS_BADLANDS) || temp >= 2.0f || w.getRegistryKey() == World.NETHER) fx(p, StatusEffects.WEAKNESS, 0);
                if (p.isSneaking() && p.getRandom().nextInt(3) == 0) {
                    BlockPos c = at.add(p.getRandom().nextInt(9) - 4, p.getRandom().nextInt(3) - 1, p.getRandom().nextInt(9) - 4);
                    BlockState s = w.getBlockState(c);
                    if (s.getBlock() instanceof net.minecraft.block.Fertilizable f && s.isIn(BlockTags.CROPS) && f.isFertilizable(w, c, s)) {
                        f.grow(w, w.getRandom(), c, s);
                        w.spawnParticles(net.minecraft.particle.ParticleTypes.HAPPY_VILLAGER, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0);
                    }
                }
            }
            case CAVE -> {
                if (underground(p)) {
                    fx(p, StatusEffects.NIGHT_VISION, 0);
                    fx(p, StatusEffects.HASTE, 1);
                    if (p.getY() < 0) fx(p, StatusEffects.RESISTANCE, 0);
                } else if (underSky(p) && w.isDay() && !w.isRaining()) {
                    fx(p, StatusEffects.WEAKNESS, 0); fx(p, StatusEffects.SLOWNESS, 0);
                }
            }
            default -> {}
        }
    }

    private static void tick(ServerPlayerEntity p) {
        Habitat h = of(p);
        if (h == Habitat.NONE || p.isSpectator()) return;
        if (h == Habitat.AQUATIC && !p.isCreative()) breathe(p);
        if (h == Habitat.ARCTIC) p.setFrozenTicks(0);
        if (p.age % 20 == 0) second(p, h);
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(HabitatPayload.C2S, HabitatPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HabitatPayload.C2S, (pl, ctx) -> ctx.server().execute(() -> set(ctx.player(), Habitat.of(pl.habitat()))));
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> { attributes(h.player, of(h.player)); sync(h.player); }));
        ServerPlayerEvents.AFTER_RESPAWN.register((o, n, alive) -> { attributes(n, of(n)); sync(n); });
        ServerTickEvents.END_SERVER_TICK.register(s -> { for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) tick(p); });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) -> {
            if (!(e instanceof ServerPlayerEntity p)) return true;
            Habitat h = of(p);
            if (h == Habitat.SKY && (src.isOf(DamageTypes.FALL) || src.isOf(DamageTypes.FLY_INTO_WALL))) return false;
            if (h == Habitat.VOLCANIC && (src.isOf(DamageTypes.LAVA) || src.isOf(DamageTypes.IN_FIRE) || src.isOf(DamageTypes.ON_FIRE) || src.isOf(DamageTypes.HOT_FLOOR))) return false;
            if (h == Habitat.ARCTIC && src.isOf(DamageTypes.FREEZE)) return false;
            return true;
        });
    }

    /** For the habitat screen's lines. */
    public static Formatting perkColor(boolean good) { return good ? Formatting.GREEN : Formatting.RED; }
}
