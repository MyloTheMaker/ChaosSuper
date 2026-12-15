package dev.chaossuper.gear;

import com.mojang.serialization.Codec;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.power.SuperForms;
import dev.chaossuper.sonic.RingLoss;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;

/**
 * Gear from the Sonic universe and the quality-of-life bits that go with it: Air Shoes and Chaos Shard armor bonuses,
 * Chaos gear mending itself while you're Super, the ring magnet, safe gliding/climbing, and keeping your gems when you
 * die.
 */
public final class Gear {
    private Gear() {}

    public static final EntityType<DummyRingBombEntity> RING_BOMB = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("dummy_ring_bomb"),
        EntityType.Builder.<DummyRingBombEntity>create(DummyRingBombEntity::new, SpawnGroup.MISC).dimensions(0.25f, 0.25f)
            .maxTrackingRange(4).trackingTickInterval(10).build("dummy_ring_bomb"));

    public static final AttachmentType<Boolean> GOT_GUIDE = AttachmentRegistry.<Boolean>builder()
        .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ChaosSuper.id("got_guide"));

    private static final Identifier AIR_SPEED = ChaosSuper.id("air_shoes_speed"), AIR_STEP = ChaosSuper.id("air_shoes_step"),
        CHAOS_SPEED = ChaosSuper.id("chaos_armor_speed"), BOARD_STEP = ChaosSuper.id("snowboard_step");

    /** Players gliding (claws), hovering (Air Shoes) or climbing right now, from their client. */
    private static final Set<UUID> AIRBORNE_SAFE = new HashSet<>();
    /** Players mid Hammer Jump: no fall damage until they land. */
    private static final Set<UUID> HAMMER_JUMP = new HashSet<>();
    /** Gems held for players who died with them (keepEmeraldsOnDeath). */
    private static final Map<UUID, List<ItemStack>> KEPT = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Gear::tick);
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
            !(source.isIn(net.minecraft.registry.tag.DamageTypeTags.IS_FALL) && boardSafe(entity)));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            AIRBORNE_SAFE.remove(h.player.getUuid());
            HAMMER_JUMP.remove(h.player.getUuid());
            BOARDED.remove(h.player.getUuid());
        });
        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> {
            ServerPlayerEntity p = h.getPlayer();
            if (Config.get().gear.giveGuideOnJoin && !Boolean.TRUE.equals(p.getAttached(GOT_GUIDE))) {
                p.setAttached(GOT_GUIDE, true);
                ItemStack book = new ItemStack(ModItems.SONIC_GUIDE);
                if (!p.giveItemStack(book)) p.dropItem(book, false);
            }
        });
        // keep your gems when you die (they come back when you respawn)
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity p && Config.get().gear.keepEmeraldsOnDeath
                && !p.getServerWorld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY)) {
                List<ItemStack> kept = new ArrayList<>();
                PlayerInventory inv = p.getInventory();
                for (int i = 0; i < inv.size(); i++) {
                    ItemStack s = inv.getStack(i);
                    if (EmeraldPouchItem.fits(s) || s.isOf(ModItems.EMERALD_POUCH)) {
                        kept.add(s.copy());
                        inv.setStack(i, ItemStack.EMPTY);
                    }
                }
                if (!kept.isEmpty()) KEPT.computeIfAbsent(p.getUuid(), k -> new ArrayList<>()).addAll(kept);
            }
            return true;
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            List<ItemStack> kept = KEPT.remove(newP.getUuid());
            if (kept != null) for (ItemStack s : kept) if (!newP.giveItemStack(s)) newP.dropItem(s, false);
        });
    }

    public static void setAirborneSafe(ServerPlayerEntity p, boolean safe) {
        if (safe) AIRBORNE_SAFE.add(p.getUuid());
        else AIRBORNE_SAFE.remove(p.getUuid());
    }

    static void markHammerJump(net.minecraft.entity.player.PlayerEntity p) {
        HAMMER_JUMP.add(p.getUuid());
    }

    public static boolean isChaosArmor(Item i) {
        return i == ModItems.CHAOS_HELMET || i == ModItems.CHAOS_CHESTPLATE || i == ModItems.CHAOS_LEGGINGS || i == ModItems.CHAOS_BOOTS;
    }

    public static boolean isChaosGear(Item i) {
        return isChaosArmor(i) || i == ModItems.CHAOS_SWORD || i == ModItems.CHAOS_PICKAXE || i == ModItems.CHAOS_AXE || i == ModItems.CHAOS_SHOVEL
            || i == ModItems.CHAOS_HOE;
    }

    /** Wearing the whole Chaos Shard set: Super burns rings slower and rings don't scatter when you're hit. */
    public static boolean fullChaosArmor(net.minecraft.entity.LivingEntity p) {
        return p.getEquippedStack(EquipmentSlot.HEAD).isOf(ModItems.CHAOS_HELMET) && p.getEquippedStack(EquipmentSlot.CHEST).isOf(ModItems.CHAOS_CHESTPLATE)
            && p.getEquippedStack(EquipmentSlot.LEGS).isOf(ModItems.CHAOS_LEGGINGS) && p.getEquippedStack(EquipmentSlot.FEET).isOf(ModItems.CHAOS_BOOTS);
    }

    private static void modifier(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, Identifier id, double amount,
                                 EntityAttributeModifier.Operation op, boolean on) {
        EntityAttributeInstance inst = p.getAttributeInstance(attr);
        if (inst == null) return;
        boolean has = inst.hasModifier(id);
        if (on && !has) inst.addTemporaryModifier(new EntityAttributeModifier(id, amount, op));
        else if (!on && has) inst.removeModifier(id);
    }

    /** When each player last rode the snowboard (server ticks). */
    private static final java.util.Map<java.util.UUID, Long> BOARDED = new java.util.HashMap<>();

    /** Riding the board (or within a second of stepping off) you land everything. */
    private static boolean boardSafe(net.minecraft.entity.LivingEntity e) {
        if (!(e instanceof ServerPlayerEntity p) || !Config.get().gear.snowboardNoFallDamage) return false;
        if (dev.chaossuper.sonic.Boarding.isBoarding(p)) return true;
        Long t = BOARDED.get(p.getUuid());
        return t != null && p.getServer() != null && p.getServer().getTicks() - t < 30;
    }

    private static void tick(MinecraftServer server) {
        long now = server.getTicks();
        Config.Gear c = Config.get().gear;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            boolean shoes = p.getEquippedStack(EquipmentSlot.FEET).isOf(ModItems.AIR_SHOES);
            modifier(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, AIR_SPEED, c.airShoesSpeed, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE, shoes);
            modifier(p, EntityAttributes.GENERIC_STEP_HEIGHT, AIR_STEP, 0.5, EntityAttributeModifier.Operation.ADD_VALUE, shoes);
            // riding the held snowboard: hop up 1-block bumps
            modifier(p, EntityAttributes.GENERIC_STEP_HEIGHT, BOARD_STEP, 0.5, EntityAttributeModifier.Operation.ADD_VALUE,
                dev.chaossuper.sonic.Boarding.isBoarding(p));
            boolean set = fullChaosArmor(p);
            modifier(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, CHAOS_SPEED, 0.1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE, set);

            if (dev.chaossuper.sonic.Boarding.isBoarding(p)) {
                BOARDED.put(p.getUuid(), now);
                if (c.snowboardNoFallDamage) p.fallDistance = 0;
            }
            // no fall damage while hovering, gliding or climbing, or coming down from a Hammer Jump
            if (shoes && c.airShoesNoFallDamage) p.fallDistance = 0;
            if (AIRBORNE_SAFE.contains(p.getUuid())) p.fallDistance = 0;
            if (HAMMER_JUMP.contains(p.getUuid())) {
                p.fallDistance = 0;
                if (p.isOnGround() && p.age % 5 == 0 && p.getVelocity().y <= 0) HAMMER_JUMP.remove(p.getUuid());
            }

            // Chaos gear mends itself while you're Super
            if (now % 40 == 0 && SuperForms.isActive(p)) {
                PlayerInventory inv = p.getInventory();
                for (int i = 0; i < inv.size(); i++) {
                    ItemStack s = inv.getStack(i);
                    if (isChaosGear(s.getItem()) && s.isDamaged()) s.setDamage(s.getDamage() - 1);
                }
            }

            // the ring magnet
            if (c.ringMagnetRange > 0 && now % 2 == 0 && !p.isSpectator()) {
                double r = c.ringMagnetRange * (SuperForms.isActive(p) || set ? 2 : 1);
                Vec3d to = p.getPos().add(0, 0.5, 0);
                for (ItemEntity ie : p.getServerWorld().getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(r),
                    ie -> ie.getStack().isOf(ModItems.RING) && !ie.cannotPickup() && !RingLoss.isScattered(ie))) {
                    Vec3d d = to.subtract(ie.getPos());
                    double len = d.length();
                    if (len > r || len < 0.3) continue;
                    ie.setVelocity(d.normalize().multiply(Math.min(0.55, 0.15 + len * 0.08)));
                    ie.velocityModified = true;
                }
            }
        }
    }
}
